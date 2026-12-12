package moe.shizuku.manager.management

import android.content.pm.PackageInfo
import android.os.Bundle
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import moe.shizuku.manager.Helps
import moe.shizuku.manager.R
import moe.shizuku.manager.app.AppActivity
import moe.shizuku.manager.authorization.AuthorizationManager
import moe.shizuku.manager.ui.AnimatedGlassDialog
import moe.shizuku.manager.ui.CardHeader
import moe.shizuku.manager.ui.CardSummary
import moe.shizuku.manager.ui.SettingsCard
import moe.shizuku.manager.ui.TopBarGlassAction
import moe.shizuku.manager.ui.pageScroll
import moe.shizuku.manager.ui.LocalSceneBackdrop
import moe.shizuku.manager.ui.CardSpacing
import moe.shizuku.manager.ui.MiuixPage
import moe.shizuku.manager.ui.PageListPadding
import moe.shizuku.manager.ui.htmlText
import moe.shizuku.manager.utils.AppIconCache
import moe.shizuku.manager.utils.CustomTabsHelper
import moe.shizuku.manager.utils.ShizukuSystemApis
import moe.shizuku.manager.utils.UserHandleCompat
import rikka.lifecycle.Status
import rikka.shizuku.Shizuku
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.All
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.symbol.Symbol
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.util.Objects

class ApplicationManagementActivity : AppActivity() {

    private val viewModel by appsViewModel()

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        if (!isFinishing) {
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!Shizuku.pingBinder()) {
            finish()
            return
        }

        WindowCompat.setDecorFitsSystemWindows(window, false)

        viewModel.packages.observe(this) {
            if (it.status == Status.ERROR) {
                finish()
                val tr = it.error
                Toast.makeText(this, Objects.toString(tr, "unknown"), Toast.LENGTH_SHORT).show()
                tr?.printStackTrace()
            }
        }
        if (viewModel.packages.value == null) {
            viewModel.load()
        }

        setContentView(
            ComposeView(this).apply {
                setContent {
                    moe.shizuku.manager.ui.ShizukuTheme {
                        AppListScreen(
                            viewModel = viewModel,
                            onBack = { finish() },
                        )
                    }
                }
            },
        )

        Shizuku.addBinderDeadListener(binderDeadListener)
    }

    override fun onResume() {
        super.onResume()
        viewModel.load(true)
    }

    override fun onDestroy() {
        super.onDestroy()
        Shizuku.removeBinderDeadListener(binderDeadListener)
    }
}

@Composable
private fun AppListScreen(viewModel: AppsViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val packagesState by viewModel.packages.observeAsState()
    val packages = packagesState?.data.orEmpty()
    var revision by remember { mutableIntStateOf(0) }
    var showAdbLimited by remember { mutableStateOf(false) }

    MiuixPage(
        title = stringResource(R.string.home_app_management_title),
        navigationIcon = {
            TopBarGlassAction(
                symbol = MiuixIcons.Symbol.ChevronBackward,
                description = null,
                onClick = onBack,
            )
        },
    ) { scene, topPadding, scrollBehavior, backdrop ->
        if (packages.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(PageListPadding(topPadding)),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = MiuixIcons.Symbol.All.toImageVector(),
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = MiuixTheme.colorScheme.onSurfaceContainerVariant,
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.home_app_management_empty),
                        style = MiuixTheme.textStyles.body1,
                        color = MiuixTheme.colorScheme.onSurfaceContainer,
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .pageScroll(scrollBehavior),
                contentPadding = PageListPadding(topPadding),
                verticalArrangement = Arrangement.spacedBy(CardSpacing),
            ) {
                items(packages, key = { it.packageName + it.applicationInfo?.uid }) { pi ->
                    AppCard(
                        info = pi,
                        revision = revision,
                        onToggle = { showAdbLimited = true },
                    ) {
                        revision++
                        viewModel.load(true)
                    }
                }
            }
        }

        AnimatedGlassDialog(
            show = showAdbLimited,
            onDismissRequest = { showAdbLimited = false },
            backdrop = backdrop,
            title = stringResource(R.string.app_management_dialog_adb_is_limited_title),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    text = htmlText(
                        context.getString(
                            R.string.app_management_dialog_adb_is_limited_message,
                            Helps.ADB.get(),
                        ),
                    ),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceContainerVariant,
                )
                GlassDialogButton(
                    onClick = {
                        showAdbLimited = false
                        CustomTabsHelper.launchUrlOrCopy(context, Helps.ADB.get())
                    },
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
}

@Composable
private fun AppCard(
    info: PackageInfo,
    revision: Int,
    onToggle: () -> Unit,
    onToggleDone: () -> Unit,
) {
    val context = LocalContext.current
    val ai = info.applicationInfo ?: return
    val uid = ai.uid
    val packageName = info.packageName
    val pm = context.packageManager

    val granted = remember(revision, packageName) {
        AuthorizationManager.granted(packageName, uid)
    }
    val requiresRoot = remember(revision, packageName) {
        ai.metaData?.getBoolean("moe.shizuku.client.V3_REQUIRES_ROOT") == true
    }
    val label = remember(revision, packageName) {
        val userId = UserHandleCompat.getUserId(uid)
        if (userId != UserHandleCompat.myUserId()) {
            val userInfo = runCatching { ShizukuSystemApis.getUserInfo(userId) }.getOrNull()
            "${ai.loadLabel(pm)} - ${userInfo?.name} ($userId)"
        } else {
            ai.loadLabel(pm)
        }
    }
    var bitmap by remember(packageName) {
        mutableStateOf<android.graphics.Bitmap?>(null)
    }
    LaunchedEffect(packageName) {
        bitmap = withContext(Dispatchers.IO) {
            runCatching {
                AppIconCache.getOrLoadBitmap(
                    context,
                    ai,
                    uid / 100000,
                    context.resources.getDimensionPixelSize(R.dimen.default_app_icon_size),
                )
            }.getOrNull()
        }
    }

    SettingsCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                val icon = bitmap
                if (icon != null) {
                    Image(
                        bitmap = icon.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier.size(40.dp),
                    )
                } else {
                    Icon(
                        imageVector = MiuixIcons.Symbol.Info.toImageVector(),
                        contentDescription = null,
                        modifier = Modifier.size(32.dp),
                        tint = MiuixTheme.colorScheme.onSurfaceContainerVariant,
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label.toString(),
                    style = MiuixTheme.textStyles.body1,
                    color = MiuixTheme.colorScheme.onSurfaceContainer,
                )
                Spacer(Modifier.height(2.dp))
                CardSummary(text = packageName)
                if (requiresRoot) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.app_management_item_summary_requires_root),
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
            Switch(
                checked = granted,
                onCheckedChange = {
                    try {
                        if (granted) {
                            AuthorizationManager.revoke(packageName, uid)
                        } else {
                            AuthorizationManager.grant(packageName, uid)
                        }
                        onToggleDone()
                    } catch (e: SecurityException) {
                        val shizukuUid = runCatching { Shizuku.getUid() }.getOrDefault(-1)
                        if (shizukuUid != 0) {
                            onToggle()
                        }
                    }
                },
            )
        }
    }
}
