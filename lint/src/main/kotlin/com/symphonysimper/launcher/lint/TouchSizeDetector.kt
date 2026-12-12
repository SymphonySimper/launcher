package com.symphonysimper.launcher.lint

import com.android.tools.lint.detector.api.Detector
import com.android.tools.lint.detector.api.JavaContext
import com.android.tools.lint.detector.api.SourceCodeScanner
import com.intellij.psi.PsiMethod
import org.jetbrains.uast.UCallExpression
import org.jetbrains.uast.UElement
import org.jetbrains.uast.UExpression
import org.jetbrains.uast.ULiteralExpression
import org.jetbrains.uast.UParenthesizedExpression
import org.jetbrains.uast.UQualifiedReferenceExpression
import org.jetbrains.uast.USimpleNameReferenceExpression
import org.jetbrains.uast.skipParenthesizedExprDown

class TouchSizeDetector : Detector(), SourceCodeScanner {
    override fun getApplicableMethodNames() =
        listOf("clickable", "combinedClickable", "selectable", "toggleable", "triStateToggleable")

    override fun visitMethodCall(context: JavaContext, node: UCallExpression, method: PsiMethod) {
        if (context.evaluator.getPackage(method)?.qualifiedName?.startsWith("androidx.compose.foundation") != true) return
        modifierChain(node)
            .filter { it.methodName in SIZES && it.valueArguments.any { arg -> arg.isLiteralDp() } }
            .forEach { context.report(LiteralTouchSize, it) }
    }
}

private val SIZES = setOf(
    "size", "width", "height", "sizeIn", "widthIn", "heightIn", "defaultMinSize",
    "requiredSize", "requiredWidth", "requiredHeight", "requiredSizeIn",
)

private fun modifierChain(call: UCallExpression): List<UCallExpression> {
    val whole = generateSequence<UElement>(call) { it.uastParent?.takeIf(::isChainLink) }.last()
    return links(whole).filterIsInstance<UCallExpression>()
}

private fun isChainLink(element: UElement) = element is UQualifiedReferenceExpression || element is UParenthesizedExpression

private fun links(element: UElement): List<UElement> = when (element) {
    is UQualifiedReferenceExpression -> links(element.receiver) + links(element.selector)
    is UParenthesizedExpression -> links(element.expression)
    else -> listOf(element)
}

internal fun UExpression.isLiteralDp(): Boolean {
    val dp = skipParenthesizedExprDown() as? UQualifiedReferenceExpression ?: return false
    return dp.receiver is ULiteralExpression && (dp.selector as? USimpleNameReferenceExpression)?.identifier == "dp"
}
