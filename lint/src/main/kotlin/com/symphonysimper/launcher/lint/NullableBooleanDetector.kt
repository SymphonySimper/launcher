package com.symphonysimper.launcher.lint

import com.android.tools.lint.detector.api.JavaContext
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtNullableType

class NullableBooleanDetector : KotlinFileDetector() {
    override fun check(context: JavaContext, file: KtFile) {
        file.all<KtNullableType>().filter { it.innerType?.text == "Boolean" }.forEach { context.report(NullableBoolean, it) }
    }
}
