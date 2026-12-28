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

    @Test fun toast() {
        val toast = kotlin("package android.widget\nclass Toast { companion object { fun makeText(text: String) = Toast() } }")
        val source = "import android.widget.Toast\nfun tell() = Toast.makeText(\"hi\")"
        expect(Toast, 1, source, stubs = STUBS + toast)
        expect(Toast, 0, source, "Actions.kt", STUBS + toast)
    }

    @Test fun enableEdgeToEdge() {
        val activity = kotlin("package androidx.activity\nfun enableEdgeToEdge() = Unit")
        expect(EnableEdgeToEdge, 1, "import androidx.activity.enableEdgeToEdge\nfun start() = enableEdgeToEdge()", stubs = STUBS + activity)
        val core = kotlin("package androidx.core.view\nobject WindowCompat { fun enableEdgeToEdge(window: Any) = Unit }")
        expect(EnableEdgeToEdge, 1, "import androidx.core.view.WindowCompat\nfun start(w: Any) = WindowCompat.enableEdgeToEdge(w)", stubs = STUBS + core)
    }

    @Test fun softwareBitmap() {
        val bitmap = kotlin("package android.graphics\nclass Bitmap { enum class Config { HARDWARE, ARGB_8888 } }")
        val source = "import android.graphics.Bitmap\nval bad = Bitmap.Config.ARGB_8888\nval good = Bitmap.Config.HARDWARE"
        expect(SoftwareBitmap, 1, source, stubs = STUBS + bitmap)
    }

    @Test fun rawBottomSheet() {
        val source = "import androidx.compose.material3.ModalBottomSheet\nfun sheet() = ModalBottomSheet {}"
        expect(RawBottomSheet, 1, source)
        expect(RawBottomSheet, 0, source, "settings/Sheet.kt")
    }

    @Test fun rawBottomInset() {
        val source = """
            import androidx.compose.foundation.layout.WindowInsets
            import androidx.compose.foundation.layout.ime
            import androidx.compose.foundation.layout.imePadding
            import androidx.compose.foundation.layout.statusBars
            import androidx.compose.ui.Modifier
            fun bad() = listOf(WindowInsets.ime, Modifier.imePadding())
            fun good() = WindowInsets.statusBars
            """
        expect(RawBottomInset, 2, source)
        expect(RawBottomInset, 0, source, "ui/Bars.kt")
    }

    @Test fun rawAppIcon() {
        val picture = kotlin("package com.symphonysimper.launcher\nclass Picture(val image: Int, val kind: Int)")
        val source = "import com.symphonysimper.launcher.Picture\nfun image(p: Picture) = p.image\nfun kind(p: Picture) = p.kind"
        expect(RawAppIcon, 1, source, stubs = STUBS + picture)
        expect(RawAppIcon, 0, source, "ui/Common.kt", STUBS + picture)
    }

    @Test fun rawColorRole() {
        val scheme = kotlin("package androidx.compose.material3\nclass ColorScheme(val primary: Int, val surface: Int)")
        val source = "import androidx.compose.material3.ColorScheme\nfun accent(c: ColorScheme) = c.primary\nfun page(c: ColorScheme) = c.surface"
        expect(RawColorRole, 1, source, stubs = STUBS + scheme)
        expect(RawColorRole, 0, source, "ui/theme/Roles.kt", STUBS + scheme)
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

    @Test fun nullableBoolean() {
        expect(NullableBoolean, 2, "fun f(a: Boolean?, b: Boolean): Boolean? = a ?: b", skip = TestMode.TYPE_ALIAS)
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
    kotlin(
        // Kotlin mangles the compiled name of a function that takes a value class, like the real one's Color.
        """
        package androidx.compose.material3
        @JvmName("ModalBottomSheet-dYc4hso") fun ModalBottomSheet(content: () -> Unit) = Unit
        """,
    ),
    kotlin(
        """
        package androidx.compose.foundation.layout
        import androidx.compose.ui.Modifier
        interface WindowInsets { companion object }
        val WindowInsets.Companion.ime: WindowInsets get() = object : WindowInsets {}
        val WindowInsets.Companion.statusBars: WindowInsets get() = object : WindowInsets {}
        fun Modifier.imePadding(): Modifier = this
        """,
    ),
    kotlin("package androidx.compose.ui.unit\nimport androidx.compose.ui.Dp\nval Int.dp get() = Dp(toFloat())"),
    kotlin(
        """
        package androidx.compose.foundation
        import androidx.compose.ui.Modifier
        fun Modifier.clickable(onClick: () -> Unit) = this
        """,
    ),
)
