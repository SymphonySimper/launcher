package com.symphonysimper.launcher.baselineprofile

import android.os.SystemClock
import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.ExperimentalMetricApi
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.MemoryUsageMetric
import androidx.benchmark.macro.Metric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.TraceSectionMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val LOADING = 4_000L
private const val SEARCHING = 1_500L
private const val SHORTCUTS = 20
private const val UPDATING = 2_000L
private const val MADE_UP_APP = "com.example.fake0"

@OptIn(ExperimentalMetricApi::class)
@RunWith(AndroidJUnit4::class)
class LauncherBenchmarks {
    @get:Rule
    val rule = MacrobenchmarkRule()

    companion object {
        @BeforeClass
        @JvmStatic
        fun setUp() {
            turnOnContactSearch()
            pinShortcuts(SHORTCUTS)
        }
    }

    @Test fun startupNoProfile() = startup(CompilationMode.None())
    @Test fun startupProfile() = startup(CompilationMode.Partial(BaselineProfileMode.Require))
    @Test fun openDrawerNoProfile() = frames(CompilationMode.None()) { openDrawer() }
    @Test fun openDrawerProfile() = frames { openDrawer() }
    @Test fun scrollDrawerProfile() = frames(before = { openDrawer() }) { scrollDrawer() }
    @Test fun appMenuProfile() = frames(before = { openDrawer(); repeat(2) { openAndCloseAppMenu() } }) { openAndCloseAppMenu() }
    @Test fun homeMenuProfile() = frames(before = { openHomeMenu() }) { openHomeMenu() }
    @Test fun firstLetterProfile() = frames(before = { openSearch(); findContacts(); clearSearch() }) { findContacts() }
    @Test fun wholeWordProfile() = frames(before = { openSearch(); findContacts("kumar"); clearSearch() }) { findContacts("kumar") }

    // An update that changes nothing on the screen draws no frame, and FrameTimingMetric fails without one.
    @Test fun appUpdateProfile() = afterStart(
        listOf(TraceSectionMetric("Recomposer:recompose", TraceSectionMetric.Mode.Sum, "recompose")),
        before = { openDrawer(); updateAnApp() },
    ) { updateAnApp() }

    private fun MacrobenchmarkScope.updateAnApp() {
        val apk = device.executeShellCommand("pm path $MADE_UP_APP").trim().removePrefix("package:")
        val installed = device.executeShellCommand("pm install -r $apk")
        check("Success" in installed) { "The app didn't update: $installed" }
        SystemClock.sleep(UPDATING)
    }

    private fun MacrobenchmarkScope.findContacts(query: String = "k") {
        enter(query)
        // waitForIdle returns at once when the screen was still before the letter, which is too early for results.
        SystemClock.sleep(SEARCHING)
        check(device.hasObject(By.descStartsWith("Call "))) { "The search found no contacts" }
    }

    private fun MacrobenchmarkScope.clearSearch() {
        enter("")
        SystemClock.sleep(SEARCHING)
    }

    private fun startup(mode: CompilationMode) = rule.measureRepeated(
        packageName = PACKAGE,
        metrics = listOf(
            StartupTimingMetric(),
            ReadyMetric("contacts", "contactsReady"),
            ReadyMetric("apps", "iconsReady"),
            MemoryUsageMetric(MemoryUsageMetric.Mode.Last),
            MemoryUsageMetric(MemoryUsageMetric.Mode.Max, listOf(MemoryUsageMetric.SubMetric.RssAnon)),
        ),
        compilationMode = mode,
        startupMode = StartupMode.COLD,
        iterations = 8,
        // Home would start the launcher before the cold start, so start from Settings.
        setupBlock = { device.executeShellCommand("am start -W -a android.settings.SETTINGS") },
    ) {
        startActivityAndWait()
        // Contacts and the last icons finish loading after the first frame.
        SystemClock.sleep(LOADING)
    }

    private fun frames(
        mode: CompilationMode = CompilationMode.Partial(BaselineProfileMode.Require),
        before: MacrobenchmarkScope.() -> Unit = {},
        action: MacrobenchmarkScope.() -> Unit,
    ) = afterStart(
        // One long frame disappears in the percentiles, so the longest one on the main thread is measured too.
        // It also waits for the emulator's slow graphics. Recomposing runs only our code, including the search.
        listOf(
            FrameTimingMetric(),
            TraceSectionMetric("Choreographer#doFrame%", TraceSectionMetric.Mode.Max, "longestFrame"),
            TraceSectionMetric("Recomposer:recompose", TraceSectionMetric.Mode.Max, "longestRecompose"),
        ),
        mode,
        before,
        action,
    )

    private fun afterStart(
        metrics: List<Metric>,
        mode: CompilationMode = CompilationMode.Partial(BaselineProfileMode.Require),
        before: MacrobenchmarkScope.() -> Unit,
        action: MacrobenchmarkScope.() -> Unit,
    ) = rule.measureRepeated(
        packageName = PACKAGE,
        metrics = metrics,
        compilationMode = mode,
        iterations = 8,
        // Start a fresh process each time, while uncompiled code is still interpreted. StartupMode.COLD
        // would kill it after this block. An emulator also compiles shaders again in each process, which
        // hides everything else, so the menus and search are used before they're measured. The app menu needs a
        // second shader when it opens again, so it opens twice.
        setupBlock = {
            killProcess()
            goHome()
            startActivityAndWait()
            before()
        },
        measureBlock = action,
    )
}
