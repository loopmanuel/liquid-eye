package com.github.loopmanuel.liquideye

import com.intellij.extapi.psi.PsiFileBase
import com.intellij.lang.Language
import com.intellij.openapi.fileTypes.LanguageFileType
import com.intellij.openapi.util.IconLoader
import com.intellij.psi.FileViewProvider
import com.intellij.psi.templateLanguages.TemplateLanguage
import com.intellij.psi.tree.IElementType
import com.intellij.psi.tree.IFileElementType
import com.intellij.psi.tree.OuterLanguageElementType
import com.intellij.psi.tree.TokenSet

object LiquidLanguage : Language("Liquid"), TemplateLanguage {
    private fun readResolve(): Any = LiquidLanguage
}

object LiquidFileType : LanguageFileType(LiquidLanguage) {
    private val ICON = IconLoader.getIcon("/icons/liquid.svg", LiquidFileType::class.java)

    override fun getName() = "Liquid"
    override fun getDescription() = "Shopify Liquid template"
    override fun getDefaultExtension() = "liquid"
    override fun getIcon() = ICON
}

class LiquidFile(viewProvider: FileViewProvider) : PsiFileBase(viewProvider, LiquidLanguage) {
    override fun getFileType() = LiquidFileType
}

class LiquidTokenType(debugName: String) : IElementType(debugName, LiquidLanguage)

object LiquidTokens {
    /** Everything outside `{{ }}` / `{% %}`: HTML, or CSS/SCSS/JS for `.css.liquid` etc. */
    @JvmField val TEMPLATE_TEXT = LiquidTokenType("TEMPLATE_TEXT")
    @JvmField val OUTER = OuterLanguageElementType("LIQUID_OUTER", LiquidLanguage)

    @JvmField val OPEN = LiquidTokenType("OPEN")     // {{ {{- {% {%-
    @JvmField val CLOSE = LiquidTokenType("CLOSE")   // }} -}} %} -%}
    @JvmField val TAG_NAME = LiquidTokenType("TAG_NAME")
    @JvmField val FILTER_NAME = LiquidTokenType("FILTER_NAME")
    @JvmField val KEYWORD = LiquidTokenType("KEYWORD")
    @JvmField val LITERAL = LiquidTokenType("LITERAL")
    @JvmField val IDENTIFIER = LiquidTokenType("IDENTIFIER")
    @JvmField val PROPERTY = LiquidTokenType("PROPERTY")
    @JvmField val STRING = LiquidTokenType("STRING")
    @JvmField val NUMBER = LiquidTokenType("NUMBER")
    @JvmField val OPERATOR = LiquidTokenType("OPERATOR")
    @JvmField val PUNCT = LiquidTokenType("PUNCT")
    @JvmField val COMMENT = LiquidTokenType("COMMENT")

    /** Raw bodies of `{% schema %}`, `{% javascript %}`, `{% stylesheet %}`: other languages get injected here. */
    @JvmField val SCHEMA_BODY = LiquidTokenType("SCHEMA_BODY")
    @JvmField val JS_BODY = LiquidTokenType("JS_BODY")
    @JvmField val CSS_BODY = LiquidTokenType("CSS_BODY")
    @JvmField val BODIES = TokenSet.create(SCHEMA_BODY, JS_BODY, CSS_BODY)

    @JvmField val RAW_BODY = IElementType("RAW_BODY", LiquidLanguage)
    @JvmField val FILE = IFileElementType(LiquidLanguage)
}
