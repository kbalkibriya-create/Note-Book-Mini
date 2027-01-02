package com.example

import android.app.Application
import com.example.core.BackupManager
import com.example.core.JsonCsvBackupHelper
import com.example.core.StorageManager
import com.example.data.db.AppDatabase
import com.example.data.prefs.SettingsRepository
import com.example.data.repo.FinanceRepository
import com.example.export.ReportExporter
import com.example.reminder.BudgetAlertNotifier
import com.example.reminder.ReminderScheduler

class AppContainer(app: Application) {
    val database: AppDatabase = AppDatabase.getInstance(app)
    val storageManager: StorageManager = StorageManager(app)
    val settingsRepository: SettingsRepository = SettingsRepository(app)
    val financeRepository: FinanceRepository = FinanceRepository(app, database, storageManager)
    val backupManager: BackupManager = BackupManager(app, database, storageManager)
    val jsonCsvBackupHelper: JsonCsvBackupHelper = JsonCsvBackupHelper(app, database)
    val reportExporter: ReportExporter = ReportExporter(app, storageManager)
}

class NoteBookMiniApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        ReminderScheduler.ensureChannel(this)
        BudgetAlertNotifier.ensureChannel(this)
        ReminderScheduler.scheduleDailyRecurringCheck(this)
    }
}
