package com.github.loopmanuel.liquideye

import com.intellij.codeInsight.completion.CompletionParameters
import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.ide.BrowserUtil
import com.intellij.ide.trustedProjects.TrustedProjects
import com.intellij.notification.NotificationAction
import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.options.ShowSettingsUtil
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.Key
import com.intellij.openapi.util.SystemInfo
import com.intellij.openapi.util.text.StringUtil
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.platform.lsp.api.LspIntegrationProvider
import com.intellij.platform.lsp.api.ProjectWideLspClientDescriptor
import com.intellij.platform.lsp.api.customization.LspCompletionCustomizer
import com.intellij.platform.lsp.api.customization.LspCompletionSupport
import com.intellij.platform.lsp.api.customization.LspCustomization
import com.intellij.platform.lsp.api.customization.LspOnTypeFormattingCustomizer
import com.intellij.platform.lsp.api.customization.LspOnTypeFormattingSupport
import com.intellij.util.EnvironmentUtil
import java.io.File
import java.nio.file.Path

private val THEME_JSON_DIRS = setOf("config", "locales", "sections", "templates")
internal val CLI_NOTIFIED = Key.create<Boolean>("liquid.eye.cliNotified")
private const val CLI_INSTALL_GUIDE = "https://shopify.dev/docs/api/shopify-cli"

/**
 * First executable named [name] on [path]. The default is the IDE's PATH, which on macOS is the login shell's PATH,
 * so Dock-launched IDEs still see Homebrew/nvm. On Windows `.cmd`/`.exe` are tried.
 * (The platform's PathEnvironmentVariableUtil lookups are deprecated in 2026.3.)
 */
fun findOnPath(name: String, path: String? = EnvironmentUtil.getValue("PATH"), windows: Boolean = SystemInfo.isWindows): String? {
    val names = if (windows) listOf("$name.cmd", "$name.exe") else listOf(name)
    return path.orEmpty().split(File.pathSeparatorChar).filter { it.isNotBlank() }
        .firstNotNullOfOrNull { dir -> names.map { File(dir, it) }.firstOrNull { it.isFile && it.canExecute() } }
        ?.path
}

/**
 * The Shopify CLI to run: the path from Settings (null if it doesn't exist; no silent fallback), else the project's
 * own `node_modules/.bin/shopify` (trusted projects only: an untrusted repo could plant one), else PATH.
 */
fun resolveShopifyCli(configured: String?, projectDir: String?, trusted: Boolean, path: String?, windows: Boolean): String? {
    if (!configured.isNullOrBlank()) return configured.takeIf { File(it).isFile }
    if (trusted && projectDir != null) {
        val local = File(projectDir, "node_modules/.bin/" + if (windows) "shopify.cmd" else "shopify")
        if (local.isFile) return local.path
    }
    return findOnPath("shopify", path, windows)
}

fun shopifyCliFor(project: Project): String? = resolveShopifyCli(
    LiquidSettings.getInstance().state.shopifyCliPath,
    project.basePath,
    TrustedProjects.isProjectTrusted(project),
    EnvironmentUtil.getValue("PATH"),
    SystemInfo.isWindows,
)

/** `.liquid` files, plus theme JSON under config/locales/sections/templates (same scope as Shopify's VS Code client). */
fun isThemeFile(file: VirtualFile): Boolean {
    if (file.extension == "liquid") return true
    if (file.extension != "json") return false
    val dir = generateSequence(file.parent) { it.parent }.take(2).firstOrNull { it.name in THEME_JSON_DIRS } ?: return false
    return dir.parent?.findFileByRelativePath("layout/theme.liquid") != null
}

class LiquidLspProvider : LspIntegrationProvider {
    override fun fileOpened(project: Project, file: VirtualFile, clientStarter: LspIntegrationProvider.LspClientStarter) {
        if (!isThemeFile(file)) return
        val cli = shopifyCliFor(project) ?: return notifyMissingCli(project)
        clientStarter.ensureClientStarted(LiquidLspDescriptor(project, cli))
    }

    private fun notifyMissingCli(project: Project) {
        if (project.getUserData(CLI_NOTIFIED) == true) return
        project.putUserData(CLI_NOTIFIED, true)
        val configured = LiquidSettings.getInstance().state.shopifyCliPath
        val content = if (configured.isNullOrBlank()) {
            "Liquid completions, hovers and Theme Check need the Shopify CLI. " +
                "Install it with <code>npm install -g @shopify/cli@latest</code> and restart the IDE, or set its path."
        } else {
            "The Shopify CLI path set in Settings doesn't exist: <code>${StringUtil.escapeXmlEntities(configured)}</code>"
        }
        NotificationGroupManager.getInstance().getNotificationGroup("Liquid")
            .createNotification("Shopify CLI not found", content, NotificationType.WARNING)
            .addAction(NotificationAction.createSimpleExpiring("Configure…") {
                ShowSettingsUtil.getInstance().showSettingsDialog(project, LiquidConfigurable::class.java)
            })
            .addAction(NotificationAction.createSimple("Installation guide") { BrowserUtil.browse(CLI_INSTALL_GUIDE) })
            .notify(project)
    }
}

/** Runs Shopify's theme language server (`shopify theme language-server`, stdio). */
class LiquidLspDescriptor(project: Project, private val cli: String) : ProjectWideLspClientDescriptor(project, "Shopify Liquid") {
    override fun isSupportedFile(file: VirtualFile) = isThemeFile(file)

    override fun createCommandLine() = GeneralCommandLine(cli, "theme", "language-server")
        .withWorkingDirectory(project.basePath?.let(Path::of))
        // Windows: stop shopify.cmd from resolving `node` against the project folder (cmd.exe searches CWD first).
        .withEnvironment("NoDefaultCurrentDirectoryInExePath", "1")

    override fun getLanguageId(file: VirtualFile) = if (file.extension == "liquid") "liquid" else "json"

    override val lspCustomization = object : LspCustomization() {
        // Auto-closes {{ }}, {% %} and HTML tags as you type, like Shopify's VS Code extension.
        override val onTypeFormattingCustomizer: LspOnTypeFormattingCustomizer = LspOnTypeFormattingSupport()

        override val completionCustomizer: LspCompletionCustomizer = object : LspCompletionSupport() {
            // WebStorm's own HTML/CSS/JS completion is richer in the template-data layer; don't duplicate it.
            override fun shouldRunCodeCompletion(parameters: CompletionParameters): Boolean {
                val viewProvider = parameters.originalFile.viewProvider as? LiquidFileViewProvider ?: return true
                val position = parameters.position
                return position.language !== viewProvider.templateDataLanguage &&
                    position.node.elementType !== LiquidTokens.TEMPLATE_TEXT
            }
        }
    }
}
