package com.relo.appie.presentation.ui.attendance

import android.content.Context
import android.speech.tts.TextToSpeech
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.relo.appie.domain.model.DailyWorkerCount
import com.relo.appie.domain.model.WorkerCategory
import java.text.SimpleDateFormat
import java.util.*

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * DAILY WORKER COUNT DIALOG - Enter Worker Counts Before Checkout
 * दैनिक मजदूर गणना डायलॉग - चेकआउट से पहले मजदूरों की जानकारी दर्ज करें
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 
 * UI for companion to enter:
 * - Male Workers / पुरुष मजदूर (count + daily wage)
 * - Female Workers / महिला मजदूर (count + daily wage)
 * - Masons / मिस्त्री (count + daily wage)
 * 
 * FEATURES:
 * - Bilingual Hindi + English UI
 * - First-time voice guidance in Hindi
 * - Smooth LazyColumn scrolling
 * - Optimized performance with stable keys
 * 
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 */

// Colors
private val PrimaryGreen = Color(0xFF075E54)
private val LightGreen = Color(0xFF25D366)
private val CardBackground = Color(0xFFF8F9FA)
private val MaleWorkerColor = Color(0xFF1E88E5)
private val FemaleWorkerColor = Color(0xFFD81B60)
private val MasonColor = Color(0xFFF57C00)
private val GradientStart = Color(0xFF075E54)
private val GradientEnd = Color(0xFF128C7E)

// Hindi voice guidance text for first-time users
private const val HINDI_VOICE_GUIDANCE = """
यहाँ पर आज के मजदूरों की जानकारी भरें।
पुरुष मजदूर की संख्या और दिहाड़ी लिखें।
महिला मजदूर की संख्या और दिहाड़ी लिखें।
मिस्त्री की संख्या और दिहाड़ी लिखें।
फिर सबमिट बटन दबाएं।
"""

// Preference key for first-time voice
private const val PREF_WORKER_DIALOG_VOICE_SHOWN = "worker_dialog_voice_shown"

/**
 * Dialog for entering daily worker counts before checkout
 * चेकआउट से पहले दैनिक मजदूर गणना दर्ज करने का डायलॉग
 * 
 * @param projectId Project ID
 * @param projectName Project name for display
 * @param companionId Companion's ID
 * @param companionName Companion's name
 * @param managerId Manager's ID
 * @param onSubmit Callback with the completed DailyWorkerCount
 * @param onDismiss Callback when dialog is dismissed without submission
 * @param isLoading Whether submission is in progress
 * @param isFirstTime Whether this is the first time user sees this dialog (for voice guidance)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailyWorkerCountDialog(
    projectId: String,
    projectName: String,
    companionId: String,
    companionName: String,
    managerId: String,
    onSubmit: (DailyWorkerCount) -> Unit,
    onDismiss: () -> Unit,
    isLoading: Boolean = false
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    
    // Check if first time for voice guidance
    val prefs = remember { context.getSharedPreferences("appie_prefs", Context.MODE_PRIVATE) }
    val isFirstTime = remember { !prefs.getBoolean(PREF_WORKER_DIALOG_VOICE_SHOWN, false) }
    
    // Text-to-Speech for Hindi voice guidance
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    var isSpeaking by remember { mutableStateOf(false) }
    
    // Initialize TTS and speak on first time
    LaunchedEffect(Unit) {
        if (isFirstTime) {
            tts = TextToSpeech(context) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    tts?.language = Locale("hi", "IN")
                    tts?.speak(HINDI_VOICE_GUIDANCE.trim(), TextToSpeech.QUEUE_FLUSH, null, "worker_guidance")
                    isSpeaking = true
                    // Mark as shown
                    prefs.edit().putBoolean(PREF_WORKER_DIALOG_VOICE_SHOWN, true).apply()
                }
            }
        }
    }
    
    // Cleanup TTS
    DisposableEffect(Unit) {
        onDispose {
            tts?.stop()
            tts?.shutdown()
        }
    }
    
    // State for worker counts
    var maleWorkerCount by remember { mutableStateOf("") }
    var maleWorkerWage by remember { mutableStateOf("") }
    
    var femaleWorkerCount by remember { mutableStateOf("") }
    var femaleWorkerWage by remember { mutableStateOf("") }
    
    var masonCount by remember { mutableStateOf("") }
    var masonWage by remember { mutableStateOf("") }
    
    var notes by remember { mutableStateOf("") }
    
    // Calculate totals with remember for optimization
    val maleCount = remember(maleWorkerCount) { maleWorkerCount.toIntOrNull() ?: 0 }
    val maleWage = remember(maleWorkerWage) { maleWorkerWage.toDoubleOrNull() ?: 0.0 }
    val maleTotalWage = remember(maleCount, maleWage) { maleCount * maleWage }
    
    val femaleCount = remember(femaleWorkerCount) { femaleWorkerCount.toIntOrNull() ?: 0 }
    val femaleWage = remember(femaleWorkerWage) { femaleWorkerWage.toDoubleOrNull() ?: 0.0 }
    val femaleTotalWage = remember(femaleCount, femaleWage) { femaleCount * femaleWage }
    
    val masons = remember(masonCount) { masonCount.toIntOrNull() ?: 0 }
    val masonWageVal = remember(masonWage) { masonWage.toDoubleOrNull() ?: 0.0 }
    val masonTotalWage = remember(masons, masonWageVal) { masons * masonWageVal }
    
    val totalWorkers = remember(maleCount, femaleCount, masons) { maleCount + femaleCount + masons }
    val totalWage = remember(maleTotalWage, femaleTotalWage, masonTotalWage) { 
        maleTotalWage + femaleTotalWage + masonTotalWage 
    }
    
    // Validation - allow zero workers
    val isValid = true
    
    // Today's date
    val todayString = remember {
        SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
    }
    val displayDate = remember {
        SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date())
    }
    val displayDateHindi = remember {
        SimpleDateFormat("dd MMMM yyyy", Locale("hi", "IN")).format(Date())
    }
    
    Dialog(
        onDismissRequest = { 
            if (!isLoading) {
                tts?.stop()
                onDismiss() 
            }
        },
        properties = DialogProperties(
            dismissOnBackPress = !isLoading,
            dismissOnClickOutside = !isLoading,
            usePlatformDefaultWidth = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.85f),
            shape = RoundedCornerShape(20.dp),
            color = Color.White,
            shadowElevation = 8.dp
        ) {
            Column(
                modifier = Modifier.fillMaxSize()
            ) {
                // ═══════════════════════════════════════════════════════════════════════
                // HEADER - Gradient with bilingual text
                // ═══════════════════════════════════════════════════════════════════════
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            brush = Brush.horizontalGradient(
                                colors = listOf(GradientStart, GradientEnd)
                            )
                        )
                        .padding(16.dp)
                ) {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            IconButton(
                                onClick = { 
                                    if (!isLoading) {
                                        tts?.stop()
                                        onDismiss() 
                                    }
                                }
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Close / बंद करें",
                                    tint = Color.White
                                )
                            }
                            
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "Daily Worker Count",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = "दैनिक मजदूर गणना",
                                    fontSize = 14.sp,
                                    color = Color.White.copy(alpha = 0.9f)
                                )
                            }
                            
                            // Voice button to replay guidance
                            IconButton(
                                onClick = {
                                    if (tts != null) {
                                        tts?.speak(HINDI_VOICE_GUIDANCE.trim(), TextToSpeech.QUEUE_FLUSH, null, "worker_guidance")
                                    } else {
                                        tts = TextToSpeech(context) { status ->
                                            if (status == TextToSpeech.SUCCESS) {
                                                tts?.language = Locale("hi", "IN")
                                                tts?.speak(HINDI_VOICE_GUIDANCE.trim(), TextToSpeech.QUEUE_FLUSH, null, "worker_guidance")
                                            }
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    Icons.Default.VolumeUp,
                                    contentDescription = "Play Hindi guidance / हिंदी में सुनें",
                                    tint = Color.White
                                )
                            }
                        }
                        
                        Spacer(modifier = Modifier.height(12.dp))
                        
                        // Project & Date info
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Default.Construction,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.9f),
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = projectName,
                                    fontSize = 13.sp,
                                    color = Color.White.copy(alpha = 0.9f),
                                    maxLines = 1
                                )
                            }
                            
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Default.CalendarToday,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.9f),
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = displayDate,
                                    fontSize = 13.sp,
                                    color = Color.White.copy(alpha = 0.9f)
                                )
                            }
                        }
                    }
                }
                
                // ═══════════════════════════════════════════════════════════════════════
                // WORKER COUNT ENTRIES - Optimized LazyColumn for smooth scrolling
                // ═══════════════════════════════════════════════════════════════════════
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Info text - Bilingual
                    item(key = "info_card") {
                        Surface(
                            color = Color(0xFFFFF8E1),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.Info,
                                    contentDescription = null,
                                    tint = Color(0xFFFF8F00),
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "Enter today's worker count and daily wages",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color(0xFF5D4037)
                                    )
                                    Text(
                                        text = "आज के मजदूरों की संख्या और दिहाड़ी दर्ज करें",
                                        fontSize = 12.sp,
                                        color = Color(0xFF795548)
                                    )
                                }
                            }
                        }
                    }
                    
                    // ═══════════════════════════════════════════════════════════════════════
                    // MALE WORKERS / पुरुष मजदूर
                    // ═══════════════════════════════════════════════════════════════════════
                    item(key = "male_workers") {
                        WorkerCategoryCardBilingual(
                            titleEnglish = "Male Workers",
                            titleHindi = "पुरुष मजदूर",
                            icon = Icons.Default.Person,
                            color = MaleWorkerColor,
                            count = maleWorkerCount,
                            onCountChange = { maleWorkerCount = it },
                            dailyWage = maleWorkerWage,
                            onDailyWageChange = { maleWorkerWage = it },
                            totalWage = maleTotalWage,
                            onNext = { focusManager.moveFocus(FocusDirection.Down) }
                        )
                    }
                    
                    // ═══════════════════════════════════════════════════════════════════════
                    // FEMALE WORKERS / महिला मजदूर
                    // ═══════════════════════════════════════════════════════════════════════
                    item(key = "female_workers") {
                        WorkerCategoryCardBilingual(
                            titleEnglish = "Female Workers",
                            titleHindi = "महिला मजदूर",
                            icon = Icons.Default.Face,
                            color = FemaleWorkerColor,
                            count = femaleWorkerCount,
                            onCountChange = { femaleWorkerCount = it },
                            dailyWage = femaleWorkerWage,
                            onDailyWageChange = { femaleWorkerWage = it },
                            totalWage = femaleTotalWage,
                            onNext = { focusManager.moveFocus(FocusDirection.Down) }
                        )
                    }
                    
                    // ═══════════════════════════════════════════════════════════════════════
                    // MASONS / मिस्त्री
                    // ═══════════════════════════════════════════════════════════════════════
                    item(key = "masons") {
                        WorkerCategoryCardBilingual(
                            titleEnglish = "Masons",
                            titleHindi = "मिस्त्री",
                            icon = Icons.Default.Build,
                            color = MasonColor,
                            count = masonCount,
                            onCountChange = { masonCount = it },
                            dailyWage = masonWage,
                            onDailyWageChange = { masonWage = it },
                            totalWage = masonTotalWage,
                            onNext = { focusManager.moveFocus(FocusDirection.Down) }
                        )
                    }
                    
                    // ═══════════════════════════════════════════════════════════════════════
                    // NOTES (Optional) / टिप्पणी (वैकल्पिक)
                    // ═══════════════════════════════════════════════════════════════════════
                    item(key = "notes") {
                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            label = { 
                                Column {
                                    Text("Notes (optional)")
                                    Text("टिप्पणी (वैकल्पिक)", fontSize = 10.sp, color = Color.Gray)
                                }
                            },
                            placeholder = { Text("Any additional notes... / कोई अतिरिक्त जानकारी...") },
                            modifier = Modifier.fillMaxWidth(),
                            maxLines = 2,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = PrimaryGreen,
                                cursorColor = PrimaryGreen
                            ),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() })
                        )
                    }
                }
                
                // ═══════════════════════════════════════════════════════════════════════
                // TOTALS & SUBMIT BUTTON - Bilingual
                // ═══════════════════════════════════════════════════════════════════════
                Surface(
                    color = CardBackground,
                    modifier = Modifier.fillMaxWidth(),
                    shadowElevation = 4.dp
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp)
                    ) {
                        // Totals summary - Bilingual
                        AnimatedVisibility(
                            visible = totalWorkers > 0,
                            enter = fadeIn(animationSpec = tween(300)) + expandVertically(animationSpec = tween(300)),
                            exit = fadeOut(animationSpec = tween(200)) + shrinkVertically(animationSpec = tween(200))
                        ) {
                            Surface(
                                color = LightGreen.copy(alpha = 0.15f),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 14.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = "Total Workers",
                                            fontSize = 11.sp,
                                            color = Color.Gray
                                        )
                                        Text(
                                            text = "कुल मजदूर",
                                            fontSize = 10.sp,
                                            color = Color.Gray.copy(alpha = 0.8f)
                                        )
                                        Text(
                                            text = "$totalWorkers",
                                            fontSize = 26.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = PrimaryGreen
                                        )
                                    }
                                    
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "Total Wage",
                                            fontSize = 11.sp,
                                            color = Color.Gray
                                        )
                                        Text(
                                            text = "कुल दिहाड़ी",
                                            fontSize = 10.sp,
                                            color = Color.Gray.copy(alpha = 0.8f)
                                        )
                                        Text(
                                            text = "₹${totalWage.toLong()}",
                                            fontSize = 26.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = PrimaryGreen
                                        )
                                    }
                                }
                            }
                        }
                        
                        // Submit button - Bilingual with gradient
                        val buttonScale by animateFloatAsState(
                            targetValue = if (isLoading) 0.98f else 1f,
                            animationSpec = tween(150),
                            label = "buttonScale"
                        )
                        
                        Button(
                            onClick = {
                                tts?.stop()
                                focusManager.clearFocus()
                                val workerCount = DailyWorkerCount(
                                    id = "${projectId}_${todayString}_${companionId}",
                                    projectId = projectId,
                                    projectName = projectName,
                                    companionId = companionId,
                                    companionName = companionName,
                                    managerId = managerId,
                                    dateString = todayString,
                                    maleWorkerCount = maleCount,
                                    maleWorkerDailyWage = maleWage,
                                    maleWorkerTotalWage = maleTotalWage,
                                    femaleWorkerCount = femaleCount,
                                    femaleWorkerDailyWage = femaleWage,
                                    femaleWorkerTotalWage = femaleTotalWage,
                                    masonCount = masons,
                                    masonDailyWage = masonWageVal,
                                    masonTotalWage = masonTotalWage,
                                    totalWorkers = totalWorkers,
                                    totalWageForDay = totalWage,
                                    notes = notes
                                )
                                onSubmit(workerCount)
                            },
                            enabled = isValid && !isLoading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .scale(buttonScale),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PrimaryGreen,
                                disabledContainerColor = Color.Gray.copy(alpha = 0.3f)
                            ),
                            shape = RoundedCornerShape(14.dp),
                            elevation = ButtonDefaults.buttonElevation(
                                defaultElevation = 4.dp,
                                pressedElevation = 2.dp
                            )
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    modifier = Modifier.size(24.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = "Submitting... / सबमिट हो रहा है...",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp
                                )
                            } else {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = if (totalWorkers > 0) "Submit & Checkout" else "Checkout",
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 15.sp
                                    )
                                    Text(
                                        text = if (totalWorkers > 0) "सबमिट करें और चेकआउट" else "चेकआउट करें",
                                        fontSize = 11.sp,
                                        color = Color.White.copy(alpha = 0.9f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Bilingual Worker Category Card with improved UI
 * बेहतर UI के साथ द्विभाषी मजदूर श्रेणी कार्ड
 */
@Composable
private fun WorkerCategoryCardBilingual(
    titleEnglish: String,
    titleHindi: String,
    icon: ImageVector,
    color: Color,
    count: String,
    onCountChange: (String) -> Unit,
    dailyWage: String,
    onDailyWageChange: (String) -> Unit,
    totalWage: Double,
    onNext: () -> Unit
) {
    val countInt = remember(count) { count.toIntOrNull() ?: 0 }
    val wageDouble = remember(dailyWage) { dailyWage.toDoubleOrNull() ?: 0.0 }
    
    Surface(
        color = CardBackground,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth(),
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            // Header - Bilingual
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(color.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = titleEnglish,
                        tint = color,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column {
                    Text(
                        text = titleEnglish,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        color = color
                    )
                    Text(
                        text = titleHindi,
                        fontSize = 12.sp,
                        color = color.copy(alpha = 0.8f)
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(14.dp))
            
            // Input fields - Bilingual labels
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Count input
                OutlinedTextField(
                    value = count,
                    onValueChange = { newValue ->
                        if (newValue.isEmpty() || newValue.all { it.isDigit() }) {
                            onCountChange(newValue)
                        }
                    },
                    label = { 
                        Column {
                            Text("Count", fontSize = 12.sp)
                            Text("संख्या", fontSize = 10.sp, color = Color.Gray)
                        }
                    },
                    placeholder = { Text("0") },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(onNext = { onNext() }),
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = color,
                        cursorColor = color
                    ),
                    leadingIcon = {
                        Icon(
                            Icons.Default.People,
                            contentDescription = null,
                            tint = color,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                )
                
                // Daily wage input
                OutlinedTextField(
                    value = dailyWage,
                    onValueChange = { newValue ->
                        if (newValue.isEmpty() || newValue.matches(Regex("^\\d*\\.?\\d*$"))) {
                            onDailyWageChange(newValue)
                        }
                    },
                    label = { 
                        Column {
                            Text("Daily Wage", fontSize = 12.sp)
                            Text("दिहाड़ी", fontSize = 10.sp, color = Color.Gray)
                        }
                    },
                    placeholder = { Text("₹0") },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(onNext = { onNext() }),
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = color,
                        cursorColor = color
                    ),
                    leadingIcon = {
                        Text(
                            text = "₹",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = color,
                            modifier = Modifier.padding(start = 12.dp)
                        )
                    }
                )
            }
            
            // Total display (when count > 0)
            AnimatedVisibility(
                visible = countInt > 0 && wageDouble > 0,
                enter = fadeIn(animationSpec = tween(200)) + expandVertically(animationSpec = tween(200)),
                exit = fadeOut(animationSpec = tween(150)) + shrinkVertically(animationSpec = tween(150))
            ) {
                Surface(
                    color = color.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "$countInt × ₹${wageDouble.toLong()} = ",
                            fontSize = 13.sp,
                            color = Color.Gray
                        )
                        Text(
                            text = "₹${totalWage.toLong()}",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = color
                        )
                    }
                }
            }
        }
    }
}

/**
 * Card for a single worker category (Male/Female/Mason)
 */
@Composable
private fun WorkerCategoryCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    count: String,
    onCountChange: (String) -> Unit,
    dailyWage: String,
    onDailyWageChange: (String) -> Unit,
    totalWage: Double
) {
    val countInt = count.toIntOrNull() ?: 0
    val wageDouble = dailyWage.toDoubleOrNull() ?: 0.0
    
    Surface(
        color = CardBackground,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = color,
                    modifier = Modifier.size(28.dp)
                )
                Text(
                    text = title,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    color = color
                )
            }
            
            Spacer(modifier = Modifier.height(12.dp))
            
            // Input fields
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Count input
                OutlinedTextField(
                    value = count,
                    onValueChange = { newValue ->
                        if (newValue.isEmpty() || newValue.all { it.isDigit() }) {
                            onCountChange(newValue)
                        }
                    },
                    label = { Text("Count") },
                    placeholder = { Text("0") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    shape = RoundedCornerShape(8.dp),
                    leadingIcon = {
                        Icon(
                            Icons.Default.People,
                            contentDescription = null,
                            tint = color,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                )
                
                // Daily wage input
                OutlinedTextField(
                    value = dailyWage,
                    onValueChange = { newValue ->
                        if (newValue.isEmpty() || newValue.matches(Regex("^\\d*\\.?\\d*$"))) {
                            onDailyWageChange(newValue)
                        }
                    },
                    label = { Text("Daily Wage") },
                    placeholder = { Text("₹0") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    shape = RoundedCornerShape(8.dp),
                    leadingIcon = {
                        Text(
                            text = "₹",
                            fontWeight = FontWeight.Bold,
                            color = color,
                            modifier = Modifier.padding(start = 12.dp)
                        )
                    }
                )
            }
            
            // Total display (when count > 0)
            AnimatedVisibility(
                visible = countInt > 0 && wageDouble > 0,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "$countInt × ₹${wageDouble.toLong()} = ",
                        fontSize = 13.sp,
                        color = Color.Gray
                    )
                    Text(
                        text = "₹${totalWage.toLong()}",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = color
                    )
                }
            }
        }
    }
}

/**
 * Compact summary card for worker count (used in notifications/lists)
 */
@Composable
fun WorkerCountSummaryCard(
    workerCount: DailyWorkerCount,
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = CardBackground,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = workerCount.projectName,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp
                )
                Text(
                    text = workerCount.dateString,
                    fontSize = 12.sp,
                    color = Color.Gray
                )
            }
            
            Spacer(modifier = Modifier.height(12.dp))
            
            // Worker breakdown
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                WorkerCountChip(
                    icon = Icons.Default.Person,
                    count = workerCount.maleWorkerCount,
                    label = "Male",
                    color = MaleWorkerColor
                )
                WorkerCountChip(
                    icon = Icons.Default.Face,
                    count = workerCount.femaleWorkerCount,
                    label = "Female",
                    color = FemaleWorkerColor
                )
                WorkerCountChip(
                    icon = Icons.Default.Build,
                    count = workerCount.masonCount,
                    label = "Mason",
                    color = MasonColor
                )
            }
            
            Spacer(modifier = Modifier.height(12.dp))
            
            // Total
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Total: ${workerCount.totalWorkers} workers",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "₹${workerCount.totalWageForDay.toLong()}",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = PrimaryGreen
                )
            }
        }
    }
}

@Composable
private fun WorkerCountChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    count: Int,
    label: String,
    color: Color
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = color,
            modifier = Modifier.size(24.dp)
        )
        Text(
            text = "$count",
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            color = color
        )
        Text(
            text = label,
            fontSize = 11.sp,
            color = Color.Gray
        )
    }
}
