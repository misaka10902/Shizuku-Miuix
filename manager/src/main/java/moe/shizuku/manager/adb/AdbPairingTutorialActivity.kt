package moe.shizuku.manager.adb

import android.Manifest
import android.app.AppOpsManager
import android.app.ForegroundServiceStartNotAllowedException
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import moe.shizuku.manager.AppConstants
import moe.shizuku.manager.R
import moe.shizuku.manager.app.AppActivity
import moe.shizuku.manager.ui.MiuixPage
import moe.shizuku.manager.ui.TopBarGlassAction
import moe.shizuku.manager.ui.pageScroll
import moe.shizuku.manager.ui.htmlText
import moe.shizuku.manager.ui.CardActionButton
import moe.shizuku.manager.ui.CardSpacing
import moe.shizuku.manager.ui.PageListPadding
import moe.shizuku.manager.ui.SettingsCard
import moe.shizuku.manager.ui.ShizukuTheme
import rikka.compatibility.DeviceCompatibility
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

@RequiresApi(Build.VERSION_CODES.R)
class AdbPairingTutorialActivity : AppActivity() {

    companion object {
        private const val ANDROID_17_API = 37
        private const val ACCESS_LOCAL_NETWORK = "android.permission.ACCESS_LOCAL_NETWORK"
        private const val REQUEST_LOCAL_NETWORK_PERMISSION = 1001
    }

    private var localNetworkPermissionRequested = false

    private var state by mutableStateOf(PairingTutorialState())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        WindowCompat.setDecorFitsSystemWindows(window, false)

        syncState()
        startPairingIfReady()

        setContent {
            ShizukuTheme {
                PairingTutorialScreen(
                    state = state,
                    isMiui = DeviceCompatibility.isMiui(),
                    onBack = { finish() },
                    onDeveloperOptions = { openDeveloperOptions() },
                    onNotificationAction = { openNotificationSettings() },
                    onRequestLocalNetworkPermission = {
                        localNetworkPermissionRequested = false
                        ensureLocalNetworkPermissionOrStartPairing()
                    },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()

        val oldState = state
        syncState()
        if (
            state.notificationEnabled &&
            state.localNetworkPermissionGranted &&
            (!oldState.notificationEnabled || !oldState.localNetworkPermissionGranted || state.pairingServiceStartFailed)
        ) {
            startPairingService()
        }
    }

    private fun localNetworkPermission(): String? = when {
        Build.VERSION.SDK_INT >= ANDROID_17_API -> ACCESS_LOCAL_NETWORK
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> Manifest.permission.NEARBY_WIFI_DEVICES
        else -> null
    }

    private fun hasLocalNetworkPermission(): Boolean {
        val permission = localNetworkPermission() ?: return true
        return checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
    }

    private fun ensureLocalNetworkPermissionOrStartPairing() {
        val permission = localNetworkPermission()
        if (permission == null || checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED) {
            syncState()
            startPairingService()
            return
        }
        if (localNetworkPermissionRequested) {
            syncState()
            return
        }
        localNetworkPermissionRequested = true
        requestPermissions(arrayOf(permission), REQUEST_LOCAL_NETWORK_PERMISSION)
        syncState()
    }

    private fun startPairingIfReady() {
        if (state.notificationEnabled) {
            ensureLocalNetworkPermissionOrStartPairing()
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray,
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQUEST_LOCAL_NETWORK_PERMISSION) {
            return
        }
        localNetworkPermissionRequested = false
        syncState()
        if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startPairingService()
        }
    }

    private fun openDeveloperOptions() {
        val intent = Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        intent.putExtra(":settings:fragment_args_key", "toggle_adb_wireless")
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
        }
    }

    private fun openNotificationSettings() {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        intent.putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
        }
    }

    private fun isNotificationEnabled(): Boolean {
        val nm = getSystemService(NotificationManager::class.java)
        val channel = nm.getNotificationChannel(AdbPairingService.notificationChannel)
        return nm.areNotificationsEnabled() &&
            (channel == null || channel.importance != NotificationManager.IMPORTANCE_NONE)
    }

    private fun startPairingService() {
        val intent = AdbPairingService.startIntent(this)
        try {
            startForegroundService(intent)
            state = state.copy(pairingServiceStartFailed = false)
        } catch (e: Throwable) {
            Log.e(AppConstants.TAG, "startForegroundService", e)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                e is ForegroundServiceStartNotAllowedException
            ) {
                val mode = getSystemService(AppOpsManager::class.java)
                    .noteOpNoThrow("android:start_foreground", android.os.Process.myUid(), packageName, null, null)
                if (mode == AppOpsManager.MODE_ERRORED) {
                    Toast.makeText(this, "OP_START_FOREGROUND is denied.", Toast.LENGTH_LONG).show()
                }
                startService(intent)
                state = state.copy(pairingServiceStartFailed = false)
            } else {
                state = state.copy(pairingServiceStartFailed = true)
            }
        }
    }

    private fun syncState() {
        state = state.copy(
            notificationEnabled = isNotificationEnabled(),
            localNetworkPermissionGranted = hasLocalNetworkPermission(),
        )
    }
}

data class PairingTutorialState(
    val notificationEnabled: Boolean = false,
    val localNetworkPermissionGranted: Boolean = true,
    val pairingServiceStartFailed: Boolean = false,
)

@Composable
private fun PairingTutorialScreen(
    state: PairingTutorialState,
    isMiui: Boolean,
    onBack: () -> Unit,
    onDeveloperOptions: () -> Unit,
    onNotificationAction: () -> Unit,
    onRequestLocalNetworkPermission: () -> Unit,
) {
    MiuixPage(
        title = stringResource(R.string.adb_pairing),
        navigationIcon = {
            TopBarGlassAction(
                symbol = MiuixIcons.Symbol.ChevronBackward,
                description = null,
                onClick = onBack,
            )
        },
    ) { scene, topPadding, scrollBehavior, backdrop ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .pageScroll(scrollBehavior),
            contentPadding = PageListPadding(topPadding),
            verticalArrangement = Arrangement.spacedBy(CardSpacing),
        ) {
            if (!state.notificationEnabled) {
                item(key = "blocked") {
                    SettingsCard {
                        Section(
                            text = stringResource(
                                R.string.adb_pairing_tutorial_content_notification_blocked,
                            ),
                            actionText = stringResource(R.string.notification_settings),
                            onAction = onNotificationAction,
                        )
                    }
                }
            } else if (!state.localNetworkPermissionGranted) {
                item(key = "local-network-needed") {
                    SettingsCard {
                        Section(
                            text = stringResource(R.string.adb_pairing_tutorial_content_network),
                            actionText = stringResource(R.string.adb_pairing_button_grant_local_network),
                            onAction = onRequestLocalNetworkPermission,
                        )
                    }
                }
            } else {
                item(key = "notification") {
                    SettingsCard {
                        Section(
                            text = stringResource(R.string.adb_pairing_tutorial_content_notification),
                        )
                    }
                }
                item(key = "system") {
                    SettingsCard {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Section(
                                text = stringResource(R.string.adb_pairing_tutorial_content_network),
                                extra = stringResource(
                                    R.string.adb_pairing_tutorial_content_network_limation_not_foreground,
                                ),
                            )
                            if (isMiui) {
                                SectionDivider()
                                Section(
                                    text = stringResource(R.string.adb_pairing_tutorial_content_miui),
                                    extra = stringResource(R.string.adb_pairing_tutorial_content_miui_2),
                                )
                            }
                        }
                    }
                }
                item(key = "steps") {
                    SettingsCard {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Section(
                                text = "① " + stringResource(R.string.adb_pairing_tutorial_content_steps),
                                extra = stringResource(R.string.adb_pairing_tutorial_content_left_is_clickable),
                                actionText = stringResource(R.string.development_settings),
                                onAction = onDeveloperOptions,
                            )
                            SectionDivider()
                            Section(
                                text = "② " + stringResource(
                                    R.string.adb_pairing_tutorial_content_enter_pairing_code,
                                ),
                            )
                            SectionDivider()
                            Section(
                                text = "③ " + stringResource(R.string.adb_pairing_tutorial_content_finish),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Section(
    text: String,
    extra: String? = null,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = htmlText(text),
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        )
        if (extra != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = htmlText(extra),
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (actionText != null && onAction != null) {
            Spacer(Modifier.height(16.dp))
            CardActionButton(text = actionText, onClick = onAction)
        }
    }
}

@Composable
private fun SectionDivider() {
    Spacer(Modifier.height(12.dp))
    HorizontalDivider()
    Spacer(Modifier.height(12.dp))
}
