package com.symphonysimper.launcher.baselineprofile

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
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
    @Test fun drawerNoProfile() = drawer(CompilationMode.None())
    @Test fun drawerProfile() = drawer(CompilationMode.Partial(BaselineProfileMode.Require))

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

    private fun drawer(mode: CompilationMode) = rule.measureRepeated(
        packageName = PACKAGE,
        metrics = listOf(FrameTimingMetric()),
        compilationMode = mode,
        iterations = 8,
        // Start a fresh process each time. Then this is the first drawer open after the launcher
        // starts, while uncompiled code is still interpreted. StartupMode.COLD would kill it after
        // this block.
        setupBlock = {
            killProcess()
            goHome()
            startActivityAndWait()
        },
    ) {
        openAndScrollDrawer()
    }
}
