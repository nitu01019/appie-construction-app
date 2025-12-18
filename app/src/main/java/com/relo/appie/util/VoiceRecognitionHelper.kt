package com.relo.appie.util

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import java.util.Locale

/**
 * Voice Recognition Helper - parses voice commands for accounting
 * Supported commands:
 * - "today expenses {amount}"
 * - "today income {amount}"
 */
class VoiceRecognitionHelper(
    private val context: Context,
    private val onResult: (VoiceCommand) -> Unit,
    private val onError: (String) -> Unit,
    private val onListening: (Boolean) -> Unit
) {
    private var speechRecognizer: SpeechRecognizer? = null
    
    fun startListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onError("Speech recognition not available")
            return
        }
        
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    onListening(true)
                }
                
                override fun onBeginningOfSpeech() {}
                
                override fun onRmsChanged(rmsdB: Float) {}
                
                override fun onBufferReceived(buffer: ByteArray?) {}
                
                override fun onEndOfSpeech() {
                    onListening(false)
                }
                
                override fun onError(error: Int) {
                    onListening(false)
                    val message = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH -> "No speech recognized. Try again."
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech heard. Try again."
                        SpeechRecognizer.ERROR_AUDIO -> "Audio recording error"
                        SpeechRecognizer.ERROR_NETWORK -> "Network error"
                        else -> "Speech recognition error"
                    }
                    onError(message)
                }
                
                override fun onResults(results: Bundle?) {
                    onListening(false)
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    if (!matches.isNullOrEmpty()) {
                        val command = parseCommand(matches[0])
                        onResult(command)
                    } else {
                        onError("Could not understand. Try again.")
                    }
                }
                
                override fun onPartialResults(partialResults: Bundle?) {}
                
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }
        
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        }
        
        speechRecognizer?.startListening(intent)
    }
    
    fun stopListening() {
        speechRecognizer?.stopListening()
        speechRecognizer?.destroy()
        speechRecognizer = null
        onListening(false)
    }
    
    /**
     * Parse voice input to extract command type and amount
     */
    private fun parseCommand(input: String): VoiceCommand {
        val normalized = input.lowercase().trim()
        
        // Check for "today expenses" pattern
        if (normalized.contains("today") && 
            (normalized.contains("expense") || normalized.contains("expenses") || normalized.contains("खर्चा") || normalized.contains("खर्च"))) {
            val amount = extractAmount(normalized)
            return if (amount != null) {
                VoiceCommand.AddExpense(amount)
            } else {
                VoiceCommand.Unclear("Expense amount not understood: $input")
            }
        }
        
        // Check for "today income" pattern
        if (normalized.contains("today") && 
            (normalized.contains("income") || normalized.contains("आमदनी") || normalized.contains("आय"))) {
            val amount = extractAmount(normalized)
            return if (amount != null) {
                VoiceCommand.AddIncome(amount)
            } else {
                VoiceCommand.Unclear("Income amount not understood: $input")
            }
        }
        
        return VoiceCommand.Unknown(input)
    }
    
    /**
     * Extract numeric amount from voice text
     */
    private fun extractAmount(text: String): Double? {
        // Look for numbers in the text
        val numberRegex = Regex("""\d+\.?\d*""")
        val match = numberRegex.find(text)
        return match?.value?.toDoubleOrNull()
    }
    
    fun destroy() {
        speechRecognizer?.destroy()
        speechRecognizer = null
    }
}

/**
 * Voice command result types
 */
sealed class VoiceCommand {
    data class AddExpense(val amount: Double) : VoiceCommand()
    data class AddIncome(val amount: Double) : VoiceCommand()
    data class Unclear(val message: String) : VoiceCommand()
    data class Unknown(val rawInput: String) : VoiceCommand()
}
