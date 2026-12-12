package moe.shizuku.manager.ui

import android.app.Activity
import android.os.Bundle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.FragmentManager
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.theme.MiuixTheme

class MessageDialogFragment : MiuixDialogFragment() {

    private var titleArg: CharSequence? = null
    private var dialogMessage: CharSequence? = null

    override val dialogTitle: String?
        get() = titleArg?.takeIf { it.isNotEmpty() }?.toString()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        titleArg = requireArguments().getCharSequence(ARG_TITLE)
        dialogMessage = requireArguments().getCharSequence(ARG_MESSAGE)
    }

    @Composable
    override fun Content() {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = htmlText(dialogMessage?.toString().orEmpty()),
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceContainerVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            GlassDialogButton(
                onClick = { dismissDialog() },
                modifier = Modifier.fillMaxWidth(),
                role = GlassDialogButtonRole.Primary,
            ) {
                Text(
                    text = stringResource(android.R.string.ok),
                    style = MiuixTheme.textStyles.button,
                )
            }
        }
    }

    companion object {

        private const val ARG_TITLE = "title"
        private const val ARG_MESSAGE = "message"

        @JvmStatic
        fun show(activity: Activity?, title: CharSequence?, message: CharSequence?): Boolean {
            if (activity !is FragmentActivity || activity.isFinishing || activity.isDestroyed) {
                return false
            }
            val fragmentManager: FragmentManager = activity.supportFragmentManager
            if (fragmentManager.isStateSaved) {
                return false
            }
            MessageDialogFragment().apply {
                arguments = Bundle().apply {
                    putCharSequence(ARG_TITLE, title)
                    putCharSequence(ARG_MESSAGE, message)
                }
            }.show(fragmentManager)
            return true
        }
    }
}
