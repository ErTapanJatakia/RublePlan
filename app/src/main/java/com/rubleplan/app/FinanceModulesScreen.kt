package com.rubleplan.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rubleplan.app.data.RecurringPaymentEntity
import com.rubleplan.app.data.TransactionEntity
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

@Composable
fun FinanceModulesScreen(viewModel: ModulesViewModel) {
    var tab by remember { mutableIntStateOf(0) }
    var showDialog by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Planning", style = MaterialTheme.typography.headlineMedium)
        TabRow(selectedTabIndex = tab) {
            listOf("Budgets", "Recurring", "Savings").forEachIndexed { index, label ->
                Tab(selected = tab == index, onClick = { tab = index }, text = { Text(label) })
            }
        }
        Button(onClick = { showDialog = true }, modifier = Modifier.fillMaxWidth()) { Text("Add item") }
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
    if (items.isEmpty()) Text("No monthly budgets yet.")
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(items, key = { it.id }) { item ->
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(14.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(item.category, style = MaterialTheme.typography.titleMedium)
                        val month = item.monthKey
                        val spent = transactions.filter { transaction ->
                            transaction.type == TransactionEntity.EXPENSE &&
                                transaction.category.equals(item.category, ignoreCase = true) &&
                                Instant.ofEpochMilli(transaction.occurredAtEpochMillis)
                                    .atZone(ZoneId.systemDefault()).toLocalDate().toString().startsWith(month)
                        }.sumOf { it.amountMinor }
                        Text("Limit: ₽" + String.format(Locale.ROOT, "%.2f", item.limitMinor / 100.0))
                        Text("Spent: ₽" + String.format(Locale.ROOT, "%.2f", spent / 100.0))
                        Text("Remaining: ₽" + String.format(Locale.ROOT, "%.2f", (item.limitMinor - spent) / 100.0),
                            color = if (spent > item.limitMinor) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                    }
                    TextButton(onClick = { vm.deleteBudget(item) }) { Text("Delete") }
                }
            }
        }
    }
}

@Composable
private fun RecurringItems(vm: ModulesViewModel) {
    val items by vm.recurring.collectAsStateWithLifecycle()
    if (items.isEmpty()) Text("No recurring payments yet.")
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(items, key = { it.id }) { item ->
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(14.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(item.title, style = MaterialTheme.typography.titleMedium)
                        Text(item.category + " • " + item.frequency + " • " + item.amountMinor + " kopecks")
                    }
                    Column {
                        TextButton(onClick = { vm.markRecurringPaid(item) }) { Text("Mark paid") }
                        TextButton(onClick = { vm.deleteRecurring(item) }) { Text("Delete") }
                    }
                }
            }
        }
    }
}

@Composable
private fun SavingsItems(vm: ModulesViewModel) {
    val goals by vm.savings.collectAsStateWithLifecycle()
    if (goals.isEmpty()) Text("No savings goals yet.")
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(goals, key = { it.id }) { goal ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(goal.title, style = MaterialTheme.typography.titleMedium)
                    Text(goal.savedMinor.toString() + " / " + goal.targetMinor.toString() + " kopecks")
                    val progress = if (goal.targetMinor > 0) (goal.savedMinor.toFloat() / goal.targetMinor).coerceIn(0f, 1f) else 0f
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                    TextButton(onClick = { vm.contribute(goal, "100") }) { Text("Add ₽100") }
                    TextButton(onClick = { vm.deleteSavings(goal) }) { Text("Delete") }
                }
            }
        }
    }
}

@Composable
private fun BudgetEntryDialog(close: () -> Unit, save: (String, String) -> Unit) {
    var category by remember { mutableStateOf("") }; var amount by remember { mutableStateOf("") }
    EntryDialog("Monthly budget", close, { save(category, amount) }, category.isNotBlank() && validMoney(amount)) {
        OutlinedTextField(category, { category = it }, label = { Text("Category") })
        OutlinedTextField(amount, { amount = it }, label = { Text("Monthly limit (₽)") })
    }
}

@Composable
private fun RecurringEntryDialog(close: () -> Unit, save: (String, String, String, String) -> Unit) {
    var title by remember { mutableStateOf("") }; var category by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }; var frequency by remember { mutableStateOf(RecurringPaymentEntity.MONTHLY) }
    EntryDialog("Recurring payment", close, { save(title, category, amount, frequency) }, title.isNotBlank() && category.isNotBlank() && validMoney(amount)) {
        OutlinedTextField(title, { title = it }, label = { Text("Payment name") })
        OutlinedTextField(category, { category = it }, label = { Text("Category") })
        OutlinedTextField(amount, { amount = it }, label = { Text("Amount (₽)") })
        Row { listOf(RecurringPaymentEntity.WEEKLY, RecurringPaymentEntity.MONTHLY, RecurringPaymentEntity.YEARLY).forEach { TextButton(onClick = { frequency = it }) { Text(if (frequency == it) "✓ " + it else it) } } }
    }
}

@Composable
private fun SavingsEntryDialog(close: () -> Unit, save: (String, String) -> Unit) {
    var title by remember { mutableStateOf("") }; var amount by remember { mutableStateOf("") }
    EntryDialog("Savings goal", close, { save(title, amount) }, title.isNotBlank() && validMoney(amount)) {
        OutlinedTextField(title, { title = it }, label = { Text("Goal name") })
        OutlinedTextField(amount, { amount = it }, label = { Text("Target (₽)") })
    }
}

@Composable
private fun EntryDialog(title: String, close: () -> Unit, save: () -> Unit, enabled: Boolean, fields: @Composable () -> Unit) {
    AlertDialog(onDismissRequest = close, title = { Text(title) },
        text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { fields() } },
        confirmButton = { Button(onClick = save, enabled = enabled) { Text("Save") } },
        dismissButton = { TextButton(onClick = close) { Text("Cancel") } })
}

private fun validMoney(value: String): Boolean =
    value.trim().replace(',', '.').toBigDecimalOrNull()?.let { it > java.math.BigDecimal.ZERO } == true
