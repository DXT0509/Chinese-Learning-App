import struct
from uuid import uuid4

from httpx import ASGITransport, AsyncClient

from app.dependencies.authentication import current_user_id
from app.main import create_app
from app.services.speech import (
    MAX_AUDIO_BYTES,
    SpeechRecognitionService,
    decode_wav_to_float32,
    get_speech_service,
)


async def test_speech_recognize_requires_auth():
    app = create_app()
    async with AsyncClient(transport=ASGITransport(app=app), base_url="http://test") as client:
        response = await client.post(
            "/api/v1/speech/recognize",
            files={"audio": ("speech.wav", b"RIFFdummy", "audio/wav")},
        )
    assert response.status_code == 401


async def test_speech_recognize_normalizes_traditional_and_punctuation():
    captured: list[tuple[bytes, str | None]] = []

    def fake_transcriber(audio_bytes: bytes, hint: str | None) -> list[str]:
        captured.append((audio_bytes, hint))
        return ["請，謝謝！"]

    app = create_app()
    app.dependency_overrides[current_user_id] = lambda: uuid4()
    app.dependency_overrides[get_speech_service] = lambda: SpeechRecognitionService(
        transcriber=fake_transcriber
    )

    async with AsyncClient(transport=ASGITransport(app=app), base_url="http://test") as client:
        response = await client.post(
            "/api/v1/speech/recognize",
            files={"audio": ("speech.wav", b"RIFF0000WAVE", "audio/wav")},
            data={"hint": "请谢谢"},
        )

    assert response.status_code == 200
    assert response.json() == {"text": "请谢谢", "candidates": ["请谢谢"], "language": "zh"}
    assert captured == [(b"RIFF0000WAVE", "请谢谢")]


async def test_speech_recognize_rejects_empty_and_oversized_audio():
    app = create_app()
    app.dependency_overrides[current_user_id] = lambda: uuid4()
    app.dependency_overrides[get_speech_service] = lambda: SpeechRecognitionService(
        transcriber=lambda _bytes, _hint: ["你好"]
    )

    async with AsyncClient(transport=ASGITransport(app=app), base_url="http://test") as client:
        empty = await client.post(
            "/api/v1/speech/recognize",
            files={"audio": ("empty.wav", b"", "audio/wav")},
        )
        oversized = await client.post(
            "/api/v1/speech/recognize",
            files={"audio": ("big.wav", b"x" * (MAX_AUDIO_BYTES + 1), "audio/wav")},
        )

    assert empty.status_code == 400
    assert oversized.status_code == 413


def test_decode_wav_to_float32_normalizes_and_drops_silence():
    pcm = struct.pack("<hhhh", 0, 0, 16384, -16384)
    header = struct.pack(
        "<4sI4s4sIHHIIHH4sI",
        b"RIFF",
        36 + len(pcm),
        b"WAVE",
        b"fmt ",
        16,
        1,
        1,
        16000,
        32000,
        2,
        16,
        b"data",
        len(pcm),
    )
    samples = decode_wav_to_float32(header + pcm)
    assert len(samples) == 4
    assert abs(float(samples[2]) - 0.8) < 1e-5
    assert abs(float(samples[3]) + 0.8) < 1e-5

    silent_pcm = b"\x00\x00" * 100
    silent_header = struct.pack(
        "<4sI4s4sIHHIIHH4sI",
        b"RIFF",
        36 + len(silent_pcm),
        b"WAVE",
        b"fmt ",
        16,
        1,
        1,
        16000,
        32000,
        2,
        16,
        b"data",
        len(silent_pcm),
    )
    assert len(decode_wav_to_float32(silent_header + silent_pcm)) == 0


async def test_speech_recognize_matches_homophones_and_rejects_different_sounds():
    cases = [
        ("吗", "妈", True),
        ("九", "酒", True),
        ("五", "五五", True),
        ("学", "雪", True),
        ("家", "加", True),
        ("的", "得", True),
        ("四", "思", True),
        ("信", "是", False),
        ("哪儿", "哪", False),
        ("四", "是", False),
        ("大", "他", False),
        ("吗", "慢", False),
        ("吗", "吃", False),
    ]

    for hint, heard, should_match in cases:
        app = create_app()
        app.dependency_overrides[current_user_id] = lambda: uuid4()
        app.dependency_overrides[get_speech_service] = (
            lambda heard=heard: SpeechRecognitionService(transcriber=lambda _b, _h: [heard])
        )
        async with AsyncClient(transport=ASGITransport(app=app), base_url="http://test") as client:
            resp = await client.post(
                "/api/v1/speech/recognize",
                files={"audio": ("speech.wav", b"RIFF0000WAVE", "audio/wav")},
                data={"hint": hint},
            )
        assert resp.status_code == 200
        candidates = resp.json()["candidates"]
        if should_match:
            assert candidates[0] == hint, f"Expected {hint} to match {heard}, got {candidates}"
        else:
            assert hint not in candidates, f"Expected {hint} NOT to match {heard}, got {candidates}"
