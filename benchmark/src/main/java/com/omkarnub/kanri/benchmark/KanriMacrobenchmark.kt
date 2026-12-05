package com.omkarnub.kanri.benchmark

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class KanriMacrobenchmark {

    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    @Test
    fun startupColdBaseline() = startup(CompilationMode.None())

    @Test
    fun startupColdCompiled() = startup(CompilationMode.Partial())

    private fun startup(compilationMode: CompilationMode) = benchmarkRule.measureRepeated(
        packageName = TARGET_PACKAGE,
        metrics = listOf(StartupTimingMetric()),
        iterations = 3,
        startupMode = StartupMode.COLD,
        compilationMode = compilationMode
    ) {
        pressHome()
        startActivityAndWait()
        device.waitForIdle()
    }

    @Test
    fun criticalUserJourneysFrameTiming() = benchmarkRule.measureRepeated(
        packageName = TARGET_PACKAGE,
        metrics = listOf(FrameTimingMetric()),
        iterations = 3,
        startupMode = null,
        compilationMode = CompilationMode.Partial(),
        setupBlock = {
            if (!isAppStarted) {
                pressHome()
                startActivityAndWait()
                device.waitForIdle()
                dismissOnboardingIfPresent()
                isAppStarted = true
            }
        }
    ) {
        // 1. Scroll Home screen
        val scroller = device.findObject(By.scrollable(true))
        if (scroller != null) {
            scroller.setGestureMargin(device.displayWidth / 5)
            scroller.fling(Direction.DOWN)
            device.waitForIdle()
            scroller.fling(Direction.UP)
            device.waitForIdle()
        }

        // 2. Switch tabs via the floating dock (Insights / Lend & Borrow / Goals / Home)
        tapIfFound("Insights")
        tapIfFound("Lend & Borrow")
        tapIfFound("Home")

        // 3. Open Search/Filter if visible on Home
        val searchObj = device.findObject(By.desc("Search")) ?: device.findObject(By.textContains("Search"))
        if (searchObj != null) {
            searchObj.click()
            device.waitForIdle()
            device.findObject(By.scrollable(true))?.apply {
                setGestureMargin(device.displayWidth / 5)
                fling(Direction.DOWN)
            }
            device.pressBack()
            device.waitForIdle()
        }

        // 4. Open Add-Expense flow if dock FAB is reachable
        val addFab = device.findObject(By.desc("Add")) ?: device.findObject(By.descContains("Add"))
        if (addFab != null) {
            addFab.click()
            device.waitForIdle()
            tapIfFound("Expense")
            device.pressBack()
            device.waitForIdle()
        }
    }

    private fun androidx.benchmark.macro.MacrobenchmarkScope.dismissOnboardingIfPresent() {
        val getStarted = device.wait(Until.findObject(By.textContains("Get Started")), 1_500L)
        if (getStarted != null) {
            // Leave onboarding gracefully if first launch; startup benchmark still captures initial activity timing.
            device.waitForIdle()
        }
    }

    private fun androidx.benchmark.macro.MacrobenchmarkScope.tapIfFound(label: String) {
        val node = device.findObject(By.text(label)) ?: device.findObject(By.desc(label))
        if (node != null) {
            node.click()
            device.waitForIdle()
        }
    }

    companion object {
        private const val TARGET_PACKAGE = "com.omkarnub.kanri"
        private var isAppStarted = false
    }
}
