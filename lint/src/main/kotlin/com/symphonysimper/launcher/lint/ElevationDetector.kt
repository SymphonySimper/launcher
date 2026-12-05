package com.symphonysimper.launcher.lint

import com.android.tools.lint.client.api.UElementHandler
import com.android.tools.lint.detector.api.Detector
import com.android.tools.lint.detector.api.JavaContext
import com.android.tools.lint.detector.api.SourceCodeScanner
import org.jetbrains.uast.UBinaryExpression
import org.jetbrains.uast.UCallExpression
import org.jetbrains.uast.UExpression
import org.jetbrains.uast.ULiteralExpression
import org.jetbrains.uast.UQualifiedReferenceExpression
import org.jetbrains.uast.USimpleNameReferenceExpression
import org.jetbrains.uast.UastBinaryOperator
import org.jetbrains.uast.visitor.AbstractUastVisitor

class ElevationDetector : Detector(), SourceCodeScanner {
    override fun getApplicableUastTypes() = listOf(UCallExpression::class.java, UBinaryExpression::class.java)

    override fun createUastHandler(context: JavaContext) = object : UElementHandler() {
        override fun visitCallExpression(node: UCallExpression) {
            val method = node.resolve() ?: return
            val arguments = context.evaluator.computeArgumentMapping(node, method)
            arguments
                .filter { (_, parameter) -> parameter.name in ELEVATIONS || (node.methodName == "shadow" && parameter.name == "elevation") }
                .keys
                .filter { it.hasLiteralDp() }
                .forEach { context.report(LiteralElevation, it) }
        }

        override fun visitBinaryExpression(node: UBinaryExpression) {
            if (node.operator != UastBinaryOperator.ASSIGN) return
            val name = (node.leftOperand as? UQualifiedReferenceExpression)?.selector ?: node.leftOperand
            val target = (name as? USimpleNameReferenceExpression)?.identifier
            if (target in ELEVATIONS && node.rightOperand.hasLiteralDp()) context.report(LiteralElevation, node.rightOperand)
        }
    }
}

private val ELEVATIONS = setOf("shadowElevation", "tonalElevation")

private fun UExpression.hasLiteralDp(): Boolean {
    var found = false
    accept(
        object : AbstractUastVisitor() {
            override fun visitQualifiedReferenceExpression(node: UQualifiedReferenceExpression): Boolean {
                if (node.receiver is ULiteralExpression && (node.selector as? USimpleNameReferenceExpression)?.identifier == "dp") found = true
                return found
            }
        },
    )
    return found
}
