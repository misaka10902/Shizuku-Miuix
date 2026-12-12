package moe.shizuku.manager.settings

import android.content.ComponentName
import android.text.TextUtils
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import moe.shizuku.manager.R
import moe.shizuku.manager.ShizukuSettings
import moe.shizuku.manager.ktx.isComponentEnabled
import moe.shizuku.manager.ktx.setComponentEnabled
import moe.shizuku.manager.receiver.BootCompleteReceiver
import moe.shizuku.manager.ui.CardSpacing
import moe.shizuku.manager.ui.MiuixPage
import moe.shizuku.manager.ui.PageListPadding
import moe.shizuku.manager.ui.SettingsGroup
import moe.shizuku.manager.ui.TopBarGlassAction
import moe.shizuku.manager.ui.htmlToPlainText
import moe.shizuku.manager.ui.pageScroll
import moe.shizuku.manager.utils.CustomTabsHelper
import rikka.material.app.LocaleDelegate
import rikka.shizuku.manager.ShizukuLocales
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import java.util.Locale
import moe.shizuku.manager.ShizukuSettings.LANGUAGE as KEY_LANGUAGE
import moe.shizuku.manager.ShizukuSettings.NIGHT_MODE as KEY_NIGHT_MODE

@Composable
fun SettingsScreen(activity: SettingsActivity, onBack: () -> Unit) {
    val context = LocalContext.current
    var nightMode by remember { mutableIntStateOf(ShizukuSettings.getNightMode()) }

    MiuixPage(
        title = stringResource(R.string.settings_title),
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

            item(key = "ui") {
                SettingsGroup(title = stringResource(R.string.settings_user_interface)) {
                    NightModePreference(
                        nightMode = nightMode,
                        backdrop = backdrop,
                        onNightModeChange = { value ->
                            // The palette is applied in composition, so nothing is recreated here:
                            // the switch itself cross-fades to the new palette.
                            ShizukuSettings.getPreferences()
                                .edit()
                                .putInt(KEY_NIGHT_MODE, value)
                                .apply()
                            nightMode = value
                        },
                    )
                    DynamicColorPreference()
                }
            }
        }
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
        summary = stringResource(R.string.settings_dynamic_color_summary),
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
private fun NightModePreference(
    nightMode: Int,
    backdrop: Backdrop,
    onNightModeChange: (Int) -> Unit,
) {
    val context = LocalContext.current
    val entries = stringArrayResource(R.array.night_mode)
    val values = remember {
        val array = context.resources.obtainTypedArray(R.array.night_mode_value)
        val result = IntArray(array.length()) { array.getInt(it, AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM) }
        array.recycle()
        result
    }
    val selectedIndex = values.indexOf(nightMode).let { if (it < 0) values.lastIndex else it }

    GlassDropdownPreference(
        items = entries.toList(),
        selectedIndex = selectedIndex,
        title = stringResource(R.string.dark_theme),
        backdrop = backdrop,
        onSelectedIndexChange = { index ->
            val value = values.getOrNull(index) ?: nightMode
            if (ShizukuSettings.getNightMode() != value) {
                onNightModeChange(value)
            }
        },
    )
}
