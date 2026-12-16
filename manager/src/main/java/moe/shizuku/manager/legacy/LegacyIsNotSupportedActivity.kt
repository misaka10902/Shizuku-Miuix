package moe.shizuku.manager.legacy

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import moe.shizuku.manager.MainActivity
import moe.shizuku.manager.R
import moe.shizuku.manager.app.AppActivity
import moe.shizuku.manager.ui.ShizukuTheme
import moe.shizuku.manager.ui.htmlText
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import moe.shizuku.manager.ui.DialogPanel

class LegacyIsNotSupportedActivity : AppActivity() {

    companion object {

        /**
         * Activity result: user denied request (only API pre-23).
         */
        private inline val RESULT_CANCELED get() = Activity.RESULT_CANCELED

        /**
         * Activity result: error, such as manager app itself not authorized.
         */
        private const val RESULT_ERROR = 1
    }

    private fun finishWithError() {
        setResult(RESULT_ERROR)
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val callingComponent = callingActivity
        if (callingComponent == null) {
            setResult(RESULT_CANCELED)
            finish()
            return
        }

        val ai = try {
            packageManager.getApplicationInfo(callingComponent.packageName, PackageManager.GET_META_DATA)
        } catch (e: Throwable) {
            finish()
            return
        }

        val label = try {
            ai.loadLabel(packageManager)
        } catch (e: Exception) {
            ai.packageName
        }

        val v3Support = ai.metaData?.getBoolean("moe.shizuku.client.V3_SUPPORT") == true

        setContentView(
            ComposeView(this).apply {
                setContent {
                    ShizukuTheme {
                        DialogPanel(onDismiss = null) {
                            if (v3Support) {
                                LegacyDialog(
                                    title = getString(R.string.dialog_requesting_legacy_title, label),
                                    message = getString(R.string.dialog_requesting_legacy_message, label),
                                    neutralText = getString(R.string.dialog_requesting_legacy_button_open_shizuku),
                                    onNeutral = {
                                        startActivity(
                                            Intent(this@LegacyIsNotSupportedActivity, MainActivity::class.java)
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                        )
                                    },
                                    onDismiss = { finishWithError() },
                                )
                            } else {
                                LegacyDialog(
                                    title = getString(R.string.dialog_legacy_not_support_title, label),
                                    message = getString(R.string.dialog_legacy_not_support_message, label),
                                    neutralText = null,
                                    onNeutral = {},
                                    onDismiss = { finishWithError() },
                                )
                            }
                        }
                    }
                }
            },
        )
    }
}

@Composable
private fun LegacyDialog(
    title: String,
    message: String,
    neutralText: String?,
    onNeutral: () -> Unit,
    onDismiss: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    Text(
        text = title,
        style = MiuixTheme.textStyles.title3,
        color = MiuixTheme.colorScheme.onSurfaceContainer,
    )
    Spacer(Modifier.height(12.dp))
    Text(
        text = htmlText(message),
        style = MiuixTheme.textStyles.body2,
        color = MiuixTheme.colorScheme.onSurfaceContainerVariant,
    )
    Spacer(Modifier.height(24.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (neutralText != null) {
            Button(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    onNeutral()
                },
                modifier = Modifier.weight(1f),
            ) {
                Text(text = neutralText, style = MiuixTheme.textStyles.button)
            }
        }
        Button(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                onDismiss()
            },
            modifier = Modifier.weight(1f),
            colors = ButtonDefaults.buttonColorsPrimary(),
        ) {
            Text(
                text = stringResource(android.R.string.ok),
                style = MiuixTheme.textStyles.button,
            )
        }
    }
}
