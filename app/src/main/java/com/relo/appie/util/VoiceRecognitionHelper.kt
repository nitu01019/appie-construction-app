package com.relo.appie.util

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import java.util.Locale

/**
 * Voice Recognition Helper - Uses on-device NLP for command parsing
 * 
 * Supported commands:
 * - Reminders: "Raju ko 500 dene hain", "Take 500 from Mohan"
 * - Expenses: "500 kharch kiya chai pe", "spent 200 on food"  
 * - Income: "1000 mila Raju se", "earned 500 from client"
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
                        SpeechRecognizer.ERROR_NO_MATCH -> "कुछ समझ नहीं आया। फिर से कोशिश करें। / No speech recognized. Try again."
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "आवाज़ नहीं सुनाई दी। फिर बोलें। / No speech heard. Try again."
                        SpeechRecognizer.ERROR_AUDIO -> "माइक्रोफ़ोन की समस्या / Audio recording error"
                        SpeechRecognizer.ERROR_NETWORK -> "इंटरनेट की समस्या / Network error"
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "माइक्रोफ़ोन की अनुमति दें / Grant microphone permission"
                        else -> "आवाज़ पहचान में समस्या / Speech recognition error (${error})"
                    }
                    android.util.Log.e("VoiceHelper", "Speech error: $error - $message")
                    onError(message)
                }
                
                override fun onResults(results: Bundle?) {
                    onListening(false)
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    if (!matches.isNullOrEmpty()) {
                        // Log all recognized options
                        android.util.Log.d("VoiceHelper", "Recognized: ${matches.joinToString(", ")}")
                        
                        // Try to parse the best match
                        val command = parseCommand(matches[0])
                        onResult(command)
                    } else {
                        onError("कुछ सुनाई नहीं दिया। फिर से बोलें। / Could not hear. Try again.")
                    }
                }
                
                override fun onPartialResults(partialResults: Bundle?) {
                    // Show what's being recognized in real-time
                    val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    if (!matches.isNullOrEmpty()) {
                        android.util.Log.d("VoiceHelper", "Partial: ${matches[0]}")
                    }
                }
                
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }
        
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            
            // Support both Hindi and English
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "hi-IN")
            putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, false)
            
            // Allow more time for speech
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 5000L)
            
            // Get multiple results for better accuracy
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            
            // Better recognition
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false)
            
            // Hints
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Bolo / Speak now")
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
     * Parse voice input using on-device NLP Brain
     * No API calls - completely offline!
     */
    private fun parseCommand(input: String): VoiceCommand {
        android.util.Log.d("VoiceHelper", "Parsing: $input")
        
        // Use our on-device NLP parser
        val result = MultiLanguageNLPParser.parseCommand(input)
        
        return when (result) {
            is MultiLanguageNLPParser.ParseResult.Reminder -> {
                android.util.Log.d("VoiceHelper", "Detected REMINDER: ${result.data}")
                VoiceCommand.CreateReminder(result.data)
            }
            
            is MultiLanguageNLPParser.ParseResult.Expense -> {
                android.util.Log.d("VoiceHelper", "Detected EXPENSE: ${result.data}")
                VoiceCommand.AddExpense(result.data.amount, result.data.description)
            }
            
            is MultiLanguageNLPParser.ParseResult.Income -> {
                android.util.Log.d("VoiceHelper", "Detected INCOME: ${result.data}")
                VoiceCommand.AddIncome(result.data.amount, result.data.description)
            }
            
            is MultiLanguageNLPParser.ParseResult.Unclear -> {
                android.util.Log.d("VoiceHelper", "UNCLEAR: ${result.reason}")
                VoiceCommand.Unclear(result.reason)
            }
            
            is MultiLanguageNLPParser.ParseResult.Unknown -> {
                android.util.Log.d("VoiceHelper", "UNKNOWN command: $input")
                VoiceCommand.Unknown(input)
            }
        }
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
    data class AddExpense(val amount: Double, val description: String? = null) : VoiceCommand()
    data class AddIncome(val amount: Double, val description: String? = null) : VoiceCommand()
    data class CreateReminder(val reminderData: MultiLanguageNLPParser.ParsedReminder) : VoiceCommand()
    data class Unclear(val message: String) : VoiceCommand()
    data class Unknown(val rawInput: String) : VoiceCommand()
}
