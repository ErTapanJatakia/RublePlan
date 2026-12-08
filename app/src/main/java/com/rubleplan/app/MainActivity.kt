package com.rubleplan.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewModelScope
import com.rubleplan.app.data.RublePlanDatabase
import com.rubleplan.app.data.TransactionEntity
import com.rubleplan.app.data.TransactionRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Locale
import java.time.YearMonth

class MainActivity : ComponentActivity() {
    private val modulesViewModel: ModulesViewModel by viewModels { ModulesViewModel.factory(RublePlanDatabase.getInstance(applicationContext)) }
    private val financeViewModel: FinanceViewModel by viewModels {
        FinanceViewModel.factory(RublePlanDatabase.getInstance(applicationContext))
    }

    override fun onResume() {
        super.onResume()
        modulesViewModel.refreshBudgetMonth()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme()) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    RublePlanScreen(financeViewModel, modulesViewModel)
                }
            }
        }
    }
}

class FinanceViewModel(private val repository: TransactionRepository) : ViewModel() {
    private val _messages = MutableSharedFlow<Int>(extraBufferCapacity = 1)
    val messages = _messages.asSharedFlow()

    val transactions = repository.observeTransactions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun add(title: String, amount: String, type: String, category: String) {
        val normalizedTitle = FinanceCalculations.normalizeRequiredText(title, FinanceCalculations.MAX_TITLE_LENGTH)
        val normalizedCategory = FinanceCalculations.normalizeRequiredText(category, FinanceCalculations.MAX_CATEGORY_LENGTH)
        val minor = FinanceCalculations.parseMoneyToMinorUnits(amount)
        if (normalizedTitle == null || normalizedCategory == null || minor == null ||
            !FinanceCalculations.isValidTransactionType(type)
        ) {
            _messages.tryEmit(R.string.operation_not_completed)
            return
        }
        viewModelScope.launch {
            try {
                repository.add(
                TransactionEntity(
                    title = normalizedTitle,
                    amountMinor = minor,
                    type = type,
                    category = normalizedCategory,
                    occurredAtEpochMillis = System.currentTimeMillis()
                    )
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _messages.tryEmit(R.string.operation_failed)
            }
        }
    }

    fun delete(transaction: TransactionEntity) {
        viewModelScope.launch {
            try { repository.delete(transaction) }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { _messages.tryEmit(R.string.operation_failed) }
        }
    }

    companion object {
        fun factory(database: RublePlanDatabase) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return FinanceViewModel(TransactionRepository(database.transactionDao())) as T
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RublePlanScreen(financeViewModel: FinanceViewModel, modulesViewModel: ModulesViewModel) {
    val context = LocalContext.current
    val snackbarHostState = remember { androidx.compose.material3.SnackbarHostState() }
    LaunchedEffect(financeViewModel, modulesViewModel) {
        launch { financeViewModel.messages.collect { snackbarHostState.showSnackbar(context.getString(it)) } }
        launch { modulesViewModel.messages.collect { snackbarHostState.showSnackbar(context.getString(it)) } }
    }
    val transactions by financeViewModel.transactions.collectAsStateWithLifecycle()
    var showAdd by remember { mutableStateOf(false) }
    var showPlanning by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<TransactionEntity?>(null) }
    var selectedMonth by remember { mutableStateOf(YearMonth.now()) }
    var lastObservedCurrentMonth by remember { mutableStateOf(YearMonth.now()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val currentMonth = YearMonth.now()
                selectedMonth = FinanceCalculations.dashboardMonthAfterResume(
                    selectedMonth = selectedMonth,
                    previouslyCurrentMonth = lastObservedCurrentMonth,
                    currentMonth = currentMonth
                )
                lastObservedCurrentMonth = currentMonth
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val visibleTransactions = transactions.filter { transaction ->
        FinanceCalculations.safeLocalDateFromEpochMillis(
            transaction.occurredAtEpochMillis,
            java.time.ZoneId.systemDefault()
        )?.let { YearMonth.from(it) } == selectedMonth
    }
    val income = FinanceCalculations.sumMinorUnits(visibleTransactions.filter { it.type == TransactionEntity.INCOME }.map { it.amountMinor })
    val expenses = FinanceCalculations.sumMinorUnits(visibleTransactions.filter { it.type == TransactionEntity.EXPENSE }.map { it.amountMinor })
    val balance = FinanceCalculations.subtractMinorUnits(income, expenses)

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = { TopAppBar(title = { Text("RublePlan  ₽") }) },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAdd = true }) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.add_transaction))
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier.fillMaxSize().widthIn(max = 840.dp).padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(onClick = { showPlanning = !showPlanning }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(if (showPlanning) R.string.hide_planning else R.string.show_planning))
                }
                if (showPlanning) {
                    FinanceModulesScreen(modulesViewModel, Modifier.weight(1f))
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { selectedMonth = selectedMonth.minusMonths(1) }, modifier = Modifier.semantics { contentDescription = context.getString(R.string.previous_month) }) { Text("‹") }
                        val selectedMonthLabel = selectedMonth.format(
                            java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())
                        )
                        Text(
                            selectedMonthLabel,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.semantics {
                                contentDescription = context.getString(
                                    R.string.selected_month_accessibility,
                                    selectedMonthLabel
                                )
                            }
                        )
                        TextButton(
                            onClick = { selectedMonth = selectedMonth.plusMonths(1) },
                            enabled = selectedMonth < YearMonth.now(),
                            modifier = Modifier.semantics { contentDescription = context.getString(R.string.next_month) }
                        ) { Text("›") }
                    }
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(stringResource(R.string.current_balance), style = MaterialTheme.typography.titleMedium)
                            Text(money(balance), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column {
                                    Text(stringResource(R.string.income))
                                    Text(money(income), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(stringResource(R.string.expenses))
                                    Text(money(expenses), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                    Text(stringResource(R.string.recent_transactions), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    if (visibleTransactions.isEmpty()) {
                        Text(stringResource(if (transactions.isEmpty()) R.string.no_transactions else R.string.no_month_transactions))
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(visibleTransactions, key = { it.id }) { transaction ->
                                TransactionRow(transaction, onDelete = { pendingDelete = transaction })
                            }
                        }
                    }
                }
            }
        }
    }
    pendingDelete?.let { transaction ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.delete_transaction_title)) },
            text = { Text(stringResource(R.string.delete_transaction_confirmation, transaction.title)) },
            confirmButton = {
                Button(onClick = {
                    financeViewModel.delete(transaction)
                    pendingDelete = null
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text(stringResource(R.string.cancel)) } }
        )
    }
    if (showAdd) {
        AddTransactionDialog(
            onDismiss = { showAdd = false },
            onSave = { title, amount, type, category ->
                financeViewModel.add(title, amount, type, category)
                showAdd = false
            }
        )
    }
}

@Composable
private fun TransactionRow(transaction: TransactionEntity, onDelete: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(transaction.title, fontWeight = FontWeight.SemiBold)
                Text(transaction.category, style = MaterialTheme.typography.bodySmall)
                val transactionDate = FinanceCalculations.safeLocalDateFromEpochMillis(
                    transaction.occurredAtEpochMillis,
                    java.time.ZoneId.systemDefault()
                )
                Text(
                    transactionDate?.format(
                        java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM)
                            .withLocale(Locale.getDefault())
                    ) ?: stringResource(R.string.transaction_date_unavailable),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                (if (transaction.type == TransactionEntity.INCOME) "+" else "−") + money(transaction.amountMinor),
                color = if (transaction.type == TransactionEntity.INCOME) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.Bold
            )
            TextButton(onClick = onDelete) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = stringResource(R.string.delete_transaction_accessibility, transaction.title)
                )
            }
        }
    }
}

@Composable
private fun AddTransactionDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(TransactionEntity.EXPENSE) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.new_transaction)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { type = TransactionEntity.EXPENSE },
                        modifier = Modifier.semantics {
                            selected = type == TransactionEntity.EXPENSE
                            role = Role.RadioButton
                        }
                    ) {
                        Text(if (type == TransactionEntity.EXPENSE) "✓ " + stringResource(R.string.expense) else stringResource(R.string.expense))
                    }
                    OutlinedButton(
                        onClick = { type = TransactionEntity.INCOME },
                        modifier = Modifier.semantics {
                            selected = type == TransactionEntity.INCOME
                            role = Role.RadioButton
                        }
                    ) {
                        Text(if (type == TransactionEntity.INCOME) "✓ " + stringResource(R.string.income_type) else stringResource(R.string.income_type))
                    }
                }
                OutlinedTextField(value = title, onValueChange = { if (it.length <= FinanceCalculations.MAX_TITLE_LENGTH) title = it }, label = { Text(stringResource(R.string.description)) }, singleLine = true)
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text(stringResource(R.string.amount_rub)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                OutlinedTextField(value = category, onValueChange = { if (it.length <= FinanceCalculations.MAX_CATEGORY_LENGTH) category = it }, label = { Text(stringResource(R.string.category)) }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                enabled = FinanceCalculations.normalizeRequiredText(title, FinanceCalculations.MAX_TITLE_LENGTH) != null &&
                    FinanceCalculations.normalizeRequiredText(category, FinanceCalculations.MAX_CATEGORY_LENGTH) != null &&
                    FinanceCalculations.parseMoneyToMinorUnits(amount) != null,
                onClick = { onSave(title, amount, type, category) }
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

private fun money(minor: Long): String {
    val formatter = NumberFormat.getCurrencyInstance(Locale.getDefault()).apply { currency = java.util.Currency.getInstance("RUB") }
    formatter.maximumFractionDigits = 2
    formatter.minimumFractionDigits = 2
    return formatter.format(BigDecimal.valueOf(minor, 2))
}
