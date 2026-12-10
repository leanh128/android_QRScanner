package com.vn.qrscanner.features.scanner

import android.Manifest
import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Rect
import android.net.Uri
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.Intents.intending
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import com.vn.qrscanner.R
import com.vn.qrscanner.features.scanner.ScanTestSupport.at
import com.vn.qrscanner.features.scanner.ScanTestSupport.resultItems
import com.vn.qrscanner.features.scanner.ScanTestSupport.resultScreenIntent
import com.vn.qrscanner.features.scanner.ScanTestSupport.resultTexts
import com.vn.qrscanner.features.scanner.ScanTestSupport.waitUntil
import com.vn.qrscanner.features.scanner.ScanTestSupport.whileFeeding
import com.vn.qrscanner.testimages.TestCode
import com.vn.qrscanner.testimages.TestScene
import com.vn.qrscanner.testimages.YuvFrames
import com.vn.qrscanner.testimages.toBitmap
import me.dm7.barcodescanner.core.CameraView
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * The scan screen end to end, from frames to the result screen. Generated frames go into
 * `ScanActivity.onPreviewFrame`, the entry CameraX uses, so the real viewfinder, motion sensor,
 * ML Kit, preview files and navigation are all exercised. Best run on an emulator started with
 * `-camera-back none -camera-front none`, so no emulated camera feeds frames of its own.
 */
@RunWith(AndroidJUnit4::class)
class ScanActivityFlowTest {

    @get:Rule
    val cameraPermission: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.CAMERA)

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Before
    fun setUp() = Intents.init()

    @After
    fun tearDown() {
        Intents.release()
        ScanTestSupport.finishAllActivities()
    }

    /** Launches the scanner and returns it with its viewfinder in frame coordinates. */
    private fun launchScanner(): Pair<ActivityScenario<ScanActivity>, Pair<ScanActivity, Rect>> {
        val scenario = ActivityScenario.launch(ScanActivity::class.java)
        var activity: ScanActivity? = null
        var area: Rect? = null
        assertTrue(waitUntil {
            scenario.onActivity {
                activity = it
                area = it.findViewById<CameraView>(R.id.scannerCamera)
                    .getFramingRectInPreview(TestScene.FRAME_WIDTH, TestScene.FRAME_HEIGHT)
            }
            area != null
        })
        return scenario to (activity!! to area!!)
    }

    @Test
    fun codesInTheViewfinderOpenTheResultScreen() {
        val (scenario, scanner) = launchScanner()
        val (activity, area) = scanner
        val moduleSize = maxOf(2, area.width() / 120)
        val (x1, y1) = area.at(0.3f, 0.3f)
        val (x2, y2) = area.at(0.7f, 0.3f)
        val (x3, y3) = area.at(0.5f, 0.72f)
        val scene = TestScene(TestScene.FRAME_WIDTH, TestScene.FRAME_HEIGHT)
            .place(TestCode.qr("https://example.com/flow"), x1, y1, moduleSize)
            .place(TestCode.qr("WIFI:S:Cafe;T:WPA;P:espresso1;;"), x2, y2, moduleSize)
            .place(TestCode.qr("Plain text note"), x3, y3, moduleSize)

        scenario.use {
            whileFeeding(YuvFrames.cameraFrame(scene), activity::onPreviewFrame) {
                assertTrue("result screen opened", waitUntil { resultScreenIntent() != null })
            }
            val intent = resultScreenIntent()!!
            assertEquals(
                setOf("https://example.com/flow", "WIFI:S:Cafe;T:WPA;P:espresso1;;", "Plain text note"),
                intent.resultTexts().toSet()
            )
            assertTrue("previews saved", intent.resultItems().all { it.previewPath?.let(::File)?.exists() == true })
            waitUntil { runCatching { onView(withId(R.id.tvPageIndicator)).check(matches(withText("1 / 3"))) }.isSuccess }
            onView(withId(R.id.tvPageIndicator)).check(matches(withText("1 / 3")))
            onView(withId(R.id.pager)).check(matches(isDisplayed()))
        }
    }

    @Test
    fun blurryViewNeverOpensTheResultScreen() {
        val (scenario, scanner) = launchScanner()
        val (activity, area) = scanner
        val (x, y) = area.at(0.5f, 0.5f)
        val scene = TestScene(TestScene.FRAME_WIDTH, TestScene.FRAME_HEIGHT)
            .place(TestCode.qr("out of focus"), x, y, moduleSize = maxOf(3, area.width() / 60))
            .blur(radius = 10)

        scenario.use {
            whileFeeding(YuvFrames.cameraFrame(scene), activity::onPreviewFrame) {
                assertTrue(!waitUntil(timeoutMs = 3_000) { resultScreenIntent() != null })
            }
            assertNull(resultScreenIntent())
        }
    }

    @Test
    fun codeOutsideTheViewfinderIsIgnored() {
        val (scenario, scanner) = launchScanner()
        val (activity, area) = scanner
        val below = minOf(TestScene.FRAME_HEIGHT - 80, area.bottom + 120)
        val scene = TestScene(TestScene.FRAME_WIDTH, TestScene.FRAME_HEIGHT)
            .place(TestCode.qr("not aimed at"), area.centerX(), below, moduleSize = 3)
            .noise(50) // texture inside the viewfinder, so frames are sharp enough to decode

        scenario.use {
            whileFeeding(YuvFrames.cameraFrame(scene), activity::onPreviewFrame) {
                assertTrue(!waitUntil(timeoutMs = 3_000) { resultScreenIntent() != null })
            }
        }
    }

    @Test
    fun pictureFromTheGalleryOpensTheResultScreen() {
        // Bigger than 1280 px, so it is scaled down like a photo. The barcode is printed large:
        // a small one next to a QR code can be missed by ML Kit after scaling (backlog B19).
        val picture = TestScene(1200, 1600)
            .place(TestCode.qr("from the gallery"), centerX = 400, centerY = 450, moduleSize = 8)
            .place(TestCode.ean13("5901234123457"), centerX = 600, centerY = 1150, moduleSize = 7, barHeight = 300)
        stubGalleryPick(picture.toBitmap())

        ActivityScenario.launch(ScanActivity::class.java).use {
            onView(withId(R.id.btnGallery)).perform(click())
            assertTrue("result screen opened", waitUntil { resultScreenIntent() != null })
            assertEquals(setOf("from the gallery", "5901234123457"), resultScreenIntent()!!.resultTexts().toSet())
        }
    }

    @Test
    fun galleryPictureWithoutCodeStaysOnTheScanner() {
        stubGalleryPick(TestScene(800, 600).noise(40).toBitmap())

        ActivityScenario.launch(ScanActivity::class.java).use { scenario ->
            onView(withId(R.id.btnGallery)).perform(click())
            assertTrue(!waitUntil(timeoutMs = 3_000) { resultScreenIntent() != null })
            var stillScanning = false
            scenario.onActivity { stillScanning = !it.isFinishing }
            assertTrue(stillScanning)
            onView(withId(R.id.btnGallery)).check(matches(isDisplayed()))
        }
    }

    @Test
    fun cancellingThePickerKeepsScanning() {
        intending(hasAction(Intent.ACTION_GET_CONTENT))
            .respondWith(Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null))
        val (scenario, scanner) = launchScanner()
        val (activity, area) = scanner
        val (x, y) = area.at(0.5f, 0.5f)
        val scene = TestScene(TestScene.FRAME_WIDTH, TestScene.FRAME_HEIGHT)
            .place(TestCode.qr("after cancel"), x, y, moduleSize = maxOf(3, area.width() / 60))

        scenario.use {
            onView(withId(R.id.btnGallery)).perform(click())
            whileFeeding(YuvFrames.cameraFrame(scene), activity::onPreviewFrame) {
                assertTrue("camera scanning resumed", waitUntil { resultScreenIntent() != null })
            }
            assertEquals(listOf("after cancel"), resultScreenIntent()!!.resultTexts())
        }
    }

    /** Makes the gallery picker return [picture] (saved in the app's cache) without showing UI. */
    private fun stubGalleryPick(picture: Bitmap) {
        val file = File(context.cacheDir, "gallery_pick.png")
        file.outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
        intending(hasAction(Intent.ACTION_GET_CONTENT)).respondWith(
            Instrumentation.ActivityResult(Activity.RESULT_OK, Intent().setData(Uri.fromFile(file)))
        )
    }
}
