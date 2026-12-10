package com.vn.qrscanner.features.scanner

import android.content.Intent
import android.graphics.Rect
import android.os.Build
import android.os.SystemClock
import androidx.test.espresso.intent.Intents
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import com.vn.qrscanner.features.scanner.result.ScanResultsViewModel
import me.dm7.barcodescanner.core.CameraFrame
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/** Shared helpers for the instrumented scanner tests. */
object ScanTestSupport {

    /** Frames the camera would deliver per second. */
    private const val FRAME_INTERVAL_MS = 33L

    /** Polls [condition] until it is true or [timeoutMs] passes; returns its last value. */
    fun waitUntil(timeoutMs: Long = 10_000, condition: () -> Boolean): Boolean {
        val end = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < end) {
            if (condition()) return true
            Thread.sleep(50)
        }
        return condition()
    }

    /**
     * Hands [frame] to [onFrame] at camera speed on a background thread (like CameraX's analysis
     * thread) while [block] runs; stops when it returns.
     */
    fun <T> whileFeeding(frame: CameraFrame, onFrame: (CameraFrame) -> Unit, block: () -> T): T {
        val running = AtomicBoolean(true)
        val feeder = thread(name = "fake-camera") {
            while (running.get()) {
                onFrame(frame)
                Thread.sleep(FRAME_INTERVAL_MS)
            }
        }
        try {
            return block()
        } finally {
            running.set(false)
            feeder.join()
        }
    }

    /** Closes every screen a test left open (the result screen outlives the scanner's scenario). */
    fun finishAllActivities() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val monitor = ActivityLifecycleMonitorRegistry.getInstance()
            listOf(Stage.RESUMED, Stage.PAUSED, Stage.STOPPED, Stage.STARTED, Stage.CREATED)
                .flatMap { monitor.getActivitiesInStage(it) }
                .forEach { it.finish() }
        }
    }

    /** The intent that opened the result screen, if any (needs `Intents.init()`). */
    fun resultScreenIntent(): Intent? =
        Intents.getIntents().lastOrNull { it.component?.className == ScanResultActivity::class.java.name }

    /** The scanned texts the result screen was opened with. */
    fun Intent.resultTexts(): List<String> = resultItems().map { it.result }

    fun Intent.resultItems(): List<ScanResultItem> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getParcelableArrayListExtra(ScanResultsViewModel.ARG_RESULTS, ScanResultItem::class.java).orEmpty()
        } else {
            @Suppress("DEPRECATION")
            getParcelableArrayListExtra<ScanResultItem>(ScanResultsViewModel.ARG_RESULTS).orEmpty()
        }

    /** Centre of [area] shifted by a fraction of its size, to place codes inside the viewfinder. */
    fun Rect.at(fractionX: Float, fractionY: Float): Pair<Int, Int> =
        (left + width() * fractionX).toInt() to (top + height() * fractionY).toInt()
}
