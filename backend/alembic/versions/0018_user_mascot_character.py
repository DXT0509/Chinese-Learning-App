"""Add mascot_character column to users table."""

import sqlalchemy as sa

from alembic import op

revision = "0018_user_mascot_character"
down_revision = "0017_activity_day_logs"
branch_labels = None
depends_on = None


def upgrade():
    op.add_column(
        "users",
        sa.Column(
            "mascot_character",
            sa.String(length=32),
            server_default="TIGER",
            nullable=False,
        ),
    )


def downgrade():
    op.drop_column("users", "mascot_character")
