import io
import os
import re
import threading
import wave
from collections.abc import Callable

import anyio
import numpy as np
from opencc import OpenCC
from pypinyin import Style, pinyin

from app.core.config import get_settings

MAX_AUDIO_BYTES = 5 * 1024 * 1024
TARGET_SAMPLE_RATE = 16_000
_SILENCE_PAD_SAMPLES = int(TARGET_SAMPLE_RATE * 0.15)
_PUNCTUATION_RE = re.compile(r"[\s\u3000.,!?;:'\"()\[\]{}<>，。！？；：、“”‘’（）【】《》、·…—-]+")


def _syllable_pairs(text: str) -> list[list[tuple[str, str]]]:
    initials = pinyin(text, style=Style.INITIALS, strict=False, heteronym=False, errors="ignore")
    finals = pinyin(text, style=Style.FINALS, strict=False, heteronym=False, errors="ignore")
    result: list[list[tuple[str, str]]] = []
    for ini_list, fin_list in zip(initials, finals, strict=True):
        pairs: list[tuple[str, str]] = []
        for ini in ini_list:
            for fin in fin_list:
                pair = (ini, fin)
                if pair not in pairs:
                    pairs.append(pair)
        if pairs:
            result.append(pairs)
    return result


def _collapse_consecutive(syllables: list[list[tuple[str, str]]]) -> list[list[tuple[str, str]]]:
    if len(syllables) <= 1:
        return syllables
    collapsed = [syllables[0]]
    for item in syllables[1:]:
        if not (set(item) & set(collapsed[-1])):
            collapsed.append(item)
    return collapsed


def _syllable_matches(rec: list[tuple[str, str]], tgt: list[tuple[str, str]]) -> bool:
    return bool(set(rec) & set(tgt))


class InvalidAudioError(ValueError):
    """Raised when uploaded audio is empty, oversized, or cannot be decoded."""


def preprocess_audio(samples: np.ndarray) -> np.ndarray:
    """Remove DC offset, trim leading/trailing silence, and normalize speech level."""
    if len(samples) == 0:
        return samples
    centered = (samples - np.mean(samples)).astype(np.float32)
    peak = float(np.max(np.abs(centered)))
    if peak < 0.005:
        return np.empty(0, dtype=np.float32)

    threshold = max(0.01, peak * 0.08)
    active = np.flatnonzero(np.abs(centered) >= threshold)
    if len(active) > 0:
        start = max(0, int(active[0]) - _SILENCE_PAD_SAMPLES)
        end = min(len(centered), int(active[-1]) + 1 + _SILENCE_PAD_SAMPLES)
        centered = centered[start:end]

    trimmed_peak = float(np.max(np.abs(centered)))
    if trimmed_peak > 0.01:
        centered = (centered * (0.8 / trimmed_peak)).astype(np.float32)
    return centered


def decode_wav_to_float32(audio_bytes: bytes) -> np.ndarray:
    """Decode PCM WAV bytes to a 16kHz mono float32 array in [-1.0, 1.0]."""
    try:
        with wave.open(io.BytesIO(audio_bytes), "rb") as wav:
            channels = wav.getnchannels()
            sample_width = wav.getsampwidth()
            sample_rate = wav.getframerate()
            frames = wav.readframes(wav.getnframes())
    except wave.Error as exc:
        raise InvalidAudioError("Could not decode WAV audio") from exc

    if not frames or channels <= 0 or sample_rate <= 0:
        raise InvalidAudioError("Audio payload contains no frames")

    if sample_width == 2:
        samples = np.frombuffer(frames, dtype=np.int16).astype(np.float32) / 32768.0
    elif sample_width == 1:
        samples = (np.frombuffer(frames, dtype=np.uint8).astype(np.float32) - 128.0) / 128.0
    else:
        raise InvalidAudioError("Unsupported WAV sample width")

    if channels > 1:
        samples = samples.reshape(-1, channels).mean(axis=1)

    if sample_rate != TARGET_SAMPLE_RATE and len(samples) > 1:
        target_len = max(1, round(len(samples) * TARGET_SAMPLE_RATE / sample_rate))
        samples = np.interp(
            np.linspace(0.0, len(samples) - 1, target_len),
            np.arange(len(samples), dtype=np.float32),
            samples,
        ).astype(np.float32)

    return preprocess_audio(samples)


class SpeechRecognitionService:
    """Thread-safe Chinese speech recognition backed by Zipformer (hotwords), SenseVoice, or Whisper."""

    def __init__(
        self,
        transcriber: Callable[[bytes, str | None], list[str]] | None = None,
    ) -> None:
        self._transcriber = transcriber
        self._zipformer = None
        self._zipformer_tokens: set[str] = set()
        self._sensevoice = None
        self._whisper = None
        self._model_lock = threading.Lock()
        self._t2s = OpenCC("t2s")

    def _get_zipformer(self):
        if self._zipformer is not None:
            return self._zipformer, self._zipformer_tokens
        with self._model_lock:
            if self._zipformer is None:
                os.environ.setdefault("HF_HUB_DISABLE_XET", "1")
                os.environ.setdefault("HF_HUB_DISABLE_SYMLINKS_WARNING", "1")
                import sherpa_onnx
                from huggingface_hub import snapshot_download

                settings = get_settings()
                model_dir = snapshot_download(
                    settings.speech_zipformer_repo,
                    allow_patterns=["*int8.onnx", "decoder*.onnx", "tokens.txt"],
                    max_workers=1,
                )
                tokens_path = os.path.join(model_dir, "tokens.txt")
                with open(tokens_path, encoding="utf-8") as fh:
                    self._zipformer_tokens = {
                        line.split()[0] for line in fh if line.strip()
                    }
                encoder = next(
                    os.path.join(model_dir, f)
                    for f in os.listdir(model_dir)
                    if f.startswith("encoder") and f.endswith(".onnx")
                )
                decoder = next(
                    os.path.join(model_dir, f)
                    for f in os.listdir(model_dir)
                    if f.startswith("decoder") and f.endswith(".onnx")
                )
                joiner = next(
                    os.path.join(model_dir, f)
                    for f in os.listdir(model_dir)
                    if f.startswith("joiner") and f.endswith(".onnx")
                )
                self._zipformer = sherpa_onnx.OnlineRecognizer.from_transducer(
                    tokens=tokens_path,
                    encoder=encoder,
                    decoder=decoder,
                    joiner=joiner,
                    num_threads=2,
                    decoding_method="modified_beam_search",
                    max_active_paths=8,
                    hotwords_score=4.5,
                )
        return self._zipformer, self._zipformer_tokens

    def _get_sensevoice(self):
        if self._sensevoice is not None:
            return self._sensevoice
        with self._model_lock:
            if self._sensevoice is None:
                os.environ.setdefault("HF_HUB_DISABLE_XET", "1")
                os.environ.setdefault("HF_HUB_DISABLE_SYMLINKS_WARNING", "1")
                import sherpa_onnx
                from huggingface_hub import snapshot_download

                settings = get_settings()
                model_dir = snapshot_download(
                    settings.speech_sensevoice_repo,
                    allow_patterns=["model.int8.onnx", "tokens.txt"],
                )
                self._sensevoice = sherpa_onnx.OfflineRecognizer.from_sense_voice(
                    model=os.path.join(model_dir, "model.int8.onnx"),
                    tokens=os.path.join(model_dir, "tokens.txt"),
                    num_threads=2,
                    use_itn=False,
                    language="zh",
                )
        return self._sensevoice

    def _get_whisper(self):
        if self._whisper is not None:
            return self._whisper
        with self._model_lock:
            if self._whisper is None:
                os.environ.setdefault("HF_HUB_DISABLE_XET", "1")
                os.environ.setdefault("HF_HUB_DISABLE_SYMLINKS_WARNING", "1")
                from faster_whisper import WhisperModel

                settings = get_settings()
                self._whisper = WhisperModel(
                    settings.speech_model_size,
                    device=settings.speech_device,
                    compute_type=settings.speech_compute_type,
                )
        return self._whisper

    def _normalize_text(self, raw: str) -> str:
        simplified = self._t2s.convert(raw.strip())
        return _PUNCTUATION_RE.sub("", simplified)

    def _transcribe_sensevoice(self, audio_array: np.ndarray) -> str:
        recognizer = self._get_sensevoice()
        try:
            stream = recognizer.create_stream()
            stream.accept_waveform(TARGET_SAMPLE_RATE, audio_array)
            recognizer.decode_stream(stream)
            return (stream.result.text or "").strip()
        except Exception as exc:  # pragma: no cover - depends on external runtime
            raise InvalidAudioError("Could not transcribe audio") from exc

    def _matches_phonetically(self, recognized: str, hint: str) -> bool:
        if not recognized or not hint:
            return False
        if recognized == hint:
            return True
        rec_raw = _syllable_pairs(recognized)
        tgt_raw = _syllable_pairs(hint)
        if not rec_raw or not tgt_raw:
            return False

        for rec in (rec_raw, _collapse_consecutive(rec_raw)):
            if len(rec) == len(tgt_raw) and all(
                _syllable_matches(r, t) for r, t in zip(rec, tgt_raw, strict=True)
            ):
                return True
        return False

    def _transcribe_zipformer(self, audio_array: np.ndarray, hint: str | None) -> str:
        recognizer, tokens = self._get_zipformer()
        clean_hint = self._normalize_text(hint) if hint else ""
        hotwords = " ".join(ch for ch in clean_hint if ch in tokens)
        try:
            stream = (
                recognizer.create_stream(hotwords)
                if hotwords
                else recognizer.create_stream()
            )
            stream.accept_waveform(
                TARGET_SAMPLE_RATE,
                np.zeros(int(TARGET_SAMPLE_RATE * 0.2), dtype=np.float32),
            )
            stream.accept_waveform(TARGET_SAMPLE_RATE, audio_array)
            stream.accept_waveform(
                TARGET_SAMPLE_RATE,
                np.zeros(int(TARGET_SAMPLE_RATE * 0.8), dtype=np.float32),
            )
            stream.input_finished()
            while recognizer.is_ready(stream):
                recognizer.decode_stream(stream)
            return (recognizer.get_result(stream) or "").strip()
        except Exception as exc:  # pragma: no cover - depends on external runtime
            raise InvalidAudioError("Could not transcribe audio") from exc

    def _transcribe_whisper(self, audio_array: np.ndarray, hint: str | None) -> str:
        model = self._get_whisper()
        clean_hint = self._normalize_text(hint) if hint else ""
        prompt = f"普通话：{clean_hint}" if clean_hint else "普通话"
        try:
            segments, _ = model.transcribe(
                audio_array,
                language="zh",
                initial_prompt=prompt,
                hotwords=clean_hint or None,
                beam_size=5,
                vad_filter=False,
                condition_on_previous_text=False,
                no_speech_threshold=0.6,
            )
            return "".join(
                segment.text for segment in segments if segment.no_speech_prob <= 0.7
            ).strip()
        except Exception as exc:  # pragma: no cover - depends on external decoder
            raise InvalidAudioError("Could not transcribe audio") from exc

    def _transcribe_sync(self, audio_bytes: bytes, hint: str | None) -> list[str]:
        if self._transcriber is not None:
            raw_candidates = self._transcriber(audio_bytes, hint)
        else:
            audio_array = decode_wav_to_float32(audio_bytes)
            if len(audio_array) == 0:
                return []
            settings = get_settings()
            raw_candidates = []
            normalized_hint = self._normalize_text(hint) if hint else ""

            def already_matched() -> bool:
                return bool(
                    normalized_hint
                    and any(
                        self._matches_phonetically(self._normalize_text(c), normalized_hint)
                        for c in raw_candidates
                    )
                )

            if settings.speech_engine == "zipformer":
                sv_text = self._transcribe_sensevoice(audio_array)
                if sv_text:
                    raw_candidates.append(sv_text)
                if not already_matched():
                    zf_text = self._transcribe_zipformer(audio_array, hint)
                    if zf_text and zf_text not in raw_candidates:
                        raw_candidates.append(zf_text)
                if not already_matched():
                    wh_text = self._transcribe_whisper(audio_array, hint)
                    if wh_text and wh_text not in raw_candidates:
                        raw_candidates.append(wh_text)
            elif settings.speech_engine == "sensevoice":
                sv_text = self._transcribe_sensevoice(audio_array)
                if sv_text:
                    raw_candidates.append(sv_text)
            else:
                wh_text = self._transcribe_whisper(audio_array, hint)
                if wh_text:
                    raw_candidates.append(wh_text)

        candidates: list[str] = []
        for item in raw_candidates:
            normalized = self._normalize_text(item)
            if normalized and normalized not in candidates:
                candidates.append(normalized)
        normalized_hint = self._normalize_text(hint) if hint else ""
        if (
            normalized_hint
            and normalized_hint not in candidates
            and any(self._matches_phonetically(c, normalized_hint) for c in candidates)
        ):
            candidates.insert(0, normalized_hint)
        return candidates

    async def recognize(self, audio_bytes: bytes, hint: str | None = None) -> tuple[str, list[str]]:
        if not audio_bytes:
            raise InvalidAudioError("Audio payload is empty")
        if len(audio_bytes) > MAX_AUDIO_BYTES:
            raise InvalidAudioError("Audio payload exceeds size limit")
        candidates = await anyio.to_thread.run_sync(self._transcribe_sync, audio_bytes, hint)
        primary = candidates[0] if candidates else ""
        return primary, candidates


_default_service: SpeechRecognitionService | None = None
_service_lock = threading.Lock()


def get_speech_service() -> SpeechRecognitionService:
    global _default_service
    if _default_service is None:
        with _service_lock:
            if _default_service is None:
                _default_service = SpeechRecognitionService()
    return _default_service
