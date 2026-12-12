package moe.shizuku.manager.shell

import android.net.Uri
import android.os.Bundle
import android.provider.DocumentsContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import moe.shizuku.manager.Helps
import moe.shizuku.manager.R
import moe.shizuku.manager.app.AppActivity
import moe.shizuku.manager.ui.CardActionButton
import moe.shizuku.manager.ui.CardSpacing
import moe.shizuku.manager.ui.MiuixPage
import moe.shizuku.manager.ui.PageListPadding
import moe.shizuku.manager.ui.SettingsCard
import moe.shizuku.manager.ui.ShizukuTheme
import moe.shizuku.manager.ui.TopBarGlassAction
import moe.shizuku.manager.ui.htmlText
import moe.shizuku.manager.ui.pageScroll
import moe.shizuku.manager.utils.CustomTabsHelper
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.theme.MiuixTheme

private const val SH_NAME = "rish"
private const val DEX_NAME = "rish_shizuku.dex"

class ShellTutorialActivity : AppActivity() {

    private val openDocumentsTree =
        registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree: Uri? ->
            if (tree == null) return@registerForActivityResult

            val cr = contentResolver
            val doc = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
            val child =
                DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))

            cr.query(
                child,
                arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null,
            )?.use {
                while (it.moveToNext()) {
                    val id = it.getString(0)
                    val name = it.getString(1)
                    if (name == SH_NAME || name == DEX_NAME) {
                        DocumentsContract.deleteDocument(cr, DocumentsContract.buildDocumentUriUsingTree(tree, id))
                    }
                }
            }

            fun writeToDocument(name: String) {
                DocumentsContract.createDocument(contentResolver, doc, "application/octet-stream", name)?.runCatching {
                    cr.openOutputStream(this)?.let { assets.open(name).copyTo(it) }
                }
            }

            writeToDocument(SH_NAME)
            writeToDocument(DEX_NAME)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        WindowCompat.setDecorFitsSystemWindows(window, false)

        setContentView(
            ComposeView(this).apply {
                setContent {
                    ShizukuTheme {
                        ShellTutorialScreen(
                            onBack = { finish() },
                            onExport = { openDocumentsTree.launch(null) },
                        )
                    }
                }
            },
        )
    }
}

@Composable
private fun ShellTutorialScreen(onBack: () -> Unit, onExport: () -> Unit) {
    val context = LocalContext.current
    val shName = mono(SH_NAME)
    val dexName = mono(DEX_NAME)

    MiuixPage(
        title = stringResource(R.string.home_terminal_page_title),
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
            item(key = "intro") {
                SettingsCard {
                    Section(
                        text = htmlText(context.getString(R.string.rish_description, shName)),
                        onClick = {
                            CustomTabsHelper.launchUrlOrCopy(context, Helps.RISH.get())
                        },
                    )
                }
            }
            item(key = "tutorial") {
                SettingsCard {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Section(
                            text = htmlText(
                                "① " + context.getString(R.string.terminal_tutorial_1, shName, dexName),
                            ),
                            extra = htmlText(context.getString(R.string.terminal_tutorial_1_description)),
                            actions = {
                                CardActionButton(
                                    text = stringResource(R.string.terminal_export_files),
                                    onClick = onExport,
                                    colors = ButtonDefaults.buttonColorsPrimary(),
                                )
                            },
                        )
                        SectionDivider()
                        Section(
                            text = htmlText(
                                "② " + context.getString(R.string.terminal_tutorial_2, shName),
                            ),
                            extra = htmlText(
                                context.getString(
                                    R.string.terminal_tutorial_2_description,
                                    "Termux",
                                    mono("PKG"),
                                    mono("com.termux"),
                                    mono("com.termux"),
                                ),
                            ),
                        )
                        SectionDivider()
                        Section(
                            text = htmlText(
                                "③ " + context.getString(R.string.terminal_tutorial_3, mono("sh $SH_NAME")),
                            ),
                            extra = htmlText(
                                context.getString(
                                    R.string.terminal_tutorial_3_description,
                                    SH_NAME,
                                    mono("PATH"),
                                ),
                            ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Section(
    text: AnnotatedString,
    extra: AnnotatedString? = null,
    onClick: (() -> Unit)? = null,
    actions: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        Text(
            text = text,
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        )
        if (extra != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = extra,
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (actions != null) {
            Spacer(Modifier.height(16.dp))
            actions()
        }
    }
}

@Composable
private fun SectionDivider() {
    Spacer(Modifier.height(12.dp))
    HorizontalDivider()
    Spacer(Modifier.height(12.dp))
}

private fun mono(text: String): String = "<font face=\"monospace\">$text</font>"
