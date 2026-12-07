package com.github.loopmanuel.liquideye

import com.intellij.codeInsight.template.TemplateActionContext
import com.intellij.codeInsight.template.TemplateContextType

/** Live templates from /liveTemplates/Liquid.xml apply anywhere in a `.liquid` file. */
class LiquidTemplateContext : TemplateContextType("Liquid") {
    override fun isInContext(context: TemplateActionContext) = context.file.viewProvider.baseLanguage === LiquidLanguage
}
