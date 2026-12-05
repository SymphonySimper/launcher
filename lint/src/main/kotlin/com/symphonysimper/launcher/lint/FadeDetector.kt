package com.symphonysimper.launcher.lint

import com.android.tools.lint.detector.api.Detector
import com.android.tools.lint.detector.api.JavaContext
import com.android.tools.lint.detector.api.SourceCodeScanner
import com.intellij.psi.PsiMethod
import org.jetbrains.uast.UCallExpression
import org.jetbrains.uast.UMethod
import org.jetbrains.uast.getParentOfType

class FadeDetector : Detector(), SourceCodeScanner {
    override fun getApplicableMethodNames() = SCROLLERS

    override fun visitMethodCall(context: JavaContext, node: UCallExpression, method: PsiMethod) {
        val pkg = context.evaluator.getPackage(method)?.qualifiedName ?: return
        if (!pkg.startsWith("androidx.compose.foundation")) return
        val function = node.getParentOfType(UMethod::class.java) ?: return
        if (function.sourcePsi?.text?.contains("fadingEdges") != true) context.report(UnfadedScroll, node)
    }
}

private val SCROLLERS = listOf("LazyColumn", "LazyVerticalGrid", "verticalScroll")
