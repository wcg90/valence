package com.valence.app.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.valence.app.ui.theme.AmoledBlack
import com.valence.app.ui.theme.ValenceTheme

class PermissionsRationaleActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ValenceTheme(useDynamicColor = false) {
                Scaffold(containerColor = AmoledBlack) { innerPadding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(AmoledBlack)
                            .padding(innerPadding)
                            .padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "Valence & Health Connect",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Valence is local-first with no developer accounts, ads, analytics SDKs, or developer servers.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "When you log an emotion, Valence optionally reads read-only Health Connect signals and attaches them directly to that local check-in record:",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text("• Sleep duration (most recent sleep session in last 24h)", style = MaterialTheme.typography.bodySmall)
                        Text("• Heart Rate Variability (latest RMSSD in ms)", style = MaterialTheme.typography.bodySmall)
                        Text("• Resting Heart Rate (latest bpm)", style = MaterialTheme.typography.bodySmall)
                        Text("• Daily Steps (midnight to check-in time)", style = MaterialTheme.typography.bodySmall)
                        Text("• Alcohol Consumption (day-of and prior-day drink counts on Android 17+)", style = MaterialTheme.typography.bodySmall)
                        Text(
                            text = "Your health context stays on your device unless you explicitly export a backup JSON, share an analysis prompt, or enable optional Gemini AI reflections with your own API key (sent directly to Google's Gemini API over HTTPS).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = { finish() },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Close")
                        }
                    }
                }
            }
        }
    }
}
