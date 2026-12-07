package com.github.loopmanuel.liquideye

import com.intellij.lang.html.HTMLLanguage
import com.intellij.lang.injection.InjectedLanguageManager
import com.intellij.lang.javascript.JavascriptLanguage
import com.intellij.openapi.util.SystemInfo
import com.intellij.psi.TokenType
import com.intellij.psi.templateLanguages.TemplateLanguageFileViewProvider
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import java.io.File
import kotlin.io.path.createTempDirectory

class LiquidTest : BasePlatformTestCase() {

    fun testLexer() {
        val source = "<p>{{- product.title | upcase -}}</p>{% if a == 1 %}x{% endif %}" +
            "{% comment %}c{% endcomment %}{% # note %}{% raw %}{{ y }}{% endraw %}" +
            "{% javascript %}let a{% endjavascript %}{% liquid\n  echo 'z'\n%}"
        fun lex(from: Int = 0) = buildList {
            val lexer = LiquidLexer().apply { start(source, from, source.length, 0) }
            while (lexer.tokenType != null) {
                if (lexer.tokenType != TokenType.WHITE_SPACE) add("${lexer.tokenType}:${lexer.tokenText}")
                lexer.advance()
            }
        }
        val tokens = lex()
        // The editor relexes incrementally from any state-0 token; that must give the same tail.
        val all = LiquidLexer().apply { start(source) }
        while (all.tokenType != null) {
            if (all.state == 0 && all.tokenType != TokenType.WHITE_SPACE) {
                val tail = lex(all.tokenStart)
                assertEquals("restart at ${all.tokenStart}", tokens.takeLast(tail.size), tail)
            }
            all.advance()
        }
        assertEquals(
            listOf(
                "TEMPLATE_TEXT:<p>", "OPEN:{{-", "IDENTIFIER:product", "PUNCT:.", "PROPERTY:title", "PUNCT:|",
                "FILTER_NAME:upcase", "CLOSE:-}}", "TEMPLATE_TEXT:</p>",
                "OPEN:{%", "TAG_NAME:if", "IDENTIFIER:a", "OPERATOR:==", "NUMBER:1", "CLOSE:%}",
                "TEMPLATE_TEXT:x", "OPEN:{%", "TAG_NAME:endif", "CLOSE:%}",
                "COMMENT:{% comment %}c{% endcomment %}",
                "OPEN:{%", "COMMENT:# note ", "CLOSE:%}",
                "OPEN:{%", "TAG_NAME:raw", "CLOSE:%}", "TEMPLATE_TEXT:{{ y }}", "OPEN:{%", "TAG_NAME:endraw", "CLOSE:%}",
                "OPEN:{%", "TAG_NAME:javascript", "CLOSE:%}", "JS_BODY:let a",
                "OPEN:{%", "TAG_NAME:endjavascript", "CLOSE:%}",
                "OPEN:{%", "TAG_NAME:liquid", "TAG_NAME:echo", "STRING:'z'", "CLOSE:%}",
            ),
            tokens,
        )
    }

    fun testDataLanguageFollowsInnerExtension() {
        val html = myFixture.configureByText("a.liquid", "<div class=\"{{ c }}\"><p>{{ x }}</p>{% if y %}<b>z</b>{% endif %}</div>")
        assertEquals(HTMLLanguage.INSTANCE, (html.viewProvider as TemplateLanguageFileViewProvider).templateDataLanguage)
        val htmlTree = html.viewProvider.getPsi(HTMLLanguage.INSTANCE)!!
        assertFalse("HTML tree should parse cleanly around Liquid", PsiTreeUtil.hasErrorElements(htmlTree))

        val js = myFixture.configureByText("b.js.liquid", "var a = {{ x | json }};")
        assertTrue((js.viewProvider as TemplateLanguageFileViewProvider).templateDataLanguage.isKindOf(JavascriptLanguage))
    }

    // With <caret> inside an injection, the fixture's file is the injected fragment.
    fun testInjections() {
        myFixture.configureByText("c.liquid", "{% javascript %}let a<caret> = 1;{% endjavascript %}")
        assertTrue(myFixture.file.language.isKindOf(JavascriptLanguage))
        assertTrue(InjectedLanguageManager.getInstance(project).isInjectedFragment(myFixture.file))

        myFixture.configureByText("d.ts", "const t = liquid`<p>{{ x<caret> }}</p>`;")
        assertEquals(LiquidLanguage, myFixture.file.language)
    }

    fun testCliResolution() {
        val windows = SystemInfo.isWindows
        val exe = if (windows) "shopify.cmd" else "shopify"
        val root = createTempDirectory("liquid-cli").toFile()
        fun touch(relative: String) = File(root, relative).apply { parentFile.mkdirs(); writeText(""); setExecutable(true) }.path
        val onPath = touch("bin/$exe")
        val local = touch("theme/node_modules/.bin/$exe")
        val configured = touch("custom/$exe")
        val path = File(root, "bin").path
        val theme = File(root, "theme").path
        try {
            assertEquals(configured, resolveShopifyCli(configured, theme, true, path, windows))
            assertNull("a configured path that doesn't exist is reported, not skipped", resolveShopifyCli("$configured.missing", theme, true, path, windows))
            assertEquals(local, resolveShopifyCli(null, theme, trusted = true, path, windows))
            assertEquals("untrusted projects never run their own CLI", onPath, resolveShopifyCli(" ", theme, trusted = false, path, windows))
            assertNull(resolveShopifyCli(null, null, false, File(root, "empty").path, windows))
        } finally {
            root.deleteRecursively()
        }
    }
}
