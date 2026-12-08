"""
Generate Ogg Vorbis (44.1kHz, mono, 80kbps) pronunciation files using
zh-CN-YunxiNeural (rate=-22%, pitch=-2Hz) for all vocabulary words in
docs/datasets/original-zhvi/lexical-key-registry.json that do not already
have a human recording in backend/content/audio/manifest.json.
"""

from __future__ import annotations

import asyncio
import csv
import hashlib
import json
import pathlib
import subprocess

import edge_tts
import imageio_ffmpeg

ROOT = pathlib.Path(__file__).resolve().parents[2]
DATASETS_DIR = ROOT / "docs" / "datasets"
REGISTRY_PATH = DATASETS_DIR / "original-zhvi" / "lexical-key-registry.json"
OUT_DIR = ROOT / "backend" / "content" / "audio"
WORDS_DIR = OUT_DIR / "words"
MANIFEST_PATH = OUT_DIR / "manifest.json"
FFMPEG = imageio_ffmpeg.get_ffmpeg_exe()

VOICE = "zh-CN-YunxiNeural"
RATE = "-22%"
PITCH = "-2Hz"
CONCURRENCY = 2


def collect_all_dataset_words() -> list[str]:
    seen: set[str] = set()
    ordered: list[str] = []

    def add(raw: str | None) -> None:
        if not isinstance(raw, str):
            return
        w = raw.strip()
        if w and w not in seen and any("\u4e00" <= c <= "\u9fff" for c in w):
            seen.add(w)
            ordered.append(w)

    if REGISTRY_PATH.exists():
        for e in json.loads(REGISTRY_PATH.read_text("utf-8")).get("entries", []):
            add(e.get("simplified"))

    for p in sorted(DATASETS_DIR.rglob("*.jsonl")):
        for line in p.read_text("utf-8").splitlines():
            line = line.strip()
            if not line:
                continue
            try:
                obj = json.loads(line)
            except Exception:
                continue
            for k in ("simplified", "hanzi", "word"):
                add(obj.get(k))

    for p in sorted(DATASETS_DIR.rglob("*.csv")):
        with p.open("r", encoding="utf-8") as f:
            for row in csv.DictReader(f):
                for k in ("simplified", "hanzi", "word"):
                    add(row.get(k))

    for p in sorted(DATASETS_DIR.rglob("*.psv")):
        for line in p.read_text("utf-8").splitlines()[1:]:
            parts = line.split("|")
            if parts:
                add(parts[0])

    return ordered


def hanzi_slug(hanzi: str) -> str:
    return "_".join(f"{ord(ch):x}" for ch in hanzi.strip())


async def generate_one(
    sem: asyncio.Semaphore,
    hanzi: str,
    lock: asyncio.Lock,
    manifest: dict[str, dict],
    counters: dict[str, int],
    total: int,
) -> None:
    slug = hanzi_slug(hanzi)
    ogg_path = WORDS_DIR / f"{slug}.ogg"
    mp3_path = WORDS_DIR / f"{slug}.tmp.mp3"

    async with sem:
        if not (ogg_path.exists() and ogg_path.stat().st_size > 64):
            last_err: Exception | None = None
            for attempt in range(6):
                try:
                    communicate = edge_tts.Communicate(
                        text=hanzi, voice=VOICE, rate=RATE, pitch=PITCH
                    )
                    await communicate.save(str(mp3_path))
                    last_err = None
                    break
                except Exception as err:
                    last_err = err
                    await asyncio.sleep(0.8 * (attempt + 1))
            if last_err is not None:
                mp3_path.unlink(missing_ok=True)
                async with lock:
                    counters["failed"] += 1
                print(f"FAILED {hanzi}: {last_err}", flush=True)
                return

            try:
                await asyncio.to_thread(
                    subprocess.run,
                    [
                        FFMPEG,
                        "-y",
                        "-i",
                        str(mp3_path),
                        "-vn",
                        "-ac",
                        "1",
                        "-ar",
                        "44100",
                        "-c:a",
                        "libvorbis",
                        "-b:a",
                        "80k",
                        str(ogg_path),
                    ],
                    check=True,
                    stdout=subprocess.DEVNULL,
                    stderr=subprocess.DEVNULL,
                )
            finally:
                mp3_path.unlink(missing_ok=True)
            await asyncio.sleep(0.1)

    sha = hashlib.sha256(ogg_path.read_bytes()).hexdigest()
    async with lock:
        manifest[hanzi] = {
            "file": f"words/{slug}.ogg",
            "title": f"TTS-{VOICE}",
            "author": f"Microsoft Edge TTS ({VOICE}, rate={RATE}, pitch={PITCH})",
            "source_url": "https://speech.platform.bing.com/",
            "license": "Generated TTS",
            "sha256": sha,
        }
        counters["done"] += 1
        done = counters["done"]
        if done % 50 == 0 or done + counters["failed"] == total:
            MANIFEST_PATH.write_text(
                json.dumps(manifest, ensure_ascii=False, indent=2), encoding="utf-8"
            )
            print(
                f"Progress: {done}/{total} generated (failed: {counters['failed']})",
                flush=True,
            )


async def main() -> None:
    WORDS_DIR.mkdir(parents=True, exist_ok=True)
    manifest: dict[str, dict] = {}
    if MANIFEST_PATH.exists():
        manifest = json.loads(MANIFEST_PATH.read_text("utf-8"))

    unique_words = collect_all_dataset_words()

    pending = [
        w
        for w in unique_words
        if w not in manifest or not (WORDS_DIR / f"{hanzi_slug(w)}.ogg").exists()
    ]
    print(
        f"Total unique words: {len(unique_words)} | Existing (Wei Gao/cached): {len(unique_words) - len(pending)} | Pending TTS: {len(pending)}",
        flush=True,
    )
    if not pending:
        return

    sem = asyncio.Semaphore(CONCURRENCY)
    lock = asyncio.Lock()
    counters = {"done": 0, "failed": 0}
    tasks = [
        generate_one(sem, w, lock, manifest, counters, len(pending)) for w in pending
    ]
    await asyncio.gather(*tasks)

    MANIFEST_PATH.write_text(
        json.dumps(manifest, ensure_ascii=False, indent=2), encoding="utf-8"
    )
    print(
        f"Finished. Total words in manifest: {len(manifest)} (failed: {counters['failed']})",
        flush=True,
    )


if __name__ == "__main__":
    asyncio.run(main())
