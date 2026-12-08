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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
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
    private val _messages = MutableSharedFlow<Int>(extraBufferCapacity = 1)
    val messages = _messages.asSharedFlow()

    private val budgetMonthKey = MutableStateFlow(FinanceCalculations.monthKey(LocalDate.now()))
    private val _todayEpochDay = MutableStateFlow(LocalDate.now().toEpochDay())
    val todayEpochDay = _todayEpochDay
    private val recurringPaymentMutex = Mutex()
    private val processedRecurringDueKeys = mutableSetOf<String>()

    val transactions = transactionDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val budgets = budgetMonthKey
        .flatMapLatest { monthKey -> budgetsDao.observeMonth(monthKey) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Refresh the month-scoped budget stream when the app returns to the foreground. */
    fun refreshBudgetMonth() {
        val today = LocalDate.now()
        budgetMonthKey.value = FinanceCalculations.monthKey(today)
        _todayEpochDay.value = today.toEpochDay()
    }
    val recurring = recurringDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val savings = savingsDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private fun launchDatabaseOperation(operation: suspend () -> Unit) {
        viewModelScope.launch {
            try { operation() }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { _messages.tryEmit(R.string.operation_failed) }
        }
    }

    fun addBudget(category: String, amount: String) {
        val normalizedCategory = FinanceCalculations.normalizeRequiredText(category, FinanceCalculations.MAX_CATEGORY_LENGTH)
        val minor = FinanceCalculations.parseMoneyToMinorUnits(amount)
        if (normalizedCategory == null || minor == null) {
            _messages.tryEmit(R.string.operation_not_completed)
            return
        }
        launchDatabaseOperation {
            budgetsDao.saveOrUpdate(category = normalizedCategory, monthKey = budgetMonthKey.value, limitMinor = minor)
        }
    }

    fun addRecurring(title: String, category: String, amount: String, frequency: String) {
        val normalizedTitle = FinanceCalculations.normalizeRequiredText(title, FinanceCalculations.MAX_TITLE_LENGTH)
        val normalizedCategory = FinanceCalculations.normalizeRequiredText(category, FinanceCalculations.MAX_CATEGORY_LENGTH)
        val minor = FinanceCalculations.parseMoneyToMinorUnits(amount)
        if (normalizedTitle == null || normalizedCategory == null || minor == null ||
            !FinanceCalculations.isValidRecurringFrequency(frequency)
        ) {
            _messages.tryEmit(R.string.operation_not_completed)
            return
        }
        launchDatabaseOperation {
            recurringDao.insert(
                RecurringPaymentEntity(
                    title = normalizedTitle,
                    category = normalizedCategory,
                    amountMinor = minor,
                    frequency = frequency,
                    nextDueEpochDay = LocalDate.now().toEpochDay()
                )
            )
        }
    }

    fun addSavingsGoal(title: String, target: String) {
        val normalizedTitle = FinanceCalculations.normalizeRequiredText(title, FinanceCalculations.MAX_TITLE_LENGTH)
        val minor = FinanceCalculations.parseMoneyToMinorUnits(target)
        if (normalizedTitle == null || minor == null) {
            _messages.tryEmit(R.string.operation_not_completed)
            return
        }
        launchDatabaseOperation {
            savingsDao.insert(SavingsGoalEntity(title = normalizedTitle, targetMinor = minor))
        }
    }

    fun contribute(goal: SavingsGoalEntity, amount: String) {
        val requestedMinor = FinanceCalculations.parseMoneyToMinorUnits(amount) ?: return
        launchDatabaseOperation {
            val updated = savingsDao.addContributionWithinTarget(goal.id, requestedMinor)
            if (updated != 1) _messages.tryEmit(R.string.operation_not_completed)
        }
    }

    fun markRecurringPaid(item: RecurringPaymentEntity) {
        viewModelScope.launch {
            recurringPaymentMutex.withLock {
                val dueKey = "${item.id}:${item.nextDueEpochDay}"
                if (dueKey in processedRecurringDueKeys) return@withLock
                try {
                    if (!item.isActive) return@withLock
                    val due = FinanceCalculations.safeLocalDate(item.nextDueEpochDay)
                    if (due == null) {
                        _messages.tryEmit(R.string.operation_not_completed)
                        return@withLock
                    }
                    val todayEpochDay = LocalDate.now().toEpochDay()
                    if (due.isAfter(LocalDate.ofEpochDay(todayEpochDay))) {
                        _messages.tryEmit(R.string.operation_not_completed)
                        return@withLock
                    }
                    val nextDueEpochDay = FinanceCalculations.nextFutureDueEpochDay(
                        currentDueEpochDay = item.nextDueEpochDay,
                        frequency = item.frequency,
                        todayEpochDay = todayEpochDay
                    ) ?: run {
                        _messages.tryEmit(R.string.operation_not_completed)
                        return@withLock
                    }
                    val posted = recurringDao.postPaymentOnce(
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
                    if (posted) processedRecurringDueKeys += dueKey
                    else _messages.tryEmit(R.string.operation_not_completed)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    _messages.tryEmit(R.string.operation_failed)
                }
            }
        }
    }
    fun deleteBudget(item: BudgetEntity) { launchDatabaseOperation { budgetsDao.delete(item) } }
    fun deleteRecurring(item: RecurringPaymentEntity) { launchDatabaseOperation { recurringDao.delete(item) } }
    fun deleteSavings(item: SavingsGoalEntity) { launchDatabaseOperation { savingsDao.delete(item) } }

    companion object {
        fun factory(database: com.rubleplan.app.data.RublePlanDatabase) =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    ModulesViewModel(database.budgetDao(), database.recurringPaymentDao(), database.savingsGoalDao(), database.transactionDao()) as T
            }
    }
}

