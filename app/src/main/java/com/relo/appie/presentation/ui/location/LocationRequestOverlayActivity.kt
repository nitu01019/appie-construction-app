package com.relo.appie.presentation.ui.location

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.relo.appie.data.location.OnDemandLocationTrackingService

/**
 * Full-screen overlay shown when a manager requests an on-demand location refresh.
 *
 * This is launched via a full-screen intent from FCM (heads-up / overlay behavior).
 */
class LocationRequestOverlayActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val requesterId = intent.getStringExtra(EXTRA_REQUESTER_ID).orEmpty()
        val requesterName = intent.getStringExtra(EXTRA_REQUESTER_NAME).orEmpty()
        val sessionId = intent.getStringExtra(EXTRA_SESSION_ID).orEmpty()

        setContent {
            val name = remember(requesterName) { requesterName.ifBlank { "Manager" } }
            val background = Color.Black.copy(alpha = 0.55f)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(background)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(
                            text = "Location requested",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "$name wants to see your latest location. Share for ~4 minutes (updates every 1.5 min).",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                onClick = { finish() }
                            ) {
                                Text("Not now")
                            }
                            Button(
                                onClick = {
                                    OnDemandLocationTrackingService.start(
                                        context = this@LocationRequestOverlayActivity,
                                        requesterId = requesterId,
                                        sessionId = sessionId
                                    )
                                    finish()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32))
                            ) {
                                Text("Share")
                            }
                        }
                    }
                }
            }
        }
    }

    companion object {
        const val EXTRA_REQUESTER_ID = "requesterId"
        const val EXTRA_REQUESTER_NAME = "requesterName"
        const val EXTRA_SESSION_ID = "sessionId"
    }
}
