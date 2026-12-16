package moe.shizuku.manager.ui

import android.app.Dialog
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentManager
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassDialogDefaults
import top.yukonga.miuix.kmp.glass.glassDialogSurface
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.layout.DialogMotion
import top.yukonga.miuix.kmp.material.GlassMaterials
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * [DialogFragment] that renders a miuix glass dialog through Compose.
 *
 * The host keeps a [visible] flag instead of closing the window directly: every exit path (button,
 * outside tap, back key) funnels through [dismissDialog], which flips the flag so [GlassDialog] can
 * play its own exit transition, and the fragment only goes away once that transition reports back
 * through `onDismissFinished`.
 */
abstract class MiuixDialogFragment : DialogFragment() {

    open val dismissOnOutsideTouch: Boolean get() = true

    /** Title rendered by [GlassDialog] itself, same as the About dialog. */
    open val dialogTitle: String? get() = null

    /** Drives [GlassDialog]'s enter/exit animation; the fragment is dismissed once it finishes. */
    private var visible by mutableStateOf(true)

    @Composable
    protected abstract fun Content()

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        return Dialog(requireContext(), android.R.style.Theme_DeviceDefault_NoActionBar).apply {
            // Everything closes through [dismissDialog] so the exit animation can play.
            setCancelable(false)
            setCanceledOnTouchOutside(false)
            setOnKeyListener { _, keyCode, event ->
                if (keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
                    dismissDialog()
                    true
                } else {
                    false
                }
            }
            window?.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
            window?.setDimAmount(0f)
            window?.enableBlurBehind()
            window?.setLayout(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View = ComposeView(requireContext())

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        (view as ComposeView).setContent {
            ShizukuTheme {
                MiuixGlassDialog(
                    onDismissRequest = { if (dismissOnOutsideTouch) dismissDialog() },
                    show = visible,
                    title = dialogTitle,
                    onDismissFinished = {
                        if (!visible && !isRemoving) dismissAllowingStateLoss()
                    },
                ) {
                    Content()
                }
            }
        }
    }

    protected fun dismissDialog() {
        if (!visible) return
        visible = false
        // Safety net: never leave an invisible dialog on screen if the animation callback is lost.
        view?.postDelayed({
            if (isAdded && !isRemoving) dismissAllowingStateLoss()
        }, 900)
    }

    fun show(fragmentManager: FragmentManager) {
        if (fragmentManager.isStateSaved) return
        show(fragmentManager, javaClass.simpleName)
    }
}

/**
 * Hosts the official miuix [OverlayDialog] with glass surface. The enter/exit transition is
 * driven by [show] and reports completion through `onDismissFinished`.
 *
 * [backdrop] stays optional. A window that owns the whole screen (a permission request, a
 * standalone dialog fragment) has no page layer behind it; passing a layer backdrop there would
 * capture the dialog's own drawing and sample itself. Those callers leave it `null` and let the
 * window blur supply the background.
 */
@Composable
fun MiuixGlassDialog(
    onDismissRequest: () -> Unit,
    show: Boolean = true,
    title: String? = null,
    summary: String? = null,
    backdrop: Backdrop? = null,
    onDismissFinished: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val isDark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    val dialogMaterial = remember(isDark) { GlassMaterials.dialogGlass(isDark).copy(blurRadius = 12.dp) }
    OverlayDialog(
        show = show,
        title = title,
        summary = summary,
        onDismissRequest = onDismissRequest,
        onDismissFinished = onDismissFinished,
        motion = DialogMotion.Default,
        surface = glassDialogSurface(
            backdrop = backdrop,
            material = dialogMaterial,
            stroke = GlassDialogDefaults.stroke(),
            containerColor = GlassDialogDefaults.containerColor(),
        ),
        content = content,
    )
}

/**
 * Glass dialog for dialogs that live inside a page instead of their own window. Callers keep it
 * composed and toggle [show]; the dialog animates itself in and out, so no `if (show)` wrapper is
 * allowed around it.
 */
@Composable
fun AnimatedGlassDialog(
    show: Boolean,
    onDismissRequest: () -> Unit,
    backdrop: Backdrop,
    title: String? = null,
    summary: String? = null,
    content: @Composable () -> Unit,
) {
    val isDark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    val dialogMaterial = remember(isDark) { GlassMaterials.dialogGlass(isDark).copy(blurRadius = 12.dp) }
    OverlayDialog(
        show = show,
        title = title,
        summary = summary,
        onDismissRequest = onDismissRequest,
        motion = DialogMotion.Default,
        surface = glassDialogSurface(
            backdrop = backdrop,
            material = dialogMaterial,
            stroke = GlassDialogDefaults.stroke(),
            containerColor = GlassDialogDefaults.containerColor(),
        ),
        content = content,
    )
}

/**
 * Asks the system to blur everything behind this window.
 *
 * A window that hosts nothing but a dialog has no page layer inside it for the glass panel to
 * sample, and attaching a layer backdrop there would record the dialog's own drawing and let the
 * panel sample itself. Cross-window blur gives those dialogs the same frosted background as the
 * in-page ones without any backdrop at all.
 */
fun Window.enableBlurBehind(radiusDp: Float = BlurBehindRadiusDp) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
    attributes = attributes.apply {
        blurBehindRadius = (radiusDp * context.resources.displayMetrics.density).toInt()
    }
}

private const val BlurBehindRadiusDp = 20f

@Composable
fun HapticGlassDialogButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    role: GlassDialogButtonRole? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val click = {
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        onClick()
    }
    if (role == null) {
        GlassDialogButton(
            onClick = click,
            modifier = modifier,
            enabled = enabled,
            content = content,
        )
    } else {
        GlassDialogButton(
            onClick = click,
            modifier = modifier,
            enabled = enabled,
            role = role,
            content = content,
        )
    }
}

@Composable
fun DialogPanel(
    onDismiss: (() -> Unit)?,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    val shape = remember { GlassShape(28.dp) }
    val scrimInteraction = remember { MutableInteractionSource() }
    val panelInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.4f))
            .clickable(
                interactionSource = scrimInteraction,
                indication = null,
                onClick = { onDismiss?.invoke() },
            )
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .glassPanel(
                    backdrop = null,
                    shape = shape,
                    fallback = Modifier
                        .clip(shape)
                        .background(scheme.surfaceContainer),
                )
                .clickable(
                    interactionSource = panelInteraction,
                    indication = null,
                    onClick = {},
                )
                .padding(24.dp),
            content = content,
        )
    }
}
