package com.example.core

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/**
 * Lightweight wrapper around Android's native [TextToSpeech] for zero-dependency Read Aloud
 * with automatic Arabic / English language detection and long-text chunking.
 */
class PdfReadAloudController(context: Context) {

    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    private var isReady = false
    private var pendingText: String? = null

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private fun ensureInitialized() {
        if (tts != null) return
        tts = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                isReady = true
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _isSpeaking.value = true
                    }

                    override fun onDone(utteranceId: String?) {
                        if (utteranceId == LAST_CHUNK_ID) {
                            _isSpeaking.value = false
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _isSpeaking.value = false
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        _isSpeaking.value = false
                    }
                })
                pendingText?.let { text ->
                    pendingText = null
                    speakInternal(text)
                }
            } else {
                isReady = false
                _isSpeaking.value = false
            }
        }
    }

    fun speak(text: String) {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) {
            stop()
            return
        }
        ensureInitialized()
        if (!isReady) {
            pendingText = cleaned
            _isSpeaking.value = true
            return
        }
        speakInternal(cleaned)
    }

    private fun speakInternal(cleaned: String) {
        val engine = tts ?: return
        val locale = if (containsArabic(cleaned)) Locale.forLanguageTag("ar") else Locale.US
        runCatching { engine.language = locale }

        val maxLen = TextToSpeech.getMaxSpeechInputLength().coerceIn(500, 3500)
        val chunks = chunkText(cleaned, maxLen)
        if (chunks.isEmpty()) return

        _isSpeaking.value = true
        chunks.forEachIndexed { idx, chunk ->
            val queueMode = if (idx == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            val utteranceId = if (idx == chunks.lastIndex) LAST_CHUNK_ID else "chunk_$idx"
            engine.speak(chunk, queueMode, null, utteranceId)
        }
    }

    fun stop() {
        pendingText = null
        runCatching { tts?.stop() }
        _isSpeaking.value = false
    }

    fun shutdown() {
        pendingText = null
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        isReady = false
        _isSpeaking.value = false
    }

    private fun containsArabic(text: String): Boolean {
        var arabicCount = 0
        var latinCount = 0
        for (ch in text) {
            when (Character.getDirectionality(ch)) {
                Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC -> arabicCount++
                Character.DIRECTIONALITY_LEFT_TO_RIGHT -> if (ch.isLetter()) latinCount++
            }
            if (arabicCount >= 12) return true
        }
        return arabicCount > latinCount
    }

    private fun chunkText(text: String, maxChunkSize: Int): List<String> {
        if (text.length <= maxChunkSize) return listOf(text)
        val result = mutableListOf<String>()
        var start = 0
        while (start < text.length) {
            var end = (start + maxChunkSize).coerceAtMost(text.length)
            if (end < text.length) {
                val breakIdx = text.lastIndexOfAny(charArrayOf('.', '\n', '؟', '!', ' '), end)
                if (breakIdx > start + maxChunkSize / 2) {
                    end = breakIdx + 1
                }
            }
            val piece = text.substring(start, end).trim()
            if (piece.isNotEmpty()) result.add(piece)
            start = end
        }
        return result
    }

    companion object {
        private const val LAST_CHUNK_ID = "kras_tts_last"
    }
}
