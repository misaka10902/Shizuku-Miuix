package moe.shizuku.manager.authorization

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.ViewGroup
import androidx.activity.OnBackPressedCallback
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import moe.shizuku.manager.Helps
import moe.shizuku.manager.R
import moe.shizuku.manager.app.AppActivity
import moe.shizuku.manager.ui.MiuixGlassDialog
import moe.shizuku.manager.ui.ShizukuTheme
import moe.shizuku.manager.ui.enableBlurBehind
import moe.shizuku.manager.ui.htmlToPlainText
import moe.shizuku.manager.utils.Logger.LOGGER
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuApiConstants.REQUEST_PERMISSION_REPLY_ALLOWED
import rikka.shizuku.ShizukuApiConstants.REQUEST_PERMISSION_REPLY_IS_ONETIME
import rikka.shizuku.server.ktx.workerHandler
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

class RequestPermissionActivity : AppActivity() {

    private var settled = false

    /** Drives the [MiuixGlassDialog] exit animation before the activity finishes. */
    private var dialogVisible by mutableStateOf(true)

    private fun dispatchResult(requestUid: Int, requestPid: Int, requestCode: Int, allowed: Boolean, onetime: Boolean) {
        val data = Bundle()
        data.putBoolean(REQUEST_PERMISSION_REPLY_ALLOWED, allowed)
        data.putBoolean(REQUEST_PERMISSION_REPLY_IS_ONETIME, onetime)
        try {
            Shizuku.dispatchPermissionConfirmationResult(requestUid, requestPid, requestCode, data)
        } catch (e: Throwable) {
            LOGGER.e("dispatchPermissionConfirmationResult")
        }
    }

    private fun settle(requestUid: Int, requestPid: Int, requestCode: Int, allowed: Boolean, onetime: Boolean) {
        if (settled) return
        settled = true
        dispatchResult(requestUid, requestPid, requestCode, allowed, onetime)
        // The result is already delivered; the window closes once the exit animation is over.
        dialogVisible = false
        window?.decorView?.postDelayed({ finish() }, 900)
    }

    private fun checkSelfPermission(): Boolean {
        return Shizuku.checkRemotePermission("android.permission.GRANT_RUNTIME_PERMISSIONS") == PackageManager.PERMISSION_GRANTED
    }

    private fun waitForBinder(): Boolean {
        val countDownLatch = CountDownLatch(1)

        val listener = object : Shizuku.OnBinderReceivedListener {
            override fun onBinderReceived() {
                countDownLatch.countDown()
                Shizuku.removeBinderReceivedListener(this)
            }
        }

        Shizuku.addBinderReceivedListenerSticky(listener, workerHandler)

        return try {
            countDownLatch.await(5, TimeUnit.SECONDS)
            true
        } catch (e: TimeoutException) {
            LOGGER.e(e, "Binder not received in 5s")
            false
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window?.enableBlurBehind()

        if (!waitForBinder()) {
            finish()
            return
        }

        val uid = intent.getIntExtra("uid", -1)
        val pid = intent.getIntExtra("pid", -1)
        val requestCode = intent.getIntExtra("requestCode", -1)
        val ai = intent.getParcelableExtra<ApplicationInfo>("applicationInfo")
        if (uid == -1 || pid == -1 || ai == null) {
            finish()
            return
        }

        if (!checkSelfPermission()) {
            showPanel(
                title = getString(R.string.app_management_dialog_adb_is_limited_title),
                message = htmlToPlainText(
                    getString(R.string.app_management_dialog_adb_is_limited_message, Helps.ADB.get()),
                ),
                primaryText = getString(android.R.string.ok),
                onPrimary = { settle(uid, pid, requestCode, allowed = false, onetime = true) },
                secondaryText = null,
                onSecondary = {},
            )
            return
        }

        val label = try {
            ai.loadLabel(packageManager)
        } catch (e: Exception) {
            ai.packageName
        }

        showPanel(
            title = htmlToPlainText(
                getString(
                    R.string.permission_warning_template,
                    label,
                    getString(R.string.permission_group_description),
                ),
            ),
            message = null,
            primaryText = getString(R.string.grant_dialog_button_allow_always),
            onPrimary = { settle(uid, pid, requestCode, allowed = true, onetime = false) },
            secondaryText = getString(R.string.grant_dialog_button_deny),
            onSecondary = { settle(uid, pid, requestCode, allowed = false, onetime = true) },
        )

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    settle(uid, pid, requestCode, allowed = false, onetime = true)
                }
            },
        )
    }

    private fun showPanel(
        title: String,
        message: String?,
        primaryText: String,
        onPrimary: () -> Unit,
        secondaryText: String?,
        onSecondary: () -> Unit,
    ) {
        setContentView(
            ComposeView(this).apply {
                setContent {
                    ShizukuTheme {
                        MiuixGlassDialog(
                            onDismissRequest = onSecondary,
                            show = dialogVisible,
                            title = title,
                            onDismissFinished = { if (!isFinishing) finish() },
                        ) {
                            PermissionDialogContent(
                                message = message,
                                primaryText = primaryText,
                                onPrimary = onPrimary,
                                secondaryText = secondaryText,
                                onSecondary = onSecondary,
                            )
                        }
                    }
                }
            },
        )
        window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
    }
}

@Composable
private fun PermissionDialogContent(
    message: String?,
    primaryText: String,
    onPrimary: () -> Unit,
    secondaryText: String?,
    onSecondary: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (message != null) {
            Text(
                text = message,
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceContainerVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        GlassDialogButton(
            onClick = onPrimary,
            modifier = Modifier.fillMaxWidth(),
            role = GlassDialogButtonRole.Primary,
        ) {
            Text(text = primaryText, style = MiuixTheme.textStyles.button)
        }
        if (secondaryText != null) {
            GlassDialogButton(
                onClick = onSecondary,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(text = secondaryText, style = MiuixTheme.textStyles.button)
            }
        }
    }
}
