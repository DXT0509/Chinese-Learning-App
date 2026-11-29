"""User-scoped home progression models: level/XP, streak, gold ledger, and check-ins."""

from datetime import date, datetime
from uuid import UUID, uuid4

from sqlalchemy import (
    CheckConstraint,
    Date,
    DateTime,
    ForeignKey,
    Integer,
    String,
    Uuid,
    func,
)
from sqlalchemy.orm import Mapped, mapped_column

from app.core.database import Base
from app.models.learning import CreatedAt


class UserLevelProgress(Base):
    __tablename__ = "user_level_progress"
    __table_args__ = (CheckConstraint("total_xp >= 0", name="non_negative_total_xp"),)

    user_id: Mapped[UUID] = mapped_column(
        ForeignKey("users.id", ondelete="CASCADE"), primary_key=True
    )
    total_xp: Mapped[int] = mapped_column(Integer, default=0, server_default="0")
    updated_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), server_default=func.now(), onupdate=func.now()
    )


class UserXpSession(CreatedAt, Base):
    __tablename__ = "user_xp_sessions"
    __table_args__ = (CheckConstraint("amount > 0", name="positive_xp_amount"),)

    user_id: Mapped[UUID] = mapped_column(
        ForeignKey("users.id", ondelete="CASCADE"), primary_key=True
    )
    session_id: Mapped[str] = mapped_column(String(128), primary_key=True)
    amount: Mapped[int] = mapped_column(Integer)


class UserStreakState(Base):
    __tablename__ = "user_streak_states"
    __table_args__ = (
        CheckConstraint("current_streak >= 0", name="non_negative_current_streak"),
        CheckConstraint("longest_streak >= 0", name="non_negative_longest_streak"),
    )

    user_id: Mapped[UUID] = mapped_column(
        ForeignKey("users.id", ondelete="CASCADE"), primary_key=True
    )
    current_streak: Mapped[int] = mapped_column(Integer, default=0, server_default="0")
    longest_streak: Mapped[int] = mapped_column(Integer, default=0, server_default="0")
    last_active_date: Mapped[date | None] = mapped_column(Date, nullable=True)
    updated_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), server_default=func.now(), onupdate=func.now()
    )


class UserGoldTransaction(CreatedAt, Base):
    __tablename__ = "user_gold_transactions"
    __table_args__ = (CheckConstraint("amount != 0", name="non_zero_gold_amount"),)

    id: Mapped[UUID] = mapped_column(Uuid, primary_key=True, default=uuid4)
    user_id: Mapped[UUID] = mapped_column(
        ForeignKey("users.id", ondelete="CASCADE"), index=True
    )
    amount: Mapped[int] = mapped_column(Integer)
    reason: Mapped[str] = mapped_column(String(32))


class UserCheckInDate(CreatedAt, Base):
    __tablename__ = "user_check_in_dates"

    user_id: Mapped[UUID] = mapped_column(
        ForeignKey("users.id", ondelete="CASCADE"), primary_key=True
    )
    check_in_date: Mapped[date] = mapped_column(Date, primary_key=True)


class UserActivityDayLog(CreatedAt, Base):
    __tablename__ = "user_activity_day_logs"

    user_id: Mapped[UUID] = mapped_column(
        ForeignKey("users.id", ondelete="CASCADE"), primary_key=True
    )
    activity_date: Mapped[date] = mapped_column(Date, primary_key=True)
