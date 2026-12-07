package com.github.loopmanuel.liquideye

import com.intellij.lexer.LexerBase
import com.intellij.psi.TokenType
import com.intellij.psi.tree.IElementType
import com.github.loopmanuel.liquideye.LiquidTokens as T

/**
 * Hand-written Liquid lexer. The range is tokenized eagerly in [start].
 * State 0 marks tokens the IDE may restart lexing from (top-level text, tag openers, whole comments);
 * everything inside a tag or a raw body reports state 1.
 */
class LiquidLexer : LexerBase() {
    private class Tok(val type: IElementType, val start: Int, val end: Int, val state: Int)

    private var buf: CharSequence = ""
    private var end = 0
    private var toks: List<Tok> = emptyList()
    private var i = 0

    override fun start(buffer: CharSequence, startOffset: Int, endOffset: Int, initialState: Int) {
        buf = buffer
        end = endOffset
        toks = Scanner(buffer, endOffset).run(startOffset)
        i = 0
    }

    override fun getState() = toks.getOrNull(i)?.state ?: 0
    override fun getTokenType() = toks.getOrNull(i)?.type
    override fun getTokenStart() = toks.getOrNull(i)?.start ?: end
    override fun getTokenEnd() = toks.getOrNull(i)?.end ?: end
    override fun advance() { i++ }
    override fun getBufferSequence() = buf
    override fun getBufferEnd() = end

    private class Scanner(val s: CharSequence, val end: Int) {
        val out = ArrayList<Tok>()
        var p = 0

        fun run(from: Int): List<Tok> {
            p = from
            while (p < end) {
                emit(T.TEMPLATE_TEXT, nextOpen(p), 0)
                if (p < end) tag()
            }
            return out
        }

        fun at(k: Int) = if (k < end) s[k] else '\u0000'

        fun emit(type: IElementType, to: Int, state: Int = 1) {
            if (to > p) {
                out += Tok(type, p, to, state)
                p = to
            }
        }

        fun nextOpen(from: Int): Int {
            var k = from
            while (k + 1 < end) {
                if (s[k] == '{' && (s[k + 1] == '{' || s[k + 1] == '%')) return k
                k++
            }
            return end
        }

        /** Start offset of `{% name %}` (any trim markers) at or after [from], or null. */
        fun findTag(name: String, from: Int): IntRange? =
            endTagRegex.getOrPut(name) { Regex("""\{%-?\s*$name\s*-?%}""") }
                .find(s, from)?.range?.takeIf { it.last < end }

        fun peekTagName(from: Int): String {
            var k = from
            if (at(k) == '-') k++
            while (at(k).isWhitespace()) k++
            val st = k
            while (at(k).isLetter() || at(k) == '_') k++
            return s.subSequence(st, k).toString()
        }

        fun tag() {
            val output = at(p + 1) == '{'
            if (!output) {
                val name = peekTagName(p + 2)
                if (name == "comment" || name == "doc") {
                    // ponytail: nested {% comment %} isn't tracked, the first end tag wins
                    emit(T.COMMENT, findTag("end$name", p)?.let { it.last + 1 } ?: end, 0)
                    return
                }
            }
            emit(T.OPEN, p + if (at(p + 2) == '-') 3 else 2, 0)
            if (output) {
                expr(liquid = false)
                return
            }
            ws(liquid = false)
            if (at(p) == '#') { // inline comment: {% # ... %}
                var k = p
                while (k < end && !isClose(k)) k++
                emit(T.COMMENT, k)
                if (isClose()) close()
                return
            }
            val name = word() ?: return expr(liquid = false)
            emit(T.TAG_NAME, p + name.length)
            expr(liquid = name == "liquid")
            val bodyType = when (name) {
                "schema" -> T.SCHEMA_BODY
                "javascript" -> T.JS_BODY
                "stylesheet" -> T.CSS_BODY
                "raw" -> T.TEMPLATE_TEXT
                else -> return
            }
            emit(bodyType, findTag("end$name", p)?.first ?: end)
        }

        fun isClose(k: Int = p): Boolean {
            val q = if (at(k) == '-') k + 1 else k
            return (at(q) == '}' || at(q) == '%') && at(q + 1) == '}'
        }

        fun close() = emit(T.CLOSE, p + if (at(p) == '-') 3 else 2)

        /** Whitespace; returns true if it contained a newline. */
        fun ws(liquid: Boolean): Boolean {
            var k = p
            var nl = false
            while (k < end && s[k].isWhitespace()) {
                if (s[k] == '\n') nl = true
                k++
            }
            emit(TokenType.WHITE_SPACE, k)
            return nl && liquid
        }

        /** Reads an identifier at p without consuming it. */
        fun word(): String? {
            if (!(at(p).isLetter() || at(p) == '_')) return null
            var k = p + 1
            while (at(k).isLetterOrDigit() || at(k) == '_' || (at(k) == '-' && at(k + 1) != '}' && at(k + 1) != '%')) k++
            if (at(k) == '?') k++
            return s.subSequence(p, k).toString()
        }

        fun expr(liquid: Boolean) {
            var prev = ' ' // last punctuation that changes how the next word is classified
            var lineStart = liquid // in {% liquid %} the first word of each line is a tag name
            while (p < end) {
                val c = s[p]
                when {
                    isClose() -> return close()
                    c == '{' && (at(p + 1) == '{' || at(p + 1) == '%') -> return // unterminated, let the next tag lex
                    c.isWhitespace() -> if (ws(liquid)) lineStart = true
                    lineStart && c == '#' -> {
                        var k = p
                        while (k < end && s[k] != '\n' && !isClose(k)) k++
                        emit(T.COMMENT, k)
                    }
                    c == '\'' || c == '"' -> {
                        var k = p + 1
                        while (k < end && s[k] != c && s[k] != '\n') k++
                        emit(T.STRING, minOf(k + 1, end))
                        prev = 'a'
                    }
                    c.isDigit() || (c == '-' && at(p + 1).isDigit()) -> {
                        var k = p + 1
                        while (at(k).isDigit()) k++
                        if (at(k) == '.' && at(k + 1).isDigit()) {
                            k++
                            while (at(k).isDigit()) k++
                        }
                        emit(T.NUMBER, k)
                        prev = 'a'
                    }
                    word() != null -> {
                        val w = word()!!
                        val type = when {
                            lineStart -> T.TAG_NAME
                            prev == '|' -> T.FILTER_NAME
                            prev == '.' -> T.PROPERTY
                            w in KEYWORDS -> T.KEYWORD
                            w in LITERALS -> T.LITERAL
                            else -> T.IDENTIFIER
                        }
                        emit(type, p + w.length)
                        lineStart = false
                        prev = 'a'
                    }
                    else -> {
                        val two = if (p + 1 < end) s.subSequence(p, p + 2).toString() else ""
                        when {
                            two in OPERATORS -> emit(T.OPERATOR, p + 2).also { prev = 'a' }
                            c in "<>=" -> emit(T.OPERATOR, p + 1).also { prev = 'a' }
                            c in "|.,:[]()" -> emit(T.PUNCT, p + 1).also { prev = c }
                            else -> emit(TokenType.BAD_CHARACTER, p + 1)
                        }
                    }
                }
            }
        }

        companion object {
            val KEYWORDS = setOf("and", "or", "contains", "in", "with", "as", "for", "reversed")
            val LITERALS = setOf("true", "false", "nil", "null", "empty", "blank")
            val OPERATORS = setOf("==", "!=", "<>", "<=", ">=", "..")
            val endTagRegex = java.util.concurrent.ConcurrentHashMap<String, Regex>()
        }
    }
}
