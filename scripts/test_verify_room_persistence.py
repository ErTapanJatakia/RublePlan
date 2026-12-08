import unittest

from verify_room_persistence import validate_sources, DATABASE, DAO_FILES, ENTITY_FILES


def valid_sources():
    sources = {
        DATABASE: """
@Database(entities = [TransactionEntity::class, BudgetEntity::class, RecurringPaymentEntity::class, SavingsGoalEntity::class], version = 2)
val migration = object : Migration(1, 2) {
 override fun migrate(db: SupportSQLiteDatabase) {
  db.execSQL("CREATE TABLE IF NOT EXISTS budgets (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, category TEXT NOT NULL, monthKey TEXT NOT NULL, limitMinor INTEGER NOT NULL, createdAtEpochMillis INTEGER NOT NULL)")
  db.execSQL("CREATE INDEX IF NOT EXISTS index_budgets_monthKey ON budgets(monthKey)")
  db.execSQL("CREATE TABLE IF NOT EXISTS recurring_payments (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, title TEXT NOT NULL, amountMinor INTEGER NOT NULL, category TEXT NOT NULL, frequency TEXT NOT NULL, nextDueEpochDay INTEGER NOT NULL, isActive INTEGER NOT NULL, createdAtEpochMillis INTEGER NOT NULL)")
  db.execSQL("CREATE TABLE IF NOT EXISTS savings_goals (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, title TEXT NOT NULL, targetMinor INTEGER NOT NULL, savedMinor INTEGER NOT NULL, targetEpochDay INTEGER, createdAtEpochMillis INTEGER NOT NULL)")
 }
}
Room.databaseBuilder(context.applicationContext, RublePlanDatabase::class.java, "rubleplan.db")
 .addMigrations(MIGRATION_1_2).build()
""",
        DAO_FILES["BudgetDao.kt"]: """
@Insert(onConflict = OnConflictStrategy.ABORT)
@Transaction
suspend fun saveOrUpdate(category: String) {}
""",
        DAO_FILES["RecurringPaymentDao.kt"]: """
@Query("UPDATE recurring_payments SET nextDueEpochDay = :nextDueEpochDay WHERE id = :paymentId AND nextDueEpochDay = :expectedDueEpochDay AND isActive = 1")
suspend fun advanceDueIfUnchanged()
@Transaction
suspend fun postPaymentOnce() {
 val advanced = advanceDueIfUnchanged()
 if (advanced != 1) return false
}
""",
        DAO_FILES["SavingsGoalDao.kt"]: """
@Query("UPDATE savings_goals SET savedMinor = CASE WHEN :amountMinor > targetMinor - savedMinor THEN targetMinor ELSE savedMinor + :amountMinor END WHERE id = :goalId AND savedMinor >= 0 AND savedMinor < targetMinor AND targetMinor > 0 AND :amountMinor > 0")
suspend fun addContributionWithinTarget()
""",
    }
    sources[ENTITY_FILES["budgets"][1]] = """
@Entity(tableName = "budgets")
data class BudgetEntity(
 val id: Long = 0, val category: String, val monthKey: String,
 val limitMinor: Long, val createdAtEpochMillis: Long = 0
)
"""
    sources[ENTITY_FILES["recurring_payments"][1]] = """
@Entity(tableName = "recurring_payments")
data class RecurringPaymentEntity(
 val id: Long = 0, val title: String, val amountMinor: Long,
 val category: String, val frequency: String, val nextDueEpochDay: Long,
 val isActive: Boolean = true, val createdAtEpochMillis: Long = 0
)
"""
    sources[ENTITY_FILES["savings_goals"][1]] = """
@Entity(tableName = "savings_goals")
data class SavingsGoalEntity(
 val id: Long = 0, val title: String, val targetMinor: Long,
 val savedMinor: Long = 0, val targetEpochDay: Long?, val createdAtEpochMillis: Long = 0
)
"""
    return sources


class RoomPersistenceValidationTests(unittest.TestCase):
    def test_accepts_expected_non_destructive_schema_and_atomic_dao_guards(self):
        self.assertEqual(validate_sources(valid_sources()), [])

    def test_rejects_destructive_migration_fallback(self):
        sources = valid_sources()
        sources[DATABASE] += "\nfallbackToDestructiveMigration()"
        self.assertIn("Destructive Room migration fallback is forbidden", validate_sources(sources))

    def test_rejects_missing_transactional_recurring_payment(self):
        sources = valid_sources()
        sources[DAO_FILES["RecurringPaymentDao.kt"]] = "suspend fun postPaymentOnce() {}"
        self.assertIn("Recurring payment posting must remain transactional", validate_sources(sources))

    def test_rejects_uncapped_savings_contribution(self):
        sources = valid_sources()
        sources[DAO_FILES["SavingsGoalDao.kt"]] = "UPDATE savings_goals SET savedMinor = savedMinor + :amountMinor"
        self.assertTrue(any("atomic and capped" in error for error in validate_sources(sources)))

    def test_rejects_missing_migration_column(self):
        sources = valid_sources()
        sources[DATABASE] = sources[DATABASE].replace("limitMinor INTEGER NOT NULL, ", "")
        self.assertIn("Migration 1 -> 2 is missing budgets.limitMinor", validate_sources(sources))

    def test_rejects_entity_and_sql_type_mismatch(self):
        sources = valid_sources()
        sources[DATABASE] = sources[DATABASE].replace("targetMinor INTEGER NOT NULL", "targetMinor TEXT NOT NULL")
        self.assertIn("Migration column savings_goals.targetMinor must use SQLite INTEGER", validate_sources(sources))

    def test_rejects_nullable_column_drift(self):
        sources = valid_sources()
        sources[DATABASE] = sources[DATABASE].replace("monthKey TEXT NOT NULL", "monthKey TEXT")
        self.assertIn("Migration column budgets.monthKey must be NOT NULL", validate_sources(sources))

    def test_rejects_entity_property_missing_from_migration(self):
        sources = valid_sources()
        sources[ENTITY_FILES["savings_goals"][1]] = sources[ENTITY_FILES["savings_goals"][1]].replace("val savedMinor: Long = 0, ", "")
        self.assertIn("SavingsGoalEntity.savedMinor must be declared as Long", validate_sources(sources))


if __name__ == "__main__":
    unittest.main()
