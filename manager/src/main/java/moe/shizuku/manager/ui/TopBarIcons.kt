package moe.shizuku.manager.ui

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Top bar icon metrics, following Megurine's `TopBarIcons.kt`.
 *
 * Icons are rendered from the variable symbol font with a lighter weight and a larger box than the
 * miuix default, and actions are spaced by [Spacing].
 */
object TopBarIconDefaults {
    val Size: Dp = 28.dp
    const val Weight: Float = 300f
    val Spacing: Dp = 8.dp
}

fun VariableSymbol.toTopBarVector(): ImageVector = toImageVector(TopBarIconDefaults.Weight)

@Composable
fun TopBarIcon(
    symbol: VariableSymbol,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = MiuixTheme.colorScheme.onSurface,
) {
    Icon(
        imageVector = symbol.toTopBarVector(),
        contentDescription = contentDescription,
        modifier = modifier.size(TopBarIconDefaults.Size),
        tint = tint,
    )
}

@Composable
fun TopBarGlassAction(
    symbol: VariableSymbol,
    description: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    GlassIconButton(
        onClick = { if (enabled) onClick() },
        modifier = modifier,
    ) {
        TopBarIcon(
            symbol = symbol,
            contentDescription = description,
            tint = if (enabled) {
                MiuixTheme.colorScheme.onSurface
            } else {
                MiuixTheme.colorScheme.disabledOnSecondary
            },
        )
    }
}
