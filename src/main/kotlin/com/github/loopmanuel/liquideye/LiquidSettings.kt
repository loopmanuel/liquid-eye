package com.github.loopmanuel.liquideye

import com.intellij.openapi.components.BaseState
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.SimplePersistentStateComponent
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage
import com.intellij.openapi.components.service
import com.intellij.openapi.fileChooser.FileChooserDescriptorFactory
import com.intellij.openapi.options.BoundConfigurable
import com.intellij.openapi.project.ProjectManager
import com.intellij.openapi.ui.DialogPanel
import com.intellij.openapi.util.text.StringUtil
import com.intellij.platform.lsp.api.LspClientManager
import com.intellij.ui.dsl.builder.AlignX
import com.intellij.ui.dsl.builder.bindText
import com.intellij.ui.dsl.builder.panel

/** Application-level: the CLI path is a property of the machine, not the theme. */
@Service
@State(name = "LiquidEyeSettings", storages = [Storage("liquid-eye.xml")])
class LiquidSettings : SimplePersistentStateComponent<LiquidSettings.Options>(Options()) {
    class Options : BaseState() {
        var shopifyCliPath by string()
    }

    companion object {
        fun getInstance(): LiquidSettings = service()
    }
}

/** Settings | Languages & Frameworks | Shopify Liquid */
class LiquidConfigurable : BoundConfigurable("Shopify Liquid") {
    override fun createPanel(): DialogPanel {
        val options = LiquidSettings.getInstance().state
        val onPath = findOnPath("shopify")
        val detected = if (onPath != null) "Found on PATH: <code>${StringUtil.escapeXmlEntities(onPath)}</code>" else "Not found on PATH."
        return panel {
            row("Shopify CLI executable:") {
                textFieldWithBrowseButton(FileChooserDescriptorFactory.singleFile().withTitle("Shopify CLI Executable"))
                    .bindText({ options.shopifyCliPath.orEmpty() }, { options.shopifyCliPath = it.trim().ifEmpty { null } })
                    .align(AlignX.FILL)
                    .comment("Leave empty to auto-detect: the project's <code>node_modules/.bin</code> (trusted projects), then PATH. $detected")
            }
        }
    }

    override fun apply() {
        super.apply()
        for (project in ProjectManager.getInstance().openProjects) {
            project.putUserData(CLI_NOTIFIED, null) // allow a fresh "not found" if the new path is wrong too
            LspClientManager.getInstance(project).stopAndRestartClientsIfNeeded(LiquidLspProvider::class.java)
        }
    }
}
