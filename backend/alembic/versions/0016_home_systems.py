"""Home progression systems: level/XP, streak, gold ledger, and daily check-in."""

import sqlalchemy as sa

from alembic import op

revision = "0016_home_systems"
down_revision = "0015_roadmap_engine"
branch_labels = None
depends_on = None


def upgrade():
    op.create_table(
        "user_level_progress",
        sa.Column("user_id", sa.Uuid(), nullable=False),
        sa.Column("total_xp", sa.Integer(), server_default="0", nullable=False),
        sa.Column(
            "updated_at",
            sa.DateTime(timezone=True),
            server_default=sa.text("now()"),
            nullable=False,
        ),
        sa.CheckConstraint("total_xp >= 0", name=op.f("ck_user_level_progress_non_negative_total_xp")),
        sa.ForeignKeyConstraint(
            ["user_id"],
            ["users.id"],
            name=op.f("fk_user_level_progress_user_id_users"),
            ondelete="CASCADE",
        ),
        sa.PrimaryKeyConstraint("user_id", name=op.f("pk_user_level_progress")),
    )

    op.create_table(
        "user_xp_sessions",
        sa.Column("user_id", sa.Uuid(), nullable=False),
        sa.Column("session_id", sa.String(length=128), nullable=False),
        sa.Column("amount", sa.Integer(), nullable=False),
        sa.Column(
            "created_at",
            sa.DateTime(timezone=True),
            server_default=sa.text("now()"),
            nullable=False,
        ),
        sa.CheckConstraint("amount > 0", name=op.f("ck_user_xp_sessions_positive_xp_amount")),
        sa.ForeignKeyConstraint(
            ["user_id"],
            ["users.id"],
            name=op.f("fk_user_xp_sessions_user_id_users"),
            ondelete="CASCADE",
        ),
        sa.PrimaryKeyConstraint("user_id", "session_id", name=op.f("pk_user_xp_sessions")),
    )

    op.create_table(
        "user_streak_states",
        sa.Column("user_id", sa.Uuid(), nullable=False),
        sa.Column("current_streak", sa.Integer(), server_default="0", nullable=False),
        sa.Column("longest_streak", sa.Integer(), server_default="0", nullable=False),
        sa.Column("last_active_date", sa.Date(), nullable=True),
        sa.Column(
            "updated_at",
            sa.DateTime(timezone=True),
            server_default=sa.text("now()"),
            nullable=False,
        ),
        sa.CheckConstraint(
            "current_streak >= 0",
            name=op.f("ck_user_streak_states_non_negative_current_streak"),
        ),
        sa.CheckConstraint(
            "longest_streak >= 0",
            name=op.f("ck_user_streak_states_non_negative_longest_streak"),
        ),
        sa.ForeignKeyConstraint(
            ["user_id"],
            ["users.id"],
            name=op.f("fk_user_streak_states_user_id_users"),
            ondelete="CASCADE",
        ),
        sa.PrimaryKeyConstraint("user_id", name=op.f("pk_user_streak_states")),
    )

    op.create_table(
        "user_gold_transactions",
        sa.Column("id", sa.Uuid(), nullable=False),
        sa.Column("user_id", sa.Uuid(), nullable=False),
        sa.Column("amount", sa.Integer(), nullable=False),
        sa.Column("reason", sa.String(length=32), nullable=False),
        sa.Column(
            "created_at",
            sa.DateTime(timezone=True),
            server_default=sa.text("now()"),
            nullable=False,
        ),
        sa.CheckConstraint("amount != 0", name=op.f("ck_user_gold_transactions_non_zero_gold_amount")),
        sa.ForeignKeyConstraint(
            ["user_id"],
            ["users.id"],
            name=op.f("fk_user_gold_transactions_user_id_users"),
            ondelete="CASCADE",
        ),
        sa.PrimaryKeyConstraint("id", name=op.f("pk_user_gold_transactions")),
    )
    op.create_index(
        op.f("ix_user_gold_transactions_user_id"),
        "user_gold_transactions",
        ["user_id"],
        unique=False,
    )

    op.create_table(
        "user_check_in_dates",
        sa.Column("user_id", sa.Uuid(), nullable=False),
        sa.Column("check_in_date", sa.Date(), nullable=False),
        sa.Column(
            "created_at",
            sa.DateTime(timezone=True),
            server_default=sa.text("now()"),
            nullable=False,
        ),
        sa.ForeignKeyConstraint(
            ["user_id"],
            ["users.id"],
            name=op.f("fk_user_check_in_dates_user_id_users"),
            ondelete="CASCADE",
        ),
        sa.PrimaryKeyConstraint("user_id", "check_in_date", name=op.f("pk_user_check_in_dates")),
    )


def downgrade():
    op.drop_table("user_check_in_dates")
    op.drop_index(op.f("ix_user_gold_transactions_user_id"), table_name="user_gold_transactions")
    op.drop_table("user_gold_transactions")
    op.drop_table("user_streak_states")
    op.drop_table("user_xp_sessions")
    op.drop_table("user_level_progress")
