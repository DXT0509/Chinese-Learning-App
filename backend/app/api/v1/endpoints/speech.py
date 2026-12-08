from typing import Annotated
from uuid import UUID

from fastapi import APIRouter, Depends, File, Form, HTTPException, UploadFile

from app.dependencies.authentication import current_user_id
from app.schemas.speech import SpeechRecognizeResponse
from app.services.speech import (
    MAX_AUDIO_BYTES,
    InvalidAudioError,
    SpeechRecognitionService,
    get_speech_service,
)

router = APIRouter(prefix="/speech", tags=["speech"])


@router.post("/recognize", response_model=SpeechRecognizeResponse)
async def recognize_speech(
    _user_id: Annotated[UUID, Depends(current_user_id)],
    service: Annotated[SpeechRecognitionService, Depends(get_speech_service)],
    audio: Annotated[UploadFile, File(...)],
    hint: Annotated[str | None, Form(max_length=64)] = None,
) -> SpeechRecognizeResponse:
    audio_bytes = await audio.read(MAX_AUDIO_BYTES + 1)
    if len(audio_bytes) > MAX_AUDIO_BYTES:
        raise HTTPException(status_code=413, detail="Audio file is too large")
    if not audio_bytes:
        raise HTTPException(status_code=400, detail="Audio file is empty")
    try:
        text, candidates = await service.recognize(audio_bytes, hint=hint)
    except InvalidAudioError as exc:
        raise HTTPException(status_code=400, detail=str(exc)) from exc
    return SpeechRecognizeResponse(text=text, candidates=candidates, language="zh")
