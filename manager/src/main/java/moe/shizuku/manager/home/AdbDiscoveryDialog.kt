package moe.shizuku.manager.home

import android.Manifest.permission.WRITE_SECURE_SETTINGS
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import moe.shizuku.manager.R
import moe.shizuku.manager.adb.AdbMdns
import moe.shizuku.manager.starter.StarterActivity
import moe.shizuku.manager.ui.AnimatedGlassDialog
import moe.shizuku.manager.utils.EnvironmentUtils
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Wireless ADB discovery sheet.
 *
 * This used to be a [MiuixDialogFragment] in its own window, which meant the glass panel had no
 * page layer backdrop to blur. Rendering it inside the home page keeps the panel, the mDNS scan
 * and the click targets identical while giving it the same blurred glass as every other dialog.
 */
@RequiresApi(Build.VERSION_CODES.R)
@Composable
fun AdbDiscoveryDialog(
    show: Boolean,
    backdrop: Backdrop,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var currentPort by remember { mutableIntStateOf(EnvironmentUtils.getAdbTcpPort()) }
    var discoveredPort by remember { mutableStateOf(-1) }

    // The scan only runs while the sheet is open, exactly like the fragment's DisposableEffect.
    DisposableEffect(show) {
        if (!show) return@DisposableEffect onDispose { }

        discoveredPort = -1
        val adbMdns = AdbMdns(context, AdbMdns.TLS_CONNECT) { port ->
            discoveredPort = port
        }
        adbMdns.start()

        if (context.checkSelfPermission(WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED) {
            val cr = context.contentResolver
            Settings.Global.putInt(cr, "adb_wifi_enabled", 1)
            Settings.Global.putInt(cr, Settings.Global.ADB_ENABLED, 1)
            Settings.Global.putLong(cr, "adb_allowed_connection_time", 0L)
        }

        onDispose { adbMdns.stop() }
    }

    LaunchedEffect(discoveredPort) {
        if (!show) return@LaunchedEffect
        if (discoveredPort in 1..65535) {
            currentPort = discoveredPort
            start(context, discoveredPort)
            onDismiss()
        }
    }

    AnimatedGlassDialog(
        show = show,
        onDismissRequest = onDismiss,
        backdrop = backdrop,
        title = stringResource(R.string.dialog_adb_discovery),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.dialog_adb_discovery_message),
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceContainerVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = stringResource(R.string.dialog_adb_discovery_message_toggle_wireless_debugging),
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceContainerVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            if (currentPort != -1) {
                GlassDialogButton(
                    onClick = {
                        start(context, EnvironmentUtils.getAdbTcpPort())
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    role = GlassDialogButtonRole.Primary,
                ) {
                    Text(
                        text = currentPort.toString(),
                        style = MiuixTheme.textStyles.button,
                    )
                }
            }
            GlassDialogButton(
                onClick = { openDeveloperSettings(context) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.development_settings),
                    style = MiuixTheme.textStyles.button,
                )
            }
            GlassDialogButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(android.R.string.cancel),
                    style = MiuixTheme.textStyles.button,
                )
            }
        }
    }
}

private fun openDeveloperSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
    intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
    intent.putExtra(":settings:fragment_args_key", "toggle_adb_wireless")
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
    }
}

private fun start(context: Context, port: Int) {
    val intent = Intent(context, StarterActivity::class.java).apply {
        putExtra(StarterActivity.EXTRA_IS_ROOT, false)
        putExtra(StarterActivity.EXTRA_HOST, "127.0.0.1")
        putExtra(StarterActivity.EXTRA_PORT, port)
    }
    context.startActivity(intent)
}
