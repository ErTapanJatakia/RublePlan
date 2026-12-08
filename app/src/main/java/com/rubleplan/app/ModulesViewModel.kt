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
import com.rubleplan.app.data.TransactionEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate

class ModulesViewModel(
    private val budgetsDao: BudgetDao,
    private val recurringDao: RecurringPaymentDao,
    private val savingsDao: SavingsGoalDao,
    private val transactionDao: TransactionDao
) : ViewModel() {
    private val budgetMonthKey = MutableStateFlow(FinanceCalculations.monthKey(LocalDate.now()))
    private val recurringPaymentMutex = Mutex()
    private val processedRecurringDueKeys = mutableSetOf<String>()

    val transactions = transactionDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val budgets = budgetMonthKey
        .flatMapLatest { monthKey -> budgetsDao.observeMonth(monthKey) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Refresh the month-scoped budget stream when the app returns to the foreground. */
    fun refreshBudgetMonth() {
        budgetMonthKey.value = FinanceCalculations.monthKey(LocalDate.now())
    }
    val recurring = recurringDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val savings = savingsDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun addBudget(category: String, amount: String) {
        val minor = FinanceCalculations.parseMoneyToMinorUnits(amount) ?: return
        if (category.isBlank()) return
        viewModelScope.launch {
            budgetsDao.saveOrUpdate(category = category.trim().take(40), monthKey = budgetMonthKey.value, limitMinor = minor)
        }
    }

    fun addRecurring(title: String, category: String, amount: String, frequency: String) {
        val minor = FinanceCalculations.parseMoneyToMinorUnits(amount) ?: return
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
        val minor = FinanceCalculations.parseMoneyToMinorUnits(target) ?: return
        if (title.isBlank()) return
        viewModelScope.launch {
            savingsDao.insert(SavingsGoalEntity(title = title.trim().take(80), targetMinor = minor))
        }
    }

    fun contribute(goal: SavingsGoalEntity, amount: String) {
        val requestedMinor = FinanceCalculations.parseMoneyToMinorUnits(amount) ?: return
        viewModelScope.launch {
            savingsDao.addContributionWithinTarget(goal.id, requestedMinor)
        }
    }

    fun markRecurringPaid(item: RecurringPaymentEntity) {
        viewModelScope.launch {
            recurringPaymentMutex.withLock {
                val dueKey = "${item.id}:${item.nextDueEpochDay}"
                if (dueKey in processedRecurringDueKeys) return@withLock
                processedRecurringDueKeys += dueKey
                try {
                    if (!item.isActive) return@withLock
                    val due = LocalDate.ofEpochDay(item.nextDueEpochDay)
                    val nextDueEpochDay = FinanceCalculations.nextFutureDueEpochDay(
                        currentDueEpochDay = item.nextDueEpochDay,
                        frequency = item.frequency,
                        todayEpochDay = LocalDate.now().toEpochDay()
                    ) ?: return@withLock
                    recurringDao.postPaymentOnce(
                        paymentId = item.id,
                        expectedDueEpochDay = item.nextDueEpochDay,
                        nextDueEpochDay = nextDueEpochDay,
                        transaction = TransactionEntity(
                            title = item.title,
                            amountMinor = item.amountMinor,
                            type = TransactionEntity.EXPENSE,
                            category = item.category,
                            note = "Recurring payment #${item.id}; due ${due}",
                            occurredAtEpochMillis = System.currentTimeMillis()
                        )
                    )
                } catch (error: Throwable) {
                    processedRecurringDueKeys.remove(dueKey)
                    throw error
                }
            }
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

