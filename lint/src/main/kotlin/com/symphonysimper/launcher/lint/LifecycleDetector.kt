package com.symphonysimper.launcher.lint

import com.android.tools.lint.client.api.UElementHandler
import com.android.tools.lint.detector.api.Detector
import com.android.tools.lint.detector.api.JavaContext
import com.android.tools.lint.detector.api.SourceCodeScanner
import org.jetbrains.uast.UCallExpression
import org.jetbrains.uast.ULoopExpression
import org.jetbrains.uast.getParentOfType

class LifecycleDetector : Detector(), SourceCodeScanner {
    override fun getApplicableUastTypes() = listOf(UCallExpression::class.java)

    override fun createUastHandler(context: JavaContext) = object : UElementHandler() {
        override fun visitCallExpression(node: UCallExpression) {
            val name = node.methodName ?: return
            when {
                LISTENER.matches(name) && node.isInsideEffect() -> context.report(ListenerInEffect, node)
                name in WAITS && node.getParentOfType<ULoopExpression>() != null -> context.report(Polling, node)
            }
        }
    }
}

private val LISTENER = Regex("(register|add)\\w*(Receiver|Callback|Listener|Observer)")
private val EFFECTS = setOf("DisposableEffect", "LaunchedEffect")
private val WAITS = setOf("delay", "sleep", "postDelayed")

private fun UCallExpression.isInsideEffect() =
    generateSequence(uastParent) { it.uastParent }.any { it is UCallExpression && it.methodName in EFFECTS }
