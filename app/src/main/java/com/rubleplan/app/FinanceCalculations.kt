package com.rubleplan.app

import com.rubleplan.app.data.BudgetEntity
import com.rubleplan.app.data.RecurringPaymentEntity
import com.rubleplan.app.data.SavingsGoalEntity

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

    fun nextDueEpochDay(currentDueEpochDay: Long, frequency: String): Long? = when (frequency) {
        RecurringPaymentEntity.WEEKLY -> currentDueEpochDay + 7
        RecurringPaymentEntity.MONTHLY -> currentDueEpochDay + 30
        RecurringPaymentEntity.YEARLY -> currentDueEpochDay + 365
        else -> null
    }
}
