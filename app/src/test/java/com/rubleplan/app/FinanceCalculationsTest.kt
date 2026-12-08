package com.rubleplan.app

import com.rubleplan.app.data.RecurringPaymentEntity
import com.rubleplan.app.data.SavingsGoalEntity
import com.rubleplan.app.data.BudgetEntity
import com.rubleplan.app.data.TransactionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class FinanceCalculationsTest {
    @Test fun userTextValidationTrimsAndRejectsBlankOversizedOrControlText() {
        assertEquals("Rent", FinanceCalculations.normalizeRequiredText("  Rent  ", 80))
        assertEquals(null, FinanceCalculations.normalizeRequiredText("   ", 80))
        assertEquals(null, FinanceCalculations.normalizeRequiredText("x".repeat(81), 80))
        assertEquals(null, FinanceCalculations.normalizeRequiredText("Rent\\nTransfer", 80))
        assertEquals("Квартира", FinanceCalculations.normalizeRequiredText(" Квартира ", 40))
        assertEquals(null, FinanceCalculations.normalizeRequiredText("Name", 0))
    }

    @Test fun transactionAndRecurringEnumsRejectUnknownValues() {
        assertTrue(FinanceCalculations.isValidTransactionType(TransactionEntity.INCOME))
        assertTrue(FinanceCalculations.isValidTransactionType(TransactionEntity.EXPENSE))
        assertEquals(false, FinanceCalculations.isValidTransactionType("TRANSFER"))
        assertTrue(FinanceCalculations.isValidRecurringFrequency(RecurringPaymentEntity.WEEKLY))
        assertTrue(FinanceCalculations.isValidRecurringFrequency(RecurringPaymentEntity.MONTHLY))
        assertTrue(FinanceCalculations.isValidRecurringFrequency(RecurringPaymentEntity.YEARLY))
        assertEquals(false, FinanceCalculations.isValidRecurringFrequency("DAILY"))
    }

    @Test fun monthKeyTracksCalendarMonthAndYearBoundary() {
        assertEquals("2026-12", FinanceCalculations.monthKey(LocalDate.of(2026, 12, 31)))
        assertEquals("2027-01", FinanceCalculations.monthKey(LocalDate.of(2027, 1, 1)))
    }

    @Test fun dashboardMonthRefreshFollowsCurrentMonthButPreservesHistoricalSelection() {
        val december = java.time.YearMonth.of(2026, 12)
        val january = java.time.YearMonth.of(2027, 1)
        val november = java.time.YearMonth.of(2026, 11)
        assertEquals(january, FinanceCalculations.dashboardMonthAfterResume(december, december, january))
        assertEquals(november, FinanceCalculations.dashboardMonthAfterResume(november, december, january))
        assertEquals(january, FinanceCalculations.dashboardMonthAfterResume(january, january, january))
    }

    @Test fun budgetOverviewCountsLegacyDuplicateCategoryBudgetsOnlyOnce() {
        val zone = ZoneId.of("UTC")
        val january = BudgetEntity(id = 1, category = "Food", monthKey = "2026-01", limitMinor = 10_000L)
        val duplicate = BudgetEntity(id = 2, category = " food ", monthKey = "2026-01", limitMinor = 5_000L)
        val february = BudgetEntity(id = 3, category = "Food", monthKey = "2026-02", limitMinor = 8_000L)
        fun transaction(amount: Long, type: String, category: String, date: LocalDate) =
            TransactionEntity(
                title = "Test", amountMinor = amount, type = type, category = category,
                occurredAtEpochMillis = date.atStartOfDay(zone).toInstant().toEpochMilli()
            )

        val transactions = listOf(
            transaction(1_250L, TransactionEntity.EXPENSE, "FOOD", LocalDate.of(2026, 1, 10)),
            transaction(2_000L, TransactionEntity.EXPENSE, "Food", LocalDate.of(2026, 2, 10)),
            transaction(900L, TransactionEntity.EXPENSE, "Transport", LocalDate.of(2026, 1, 11)),
            transaction(700L, TransactionEntity.INCOME, "Food", LocalDate.of(2026, 1, 12))
        )

        assertEquals(
            3_250L,
            FinanceCalculations.budgetOverviewSpentMinor(listOf(january, duplicate, february), transactions, zone)
        )
        // Duplicate budget rows are inputs only; aggregation does not mutate their limits or IDs.
        assertEquals(10_000L, january.limitMinor)
        assertEquals(5_000L, duplicate.limitMinor)
        assertEquals(1L, january.id)
        assertEquals(2L, duplicate.id)
    }

    @Test fun budgetDisplayUsesNewestDuplicateWithoutMutatingStoredRows() {
        val oldest = BudgetEntity(id = 4, category = "Food", monthKey = "2026-01", limitMinor = 10_000L)
        val newest = BudgetEntity(id = 9, category = " food ", monthKey = "2026-01", limitMinor = 7_500L)
        val otherMonth = BudgetEntity(id = 10, category = "Food", monthKey = "2026-02", limitMinor = 8_000L)
        val distinct = BudgetEntity(id = 11, category = "Транспорт", monthKey = "2026-01", limitMinor = 2_000L)
        val stored = listOf(oldest, newest, otherMonth, distinct)

        val display = FinanceCalculations.canonicalBudgetsForDisplay(stored)
        assertEquals(listOf(9L, 11L, 10L), display.map { it.id })
        assertEquals(1, FinanceCalculations.legacyDuplicateBudgetRowCount(stored))
        assertEquals(10_000L, oldest.limitMinor)
        assertEquals(7_500L, newest.limitMinor)
        assertEquals(4L, oldest.id)
    }

    @Test fun budgetCategorySpendingUsesSelectedTimezoneAtMonthBoundary() {
        val instant = java.time.Instant.parse("2026-01-31T20:00:00Z").toEpochMilli()
        val transaction = TransactionEntity(
            title = "Boundary", amountMinor = 500L, type = TransactionEntity.EXPENSE,
            category = "Food", occurredAtEpochMillis = instant
        )
        val februaryBudget = BudgetEntity(id = 2, category = "Food", monthKey = "2026-02", limitMinor = 2_000L)
        assertEquals(0L, FinanceCalculations.budgetCategorySpentMinor(februaryBudget, listOf(transaction), ZoneId.of("UTC")))
        assertEquals(500L, FinanceCalculations.budgetCategorySpentMinor(februaryBudget, listOf(transaction), ZoneId.of("Asia/Kolkata")))
    }

    @Test fun categoryBudgetSpendingMatchesTrimmedCategoryAndExactMonth() {
        val zone = ZoneId.of("UTC")
        val budget = BudgetEntity(id = 1, category = " Food ", monthKey = "2026-01", limitMinor = 10_000L)
        fun tx(category: String, date: LocalDate, amount: Long) = TransactionEntity(
            title = "Test", amountMinor = amount, type = TransactionEntity.EXPENSE, category = category,
            occurredAtEpochMillis = date.atStartOfDay(zone).toInstant().toEpochMilli()
        )
        val transactions = listOf(
            tx("FOOD", LocalDate.of(2026, 1, 5), 1_000L),
            tx(" Food ", LocalDate.of(2026, 1, 6), 2_000L),
            tx("Food", LocalDate.of(2026, 2, 5), 8_000L),
            tx("Transport", LocalDate.of(2026, 1, 5), 9_000L)
        )
        assertEquals(3_000L, FinanceCalculations.budgetCategorySpentMinor(budget, transactions, zone))
    }

    @Test fun budgetOverviewReturnsZeroWithoutMatchingBudgetCategories() {
        val transaction = TransactionEntity(
            title = "Groceries", amountMinor = 500L, type = TransactionEntity.EXPENSE,
            category = "Food", occurredAtEpochMillis = LocalDate.of(2026, 1, 2)
                .atStartOfDay(ZoneId.of("UTC")).toInstant().toEpochMilli()
        )
        assertEquals(0L, FinanceCalculations.budgetOverviewSpentMinor(emptyList(), listOf(transaction), ZoneId.of("UTC")))
    }

    @Test fun budgetRemainingCanBeNegative() {
        assertEquals(-250L, FinanceCalculations.remainingBudget(1000L, 1250L))
    }
    @Test fun financialArithmeticSaturatesInsteadOfWrapping() {
        assertEquals(Long.MAX_VALUE, FinanceCalculations.addMinorUnits(Long.MAX_VALUE, 1L))
        assertEquals(Long.MIN_VALUE, FinanceCalculations.subtractMinorUnits(Long.MIN_VALUE, 1L))
        assertEquals(Long.MAX_VALUE, FinanceCalculations.sumMinorUnits(listOf(Long.MAX_VALUE, 1L)))
        assertEquals(Long.MIN_VALUE, FinanceCalculations.sumMinorUnits(listOf(Long.MIN_VALUE, -1L)))
        assertEquals(Long.MIN_VALUE, FinanceCalculations.remainingBudget(Long.MIN_VALUE, 1L))
        assertEquals(Long.MAX_VALUE, FinanceCalculations.remainingBudget(Long.MAX_VALUE, -1L))
    }

    @Test fun budgetUsageIsBoundedForProgressDisplay() {
        assertEquals(75, FinanceCalculations.budgetUsagePercent(1000L, 750L))
        assertEquals(100, FinanceCalculations.budgetUsagePercent(1000L, 1500L))
        assertEquals(0, FinanceCalculations.budgetUsagePercent(0L, 100L))
    }
    @Test fun savingsProgressIsBounded() {
        assertEquals(40, FinanceCalculations.savingsProgress(SavingsGoalEntity(title="Trip", targetMinor=10000L, savedMinor=4000L)))
        assertEquals(100, FinanceCalculations.savingsProgress(SavingsGoalEntity(title="Trip", targetMinor=10000L, savedMinor=12000L)))
    }
    @Test fun recurringPaymentsCannotBeMarkedPaidBeforeTheirDueDate() {
        val today = LocalDate.of(2026, 12, 8).toEpochDay()
        assertEquals(false, FinanceCalculations.isDueOnOrBeforeToday(today + 1, today))
        assertEquals(true, FinanceCalculations.isDueOnOrBeforeToday(today, today))
        assertEquals(true, FinanceCalculations.isDueOnOrBeforeToday(today - 1, today))
    }

    @Test fun recurringScheduleAdvancesByCalendarCadence() {
        val january31 = LocalDate.of(2026, 1, 31).toEpochDay()
        assertEquals(LocalDate.of(2026, 2, 7).toEpochDay(),
            FinanceCalculations.nextDueEpochDay(january31, RecurringPaymentEntity.WEEKLY))
        assertEquals(LocalDate.of(2026, 2, 28).toEpochDay(),
            FinanceCalculations.nextDueEpochDay(january31, RecurringPaymentEntity.MONTHLY))
        assertEquals(LocalDate.of(2027, 1, 31).toEpochDay(),
            FinanceCalculations.nextDueEpochDay(january31, RecurringPaymentEntity.YEARLY))
        assertTrue(FinanceCalculations.nextDueEpochDay(january31, "UNKNOWN") == null)
    }
    @Test fun budgetOverrunDetectionHandlesBoundaryAndOverspend() {
        assertEquals(false, FinanceCalculations.isOverBudget(10_000L, 10_000L))
        assertEquals(true, FinanceCalculations.isOverBudget(10_000L, 10_001L))
        assertEquals(false, FinanceCalculations.isOverBudget(-1L, 0L))
    }

    @Test fun savingsProgressHandlesEmptyAndNegativeValuesSafely() {
        assertEquals(0, FinanceCalculations.savingsProgress(
            SavingsGoalEntity(title = "Emergency fund", targetMinor = 0L, savedMinor = 500L)
        ))
        assertEquals(0, FinanceCalculations.savingsProgress(
            SavingsGoalEntity(title = "Emergency fund", targetMinor = 10_000L, savedMinor = -500L)
        ))
    }

    @Test fun recurringYearlyScheduleHandlesLeapDay() {
        val leapDay = LocalDate.of(2024, 2, 29).toEpochDay()
        assertEquals(LocalDate.of(2025, 2, 28).toEpochDay(),
            FinanceCalculations.nextDueEpochDay(leapDay, RecurringPaymentEntity.YEARLY))
    }

    @Test fun recurringMonthlyScheduleHandlesYearBoundary() {
        val december31 = LocalDate.of(2026, 12, 31).toEpochDay()
        assertEquals(LocalDate.of(2027, 1, 31).toEpochDay(),
            FinanceCalculations.nextDueEpochDay(december31, RecurringPaymentEntity.MONTHLY))
    }

    @Test fun recurringPaymentAdvancementAlwaysMovesBeyondToday() {
        val overdueMonthlyDue = LocalDate.of(2026, 1, 31).toEpochDay()
        val today = LocalDate.of(2026, 4, 15).toEpochDay()
        assertEquals(LocalDate.of(2026, 4, 28).toEpochDay(),
            FinanceCalculations.nextFutureDueEpochDay(overdueMonthlyDue, RecurringPaymentEntity.MONTHLY, today))
        assertEquals(LocalDate.of(2026, 4, 22).toEpochDay(),
            FinanceCalculations.nextFutureDueEpochDay(
                LocalDate.of(2026, 4, 1).toEpochDay(), RecurringPaymentEntity.WEEKLY, today
            ))
        assertTrue(FinanceCalculations.nextFutureDueEpochDay(overdueMonthlyDue, "UNKNOWN", today) == null)
    }

    @Test fun recurringCatchUpIsBoundedForVeryOldSchedules() {
        val oldMonthlyDue = LocalDate.of(1900, 1, 31).toEpochDay()
        val today = LocalDate.of(2026, 12, 31).toEpochDay()
        assertEquals(LocalDate.of(2027, 1, 28).toEpochDay(),
            FinanceCalculations.nextFutureDueEpochDay(oldMonthlyDue, RecurringPaymentEntity.MONTHLY, today))

        val oldWeeklyDue = LocalDate.of(1900, 1, 1).toEpochDay()
        assertEquals(LocalDate.of(2027, 1, 4).toEpochDay(),
            FinanceCalculations.nextFutureDueEpochDay(oldWeeklyDue, RecurringPaymentEntity.WEEKLY, today))
    }

    @Test fun recurringDateCalculationsRejectOutOfRangeEpochDaysSafely() {
        assertTrue(FinanceCalculations.nextDueEpochDay(Long.MAX_VALUE, RecurringPaymentEntity.MONTHLY) == null)
        assertTrue(FinanceCalculations.nextFutureDueEpochDay(
            Long.MIN_VALUE, RecurringPaymentEntity.WEEKLY, LocalDate.now().toEpochDay()
        ) == null)
    }

    @Test fun invalidPersistedRecurringDateCanBePresentedWithoutCrashing() {
        assertTrue(FinanceCalculations.safeLocalDate(Long.MAX_VALUE) == null)
        assertTrue(FinanceCalculations.safeLocalDate(Long.MIN_VALUE) == null)
        assertEquals(LocalDate.of(2026, 12, 8), FinanceCalculations.safeLocalDate(
            LocalDate.of(2026, 12, 8).toEpochDay()
        ))
    }

    @Test fun invalidPersistedTransactionTimestampsAreHandledWithoutCrashing() {
        val zone = ZoneId.of("UTC")
        assertTrue(FinanceCalculations.safeLocalDateFromEpochMillis(Long.MAX_VALUE, zone) == null)
        assertTrue(FinanceCalculations.safeLocalDateFromEpochMillis(Long.MIN_VALUE, zone) == null)
        assertEquals(LocalDate.of(2026, 12, 8), FinanceCalculations.safeLocalDateFromEpochMillis(
            LocalDate.of(2026, 12, 8).atStartOfDay(zone).toInstant().toEpochMilli(), zone
        ))
    }

    @Test fun budgetCalculationsIgnoreMalformedTransactionTimestampsSafely() {
        val zone = ZoneId.of("UTC")
        val budget = BudgetEntity(id = 1, category = "Food", monthKey = "2026-12", limitMinor = 10_000L)
        val malformed = TransactionEntity(
            title = "Malformed date", amountMinor = 5_000L, type = TransactionEntity.EXPENSE,
            category = "Food", occurredAtEpochMillis = Long.MAX_VALUE
        )
        val valid = TransactionEntity(
            title = "Valid date", amountMinor = 1_000L, type = TransactionEntity.EXPENSE,
            category = "Food", occurredAtEpochMillis = LocalDate.of(2026, 12, 8)
                .atStartOfDay(zone).toInstant().toEpochMilli()
        )
        assertEquals(1_000L, FinanceCalculations.budgetCategorySpentMinor(budget, listOf(malformed, valid), zone))
        assertEquals(1_000L, FinanceCalculations.budgetOverviewSpentMinor(listOf(budget), listOf(malformed, valid), zone))
    }

    @Test fun percentageCalculationsRemainAccurateAtLongBoundaries() {
        assertEquals(99, FinanceCalculations.budgetUsagePercent(Long.MAX_VALUE, Long.MAX_VALUE - 1L))
        assertEquals(100, FinanceCalculations.budgetUsagePercent(Long.MAX_VALUE, Long.MAX_VALUE))
        assertEquals(99, FinanceCalculations.savingsProgress(
            SavingsGoalEntity(title = "Boundary", targetMinor = Long.MAX_VALUE, savedMinor = Long.MAX_VALUE - 1L)
        ))
    }

    @Test fun moneyParserHandlesDecimalSeparatorsAndRounding() {
        assertEquals(1234L, FinanceCalculations.parseMoneyToMinorUnits("12.34"))
        assertEquals(125L, FinanceCalculations.parseMoneyToMinorUnits("1,25"))
        assertEquals(101L, FinanceCalculations.parseMoneyToMinorUnits("1.005"))
        assertEquals(1235L, FinanceCalculations.parseMoneyToMinorUnits(" 12,345 "))
    }

    @Test fun moneyParserRejectsInvalidZeroAndOverflowAmounts() {
        assertTrue(FinanceCalculations.parseMoneyToMinorUnits("") == null)
        assertTrue(FinanceCalculations.parseMoneyToMinorUnits("abc") == null)
        assertTrue(FinanceCalculations.parseMoneyToMinorUnits("0") == null)
        assertTrue(FinanceCalculations.parseMoneyToMinorUnits("-1.00") == null)
        assertTrue(FinanceCalculations.parseMoneyToMinorUnits("0.004") == null)
        assertTrue(FinanceCalculations.parseMoneyToMinorUnits("92233720368547758.08") == null)
    }

}
