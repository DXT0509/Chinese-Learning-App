"""Deploy HSK 0 v5 with 一, 五, 八 and review node."""

import asyncio
import json
import selectors
from datetime import UTC, datetime
from uuid import UUID, uuid5

from sqlalchemy import select, text
from sqlalchemy.dialects.postgresql import insert

from app.core.database import session_factory
from app.models import Lesson, LessonTemplate, LessonTemplateVersion, LessonVersion
from app.models.curated_vocabulary import CuratedVocabulary, VocabularyRevision
from app.models.roadmap import (
    Roadmap,
    RoadmapNode,
    RoadmapNodeVersion,
    RoadmapVersion,
    RoadmapVocabulary,
)

ROADMAP_ID = UUID("5a8aa397-65fb-5582-b6a1-93a90ad9ebe8")
TEMPLATE_VERSION_ID = UUID("85225da0-94dc-50a4-b5bb-f7b97d7b6d2f")

# Vocabulary IDs in database
YI_ID = UUID("9322219e-0508-5772-95c7-0d0586bf066a")   # 一
WU_ID = UUID("bd6e6e0a-c196-52e7-8945-6205083c54dd")   # 五
BA_ID = UUID("59e1c2eb-b5da-50fd-b11f-bb128a777c44")   # 八


def make_nodes_definition():
    return [
        {
            "id": str(uuid5(ROADMAP_ID, "node:yi")),
            "title": "一",
            "section": "hsk-0",
            "position": 0,
            "node_type": "NEW_WORD",
            "visual": {},
            "lesson": {
                "schema_version": 1,
                "vocabulary": [{"vocabulary_id": str(YI_ID), "content_version": 1}],
                "audio": {"status": "UNAVAILABLE", "required": False, "asset_id": None, "text": None},
                "stroke_order": {"status": "UNAVAILABLE", "required": False, "asset_id": None, "text": None},
                "notes": {
                    "status": "AVAILABLE",
                    "required": False,
                    "asset_id": None,
                    "text": "Chữ 一 chỉ có đúng 1 nét ngang duy nhất, như 1 ngón tay nằm ngang biểu thị số 1. Âm Hán Việt là 'nhất'."
                },
                "components": [
                    {
                        "character_position": 0,
                        "component": "一",
                        "role": "STRUCTURAL",
                        "explanation": {
                            "status": "AVAILABLE",
                            "required": False,
                            "asset_id": None,
                            "text": "Chữ 一 là chữ độc thể, chỉ có một nét ngang duy nhất biểu thị số một."
                        }
                    }
                ],
                "examples": {"status": "UNAVAILABLE", "required": False, "asset_id": None, "text": None},
                "activities": [
                    {
                        "id": str(uuid5(ROADMAP_ID, "act:yi:intro")),
                        "kind": "INTRODUCTION",
                        "prompt": "Đọc chữ Hán, Pinyin và nghĩa tiếng Việt.",
                        "repetitions": 1,
                        "required": True,
                        "options": [],
                        "correct_option": None,
                        "evaluation": "PARTICIPATION",
                        "preserve_freehand": True,
                        "automatic_snapping": False
                    },
                    {
                        "id": str(uuid5(ROADMAP_ID, "act:yi:stroke")),
                        "kind": "STROKE_ORDER",
                        "prompt": "Quan sát thứ tự nét của chữ 一.",
                        "repetitions": 1,
                        "required": True,
                        "options": [],
                        "correct_option": None,
                        "evaluation": "PARTICIPATION",
                        "preserve_freehand": True,
                        "automatic_snapping": False
                    },
                    {
                        "id": str(uuid5(ROADMAP_ID, "act:yi:handwriting")),
                        "kind": "HANDWRITING",
                        "prompt": "Tập viết chữ 一 trên ô 田字格.",
                        "repetitions": 1,
                        "required": True,
                        "options": [],
                        "correct_option": None,
                        "evaluation": "PARTICIPATION",
                        "preserve_freehand": True,
                        "automatic_snapping": False
                    },
                    {
                        "id": str(uuid5(ROADMAP_ID, "act:yi:pronunciation")),
                        "kind": "PRONUNCIATION",
                        "prompt": "Luyện phát âm chữ 一 (yī).",
                        "repetitions": 1,
                        "required": True,
                        "options": [],
                        "correct_option": None,
                        "evaluation": "PARTICIPATION",
                        "preserve_freehand": True,
                        "automatic_snapping": False
                    },
                    {
                        "id": str(uuid5(ROADMAP_ID, "act:yi:quiz:pinyin")),
                        "kind": "QUIZ",
                        "prompt": "Chọn Pinyin của 一 (số một).",
                        "options": ["yī", "yí", "yǐ"],
                        "correct_option": 0,
                        "repetitions": 1,
                        "required": True,
                        "evaluation": "EXACT_CHOICE",
                        "preserve_freehand": True,
                        "automatic_snapping": False
                    },
                    {
                        "id": str(uuid5(ROADMAP_ID, "act:yi:quiz:meaning")),
                        "kind": "QUIZ",
                        "prompt": "Chọn nghĩa của 一 (yī).",
                        "options": ["số một", "số năm", "số tám"],
                        "correct_option": 0,
                        "repetitions": 1,
                        "required": True,
                        "evaluation": "EXACT_CHOICE",
                        "preserve_freehand": True,
                        "automatic_snapping": False
                    }
                ]
            }
        },
        {
            "id": str(uuid5(ROADMAP_ID, "node:wu")),
            "title": "五",
            "section": "hsk-0",
            "position": 1,
            "node_type": "NEW_WORD",
            "visual": {},
            "lesson": {
                "schema_version": 1,
                "vocabulary": [{"vocabulary_id": str(WU_ID), "content_version": 1}],
                "audio": {"status": "UNAVAILABLE", "required": False, "asset_id": None, "text": None},
                "stroke_order": {"status": "UNAVAILABLE", "required": False, "asset_id": None, "text": None},
                "notes": {
                    "status": "AVAILABLE",
                    "required": False,
                    "asset_id": None,
                    "text": "Mẹo nhớ: wǔ đọc gần giống 'ngũ' trong âm Hán Việt (như ngũ hành, ngũ quan, ngũ vị) -> nhớ ngay là số 5!"
                },
                "components": [
                    {
                        "character_position": 0,
                        "component": "五",
                        "role": "STRUCTURAL",
                        "explanation": {
                            "status": "AVAILABLE",
                            "required": False,
                            "asset_id": None,
                            "text": "Chữ 五 gồm 4 nét: hai nét ngang đất trời, hai nét giữa giao thoa ngũ hành."
                        }
                    }
                ],
                "examples": {
                    "status": "AVAILABLE",
                    "required": False,
                    "asset_id": None,
                    "text": "Điền từ thích hợp vào chỗ trống:\n... > 一 (5 > 1)"
                },
                "activities": [
                    {
                        "id": str(uuid5(ROADMAP_ID, "act:wu:intro")),
                        "kind": "INTRODUCTION",
                        "prompt": "Đọc chữ Hán, Pinyin và nghĩa tiếng Việt.",
                        "repetitions": 1,
                        "required": True,
                        "options": [],
                        "correct_option": None,
                        "evaluation": "PARTICIPATION",
                        "preserve_freehand": True,
                        "automatic_snapping": False
                    },
                    {
                        "id": str(uuid5(ROADMAP_ID, "act:wu:stroke")),
                        "kind": "STROKE_ORDER",
                        "prompt": "Quan sát thứ tự nét của chữ 五.",
                        "repetitions": 1,
                        "required": True,
                        "options": [],
                        "correct_option": None,
                        "evaluation": "PARTICIPATION",
                        "preserve_freehand": True,
                        "automatic_snapping": False
                    },
                    {
                        "id": str(uuid5(ROADMAP_ID, "act:wu:handwriting")),
                        "kind": "HANDWRITING",
                        "prompt": "Tập viết chữ 五 trên ô 田字格.",
                        "repetitions": 1,
                        "required": True,
                        "options": [],
                        "correct_option": None,
                        "evaluation": "PARTICIPATION",
                        "preserve_freehand": True,
                        "automatic_snapping": False
                    },
                    {
                        "id": str(uuid5(ROADMAP_ID, "act:wu:pronunciation")),
                        "kind": "PRONUNCIATION",
                        "prompt": "Luyện phát âm chữ 五 (wǔ).",
                        "repetitions": 1,
                        "required": True,
                        "options": [],
                        "correct_option": None,
                        "evaluation": "PARTICIPATION",
                        "preserve_freehand": True,
                        "automatic_snapping": False
                    },
                    {
                        "id": str(uuid5(ROADMAP_ID, "act:wu:quiz:pinyin")),
                        "kind": "QUIZ",
                        "prompt": "Chọn Pinyin của 五 (số năm).",
                        "options": ["wǔ", "wù", "wú"],
                        "correct_option": 0,
                        "repetitions": 1,
                        "required": True,
                        "evaluation": "EXACT_CHOICE",
                        "preserve_freehand": True,
                        "automatic_snapping": False
                    },
                    {
                        "id": str(uuid5(ROADMAP_ID, "act:wu:quiz:meaning")),
                        "kind": "QUIZ",
                        "prompt": "Chọn nghĩa của 五 (wǔ).",
                        "options": ["số năm", "số một", "số tám"],
                        "correct_option": 0,
                        "repetitions": 1,
                        "required": True,
                        "evaluation": "EXACT_CHOICE",
                        "preserve_freehand": True,
                        "automatic_snapping": False
                    }
                ]
            }
        },
        {
            "id": str(uuid5(ROADMAP_ID, "node:ba")),
            "title": "八",
            "section": "hsk-0",
            "position": 2,
            "node_type": "NEW_WORD",
            "visual": {},
            "lesson": {
                "schema_version": 1,
                "vocabulary": [{"vocabulary_id": str(BA_ID), "content_version": 1}],
                "audio": {"status": "UNAVAILABLE", "required": False, "asset_id": None, "text": None},
                "stroke_order": {"status": "UNAVAILABLE", "required": False, "asset_id": None, "text": None},
                "notes": {
                    "status": "AVAILABLE",
                    "required": False,
                    "asset_id": None,
                    "text": "Mẹo nhớ: bā đọc gần giống 'bát' (bỏ chữ t) -> nhớ ngay là số 8! Chữ gồm 2 nét xòe ra hai bên tựa như ria mép chú mèo."
                },
                "components": [
                    {
                        "character_position": 0,
                        "component": "八",
                        "role": "STRUCTURAL",
                        "explanation": {
                            "status": "AVAILABLE",
                            "required": False,
                            "asset_id": None,
                            "text": "Chữ 八 gồm 2 nét phẩy và mác xòe ra hai bên tựa như hai cánh cổng mở."
                        }
                    }
                ],
                "examples": {
                    "status": "AVAILABLE",
                    "required": False,
                    "asset_id": None,
                    "text": "Điền từ thích hợp vào chỗ trống:\n... > 五 (8 > 5)"
                },
                "activities": [
                    {
                        "id": str(uuid5(ROADMAP_ID, "act:ba:intro")),
                        "kind": "INTRODUCTION",
                        "prompt": "Đọc chữ Hán, Pinyin và nghĩa tiếng Việt.",
                        "repetitions": 1,
                        "required": True,
                        "options": [],
                        "correct_option": None,
                        "evaluation": "PARTICIPATION",
                        "preserve_freehand": True,
                        "automatic_snapping": False
                    },
                    {
                        "id": str(uuid5(ROADMAP_ID, "act:ba:stroke")),
                        "kind": "STROKE_ORDER",
                        "prompt": "Quan sát thứ tự nét của chữ 八.",
                        "repetitions": 1,
                        "required": True,
                        "options": [],
                        "correct_option": None,
                        "evaluation": "PARTICIPATION",
                        "preserve_freehand": True,
                        "automatic_snapping": False
                    },
                    {
                        "id": str(uuid5(ROADMAP_ID, "act:ba:handwriting")),
                        "kind": "HANDWRITING",
                        "prompt": "Tập viết chữ 八 trên ô 田字格.",
                        "repetitions": 1,
                        "required": True,
                        "options": [],
                        "correct_option": None,
                        "evaluation": "PARTICIPATION",
                        "preserve_freehand": True,
                        "automatic_snapping": False
                    },
                    {
                        "id": str(uuid5(ROADMAP_ID, "act:ba:pronunciation")),
                        "kind": "PRONUNCIATION",
                        "prompt": "Luyện phát âm chữ 八 (bā).",
                        "repetitions": 1,
                        "required": True,
                        "options": [],
                        "correct_option": None,
                        "evaluation": "PARTICIPATION",
                        "preserve_freehand": True,
                        "automatic_snapping": False
                    },
                    {
                        "id": str(uuid5(ROADMAP_ID, "act:ba:quiz:pinyin")),
                        "kind": "QUIZ",
                        "prompt": "Chọn Pinyin của 八 (số tám).",
                        "options": ["bā", "bá", "bǎ"],
                        "correct_option": 0,
                        "repetitions": 1,
                        "required": True,
                        "evaluation": "EXACT_CHOICE",
                        "preserve_freehand": True,
                        "automatic_snapping": False
                    },
                    {
                        "id": str(uuid5(ROADMAP_ID, "act:ba:quiz:meaning")),
                        "kind": "QUIZ",
                        "prompt": "Chọn nghĩa của 八 (bā).",
                        "options": ["số tám", "số năm", "số một"],
                        "correct_option": 0,
                        "repetitions": 1,
                        "required": True,
                        "evaluation": "EXACT_CHOICE",
                        "preserve_freehand": True,
                        "automatic_snapping": False
                    }
                ]
            }
        },
        {
            "id": str(uuid5(ROADMAP_ID, "node:review")),
            "title": "Ôn tập",
            "section": "hsk-0",
            "position": 3,
            "node_type": "REVIEW",
            "visual": {},
            "lesson": {
                "schema_version": 1,
                "vocabulary": [
                    {"vocabulary_id": str(YI_ID), "content_version": 1},
                    {"vocabulary_id": str(WU_ID), "content_version": 1},
                    {"vocabulary_id": str(BA_ID), "content_version": 1}
                ],
                "audio": {"status": "UNAVAILABLE", "required": False, "asset_id": None, "text": None},
                "stroke_order": {"status": "UNAVAILABLE", "required": False, "asset_id": None, "text": None},
                "notes": {"status": "UNAVAILABLE", "required": False, "asset_id": None, "text": None},
                "components": [],
                "examples": {"status": "UNAVAILABLE", "required": False, "asset_id": None, "text": None},
                "activities": [
                    {
                        "id": str(uuid5(ROADMAP_ID, "act:rev:intro")),
                        "kind": "INTRODUCTION",
                        "prompt": "Đọc và ôn lại các chữ số đã học.",
                        "repetitions": 1,
                        "required": False,
                        "options": [],
                        "correct_option": None,
                        "evaluation": "PARTICIPATION",
                        "preserve_freehand": True,
                        "automatic_snapping": False
                    },
                    {
                        "id": str(uuid5(ROADMAP_ID, "act:rev:q1")),
                        "kind": "QUIZ",
                        "prompt": "Chọn chữ Hán có nghĩa: số một.",
                        "options": ["一", "五", "八"],
                        "correct_option": 0,
                        "repetitions": 1,
                        "required": True,
                        "evaluation": "EXACT_CHOICE",
                        "preserve_freehand": True,
                        "automatic_snapping": False
                    },
                    {
                        "id": str(uuid5(ROADMAP_ID, "act:rev:q2")),
                        "kind": "QUIZ",
                        "prompt": "Chọn chữ Hán có nghĩa: số năm.",
                        "options": ["五", "一", "八"],
                        "correct_option": 0,
                        "repetitions": 1,
                        "required": True,
                        "evaluation": "EXACT_CHOICE",
                        "preserve_freehand": True,
                        "automatic_snapping": False
                    },
                    {
                        "id": str(uuid5(ROADMAP_ID, "act:rev:q3")),
                        "kind": "QUIZ",
                        "prompt": "Chọn chữ Hán có nghĩa: số tám.",
                        "options": ["八", "一", "五"],
                        "correct_option": 0,
                        "repetitions": 1,
                        "required": True,
                        "evaluation": "EXACT_CHOICE",
                        "preserve_freehand": True,
                        "automatic_snapping": False
                    }
                ]
            }
        }
    ]


async def deploy():
    nodes_def = make_nodes_definition()
    version_number = 5
    version_id = uuid5(ROADMAP_ID, str(version_number))
    now = datetime.now(UTC)

    roadmap_def = {
        "schema_version": 1,
        "id": str(ROADMAP_ID),
        "code": "hsk-0",
        "version": version_number,
        "title": "HSK 0 — Số đếm cơ bản (一, 五, 八)",
        "review_interval": 3,
        "allow_review_skip": False,
        "rewards": {"new_word": 10, "review": 15},
        "nodes": nodes_def
    }

    async with session_factory() as session, session.begin():
        # 1. Insert or update RoadmapVersion 5 as DRAFT first
        existing_rv = await session.get(RoadmapVersion, version_id)
        if not existing_rv:
            session.add(RoadmapVersion(
                id=version_id,
                roadmap_id=ROADMAP_ID,
                version=version_number,
                title=roadmap_def["title"],
                status="DRAFT",
                definition=roadmap_def,
                published_at=None,
                created_at=now
            ))
            await session.flush()

        # 2. For each node, create RoadmapNode (identity), Lesson, LessonVersion (DRAFT), RoadmapNodeVersion, RoadmapVocabulary
        lesson_version_ids = []
        for node_dict in nodes_def:
            node_id = UUID(node_dict["id"])
            pos = node_dict["position"]
            node_type = node_dict["node_type"]
            title = node_dict["title"]
            vocab_refs = node_dict["lesson"]["vocabulary"]
            primary_vocab_id = UUID(vocab_refs[0]["vocabulary_id"]) if node_type == "NEW_WORD" else None

            # Identity
            existing_identity = await session.get(RoadmapNode, node_id)
            if not existing_identity:
                session.add(RoadmapNode(
                    id=node_id,
                    roadmap_id=ROADMAP_ID,
                    node_type=node_type,
                    vocabulary_id=primary_vocab_id
                ))
                await session.flush()

            # Lesson
            lesson_id = node_id
            existing_lesson = await session.get(Lesson, lesson_id)
            if not existing_lesson:
                session.add(Lesson(
                    id=lesson_id,
                    title=title,
                    lesson_type="VOCABULARY" if node_type == "NEW_WORD" else "REVIEW",
                    lesson_order=10 + pos,
                    code=f"roadmap-v5-{pos}"
                ))
                await session.flush()

            # LessonVersion as DRAFT
            lesson_ver_id = uuid5(version_id, f"lesson:{pos}")
            lesson_version_ids.append(lesson_ver_id)
            existing_lv = await session.get(LessonVersion, lesson_ver_id)
            if not existing_lv:
                session.add(LessonVersion(
                    id=lesson_ver_id,
                    lesson_id=lesson_id,
                    version=version_number,
                    title=title,
                    template_version_id=TEMPLATE_VERSION_ID,
                    status="DRAFT",
                    published_at=None,
                    created_at=now,
                    engine_definition=node_dict
                ))
                await session.flush()

            # RoadmapNodeVersion (roadmap_nodes)
            node_ver_id = uuid5(version_id, f"node:{pos}")
            existing_nv = await session.get(RoadmapNodeVersion, node_ver_id)
            if not existing_nv:
                session.add(RoadmapNodeVersion(
                    id=node_ver_id,
                    roadmap_version_id=version_id,
                    node_id=node_id,
                    position=pos,
                    lesson_version_id=lesson_ver_id
                ))
                await session.flush()

            # RoadmapVocabulary
            for vref in vocab_refs:
                vid = UUID(vref["vocabulary_id"])
                cver = vref["content_version"]
                existing_rvoc = await session.get(RoadmapVocabulary, (node_ver_id, vid))
                if not existing_rvoc:
                    session.add(RoadmapVocabulary(
                        node_version_id=node_ver_id,
                        vocabulary_id=vid,
                        content_version=cver
                    ))
            await session.flush()

        # 3. Publish LessonVersions
        for lvid in lesson_version_ids:
            lv = await session.get(LessonVersion, lvid)
            if lv.status != "PUBLISHED":
                lv.status = "PUBLISHED"
                lv.published_at = now
                lv.bundle_asset_id = UUID("bf2f7aee-7c83-46d8-970e-332f990ac020")
        await session.flush()

        # 4. Publish RoadmapVersion 5
        rv = await session.get(RoadmapVersion, version_id)
        if rv.status != "PUBLISHED":
            rv.status = "PUBLISHED"
            rv.published_at = now
            rv.bundle_asset_id = UUID("3da2d9ed-47d7-4739-a21b-4671f6aed1a5")
        await session.flush()

        # 4. Update Roadmap active_version_id
        roadmap = await session.get(Roadmap, ROADMAP_ID)
        roadmap.active_version_id = version_id
        await session.flush()

    print("Successfully deployed HSK 0 Version 5:", version_id)

    # 5. Build Android Payloads JSON for client tests / offline
    # In Android, RoadmapLessonDto:
    # {"definition": NodeDefinition, "vocabulary": [CuratedVocabularyDto], "node_version_id": str, "lesson_version_id": str}
    import copy
    async with session_factory() as session:
        word_cache = {}
        for vid, target_char, pinyin_char, ex_text in [
            (YI_ID, "一", "yī", None),
            (WU_ID, "五", "wǔ", "Điền từ thích hợp vào chỗ trống:\n... > 一 (5 > 1)"),
            (BA_ID, "八", "bā", "Điền từ thích hợp vào chỗ trống:\n... > 五 (8 > 5)")
        ]:
            cv = await session.get(CuratedVocabulary, vid)
            rev = await session.get(VocabularyRevision, (vid, 1))
            record = rev.payload
            exs = []
            if ex_text:
                exs.append({
                    "simplified": target_char,
                    "pinyin": pinyin_char,
                    "vietnamese": ex_text
                })
            word_cache[vid] = {
                "vocabulary_id": str(vid),
                "simplified": cv.simplified,
                "pinyin": cv.pinyin,
                "pinyin_numbered": record.get("pinyin_numbered", ""),
                "sino_vietnamese": cv.sino_vietnamese,
                "vietnamese_meanings": record.get("vietnamese_meanings", []),
                "content_version": 1,
                "examples": exs
            }

        payloads = []
        for node_dict in nodes_def:
            pos = node_dict["position"]
            node_ver_id = str(uuid5(version_id, f"node:{pos}"))
            lesson_ver_id = str(uuid5(version_id, f"lesson:{pos}"))
            vocab_list = [copy.deepcopy(word_cache[UUID(vref["vocabulary_id"])]) for vref in node_dict["lesson"]["vocabulary"]]

            client_def = copy.deepcopy(node_dict)
            for act in client_def["lesson"]["activities"]:
                act.pop("correct_option", None)

            payloads.append({
                "definition": client_def,
                "vocabulary": vocab_list,
                "node_version_id": node_ver_id,
                "lesson_version_id": lesson_ver_id
            })

        with open("android/app/src/test/resources/hsk0-lessons.json", "w", encoding="utf-8") as f:
            json.dump(payloads, f, ensure_ascii=False)
        with open("android/app/src/androidTest/assets/hsk0-lessons.json", "w", encoding="utf-8") as f:
            json.dump(payloads, f, ensure_ascii=False)
        print("Updated Android hsk0-lessons.json without answer keys, exact words match")


if __name__ == "__main__":
    asyncio.run(deploy(), loop_factory=lambda: asyncio.SelectorEventLoop(selectors.SelectSelector()))
