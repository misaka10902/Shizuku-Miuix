package moe.shizuku.manager.home

import android.content.Intent
import android.os.Build
import android.os.Process
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Image
import moe.shizuku.manager.Helps
import moe.shizuku.manager.R
import moe.shizuku.manager.management.AppsViewModel
import moe.shizuku.manager.management.ApplicationManagementActivity
import moe.shizuku.manager.model.ServiceStatus
import moe.shizuku.manager.settings.SettingsActivity
import moe.shizuku.manager.shell.ShellTutorialActivity
import moe.shizuku.manager.starter.Starter
import moe.shizuku.manager.starter.StarterActivity
import moe.shizuku.manager.ui.AnimatedGlassDialog
import moe.shizuku.manager.ui.CardActionButton
import moe.shizuku.manager.ui.CardHeaderBlock
import moe.shizuku.manager.ui.CardIcon
import moe.shizuku.manager.ui.CardSpacing
import moe.shizuku.manager.ui.GlassMenuEntry
import moe.shizuku.manager.ui.GlassMenuPopup
import moe.shizuku.manager.ui.MiuixPage
import moe.shizuku.manager.ui.PageListPadding
import moe.shizuku.manager.ui.SettingsCard
import moe.shizuku.manager.ui.TopBarGlassAction
import moe.shizuku.manager.ui.TopBarIconDefaults
import moe.shizuku.manager.ui.TopBarIcon
import moe.shizuku.manager.ui.htmlText
import moe.shizuku.manager.ui.pageScroll
import moe.shizuku.manager.utils.AppIconCache
import moe.shizuku.manager.utils.CustomTabsHelper
import moe.shizuku.manager.utils.EnvironmentUtils
import moe.shizuku.manager.utils.UserHandleCompat
import rikka.core.util.ClipboardUtils
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuApiConstants
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.glass.glassPopupAnchor
import top.yukonga.miuix.kmp.glass.glassPopupAnchorContent
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.icon.symbol.All
import top.yukonga.miuix.kmp.icon.symbol.Book
import top.yukonga.miuix.kmp.icon.symbol.Computer
import top.yukonga.miuix.kmp.icon.symbol.Error1
import top.yukonga.miuix.kmp.icon.symbol.HtmlViewer
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.icon.symbol.Power
import top.yukonga.miuix.kmp.icon.symbol.Send
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.icon.symbol.Wlan
import top.yukonga.miuix.kmp.symbol.Symbol
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun HomeScreen(homeModel: HomeViewModel, appsModel: AppsViewModel) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    val statusState by homeModel.serviceStatus.observeAsState()
    val grantedState by appsModel.grantedCount.observeAsState()
    val status = statusState?.data ?: ServiceStatus()
    val grantedCount = grantedState?.data ?: 0

    var menuExpanded by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var showAdbDiscovery by remember { mutableStateOf(false) }
    var showStop by remember { mutableStateOf(false) }
    var showAdbCommand by remember { mutableStateOf(false) }
    val menuAnchor = rememberGlassPopupAnchor()
    val listState = rememberLazyListState()

    val adbPermission = status.permission
    val running = status.isRunning
    val isPrimaryUser = UserHandleCompat.myUserId() == 0

    MiuixPage(
        title = stringResource(R.string.app_name),
        actions = {
            TopBarGlassAction(
                symbol = MiuixIcons.Symbol.Settings,
                description = stringResource(R.string.settings_title),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    context.startActivity(Intent(context, SettingsActivity::class.java))
                },
            )
            GlassIconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    menuExpanded = !menuExpanded
                },
                modifier = Modifier.glassPopupAnchor(
                    anchor = menuAnchor,
                    cornerRadius = GlassTopAppBarDefaults.ButtonSize / 2,
                    floating = true,
                ),
            ) {
                TopBarIcon(
                    symbol = MiuixIcons.Symbol.More,
                    contentDescription = null,
                    modifier = Modifier.glassPopupAnchorContent(menuAnchor),
                )
            }
        },
    ) { scene, topPadding, scrollBehavior, backdrop ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .pageScroll(scrollBehavior),
            contentPadding = PageListPadding(topPadding),
            verticalArrangement = Arrangement.spacedBy(CardSpacing),
        ) {
            item(key = "status") {
                ServerStatusCard(status = status)
            }
            if (running && adbPermission) {
                item(key = "apps") {
                    ManageAppsCard(grantedCount = grantedCount, enabled = true) {
                        context.startActivity(Intent(context, ApplicationManagementActivity::class.java))
                    }
                }
                item(key = "terminal") {
                    TerminalCard(enabled = true) {
                        context.startActivity(Intent(context, ShellTutorialActivity::class.java))
                    }
                }
            }
            if (running && !adbPermission) {
                item(key = "adb_limited") {
                    AdbLimitedCard {
                        CustomTabsHelper.launchUrlOrCopy(context, Helps.ADB_PERMISSION.get())
                    }
                }
            }
            if (isPrimaryUser) {
                val root = EnvironmentUtils.isRooted()
                val rootRestart = running && status.uid == 0
                if (root) {
                    item(key = "root") {
                        StartRootCard(restart = rootRestart) {
                            context.startActivity(
                                Intent(context, StarterActivity::class.java)
                                    .putExtra(StarterActivity.EXTRA_IS_ROOT, true),
                            )
                        }
                    }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R || EnvironmentUtils.getAdbTcpPort() > 0) {
                    item(key = "wireless_adb") {
                        StartWirelessAdbCard(onStart = { showAdbDiscovery = true })
                    }
                }
                item(key = "adb") {
                    StartAdbCard(onViewCommand = { showAdbCommand = true })
                }
                if (!root) {
                    item(key = "root") {
                        StartRootCard(restart = rootRestart) {
                            context.startActivity(
                                Intent(context, StarterActivity::class.java)
                                    .putExtra(StarterActivity.EXTRA_IS_ROOT, true),
                            )
                        }
                    }
                }
            }
            item(key = "learn_more") {
                LearnMoreCard {
                    CustomTabsHelper.launchUrlOrCopy(context, Helps.HOME.get())
                }
            }
        }

        GlassMenuPopup(
            expanded = menuExpanded,
            anchor = menuAnchor,
            anchorContent = {
                TopBarIcon(
                    symbol = MiuixIcons.Symbol.More,
                    contentDescription = null,
                )
            },
            backdrop = backdrop,
            onDismiss = { menuExpanded = false },
            items = listOf(
                GlassMenuEntry(
                    label = stringResource(R.string.action_stop),
                    icon = MiuixIcons.Symbol.Power.toImageVector(TopBarIconDefaults.Weight),
                    onClick = {
                        if (Shizuku.pingBinder()) {
                            showStop = true
                        }
                    },
                ),
                GlassMenuEntry(
                    label = stringResource(R.string.action_about),
                    icon = MiuixIcons.Symbol.Info.toImageVector(),
                    onClick = { showAbout = true },
                ),
            ),
        )

        AnimatedGlassDialog(
            show = showStop,
            onDismissRequest = { showStop = false },
            backdrop = backdrop,
            title = stringResource(R.string.action_stop),
            summary = stringResource(R.string.dialog_stop_message),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GlassDialogButton(
                    onClick = { showStop = false },
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = stringResource(android.R.string.cancel),
                        style = MiuixTheme.textStyles.button,
                    )
                }
                GlassDialogButton(
                    onClick = {
                        showStop = false
                        try {
                            Shizuku.exit()
                        } catch (ignored: Throwable) {
                        }
                    },
                    modifier = Modifier.weight(1f),
                    role = GlassDialogButtonRole.Destructive,
                ) {
                    Text(
                        text = stringResource(android.R.string.ok),
                        style = MiuixTheme.textStyles.button,
                    )
                }
            }
        }

        AnimatedGlassDialog(
            show = showAdbCommand,
            onDismissRequest = { showAdbCommand = false },
            backdrop = backdrop,
            title = stringResource(R.string.home_adb_button_view_command),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(
                        text = htmlText(
                            context.getString(
                                R.string.home_adb_dialog_view_command_message,
                                Starter.adbCommand,
                            ),
                        ),
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceContainerVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        GlassDialogButton(
                            onClick = {
                                if (ClipboardUtils.put(context, Starter.adbCommand)) {
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.toast_copied_to_clipboard, Starter.adbCommand),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = stringResource(R.string.home_adb_dialog_view_command_copy_button),
                                style = MiuixTheme.textStyles.button,
                            )
                        }
                        GlassDialogButton(
                            onClick = {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, Starter.adbCommand)
                                }
                                context.startActivity(
                                    Intent.createChooser(
                                        sendIntent,
                                        context.getString(R.string.home_adb_dialog_view_command_button_send),
                                    ),
                                )
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = stringResource(R.string.home_adb_dialog_view_command_button_send),
                                style = MiuixTheme.textStyles.button,
                            )
                        }
                    }
                }
        }

        AboutDialog(show = showAbout, backdrop = backdrop, onDismiss = { showAbout = false })

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            AdbDiscoveryDialog(
                show = showAdbDiscovery,
                backdrop = backdrop,
                onDismiss = { showAdbDiscovery = false },
            )
        }
    }
}

@Composable
private fun ServerStatusCard(status: ServiceStatus) {
    val context = LocalContext.current
    val scheme = MiuixTheme.colorScheme
    val ok = status.isRunning
    val isRoot = status.uid == 0
    val user = if (isRoot) "root" else "ADB"
    val title = if (ok) {
        context.getString(R.string.home_status_service_is_running, context.getString(R.string.app_name))
    } else {
        context.getString(R.string.home_status_service_not_running, context.getString(R.string.app_name))
    }
    val summary = if (ok) {
        if (status.apiVersion != Shizuku.getLatestServiceVersion() ||
            status.patchVersion != ShizukuApiConstants.SERVER_PATCH_VERSION
        ) {
            context.getString(
                R.string.home_status_service_version_update,
                user,
                "${status.apiVersion}.${status.patchVersion}",
                "${Shizuku.getLatestServiceVersion()}.${ShizukuApiConstants.SERVER_PATCH_VERSION}",
            )
        } else {
            context.getString(
                R.string.home_status_service_version,
                user,
                "${status.apiVersion}.${status.patchVersion}",
            )
        }
    } else {
        ""
    }

    if (!ok) {
        SettingsCard(contentPadding = PaddingValues(0.dp)) {
            BasicComponent(title = title)
        }
        return
    }

    // Same geometry as the KernelSU home status card: the 110.dp outline check badge is
    // pinned to the bottom end corner and pushed out by (27.dp, 31.dp) so the card clips it,
    // the height of the card comes from that badge through IntrinsicSize.Min.
    val dark = scheme.surface.luminance() < 0.5f

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 20.dp,
            insideMargin = PaddingValues(0.dp),
            colors = CardDefaults.defaultColors(
                color = if (dark) Color(0xFF1A3825) else Color(0xFFDFFAE4),
            ),
        ) {
            Box {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .offset(x = 27.dp, y = 31.dp),
                    contentAlignment = Alignment.BottomEnd,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_check_circle_outline_24dp),
                        contentDescription = null,
                        modifier = Modifier.size(110.dp),
                        tint = if (dark) Color(0xFF4CD97B) else Color(0xFF36D167),
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    contentAlignment = Alignment.TopStart,
                ) {
                    Column {
                        Text(
                            text = title,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = scheme.onSurfaceContainer,
                        )
                        if (summary.isNotEmpty()) {
                            Spacer(Modifier.height(1.dp))
                            Text(
                                text = summary,
                                fontSize = 15.sp,
                                color = scheme.onSurfaceContainer,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ManageAppsCard(grantedCount: Int, enabled: Boolean, onClick: () -> Unit) {
    val context = LocalContext.current

    SettingsCard(contentPadding = PaddingValues(0.dp)) {
        ArrowPreference(
            title = context.resources.getQuantityString(
                R.plurals.home_app_management_authorized_apps_count,
                grantedCount,
                grantedCount,
            ),
            summary = stringResource(R.string.home_app_management_view_authorized_apps),
            enabled = enabled,
            startAction = {
                CardIcon(
                    symbol = MiuixIcons.Symbol.All,
                    tint = if (enabled) {
                        MiuixTheme.colorScheme.onBackground
                    } else {
                        MiuixTheme.colorScheme.disabledOnSecondary
                    },
                    modifier = Modifier.padding(end = 6.dp),
                )
            },
            onClick = onClick,
        )
    }
}

@Composable
private fun TerminalCard(enabled: Boolean, onClick: () -> Unit) {
    SettingsCard(contentPadding = PaddingValues(0.dp)) {
        ArrowPreference(
            title = stringResource(R.string.home_terminal_title),
            summary = stringResource(R.string.home_terminal_description),
            enabled = enabled,
            startAction = {
                CardIcon(
                    symbol = MiuixIcons.Symbol.HtmlViewer,
                    tint = if (enabled) {
                        MiuixTheme.colorScheme.onBackground
                    } else {
                        MiuixTheme.colorScheme.disabledOnSecondary
                    },
                    modifier = Modifier.padding(end = 6.dp),
                )
            },
            onClick = onClick,
        )
    }
}

@Composable
private fun AdbLimitedCard(onHelp: () -> Unit) {
    val scheme = MiuixTheme.colorScheme
    SettingsCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Symbol(
                symbol = MiuixIcons.Symbol.Error1,
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = scheme.error,
            )
            Text(
                text = stringResource(R.string.home_adb_is_limited_title),
                style = MiuixTheme.textStyles.headline2,
                color = scheme.error,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.home_adb_is_limited_description),
            style = MiuixTheme.textStyles.body2,
            color = scheme.onSurfaceContainerVariant,
        )
        Spacer(Modifier.height(16.dp))
        CardActionButton(
            text = stringResource(R.string.home_adb_button_view_help),
            onClick = onHelp,
        )
    }
}

@Composable
private fun StartRootCard(restart: Boolean, onClick: () -> Unit) {
    val context = LocalContext.current
    val body = buildString {
        append(
            context.getString(
                R.string.home_root_description,
                "<b><a href=\"https://dontkillmyapp.com/\">Don't kill my app!</a></b>",
            ),
        )
        if (Shizuku.pingBinder()) {
            append("<p>")
            append(
                context.getString(
                    R.string.home_root_description_sui,
                    "<b><a href=\"${Helps.SUI.get()}\">Sui</a></b>",
                    "Sui",
                ),
            )
        }
    }
    SettingsCard {
        CardHeaderBlock(
            symbol = MiuixIcons.Symbol.Power,
            title = stringResource(R.string.home_root_title),
            body = htmlText(body),
        )
        Spacer(Modifier.height(16.dp))
        CardActionButton(
            text = stringResource(
                if (restart) R.string.home_root_button_restart else R.string.home_root_button_start,
            ),
            onClick = onClick,
        )
    }
}

@Composable
private fun StartWirelessAdbCard(onStart: () -> Unit) {
    val context = LocalContext.current
    val scheme = MiuixTheme.colorScheme
    val supportsPairing = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R

    SettingsCard {
        CardHeaderBlock(
            symbol = MiuixIcons.Symbol.Wlan,
            title = stringResource(R.string.home_wireless_adb_title),
            body = htmlText(
                if (supportsPairing) {
                    context.getString(
                        R.string.home_wireless_adb_description,
                        Helps.ADB_ANDROID11.get(),
                    )
                } else {
                    context.getString(R.string.home_wireless_adb_description_pre_11)
                },
            ),
        )
        Spacer(Modifier.height(16.dp))
        if (supportsPairing) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CardActionButton(
                    text = stringResource(R.string.adb_pairing),
                    onClick = { StartWirelessAdb.onPairClicked(context) },
                    modifier = Modifier.weight(1f),
                )
                CardActionButton(
                    text = stringResource(R.string.home_root_button_start),
                    onClick = onStart,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColorsPrimary(),
                )
            }
        } else {
            CardActionButton(
                text = stringResource(R.string.home_root_button_start),
                onClick = onStart,
                colors = ButtonDefaults.buttonColorsPrimary(),
            )
        }
    }
}

@Composable
private fun StartAdbCard(onViewCommand: () -> Unit) {
    val context = LocalContext.current
    SettingsCard {
        CardHeaderBlock(
            symbol = MiuixIcons.Symbol.Computer,
            title = stringResource(R.string.home_adb_title),
            body = htmlText(
                context.getString(R.string.home_adb_description, Helps.ADB.get()),
            ),
        )
        Spacer(Modifier.height(16.dp))
        CardActionButton(
            text = stringResource(R.string.home_adb_button_view_command),
            onClick = onViewCommand,
        )
    }
}

@Composable
private fun LearnMoreCard(onClick: () -> Unit) {
    SettingsCard(contentPadding = PaddingValues(0.dp)) {
        ArrowPreference(
            title = stringResource(R.string.home_learn_more_title),
            summary = stringResource(R.string.home_learn_more_description),
            startAction = {
                CardIcon(symbol = MiuixIcons.Symbol.Book, modifier = Modifier.padding(end = 6.dp))
            },
            onClick = onClick,
        )
    }
}

@Composable
private fun AboutDialog(show: Boolean, backdrop: Backdrop, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val icon = remember {
        runCatching {
            AppIconCache.getOrLoadBitmap(
                context,
                context.applicationInfo,
                Process.myUid() / 100000,
                context.resources.getDimensionPixelOffset(R.dimen.default_app_icon_size),
            )?.asImageBitmap()
        }.getOrNull()
    }
    val versionName = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull()
    }

    AnimatedGlassDialog(
        show = show,
        onDismissRequest = onDismiss,
        backdrop = backdrop,
        title = stringResource(R.string.app_name),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (icon != null) {
                Image(
                    bitmap = icon,
                    contentDescription = null,
                    modifier = Modifier.size(56.dp),
                )
            }
            Text(
                text = versionName ?: "",
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Text(
                text = htmlText(
                    context.getString(
                        R.string.about_view_source_code,
                        "<b><a href=\"https://github.com/RikkaApps/Shizuku\">GitHub</a></b>",
                    ),
                ),
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceContainerVariant,
            )
            GlassDialogButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(android.R.string.ok),
                    style = MiuixTheme.textStyles.button,
                )
            }
        }
    }
}
