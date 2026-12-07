package com.github.loopmanuel.liquideye

import com.intellij.ide.highlighter.HtmlFileHighlighter
import com.intellij.lang.html.HTMLLanguage
import com.intellij.lexer.HtmlLexer
import com.intellij.lexer.LayeredLexer
import com.intellij.lexer.Lexer
import com.intellij.openapi.editor.DefaultLanguageHighlighterColors as C
import com.intellij.openapi.editor.colors.EditorColorsScheme
import com.intellij.openapi.editor.colors.TextAttributesKey
import com.intellij.openapi.editor.ex.util.LayerDescriptor
import com.intellij.openapi.editor.ex.util.LayeredLexerEditorHighlighter
import com.intellij.openapi.editor.highlighter.EditorHighlighter
import com.intellij.openapi.fileTypes.EditorHighlighterProvider
import com.intellij.openapi.fileTypes.FileType
import com.intellij.openapi.fileTypes.SyntaxHighlighterBase
import com.intellij.openapi.fileTypes.SyntaxHighlighterFactory
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.templateLanguages.TemplateDataHighlighterWrapper
import com.intellij.psi.tree.IElementType
import com.github.loopmanuel.liquideye.LiquidTokens as T

private val COLORS: Map<IElementType, TextAttributesKey> = mapOf(
    T.OPEN to C.BRACES,
    T.CLOSE to C.BRACES,
    T.TAG_NAME to C.KEYWORD,
    T.KEYWORD to C.KEYWORD,
    T.LITERAL to C.KEYWORD,
    T.FILTER_NAME to C.FUNCTION_CALL,
    T.PROPERTY to C.INSTANCE_FIELD,
    T.IDENTIFIER to C.IDENTIFIER,
    T.STRING to C.STRING,
    T.NUMBER to C.NUMBER,
    T.OPERATOR to C.OPERATION_SIGN,
    T.PUNCT to C.DOT,
    T.COMMENT to C.BLOCK_COMMENT,
)

/**
 * [htmlLayer] colors template text as HTML inside the lexer itself. Injected fragments (``liquid`…` `` literals)
 * need that; real files instead get their data language (HTML/CSS/JS) layered on by [LiquidEditorHighlighterProvider].
 */
class LiquidSyntaxHighlighter(private val htmlLayer: Boolean) : SyntaxHighlighterBase() {
    private val html by lazy { HtmlFileHighlighter() }

    override fun getHighlightingLexer(): Lexer =
        if (htmlLayer) LayeredLexer(LiquidLexer()).apply { registerLayer(HtmlLexer(true), T.TEMPLATE_TEXT) } else LiquidLexer()

    override fun getTokenHighlights(tokenType: IElementType): Array<out TextAttributesKey> =
        COLORS[tokenType]?.let { arrayOf(it) } ?: if (htmlLayer) html.getTokenHighlights(tokenType) else emptyArray()
}

class LiquidSyntaxHighlighterFactory : SyntaxHighlighterFactory() {
    override fun getSyntaxHighlighter(project: Project?, virtualFile: VirtualFile?) = LiquidSyntaxHighlighter(htmlLayer = true)
}

class LiquidEditorHighlighterProvider : EditorHighlighterProvider {
    override fun getEditorHighlighter(project: Project?, fileType: FileType, file: VirtualFile?, scheme: EditorColorsScheme): EditorHighlighter {
        val highlighter = LayeredLexerEditorHighlighter(LiquidSyntaxHighlighter(htmlLayer = false), scheme)
        val dataLanguage = file?.let(::dataLanguageFor) ?: HTMLLanguage.INSTANCE
        SyntaxHighlighterFactory.getSyntaxHighlighter(dataLanguage, project, file)?.let {
            highlighter.registerLayer(T.TEMPLATE_TEXT, LayerDescriptor(TemplateDataHighlighterWrapper(it), ""))
        }
        return highlighter
    }
}
