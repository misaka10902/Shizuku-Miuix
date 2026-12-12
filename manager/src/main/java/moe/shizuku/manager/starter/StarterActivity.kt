package moe.shizuku.manager.starter

import android.content.Context
import android.os.Bundle
import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.Observer
import com.topjohnwu.superuser.CallbackList
import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import moe.shizuku.manager.AppConstants.EXTRA
import moe.shizuku.manager.R
import moe.shizuku.manager.ShizukuSettings
import moe.shizuku.manager.adb.AdbClient
import moe.shizuku.manager.adb.AdbKey
import moe.shizuku.manager.adb.AdbKeyException
import moe.shizuku.manager.adb.PreferenceAdbKeyStore
import moe.shizuku.manager.app.AppActivity
import moe.shizuku.manager.ui.AnimatedGlassDialog
import moe.shizuku.manager.ui.MiuixPage
import moe.shizuku.manager.ui.SettingsCard
import moe.shizuku.manager.ui.PageListPadding
import moe.shizuku.manager.ui.TopBarGlassAction
import moe.shizuku.manager.ui.ShizukuTheme
import rikka.lifecycle.Resource
import rikka.lifecycle.Status
import rikka.lifecycle.viewModels
import rikka.shizuku.Shizuku
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.symbol.Symbol
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.net.ConnectException
import javax.net.ssl.SSLProtocolException

private class NotRootedException : Exception()

class StarterActivity : AppActivity() {

    private val viewModel by viewModels {
        ViewModel(
            this,
            intent.getBooleanExtra(EXTRA_IS_ROOT, true),
            intent.getStringExtra(EXTRA_HOST),
            intent.getIntExtra(EXTRA_PORT, 0),
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        WindowCompat.setDecorFitsSystemWindows(window, false)

        setContentView(
            ComposeView(this).apply {
                setContent {
                    ShizukuTheme {
                        StarterScreen(
                            viewModel = viewModel,
                            onClose = { finish() },
                        )
                    }
                }
            },
        )
    }

    companion object {

        const val EXTRA_IS_ROOT = "$EXTRA.IS_ROOT"
        const val EXTRA_HOST = "$EXTRA.HOST"
        const val EXTRA_PORT = "$EXTRA.PORT"
    }
}

@Composable
private fun StarterScreen(viewModel: ViewModel, onClose: () -> Unit) {
    val context = LocalContext.current
    var output by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf(0) }
    var errorSummary by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Throwable?>(null) }
    val scrollState = rememberScrollState()

    // Do not use observeAsState() here: the ViewModel keeps appending to the very same
    // StringBuilder, so Resource.equals() always reports "unchanged" and Compose would
    // never recompose. Observing manually and converting to a fresh String fixes that.
    DisposableEffect(viewModel) {
        val observer = Observer<Resource<StringBuilder>> { resource ->
            error = resource.error
            isError = resource.status == Status.ERROR
            output = resource.data?.toString()?.trim().orEmpty()
        }
        viewModel.output.observeForever(observer)
        onDispose { viewModel.output.removeObserver(observer) }
    }

    LaunchedEffect(output, isError, error) {
        if (output.endsWith("info: shizuku_starter exit with 0")) {
            viewModel.appendOutput("")
            viewModel.appendOutput("Waiting for service...")

            Shizuku.addBinderReceivedListener(object : Shizuku.OnBinderReceivedListener {
                override fun onBinderReceived() {
                    Shizuku.removeBinderReceivedListener(this)
                    viewModel.appendOutput("Service started, this window will be automatically closed in 3 seconds")
                }
            })
        } else if (isError) {
            val message = when (error) {
                is AdbKeyException -> R.string.adb_error_key_store
                is NotRootedException -> R.string.start_with_root_failed
                is ConnectException -> R.string.cannot_connect_port
                is SSLProtocolException -> R.string.adb_pair_required
                else -> 0
            }
            if (message != 0) {
                errorSummary = context.getString(message)
                errorMessage = message
            }
        }
        // Let the new output be laid out first, then stick to the bottom.
        withFrameNanos { }
        scrollState.scrollTo(scrollState.maxValue)
    }

    LaunchedEffect(output) {
        if (output.endsWith("Service started, this window will be automatically closed in 3 seconds")) {
            delay(3000)
            onClose()
        }
    }

    MiuixPage(
        title = stringResource(R.string.starter),
        navigationIcon = {
            TopBarGlassAction(
                symbol = MiuixIcons.Symbol.Close1,
                description = null,
                onClick = onClose,
            )
        },
    ) { scene, topPadding, scrollBehavior, backdrop ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(PageListPadding(topPadding))
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SettingsCard {
                Text(
                    text = output,
                    style = MiuixTheme.textStyles.body2.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                    ),
                    color = MiuixTheme.colorScheme.onSurfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        AnimatedGlassDialog(
            show = errorMessage != 0,
            onDismissRequest = { errorMessage = 0 },
            backdrop = backdrop,
            summary = errorSummary,
        ) {
            GlassDialogButton(
                onClick = { errorMessage = 0 },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(android.R.string.ok),
                    style = MiuixTheme.textStyles.button,
                )
            }
        }
    }
}

private class ViewModel(context: Context, root: Boolean, host: String?, port: Int) : androidx.lifecycle.ViewModel() {

    private val sb = StringBuilder()
    private val _output = MutableLiveData<Resource<StringBuilder>>()

    val output = _output as LiveData<Resource<StringBuilder>>

    init {
        try {
            if (root) {
                startRoot()
            } else {
                startAdb(host!!, port)
            }
        } catch (e: Throwable) {
            postResult(e)
        }
    }

    fun appendOutput(line: String) {
        sb.appendLine(line)
        postResult()
    }

    private fun postResult(throwable: Throwable? = null) {
        if (throwable == null) {
            _output.postValue(Resource.success(sb))
        } else {
            _output.postValue(Resource.error(throwable, sb))
        }
    }

    private fun startRoot() {
        sb.append("Starting with root...").append('\n').append('\n')
        postResult()

        GlobalScope.launch(Dispatchers.IO) {
            if (!Shell.getShell().isRoot) {
                Shell.getCachedShell()?.close()
                sb.append('\n').append("Can't open root shell, try again...").append('\n')

                postResult()
                if (!Shell.getShell().isRoot) {
                    sb.append('\n').append("Still not :(").append('\n')
                    postResult(NotRootedException())
                    return@launch
                }
            }

            Shell.cmd(Starter.internalCommand).to(object : CallbackList<String?>() {
                override fun onAddElement(s: String?) {
                    sb.append(s).append('\n')
                    postResult()
                }
            }).submit {
                if (it.code != 0) {
                    sb.append('\n').append("Send this to developer may help solve the problem.")
                    postResult()
                }
            }
        }
    }

    private fun startAdb(host: String, port: Int) {
        sb.append("Starting with wireless adb in port $port...").append('\n').append('\n')
        postResult()

        GlobalScope.launch(Dispatchers.IO) {
            val key = try {
                AdbKey(PreferenceAdbKeyStore(ShizukuSettings.getPreferences()), "shizuku")
            } catch (e: Throwable) {
                e.printStackTrace()
                sb.append('\n').append(Log.getStackTraceString(e))

                postResult(AdbKeyException(e))
                return@launch
            }

            AdbClient(host, port, key).runCatching {
                connect()
                shellCommand(Starter.internalCommand) {
                    sb.append(String(it))
                    postResult()
                }
                close()
            }.onFailure {
                it.printStackTrace()

                sb.append('\n').append(Log.getStackTraceString(it))
                postResult(it)
            }
        }
    }
}
