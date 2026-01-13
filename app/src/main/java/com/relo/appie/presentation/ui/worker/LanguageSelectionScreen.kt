package com.relo.appie.presentation.ui.worker

import android.speech.tts.TextToSpeech
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.relo.appie.domain.model.worker.AppLanguage
import java.util.Locale

// Colors
private val BgDark = Color(0xFF0F111A)
private val CardBg = Color(0xFF1A1D2E)
private val SurfaceElevated = Color(0xFF22283A)
private val AccentBlue = Color(0xFF2196F3)
private val AccentYellow = Color(0xFFFFC107)
private val GreenSuccess = Color(0xFF4CAF50)

/**
 * Language Selection Screen
 * Workers select their preferred app language before accessing dashboard
 */
@Composable
fun LanguageSelectionScreen(
    onLanguageSelected: (AppLanguage) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var selectedLanguage by remember { mutableStateOf(AppLanguage.ENGLISH) }
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    
    // Initialize Text-to-Speech
    DisposableEffect(Unit) {
        tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale.US
                tts?.setSpeechRate(1.0f)
            }
        }
        onDispose {
            tts?.stop()
            tts?.shutdown()
        }
    }
    
    // Speak function - speaks in native language
    fun speak(language: AppLanguage) {
        tts?.let { textToSpeech ->
            // Stop any ongoing speech immediately
            textToSpeech.stop()
            
            // Set locale based on language for native pronunciation
            val locale = when (language) {
                AppLanguage.HINDI -> Locale("hi", "IN")
                AppLanguage.ENGLISH -> Locale.US
                AppLanguage.MARATHI -> Locale("mr", "IN")
                AppLanguage.TAMIL -> Locale("ta", "IN")
                AppLanguage.TELUGU -> Locale("te", "IN")
                AppLanguage.KANNADA -> Locale("kn", "IN")
                AppLanguage.MALAYALAM -> Locale("ml", "IN")
                AppLanguage.BENGALI -> Locale("bn", "IN")
                AppLanguage.GUJARATI -> Locale("gu", "IN")
                AppLanguage.PUNJABI -> Locale("pa", "IN")
                AppLanguage.ODIA -> Locale("or", "IN")
                AppLanguage.ASSAMESE -> Locale("as", "IN")
            }
            textToSpeech.language = locale
            textToSpeech.speak(language.spokenText, TextToSpeech.QUEUE_FLUSH, null, "lang_${language.code}")
        }
    }
    
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF1A237E),
                        BgDark
                    )
                )
            )
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // Back Button
            IconButton(
                onClick = onBack,
                modifier = Modifier.padding(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White
                )
            }
            
            // Title Section
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Select App Language",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                Text(
                    text = "Choose your preferred language",
                    fontSize = 14.sp,
                    color = Color.White.copy(alpha = 0.7f)
                )
            }
            
            Spacer(modifier = Modifier.height(32.dp))
            
            // Language Grid
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp)
                ) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(AppLanguage.entries.toList()) { language ->
                            LanguageCard(
                                language = language,
                                isSelected = selectedLanguage == language,
                                onSelect = { 
                                    selectedLanguage = language
                                    // Instantly speak when language is selected
                                    speak(language)
                                },
                                onSpeak = { speak(language) }
                            )
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    // Confirm Button
                    Button(
                        onClick = { onLanguageSelected(selectedLanguage) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        shape = RoundedCornerShape(28.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AccentYellow
                        )
                    ) {
                        Text(
                            text = "Confirm",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.Black
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LanguageCard(
    language: AppLanguage,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onSpeak: () -> Unit
) {
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) AccentBlue else Color.Gray.copy(alpha = 0.3f),
        animationSpec = tween(200),
        label = "borderColor"
    )
    
    val backgroundColor by animateColorAsState(
        targetValue = if (isSelected) AccentBlue.copy(alpha = 0.1f) else Color.White,
        animationSpec = tween(200),
        label = "bgColor"
    )
    
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(100.dp)
            .clip(RoundedCornerShape(16.dp))
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable { onSelect() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = backgroundColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalArrangement = Arrangement.Center
            ) {
                // Native language name
                Text(
                    text = language.nativeName,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black
                )
                
                Spacer(modifier = Modifier.height(4.dp))
                
                // Speak button row
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { onSpeak() }
                ) {
                    Icon(
                        imageVector = Icons.Default.VolumeUp,
                        contentDescription = "Listen",
                        tint = AccentBlue,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = language.englishName,
                        fontSize = 12.sp,
                        color = Color.Gray
                    )
                }
            }
            
            // Selection indicator
            if (isSelected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(24.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(AccentBlue),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Selected",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            } else {
                // Radio-style circle
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(24.dp)
                        .border(
                            width = 2.dp,
                            color = Color.Gray.copy(alpha = 0.4f),
                            shape = RoundedCornerShape(12.dp)
                        )
                )
            }
        }
    }
}
