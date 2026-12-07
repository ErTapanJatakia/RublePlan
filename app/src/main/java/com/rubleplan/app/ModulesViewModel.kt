package com.rubleplan.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.rubleplan.app.data.BudgetDao
import com.rubleplan.app.data.BudgetEntity
import com.rubleplan.app.data.RecurringPaymentDao
import com.rubleplan.app.data.RecurringPaymentEntity
import com.rubleplan.app.data.SavingsGoalDao
import com.rubleplan.app.data.SavingsGoalEntity
import com.rubleplan.app.data.TransactionDao
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

class ModulesViewModel(
    private val budgetsDao: BudgetDao,
    private val recurringDao: RecurringPaymentDao,
    private val savingsDao: SavingsGoalDao,
    private val transactionDao: TransactionDao
) : ViewModel() {
    private val monthKey = LocalDate.now().toString().take(7)
    val transactions = transactionDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val budgets = budgetsDao.observeMonth(monthKey)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val recurring = recurringDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val savings = savingsDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun addBudget(category: String, amount: String) {
        val minor = amount.toMinorUnits() ?: return
        if (category.isBlank()) return
        viewModelScope.launch {
            budgetsDao.save(BudgetEntity(category = category.trim().take(40), monthKey = monthKey, limitMinor = minor))
        }
    }

    fun addRecurring(title: String, category: String, amount: String, frequency: String) {
        val minor = amount.toMinorUnits() ?: return
        if (title.isBlank() || category.isBlank()) return
        viewModelScope.launch {
            recurringDao.insert(
                RecurringPaymentEntity(
                    title = title.trim().take(80),
                    category = category.trim().take(40),
                    amountMinor = minor,
                    frequency = frequency,
                    nextDueEpochDay = LocalDate.now().toEpochDay()
                )
            )
        }
    }

    fun addSavingsGoal(title: String, target: String) {
        val minor = target.toMinorUnits() ?: return
        if (title.isBlank()) return
        viewModelScope.launch {
            savingsDao.insert(SavingsGoalEntity(title = title.trim().take(80), targetMinor = minor))
        }
    }

    fun contribute(goal: SavingsGoalEntity, amount: String) {
        val minor = amount.toMinorUnits() ?: return
        viewModelScope.launch { savingsDao.update(goal.copy(savedMinor = goal.savedMinor + minor)) }
    }

    fun markRecurringPaid(item: RecurringPaymentEntity) {
        val due = java.time.LocalDate.ofEpochDay(item.nextDueEpochDay)
        val next = when (item.frequency) {
            RecurringPaymentEntity.WEEKLY -> due.plusWeeks(1)
            RecurringPaymentEntity.MONTHLY -> due.plusMonths(1)
            RecurringPaymentEntity.YEARLY -> due.plusYears(1)
            else -> due
        }
        viewModelScope.launch {
            transactionDao.insert(
                com.rubleplan.app.data.TransactionEntity(
                    title = item.title,
                    amountMinor = item.amountMinor,
                    type = com.rubleplan.app.data.TransactionEntity.EXPENSE,
                    category = item.category,
                    occurredAtEpochMillis = System.currentTimeMillis()
                )
            )
            recurringDao.update(item.copy(nextDueEpochDay = next.toEpochDay()))
        }
    }

    fun deleteBudget(item: BudgetEntity) { viewModelScope.launch { budgetsDao.delete(item) } }
    fun deleteRecurring(item: RecurringPaymentEntity) { viewModelScope.launch { recurringDao.delete(item) } }
    fun deleteSavings(item: SavingsGoalEntity) { viewModelScope.launch { savingsDao.delete(item) } }

    companion object {
        fun factory(database: com.rubleplan.app.data.RublePlanDatabase) =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    ModulesViewModel(database.budgetDao(), database.recurringPaymentDao(), database.savingsGoalDao(), database.transactionDao()) as T
            }
    }
}

private fun String.toMinorUnits(): Long? = trim().replace(',', '.').toBigDecimalOrNull()
    ?.takeIf { it > BigDecimal.ZERO }
    ?.movePointRight(2)
    ?.setScale(0, RoundingMode.HALF_UP)
    ?.let { runCatching { it.longValueExact() }.getOrNull() }
