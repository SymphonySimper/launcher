package com.symphonysimper.launcher.lint

import com.android.tools.lint.client.api.UElementHandler
import com.android.tools.lint.detector.api.Detector
import com.android.tools.lint.detector.api.JavaContext
import com.android.tools.lint.detector.api.SourceCodeScanner
import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.uast.UFile

abstract class KotlinFileDetector : Detector(), SourceCodeScanner {
    override fun getApplicableUastTypes() = listOf(UFile::class.java)

    override fun createUastHandler(context: JavaContext) = object : UElementHandler() {
        override fun visitFile(node: UFile) {
            (node.sourcePsi as? KtFile)?.let { check(context, it) }
        }
    }

    abstract fun check(context: JavaContext, file: KtFile)
}

inline fun <reified T : PsiElement> PsiElement.all(): Collection<T> = PsiTreeUtil.collectElementsOfType(this, T::class.java)
