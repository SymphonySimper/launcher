package com.symphonysimper.launcher.baselineprofile

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.ExperimentalMetricApi
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.TraceSectionMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LauncherBenchmarks {
    @get:Rule
    val rule = MacrobenchmarkRule()

    @Test fun startupNoProfile() = startup(CompilationMode.None())
    @Test fun startupProfile() = startup(CompilationMode.Partial(BaselineProfileMode.Require))
    @Test fun openDrawerNoProfile() = frames(CompilationMode.None()) { openDrawer() }
    @Test fun openDrawerProfile() = frames { openDrawer() }
    @Test fun scrollDrawerProfile() = frames(before = { openDrawer() }) { scrollDrawer() }
    @Test fun appMenuProfile() = frames(before = { openDrawer(); openAndCloseAppMenu() }) { openAndCloseAppMenu() }
    @Test fun homeMenuProfile() = frames(before = { openHomeMenu() }) { openHomeMenu() }
    @Test fun firstLetterProfile() = frames(before = { openSearch() }) { type("c") }

    private fun startup(mode: CompilationMode) = rule.measureRepeated(
        packageName = PACKAGE,
        metrics = listOf(StartupTimingMetric()),
        compilationMode = mode,
        startupMode = StartupMode.COLD,
        iterations = 8,
        // Home would start the launcher before the cold start, so start from Settings.
        setupBlock = { device.executeShellCommand("am start -W -a android.settings.SETTINGS") },
    ) {
        startActivityAndWait()
    }

    @OptIn(ExperimentalMetricApi::class)
    private fun frames(
        mode: CompilationMode = CompilationMode.Partial(BaselineProfileMode.Require),
        before: MacrobenchmarkScope.() -> Unit = {},
        action: MacrobenchmarkScope.() -> Unit,
    ) = rule.measureRepeated(
        packageName = PACKAGE,
        // One long frame disappears in the percentiles, so the longest one on the main thread is measured too.
        metrics = listOf(FrameTimingMetric(), TraceSectionMetric("Choreographer#doFrame%", TraceSectionMetric.Mode.Max, "longestFrame")),
        compilationMode = mode,
        iterations = 8,
        // Start a fresh process each time, while uncompiled code is still interpreted. StartupMode.COLD
        // would kill it after this block. An emulator also compiles shaders again in each process, which
        // hides everything else, so the menus are opened once before they're measured.
        setupBlock = {
            killProcess()
            goHome()
            startActivityAndWait()
            before()
        },
        measureBlock = action,
    )
}
