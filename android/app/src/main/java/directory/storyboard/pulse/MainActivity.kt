package directory.storyboard.pulse

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.glance.appwidget.updateAll
import directory.storyboard.pulse.data.Subscription
import directory.storyboard.pulse.data.SubscriptionStore
import directory.storyboard.pulse.ui.CalendarDashboardScreen
import directory.storyboard.pulse.ui.SettingsDialog
import directory.storyboard.pulse.ui.SubEditorDialog
import directory.storyboard.pulse.ui.theme.PulseTheme
import directory.storyboard.pulse.widget.PulseWidget
import directory.storyboard.pulse.work.RenewalReminderWorker
import kotlinx.coroutines.launch
import java.time.LocalDate

class MainActivity : ComponentActivity() {

    private var deepLinkDate by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(0xFFF7F7F5.toInt(), 0xFFF7F7F5.toInt()),
            navigationBarStyle = SystemBarStyle.light(0xFFF7F7F5.toInt(), 0xFFF7F7F5.toInt())
        )
        deepLinkDate = intent?.getStringExtra(EXTRA_SELECTED_DATE)

        val store = SubscriptionStore(this)
        RenewalReminderWorker.schedule(this)

        setContent {
            PulseTheme {
                val scope = rememberCoroutineScope()
                var subs by remember { mutableStateOf(store.loadSubscriptions()) }
                var rate by remember { mutableDoubleStateOf(store.usdToNgnRate) }
                var remindersEnabled by remember { mutableStateOf(store.remindersEnabled) }
                var statusMessage by remember { mutableStateOf<String?>(null) }

                var showEditor by remember { mutableStateOf(false) }
                var editingSub by remember { mutableStateOf<Subscription?>(null) }
                var defaultAddDate by remember { mutableStateOf<LocalDate?>(null) }
                var showSettings by remember { mutableStateOf(false) }

                fun refreshWidgets() {
                    scope.launch { PulseWidget().updateAll(this@MainActivity) }
                }

                val importLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { uri ->
                    if (uri != null) {
                        val text = runCatching {
                            contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        }.getOrNull()
                        if (text.isNullOrBlank()) {
                            statusMessage = "Could not read selected file."
                        } else {
                            store.importJson(text)
                                .onSuccess { imported ->
                                    subs = imported
                                    rate = store.usdToNgnRate
                                    statusMessage = "Imported ${imported.size} subscriptions."
                                    refreshWidgets()
                                }
                                .onFailure { err ->
                                    statusMessage = "Import failed: ${err.message}"
                                }
                        }
                    }
                }

                val notifPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { granted ->
                    remindersEnabled = granted
                    store.remindersEnabled = granted
                    if (granted) {
                        RenewalReminderWorker.ensureChannel(this@MainActivity)
                        RenewalReminderWorker.schedule(this@MainActivity)
                    }
                }

                CalendarDashboardScreen(
                    subscriptions = subs,
                    usdToNgnRate = rate,
                    initialSelectedDate = deepLinkDate,
                    statusMessage = statusMessage,
                    onDismissStatus = { statusMessage = null },
                    onImportJson = {
                        importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    },
                    onAddSubscription = { date ->
                        editingSub = null
                        defaultAddDate = date
                        showEditor = true
                    },
                    onEditSubscription = { sub ->
                        editingSub = sub
                        defaultAddDate = null
                        showEditor = true
                    },
                    onOpenSettings = { showSettings = true }
                )

                if (showEditor) {
                    SubEditorDialog(
                        existing = editingSub,
                        defaultDate = defaultAddDate,
                        onDismiss = { showEditor = false },
                        onSave = { saved ->
                            subs = store.upsert(saved)
                            showEditor = false
                            refreshWidgets()
                        },
                        onDelete = { id ->
                            subs = store.delete(id)
                            showEditor = false
                            refreshWidgets()
                        }
                    )
                }

                if (showSettings) {
                    SettingsDialog(
                        currentRate = rate,
                        remindersEnabled = remindersEnabled,
                        onDismiss = { showSettings = false },
                        onSaveRate = { newRate ->
                            store.usdToNgnRate = newRate
                            rate = newRate
                            refreshWidgets()
                        },
                        onToggleReminders = { enabled ->
                            if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                remindersEnabled = enabled
                                store.remindersEnabled = enabled
                                if (enabled) {
                                    RenewalReminderWorker.ensureChannel(this@MainActivity)
                                    RenewalReminderWorker.schedule(this@MainActivity)
                                }
                            }
                        },
                        onImportJson = {
                            importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        onClearAll = {
                            store.clearAll()
                            subs = emptyList()
                            refreshWidgets()
                        }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        deepLinkDate = intent.getStringExtra(EXTRA_SELECTED_DATE)
    }

    companion object {
        const val EXTRA_SELECTED_DATE = "selected_date"
    }
}
