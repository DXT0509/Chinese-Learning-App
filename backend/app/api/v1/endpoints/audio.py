from pathlib import Path

from fastapi import APIRouter, HTTPException, Query
from fastapi.responses import FileResponse

router = APIRouter(prefix="/audio", tags=["audio"])

AUDIO_WORDS_DIR = (
    Path(__file__).resolve().parents[4] / "content" / "audio" / "words"
)


def _hanzi_slug(text: str) -> str:
    return "_".join(f"{ord(ch):x}" for ch in text.strip())


@router.get("/word")
async def word_audio(
    text: str = Query(..., min_length=1, max_length=32, description="Chinese word (Simplified)"),
):
    cleaned = text.strip()
    if not cleaned:
        raise HTTPException(status_code=400, detail="Text must not be blank")
    slug = _hanzi_slug(cleaned)
    candidate = (AUDIO_WORDS_DIR / f"{slug}.ogg").resolve()
    root = AUDIO_WORDS_DIR.resolve()
    if not candidate.is_relative_to(root) or not candidate.is_file():
        raise HTTPException(status_code=404, detail="Audio not found")
    return FileResponse(
        path=candidate,
        media_type="audio/ogg",
        headers={"Cache-Control": "public, max-age=86400"},
    )
