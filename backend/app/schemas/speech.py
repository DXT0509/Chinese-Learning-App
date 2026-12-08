from pydantic import BaseModel, Field


class SpeechRecognizeResponse(BaseModel):
    text: str
    candidates: list[str] = Field(default_factory=list)
    language: str = "zh"
