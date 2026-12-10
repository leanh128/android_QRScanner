package com.vn.qrscanner.features.generator

import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.widget.ImageView
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.closeSoftKeyboard
import androidx.test.espresso.action.ViewActions.replaceText
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.vn.qrscanner.R
import kotlinx.coroutines.runBlocking
import me.dm7.barcodescanner.zxing.BarcodeDecoder
import org.hamcrest.Matchers.not
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The generator screen end to end: type, generate, and the image on screen and the file shared
 * scan back (with the app's own ML Kit decoder) to exactly the text typed. The banner uses
 * Google's test ad unit and is never touched.
 */
@RunWith(AndroidJUnit4::class)
class QrGeneratorFlowTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun generate(text: String) {
        onView(withId(R.id.et_content)).perform(replaceText(text), closeSoftKeyboard())
        onView(withId(R.id.btn_generate)).perform(click())
    }

    private fun ActivityScenario<QRGeneratorActivity>.shownCode(): Bitmap {
        var bitmap: Bitmap? = null
        onActivity { bitmap = (it.findViewById<ImageView>(R.id.imgQRCode).drawable as BitmapDrawable).bitmap }
        return bitmap!!
    }

    private fun scan(bitmap: Bitmap): List<String?> = runBlocking { BarcodeDecoder.decodeBitmapAll(bitmap).map { it.text } }

    @Test
    fun generatedCodeScansBackToTheText() {
        ActivityScenario.launch(QRGeneratorActivity::class.java).use { scenario ->
            generate("https://example.com/generated?id=42")
            onView(withId(R.id.imgQRCode)).check(matches(isDisplayed()))
            onView(withId(R.id.img_share)).check(matches(isDisplayed()))
            assertEquals(listOf("https://example.com/generated?id=42"), scan(scenario.shownCode()))
        }
    }

    @Test
    fun vietnameseAndJapaneseTextSurvive() {
        ActivityScenario.launch(QRGeneratorActivity::class.java).use { scenario ->
            generate("Xin chào Việt Nam – 日本語")
            assertEquals(listOf("Xin chào Việt Nam – 日本語"), scan(scenario.shownCode()))
        }
    }

    @Test
    fun sharedFileHoldsTheLatestCode() {
        ActivityScenario.launch(QRGeneratorActivity::class.java).use {
            generate("first")
            generate("second")
            val file = QrShareFile.file(context)
            assertTrue(file.exists())
            val saved = android.graphics.BitmapFactory.decodeFile(file.absolutePath)
            assertEquals(listOf("second"), scan(saved))
        }
    }

    @Test
    fun emptyTextShowsNoCode() {
        ActivityScenario.launch(QRGeneratorActivity::class.java).use {
            generate("   ")
            onView(withId(R.id.imgQRCode)).check(matches(not(isDisplayed())))
            onView(withId(R.id.img_share)).check(matches(not(isDisplayed())))
        }
    }

    @Test
    fun codeSurvivesRotation() {
        ActivityScenario.launch(QRGeneratorActivity::class.java).use { scenario ->
            generate("kept on rotation")
            scenario.recreate()
            onView(withId(R.id.imgQRCode)).check(matches(isDisplayed()))
            assertEquals(listOf("kept on rotation"), scan(scenario.shownCode()))
        }
    }
}
