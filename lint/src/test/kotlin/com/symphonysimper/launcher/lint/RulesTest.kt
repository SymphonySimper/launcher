package com.symphonysimper.launcher.lint

import com.android.tools.lint.checks.infrastructure.LintDetectorTest.kotlin
import com.android.tools.lint.checks.infrastructure.TestFile
import com.android.tools.lint.checks.infrastructure.TestLintTask.lint
import com.android.tools.lint.checks.infrastructure.TestMode
import com.android.tools.lint.detector.api.Issue
import org.junit.Test

class RulesTest {
    @Test fun hardcodedColor() {
        expect(
            HardcodedColor, 3,
            """
            import androidx.compose.ui.graphics.Color
            fun bad() = listOf(Color(0xFF000000), Color.White, Color.Black.copy())
            fun good(pixel: Int) = listOf(Color(pixel), Color.Transparent)
            """,
        )
    }

    @Test fun themeMayHardcodeColor() {
        expect(HardcodedColor, 0, "import androidx.compose.ui.graphics.Color\nval black = Color.Black", "ui/theme/Theme.kt")
    }

    @Test fun textWeight() {
        expect(
            TextWeight, 3,
            """
            import androidx.compose.ui.text.font.FontWeight
            val weights = listOf(FontWeight.Bold, FontWeight.W500, FontWeight.Normal)
            """,
        )
    }

    @Test fun sharpShape() {
        expect(
            SharpShape, 2,
            """
            import androidx.compose.foundation.shape.CutCornerShape
            import androidx.compose.ui.graphics.RectangleShape
            val shapes = listOf(RectangleShape, CutCornerShape(4))
            """,
            skip = TestMode.IMPORT_ALIAS,
        )
    }

    @Test fun rawBottomSheet() {
        val source = "import androidx.compose.material3.ModalBottomSheet\nfun sheet() = ModalBottomSheet {}"
        expect(RawBottomSheet, 1, source)
        expect(RawBottomSheet, 0, source, "settings/Sheet.kt")
    }

    @Test fun rawFade() {
        val source = "import androidx.compose.ui.graphics.Brush\nval fade = Brush.verticalGradient(emptyList())"
        expect(RawFade, 1, source)
        expect(RawFade, 0, source, "ui/Fade.kt")
    }

    @Test fun rawAppIcon() {
        val app = kotlin("package com.symphonysimper.launcher\nclass App(val icon: Int, val label: String)")
        val source = "import com.symphonysimper.launcher.App\nfun icon(app: App) = app.icon\nfun label(app: App) = app.label"
        expect(RawAppIcon, 1, source, stubs = STUBS + app)
        expect(RawAppIcon, 0, source, "ui/Common.kt", STUBS + app)
    }

    @Test fun rawColorRole() {
        val scheme = kotlin("package androidx.compose.material3\nclass ColorScheme(val primary: Int, val surface: Int)")
        val source = "import androidx.compose.material3.ColorScheme\nfun accent(c: ColorScheme) = c.primary\nfun page(c: ColorScheme) = c.surface"
        expect(RawColorRole, 1, source, stubs = STUBS + scheme)
        expect(RawColorRole, 0, source, "ui/theme/Roles.kt", STUBS + scheme)
    }

    @Test fun unfadedScroll() {
        expect(
            UnfadedScroll, 2,
            """
            import androidx.compose.foundation.lazy.LazyColumn
            import androidx.compose.foundation.verticalScroll
            import androidx.compose.ui.Modifier
            fun Modifier.fadingEdges() = this
            fun bad() = listOf(LazyColumn {}, Modifier.verticalScroll(0))
            fun good() = LazyColumn(Modifier.fadingEdges()) {}
            """,
        )
    }

    @Test fun listenerInEffect() {
        expect(
            ListenerInEffect, 1,
            """
            import androidx.compose.runtime.DisposableEffect
            import androidx.compose.runtime.LifecycleStartEffect
            fun registerReceiver() = Unit
            fun bad() = DisposableEffect(Unit) { registerReceiver() }
            fun good() = LifecycleStartEffect(Unit) { registerReceiver() }
            """,
        )
    }

    @Test fun polling() {
        expect(
            Polling, 1,
            """
            suspend fun delay(ms: Long) = Unit
            suspend fun bad() { while (true) delay(1000) }
            suspend fun good() = delay(1000)
            """,
        )
    }

    @Test fun literalTouchSize() {
        expect(
            LiteralTouchSize, 1,
            """
            import androidx.compose.foundation.clickable
            import androidx.compose.ui.Modifier
            import androidx.compose.ui.unit.dp
            val bad = Modifier.size(40.dp).clickable {}
            val good = Modifier.size(40.dp)
            """,
        )
    }

    @Test fun literalElevation() {
        expect(
            LiteralElevation, 3,
            """
            import androidx.compose.ui.Dp
            import androidx.compose.ui.Modifier
            import androidx.compose.ui.draw.shadow
            import androidx.compose.ui.unit.dp
            class Layer { var shadowElevation = 0f }
            fun Surface(shadowElevation: Dp, content: () -> Unit) = Unit
            val Level1 = 1.dp
            val bad = Modifier.shadow(3.dp)
            val good = Modifier.shadow(Level1)
            fun bad(layer: Layer) { layer.shadowElevation = 6.dp.value * 2 }
            fun good(layer: Layer) { layer.shadowElevation = Level1.value }
            val badSurface = Surface(shadowElevation = 6.dp) {}
            val goodSurface = Surface(shadowElevation = Level1) {}
            """,
        )
    }

    @Test fun nullableBoolean() {
        expect(NullableBoolean, 2, "fun f(a: Boolean?, b: Boolean): Boolean? = a ?: b", skip = TestMode.TYPE_ALIAS)
    }

    @Test fun longCommentSentence() {
        expect(
            LongCommentSentence, 1,
            """
            // One two three four five six seven eight nine ten eleven twelve thirteen fourteen fifteen
            // sixteen seventeen eighteen nineteen twenty twenty-one.
            val a = 1

            // Short. Also short.
            /**
             * Code lines don't count:
             *
             *   one two three four five six seven eight nine ten eleven twelve thirteen fourteen fifteen sixteen seventeen eighteen nineteen twenty twenty-one
             */
            val b = 2
            """,
        )
    }

    @Test fun unusedParameter() {
        expect(
            UnusedParameter, 1,
            """
            fun bad(used: Int, unused: Int) = used
            fun good(used: Int) = "${'$'}used"
            interface Shape { fun area(scale: Int): Int }
            class Square : Shape { override fun area(scale: Int) = 4 }
            """,
            stubs = emptyArray(),
            skip = TestMode.JVM_OVERLOADS,
        )
    }

    private fun expect(
        issue: Issue,
        errors: Int,
        source: String,
        path: String = "Test.kt",
        stubs: Array<TestFile> = STUBS,
        skip: TestMode? = null,
    ) {
        lint()
            .files(*stubs, kotlin("src/main/java/com/example/$path", "package com.example\n" + source.trimIndent()))
            .issues(issue)
            .allowMissingSdk()
            .skipTestModes(*listOfNotNull(skip).toTypedArray())
            .run()
            .expectErrorCount(errors)
    }
}

private val STUBS: Array<TestFile> = arrayOf(
    kotlin(
        """
        package androidx.compose.ui.graphics
        @JvmInline value class Color(val value: ULong) {
            fun copy() = this
            companion object { val Black = Color(0uL); val White = Color(1uL); val Transparent = Color(2uL) }
        }
        fun Color(color: Long) = Color(color.toULong())
        fun Color(color: Int) = Color(color.toLong())
        class Brush { companion object { fun verticalGradient(colors: List<Color>) = Brush() } }
        interface Shape
        val RectangleShape = object : Shape {}
        """,
    ),
    kotlin(
        """
        package androidx.compose.ui.text.font
        class FontWeight(val weight: Int) {
            companion object { val W500 = FontWeight(500); val Normal = FontWeight(400); val Bold = FontWeight(700) }
        }
        """,
    ),
    kotlin(
        """
        package androidx.compose.foundation.shape
        import androidx.compose.ui.graphics.Shape
        fun CutCornerShape(percent: Int): Shape = TODO()
        """,
    ),
    kotlin(
        """
        package androidx.compose.runtime
        fun DisposableEffect(key: Any?, effect: () -> Unit) = Unit
        fun LifecycleStartEffect(key: Any?, effect: () -> Unit) = Unit
        """,
    ),
    kotlin(
        """
        package androidx.compose.ui
        interface Modifier { fun size(size: Dp): Modifier = this; companion object : Modifier }
        class Dp(val value: Float)
        """,
    ),
    kotlin("package androidx.compose.material3\nfun ModalBottomSheet(content: () -> Unit) = Unit"),
    kotlin("package androidx.compose.ui.unit\nimport androidx.compose.ui.Dp\nval Int.dp get() = Dp(toFloat())"),
    kotlin("package androidx.compose.ui.draw\nimport androidx.compose.ui.Modifier\nimport androidx.compose.ui.Dp\nfun Modifier.shadow(elevation: Dp) = this"),
    kotlin(
        """
        package androidx.compose.foundation
        import androidx.compose.ui.Modifier
        fun Modifier.clickable(onClick: () -> Unit) = this
        fun Modifier.verticalScroll(state: Int) = this
        """,
    ),
    kotlin("package androidx.compose.foundation.lazy\nimport androidx.compose.ui.Modifier\nfun LazyColumn(modifier: Modifier = Modifier, content: () -> Unit) = Unit"),
)
