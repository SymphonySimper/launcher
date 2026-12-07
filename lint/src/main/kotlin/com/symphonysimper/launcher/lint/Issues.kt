package com.symphonysimper.launcher.lint

import com.android.tools.lint.detector.api.Category
import com.android.tools.lint.detector.api.Detector
import com.android.tools.lint.detector.api.Implementation
import com.android.tools.lint.detector.api.Issue
import com.android.tools.lint.detector.api.JavaContext
import com.android.tools.lint.detector.api.Location
import com.android.tools.lint.detector.api.Scope
import com.android.tools.lint.detector.api.Severity
import com.android.tools.lint.detector.api.TextFormat
import com.intellij.psi.PsiElement
import org.jetbrains.uast.UElement

val HardcodedColor = issue<BannedApiDetector>(
    "HardcodedColor",
    "Use a `MaterialTheme.colorScheme` role or `LocalTones`, not a hard-coded color",
    "DESIGN.md, Color",
)
val SharpShape = issue<BannedApiDetector>("SharpShape", "Use a rounded shape", "DESIGN.md, Shapes")
val TextWeight = issue<BannedApiDetector>("TextWeight", "Take the weight from a type style, never set one", "DESIGN.md, Type")
val SoftwareBitmap = issue<BannedApiDetector>(
    "SoftwareBitmap",
    "Keep bitmaps on the GPU (`Bitmap.Config.HARDWARE`) unless their pixels are read",
    "AGENTS.md, Performance",
)
val Toast = issue<BannedApiDetector>(
    "Toast",
    "Use `LocalNotify` (a snackbar), not a toast, outside `Actions.kt`",
    "DESIGN.md, Components",
)
val ActivityEdgeToEdge = issue<BannedApiDetector>(
    "ActivityEdgeToEdge",
    "Use `WindowCompat.enableEdgeToEdge(window)`, which keeps the navigation bar transparent",
    "DESIGN.md, Layout",
)
val RawBottomSheet = issue<BannedApiDetector>(
    "RawBottomSheet",
    "Use `PageSheet`, which keeps every sheet's bottom gap the same",
    "DESIGN.md, Components",
)
val RawFade = issue<BannedApiDetector>(
    "RawFade",
    "Use `fadedBackground`, `BarBacking` or `fadingEdges`, so every fade shares one look",
    "DESIGN.md, Components",
)
val RawAppIcon = issue<BannedApiDetector>(
    "RawAppIcon",
    "Draw app icons with `AppIcon`, which applies themed icons and the icon shape everywhere",
    "DESIGN.md, Shapes",
)
val RawColorRole = issue<BannedApiDetector>(
    "RawColorRole",
    "Use a role from `ui/theme/Roles.kt` (`accent`, `highlight`, `raised`, `plateColors`), so the same job always gets the same color",
    "DESIGN.md, Colors",
)
val UnfadedScroll = issue<FadeDetector>(
    "UnfadedScroll",
    "Scroll inside `PageScaffold` or `ListPageScaffold`, or give the list `fadingEdges`, so content never ends in a hard cut",
    "DESIGN.md, Components",
)
val ListenerInEffect = issue<LifecycleDetector>(
    "ListenerInEffect",
    "Register in `LifecycleStartEffect`, so it stops while another app is open",
    "AGENTS.md, Performance",
)
val Polling = issue<LifecycleDetector>("Polling", "React to a system event instead of polling", "AGENTS.md, Performance")
val LiteralTouchSize = issue<TouchSizeDetector>(
    "LiteralTouchSize",
    "Size tappable things with a `Sizes` token, not a literal dp",
    "DESIGN.md, Sizes",
)
val LiteralElevation = issue<ElevationDetector>(
    "LiteralElevation",
    "Take a shadow's height from `Elevation`, the Material 3 levels, not a literal dp",
    "DESIGN.md, Elevation",
)
val NullableBoolean = issue<NullableBooleanDetector>(
    "NullableBoolean",
    "Use an enum, not a nullable `Boolean`",
    "AGENTS.md, Code",
)
val LongCommentSentence = issue<CommentDetector>(
    "LongCommentSentence",
    "Split comment sentences longer than $MAX_COMMENT_WORDS words",
    "AGENTS.md, Code",
)
val UnusedParameter = issue<UnusedParameterDetector>("UnusedParameter", "Remove the unused parameter", "AGENTS.md, Code")

private inline fun <reified T : Detector> issue(id: String, message: String, doc: String) = Issue.create(
    id = id,
    briefDescription = message,
    explanation = "$message. See $doc.",
    category = Category.CORRECTNESS,
    priority = 5,
    severity = Severity.ERROR,
    implementation = Implementation(T::class.java, Scope.JAVA_FILE_SCOPE),
)

private val Issue.message get() = getBriefDescription(TextFormat.TEXT)

fun JavaContext.report(issue: Issue, element: UElement) = report(issue, element, getLocation(element), issue.message)

fun JavaContext.report(issue: Issue, element: PsiElement, location: Location = getLocation(element)) =
    report(issue, element, location, issue.message)
