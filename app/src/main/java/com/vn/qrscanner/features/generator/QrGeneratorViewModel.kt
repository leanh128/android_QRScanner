package com.vn.qrscanner.features.generator

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow

/** What the generator screen shows: the latest code, kept across rotation. Null before the first. */
data class GeneratorUiState(val qrImage: Bitmap? = null)

sealed interface GeneratorEvent {
    /** Nothing to encode: tell the user. */
    object EmptyContent : GeneratorEvent

    /** The text cannot be put in a QR code (too long). */
    object GenerationFailed : GeneratorEvent

    /** The same text was generated already: only close the keyboard. */
    object HideKeyboard : GeneratorEvent

    /** A new code is in [GeneratorUiState.qrImage]: save it for sharing, close the keyboard, scroll to it. */
    object CodeGenerated : GeneratorEvent
}

/** The generator's decisions; the activity only draws state and carries out events. */
class QrGeneratorViewModel(
    private val renderer: QrImageRenderer = QrImageRenderer()
) : ViewModel() {

    private val _uiState = MutableStateFlow(GeneratorUiState())
    val uiState: StateFlow<GeneratorUiState> = _uiState

    private val _events = Channel<GeneratorEvent>(Channel.BUFFERED)
    val events: Flow<GeneratorEvent> = _events.receiveAsFlow()

    private var lastContent: String? = null

    /** The user tapped Generate with [text] in the field. */
    fun onGenerateClick(text: String) {
        val content = text.trim()
        val event = when {
            content.isEmpty() -> GeneratorEvent.EmptyContent
            content == lastContent -> GeneratorEvent.HideKeyboard
            else -> generate(content)
        }
        _events.trySend(event)
    }

    private fun generate(content: String): GeneratorEvent {
        val image = renderer.render(content) ?: return GeneratorEvent.GenerationFailed
        lastContent = content
        _uiState.value = GeneratorUiState(image)
        return GeneratorEvent.CodeGenerated
    }
}
