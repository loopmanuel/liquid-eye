package com.github.loopmanuel.liquideye

import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.execution.process.CapturingProcessHandler
import com.intellij.formatting.service.AsyncDocumentFormattingService
import com.intellij.formatting.service.AsyncFormattingRequest
import com.intellij.formatting.service.FormattingService
import com.intellij.ide.trustedProjects.TrustedProjects
import com.intellij.javascript.nodejs.interpreter.NodeJsInterpreterManager
import com.intellij.javascript.nodejs.interpreter.local.NodeJsLocalInterpreter
import com.intellij.psi.PsiFile
import java.io.File
import java.nio.charset.StandardCharsets.UTF_8

/** Reformat Code for `.liquid` files via the theme's own Prettier + @shopify/prettier-plugin-liquid. */
class LiquidFormatter : AsyncDocumentFormattingService() {
    override fun getFeatures(): Set<FormattingService.Feature> = emptySet()
    override fun canFormat(file: PsiFile) = file.viewProvider.baseLanguage === LiquidLanguage
    override fun getName() = "Prettier (Liquid)"
    override fun getNotificationGroupId() = "Liquid"

    override fun createFormattingTask(request: AsyncFormattingRequest): FormattingTask? {
        val file = request.ioFile ?: return null
        val project = request.context.project
        // Running the theme's own Prettier executes code from the repo: only in trusted projects.
        if (!TrustedProjects.isProjectTrusted(project)) {
            request.onError("Prettier not run", "Trust this project to format Liquid with its Prettier.")
            return null
        }
        val prettier = generateSequence(file.parentFile) { it.parentFile }
            .map { File(it, "node_modules/prettier/bin/prettier.cjs") }
            .firstOrNull { it.isFile }
        if (prettier == null) {
            request.onError("Prettier not found", "Run <code>npm i -D prettier @shopify/prettier-plugin-liquid</code> in the theme.")
            return null
        }
        // Absolute path: a bare "node" would be resolved against the file's folder first on Windows.
        val interpreter = NodeJsInterpreterManager.getInstance(project).interpreter
        val node = NodeJsLocalInterpreter.tryCast(interpreter)?.interpreterSystemDependentPath ?: findOnPath("node")
        if (node == null) {
            request.onError("Node.js not found", "Set a Node.js interpreter in Settings | Languages & Frameworks | Node.js.")
            return null
        }
        // Prettier resolves .prettierrc / .prettierignore from --stdin-filepath and the plugin from the theme's node_modules.
        val command = GeneralCommandLine(node, prettier.path, "--stdin-filepath", file.path, "--plugin", "@shopify/prettier-plugin-liquid")
            .withWorkingDirectory(file.parentFile.toPath())
            .withCharset(UTF_8)

        return object : FormattingTask {
            @Volatile private var handler: CapturingProcessHandler? = null

            override fun run() {
                val process = CapturingProcessHandler(command).also { handler = it }
                process.processInput.writer(UTF_8).use { it.write(request.documentText) }
                val output = process.runProcess(30_000)
                when {
                    output.isCancelled -> Unit
                    output.exitCode == 0 -> request.onTextReady(output.stdout)
                    else -> request.onError("Prettier failed", output.stderr.ifBlank { output.stdout })
                }
            }

            override fun cancel(): Boolean {
                handler?.destroyProcess()
                return true
            }
        }
    }
}
