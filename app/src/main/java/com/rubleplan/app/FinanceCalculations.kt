package com.rubleplan.app

import com.rubleplan.app.data.BudgetEntity
import com.rubleplan.app.data.RecurringPaymentEntity
import com.rubleplan.app.data.SavingsGoalEntity
import com.rubleplan.app.data.TransactionEntity
import java.time.LocalDate
import java.time.ZoneId
import java.time.Instant
import java.util.Locale
import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode

object FinanceCalculations {
    const val MAX_TITLE_LENGTH = 80
    const val MAX_CATEGORY_LENGTH = 40

    /** Returns trimmed user text only when it is non-empty, bounded and free of control characters. */
    fun normalizeRequiredText(value: String, maxLength: Int): String? {
        if (maxLength <= 0) return null
        val normalized = value.trim()
        if (normalized.isEmpty() || normalized.length > maxLength || normalized.any(Char::isISOControl)) return null
        return normalized
    }

    fun isValidTransactionType(type: String): Boolean =
        type == TransactionEntity.INCOME || type == TransactionEntity.EXPENSE

    fun isValidRecurringFrequency(frequency: String): Boolean =
        frequency == RecurringPaymentEntity.WEEKLY ||
            frequency == RecurringPaymentEntity.MONTHLY ||
            frequency == RecurringPaymentEntity.YEARLY

    fun monthKey(date: LocalDate): String = date.toString().take(7)

    /** Move a dashboard that was following the current month forward on resume,
     * while preserving deliberate navigation to a historical month. */
    fun dashboardMonthAfterResume(
        selectedMonth: java.time.YearMonth,
        previouslyCurrentMonth: java.time.YearMonth,
        currentMonth: java.time.YearMonth
    ): java.time.YearMonth =
        if (selectedMonth == previouslyCurrentMonth) currentMonth else selectedMonth

    fun parseMoneyToMinorUnits(value: String): Long? {
        val amount = value.trim().replace(',', '.').toBigDecimalOrNull()
            ?.takeIf { it > BigDecimal.ZERO }
            ?.movePointRight(2)
            ?.setScale(0, RoundingMode.HALF_UP)
            ?.let { runCatching { it.longValueExact() }.getOrNull() }
        return amount?.takeIf { it > 0L }
    }

    fun addMinorUnits(left: Long, right: Long): Long =
        BigInteger.valueOf(left).add(BigInteger.valueOf(right)).toLongSaturated()

    fun subtractMinorUnits(left: Long, right: Long): Long =
        BigInteger.valueOf(left).subtract(BigInteger.valueOf(right)).toLongSaturated()

    fun sumMinorUnits(values: Iterable<Long>): Long =
        values.fold(BigInteger.ZERO) { total, value -> total.add(BigInteger.valueOf(value)) }
            .toLongSaturated()

    fun remainingBudget(limitMinor: Long, spentMinor: Long): Long =
        subtractMinorUnits(limitMinor, spentMinor)

    /** Selects the newest stored budget for each normalized category/month pair.
     * Legacy duplicate rows remain untouched in Room; only the display projection is deduplicated.
     */
    fun canonicalBudgetsForDisplay(budgets: Iterable<BudgetEntity>): List<BudgetEntity> {
        val latestByKey = linkedMapOf<Pair<String, String>, BudgetEntity>()
        budgets.forEach { budget ->
            val key = budget.monthKey to budget.category.trim().lowercase(Locale.ROOT)
            val existing = latestByKey[key]
            if (existing == null || budget.id > existing.id) latestByKey[key] = budget
        }
        return latestByKey.values.sortedWith(
            compareBy<BudgetEntity>({ it.monthKey }, { it.category.trim().lowercase(Locale.ROOT) }, { it.id })
        )
    }

    fun legacyDuplicateBudgetRowCount(budgets: Iterable<BudgetEntity>): Int {
        val rows = budgets.toList()
        return (rows.size - canonicalBudgetsForDisplay(rows).size).coerceAtLeast(0)
    }

    fun budgetCategorySpentMinor(
        budget: BudgetEntity,
        transactions: Iterable<TransactionEntity>,
        zoneId: ZoneId
    ): Long = sumMinorUnits(transactions.asSequence().filter { transaction ->
        val transactionMonth = safeLocalDateFromEpochMillis(transaction.occurredAtEpochMillis, zoneId)
            ?.let(::monthKey)
        transaction.type == TransactionEntity.EXPENSE &&
            transaction.category.trim().equals(budget.category.trim(), ignoreCase = true) &&
            transactionMonth == budget.monthKey
    }.map { it.amountMinor }.asIterable())

    /**
     * Counts each category/month expense once in the overview, even if legacy data
     * contains multiple budget rows for the same category and month.
     * The underlying budget records are never modified or discarded.
     */
    fun budgetOverviewSpentMinor(
        budgets: Iterable<BudgetEntity>,
        transactions: Iterable<TransactionEntity>,
        zoneId: ZoneId
    ): Long {
        val budgetKeys = budgets.mapTo(mutableSetOf()) { budget ->
            budget.monthKey to budget.category.trim().lowercase(Locale.ROOT)
        }
        if (budgetKeys.isEmpty()) return 0L

        return sumMinorUnits(transactions.asSequence().filter { transaction ->
            val transactionMonth = safeLocalDateFromEpochMillis(transaction.occurredAtEpochMillis, zoneId)
                ?.let(::monthKey)
            transaction.type == TransactionEntity.EXPENSE &&
                transactionMonth != null &&
                (transactionMonth to transaction.category.trim().lowercase(Locale.ROOT)) in budgetKeys
        }.map { it.amountMinor }.asIterable())
    }

    private fun BigInteger.toLongSaturated(): Long = when {
        this > BigInteger.valueOf(Long.MAX_VALUE) -> Long.MAX_VALUE
        this < BigInteger.valueOf(Long.MIN_VALUE) -> Long.MIN_VALUE
        else -> toLong()
    }

    private fun boundedPercent(part: Long, whole: Long): Int {
        if (whole <= 0L) return 0
        return BigInteger.valueOf(part.coerceAtLeast(0L))
            .multiply(BigInteger.valueOf(100L))
            .divide(BigInteger.valueOf(whole))
            .coerceAtMost(BigInteger.valueOf(100L))
            .toInt()
    }

    fun budgetUsagePercent(limitMinor: Long, spentMinor: Long): Int =
        boundedPercent(spentMinor, limitMinor)

    fun savingsProgress(goal: SavingsGoalEntity): Int =
        boundedPercent(goal.savedMinor, goal.targetMinor)

    fun isOverBudget(limitMinor: Long, spentMinor: Long): Boolean =
        limitMinor >= 0L && spentMinor > limitMinor

    fun isDueOnOrBeforeToday(dueEpochDay: Long, todayEpochDay: Long): Boolean =
        dueEpochDay <= todayEpochDay

    fun safeLocalDate(epochDay: Long): LocalDate? =
        runCatching { LocalDate.ofEpochDay(epochDay) }.getOrNull()

    /**
     * Finance records use human calendar dates. Reject timestamps outside years 0001–9999
     * so corrupted extreme values cannot surface as nonsensical multi-million-year dates.
     */
    fun safeLocalDateFromEpochMillis(epochMillis: Long, zoneId: ZoneId): LocalDate? =
        runCatching { Instant.ofEpochMilli(epochMillis).atZone(zoneId).toLocalDate() }
            .getOrNull()
            ?.takeIf { it.year in 1..9999 }

    fun nextDueEpochDay(currentDueEpochDay: Long, frequency: String): Long? = runCatching {
        val dueDate = LocalDate.ofEpochDay(currentDueEpochDay)
        when (frequency) {
            RecurringPaymentEntity.WEEKLY -> dueDate.plusWeeks(1).toEpochDay()
            RecurringPaymentEntity.MONTHLY -> dueDate.plusMonths(1).toEpochDay()
            RecurringPaymentEntity.YEARLY -> dueDate.plusYears(1).toEpochDay()
            else -> null
        }
    }.getOrNull()

    /**
     * Finds the first scheduled occurrence after today without iterating through every
     * missed payment. Monthly/yearly calculations anchor to the first advanced date,
     * preserving sequential month-end clamping (for example Jan 31 -> Feb 28 -> Mar 28).
     */
    fun nextFutureDueEpochDay(currentDueEpochDay: Long, frequency: String, todayEpochDay: Long): Long? =
        runCatching {
            val firstNext = nextDueEpochDay(currentDueEpochDay, frequency) ?: return null
            if (firstNext > todayEpochDay) return firstNext
            val nextDate = LocalDate.ofEpochDay(firstNext)
            val today = LocalDate.ofEpochDay(todayEpochDay)
            when (frequency) {
                RecurringPaymentEntity.WEEKLY -> {
                    val missedDays = todayEpochDay - firstNext
                    val intervals = missedDays / 7L + 1L
                    Math.addExact(firstNext, Math.multiplyExact(intervals, 7L))
                }
                RecurringPaymentEntity.MONTHLY -> {
                    val months = java.time.temporal.ChronoUnit.MONTHS.between(
                        java.time.YearMonth.from(nextDate), java.time.YearMonth.from(today)
                    )
                    val candidate = nextDate.plusMonths(months)
                    (if (candidate.isAfter(today)) candidate else candidate.plusMonths(1)).toEpochDay()
                }
                RecurringPaymentEntity.YEARLY -> {
                    val years = (today.year - nextDate.year).toLong()
                    val candidate = nextDate.plusYears(years)
                    (if (candidate.isAfter(today)) candidate else candidate.plusYears(1)).toEpochDay()
                }
                else -> null
            }
        }.getOrNull()
}
