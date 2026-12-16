package moe.shizuku.manager.home

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build.VERSION_CODES
import android.provider.Settings
import android.view.Gravity
import android.widget.Toast
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import moe.shizuku.manager.R
import moe.shizuku.manager.ShizukuSettings
import moe.shizuku.manager.adb.AdbInvalidPairingCodeException
import moe.shizuku.manager.adb.AdbKey
import moe.shizuku.manager.adb.AdbKeyException
import moe.shizuku.manager.adb.AdbMdns
import moe.shizuku.manager.adb.AdbPairingClient
import moe.shizuku.manager.adb.PreferenceAdbKeyStore
import moe.shizuku.manager.ui.MiuixDialogFragment
import rikka.lifecycle.viewModels
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.net.ConnectException

@RequiresApi(VERSION_CODES.R)
class AdbPairDialogFragment : MiuixDialogFragment() {

    override val dismissOnOutsideTouch: Boolean get() = false

    private val viewModel by viewModels { ViewModel(requireContext()) }

    @Composable
    override fun Content() {
        val context = LocalContext.current
        val haptic = LocalHapticFeedback.current
        val activity = requireActivity()
        val inMultiScreenOrDisplay = activity.isInMultiWindowMode ||
            ((activity.window?.decorView?.display?.displayId ?: -1) > 0)

        val portState by viewModel.port.observeAsState(-1)
        val resultState by viewModel.result.observeAsState()
        val successState by viewModel.success.observeAsState()
        val discovered = portState != -1

        var port by remember { mutableStateOf("") }
        var code by remember { mutableStateOf("") }
        var portError by remember { mutableStateOf<String?>(null) }
        var codeError by remember { mutableStateOf<String?>(null) }

        LaunchedEffect(portState) {
            if (portState != -1) {
                port = portState.toString()
            }
        }

        LaunchedEffect(successState) {
            if (successState == true) {
                dismissDialog()
            }
        }

        LaunchedEffect(resultState) {
            val result = resultState ?: return@LaunchedEffect
            when (result) {
                is ConnectException -> portError = context.getString(R.string.cannot_connect_port)
                is AdbInvalidPairingCodeException -> codeError = context.getString(R.string.paring_code_is_wrong)
                is AdbKeyException -> Toast.makeText(
                    context,
                    context.getString(R.string.adb_error_key_store),
                    Toast.LENGTH_LONG,
                ).apply { setGravity(Gravity.CENTER, 0, 0) }.show()
            }
        }

        Text(
            text = stringResource(
                if (discovered) R.string.dialog_adb_pairing_title else R.string.dialog_adb_pairing_discovery,
            ),
            style = MiuixTheme.textStyles.title3,
            color = MiuixTheme.colorScheme.onSurfaceContainer,
        )
        Spacer(Modifier.height(16.dp))

        if (inMultiScreenOrDisplay) {
            Text(
                text = stringResource(R.string.dialog_adb_pairing_message),
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceContainerVariant,
            )
        } else {
            Text(
                text = stringResource(R.string.adb_pairing_requires_multi_window),
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.error,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.adb_pairing_requires_multi_window_reason),
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceContainerVariant,
            )
        }

        if (discovered) {
            Spacer(Modifier.height(16.dp))
            GlassTextField(
                value = code,
                onValueChange = {
                    code = it
                    codeError = null
                },
                label = stringResource(R.string.dialog_adb_pairing_paring_code),
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            if (codeError != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = codeError.orEmpty(),
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.error,
                )
            }
            if (portError != null) {
                Spacer(Modifier.height(12.dp))
                GlassTextField(
                    value = port,
                    onValueChange = {
                        port = it
                        portError = null
                    },
                    label = stringResource(R.string.dialog_adb_port),
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = portError.orEmpty(),
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.error,
                )
            }
        }

        Spacer(Modifier.height(24.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    dismissDialog()
                },
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = stringResource(android.R.string.cancel),
                    style = MiuixTheme.textStyles.button,
                )
            }
            if (discovered) {
                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        val portValue = port.toIntOrNull() ?: -1
                        if (portValue > 65535 || portValue < 1) {
                            portError = context.getString(R.string.dialog_adb_invalid_port)
                            return@Button
                        }
                        viewModel.run(portValue, code)
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColorsPrimary(),
                ) {
                    Text(
                        text = stringResource(android.R.string.ok),
                        style = MiuixTheme.textStyles.button,
                    )
                }
            } else {
                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        openDeveloperSettings(context)
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = stringResource(R.string.development_settings),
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
        } catch (e: ActivityNotFoundException) {
        }
    }
}

@SuppressLint("NewApi")
private class ViewModel(context: Context) : androidx.lifecycle.ViewModel() {

    private val _result = MutableLiveData<Throwable?>()
    val result = _result as LiveData<Throwable?>

    private val _success = MutableLiveData<Boolean>()
    val success = _success as LiveData<Boolean>

    private val _port = MutableLiveData<Int>()
    val port = _port as LiveData<Int>

    private val adbMdns: AdbMdns = AdbMdns(context, AdbMdns.TLS_PAIRING) {
        _port.postValue(it)
    }

    init {
        adbMdns.start()
    }

    fun run(port: Int, password: String) {
        GlobalScope.launch(Dispatchers.IO) {
            val host = "127.0.0.1"

            val key = try {
                AdbKey(PreferenceAdbKeyStore(ShizukuSettings.getPreferences()), "shizuku")
            } catch (e: Throwable) {
                e.printStackTrace()
                _result.postValue(AdbKeyException(e))
                return@launch
            }

            AdbPairingClient(host, port, password, key).runCatching {
                start()
            }.onFailure {
                _result.postValue(it)
                it.printStackTrace()
            }.onSuccess {
                if (it) {
                    _success.postValue(true)
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        adbMdns.stop()
    }
}
