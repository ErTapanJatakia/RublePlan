import unittest

from verify_room_persistence import validate_sources, DATABASE, DAO_FILES


def valid_sources():
    return {
        DATABASE: """
@Database(entities = [TransactionEntity::class, BudgetEntity::class, RecurringPaymentEntity::class, SavingsGoalEntity::class], version = 2)
val migration = object : Migration(1, 2) {
 override fun migrate(db: SupportSQLiteDatabase) {
  db.execSQL("CREATE TABLE IF NOT EXISTS budgets (id INTEGER)")
  db.execSQL("CREATE INDEX IF NOT EXISTS index_budgets_monthKey ON budgets(monthKey)")
  db.execSQL("CREATE TABLE IF NOT EXISTS recurring_payments (id INTEGER)")
  db.execSQL("CREATE TABLE IF NOT EXISTS savings_goals (id INTEGER)")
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


class RoomPersistenceValidationTests(unittest.TestCase):
    def test_accepts_expected_non_destructive_schema_and_atomic_dao_guards(self):
        self.assertEqual(validate_sources(valid_sources()), [])

    def test_rejects_destructive_migration_fallback(self):
        sources = valid_sources()
        sources[DATABASE] += "\nfallbackToDestructiveMigration()"
        self.assertIn(
            "Destructive Room migration fallback is forbidden",
            validate_sources(sources),
        )

    def test_rejects_missing_transactional_recurring_payment(self):
        sources = valid_sources()
        sources[DAO_FILES["RecurringPaymentDao.kt"]] = "suspend fun postPaymentOnce() {}"
        self.assertIn(
            "Recurring payment posting must remain transactional",
            validate_sources(sources),
        )

    def test_rejects_uncapped_savings_contribution(self):
        sources = valid_sources()
        sources[DAO_FILES["SavingsGoalDao.kt"]] = "UPDATE savings_goals SET savedMinor = savedMinor + :amountMinor"
        self.assertTrue(any("atomic and capped" in e for e in validate_sources(sources)))


if __name__ == "__main__":
    unittest.main()
