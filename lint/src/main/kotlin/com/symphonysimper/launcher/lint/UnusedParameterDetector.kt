package com.symphonysimper.launcher.lint

import com.android.tools.lint.detector.api.JavaContext
import org.jetbrains.kotlin.lexer.KtTokens.OPERATOR_KEYWORD
import org.jetbrains.kotlin.lexer.KtTokens.OVERRIDE_KEYWORD
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtSimpleNameExpression

class UnusedParameterDetector : KotlinFileDetector() {
    override fun check(context: JavaContext, file: KtFile) {
        for (function in file.all<KtNamedFunction>()) {
            if (!function.hasBody() || function.hasModifier(OVERRIDE_KEYWORD) || function.hasModifier(OPERATOR_KEYWORD)) continue
            val used = function.all<KtSimpleNameExpression>().mapTo(HashSet()) { it.getReferencedName() }
            function.valueParameters.filter { it.name !in used }.forEach { context.report(UnusedParameter, it) }
        }
    }
}
