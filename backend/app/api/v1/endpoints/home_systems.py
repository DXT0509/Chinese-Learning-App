from typing import Annotated
from uuid import UUID

from fastapi import APIRouter, Depends, Query

from app.dependencies.authentication import Database, current_user_id
from app.schemas.home_systems import (
    AddXpIn,
    CheckInDayOut,
    CheckInMonthOut,
    CheckInResultOut,
    GoldBalanceOut,
    GoldMutationIn,
    GoldSpendOut,
    GoldTransactionOut,
    HomeStateOut,
    LevelStateOut,
    LevelUpResultOut,
    StreakDisplayOut,
    StreakRecordOut,
)
from app.services.home_systems import HomeSystemsService

router = APIRouter(prefix="/me", tags=["home systems"])
Owner = Annotated[UUID, Depends(current_user_id)]
TzOffset = Annotated[int, Query(ge=-720, le=840)]


@router.get("/home", response_model=HomeStateOut)
async def home_state(owner: Owner, session: Database, tz_offset_minutes: TzOffset = 0):
    return await HomeSystemsService(session).get_home_state(owner, tz_offset_minutes)


@router.get("/level", response_model=LevelStateOut)
async def level_state(owner: Owner, session: Database):
    return await HomeSystemsService(session).get_level(owner)


@router.post("/level/xp", response_model=LevelUpResultOut)
async def add_xp(body: AddXpIn, owner: Owner, session: Database):
    return await HomeSystemsService(session).add_xp(owner, body.amount, body.session_id)


@router.get("/streak", response_model=StreakDisplayOut)
async def streak_display(owner: Owner, session: Database, tz_offset_minutes: TzOffset = 0):
    return await HomeSystemsService(session).get_streak(owner, tz_offset_minutes)


@router.post("/streak/activity", response_model=StreakRecordOut)
async def record_streak_activity(
    owner: Owner, session: Database, tz_offset_minutes: TzOffset = 0
):
    return await HomeSystemsService(session).record_activity(owner, tz_offset_minutes)


@router.get("/gold", response_model=GoldBalanceOut)
async def gold_balance(owner: Owner, session: Database):
    return await HomeSystemsService(session).get_gold_balance(owner)


@router.get("/gold/transactions", response_model=list[GoldTransactionOut])
async def gold_transactions(owner: Owner, session: Database):
    return await HomeSystemsService(session).list_gold_transactions(owner)


@router.post("/gold/add", response_model=GoldBalanceOut)
async def add_gold(body: GoldMutationIn, owner: Owner, session: Database):
    return await HomeSystemsService(session).add_gold(owner, body.amount, body.reason)


@router.post("/gold/spend", response_model=GoldSpendOut)
async def spend_gold(body: GoldMutationIn, owner: Owner, session: Database):
    return await HomeSystemsService(session).spend_gold(owner, body.amount, body.reason)


@router.get("/check-in/week", response_model=list[CheckInDayOut])
async def check_in_week(owner: Owner, session: Database, tz_offset_minutes: TzOffset = 0):
    return await HomeSystemsService(session).get_check_in_week(owner, tz_offset_minutes)


@router.get("/check-in/month", response_model=CheckInMonthOut)
async def check_in_month(
    owner: Owner,
    session: Database,
    year: int = Query(ge=2000, le=2100),
    month: int = Query(ge=1, le=12),
    tz_offset_minutes: TzOffset = 0,
):
    return await HomeSystemsService(session).get_check_in_month(
        owner, year, month, tz_offset_minutes
    )


@router.post("/check-in", response_model=CheckInResultOut)
async def check_in_today(owner: Owner, session: Database, tz_offset_minutes: TzOffset = 0):
    return await HomeSystemsService(session).check_in_today(owner, tz_offset_minutes)
