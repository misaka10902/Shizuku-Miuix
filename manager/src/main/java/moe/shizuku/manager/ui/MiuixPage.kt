package moe.shizuku.manager.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonColors
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.symbol.Symbol
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.theme.MiuixTheme

val PageHorizontalPadding: Dp = 12.dp

val CardSpacing: Dp = 12.dp

val LocalSceneBackdrop = androidx.compose.runtime.staticCompositionLocalOf<Backdrop?> { null }

@Composable
fun bottomBarInset(): Dp =
    WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

@Composable
fun htmlText(html: String): AnnotatedString = remember(html) {
    val annotated = AnnotatedString.fromHtml(html)
    val end = annotated.text.indexOfLast { !it.isWhitespace() } + 1
    if (end == annotated.text.length) annotated else annotated.subSequence(0, end)
}

fun htmlToPlainText(html: String): String = AnnotatedString.fromHtml(html).toString()

@Composable
fun MiuixPage(
    title: String,
    largeTitle: String = title,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable (
        scene: Backdrop,
        topPadding: Dp,
        scrollBehavior: ScrollBehavior,
        backdrop: Backdrop,
    ) -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    val sceneBackdrop = rememberLayerBackdrop(backgroundColor = scheme.surface)
    val backdrop = rememberLayerBackdrop(backgroundColor = scheme.surface)
    val scrollBehavior = MiuixScrollBehavior()
    var barHeightPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current

    // 有效 top padding 跟着 scrollBehavior.state.heightOffset 实时变化
    // heightOffset 从 0（完全展开）变到 -barHeightPx（完全折叠）
    // → 列表 padding 和标题折叠天然同频
    val effectiveTopPadding by remember {
        derivedStateOf {
            val rawHeight = barHeightPx.toFloat() + scrollBehavior.state.heightOffset
            val clamped = rawHeight.coerceAtLeast(0f)
            with(density) { clamped.toDp() }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.systemBarsIgnoringVisibility,
        containerColor = scheme.surface,
        topBar = {
            GlassTopBarBandHost(
                backdrop = backdrop,
                advanced = true,
                strength = rememberGlassTopBarBandStrength(
                    scrollBehavior = scrollBehavior,
                    expandable = true,
                ),
            ) {
                GlassTopAppBar(
                    title = title,
                    largeTitle = largeTitle,
                    expandable = true,
                    defaultWindowInsetsPadding = false,
                    backdrop = backdrop,
                    progressiveBlur = false,
                    bandBrush = GlassTopBarBandDefaults.TransparentBrush,
                    bandOverhang = 0.dp,
                    scrollBehavior = scrollBehavior,
                    navigationIcon = navigationIcon,
                    actions = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(TopBarIconDefaults.Spacing),
                            content = actions,
                        )
                    },
                    modifier = Modifier.onSizeChanged {
                        barHeightPx = maxOf(barHeightPx, it.height)
                    },
                )
            }
        },
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(backdrop)
                    .background(scheme.surface),
            ) {
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalSceneBackdrop provides sceneBackdrop,
                ) {
                    content(sceneBackdrop, effectiveTopPadding, scrollBehavior, backdrop)
                }
            }
        }
    }
}

@Composable
fun PageListPadding(topPadding: Dp): PaddingValues = PaddingValues(
    start = PageHorizontalPadding,
    end = PageHorizontalPadding,
    top = topPadding + CardSpacing,
    bottom = bottomBarInset() + CardSpacing,
)

/**
 * Icon slot of a list row, matching `BasicComponent`: a 24.dp glyph painted with `onBackground`.
 */
@Composable
fun CardIcon(
    symbol: VariableSymbol,
    tint: Color = MiuixTheme.colorScheme.onBackground,
    modifier: Modifier = Modifier,
) {
    Symbol(
        symbol = symbol,
        contentDescription = null,
        modifier = modifier.size(24.dp),
        tint = tint,
    )
}

private val IconTextGap: Dp = 14.dp

@Composable
fun CardTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        fontSize = MiuixTheme.textStyles.headline1.fontSize,
        fontWeight = FontWeight.Medium,
        color = MiuixTheme.colorScheme.onSurfaceContainer,
        modifier = modifier,
    )
}

@Composable
fun CardHeader(
    symbol: VariableSymbol,
    title: String,
    tint: Color = MiuixTheme.colorScheme.onBackground,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CardIcon(symbol = symbol, tint = tint, modifier = Modifier.padding(end = IconTextGap))
        CardTitle(text = title, modifier = Modifier.weight(1f))
    }
}

@Composable
fun CardHeaderBlock(
    symbol: VariableSymbol,
    title: String,
    body: AnnotatedString,
    tint: Color = MiuixTheme.colorScheme.onBackground,
    bodyColor: Color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        CardIcon(symbol = symbol, tint = tint, modifier = Modifier.padding(end = IconTextGap))
        Column(modifier = Modifier.weight(1f)) {
            CardTitle(text = title)
            Spacer(Modifier.height(2.dp))
            Text(
                text = body,
                style = MiuixTheme.textStyles.body2,
                color = bodyColor,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
fun CardSummary(text: String, color: Color = MiuixTheme.colorScheme.onSurfaceVariantSummary) {
    Text(
        text = text,
        style = MiuixTheme.textStyles.body2,
        color = color,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
fun SettingsCard(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    containerColor: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        cornerRadius = 20.dp,
        modifier = modifier.fillMaxWidth(),
        insideMargin = PaddingValues(0.dp),
        colors = if (containerColor != null) {
            CardDefaults.defaultColors(color = containerColor)
        } else {
            CardDefaults.defaultColors()
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (onClick != null) {
                        Modifier.clickable(enabled = enabled, onClick = onClick)
                    } else {
                        Modifier
                    },
                )
                .padding(contentPadding),
            content = content,
        )
    }
}

@Composable
fun CardActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
) {
    Button(
        onClick = onClick,
        colors = colors,
        modifier = modifier.fillMaxWidth(),
    ) {
        Text(text = text, style = MiuixTheme.textStyles.button)
    }
}

@Composable
fun SettingsGroup(title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        if (!title.isNullOrEmpty()) {
            SmallTitle(
                text = title,
                modifier = Modifier.offset(x = (-12).dp),
            )
        }
        SettingsCard(contentPadding = PaddingValues(0.dp)) {
            content()
        }
    }
}

fun Modifier.pageScroll(scrollBehavior: ScrollBehavior): Modifier =
    nestedScroll(scrollBehavior.nestedScrollConnection)
