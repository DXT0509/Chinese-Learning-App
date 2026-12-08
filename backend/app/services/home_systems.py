import calendar
from collections.abc import Callable
from datetime import UTC, date, datetime, timedelta
from uuid import UUID

from sqlalchemy import func, select
from sqlalchemy.dialects.postgresql import insert as pg_insert
from sqlalchemy.ext.asyncio import AsyncSession

from app.models.home_systems import (
    UserActivityDayLog,
    UserCheckInDate,
    UserGoldTransaction,
    UserLevelProgress,
    UserStreakState,
    UserXpSession,
)
from app.models.learning import User
from app.models.roadmap import NodeProgress
from app.schemas.home_systems import (
    CheckInDayOut,
    CheckInDayStateEnum,
    CheckInMonthOut,
    CheckInResultOut,
    CheckInStatusEnum,
    GoldBalanceOut,
    GoldReasonEnum,
    GoldSpendOut,
    GoldTransactionOut,
    HomeStateOut,
    LevelStateOut,
    LevelUpResultOut,
    StreakDisplayOut,
    StreakRecordOut,
)

INITIAL_LEVEL = 1
BASE_XP_TO_NEXT = 200
XP_INCREMENT_PER_LEVEL = 50
CHECK_IN_GOLD = 200


def xp_to_next(level: int) -> int:
    if level < INITIAL_LEVEL:
        raise ValueError(f"Level must be >= {INITIAL_LEVEL}, got {level}")
    return BASE_XP_TO_NEXT + XP_INCREMENT_PER_LEVEL * (level - INITIAL_LEVEL)


def level_from_total_xp(total_xp: int) -> LevelStateOut:
    total = max(0, total_xp)
    remaining = total
    level = INITIAL_LEVEL
    while True:
        needed = xp_to_next(level)
        if remaining < needed:
            return LevelStateOut(
                level=level,
                xp_into_level=remaining,
                xp_needed=needed,
                total_xp=total,
            )
        remaining -= needed
        level += 1


def local_date_for_offset(now_utc: datetime, tz_offset_minutes: int) -> date:
    clamped_offset = max(-720, min(840, tz_offset_minutes))
    return (now_utc + timedelta(minutes=clamped_offset)).date()


class HomeSystemsService:
    def __init__(
        self,
        session: AsyncSession,
        now_provider: Callable[[], datetime] = lambda: datetime.now(UTC),
    ):
        self.session = session
        self.now_provider = now_provider

    async def _lock_user(self, user_id: UUID) -> None:
        await self.session.execute(select(User.id).where(User.id == user_id).with_for_update())

    async def get_home_state(self, user_id: UUID, tz_offset_minutes: int) -> HomeStateOut:
        level = await self.get_level(user_id)
        streak = await self.get_streak(user_id, tz_offset_minutes)
        gold_balance = (await self.get_gold_balance(user_id)).balance
        week = await self.get_check_in_week(user_id, tz_offset_minutes)
        completed_lessons_count = await self._count_completed_lessons(user_id)
        return HomeStateOut(
            level=level,
            streak=streak,
            gold_balance=gold_balance,
            check_in_week=week,
            completed_lessons_count=completed_lessons_count,
        )

    async def _count_completed_lessons(self, user_id: UUID) -> int:
        count = await self.session.scalar(
            select(func.count()).where(
                NodeProgress.user_id == user_id,
                NodeProgress.status.in_(["COMPLETED", "SKIPPED"]),
            )
        )
        return int(count or 0)

    async def _count_active_days(self, user_id: UUID) -> int:
        count = await self.session.scalar(
            select(func.count()).where(UserActivityDayLog.user_id == user_id)
        )
        return int(count or 0)

    async def _log_activity_day(self, user_id: UUID, activity_date: date) -> None:
        stmt = (
            pg_insert(UserActivityDayLog)
            .values(user_id=user_id, activity_date=activity_date)
            .on_conflict_do_nothing(index_elements=["user_id", "activity_date"])
        )
        await self.session.execute(stmt)

    async def get_level(self, user_id: UUID) -> LevelStateOut:
        total_xp = await self.session.scalar(
            select(UserLevelProgress.total_xp).where(UserLevelProgress.user_id == user_id)
        )
        return level_from_total_xp(total_xp or 0)

    async def add_xp(self, user_id: UUID, amount: int, session_id: str) -> LevelUpResultOut:
        normalized_session = session_id.strip()
        if not normalized_session:
            raise ValueError("session_id must not be blank")

        await self._lock_user(user_id)
        progress = await self.session.get(UserLevelProgress, user_id)
        current_total = progress.total_xp if progress else 0
        old_state = level_from_total_xp(current_total)

        if amount <= 0:
            await self.session.rollback()
            return LevelUpResultOut(
                old_level=old_state.level,
                new_level=old_state.level,
                leveled_up=False,
                level_state=old_state,
            )

        stmt = (
            pg_insert(UserXpSession)
            .values(user_id=user_id, session_id=normalized_session, amount=amount)
            .on_conflict_do_nothing(index_elements=["user_id", "session_id"])
            .returning(UserXpSession.session_id)
        )
        inserted = await self.session.scalar(stmt)
        if inserted is None:
            await self.session.rollback()
            return LevelUpResultOut(
                old_level=old_state.level,
                new_level=old_state.level,
                leveled_up=False,
                level_state=old_state,
            )

        new_total = current_total + amount
        if progress is None:
            self.session.add(UserLevelProgress(user_id=user_id, total_xp=new_total))
        else:
            progress.total_xp = new_total
        await self.session.commit()

        new_state = level_from_total_xp(new_total)
        return LevelUpResultOut(
            old_level=old_state.level,
            new_level=new_state.level,
            leveled_up=new_state.level > old_state.level,
            level_state=new_state,
        )

    async def get_streak(self, user_id: UUID, tz_offset_minutes: int) -> StreakDisplayOut:
        today = local_date_for_offset(self.now_provider(), tz_offset_minutes)
        state = await self.session.get(UserStreakState, user_id)
        active_days_count = await self._count_active_days(user_id)
        return self._to_streak_display(state, today, active_days_count)

    async def record_activity(self, user_id: UUID, tz_offset_minutes: int) -> StreakRecordOut:
        today = local_date_for_offset(self.now_provider(), tz_offset_minutes)
        await self._lock_user(user_id)
        state = await self.session.get(UserStreakState, user_id)
        last_active = state.last_active_date if state else None

        if last_active is not None and today < last_active:
            await self.session.rollback()
            active_days_count = await self._count_active_days(user_id)
            display = self._to_streak_display(state, today, active_days_count)
            return StreakRecordOut(
                old_streak=display.count,
                new_streak=display.count,
                incremented=False,
                display=display,
            )

        await self._log_activity_day(user_id, today)

        if last_active == today:
            await self.session.commit()
            active_days_count = await self._count_active_days(user_id)
            display = self._to_streak_display(state, today, active_days_count)
            return StreakRecordOut(
                old_streak=display.count,
                new_streak=display.count,
                incremented=False,
                display=display,
            )

        yesterday = today - timedelta(days=1)
        is_consecutive = last_active == yesterday
        displayed_old_streak = state.current_streak if (state and is_consecutive) else 0
        next_streak = (state.current_streak + 1) if (state and is_consecutive) else 1
        next_longest = max(state.longest_streak if state else 0, next_streak)

        if state is None:
            state = UserStreakState(
                user_id=user_id,
                current_streak=next_streak,
                longest_streak=next_longest,
                last_active_date=today,
            )
            self.session.add(state)
        else:
            state.current_streak = next_streak
            state.longest_streak = next_longest
            state.last_active_date = today

        await self.session.commit()
        active_days_count = await self._count_active_days(user_id)
        display = self._to_streak_display(state, today, active_days_count)
        return StreakRecordOut(
            old_streak=displayed_old_streak,
            new_streak=next_streak,
            incremented=True,
            display=display,
        )

    @staticmethod
    def _to_streak_display(
        state: UserStreakState | None, today: date, active_days_count: int = 0
    ) -> StreakDisplayOut:
        if state is None or state.last_active_date is None:
            return StreakDisplayOut(
                count=0,
                is_active_today=False,
                current_streak=0,
                longest_streak=0,
                last_active_date=None,
                active_days_count=active_days_count,
            )
        last_active = state.last_active_date
        yesterday = today - timedelta(days=1)
        if last_active == today:
            count, active_today = state.current_streak, True
        elif today < last_active:
            count, active_today = state.current_streak, False
        elif last_active == yesterday:
            count, active_today = state.current_streak, False
        else:
            count, active_today = 0, False
        return StreakDisplayOut(
            count=count,
            is_active_today=active_today,
            current_streak=state.current_streak,
            longest_streak=state.longest_streak,
            last_active_date=last_active,
            active_days_count=active_days_count,
        )

    async def get_gold_balance(self, user_id: UUID) -> GoldBalanceOut:
        balance = await self._current_gold_balance(user_id)
        return GoldBalanceOut(balance=balance)

    async def _current_gold_balance(self, user_id: UUID) -> int:
        balance = await self.session.scalar(
            select(func.coalesce(func.sum(UserGoldTransaction.amount), 0)).where(
                UserGoldTransaction.user_id == user_id
            )
        )
        return int(balance or 0)

    async def list_gold_transactions(self, user_id: UUID) -> list[GoldTransactionOut]:
        rows = (
            await self.session.scalars(
                select(UserGoldTransaction)
                .where(UserGoldTransaction.user_id == user_id)
                .order_by(UserGoldTransaction.created_at.asc(), UserGoldTransaction.id.asc())
            )
        ).all()
        return [
            GoldTransactionOut(
                id=row.id,
                amount=row.amount,
                reason=GoldReasonEnum(row.reason),
                created_at=row.created_at,
            )
            for row in rows
        ]

    async def add_gold(
        self, user_id: UUID, amount: int, reason: GoldReasonEnum
    ) -> GoldBalanceOut:
        if amount <= 0:
            raise ValueError("amount must be positive")
        await self._lock_user(user_id)
        self.session.add(
            UserGoldTransaction(user_id=user_id, amount=amount, reason=reason.value)
        )
        await self.session.commit()
        return GoldBalanceOut(balance=await self._current_gold_balance(user_id))

    async def spend_gold(
        self, user_id: UUID, amount: int, reason: GoldReasonEnum
    ) -> GoldSpendOut:
        if amount <= 0:
            raise ValueError("amount must be positive")
        await self._lock_user(user_id)
        balance = await self._current_gold_balance(user_id)
        if balance < amount:
            await self.session.rollback()
            return GoldSpendOut(success=False, balance=balance)
        self.session.add(
            UserGoldTransaction(user_id=user_id, amount=-amount, reason=reason.value)
        )
        await self.session.commit()
        return GoldSpendOut(success=True, balance=balance - amount)

    async def get_check_in_week(
        self, user_id: UUID, tz_offset_minutes: int
    ) -> list[CheckInDayOut]:
        today = local_date_for_offset(self.now_provider(), tz_offset_minutes)
        monday = today - timedelta(days=today.weekday())
        sunday = monday + timedelta(days=6)
        rows = (
            await self.session.scalars(
                select(UserCheckInDate.check_in_date).where(
                    UserCheckInDate.user_id == user_id,
                    UserCheckInDate.check_in_date >= monday,
                    UserCheckInDate.check_in_date <= sunday,
                )
            )
        ).all()
        checked_set = set(rows)
        result: list[CheckInDayOut] = []
        for offset in range(7):
            day = monday + timedelta(days=offset)
            if day < today:
                state = CheckInDayStateEnum.CHECKED if day in checked_set else CheckInDayStateEnum.MISSED
            elif day == today:
                state = (
                    CheckInDayStateEnum.TODAY_DONE
                    if day in checked_set
                    else CheckInDayStateEnum.TODAY_AVAILABLE
                )
            else:
                state = CheckInDayStateEnum.FUTURE
            result.append(CheckInDayOut(date=day, state=state))
        return result

    async def get_check_in_month(
        self, user_id: UUID, year: int, month: int, tz_offset_minutes: int
    ) -> CheckInMonthOut:
        clamped_offset = max(-720, min(840, tz_offset_minutes))
        today = local_date_for_offset(self.now_provider(), clamped_offset)
        user = await self.session.get(User, user_id)
        account_created_date = (
            local_date_for_offset(user.created_at, clamped_offset)
            if user is not None and user.created_at is not None
            else today
        )

        days_in_month = calendar.monthrange(year, month)[1]
        first_day = date(year, month, 1)
        last_day = date(year, month, days_in_month)

        checked_rows = (
            await self.session.scalars(
                select(UserCheckInDate.check_in_date)
                .where(
                    UserCheckInDate.user_id == user_id,
                    UserCheckInDate.check_in_date >= first_day,
                    UserCheckInDate.check_in_date <= last_day,
                )
                .order_by(UserCheckInDate.check_in_date.asc())
            )
        ).all()

        offset_delta = timedelta(minutes=clamped_offset)
        start_utc = datetime(year, month, 1, 0, 0, 0, tzinfo=UTC) - offset_delta
        if month == 12:
            next_month_start = datetime(year + 1, 1, 1, 0, 0, 0, tzinfo=UTC) - offset_delta
        else:
            next_month_start = datetime(year, month + 1, 1, 0, 0, 0, tzinfo=UTC) - offset_delta

        gold_received = await self.session.scalar(
            select(func.coalesce(func.sum(UserGoldTransaction.amount), 0)).where(
                UserGoldTransaction.user_id == user_id,
                UserGoldTransaction.reason == GoldReasonEnum.CHECK_IN.value,
                UserGoldTransaction.created_at >= start_utc,
                UserGoldTransaction.created_at < next_month_start,
            )
        )

        return CheckInMonthOut(
            year=year,
            month=month,
            today=today,
            account_created_date=account_created_date,
            checked_dates=list(checked_rows),
            gold_received=int(gold_received or 0),
        )

    async def check_in_today(
        self, user_id: UUID, tz_offset_minutes: int
    ) -> CheckInResultOut:
        today = local_date_for_offset(self.now_provider(), tz_offset_minutes)
        await self._lock_user(user_id)

        latest = await self.session.scalar(
            select(UserCheckInDate.check_in_date)
            .where(UserCheckInDate.user_id == user_id)
            .order_by(UserCheckInDate.check_in_date.desc())
            .limit(1)
        )
        if latest is not None and today < latest:
            await self.session.rollback()
            return CheckInResultOut(
                status=CheckInStatusEnum.REJECTED_CLOCK_ROLLBACK,
                date=today,
                gold_awarded=0,
                latest_check_in=latest,
                balance=await self._current_gold_balance(user_id),
                week=await self.get_check_in_week(user_id, tz_offset_minutes),
            )

        stmt = (
            pg_insert(UserCheckInDate)
            .values(user_id=user_id, check_in_date=today)
            .on_conflict_do_nothing(index_elements=["user_id", "check_in_date"])
            .returning(UserCheckInDate.check_in_date)
        )
        inserted = await self.session.scalar(stmt)
        if inserted is None:
            await self.session.rollback()
            return CheckInResultOut(
                status=CheckInStatusEnum.ALREADY_CHECKED_IN,
                date=today,
                gold_awarded=0,
                balance=await self._current_gold_balance(user_id),
                week=await self.get_check_in_week(user_id, tz_offset_minutes),
            )

        self.session.add(
            UserGoldTransaction(
                user_id=user_id,
                amount=CHECK_IN_GOLD,
                reason=GoldReasonEnum.CHECK_IN.value,
            )
        )
        await self.session.commit()

        return CheckInResultOut(
            status=CheckInStatusEnum.CHECKED_IN,
            date=today,
            gold_awarded=CHECK_IN_GOLD,
            balance=await self._current_gold_balance(user_id),
            week=await self.get_check_in_week(user_id, tz_offset_minutes),
        )
