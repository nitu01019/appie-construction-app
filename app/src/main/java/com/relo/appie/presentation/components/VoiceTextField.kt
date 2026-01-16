package com.relo.appie.presentation.components

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.relo.appie.util.IndianNumberParser
import java.util.Locale

/**
 * Voice-enabled TextField with built-in mic button
 * 
 * Features:
 * - Mic button inside the field
 * - Hindi to English transliteration (speaks Hindi, writes in English)
 * - Number parsing (5 lakh → 500000)
 * - Fallback system if recognition fails
 * - Works for any field type (text, number, amount)
 */
@OptIn(ExperimentalPermissionsApi::class, ExperimentalMaterial3Api::class)
@Composable
fun VoiceTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    leadingIcon: @Composable (() -> Unit)? = null,
    isAmountField: Boolean = false,
    isPhoneField: Boolean = false,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    enabled: Boolean = true,
    isError: Boolean = false,
    supportingText: @Composable (() -> Unit)? = null
) {
    val context = LocalContext.current
    var isListening by remember { mutableStateOf(false) }
    var showPermissionDialog by remember { mutableStateOf(false) }
    
    // Microphone permission
    val micPermission = rememberPermissionState(Manifest.permission.RECORD_AUDIO)
    
    // Animation for listening state
    val pulseAnim = rememberInfiniteTransition(label = "pulse")
    val scale by pulseAnim.animateFloat(
        initialValue = 1f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(500),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scale"
    )
    
    val micColor by animateColorAsState(
        targetValue = if (isListening) Color(0xFFE53935) else MaterialTheme.colorScheme.primary,
        label = "micColor"
    )
    
    // Speech recognizer
    val speechRecognizer = remember { mutableStateOf<SpeechRecognizer?>(null) }
    
    // Cleanup on dispose
    DisposableEffect(Unit) {
        onDispose {
            speechRecognizer.value?.destroy()
        }
    }
    
    fun startListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            android.util.Log.e("VoiceTextField", "Speech recognition not available")
            return
        }
        
        speechRecognizer.value?.destroy()
        speechRecognizer.value = SpeechRecognizer.createSpeechRecognizer(context).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    isListening = true
                }
                
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                
                override fun onEndOfSpeech() {
                    isListening = false
                }
                
                override fun onError(error: Int) {
                    isListening = false
                    android.util.Log.e("VoiceTextField", "Speech error: $error")
                }
                
                override fun onResults(results: Bundle?) {
                    isListening = false
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    if (!matches.isNullOrEmpty()) {
                        val spokenText = matches[0]
                        android.util.Log.d("VoiceTextField", "Recognized: $spokenText")
                        
                        // Process based on field type
                        val processedValue = when {
                            isAmountField -> {
                                // Try to parse as amount (5 lakh → 500000)
                                val amount = IndianNumberParser.parseAmount(spokenText)
                                if (amount != null) {
                                    String.format(Locale.US, "%.0f", amount)
                                } else {
                                    // Fallback: transliterate Hindi to English
                                    transliterateHindiToEnglish(spokenText)
                                }
                            }
                            isPhoneField -> {
                                // Extract only digits
                                spokenText.replace(Regex("[^0-9]"), "")
                            }
                            else -> {
                                // Regular text: transliterate Hindi to English
                                transliterateHindiToEnglish(spokenText)
                            }
                        }
                        
                        onValueChange(processedValue)
                    }
                }
                
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }
        
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            // Support both Hindi and English
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "hi-IN")
            putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, false)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            // Allow more time
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L)
        }
        
        speechRecognizer.value?.startListening(intent)
    }
    
    fun stopListening() {
        speechRecognizer.value?.stopListening()
        isListening = false
    }
    
    // Permission dialog
    if (showPermissionDialog) {
        AlertDialog(
            onDismissRequest = { showPermissionDialog = false },
            icon = { Icon(Icons.Default.Mic, contentDescription = null) },
            title = { Text("Microphone Permission") },
            text = { Text("Please allow microphone access to use voice input.") },
            confirmButton = {
                TextButton(onClick = {
                    showPermissionDialog = false
                    micPermission.launchPermissionRequest()
                }) {
                    Text("Allow")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPermissionDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
    
    OutlinedTextField(
        value = value,
        onValueChange = { newValue ->
            // For amount fields, filter input
            if (isAmountField) {
                if (newValue.isEmpty() || newValue.all { it.isDigit() || it == '.' }) {
                    if (newValue.count { it == '.' } <= 1) {
                        onValueChange(newValue)
                    }
                }
            } else if (isPhoneField) {
                if (newValue.all { it.isDigit() } && newValue.length <= 10) {
                    onValueChange(newValue)
                }
            } else {
                onValueChange(newValue)
            }
        },
        label = { Text(label) },
        placeholder = if (placeholder.isNotEmpty()) {{ Text(placeholder) }} else null,
        modifier = modifier.fillMaxWidth(),
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        enabled = enabled,
        isError = isError,
        leadingIcon = leadingIcon,
        trailingIcon = {
            // Mic button
            IconButton(
                onClick = {
                    if (micPermission.status.isGranted) {
                        if (isListening) {
                            stopListening()
                        } else {
                            startListening()
                        }
                    } else {
                        showPermissionDialog = true
                    }
                },
                enabled = enabled
            ) {
                Icon(
                    imageVector = if (isListening) Icons.Default.Stop else Icons.Default.Mic,
                    contentDescription = if (isListening) "Stop" else "Speak",
                    tint = micColor,
                    modifier = if (isListening) Modifier.scale(scale) else Modifier
                )
            }
        },
        keyboardOptions = KeyboardOptions(
            keyboardType = when {
                isAmountField -> KeyboardType.Decimal
                isPhoneField -> KeyboardType.Phone
                else -> KeyboardType.Text
            }
        ),
        supportingText = supportingText,
        shape = RoundedCornerShape(12.dp)
    )
}

/**
 * Transliterate Hindi text to English alphabet
 * Converts Devanagari script to Roman letters
 */
private fun transliterateHindiToEnglish(text: String): String {
    val hindiToEnglish = mapOf(
        // Vowels
        "\u0905" to "a",   // अ
        "\u0906" to "aa",  // आ
        "\u0907" to "i",   // इ
        "\u0908" to "ee",  // ई
        "\u0909" to "u",   // उ
        "\u090A" to "oo",  // ऊ
        "\u090F" to "e",   // ए
        "\u0910" to "ai",  // ऐ
        "\u0913" to "o",   // ओ
        "\u0914" to "au",  // औ
        // Consonants
        "\u0915" to "k",   // क
        "\u0916" to "kh",  // ख
        "\u0917" to "g",   // ग
        "\u0918" to "gh",  // घ
        "\u0919" to "ng",  // ङ
        "\u091A" to "ch",  // च
        "\u091B" to "chh", // छ
        "\u091C" to "j",   // ज
        "\u091D" to "jh",  // झ
        "\u091E" to "ny",  // ञ
        "\u091F" to "t",   // ट
        "\u0920" to "th",  // ठ
        "\u0921" to "d",   // ड
        "\u0922" to "dh",  // ढ
        "\u0923" to "n",   // ण
        "\u0924" to "t",   // त
        "\u0925" to "th",  // थ
        "\u0926" to "d",   // द
        "\u0927" to "dh",  // ध
        "\u0928" to "n",   // न
        "\u092A" to "p",   // प
        "\u092B" to "ph",  // फ
        "\u092C" to "b",   // ब
        "\u092D" to "bh",  // भ
        "\u092E" to "m",   // म
        "\u092F" to "y",   // य
        "\u0930" to "r",   // र
        "\u0932" to "l",   // ल
        "\u0935" to "v",   // व
        "\u0936" to "sh",  // श
        "\u0937" to "sh",  // ष
        "\u0938" to "s",   // स
        "\u0939" to "h",   // ह
        // Matras (vowel marks)
        "\u093E" to "a",   // ा
        "\u093F" to "i",   // ि
        "\u0940" to "ee",  // ी
        "\u0941" to "u",   // ु
        "\u0942" to "oo",  // ू
        "\u0947" to "e",   // े
        "\u0948" to "ai",  // ै
        "\u094B" to "o",   // ो
        "\u094C" to "au",  // ौ
        "\u0902" to "n",   // ं (anusvara)
        "\u0903" to "h",   // ः (visarga)
        "\u094D" to "",    // ् (halant/virama)
        // Numbers
        "\u0966" to "0",   // ०
        "\u0967" to "1",   // १
        "\u0968" to "2",   // २
        "\u0969" to "3",   // ३
        "\u096A" to "4",   // ४
        "\u096B" to "5",   // ५
        "\u096C" to "6",   // ६
        "\u096D" to "7",   // ७
        "\u096E" to "8",   // ८
        "\u096F" to "9",   // ९
        // Special vowel marks
        "\u0943" to "ri",  // ृ
        "\u0944" to "ri"   // ॄ
    )
    
    val result = StringBuilder()
    var i = 0
    while (i < text.length) {
        val char = text[i].toString()
        val replacement = hindiToEnglish[char]
        if (replacement != null) {
            result.append(replacement)
        } else {
            result.append(char)
        }
        i++
    }
    return result.toString()
}

/**
 * Voice-enabled Amount Field with visual confirmation
 */
@Composable
fun VoiceAmountField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String = "Amount (₹) *",
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    VoiceTextField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        modifier = modifier,
        placeholder = "e.g., 5000 or say '5 lakh'",
        leadingIcon = {
            Text("₹", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        },
        isAmountField = true,
        enabled = enabled,
        supportingText = {
            val parsed = value.toDoubleOrNull()
            if (parsed != null && parsed > 0) {
                Text(
                    text = "₹${String.format(Locale.US, "%,.0f", parsed)}",
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    )
}

/**
 * Voice-enabled Phone Field
 */
@Composable
fun VoicePhoneField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String = "Phone Number *",
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    VoiceTextField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        modifier = modifier,
        placeholder = "10-digit mobile number",
        leadingIcon = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("+91", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Spacer(modifier = Modifier.width(4.dp))
            }
        },
        isPhoneField = true,
        enabled = enabled,
        isError = value.isNotEmpty() && value.length != 10,
        supportingText = {
            when {
                value.isEmpty() -> {}
                value.length < 10 -> Text("Enter 10-digit number", color = MaterialTheme.colorScheme.error)
                value.length == 10 -> Text("✓ Valid", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
        }
    )
}

/**
 * Voice-enabled Description/Notes Field
 */
@Composable
fun VoiceDescriptionField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String = "Description",
    modifier: Modifier = Modifier,
    placeholder: String = "Speak or type details...",
    enabled: Boolean = true,
    maxLength: Int = 500
) {
    VoiceTextField(
        value = value,
        onValueChange = { if (it.length <= maxLength) onValueChange(it) },
        label = label,
        modifier = modifier,
        placeholder = placeholder,
        leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
        singleLine = false,
        minLines = 2,
        maxLines = 4,
        enabled = enabled,
        supportingText = {
            Text("${value.length}/$maxLength", style = MaterialTheme.typography.bodySmall)
        }
    )
}
