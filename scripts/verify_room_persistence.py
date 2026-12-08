#!/usr/bin/env python3
"""Source-level guardrails for RublePlan Room persistence (not a runtime migration test)."""

from __future__ import annotations

import re
import sys
from pathlib import Path


DATABASE = "app/src/main/java/com/rubleplan/app/data/RublePlanDatabase.kt"
DAO_FILES = {
    "BudgetDao.kt": "app/src/main/java/com/rubleplan/app/data/BudgetDao.kt",
    "RecurringPaymentDao.kt": "app/src/main/java/com/rubleplan/app/data/RecurringPaymentDao.kt",
    "SavingsGoalDao.kt": "app/src/main/java/com/rubleplan/app/data/SavingsGoalDao.kt",
}


def validate_sources(sources: dict[str, str]) -> list[str]:
    errors: list[str] = []
    database = sources.get(DATABASE, "")

    if not re.search(r"@Database\s*\([\s\S]*?version\s*=\s*2", database):
        errors.append("Room database must remain at schema version 2")
    for entity in ("TransactionEntity", "BudgetEntity", "RecurringPaymentEntity", "SavingsGoalEntity"):
        if not re.search(rf"\b{entity}::class\b", database):
            errors.append(f"Room database entity missing: {entity}")

    migration = re.search(
        r"Migration\s*\(\s*1\s*,\s*2\s*\)[\s\S]*?override fun migrate\([\s\S]*?\n\s*}\s*}",
        database,
    )
    if not migration:
        errors.append("Explicit Room migration 1 -> 2 is missing")
    else:
        migration_body = migration.group(0)
        for table in ("budgets", "recurring_payments", "savings_goals"):
            if not re.search(rf"CREATE TABLE IF NOT EXISTS {table}\b", migration_body, re.I):
                errors.append(f"Migration 1 -> 2 does not create {table}")
        if not re.search(r"CREATE INDEX IF NOT EXISTS index_budgets_monthKey ON budgets\(monthKey\)", migration_body, re.I):
            errors.append("Migration 1 -> 2 does not create the budgets monthKey index")

    if "context.applicationContext" not in database:
        errors.append("Room singleton must use applicationContext")
    if not re.search(r"\.addMigrations\s*\(\s*MIGRATION_1_2\s*\)", database):
        errors.append("Room builder must register MIGRATION_1_2")
    if re.search(r"fallbackToDestructiveMigration", database):
        errors.append("Destructive Room migration fallback is forbidden")

    budget = sources.get(DAO_FILES["BudgetDao.kt"], "")
    if not re.search(r"@Transaction[\s\S]*?suspend fun saveOrUpdate", budget):
        errors.append("Budget saveOrUpdate must remain transactional")
    if "OnConflictStrategy.ABORT" not in budget:
        errors.append("Budget insert must retain ABORT conflict strategy")

    recurring = sources.get(DAO_FILES["RecurringPaymentDao.kt"], "")
    if not re.search(r"WHERE id = :paymentId AND nextDueEpochDay = :expectedDueEpochDay AND isActive = 1", recurring):
        errors.append("Recurring due-date update must remain conditional on expected date and active state")
    if not re.search(r"@Transaction[\s\S]*?suspend fun postPaymentOnce", recurring):
        errors.append("Recurring payment posting must remain transactional")
    if not re.search(r"if \(advanced != 1\) return false", recurring):
        errors.append("Recurring payment posting must reject already-advanced schedules")

    savings = sources.get(DAO_FILES["SavingsGoalDao.kt"], "")
    if not re.search(r"savedMinor = CASE WHEN :amountMinor > targetMinor - savedMinor THEN targetMinor ELSE savedMinor \+ :amountMinor END", savings):
        errors.append("Savings contribution must remain atomic and capped at target")
    if not re.search(r"savedMinor >= 0 AND savedMinor < targetMinor AND targetMinor > 0 AND :amountMinor > 0", savings):
        errors.append("Savings contribution must retain positive-value and goal-boundary guards")

    return errors


def main() -> int:
    root = Path(__file__).resolve().parents[1]
    paths = [DATABASE, *DAO_FILES.values()]
    sources = {path: (root / path).read_text(encoding="utf-8") for path in paths}
    errors = validate_sources(sources)
    if errors:
        print("Room persistence source validation failed:")
        for error in errors:
            print(f" - {error}")
        return 1
    print(
        "Room persistence source guard passed: schema v2, explicit 1->2 migration, "
        "entity registration, application-context singleton, non-destructive setup, "
        "and critical DAO transaction safeguards. This is not a runtime migration test."
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
