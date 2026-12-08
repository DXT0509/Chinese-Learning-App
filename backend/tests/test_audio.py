from httpx import ASGITransport, AsyncClient

from app.api.v1.endpoints import audio as audio_endpoint
from app.main import create_app


async def test_word_audio_serves_ogg_when_present(tmp_path, monkeypatch):
    words_dir = tmp_path / "words"
    words_dir.mkdir(parents=True)
    sample = words_dir / "597d.ogg"
    sample.write_bytes(b"OggS\x00\x02dummy-ogg-bytes")
    monkeypatch.setattr(audio_endpoint, "AUDIO_WORDS_DIR", words_dir)

    async with AsyncClient(
        transport=ASGITransport(app=create_app()), base_url="http://test"
    ) as client:
        response = await client.get("/api/v1/audio/word", params={"text": "好"})
        missing = await client.get("/api/v1/audio/word", params={"text": "不存在的词"})

    assert response.status_code == 200
    assert response.headers["content-type"].startswith("audio/ogg")
    assert response.content == b"OggS\x00\x02dummy-ogg-bytes"
    assert missing.status_code == 404


async def test_word_audio_rejects_blank_text():
    async with AsyncClient(
        transport=ASGITransport(app=create_app()), base_url="http://test"
    ) as client:
        response = await client.get("/api/v1/audio/word", params={"text": "   "})
    assert response.status_code == 400
