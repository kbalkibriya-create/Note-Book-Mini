package com.example.ui.vm

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.NoteBookMiniApp
import com.example.core.BackupPreview
import com.example.core.BackupResult
import com.example.core.DateUtil
import com.example.core.LiveRateFetcher
import com.example.core.SecurityManager
import com.example.core.SimpleTransferResult
import com.example.data.db.*
import com.example.data.prefs.AppAccent
import com.example.data.prefs.AppThemeMode
import com.example.data.prefs.LockMode
import com.example.data.prefs.UserSettings
import com.example.data.prefs.usesBiometric
import com.example.domain.AccountingEngine
import com.example.domain.DashboardMetrics
import com.example.domain.MonthlySummary
import com.example.domain.YearlySummary
import com.example.export.ReportExportRequest
import com.example.reminder.BudgetAlertNotifier
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

enum class ToastType { SAVED, EDITED, DELETED, UNSAVED, WARNING, INFO }

data class ToastBanner(
    val id: Long = System.nanoTime(),
    val message: String,
    val type: ToastType
)

data class AppUiState(
    val settings: UserSettings = UserSettings(),
    val currencies: List<CurrencyEntity> = emptyList(),
    val currenciesByCode: Map<String, CurrencyEntity> = emptyMap(),
    val countries: List<CountryEntity> = emptyList(),
    val exchangeRates: List<ExchangeRateEntity> = emptyList(),
    val incomeCategories: List<IncomeCategoryEntity> = emptyList(),
    val expenseCategories: List<ExpenseCategoryEntity> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
    val txAttachments: List<TransactionAttachmentEntity> = emptyList(),
    val rentRecords: List<RentRecordEntity> = emptyList(),
    val bills: List<BillEntity> = emptyList(),
    val marketRecords: List<MarketRecordEntity> = emptyList(),
    val marketItems: List<MarketItemEntity> = emptyList(),
    val loans: List<LoanEntity> = emptyList(),
    val loanPayments: List<LoanPaymentEntity> = emptyList(),
    val savingsGoals: List<SavingsGoalEntity> = emptyList(),
    val savingsTransactions: List<SavingsTransactionEntity> = emptyList(),
    val budgets: List<BudgetEntity> = emptyList(),
    val notes: List<NoteEntity> = emptyList(),
    val noteAttachments: List<NoteAttachmentEntity> = emptyList(),
    val reminders: List<ReminderEntity> = emptyList(),
    val backupHistory: List<BackupHistoryEntity> = emptyList(),
    val dashboard: DashboardMetrics? = null,
    val baseCurrencyEntity: CurrencyEntity = Iso4217Data.currencies.first(),
    val isLocked: Boolean = false,
    val toastMessage: String? = null,
    val toastBanner: ToastBanner? = null
)

private data class CoreSlice(
    val settings: UserSettings,
    val currencies: List<CurrencyEntity>,
    val countries: List<CountryEntity>,
    val rates: List<ExchangeRateEntity>,
    val incCats: List<IncomeCategoryEntity>,
    val expCats: List<ExpenseCategoryEntity>
)

private data class LedgerSlice(
    val txs: List<TransactionEntity>,
    val txAtts: List<TransactionAttachmentEntity>,
    val rents: List<RentRecordEntity>,
    val bills: List<BillEntity>,
    val markets: List<MarketRecordEntity>,
    val marketItems: List<MarketItemEntity>
)

private data class ExtraSlice(
    val loans: List<LoanEntity>,
    val loanPays: List<LoanPaymentEntity>,
    val goals: List<SavingsGoalEntity>,
    val savTxs: List<SavingsTransactionEntity>,
    val budgets: List<BudgetEntity>,
    val notes: List<NoteEntity>,
    val noteAtts: List<NoteAttachmentEntity>,
    val reminders: List<ReminderEntity>,
    val backups: List<BackupHistoryEntity>
)

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as NoteBookMiniApp).container
    val repo = container.financeRepository
    val settingsRepo = container.settingsRepository
    val storage = container.storageManager
    val backupManager = container.backupManager
    val jsonCsvHelper = container.jsonCsvBackupHelper
    val reportExporter = container.reportExporter

    private val _isLocked = MutableStateFlow(false)
    private val _toast = MutableStateFlow<ToastBanner?>(null)
    private val _recurringRules = MutableStateFlow<List<com.example.core.RecurringExpenseRule>>(emptyList())
    val recurringRules: StateFlow<List<com.example.core.RecurringExpenseRule>> = _recurringRules.asStateFlow()
    private val _bakiProducts = MutableStateFlow<Map<Long, List<com.example.core.BakiProductItem>>>(emptyMap())
    val bakiProducts: StateFlow<Map<Long, List<com.example.core.BakiProductItem>>> = _bakiProducts.asStateFlow()
    private var lockCheckedOnLaunch = false
    private val alertedBudgets = mutableMapOf<String, Int>() // key: yearMonth:scope -> highest alerted level (1=warn, 2=exceeded)

    private val coreFlow = combine(
        settingsRepo.settingsFlow,
        repo.currencies,
        repo.countries,
        repo.exchangeRates,
        repo.incomeCategories,
        repo.expenseCategories
    ) { arr: Array<Any?> ->
        @Suppress("UNCHECKED_CAST")
        CoreSlice(
            settings = arr[0] as UserSettings,
            currencies = arr[1] as List<CurrencyEntity>,
            countries = arr[2] as List<CountryEntity>,
            rates = arr[3] as List<ExchangeRateEntity>,
            incCats = arr[4] as List<IncomeCategoryEntity>,
            expCats = arr[5] as List<ExpenseCategoryEntity>
        )
    }

    private val ledgerFlow = combine(
        repo.allTransactions,
        repo.allTxAttachments,
        repo.rentRecords,
        repo.bills,
        repo.marketRecords,
        repo.allMarketItems
    ) { arr: Array<Any?> ->
        @Suppress("UNCHECKED_CAST")
        LedgerSlice(
            txs = arr[0] as List<TransactionEntity>,
            txAtts = arr[1] as List<TransactionAttachmentEntity>,
            rents = arr[2] as List<RentRecordEntity>,
            bills = arr[3] as List<BillEntity>,
            markets = arr[4] as List<MarketRecordEntity>,
            marketItems = arr[5] as List<MarketItemEntity>
        )
    }

    private val extraPart1 = combine(
        repo.loans,
        repo.loanPayments,
        repo.savingsGoals,
        repo.savingsTransactions,
        repo.budgets
    ) { loans, loanPays, goals, savTxs, budgets ->
        listOf(loans, loanPays, goals, savTxs, budgets)
    }

    private val extraPart2 = combine(
        repo.notes,
        repo.noteAttachments,
        repo.reminders,
        repo.backupHistory
    ) { notes, noteAtts, reminders, backups ->
        listOf(notes, noteAtts, reminders, backups)
    }

    @Suppress("UNCHECKED_CAST")
    private val extraFlow = combine(extraPart1, extraPart2) { p1, p2 ->
        ExtraSlice(
            loans = p1[0] as List<LoanEntity>,
            loanPays = p1[1] as List<LoanPaymentEntity>,
            goals = p1[2] as List<SavingsGoalEntity>,
            savTxs = p1[3] as List<SavingsTransactionEntity>,
            budgets = p1[4] as List<BudgetEntity>,
            notes = p2[0] as List<NoteEntity>,
            noteAtts = p2[1] as List<NoteAttachmentEntity>,
            reminders = p2[2] as List<ReminderEntity>,
            backups = p2[3] as List<BackupHistoryEntity>
        )
    }

    val uiState: StateFlow<AppUiState> = combine(
        coreFlow,
        ledgerFlow,
        extraFlow,
        _isLocked,
        _toast
    ) { core, ledger, extra, locked, toast ->
        val byCode = if (core.currencies.isNotEmpty()) {
            core.currencies.associateBy { it.code }
        } else {
            Iso4217Data.currencies.associateBy { it.code }
        }
        val baseCur = byCode[core.settings.baseCurrency] ?: Iso4217Data.currencies.first()
        val catColors = buildMap<String, Long> {
            core.expCats.forEach { put(it.nameEn, it.colorHex); put(it.nameBn, it.colorHex) }
            core.incCats.forEach { put(it.nameEn, it.colorHex); put(it.nameBn, it.colorHex) }
        }
        val metrics = AccountingEngine.calculateDashboardMetrics(
            transactions = ledger.txs,
            savingsGoals = extra.goals,
            rentRecords = ledger.rents,
            loans = extra.loans,
            baseCurrency = core.settings.baseCurrency,
            currenciesByCode = byCode,
            categoryColors = catColors
        )

        AppUiState(
            settings = core.settings,
            currencies = if (core.currencies.isNotEmpty()) core.currencies else Iso4217Data.currencies,
            currenciesByCode = byCode,
            countries = if (core.countries.isNotEmpty()) core.countries else Iso4217Data.countries,
            exchangeRates = core.rates,
            incomeCategories = core.incCats,
            expenseCategories = core.expCats,
            transactions = ledger.txs,
            txAttachments = ledger.txAtts,
            rentRecords = ledger.rents,
            bills = ledger.bills,
            marketRecords = ledger.markets,
            marketItems = ledger.marketItems,
            loans = extra.loans,
            loanPayments = extra.loanPays,
            savingsGoals = extra.goals,
            savingsTransactions = extra.savTxs,
            budgets = extra.budgets,
            notes = extra.notes,
            noteAttachments = extra.noteAtts,
            reminders = extra.reminders,
            backupHistory = extra.backups,
            dashboard = metrics,
            baseCurrencyEntity = baseCur,
            isLocked = locked,
            toastMessage = toast?.message,
            toastBanner = toast
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AppUiState()
    )

    init {
        viewModelScope.launch {
            settingsRepo.settingsFlow.first().let { s ->
                val shouldLock = s.lockMode != LockMode.OFF &&
                    (s.lockMode.usesBiometric() || !s.pinHash.isNullOrBlank())
                if (!lockCheckedOnLaunch && shouldLock) {
                    _isLocked.value = true
                }
                lockCheckedOnLaunch = true
                // Silently sync live market FX rates if enabled and older than 6 hours (graceful offline fallback)
                if (s.onlineRatesEnabled && System.currentTimeMillis() - s.lastRateSyncMs > 6L * 60L * 60L * 1000L) {
                    syncLiveCurrencyRates(silent = true)
                }
                // Automatically generate due recurring monthly expenses (house rent, bills, custom) for current month
                loadAndRunRecurringExpenses(silentWhenZero = true)
                // Ensure unique offline virtual card details exist (card number, CVV, expiry)
                settingsRepo.ensureVirtualCardDetails()
                // Load itemized products attached to Baki Khata entries
                _bakiProducts.value = repo.getBakiProductsMap()
            }
        }
        // Automatically watch monthly budget usage and trigger warning notifications
        viewModelScope.launch {
            uiState.collect { st ->
                checkBudgetThresholds(st)
            }
        }
    }

    private fun checkBudgetThresholds(st: AppUiState) {
        if (!st.settings.remindersEnabled || st.budgets.isEmpty() || st.transactions.isEmpty()) return
        val (cy, cm) = DateUtil.currentYearMonth()
        val monthKey = DateUtil.yearMonthKey(cy, cm)
        val monthBudgets = st.budgets.filter { it.yearMonth == monthKey && it.currencyCode == st.settings.baseCurrency }
        if (monthBudgets.isEmpty()) return
        val summary = monthlySummary(cy, cm)
        val isBn = st.settings.language == "bn"
        val baseCur = st.baseCurrencyEntity

        for (b in monthBudgets) {
            if (b.limitMinor <= 0L) continue
            val spent = computeBudgetSpentMinor(b, cy, cm, st, summary)
            val pct = ((spent.toDouble() / b.limitMinor.toDouble()) * 100.0).toInt()
            val key = "${b.yearMonth}:${b.scopeKey}"
            val prevLevel = alertedBudgets[key] ?: 0
            val level = when {
                pct >= 100 -> 2
                pct >= b.warningPercent -> 1
                else -> 0
            }
            if (level > prevLevel) {
                alertedBudgets[key] = level
                val fmtSpent = com.example.core.Money.format(spent, baseCur.symbol, baseCur.decimalDigits, st.settings.useBengaliDigits)
                val fmtLimit = com.example.core.Money.format(b.limitMinor, baseCur.symbol, baseCur.decimalDigits, st.settings.useBengaliDigits)
                val title = if (level == 2) {
                    if (isBn) "বাজেট অতিক্রম করেছে!" else "Budget Limit Exceeded!"
                } else {
                    if (isBn) "বাজেট সতর্কতা ($pct%)" else "Budget Warning ($pct%)"
                }
                val msg = if (isBn) {
                    "${b.displayName}: $fmtSpent / $fmtLimit খরচ হয়েছে"
                } else {
                    "${b.displayName}: Spent $fmtSpent of $fmtLimit"
                }
                BudgetAlertNotifier.sendBudgetWarning(getApplication(), key.hashCode(), title, msg)
                showToast("$title — ${b.displayName} ($pct%)", ToastType.WARNING)
            }
        }
    }

    /**
     * Exact minor-unit spent calculation for any BudgetEntity scope:
     * OVERALL, RENT, BILLS, GROCERY, or per-category CAT:<categoryId>.
     */
    fun computeBudgetSpentMinor(
        budget: BudgetEntity,
        year: Int,
        month: Int,
        st: AppUiState = uiState.value,
        cachedSummary: MonthlySummary? = null
    ): Long {
        val summary = cachedSummary ?: monthlySummary(year, month)
        return when {
            budget.scopeKey == "OVERALL" -> summary.expenseMinor
            budget.scopeKey == "RENT" -> summary.rentPaidMinor
            budget.scopeKey == "BILLS" -> summary.billsPaidMinor
            budget.scopeKey == "GROCERY" -> summary.marketExpenseMinor
            budget.scopeKey.startsWith("CAT:") || budget.categoryId != null -> {
                val catId = budget.categoryId ?: budget.scopeKey.removePrefix("CAT:").toLongOrNull()
                val cat = st.expenseCategories.firstOrNull { it.id == catId }
                val start = DateUtil.monthStartMs(year, month)
                val end = DateUtil.monthEndMs(year, month)
                st.transactions.filter { tx ->
                    tx.type == TxType.EXPENSE && tx.dateMs in start..end && (
                        (catId != null && tx.categoryId == catId) ||
                            tx.categoryNameSnapshot.equals(budget.displayName, true) ||
                            (cat != null && (
                                tx.categoryNameSnapshot.equals(cat.nameEn, true) ||
                                    tx.categoryNameSnapshot.equals(cat.nameBn, true)
                                ))
                        )
                }.fold(0L) { acc, tx ->
                    val b = AccountingEngine.resolveBaseMinor(tx, st.settings.baseCurrency, st.currenciesByCode)
                    if (b != null) com.example.core.Money.safeAdd(acc, b) else acc
                }
            }
            else -> summary.expenseByCategory.firstOrNull { it.categoryName.equals(budget.displayName, true) }?.amountMinor ?: 0L
        }
    }

    fun recheckBudgetAlerts(yearMonth: String, scopeKey: String) {
        alertedBudgets.remove("$yearMonth:$scopeKey")
        viewModelScope.launch {
            // Brief delay lets Room flow emit the updated budget
            kotlinx.coroutines.delay(180)
            checkBudgetThresholds(uiState.value)
        }
    }

    // --- Baki Khata Itemized Products CRUD ---
    fun loadBakiProducts() {
        viewModelScope.launch {
            _bakiProducts.value = repo.getBakiProductsMap()
        }
    }

    fun saveProductsForLoan(loanId: Long, items: List<com.example.core.BakiProductItem>) {
        viewModelScope.launch {
            val map = repo.getBakiProductsMap().toMutableMap()
            if (items.isEmpty()) map.remove(loanId) else map[loanId] = items
            repo.saveBakiProductsMap(map)
            _bakiProducts.value = map
        }
    }

    fun addProductToExistingLoan(loan: LoanEntity, item: com.example.core.BakiProductItem) {
        viewModelScope.launch {
            val isBn = settingsRepo.settingsFlow.first().language == "bn"
            val map = repo.getBakiProductsMap().toMutableMap()
            val updatedList = (map[loan.id].orEmpty()) + item
            map[loan.id] = updatedList
            repo.saveBakiProductsMap(map)
            _bakiProducts.value = map
            val newPrincipal = com.example.core.Money.safeAdd(loan.principalMinor, item.totalMinor)
            repo.updateLoan(
                loan.copy(
                    principalMinor = newPrincipal,
                    isSettled = loan.settledMinor >= newPrincipal
                )
            )
            showToast(
                if (isBn) "\"${item.productName}\" বাকি তালিকায় যোগ হয়েছে" else "Added \"${item.productName}\" to due ledger",
                ToastType.SAVED
            )
        }
    }

    fun deleteProductFromLoan(loan: LoanEntity, productId: Long) {
        viewModelScope.launch {
            val isBn = settingsRepo.settingsFlow.first().language == "bn"
            val map = repo.getBakiProductsMap().toMutableMap()
            val cur = map[loan.id].orEmpty()
            val removed = cur.firstOrNull { it.id == productId } ?: return@launch
            val next = cur.filterNot { it.id == productId }
            if (next.isEmpty()) map.remove(loan.id) else map[loan.id] = next
            repo.saveBakiProductsMap(map)
            _bakiProducts.value = map
            val newPrincipal = com.example.core.Money.safeSubtract(loan.principalMinor, removed.totalMinor)
                .coerceAtLeast(loan.settledMinor)
            repo.updateLoan(
                loan.copy(
                    principalMinor = newPrincipal,
                    isSettled = loan.settledMinor >= newPrincipal
                )
            )
            showToast(if (isBn) "পণ্য মুছে ফেলা হয়েছে" else "Product removed", ToastType.DELETED)
        }
    }

    fun sendBudgetTestAlert() = viewModelScope.launch {
        val st = uiState.value
        val isBn = st.settings.language == "bn"
        val title = if (isBn) "বাজেট সতর্কতা (টেস্ট)" else "Budget Warning (Test)"
        val msg = if (isBn) "মাসিক খরচের সীমা অতিক্রম করলে আপনি ঠিক এভাবেই অফলাইন পুশ নোটিফিকেশন পাবেন।"
        else "This is how you'll receive offline push warnings when monthly expenses exceed your threshold."
        BudgetAlertNotifier.sendBudgetWarning(getApplication(), 90101, title, msg)
        showToast(if (isBn) "বাজেট টেস্ট নোটিফিকেশন পাঠানো হয়েছে" else "Budget test alert sent", ToastType.WARNING)
    }

    fun onAppBackgrounded() {
        viewModelScope.launch {
            settingsRepo.setLastBackgroundAtMs(System.currentTimeMillis())
        }
    }

    fun onAppForegrounded() {
        viewModelScope.launch {
            val s = settingsRepo.settingsFlow.first()
            val shouldLock = s.lockMode != LockMode.OFF &&
                (s.lockMode.usesBiometric() || !s.pinHash.isNullOrBlank())
            if (shouldLock && s.lastBackgroundAtMs > 0L) {
                val elapsedSec = (System.currentTimeMillis() - s.lastBackgroundAtMs) / 1000L
                if (elapsedSec >= s.lockTimeoutSeconds) {
                    _isLocked.value = true
                }
            }
        }
    }

    fun unlockWithPin(pin: String): Boolean {
        val s = uiState.value.settings
        val ok = SecurityManager.verifyPin(pin, s.pinHash, s.pinSalt)
        if (ok) _isLocked.value = false
        return ok
    }

    fun unlockWithBiometric() {
        _isLocked.value = false
    }

    fun showToast(msg: String, type: ToastType? = null) {
        val resolved = type ?: classifyToast(msg)
        _toast.value = ToastBanner(message = msg, type = resolved)
    }

    private fun classifyToast(msg: String): ToastType {
        val low = msg.lowercase()
        return when {
            low.contains("মুছে") || low.contains("deleted") || low.contains("removed") || low.contains("রিসেট") || low.contains("reset") -> ToastType.DELETED
            low.contains("অসংরক্ষিত") || low.contains("unsaved") || low.contains("discard") || low.contains("বাতিল") -> ToastType.UNSAVED
            low.contains("আপডেট") || low.contains("সম্পাদিত") || low.contains("edited") || low.contains("updated") || low.contains("পরিবর্তন") -> ToastType.EDITED
            low.contains("আগেই আছে") || low.contains("prevented") || low.contains("প্রয়োজন") || low.contains("required") || low.contains("failed") || low.contains("could not") || low.contains("সক্রিয় নেই") || low.contains("not enrolled") || low.contains("ব্যর্থ") || low.contains("আবার ব্যাক") || low.contains("press back") -> ToastType.WARNING
            low.contains("সংরক্ষিত") || low.contains("saved") || low.contains("created") || low.contains("তৈরি") || low.contains("সক্রিয়") || low.contains("enabled") || low.contains("applied") || low.contains("সম্পন্ন") || low.contains("সেট হয়েছে") || low.contains("recorded") || low.contains("added") || low.contains("copied") || low.contains("কপি") -> ToastType.SAVED
            else -> ToastType.INFO
        }
    }

    fun clearToast() {
        _toast.value = null
    }

    // Report helpers
    fun monthlySummary(year: Int, month: Int): MonthlySummary {
        val st = uiState.value
        val colors = buildMap<String, Long> {
            st.expenseCategories.forEach { put(it.nameEn, it.colorHex); put(it.nameBn, it.colorHex) }
            st.incomeCategories.forEach { put(it.nameEn, it.colorHex); put(it.nameBn, it.colorHex) }
        }
        return AccountingEngine.calculateMonthlySummary(
            year, month, st.transactions, st.settings.baseCurrency, st.currenciesByCode, colors
        )
    }

    fun yearlySummary(year: Int): YearlySummary {
        val st = uiState.value
        val colors = buildMap<String, Long> {
            st.expenseCategories.forEach { put(it.nameEn, it.colorHex); put(it.nameBn, it.colorHex) }
        }
        return AccountingEngine.calculateYearlySummary(
            year, st.transactions, st.settings.baseCurrency, st.currenciesByCode, colors
        )
    }

    fun exportReport(format: String, request: ReportExportRequest) {
        viewModelScope.launch {
            try {
                when (format) {
                    "PDF" -> {
                        val file = reportExporter.exportPdf(request)
                        reportExporter.shareFile(file, "application/pdf")
                    }
                    "CSV" -> {
                        val file = reportExporter.exportCsv(request)
                        reportExporter.shareFile(file, "text/csv")
                    }
                    "TXT" -> {
                        val file = reportExporter.exportTxt(request)
                        reportExporter.shareFile(file, "text/plain")
                    }
                }
                showToast(if (uiState.value.settings.language == "bn") "$format রিপোর্ট তৈরি হয়েছে" else "$format report exported")
            } catch (e: Exception) {
                showToast(e.message ?: "Export failed")
            }
        }
    }

    fun savePdfToUri(request: ReportExportRequest, uri: Uri, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = runCatching { reportExporter.savePdfToUri(request, uri) }.getOrDefault(false)
            onDone(ok)
        }
    }

    fun printPdfReport(activityContext: android.content.Context, request: ReportExportRequest, jobName: String) {
        viewModelScope.launch {
            try {
                val file = reportExporter.exportPdf(request)
                reportExporter.printPdf(activityContext, file, jobName)
            } catch (e: Exception) {
                showToast(e.message ?: "Print failed", ToastType.WARNING)
            }
        }
    }

    // --- Recurring Monthly Expenses ---
    fun loadRecurringRules() {
        viewModelScope.launch {
            _recurringRules.value = repo.getRecurringRules()
        }
    }

    fun saveRecurringRule(rule: com.example.core.RecurringExpenseRule) {
        viewModelScope.launch {
            val isBn = settingsRepo.settingsFlow.first().language == "bn"
            val current = repo.getRecurringRules().toMutableList()
            val idx = current.indexOfFirst { it.id == rule.id }
            if (idx >= 0) current[idx] = rule else current.add(0, rule)
            repo.saveRecurringRules(current)
            _recurringRules.value = current
            showToast(
                if (idx >= 0) {
                    if (isBn) "পুনরাবৃত্ত নিয়ম আপডেট হয়েছে" else "Recurring rule updated"
                } else {
                    if (isBn) "পুনরাবৃত্ত নিয়ম সংরক্ষিত হয়েছে" else "Recurring rule saved"
                },
                if (idx >= 0) ToastType.EDITED else ToastType.SAVED
            )
        }
    }

    fun toggleRecurringRule(ruleId: Long, enabled: Boolean) {
        viewModelScope.launch {
            val updated = repo.getRecurringRules().map { if (it.id == ruleId) it.copy(enabled = enabled) else it }
            repo.saveRecurringRules(updated)
            _recurringRules.value = updated
        }
    }

    fun deleteRecurringRule(ruleId: Long) {
        viewModelScope.launch {
            val isBn = settingsRepo.settingsFlow.first().language == "bn"
            val updated = repo.getRecurringRules().filterNot { it.id == ruleId }
            repo.saveRecurringRules(updated)
            _recurringRules.value = updated
            showToast(if (isBn) "পুনরাবৃত্ত নিয়ম মুছে ফেলা হয়েছে" else "Recurring rule deleted", ToastType.DELETED)
        }
    }

    fun loadAndRunRecurringExpenses(
        targetMonth: String? = null,
        forceRuleId: Long? = null,
        silentWhenZero: Boolean = false
    ) {
        viewModelScope.launch {
            val settings = settingsRepo.settingsFlow.first()
            val isBn = settings.language == "bn"
            val (cy, cm) = DateUtil.currentYearMonth()
            val monthKey = targetMonth ?: DateUtil.yearMonthKey(cy, cm)
            val created = runCatching {
                repo.generateDueRecurringEntries(monthKey, settings.baseCurrency, forceRuleId)
            }.getOrDefault(0)
            _recurringRules.value = repo.getRecurringRules()
            if (created > 0) {
                val title = if (isBn) "পুনরাবৃত্ত মাসিক এন্ট্রি তৈরি" else "Recurring Monthly Entries"
                val msg = if (isBn) "$monthKey মাসের জন্য $created টি খরচ/ভাড়া/বিল স্বয়ংক্রিয়ভাবে যোগ হয়েছে।"
                else "Auto-generated $created recurring entry/entries for $monthKey."
                if (settings.remindersEnabled) {
                    BudgetAlertNotifier.sendBudgetWarning(getApplication(), 90200 + monthKey.hashCode(), title, msg)
                }
                showToast(msg, ToastType.SAVED)
            } else if (!silentWhenZero) {
                showToast(
                    if (isBn) "$monthKey মাসের সব পুনরাবৃত্ত এন্ট্রি আগেই তৈরি আছে"
                    else "All recurring entries for $monthKey are already generated",
                    ToastType.INFO
                )
            }
        }
    }

    // Settings quick wrappers (mirrored to Room app_settings for offline accounting portability)
    fun setLanguage(lang: String) = viewModelScope.launch {
        settingsRepo.setLanguage(lang)
        repo.upsertAppSetting("language", lang)
        repo.upsertAppSetting("bengali_digits", (lang == "bn").toString())
    }
    fun setThemeMode(mode: AppThemeMode) = viewModelScope.launch {
        settingsRepo.setThemeMode(mode)
        repo.upsertAppSetting("theme_mode", mode.name)
    }
    fun cycleThemeMode() = viewModelScope.launch {
        val cur = uiState.value.settings.themeMode
        val next = when (cur) {
            AppThemeMode.LIGHT -> AppThemeMode.DARK
            AppThemeMode.DARK -> AppThemeMode.AMOLED
            AppThemeMode.AMOLED -> AppThemeMode.LIGHT
        }
        settingsRepo.setThemeMode(next)
        repo.upsertAppSetting("theme_mode", next.name)
        val isBn = uiState.value.settings.language == "bn"
        val label = when (next) {
            AppThemeMode.LIGHT -> if (isBn) "লাইট গ্লাস থিম চালু" else "Light Glass Theme"
            AppThemeMode.DARK -> if (isBn) "ডার্ক গ্লাস থিম চালু" else "Dark Glass Theme"
            AppThemeMode.AMOLED -> if (isBn) "AMOLED ব্ল্যাক থিম চালু" else "AMOLED Glass Theme"
        }
        showToast(label, ToastType.INFO)
    }
    fun setAccent(accent: AppAccent) = viewModelScope.launch {
        settingsRepo.setAccent(accent)
        repo.upsertAppSetting("accent", accent.name)
    }
    fun setBaseCurrency(code: String) = viewModelScope.launch {
        settingsRepo.setBaseCurrency(code)
        repo.upsertAppSetting("base_currency", code)
    }
    fun setDefaultCountry(cc: String, cur: String?) = viewModelScope.launch {
        settingsRepo.setDefaultCountry(cc, cur)
        repo.upsertAppSetting("default_country", cc)
        if (cur != null) repo.upsertAppSetting("base_currency", cur)
    }
    fun setFontScale(percent: Int) = viewModelScope.launch {
        settingsRepo.setFontScalePercent(percent)
        repo.upsertAppSetting("font_scale_percent", percent.toString())
    }
    fun setDateFormat(fmt: String) = viewModelScope.launch {
        settingsRepo.setDateFormat(fmt)
        repo.upsertAppSetting("date_format", fmt)
    }
    fun setUseBengaliDigits(use: Boolean) = viewModelScope.launch {
        settingsRepo.setUseBengaliDigits(use)
        repo.upsertAppSetting("bengali_digits", use.toString())
    }
    fun setPin(
        pin: String?,
        keepBiometric: Boolean = uiState.value.settings.lockMode.usesBiometric(),
        preferFace: Boolean = uiState.value.settings.lockMode == LockMode.FACE || uiState.value.settings.lockMode == LockMode.PIN_AND_FACE
    ) = viewModelScope.launch {
        if (pin.isNullOrBlank()) settingsRepo.setPin(null, null, keepBiometric, preferFace)
        else {
            val (h, salt) = SecurityManager.hashPin(pin)
            settingsRepo.setPin(h, salt, keepBiometric, preferFace)
        }
        val modeName = when {
            pin.isNullOrBlank() && keepBiometric && preferFace -> LockMode.FACE.name
            pin.isNullOrBlank() && keepBiometric -> LockMode.BIOMETRIC.name
            pin.isNullOrBlank() -> LockMode.OFF.name
            keepBiometric && preferFace -> LockMode.PIN_AND_FACE.name
            keepBiometric -> LockMode.PIN_AND_BIOMETRIC.name
            else -> LockMode.PIN.name
        }
        repo.upsertAppSetting("lock_mode", modeName)
    }
    fun setLockMode(mode: LockMode) = viewModelScope.launch {
        settingsRepo.setLockMode(mode)
        repo.upsertAppSetting("lock_mode", mode.name)
    }
    fun setAutoFallbackEnabled(enabled: Boolean) = viewModelScope.launch {
        settingsRepo.setAutoFallbackEnabled(enabled)
        repo.upsertAppSetting("auto_fallback_enabled", enabled.toString())
    }
    fun setMaxLockAttempts(attempts: Int) = viewModelScope.launch {
        settingsRepo.setMaxLockAttempts(attempts)
        repo.upsertAppSetting("max_lock_attempts", attempts.toString())
    }
    fun toggleHideBalances() = viewModelScope.launch {
        val next = !uiState.value.settings.hideBalances
        settingsRepo.setHideBalances(next)
        repo.upsertAppSetting("hide_balances", next.toString())
    }
    fun setBgStyle(style: com.example.data.prefs.BgStyle) = viewModelScope.launch {
        settingsRepo.setBgStyle(style)
        repo.upsertAppSetting("bg_style", style.name)
    }
    fun setBgColorPreset(preset: com.example.data.prefs.BgColorPreset) = viewModelScope.launch {
        settingsRepo.setBgColorPreset(preset)
        repo.upsertAppSetting("bg_color_preset", preset.name)
    }
    fun setBgTexturePreset(preset: com.example.data.prefs.BgTexturePreset) = viewModelScope.launch {
        settingsRepo.setBgTexturePreset(preset)
        repo.upsertAppSetting("bg_texture_preset", preset.name)
    }
    fun setCustomBgPhoto(path: String?) = viewModelScope.launch {
        settingsRepo.setCustomBgPhoto(path)
        repo.upsertAppSetting("bg_style", if (path.isNullOrBlank()) "GRADIENT" else "PHOTO")
    }
    fun setBlurIntensity(blur: Int) = viewModelScope.launch { settingsRepo.setBlurIntensity(blur) }
    fun setGlassOpacity(percent: Int) = viewModelScope.launch { settingsRepo.setGlassOpacity(percent) }
    fun setBiometric(enabled: Boolean) = viewModelScope.launch { settingsRepo.setBiometricEnabled(enabled) }
    fun setLockTimeout(sec: Int) = viewModelScope.launch { settingsRepo.setLockTimeoutSeconds(sec) }
    fun setRemindersEnabled(enabled: Boolean) = viewModelScope.launch { settingsRepo.setRemindersEnabled(enabled) }
    fun setBalanceCardStyle(style: com.example.data.prefs.BalanceCardStyle) = viewModelScope.launch {
        settingsRepo.setBalanceCardStyle(style)
        repo.upsertAppSetting("balance_card_style", style.name)
    }
    fun setNotificationSoundEnabled(enabled: Boolean) = viewModelScope.launch {
        settingsRepo.setNotificationSoundEnabled(enabled)
        val updated = settingsRepo.settingsFlow.first()
        com.example.reminder.ReminderScheduler.ensureChannel(getApplication(), updated)
        BudgetAlertNotifier.ensureChannel(getApplication(), updated)
    }
    fun setNotificationSound(uri: String?, name: String) = viewModelScope.launch {
        settingsRepo.setNotificationSound(uri, name)
        val updated = settingsRepo.settingsFlow.first()
        com.example.reminder.ReminderScheduler.ensureChannel(getApplication(), updated)
        BudgetAlertNotifier.ensureChannel(getApplication(), updated)
        com.example.reminder.NotificationSoundHelper.playPreview(getApplication(), uri)
        val isBn = updated.language == "bn"
        showToast(if (isBn) "নোটিফিকেশন সাউন্ড আপডেট: $name" else "Notification sound set: $name", ToastType.SAVED)
    }
    fun setNotificationVibrate(enabled: Boolean) = viewModelScope.launch {
        settingsRepo.setNotificationVibrate(enabled)
        val updated = settingsRepo.settingsFlow.first()
        com.example.reminder.ReminderScheduler.ensureChannel(getApplication(), updated)
        BudgetAlertNotifier.ensureChannel(getApplication(), updated)
    }
    fun previewNotificationSound() {
        val st = uiState.value.settings
        if (st.notificationSoundEnabled) {
            com.example.reminder.NotificationSoundHelper.playPreview(getApplication(), st.notificationSoundUri)
        }
    }
    fun toggleDashboardCard(key: String, value: Boolean) = viewModelScope.launch { settingsRepo.updateDashboardToggle(key, value) }

    // Backup wrappers
    fun exportBackup(uri: Uri, name: String, onDone: (BackupResult) -> Unit) = viewModelScope.launch {
        onDone(backupManager.exportBackupToUri(uri, name))
    }

    fun inspectBackup(uri: Uri, onDone: (BackupPreview) -> Unit) = viewModelScope.launch {
        onDone(backupManager.inspectBackupUri(uri))
    }

    fun restoreBackup(uri: Uri, onDone: (BackupResult) -> Unit) = viewModelScope.launch {
        onDone(backupManager.restoreBackupFromUri(uri))
    }

    // JSON & CSV backup wrappers (financial records + notes + budgets)
    fun exportJsonBackup(uri: Uri, onDone: (SimpleTransferResult) -> Unit) = viewModelScope.launch {
        onDone(jsonCsvHelper.exportJson(uri))
    }

    fun importJsonBackup(uri: Uri, onDone: (SimpleTransferResult) -> Unit) = viewModelScope.launch {
        onDone(jsonCsvHelper.importJson(uri))
    }

    fun exportCsvBackup(uri: Uri, onDone: (SimpleTransferResult) -> Unit) = viewModelScope.launch {
        onDone(jsonCsvHelper.exportCsv(uri, uiState.value.currenciesByCode))
    }

    fun importCsvBackup(uri: Uri, onDone: (SimpleTransferResult) -> Unit) = viewModelScope.launch {
        onDone(jsonCsvHelper.importCsv(uri, uiState.value.currenciesByCode, uiState.value.settings.baseCurrency))
    }

    fun setOnlineRatesEnabled(enabled: Boolean) = viewModelScope.launch {
        settingsRepo.setOnlineRatesEnabled(enabled)
        if (enabled) syncLiveCurrencyRates(silent = false)
    }

    fun syncLiveCurrencyRates(silent: Boolean = false, onDone: ((Boolean, String) -> Unit)? = null) = viewModelScope.launch {
        val base = settingsRepo.settingsFlow.first().baseCurrency
        val isBn = settingsRepo.settingsFlow.first().language == "bn"
        val res = LiveRateFetcher.fetchRates(base)
        if (res.success) {
            res.ratesToBase.forEach { (fromCode, decStr) ->
                repo.saveExchangeRate(fromCode, base, decStr, note = "Live Market (${res.source})")
            }
            settingsRepo.setLastRateSyncMs(res.fetchedAtMs)
            val msg = if (isBn) "${res.ratesToBase.size} টি মুদ্রার লাইভ রেট আপডেট হয়েছে"
            else "Synced ${res.ratesToBase.size} live market rates"
            if (!silent) showToast(msg, ToastType.SAVED)
            onDone?.invoke(true, msg)
        } else {
            val msg = if (isBn) "অফলাইন মোড: সংরক্ষিত রেট ব্যবহার করা হচ্ছে"
            else "Offline: keeping cached exchange rates"
            if (!silent) showToast(msg, ToastType.INFO)
            onDone?.invoke(false, msg)
        }
    }

    fun removePin() = viewModelScope.launch {
        val s = settingsRepo.settingsFlow.first()
        val keepBio = s.lockMode.usesBiometric()
        val preferFace = s.lockMode == LockMode.FACE || s.lockMode == LockMode.PIN_AND_FACE
        settingsRepo.setPin(null, null, keepBiometric = keepBio, preferFace = preferFace)
        showToast(if (s.language == "bn") "PIN মুছে ফেলা হয়েছে" else "PIN removed", ToastType.DELETED)
    }

    fun removeBiometricAndFace() = viewModelScope.launch {
        val s = settingsRepo.settingsFlow.first()
        val hasPin = !s.pinHash.isNullOrBlank()
        settingsRepo.setLockMode(if (hasPin) LockMode.PIN else LockMode.OFF)
        showToast(if (s.language == "bn") "বায়োমেট্রিক/ফেস লক বন্ধ হয়েছে" else "Biometric/Face lock removed", ToastType.DELETED)
    }

    fun deleteTransaction(id: Long, onDone: (() -> Unit)? = null) = viewModelScope.launch {
        val isBn = settingsRepo.settingsFlow.first().language == "bn"
        repo.deleteTransaction(id)
        showToast(if (isBn) "লেনদেন মুছে ফেলা হয়েছে" else "Transaction deleted", ToastType.DELETED)
        onDone?.invoke()
    }

    fun sendTestOfflineNotification() = viewModelScope.launch {
        val isBn = settingsRepo.settingsFlow.first().language == "bn"
        val title = if (isBn) "NoteBook Mini রিমাইন্ডার" else "NoteBook Mini Reminder"
        val msg = if (isBn) "অফলাইন পুশ নোটিফিকেশন সক্রিয় আছে! আজকের হিসাব লিখতে ভুলবেন না।" else "Offline notifications are active! Don't forget to log today's expenses."
        BudgetAlertNotifier.sendBudgetWarning(getApplication(), 90099, title, msg)
        showToast(if (isBn) "টেস্ট নোটিফিকেশন পাঠানো হয়েছে" else "Test notification sent", ToastType.SAVED)
    }

    fun resetAll(onDone: () -> Unit) = viewModelScope.launch {
        repo.resetAllData()
        settingsRepo.clearAll()
        _isLocked.value = false
        onDone()
    }
}
