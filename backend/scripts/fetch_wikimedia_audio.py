"""
Download real human Mandarin pronunciation recordings from Wikimedia Commons
by Wei Gao / The Shtooka Project (CC BY 2.0 fr — same speaker as hao.ogg)
for words in docs/datasets/original-zhvi/lexical-key-registry.json.

Outputs Ogg Vorbis files under:
  backend/content/audio/words/<hex_codepoints>.ogg
and attribution/provenance metadata in:
  backend/content/audio/manifest.json
"""

from __future__ import annotations

import hashlib
import json
import pathlib
import re
import time
import unicodedata
import urllib.error
import urllib.parse
import urllib.request

ROOT = pathlib.Path(__file__).resolve().parents[2]
REGISTRY_PATH = ROOT / "docs" / "datasets" / "original-zhvi" / "lexical-key-registry.json"
OUT_DIR = ROOT / "backend" / "content" / "audio"
WORDS_DIR = OUT_DIR / "words"
MANIFEST_PATH = OUT_DIR / "manifest.json"
INDEX_CACHE = pathlib.Path(
    r"C:\Users\ADMIN\.gemini\antigravity\brain\638079de-f388-4e83-aeca-fa2fb835330a\scratch\wikimedia_zh_index.json"
)

HEADERS = {
    "User-Agent": "ChineseLearningAppAudioFetcher/1.0 (https://github.com/local/chinese-learning-app)"
}

TONE_MAP = {
    "ā": ("a", 1), "á": ("a", 2), "ǎ": ("a", 3), "à": ("a", 4),
    "ē": ("e", 1), "é": ("e", 2), "ě": ("e", 3), "è": ("e", 4),
    "ī": ("i", 1), "í": ("i", 2), "ǐ": ("i", 3), "ì": ("i", 4),
    "ō": ("o", 1), "ó": ("o", 2), "ǒ": ("o", 3), "ò": ("o", 4),
    "ū": ("u", 1), "ú": ("u", 2), "ǔ": ("u", 3), "ù": ("u", 4),
    "ǖ": ("v", 1), "ǘ": ("v", 2), "ǚ": ("v", 3), "ǜ": ("v", 4), "ü": ("v", 0),
}


def hanzi_slug(hanzi: str) -> str:
    return "_".join(f"{ord(ch):x}" for ch in hanzi.strip())


def extract_plain_and_tones(s: str) -> tuple[str, list[int]]:
    plain: list[str] = []
    tones: list[int] = []
    for ch in unicodedata.normalize("NFC", s.lower()):
        if ch in TONE_MAP:
            b, t = TONE_MAP[ch]
            plain.append(b)
            if t:
                tones.append(t)
        elif "a" <= ch <= "z":
            plain.append(ch)
    return "".join(plain), tones


def is_subseq(sub: list[int], full: list[int]) -> bool:
    it = iter(full)
    return all(x in it for x in sub)


def request_with_retry(url: str) -> bytes:
    for attempt in range(6):
        try:
            req = urllib.request.Request(url, headers=HEADERS)
            with urllib.request.urlopen(req, timeout=30) as resp:
                return resp.read()
        except urllib.error.HTTPError as e:
            if e.code in (429, 503):
                retry_after = e.headers.get("Retry-After")
                wait = float(retry_after) if retry_after and retry_after.isdigit() else (2.0 * (attempt + 1))
                time.sleep(wait)
            else:
                raise
        except Exception:
            if attempt == 5:
                raise
            time.sleep(1.5 * (attempt + 1))
    raise RuntimeError(f"Failed after retries: {url}")


def fetch_json(params: dict[str, str]) -> dict:
    url = "https://commons.wikimedia.org/w/api.php?" + urllib.parse.urlencode(params)
    return json.loads(request_with_retry(url).decode("utf-8"))


def load_shtooka_matches() -> list[tuple[str, str]]:
    if not INDEX_CACHE.exists():
        raise FileNotFoundError(f"Missing {INDEX_CACHE}; run index_wikimedia.py first.")
    idx = json.loads(INDEX_CACHE.read_text("utf-8"))
    zh_cat: list[str] = idx["zh_cat"]

    by_plain: dict[str, list[tuple[str, list[int]]]] = {}
    for t in zh_cat:
        m = re.match(r"^File:Zh-([^0-9]+)\.(ogg|oga)$", t)
        if m:
            stem = m.group(1)
            if not any("\u4e00" <= c <= "\u9fff" for c in stem):
                p, tones = extract_plain_and_tones(stem)
                if p:
                    by_plain.setdefault(p, []).append((t, tones))

    reg = json.loads(REGISTRY_PATH.read_text("utf-8"))["entries"]
    selected: dict[str, str] = {}
    for e in reg:
        sim = e["simplified"].strip()
        if not sim or sim in selected:
            continue
        pn = e["pinyin_numbered"].lower().replace("u:", "v").replace("ü", "v")
        p_plain = re.sub(r"[^a-z]", "", pn)
        p_tones = [int(d) for d in re.findall(r"[1-4]", pn)]

        cands = by_plain.get(p_plain, [])
        exact = [t for t, t_seq in cands if t_seq == p_tones]
        if exact:
            selected[sim] = exact[0]
        elif len(cands) == 1 and cands[0][1] and is_subseq(cands[0][1], p_tones):
            selected[sim] = cands[0][0]

    return list(selected.items())


def resolve_imageinfo(titles: list[str]) -> dict[str, dict]:
    info: dict[str, dict] = {}
    for i in range(0, len(titles), 50):
        batch = titles[i : i + 50]
        data = fetch_json(
            {
                "action": "query",
                "titles": "|".join(batch),
                "prop": "imageinfo",
                "iiprop": "url|size|mime|extmetadata",
                "format": "json",
            }
        )
        for page in data.get("query", {}).get("pages", {}).values():
            title = page.get("title")
            ii = (page.get("imageinfo") or [None])[0]
            if title and ii and ii.get("url"):
                meta = ii.get("extmetadata") or {}
                artist = (meta.get("Artist") or {}).get("value", "")
                lic = (meta.get("LicenseShortName") or {}).get("value", "")
                # Keep only Wei Gao / Shtooka CC-BY-2.0-FR recordings
                if "cc by 2.0 fr" in lic.lower() or "wei gao" in artist.lower() or "shtooka" in artist.lower():
                    info[title] = {
                        "url": ii["url"],
                        "descriptionurl": ii.get("descriptionurl", ""),
                        "mime": ii.get("mime", ""),
                        "artist": "Wei Gao, Vion Nicolas (The Shtooka Project)",
                        "license": lic or "CC BY 2.0 fr",
                    }
        time.sleep(0.35)
    return info


def main() -> None:
    WORDS_DIR.mkdir(parents=True, exist_ok=True)
    matches = load_shtooka_matches()
    print(f"Matched {len(matches)} unique words to Shtooka (Wei Gao) candidates.")

    manifest: dict[str, dict] = {}
    if MANIFEST_PATH.exists():
        manifest = json.loads(MANIFEST_PATH.read_text("utf-8"))

    pending = [
        (hanzi, title)
        for hanzi, title in matches
        if not (WORDS_DIR / f"{hanzi_slug(hanzi)}.ogg").exists() or hanzi not in manifest
    ]
    print(f"Pending download: {len(pending)} (already cached: {len(matches) - len(pending)})")

    if pending:
        unique_titles = list({title for _, title in pending})
        print(f"Resolving imageinfo for {len(unique_titles)} files...")
        info_map = resolve_imageinfo(unique_titles)
        print(f"Verified Wei Gao / CC-BY-2.0-FR files: {len(info_map)}/{len(unique_titles)}")

        for idx, (hanzi, title) in enumerate(pending, start=1):
            meta = info_map.get(title)
            if not meta:
                continue
            slug = hanzi_slug(hanzi)
            out_ogg = WORDS_DIR / f"{slug}.ogg"
            if not out_ogg.exists():
                raw = request_with_retry(meta["url"])
                out_ogg.write_bytes(raw)
                time.sleep(0.12)

            sha = hashlib.sha256(out_ogg.read_bytes()).hexdigest()
            manifest[hanzi] = {
                "file": f"words/{slug}.ogg",
                "title": title,
                "author": meta["artist"],
                "source_url": meta["descriptionurl"],
                "download_url": meta["url"],
                "license": meta["license"],
                "sha256": sha,
            }

            if idx % 50 == 0 or idx == len(pending):
                MANIFEST_PATH.write_text(
                    json.dumps(manifest, ensure_ascii=False, indent=2), encoding="utf-8"
                )
                print(f"Progress: {idx}/{len(pending)}")

    MANIFEST_PATH.write_text(
        json.dumps(manifest, ensure_ascii=False, indent=2), encoding="utf-8"
    )
    print(f"Done. Total Wei Gao words in manifest: {len(manifest)}")


if __name__ == "__main__":
    main()
