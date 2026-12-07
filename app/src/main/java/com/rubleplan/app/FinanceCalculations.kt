package com.rubleplan.app

import com.rubleplan.app.data.BudgetEntity
import com.rubleplan.app.data.RecurringPaymentEntity
import com.rubleplan.app.data.SavingsGoalEntity
import java.time.LocalDate

object FinanceCalculations {
    fun remainingBudget(limitMinor: Long, spentMinor: Long): Long = limitMinor - spentMinor

    fun budgetUsagePercent(limitMinor: Long, spentMinor: Long): Int {
        if (limitMinor <= 0L) return 0
        return ((spentMinor.coerceAtLeast(0).toDouble() / limitMinor.toDouble()) * 100)
            .toInt().coerceAtMost(100)
    }

    fun savingsProgress(goal: SavingsGoalEntity): Int {
        if (goal.targetMinor <= 0L) return 0
        return ((goal.savedMinor.coerceAtLeast(0).toDouble() / goal.targetMinor.toDouble()) * 100)
            .toInt().coerceAtMost(100)
    }

    fun isOverBudget(limitMinor: Long, spentMinor: Long): Boolean =
        limitMinor >= 0L && spentMinor > limitMinor

    fun nextDueEpochDay(currentDueEpochDay: Long, frequency: String): Long? {
        val dueDate = LocalDate.ofEpochDay(currentDueEpochDay)
        return when (frequency) {
            RecurringPaymentEntity.WEEKLY -> dueDate.plusWeeks(1).toEpochDay()
            RecurringPaymentEntity.MONTHLY -> dueDate.plusMonths(1).toEpochDay()
            RecurringPaymentEntity.YEARLY -> dueDate.plusYears(1).toEpochDay()
            else -> null
        }
    }
}
