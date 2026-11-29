from datetime import UTC, date, datetime

import httpx
import pytest

from app.main import create_app
from app.models.home_systems import UserStreakState
from app.services.home_systems import (
    HomeSystemsService,
    level_from_total_xp,
    local_date_for_offset,
    xp_to_next,
)


def test_level_progression_math():
    assert xp_to_next(1) == 200
    assert xp_to_next(2) == 250
    assert xp_to_next(3) == 300

    lvl1 = level_from_total_xp(0)
    assert (lvl1.level, lvl1.xp_into_level, lvl1.xp_needed) == (1, 0, 200)

    lvl2 = level_from_total_xp(200)
    assert (lvl2.level, lvl2.xp_into_level, lvl2.xp_needed) == (2, 0, 250)

    lvl3 = level_from_total_xp(570)
    assert (lvl3.level, lvl3.xp_into_level, lvl3.xp_needed) == (3, 120, 300)

    lvl3_after_90 = level_from_total_xp(660)
    assert (lvl3_after_90.level, lvl3_after_90.xp_into_level, lvl3_after_90.xp_needed) == (
        3,
        210,
        300,
    )


def test_local_date_for_offset_respects_midnight_boundary():
    utc_time = datetime(2026, 11, 29, 17, 30, tzinfo=UTC)  # 00:30 on Nov 30 in UTC+7
    assert local_date_for_offset(utc_time, 420) == date(2026, 11, 30)
    assert local_date_for_offset(utc_time, 0) == date(2026, 11, 29)


def test_streak_display_rules():
    today = date(2026, 11, 29)
    empty = HomeSystemsService._to_streak_display(None, today)
    assert (empty.count, empty.is_active_today) == (0, False)

    active_today = UserStreakState(
        current_streak=3, longest_streak=5, last_active_date=date(2026, 11, 29)
    )
    d1 = HomeSystemsService._to_streak_display(active_today, today)
    assert (d1.count, d1.is_active_today) == (3, True)

    pending_yesterday = UserStreakState(
        current_streak=3, longest_streak=5, last_active_date=date(2026, 11, 28)
    )
    d2 = HomeSystemsService._to_streak_display(pending_yesterday, today)
    assert (d2.count, d2.is_active_today) == (3, False)

    broken = UserStreakState(
        current_streak=3, longest_streak=5, last_active_date=date(2026, 11, 27)
    )
    d3 = HomeSystemsService._to_streak_display(broken, today)
    assert (d3.count, d3.is_active_today) == (0, False)


@pytest.mark.asyncio
async def test_home_endpoints_require_authentication():
    app = create_app()
    async with httpx.AsyncClient(
        transport=httpx.ASGITransport(app=app), base_url="http://test"
    ) as client:
        for method, path in [
            ("GET", "/api/v1/me/home"),
            ("GET", "/api/v1/me/level"),
            ("POST", "/api/v1/me/level/xp"),
            ("GET", "/api/v1/me/streak"),
            ("POST", "/api/v1/me/streak/activity"),
            ("GET", "/api/v1/me/gold"),
            ("POST", "/api/v1/me/check-in"),
        ]:
            resp = await client.request(method, path)
            assert resp.status_code == 401
