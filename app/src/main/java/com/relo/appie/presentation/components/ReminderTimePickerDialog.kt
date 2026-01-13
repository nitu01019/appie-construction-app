package com.relo.appie.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.relo.appie.presentation.theme.AccentPurple
import com.relo.appie.presentation.theme.CardDark
import com.relo.appie.presentation.theme.CardDarkElevated
import java.util.Calendar

/**
 * Time Picker Dialog for Voice Reminders
 * Shows quick options and custom time selection
 * 
 * Hindi: "Kab yaad dilana hai?" (When should I remind you?)
 */
@Composable
fun ReminderTimePickerDialog(
    reminderMessage: String,
    onTimeSelected: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    var showCustomPicker by remember { mutableStateOf(false) }
    var selectedHour by remember { mutableStateOf(Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) }
    var selectedMinute by remember { mutableStateOf(Calendar.getInstance().get(Calendar.MINUTE)) }
    
    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = CardDark)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header
                Icon(
                    Icons.Default.AccessAlarm,
                    contentDescription = null,
                    tint = AccentPurple,
                    modifier = Modifier.size(48.dp)
                )
                
                Spacer(modifier = Modifier.height(16.dp))
                
                Text(
                    text = "कब याद दिलाऊं?",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                
                Text(
                    text = "When should I remind you?",
                    fontSize = 14.sp,
                    color = Color.White.copy(alpha = 0.6f)
                )
                
                Spacer(modifier = Modifier.height(12.dp))
                
                // Show reminder preview
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = CardDarkElevated),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = reminderMessage,
                        modifier = Modifier.padding(12.dp),
                        fontSize = 16.sp,
                        color = AccentPurple,
                        textAlign = TextAlign.Center
                    )
                }
                
                Spacer(modifier = Modifier.height(24.dp))
                
                if (!showCustomPicker) {
                    // Quick Options
                    Text(
                        text = "Quick Options",
                        fontSize = 14.sp,
                        color = Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth()
                    )
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    // Quick time buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        QuickTimeButton(
                            label = "1 घंटे",
                            sublabel = "1 hour",
                            onClick = { onTimeSelected(System.currentTimeMillis() + 60 * 60 * 1000) },
                            modifier = Modifier.weight(1f)
                        )
                        QuickTimeButton(
                            label = "3 घंटे",
                            sublabel = "3 hours",
                            onClick = { onTimeSelected(System.currentTimeMillis() + 3 * 60 * 60 * 1000) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        QuickTimeButton(
                            label = "शाम को",
                            sublabel = "Evening 6PM",
                            onClick = { 
                                val cal = Calendar.getInstance()
                                cal.set(Calendar.HOUR_OF_DAY, 18)
                                cal.set(Calendar.MINUTE, 0)
                                if (cal.timeInMillis < System.currentTimeMillis()) {
                                    cal.add(Calendar.DAY_OF_YEAR, 1)
                                }
                                onTimeSelected(cal.timeInMillis)
                            },
                            modifier = Modifier.weight(1f)
                        )
                        QuickTimeButton(
                            label = "कल सुबह",
                            sublabel = "Tomorrow 9AM",
                            onClick = { 
                                val cal = Calendar.getInstance()
                                cal.add(Calendar.DAY_OF_YEAR, 1)
                                cal.set(Calendar.HOUR_OF_DAY, 9)
                                cal.set(Calendar.MINUTE, 0)
                                onTimeSelected(cal.timeInMillis)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    // Custom time button
                    OutlinedButton(
                        onClick = { showCustomPicker = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = AccentPurple
                        )
                    ) {
                        Icon(Icons.Default.Schedule, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Custom Time / अपना समय चुनें")
                    }
                } else {
                    // Custom Time Picker
                    Text(
                        text = "Select Time",
                        fontSize = 14.sp,
                        color = Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth()
                    )
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Hour picker
                        NumberPicker(
                            value = selectedHour,
                            onValueChange = { selectedHour = it },
                            range = 0..23,
                            format = { String.format("%02d", it) }
                        )
                        
                        Text(
                            ":",
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                        
                        // Minute picker
                        NumberPicker(
                            value = selectedMinute,
                            onValueChange = { selectedMinute = it },
                            range = 0..59,
                            format = { String.format("%02d", it) }
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showCustomPicker = false },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Back")
                        }
                        
                        Button(
                            onClick = {
                                val cal = Calendar.getInstance()
                                cal.set(Calendar.HOUR_OF_DAY, selectedHour)
                                cal.set(Calendar.MINUTE, selectedMinute)
                                cal.set(Calendar.SECOND, 0)
                                if (cal.timeInMillis < System.currentTimeMillis()) {
                                    cal.add(Calendar.DAY_OF_YEAR, 1)
                                }
                                onTimeSelected(cal.timeInMillis)
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AccentPurple)
                        ) {
                            Text("Set Reminder")
                        }
                    }
                }
                
                Spacer(modifier = Modifier.height(16.dp))
                
                // Cancel button
                TextButton(onClick = onDismiss) {
                    Text("Cancel / रद्द करें", color = Color.White.copy(alpha = 0.6f))
                }
            }
        }
    }
}

@Composable
private fun QuickTimeButton(
    label: String,
    sublabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .height(70.dp)
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = CardDarkElevated),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = label,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                text = sublabel,
                fontSize = 12.sp,
                color = Color.White.copy(alpha = 0.6f)
            )
        }
    }
}

@Composable
private fun NumberPicker(
    value: Int,
    onValueChange: (Int) -> Unit,
    range: IntRange,
    format: (Int) -> String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        IconButton(
            onClick = { 
                val newValue = if (value < range.last) value + 1 else range.first
                onValueChange(newValue)
            }
        ) {
            Icon(
                Icons.Default.KeyboardArrowUp,
                contentDescription = "Increase",
                tint = AccentPurple,
                modifier = Modifier.size(32.dp)
            )
        }
        
        Box(
            modifier = Modifier
                .size(60.dp)
                .background(CardDarkElevated, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = format(value),
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
        
        IconButton(
            onClick = { 
                val newValue = if (value > range.first) value - 1 else range.last
                onValueChange(newValue)
            }
        ) {
            Icon(
                Icons.Default.KeyboardArrowDown,
                contentDescription = "Decrease",
                tint = AccentPurple,
                modifier = Modifier.size(32.dp)
            )
        }
    }
}
