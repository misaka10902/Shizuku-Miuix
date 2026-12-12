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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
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
    val sceneBackdrop = rememberLayerBackdrop()
    val backdrop = rememberLayerBackdrop(backgroundColor = scheme.surface)
    val scrollBehavior = MiuixScrollBehavior()
    var barHeight by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val state = scrollBehavior.state
    val topPadding = with(density) { barHeight.toDp() }
    // The list follows the collapsing bar without being recomposed: `heightOffset` is read in the
    // layout phase, and the content is both placed higher *and* measured taller by the same amount,
    // so its bottom edge stays on the bottom of the window instead of leaving a hole behind.
    val followBar = Modifier.layout { measurable, constraints ->
        val shift = state.heightOffset.roundToInt().coerceAtMost(0)
        val room = constraints.maxHeight
        val placeable = if (shift != 0 && room != Constraints.Infinity) {
            measurable.measure(constraints.copy(maxHeight = room - shift))
        } else {
            measurable.measure(constraints)
        }
        val height = if (room == Constraints.Infinity) placeable.height else room
        layout(placeable.width, height) { placeable.place(0, shift) }
    }

    Scaffold(
        containerColor = scheme.surface,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(sceneBackdrop)
                    .background(scheme.surface),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(backdrop)
                    .then(followBar),
            ) {
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalSceneBackdrop provides sceneBackdrop,
                ) {
                    content(sceneBackdrop, topPadding, scrollBehavior, backdrop)
                }
            }
            GlassTopAppBar(
                title = title,
                largeTitle = largeTitle,
                backdrop = backdrop,
                progressiveBlur = true,
                scrollBehavior = scrollBehavior,
                navigationIcon = navigationIcon,
                actions = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(TopBarIconDefaults.Spacing),
                        content = actions,
                    )
                },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .onSizeChanged { barHeight = maxOf(barHeight, it.height) },
            )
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
 * Callers put `Modifier.padding(end = 6.dp)` on it, which is the gap KernelSU uses between the
 * icon and the text column.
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

/**
 * Gap between the icon and the text column of a list row. `BasicComponent` already inserts 8.dp
 * after its start slot; KernelSU adds another 6.dp through the icon's own padding, so the rows
 * that are laid out by hand use the same 14.dp to stay aligned with the preference rows.
 */
private val IconTextGap: Dp = 14.dp

/** Title line of a list row: `BasicComponent` uses headline1 with a medium weight. */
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

/**
 * Title plus its supporting text in one list row, mirroring `BasicComponent`: the icon sits in
 * the start slot, both texts share the same left edge, and the summary follows the title with
 * only a hair of separation.
 */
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
