package directory.storyboard.pulse

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.glance.appwidget.updateAll
import directory.storyboard.pulse.data.PulsePayload
import directory.storyboard.pulse.data.PulseRepository
import directory.storyboard.pulse.data.PulseResult
import directory.storyboard.pulse.ui.PulseDashboardScreen
import directory.storyboard.pulse.ui.SetupScreen
import directory.storyboard.pulse.ui.theme.PulseTheme
import directory.storyboard.pulse.widget.PulseWidget
import directory.storyboard.pulse.work.PulseSyncWorker
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var deepLinkDate by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        deepLinkDate = intent?.getStringExtra(EXTRA_SELECTED_DATE)

        val repo = PulseRepository(this)
        PulseSyncWorker.schedulePeriodic(this)

        setContent {
            PulseTheme {
                val scope = rememberCoroutineScope()
                var showSetup by remember { mutableStateOf(!repo.prefs.isConfigured) }
                var payload by remember { mutableStateOf<PulsePayload?>(repo.prefs.getCachedPayload()) }
                var lastSyncMs by remember { mutableLongStateOf(repo.prefs.getLastSyncMs()) }
                var isRefreshing by remember { mutableStateOf(false) }
                var setupError by remember { mutableStateOf<String?>(null) }
                var dashboardError by remember { mutableStateOf<String?>(null) }
                var isUnauthorized by remember { mutableStateOf(false) }

                fun runSync() {
                    scope.launch {
                        isRefreshing = true
                        when (val res = repo.fetchLive()) {
                            is PulseResult.Success -> {
                                payload = res.payload
                                lastSyncMs = res.syncedAtMs
                                dashboardError = null
                                isUnauthorized = false
                            }
                            is PulseResult.Unauthorized -> {
                                dashboardError = "Unauthorized (401) — tap to update your PULSE_TOKEN"
                                isUnauthorized = true
                            }
                            is PulseResult.NetworkError -> {
                                dashboardError = "Can't reach Storyboard — tap to retry"
                                isUnauthorized = false
                            }
                            is PulseResult.NotConfigured -> {
                                showSetup = true
                            }
                        }
                        PulseWidget().updateAll(this@MainActivity)
                        isRefreshing = false
                    }
                }

                LaunchedEffect(Unit) {
                    if (repo.prefs.isConfigured) {
                        runSync()
                    }
                }

                if (showSetup) {
                    SetupScreen(
                        initialUrl = repo.prefs.endpointUrl,
                        initialToken = repo.prefs.pulseToken,
                        isConnecting = isRefreshing,
                        errorMessage = setupError,
                        canClose = repo.prefs.isConfigured,
                        onClose = {
                            setupError = null
                            showSetup = false
                        },
                        onConnect = { url, token ->
                            scope.launch {
                                isRefreshing = true
                                setupError = null
                                when (val res = repo.fetchLive(overrideUrl = url, overrideToken = token)) {
                                    is PulseResult.Success -> {
                                        repo.prefs.saveCredentials(url, token)
                                        payload = res.payload
                                        lastSyncMs = res.syncedAtMs
                                        dashboardError = null
                                        isUnauthorized = false
                                        showSetup = false
                                        PulseSyncWorker.schedulePeriodic(this@MainActivity)
                                        PulseWidget().updateAll(this@MainActivity)
                                    }
                                    is PulseResult.Unauthorized -> {
                                        setupError = "401 Unauthorized — check your PULSE_TOKEN."
                                    }
                                    is PulseResult.NetworkError -> {
                                        setupError = "Can't reach endpoint (${res.message}). Check URL and try again."
                                    }
                                    is PulseResult.NotConfigured -> {
                                        setupError = "Enter both endpoint URL and token."
                                    }
                                }
                                isRefreshing = false
                            }
                        },
                        onDisconnect = if (repo.prefs.isConfigured) {
                            {
                                repo.prefs.clearCredentials()
                                payload = null
                                lastSyncMs = 0L
                                dashboardError = null
                                setupError = null
                                scope.launch { PulseWidget().updateAll(this@MainActivity) }
                            }
                        } else null
                    )
                } else {
                    PulseDashboardScreen(
                        payload = payload,
                        lastSyncMs = lastSyncMs,
                        isRefreshing = isRefreshing,
                        errorBanner = dashboardError,
                        isUnauthorized = isUnauthorized,
                        initialSelectedDate = deepLinkDate,
                        onRefresh = { runSync() },
                        onOpenSettings = {
                            setupError = null
                            showSetup = true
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
