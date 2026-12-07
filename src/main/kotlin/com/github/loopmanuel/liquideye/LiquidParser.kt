package com.github.loopmanuel.liquideye

import com.intellij.extapi.psi.ASTWrapperPsiElement
import com.intellij.lang.ASTNode
import com.intellij.lang.ParserDefinition
import com.intellij.lang.PsiParser
import com.intellij.openapi.project.Project
import com.intellij.psi.FileViewProvider
import com.intellij.psi.LiteralTextEscaper
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiLanguageInjectionHost
import com.intellij.psi.impl.source.tree.LeafElement
import com.intellij.psi.templateLanguages.TemplateDataElementType
import com.intellij.psi.tree.TokenSet
import com.github.loopmanuel.liquideye.LiquidTokens as T

/** File element type of the HTML/CSS/JS tree: template text kept, Liquid replaced by outer elements. */
val TEMPLATE_DATA = TemplateDataElementType("LIQUID_DATA", LiquidLanguage, T.TEMPLATE_TEXT, T.OUTER)

// ponytail: flat tree. Tag structure lives in Shopify's language server; add a real parser when we need folding/structure view.
class LiquidParserDefinition : ParserDefinition {
    override fun createLexer(project: Project?) = LiquidLexer()

    override fun createParser(project: Project?) = PsiParser { root, builder ->
        val file = builder.mark()
        while (!builder.eof()) {
            if (builder.tokenType in T.BODIES) {
                val body = builder.mark()
                builder.advanceLexer()
                body.done(T.RAW_BODY)
            } else {
                builder.advanceLexer()
            }
        }
        file.done(root)
        builder.treeBuilt
    }

    override fun getFileNodeType() = T.FILE
    override fun getCommentTokens(): TokenSet = TokenSet.create(T.COMMENT)
    override fun getStringLiteralElements(): TokenSet = TokenSet.create(T.STRING)
    override fun getWhitespaceTokens(): TokenSet = TokenSet.WHITE_SPACE
    override fun createElement(node: ASTNode): PsiElement =
        if (node.elementType == T.RAW_BODY) LiquidRawBody(node) else ASTWrapperPsiElement(node)

    override fun createFile(viewProvider: FileViewProvider) = LiquidFile(viewProvider)
}

/** Body of `{% schema %}` / `{% javascript %}` / `{% stylesheet %}`; JSON, JS or CSS is injected here. */
class LiquidRawBody(node: ASTNode) : ASTWrapperPsiElement(node), PsiLanguageInjectionHost {
    override fun isValidHost() = true

    override fun updateText(text: String): PsiLanguageInjectionHost {
        (node.firstChildNode as LeafElement).replaceWithText(text)
        return this
    }

    override fun createLiteralTextEscaper(): LiteralTextEscaper<LiquidRawBody> = LiteralTextEscaper.createSimple(this, false)
}
