#!/usr/bin/env python3
"""Source-level guardrails for RublePlan Room persistence (not a runtime migration test)."""

from __future__ import annotations

import re
import sys
from pathlib import Path


DATABASE = "app/src/main/java/com/rubleplan/app/data/RublePlanDatabase.kt"
ENTITY_FILES = {
    "budgets": ("BudgetEntity", "app/src/main/java/com/rubleplan/app/data/BudgetEntity.kt"),
    "recurring_payments": ("RecurringPaymentEntity", "app/src/main/java/com/rubleplan/app/data/RecurringPaymentEntity.kt"),
    "savings_goals": ("SavingsGoalEntity", "app/src/main/java/com/rubleplan/app/data/SavingsGoalEntity.kt"),
}
DAO_FILES = {
    "BudgetDao.kt": "app/src/main/java/com/rubleplan/app/data/BudgetDao.kt",
    "RecurringPaymentDao.kt": "app/src/main/java/com/rubleplan/app/data/RecurringPaymentDao.kt",
    "SavingsGoalDao.kt": "app/src/main/java/com/rubleplan/app/data/SavingsGoalDao.kt",
}

# Room's Kotlin property types must agree with the SQLite declarations in MIGRATION_1_2.
SCHEMA = {
    "budgets": {
        "id": ("Long", "INTEGER", False, True),
        "category": ("String", "TEXT", False, False),
        "monthKey": ("String", "TEXT", False, False),
        "limitMinor": ("Long", "INTEGER", False, False),
        "createdAtEpochMillis": ("Long", "INTEGER", False, False),
    },
    "recurring_payments": {
        "id": ("Long", "INTEGER", False, True),
        "title": ("String", "TEXT", False, False),
        "amountMinor": ("Long", "INTEGER", False, False),
        "category": ("String", "TEXT", False, False),
        "frequency": ("String", "TEXT", False, False),
        "nextDueEpochDay": ("Long", "INTEGER", False, False),
        "isActive": ("Boolean", "INTEGER", False, False),
        "createdAtEpochMillis": ("Long", "INTEGER", False, False),
    },
    "savings_goals": {
        "id": ("Long", "INTEGER", False, True),
        "title": ("String", "TEXT", False, False),
        "targetMinor": ("Long", "INTEGER", False, False),
        "savedMinor": ("Long", "INTEGER", False, False),
        "targetEpochDay": ("Long", "INTEGER", True, False),
        "createdAtEpochMillis": ("Long", "INTEGER", False, False),
    },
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
        migration_body = ""
    else:
        migration_body = migration.group(0)

    for table, (entity_name, entity_path) in ENTITY_FILES.items():
        entity_source = sources.get(entity_path, "")
        if not re.search(rf"@Entity\s*\(\s*tableName\s*=\s*\"{table}\"(?:\s*,[^)]*)?\s*\)", entity_source):
            errors.append(f"{entity_name} must map to table {table}")
        kotlin_fields = {
            name: (type_name, bool(nullable_marker))
            for name, type_name, nullable_marker in re.findall(r"\bval\s+(\w+)\s*:\s*(\w+)(\?)?", entity_source)
        }
        create = re.search(
            rf'CREATE TABLE IF NOT EXISTS {table}\s*\((.*?)\)',
            migration_body,
            re.I | re.S,
        )
        if not create:
            errors.append(f"Migration 1 -> 2 does not define the {table} schema")
            continue
        sql_columns = {}
        for definition in create.group(1).split(","):
            match = re.match(r"\s*(\w+)\s+(INTEGER|TEXT|REAL|BLOB)(.*)", definition, re.I)
            if match:
                sql_columns[match.group(1)] = (match.group(2).upper(), match.group(3).upper())

        expected = SCHEMA[table]
        for column, (kotlin_type, sql_type, nullable, primary_key) in expected.items():
            if kotlin_fields.get(column) != (kotlin_type, nullable):
                nullability = "?" if nullable else ""
                errors.append(f"{entity_name}.{column} must be declared as {kotlin_type}{nullability}")
            if column not in sql_columns:
                errors.append(f"Migration 1 -> 2 is missing {table}.{column}")
                continue
            actual_type, constraints = sql_columns[column]
            if actual_type != sql_type:
                errors.append(f"Migration column {table}.{column} must use SQLite {sql_type}")
            if nullable and "NOT NULL" in constraints:
                errors.append(f"Migration column {table}.{column} must remain nullable")
            if not nullable and "NOT NULL" not in constraints:
                errors.append(f"Migration column {table}.{column} must be NOT NULL")
            if primary_key and not all(token in constraints for token in ("PRIMARY KEY", "AUTOINCREMENT")):
                errors.append(f"Migration column {table}.{column} must retain its auto-generated primary key")
        unexpected = set(sql_columns) - set(expected)
        if unexpected:
            errors.append(f"Migration table {table} has unexpected columns: {', '.join(sorted(unexpected))}")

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
    paths = [DATABASE, *[path for _, path in ENTITY_FILES.values()], *DAO_FILES.values()]
    sources = {path: (root / path).read_text(encoding="utf-8") for path in paths}
    errors = validate_sources(sources)
    if errors:
        print("Room persistence source validation failed:")
        for error in errors:
            print(f" - {error}")
        return 1
    print(
        "Room persistence source guard passed: schema v2, entity-to-migration column/type/nullability "
        "consistency, explicit 1->2 migration, application-context singleton, non-destructive setup, "
        "and critical DAO transaction safeguards. This is not a runtime migration test."
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
