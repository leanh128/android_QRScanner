package com.vn.qrscanner.features.generator

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class QrGeneratorViewModelTest {

    private val vm = QrGeneratorViewModel()

    private fun nextEvent(): GeneratorEvent = runBlocking { vm.events.first() }

    @Test
    fun emptyOrBlankTextGeneratesNothing() {
        vm.onGenerateClick("")
        assertEquals(GeneratorEvent.EmptyContent, nextEvent())
        vm.onGenerateClick("   \n ")
        assertEquals(GeneratorEvent.EmptyContent, nextEvent())
        assertNull(vm.uiState.value.qrImage)
    }

    @Test
    fun newTextGeneratesACode() {
        vm.onGenerateClick("  hello  ")
        assertEquals(GeneratorEvent.CodeGenerated, nextEvent())
        assertNotNull(vm.uiState.value.qrImage)
    }

    @Test
    fun sameTextAgainOnlyClosesTheKeyboard() {
        vm.onGenerateClick("hello")
        nextEvent()
        val first = vm.uiState.value.qrImage

        vm.onGenerateClick("hello ")
        assertEquals(GeneratorEvent.HideKeyboard, nextEvent())
        assertSame(first, vm.uiState.value.qrImage)
    }

    @Test
    fun otherTextReplacesTheCode() {
        vm.onGenerateClick("one")
        nextEvent()
        val first = vm.uiState.value.qrImage

        vm.onGenerateClick("two")
        assertEquals(GeneratorEvent.CodeGenerated, nextEvent())
        assertNotSame(first, vm.uiState.value.qrImage)
    }

    @Test
    fun tooLongTextFailsAndKeepsThePreviousCode() {
        vm.onGenerateClick("short")
        nextEvent()
        val first = vm.uiState.value.qrImage

        vm.onGenerateClick("x".repeat(5_000))
        assertEquals(GeneratorEvent.GenerationFailed, nextEvent())
        assertSame(first, vm.uiState.value.qrImage)
    }
}
