package moe.shizuku.manager.settings

import android.content.ComponentName
import android.os.Process
import android.text.TextUtils
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.withContext
import moe.shizuku.manager.R
import moe.shizuku.manager.ShizukuSettings
import moe.shizuku.manager.ktx.isComponentEnabled
import moe.shizuku.manager.ktx.setComponentEnabled
import moe.shizuku.manager.receiver.BootCompleteReceiver
import moe.shizuku.manager.ui.HapticGlassDialogButton
import moe.shizuku.manager.ui.AnimatedGlassDialog
import moe.shizuku.manager.ui.CardSpacing
import moe.shizuku.manager.ui.MiuixPage
import moe.shizuku.manager.ui.SettingsGroup
import moe.shizuku.manager.ui.TopBarGlassAction
import moe.shizuku.manager.ui.htmlText
import moe.shizuku.manager.ui.htmlToPlainText
import moe.shizuku.manager.utils.AppIconCache
import moe.shizuku.manager.utils.CustomTabsHelper
import rikka.material.app.LocaleDelegate
import rikka.shizuku.manager.ShizukuLocales
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import java.util.Locale
import moe.shizuku.manager.ShizukuSettings.LANGUAGE as KEY_LANGUAGE
import moe.shizuku.manager.ShizukuSettings.NIGHT_MODE as KEY_NIGHT_MODE

@Composable
fun SettingsScreen(activity: SettingsActivity, onBack: () -> Unit) {
    val context = LocalContext.current
    var nightMode by remember { mutableIntStateOf(ShizukuSettings.getNightMode()) }
    var showAbout by remember { mutableStateOf(false) }

    MiuixPage(
        title = stringResource(R.string.settings_title),
        navigationIcon = {
            TopBarGlassAction(
                symbol = MiuixIcons.Symbol.ChevronBackward,
                description = null,
                onClick = onBack,
            )
        },
    ) { pagePadding, scrollBehavior, backdrop ->
        val haptic = LocalHapticFeedback.current
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .overScrollVertical(onOffsetChanged = { offset ->
                    scrollBehavior.state.overscrollOffset = offset
                })
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .scrollEndHaptic(hapticFeedbackType = HapticFeedbackType.TextHandleMove),
            contentPadding = pagePadding,
            verticalArrangement = Arrangement.spacedBy(CardSpacing),
        ) {
            item(key = "ui_theme_canvas") {
                val systemDark = isSystemInDarkTheme()
                val effectiveDark = when {
                    nightMode == AppCompatDelegate.MODE_NIGHT_YES -> true
                    nightMode == AppCompatDelegate.MODE_NIGHT_NO -> false
                    else -> systemDark
                }
                ThemeModeSelector(
                    darkSelected = effectiveDark,
                    onPick = { dark ->
                        val pickedMode = if (dark) {
                            AppCompatDelegate.MODE_NIGHT_YES
                        } else {
                            AppCompatDelegate.MODE_NIGHT_NO
                        }
                        if (pickedMode != nightMode) {
                            ShizukuSettings.getPreferences()
                                .edit()
                                .putInt(KEY_NIGHT_MODE, pickedMode)
                                .apply()
                            nightMode = pickedMode
                        }
                    },
                )
            }

            item(key = "ui_switches") {
                SettingsGroup {
                    val isFollowSystem = nightMode == AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                    val systemDark = isSystemInDarkTheme()
                    SwitchPreference(
                        title = stringResource(R.string.follow_system),
                        checked = isFollowSystem,
                        onCheckedChange = { checked ->
                            val newMode = if (checked) {
                                AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                            } else {
                                if (systemDark) {
                                    AppCompatDelegate.MODE_NIGHT_YES
                                } else {
                                    AppCompatDelegate.MODE_NIGHT_NO
                                }
                            }
                            if (ShizukuSettings.getNightMode() != newMode) {
                                ShizukuSettings.getPreferences()
                                    .edit()
                                    .putInt(KEY_NIGHT_MODE, newMode)
                                    .apply()
                                nightMode = newMode
                            }
                        },
                    )
                    DynamicColorPreference()
                }
            }

            item(key = "startup") {
                SettingsGroup(title = stringResource(R.string.settings_startup)) {
                    StartOnBootPreference()
                }
            }

            item(key = "language") {
                val contributors = remember {
                    htmlToPlainText(context.getString(R.string.translation_contributors))
                }
                SettingsGroup(title = stringResource(R.string.settings_language)) {
                    LanguagePreference(activity = activity, backdrop = backdrop)
                    if (contributors.isNotBlank()) {
                        BasicComponent(
                            title = stringResource(R.string.settings_translation_contributors),
                            summary = contributors,
                        )
                    }
                    ArrowPreference(
                        title = stringResource(R.string.settings_translation),
                        summary = context.getString(
                            R.string.settings_translation_summary,
                            context.getString(R.string.app_name),
                        ),
                        onClick = {
                            CustomTabsHelper.launchUrlOrCopy(
                                context,
                                context.getString(R.string.translation_url),
                            )
                        },
                    )
                }
            }

            item(key = "about") {
                SettingsGroup {
                    ArrowPreference(
                        title = stringResource(R.string.action_about),
                        onClick = { showAbout = true },
                    )
                }
            }
        }

        AboutDialog(show = showAbout, backdrop = backdrop, onDismiss = { showAbout = false })
    }
}

@Composable
private fun StartOnBootPreference() {
    val context = LocalContext.current
    val componentName = remember {
        ComponentName(context.packageName, BootCompleteReceiver::class.java.name)
    }
    var enabled by remember {
        mutableStateOf(context.packageManager.isComponentEnabled(componentName))
    }

    SwitchPreference(
        title = stringResource(R.string.settings_start_on_boot),
        summary = stringResource(R.string.settings_start_on_boot_summary),
        checked = enabled,
        onCheckedChange = { value ->
            context.packageManager.setComponentEnabled(componentName, value)
            enabled = context.packageManager.isComponentEnabled(componentName)
        },
    )
}

/**
 * Monet: build the whole palette from the system wallpaper. miuix resolves the colors, the switch
 * only stores the preference and lets [moe.shizuku.manager.ui.ShizukuTheme] fade to the new palette.
 */
@Composable
private fun DynamicColorPreference() {
    var enabled by remember { mutableStateOf(ShizukuSettings.isUsingSystemColor()) }

    SwitchPreference(
        title = stringResource(R.string.settings_dynamic_color),
        checked = enabled,
        onCheckedChange = { value ->
            ShizukuSettings.setUsingSystemColor(value)
            enabled = ShizukuSettings.isUsingSystemColor()
        },
    )
}

@Composable
private fun LanguagePreference(activity: SettingsActivity, backdrop: Backdrop) {
    val context = LocalContext.current
    val tags = ShizukuLocales.LOCALES
    val displayTags = ShizukuLocales.DISPLAY_LOCALES
    val currentLocale = remember { ShizukuSettings.getLocale() }
    val stored = remember {
        ShizukuSettings.getPreferences().getString(KEY_LANGUAGE, null)
    }

    val items = remember(currentLocale) {
        displayTags.mapIndexed { index, tag ->
            if (index == 0) {
                context.getString(R.string.follow_system)
            } else {
                Locale.forLanguageTag(tag).getDisplayName(currentLocale)
            }
        }
    }
    val selectedIndex = remember(stored) {
        val index = tags.indexOf(stored ?: "SYSTEM")
        if (index < 0) 0 else index
    }

    GlassDropdownPreference(
        items = items,
        selectedIndex = selectedIndex,
        title = stringResource(R.string.settings_language),
        backdrop = backdrop,
        onSelectedIndexChange = { index ->
            val tag = tags.getOrNull(index) ?: "SYSTEM"
            ShizukuSettings.getPreferences()
                .edit()
                .putString(KEY_LANGUAGE, tag)
                .apply()
            val locale = if (TextUtils.equals("SYSTEM", tag)) {
                LocaleDelegate.systemLocale
            } else {
                Locale.forLanguageTag(tag)
            }
            LocaleDelegate.defaultLocale = locale
            activity.recreate()
        },
    )
}

@Composable
private fun AboutDialog(show: Boolean, backdrop: Backdrop, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var icon by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    LaunchedEffect(show) {
        if (show && icon == null) {
            icon = withContext(AppIconCache.dispatcher()) {
                runCatching {
                    AppIconCache.getOrLoadBitmap(
                        context,
                        context.applicationInfo,
                        Process.myUid() / 100000,
                        context.resources.getDimensionPixelOffset(R.dimen.default_app_icon_size),
                    )?.asImageBitmap()
                }.getOrNull()
            }
        }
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
            val loadedIcon = icon
            if (loadedIcon != null) {
                Image(
                    bitmap = loadedIcon,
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
                        "<b><a href=\"https://github.com/misaka10902/Shizuku-Miuix\">GitHub</a></b>",
                    ),
                ),
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceContainerVariant,
            )
            Text(
                text = htmlText(
                    context.getString(
                        R.string.about_reference,
                        "https://github.com/HSSkyBoy/Shizuku",
                    ),
                ),
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceContainerVariant,
            )
            HapticGlassDialogButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(android.R.string.ok),
                    style = MiuixTheme.textStyles.button,
                )
            }
        }
    }
}
