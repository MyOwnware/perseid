package app.myownware.perseid.benchmark

import android.content.Intent
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.After
import org.junit.Rule
import org.junit.Test

class PerseidBenchmark {
    @get:Rule val benchmark = MacrobenchmarkRule()
    private var hasFixture = false

    @After
    fun removeLibraryFixture() {
        if (!hasFixture) return
        val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        device.executeShellCommand("am start -W -f 0x10008000 --ez cleanup true -n $FIXTURE")
        check(device.wait(Until.hasObject(By.text("Library fixture removed")), WAIT_MILLIS))
    }

    @Test
    fun coldStart() =
        benchmark.measureRepeated(
            packageName = TARGET,
            metrics = listOf(StartupTimingMetric()),
            compilationMode = CompilationMode.None(),
            startupMode = StartupMode.COLD,
            iterations = 12,
            setupBlock = { pressHome() },
        ) {
            startActivityAndWait()
        }

    @Test
    fun libraryScroll() =
        benchmark.measureRepeated(
            packageName = TARGET,
            metrics = listOf(FrameTimingMetric()),
            compilationMode = CompilationMode.None(),
            iterations = 5,
            setupBlock = {
                hasFixture = true
                startActivityAndWait(
                    Intent()
                        .setClassName(TARGET, FIXTURE.substringAfter('/'))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
                )
                check(device.wait(Until.hasObject(By.text("Library fixture ready")), WAIT_MILLIS))
                startActivityAndWait(Intent().setClassName(TARGET, "$NAMESPACE.MainActivity"))
                device.wait(Until.findObject(By.text("Library")), WAIT_MILLIS).click()
                check(device.wait(Until.hasObject(By.textStartsWith("Benchmark clip")), WAIT_MILLIS))
            },
        ) {
            val center = device.displayWidth / 2
            val height = device.displayHeight
            repeat(SWIPE_COUNT) {
                device.swipe(center, (height * SWIPE_START).toInt(), center, (height * SWIPE_END).toInt(), SWIPE_STEPS)
                device.waitForIdle()
            }
        }

    private companion object {
        const val NAMESPACE = "app.myownware.perseid"
        const val TARGET = "$NAMESPACE.qualitybenchmark"
        const val FIXTURE = "$TARGET/$NAMESPACE.benchmark.LibraryFixtureActivity"
        const val SWIPE_COUNT = 4
        const val SWIPE_START = 0.75
        const val SWIPE_END = 0.33
        const val SWIPE_STEPS = 24
        const val WAIT_MILLIS = 10_000L
    }
}
