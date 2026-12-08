from fastapi import APIRouter

from app.api.v1.endpoints.audio import router as audio_router
from app.api.v1.endpoints.dictionary import router as dictionary_router
from app.api.v1.endpoints.health import router as health_router
from app.api.v1.endpoints.home_systems import router as home_systems_router
from app.api.v1.endpoints.personal_vocabulary import router as personal_vocabulary_router
from app.api.v1.endpoints.roadmap import router as roadmap_router
from app.api.v1.endpoints.speech import router as speech_router
from app.api.v1.endpoints.srs import router as srs_router

router = APIRouter(prefix="/api/v1")
router.include_router(audio_router)
router.include_router(health_router)
router.include_router(dictionary_router)
router.include_router(home_systems_router)
router.include_router(personal_vocabulary_router)
router.include_router(srs_router)
router.include_router(roadmap_router)
router.include_router(speech_router)
