package com.symphonysimper.launcher.lint

import com.android.resources.ResourceType
import com.android.tools.lint.client.api.UElementHandler
import com.android.tools.lint.detector.api.ConstantEvaluator
import com.android.tools.lint.detector.api.Detector
import com.android.tools.lint.detector.api.Issue
import com.android.tools.lint.detector.api.JavaContext
import com.android.tools.lint.detector.api.SourceCodeScanner
import com.intellij.psi.PsiClass
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiMember
import com.intellij.psi.PsiMethod
import org.jetbrains.uast.UCallExpression
import org.jetbrains.uast.UElement
import org.jetbrains.uast.UExpression
import org.jetbrains.uast.UQualifiedReferenceExpression
import org.jetbrains.uast.UReferenceExpression
import org.jetbrains.uast.UResolvable
import org.jetbrains.uast.USimpleNameReferenceExpression

class BannedApiDetector : Detector(), SourceCodeScanner {
    private val reported = HashSet<PsiElement>()

    override fun getApplicableMethodNames() = CALLS.flatMap { it.names }

    override fun getApplicableReferenceNames() = REFERENCES.flatMap { it.names }

    override fun getApplicableUastTypes(): List<Class<out UElement>> = listOf(UQualifiedReferenceExpression::class.java)

    override fun appliesToResourceRefs() = true

    override fun visitMethodCall(context: JavaContext, node: UCallExpression, method: PsiMethod) {
        val ban = CALLS.find(context, method) ?: return
        if (ban.issue == HardcodedColor && node.valueArguments.any { ConstantEvaluator.evaluate(context, it) == null }) return
        report(context, ban.issue, node)
    }

    override fun visitReference(context: JavaContext, reference: UReferenceExpression, referenced: PsiElement) {
        REFERENCES.find(context, referenced)?.let { report(context, it.issue, reference) }
    }

    // Compose's named colors use value classes. UAST can't resolve their mangled names, so this matches the receiver.
    // A Kotlin property read doesn't reach visitReference either, so Picture.image is matched by its receiver's type too.
    override fun createUastHandler(context: JavaContext) = object : UElementHandler() {
        override fun visitQualifiedReferenceExpression(node: UQualifiedReferenceExpression) {
            val name = (node.selector as? USimpleNameReferenceExpression)?.identifier
            if (node.receiver.companionOf() == COLOR && name in NAMED_COLORS) report(context, HardcodedColor, node)
            if (name in KEYBOARD_INSETS && node.receiver.companionOf() == WINDOW_INSETS) report(context, RawBottomInset, node)
            if (name == "image" && node.receiver.getExpressionType()?.canonicalText == PICTURE) report(context, RawAppIcon, node)
            if (name in ROLE_COLORS && node.receiver.getExpressionType()?.canonicalText == COLOR_SCHEME) report(context, RawColorRole, node)
        }
    }

    override fun visitResourceReference(
        context: JavaContext,
        node: UElement,
        type: ResourceType,
        name: String,
        isFramework: Boolean,
    ) {
        if (isFramework && type == ResourceType.COLOR && name.startsWith("system_")) report(context, HardcodedColor, node)
    }

    private fun report(context: JavaContext, issue: Issue, node: UElement) {
        val allowed = ALLOWED_IN[issue]?.let { it in context.file.invariantSeparatorsPath } == true
        if (!allowed && node.sourcePsi?.let(reported::add) != false) context.report(issue, node)
    }
}

private class Ban(val issue: Issue, val pkg: String, val names: List<String>)

private const val COLOR = "androidx.compose.ui.graphics.Color"
private const val WINDOW_INSETS = "androidx.compose.foundation.layout.WindowInsets"
private val KEYBOARD_INSETS = setOf("ime", "imeAnimationSource", "imeAnimationTarget")
private const val PICTURE = "com.symphonysimper.launcher.Picture"
private const val COLOR_SCHEME = "androidx.compose.material3.ColorScheme"
private val ROLE_COLORS = setOf(
    "primary", "onPrimary", "primaryContainer", "onPrimaryContainer",
    "secondaryContainer", "onSecondaryContainer", "secondaryFixedDim", "onSecondaryFixed", "surfaceBright",
    "surfaceContainer", "surfaceContainerLowest",
)

private fun UExpression.companionOf() = ((this as? UResolvable)?.resolve() as? PsiClass)?.qualifiedName?.removeSuffix(".Companion")

private val NAMED_COLORS =
    setOf("Black", "DarkGray", "Gray", "LightGray", "White", "Red", "Green", "Blue", "Yellow", "Cyan", "Magenta")

private val ALLOWED_IN = mapOf(
    HardcodedColor to "/ui/theme/",
    Toast to "/Actions.kt",
    RawBottomSheet to "/settings/Sheet.kt",
    RawBottomInset to "/ui/Bars.kt",
    RawAppIcon to "/ui/Common.kt",
    RawColorRole to "/ui/theme/Roles.kt",
)

private val CALLS = listOf(
    Ban(HardcodedColor, "androidx.compose.ui.graphics", listOf("Color")),
    Ban(Toast, "android.widget", listOf("makeText")),
    Ban(EnableEdgeToEdge, "androidx.activity", listOf("enableEdgeToEdge")),
    Ban(EnableEdgeToEdge, "androidx.core.view", listOf("enableEdgeToEdge")),
    Ban(RawBottomSheet, "androidx.compose.material3", listOf("ModalBottomSheet")),
    Ban(
        RawBottomInset,
        "androidx.compose.foundation.layout",
        listOf("imePadding", "navigationBarsPadding", "systemBarsPadding", "safeDrawingPadding", "safeContentPadding"),
    ),
)

private val REFERENCES = listOf(
    Ban(
        TextWeight,
        "androidx.compose.ui.text.font",
        listOf("Thin", "ExtraLight", "Light", "Normal", "Medium", "SemiBold", "Bold", "ExtraBold", "Black") +
            listOf(100, 200, 300, 400, 500, 600, 700, 800, 900).map { "W$it" },
    ),
    Ban(
        SoftwareBitmap,
        "android.graphics",
        listOf("ALPHA_8", "RGB_565", "ARGB_4444", "ARGB_8888", "RGBA_F16", "RGBA_1010102", "ALLOCATOR_SOFTWARE"),
    ),
)

private fun List<Ban>.find(context: JavaContext, target: PsiElement): Ban? {
    val member = target as? PsiMember ?: return null
    val pkg = context.evaluator.getPackage(member)?.qualifiedName
    val name = if (member is PsiMethod) member.name.removePrefix("get").substringBefore('-') else member.name
    return firstOrNull { it.pkg == pkg && name in it.names }
}
