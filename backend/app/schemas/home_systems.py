from datetime import date, datetime
from enum import StrEnum
from uuid import UUID

from pydantic import BaseModel, Field


class GoldReasonEnum(StrEnum):
    CHECK_IN = "CHECK_IN"
    OTHER = "OTHER"


class CheckInDayStateEnum(StrEnum):
    CHECKED = "CHECKED"
    MISSED = "MISSED"
    TODAY_AVAILABLE = "TODAY_AVAILABLE"
    TODAY_DONE = "TODAY_DONE"
    FUTURE = "FUTURE"


class CheckInStatusEnum(StrEnum):
    CHECKED_IN = "CHECKED_IN"
    ALREADY_CHECKED_IN = "ALREADY_CHECKED_IN"
    REJECTED_CLOCK_ROLLBACK = "REJECTED_CLOCK_ROLLBACK"


class LevelStateOut(BaseModel):
    level: int
    xp_into_level: int
    xp_needed: int
    total_xp: int


class AddXpIn(BaseModel):
    amount: int = Field(ge=0)
    session_id: str = Field(min_length=1, max_length=128)


class LevelUpResultOut(BaseModel):
    old_level: int
    new_level: int
    leveled_up: bool
    level_state: LevelStateOut


class StreakDisplayOut(BaseModel):
    count: int
    is_active_today: bool
    current_streak: int
    longest_streak: int
    last_active_date: date | None
    active_days_count: int = 0


class StreakRecordOut(BaseModel):
    old_streak: int
    new_streak: int
    incremented: bool
    display: StreakDisplayOut


class GoldTransactionOut(BaseModel):
    id: UUID
    amount: int
    reason: GoldReasonEnum
    created_at: datetime


class GoldBalanceOut(BaseModel):
    balance: int


class GoldMutationIn(BaseModel):
    amount: int = Field(gt=0)
    reason: GoldReasonEnum = GoldReasonEnum.OTHER


class GoldSpendOut(BaseModel):
    success: bool
    balance: int


class CheckInDayOut(BaseModel):
    date: date
    state: CheckInDayStateEnum


class CheckInMonthOut(BaseModel):
    year: int
    month: int
    today: date
    account_created_date: date
    checked_dates: list[date]
    gold_received: int


class CheckInResultOut(BaseModel):
    status: CheckInStatusEnum
    date: date
    gold_awarded: int
    latest_check_in: date | None = None
    balance: int
    week: list[CheckInDayOut]


class HomeStateOut(BaseModel):
    level: LevelStateOut
    streak: StreakDisplayOut
    gold_balance: int
    check_in_week: list[CheckInDayOut]
    completed_lessons_count: int = 0
