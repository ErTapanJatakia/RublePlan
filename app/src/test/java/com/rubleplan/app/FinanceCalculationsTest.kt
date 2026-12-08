package com.rubleplan.app

import com.rubleplan.app.data.RecurringPaymentEntity
import com.rubleplan.app.data.SavingsGoalEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class FinanceCalculationsTest {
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
