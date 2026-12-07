package com.rubleplan.app

import com.rubleplan.app.data.RecurringPaymentEntity
import com.rubleplan.app.data.SavingsGoalEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class FinanceCalculationsTest {
    @Test fun budgetRemainingCanBeNegative() {
        assertEquals(-250L, FinanceCalculations.remainingBudget(1000L, 1250L))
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
}
