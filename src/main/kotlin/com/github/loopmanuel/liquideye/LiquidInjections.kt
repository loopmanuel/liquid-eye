package com.github.loopmanuel.liquideye

import com.intellij.lang.Language
import com.intellij.lang.injection.MultiHostInjector
import com.intellij.lang.injection.MultiHostRegistrar
import com.intellij.lang.javascript.psi.ecma6.ES6TaggedTemplateExpression
import com.intellij.lang.javascript.psi.ecma6.JSStringTemplateExpression
import com.intellij.openapi.util.TextRange
import com.intellij.psi.InjectedLanguagePlaces
import com.intellij.psi.LanguageInjector
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiLanguageInjectionHost
import com.github.loopmanuel.liquideye.LiquidTokens as T

/** JSON into `{% schema %}`, JavaScript into `{% javascript %}`, CSS into `{% stylesheet %}`. */
class LiquidBodyInjector : LanguageInjector {
    override fun getLanguagesToInject(host: PsiLanguageInjectionHost, places: InjectedLanguagePlaces) {
        if (host !is LiquidRawBody) return
        val id = when (host.node.firstChildNode?.elementType) {
            T.SCHEMA_BODY -> "JSON"
            T.JS_BODY -> "JavaScript"
            T.CSS_BODY -> "CSS"
            else -> return
        }
        val language = Language.findLanguageByID(id) ?: return
        places.addPlace(language, TextRange(0, host.textLength), null, null)
    }
}

/** ``liquid`{% if x %}{{ y }}{% endif %}` `` in JS/TS: Liquid over the literal's text parts, `${}` holes skipped. */
class LiquidTemplateLiteralInjector : MultiHostInjector {
    override fun getLanguagesToInject(registrar: MultiHostRegistrar, context: PsiElement) {
        val literal = context as? JSStringTemplateExpression ?: return
        val tagged = literal.parent as? ES6TaggedTemplateExpression ?: return
        if (tagged.tag?.text != "liquid") return
        val ranges = literal.stringRanges.takeIf { it.isNotEmpty() } ?: return
        registrar.startInjecting(LiquidLanguage)
        ranges.forEach { registrar.addPlace(null, null, literal, it) }
        registrar.doneInjecting()
    }

    override fun elementsToInjectIn() = listOf(JSStringTemplateExpression::class.java)
}
