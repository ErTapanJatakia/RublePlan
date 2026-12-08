package com.rubleplan.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rubleplan.app.data.BudgetEntity
import com.rubleplan.app.data.RecurringPaymentEntity
import com.rubleplan.app.data.SavingsGoalEntity
import com.rubleplan.app.data.TransactionEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@Composable
fun FinanceModulesScreen(viewModel: ModulesViewModel, modifier: Modifier = Modifier) {
    var tab by remember { mutableIntStateOf(0) }
    var showDialog by remember { mutableStateOf(false) }
    val addActionLabel = when (tab) {
        0 -> stringResource(R.string.add_budget)
        1 -> stringResource(R.string.add_recurring_payment)
        else -> stringResource(R.string.add_savings_goal)
    }
    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.planning), style = MaterialTheme.typography.headlineMedium)
        TabRow(selectedTabIndex = tab) {
            listOf(stringResource(R.string.budgets), stringResource(R.string.recurring), stringResource(R.string.savings)).forEachIndexed { index, label ->
                Tab(selected = tab == index, onClick = { tab = index }, text = { Text(label) })
            }
        }
        Button(onClick = { showDialog = true }, modifier = Modifier.fillMaxWidth()) { Text(addActionLabel) }
        when (tab) {
            0 -> BudgetItems(viewModel)
            1 -> RecurringItems(viewModel)
            else -> SavingsItems(viewModel)
        }
    }
    if (showDialog) {
        when (tab) {
            0 -> BudgetEntryDialog({ showDialog = false }) { category, amount -> viewModel.addBudget(category, amount); showDialog = false }
            1 -> RecurringEntryDialog({ showDialog = false }) { title, category, amount, frequency -> viewModel.addRecurring(title, category, amount, frequency); showDialog = false }
            else -> SavingsEntryDialog({ showDialog = false }) { title, amount -> viewModel.addSavingsGoal(title, amount); showDialog = false }
        }
    }
}

@Composable
private fun BudgetItems(vm: ModulesViewModel) {
    val items by vm.budgets.collectAsStateWithLifecycle()
    val transactions by vm.transactions.collectAsStateWithLifecycle()
    val displayBudgets = remember(items) { FinanceCalculations.canonicalBudgetsForDisplay(items) }
    val hiddenLegacyDuplicateCount = remember(items) { FinanceCalculations.legacyDuplicateBudgetRowCount(items) }
    val summaries = remember(displayBudgets, transactions) {
        displayBudgets.map { budget ->
            budget to FinanceCalculations.budgetCategorySpentMinor(budget, transactions, ZoneId.systemDefault())
        }
    }
    val totalLimit = FinanceCalculations.sumMinorUnits(displayBudgets.map { it.limitMinor })
    val totalSpent = FinanceCalculations.budgetOverviewSpentMinor(displayBudgets, transactions, ZoneId.systemDefault())
    val totalRemaining = FinanceCalculations.remainingBudget(totalLimit, totalSpent)
    var pendingDelete by remember { mutableStateOf<BudgetEntity?>(null) }

    if (items.isEmpty()) Text(stringResource(R.string.no_budgets))
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (hiddenLegacyDuplicateCount > 0) {
            item(key = "legacy-budget-duplicates") {
                val duplicateNotice = stringResource(R.string.legacy_duplicate_budgets_notice, hiddenLegacyDuplicateCount)
                val duplicateAccessibility = stringResource(R.string.legacy_duplicate_budgets_accessibility, hiddenLegacyDuplicateCount)
                Text(
                    duplicateNotice,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.fillMaxWidth().semantics {
                        contentDescription = duplicateAccessibility
                    }
                )
            }
        }
        if (summaries.isNotEmpty()) {
            item(key = "budget-overview") {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(stringResource(R.string.budget_overview), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.total_budget_limit, formatRub(totalLimit)))
                        Text(stringResource(R.string.total_spent, formatRub(totalSpent)))
                        Text(
                            stringResource(R.string.total_remaining, formatRub(totalRemaining)),
                            color = if (totalRemaining < 0L) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        )
                        val totalUsage = FinanceCalculations.budgetUsagePercent(totalLimit, totalSpent)
                        val usageDescription = stringResource(R.string.budget_usage_accessibility, totalUsage)
                        LinearProgressIndicator(
                            progress = { totalUsage / 100f },
                            modifier = Modifier.fillMaxWidth().semantics {
                                contentDescription = usageDescription
                            }
                        )
                    }
                }
            }
        }
        items(summaries, key = { it.first.id }) { (item, spent) ->
            val remaining = FinanceCalculations.remainingBudget(item.limitMinor, spent)
            val overBudget = FinanceCalculations.isOverBudget(item.limitMinor, spent)
            val usage = FinanceCalculations.budgetUsagePercent(item.limitMinor, spent)
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(14.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(item.category, style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.limit_rub, formatRub(item.limitMinor)))
                        Text(stringResource(R.string.spent_rub, formatRub(spent)))
                        Text(
                            stringResource(R.string.remaining_rub, formatRub(remaining)),
                            color = if (overBudget) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        )
                        val categoryUsageDescription = stringResource(R.string.category_budget_usage_accessibility, item.category, usage)
                        LinearProgressIndicator(
                            progress = { usage / 100f },
                            modifier = Modifier.fillMaxWidth().semantics {
                                contentDescription = categoryUsageDescription
                            }
                        )
                        Text(
                            stringResource(if (overBudget) R.string.budget_over_limit else R.string.budget_on_track, usage),
                            color = if (overBudget) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    val deleteDescription = stringResource(R.string.delete_budget_accessibility, item.category)
                    TextButton(
                        onClick = { pendingDelete = item },
                        modifier = Modifier.semantics { contentDescription = deleteDescription }
                    ) { Text(stringResource(R.string.delete)) }
                }
            }
        }
    }
    pendingDelete?.let { item ->
        DeleteItemConfirmationDialog(
            itemName = item.category,
            close = { pendingDelete = null },
            confirm = { vm.deleteBudget(item); pendingDelete = null }
        )
    }
}

@Composable
private fun RecurringItems(vm: ModulesViewModel) {
    val items by vm.recurring.collectAsStateWithLifecycle()
    val todayEpochDay by vm.todayEpochDay.collectAsStateWithLifecycle()
    val today = remember(todayEpochDay) { FinanceCalculations.safeLocalDate(todayEpochDay) ?: LocalDate.now() }
    var pendingDelete by remember { mutableStateOf<RecurringPaymentEntity?>(null) }
    if (items.isEmpty()) Text(stringResource(R.string.no_recurring))
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(items, key = { it.id }) { item ->
            val dueDate = FinanceCalculations.safeLocalDate(item.nextDueEpochDay)
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(14.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(item.title, style = MaterialTheme.typography.titleMedium)
                        val frequencyLabel = when (item.frequency) {
                            RecurringPaymentEntity.WEEKLY -> stringResource(R.string.frequency_weekly)
                            RecurringPaymentEntity.MONTHLY -> stringResource(R.string.frequency_monthly)
                            RecurringPaymentEntity.YEARLY -> stringResource(R.string.frequency_yearly)
                            else -> stringResource(R.string.frequency_unknown)
                        }
                        Text(item.category + " • " + frequencyLabel + " • " + formatRub(item.amountMinor))
                        val localizedDueDate = dueDate?.format(
                            DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.getDefault())
                        )
                        Text(
                            when {
                                dueDate == null -> stringResource(R.string.due_date_unavailable)
                                dueDate.isBefore(today) -> stringResource(R.string.due_overdue, localizedDueDate!!)
                                dueDate.isEqual(today) -> stringResource(R.string.due_today, localizedDueDate!!)
                                else -> stringResource(R.string.due_date, localizedDueDate!!)
                            },
                            color = if (dueDate == null || dueDate.isBefore(today)) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column {
                        val markPaidDescription = stringResource(R.string.mark_recurring_paid_accessibility, item.title)
                        val deleteDescription = stringResource(R.string.delete_recurring_accessibility, item.title)
                        TextButton(
                            onClick = { vm.markRecurringPaid(item) },
                            enabled = item.isActive &&
                                dueDate != null &&
                                !dueDate.isAfter(today) &&
                                FinanceCalculations.nextDueEpochDay(item.nextDueEpochDay, item.frequency) != null,
                            modifier = Modifier.semantics { contentDescription = markPaidDescription }
                        ) { Text(stringResource(R.string.mark_paid)) }
                        TextButton(
                            onClick = { pendingDelete = item },
                            modifier = Modifier.semantics { contentDescription = deleteDescription }
                        ) { Text(stringResource(R.string.delete)) }
                    }
                }
            }
        }
    }
    pendingDelete?.let { item ->
        DeleteItemConfirmationDialog(
            itemName = item.title,
            close = { pendingDelete = null },
            confirm = { vm.deleteRecurring(item); pendingDelete = null }
        )
    }
}

@Composable
private fun SavingsItems(vm: ModulesViewModel) {
    val goals by vm.savings.collectAsStateWithLifecycle()
    var selectedGoal by remember { mutableStateOf<SavingsGoalEntity?>(null) }
    var pendingDelete by remember { mutableStateOf<SavingsGoalEntity?>(null) }
    if (goals.isEmpty()) Text(stringResource(R.string.no_savings))
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(goals, key = { it.id }) { goal ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(goal.title, style = MaterialTheme.typography.titleMedium)
                    Text(formatRub(goal.savedMinor) + " / " + formatRub(goal.targetMinor))
                    val progressPercent = FinanceCalculations.savingsProgress(goal)
                    val progress = progressPercent / 100f
                    val progressDescription = stringResource(R.string.savings_progress_accessibility, goal.title, progressPercent)
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth().semantics {
                            contentDescription = progressDescription
                        }
                    )
                    Text(if (goal.savedMinor >= goal.targetMinor) stringResource(R.string.goal_reached) else
                        stringResource(R.string.remaining_amount_rub, formatRub(FinanceCalculations.subtractMinorUnits(goal.targetMinor, goal.savedMinor).coerceAtLeast(0))))
                    val addContributionDescription = stringResource(R.string.add_contribution_for_goal_accessibility, goal.title)
                    val deleteDescription = stringResource(R.string.delete_savings_goal_accessibility, goal.title)
                    TextButton(
                        onClick = { selectedGoal = goal },
                        enabled = goal.savedMinor < goal.targetMinor,
                        modifier = Modifier.semantics { contentDescription = addContributionDescription }
                    ) { Text(stringResource(R.string.add_contribution)) }
                    TextButton(
                        onClick = { pendingDelete = goal },
                        modifier = Modifier.semantics { contentDescription = deleteDescription }
                    ) { Text(stringResource(R.string.delete)) }
                }
            }
        }
    }
    selectedGoal?.let { goal ->
        ContributionDialog(goal, close = { selectedGoal = null }) { amount ->
            vm.contribute(goal, amount)
            selectedGoal = null
        }
    }
    pendingDelete?.let { goal ->
        DeleteItemConfirmationDialog(
            itemName = goal.title,
            close = { pendingDelete = null },
            confirm = { vm.deleteSavings(goal); pendingDelete = null }
        )
    }
}


@Composable
private fun DeleteItemConfirmationDialog(
    itemName: String,
    close: () -> Unit,
    confirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = close,
        title = { Text(stringResource(R.string.delete_item_title)) },
        text = { Text(stringResource(R.string.delete_item_confirmation, itemName)) },
        confirmButton = {
            TextButton(onClick = confirm) {
                Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = close) { Text(stringResource(R.string.cancel)) }
        }
    )
}

@Composable
private fun ContributionDialog(
    goal: com.rubleplan.app.data.SavingsGoalEntity,
    close: () -> Unit,
    save: (String) -> Unit
) {
    var amount by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(stringResource(R.string.add_to_goal, goal.title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.remaining_amount_rub, formatRubNumber(FinanceCalculations.subtractMinorUnits(goal.targetMinor, goal.savedMinor).coerceAtLeast(0))))
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text(stringResource(R.string.contribution_rub)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(onClick = { save(amount) }, enabled = validMoney(amount)) { Text(stringResource(R.string.add_contribution)) }
        },
        dismissButton = { TextButton(onClick = close) { Text(stringResource(R.string.cancel)) } }
    )
}

@Composable
private fun BudgetEntryDialog(close: () -> Unit, save: (String, String) -> Unit) {
    var category by remember { mutableStateOf("") }; var amount by remember { mutableStateOf("") }
    EntryDialog(stringResource(R.string.monthly_budget), close, { save(category, amount) }, FinanceCalculations.normalizeRequiredText(category, FinanceCalculations.MAX_CATEGORY_LENGTH) != null && validMoney(amount)) {
        OutlinedTextField(category, { if (it.length <= FinanceCalculations.MAX_CATEGORY_LENGTH) category = it }, label = { Text(stringResource(R.string.category)) }, singleLine = true)
        OutlinedTextField(amount, { amount = it }, label = { Text(stringResource(R.string.monthly_limit_rub)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
    }
}

@Composable
private fun RecurringEntryDialog(close: () -> Unit, save: (String, String, String, String) -> Unit) {
    var title by remember { mutableStateOf("") }; var category by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }; var frequency by remember { mutableStateOf(RecurringPaymentEntity.MONTHLY) }
    EntryDialog(stringResource(R.string.recurring_payment), close, { save(title, category, amount, frequency) },
        FinanceCalculations.normalizeRequiredText(title, FinanceCalculations.MAX_TITLE_LENGTH) != null &&
            FinanceCalculations.normalizeRequiredText(category, FinanceCalculations.MAX_CATEGORY_LENGTH) != null && validMoney(amount)) {
        OutlinedTextField(title, { if (it.length <= FinanceCalculations.MAX_TITLE_LENGTH) title = it }, label = { Text(stringResource(R.string.payment_name)) }, singleLine = true)
        OutlinedTextField(category, { if (it.length <= FinanceCalculations.MAX_CATEGORY_LENGTH) category = it }, label = { Text(stringResource(R.string.category_label)) }, singleLine = true)
        OutlinedTextField(amount, { amount = it }, label = { Text(stringResource(R.string.amount_rub)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(
                RecurringPaymentEntity.WEEKLY to stringResource(R.string.frequency_weekly),
                RecurringPaymentEntity.MONTHLY to stringResource(R.string.frequency_monthly),
                RecurringPaymentEntity.YEARLY to stringResource(R.string.frequency_yearly)
            ).forEach { (value, label) ->
                TextButton(
                    onClick = { frequency = value },
                    modifier = Modifier.semantics {
                        selected = frequency == value
                        role = Role.RadioButton
                    }
                ) {
                    Text(if (frequency == value) "✓ $label" else label)
                }
            }
        }
    }
}

@Composable
private fun SavingsEntryDialog(close: () -> Unit, save: (String, String) -> Unit) {
    var title by remember { mutableStateOf("") }; var amount by remember { mutableStateOf("") }
    EntryDialog(stringResource(R.string.savings_goal), close, { save(title, amount) },
        FinanceCalculations.normalizeRequiredText(title, FinanceCalculations.MAX_TITLE_LENGTH) != null && validMoney(amount)) {
        OutlinedTextField(title, { if (it.length <= FinanceCalculations.MAX_TITLE_LENGTH) title = it }, label = { Text(stringResource(R.string.goal_name)) }, singleLine = true)
        OutlinedTextField(amount, { amount = it }, label = { Text(stringResource(R.string.target_rub)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
    }
}

@Composable
private fun EntryDialog(title: String, close: () -> Unit, save: () -> Unit, enabled: Boolean, fields: @Composable () -> Unit) {
    AlertDialog(onDismissRequest = close, title = { Text(title) },
        text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { fields() } },
        confirmButton = { Button(onClick = save, enabled = enabled) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = close) { Text(stringResource(R.string.cancel)) } })
}

private fun validMoney(value: String): Boolean =
    FinanceCalculations.parseMoneyToMinorUnits(value) != null

private fun formatRub(minor: Long): String =
    java.text.NumberFormat.getCurrencyInstance(Locale.getDefault()).apply {
        currency = java.util.Currency.getInstance("RUB")
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }.format(java.math.BigDecimal.valueOf(minor, 2))

private fun formatRubNumber(minor: Long): String =
    java.text.NumberFormat.getNumberInstance(Locale.getDefault()).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }.format(java.math.BigDecimal.valueOf(minor, 2))
