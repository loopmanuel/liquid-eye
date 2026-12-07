package com.github.loopmanuel.liquideye

import com.intellij.lang.Language
import com.intellij.lang.LanguageParserDefinitions
import com.intellij.lang.html.HTMLLanguage
import com.intellij.openapi.fileTypes.FileTypeManager
import com.intellij.openapi.fileTypes.LanguageFileType
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.FileViewProviderFactory
import com.intellij.psi.MultiplePsiFilesPerDocumentFileViewProvider
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiManager
import com.intellij.psi.impl.source.PsiFileImpl
import com.intellij.psi.templateLanguages.TemplateLanguageFileViewProvider

/** `a.css.liquid` → CSS, `a.scss.liquid` → SCSS, `a.js.liquid` → JavaScript, anything else → HTML. */
fun dataLanguageFor(file: VirtualFile): Language {
    val inner = FileTypeManager.getInstance().getFileTypeByFileName(file.name.removeSuffix(".liquid"))
    return (inner as? LanguageFileType)?.language?.takeIf { it !== LiquidLanguage } ?: HTMLLanguage.INSTANCE
}

class LiquidFileViewProvider(
    manager: PsiManager,
    file: VirtualFile,
    eventSystemEnabled: Boolean,
    private val dataLanguage: Language,
) : MultiplePsiFilesPerDocumentFileViewProvider(manager, file, eventSystemEnabled), TemplateLanguageFileViewProvider {

    override fun getBaseLanguage() = LiquidLanguage
    override fun getTemplateDataLanguage() = dataLanguage
    override fun getLanguages(): Set<Language> = setOf(LiquidLanguage, dataLanguage)

    override fun cloneInner(fileCopy: VirtualFile) = LiquidFileViewProvider(manager, fileCopy, false, dataLanguage)

    override fun createFile(lang: Language): PsiFile? {
        val definition = LanguageParserDefinitions.INSTANCE.forLanguage(lang) ?: return null
        return when {
            lang === dataLanguage -> (definition.createFile(this) as PsiFileImpl).apply { setContentElementType(TEMPLATE_DATA) }
            lang === LiquidLanguage -> definition.createFile(this)
            else -> null
        }
    }
}

class LiquidFileViewProviderFactory : FileViewProviderFactory {
    override fun createFileViewProvider(file: VirtualFile, language: Language?, manager: PsiManager, eventSystemEnabled: Boolean) =
        LiquidFileViewProvider(manager, file, eventSystemEnabled, dataLanguageFor(file))
}
