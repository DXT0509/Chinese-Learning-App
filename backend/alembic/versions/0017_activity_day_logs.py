"""Activity day logs for counting unique active learning days."""

import sqlalchemy as sa

from alembic import op

revision = "0017_activity_day_logs"
down_revision = "0016_home_systems"
branch_labels = None
depends_on = None


def upgrade():
    op.create_table(
        "user_activity_day_logs",
        sa.Column("user_id", sa.Uuid(), nullable=False),
        sa.Column("activity_date", sa.Date(), nullable=False),
        sa.Column(
            "created_at",
            sa.DateTime(timezone=True),
            server_default=sa.text("now()"),
            nullable=False,
        ),
        sa.ForeignKeyConstraint(
            ["user_id"],
            ["users.id"],
            name=op.f("fk_user_activity_day_logs_user_id_users"),
            ondelete="CASCADE",
        ),
        sa.PrimaryKeyConstraint(
            "user_id", "activity_date", name=op.f("pk_user_activity_day_logs")
        ),
    )


def downgrade():
    op.drop_table("user_activity_day_logs")
