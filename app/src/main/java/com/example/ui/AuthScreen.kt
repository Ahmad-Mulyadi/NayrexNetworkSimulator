package com.example.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.firebase.GoogleSignInButton
import com.example.firebase.attemptAutoSignIn
import com.example.ui.theme.*

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var checkingSilent by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                checkingSilent = false
                onAuthSuccess()
            },
            onUnauthenticated = {
                checkingSilent = false
            },
            scope = this
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF0E254E), NayrexObsidian)
                )
            )
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .widthIn(max = 880.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(NayrexNavySurface.copy(alpha = 0.94f))
                .border(1.dp, NayrexPanelBorder, RoundedCornerShape(24.dp))
                .padding(28.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(28.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(
                    painter = painterResource(id = R.drawable.nayrex_logo_transparent),
                    contentDescription = "Logo Nayrex Network",
                    modifier = Modifier
                        .height(145.dp)
                        .fillMaxWidth(),
                    contentScale = ContentScale.Fit
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "BUILD YOUR NETWORK, CONTROL YOUR BUSINESS.",
                    style = MaterialTheme.typography.labelLarge,
                    color = NayrexCyan,
                    textAlign = TextAlign.Center
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "NAYREX CLOUD ID",
                    style = MaterialTheme.typography.headlineMedium,
                    color = NayrexTextPrimary
                )
                Text(
                    text = "Masuk dengan akun Google untuk menyimpan progres perusahaan ISP Anda ke Cloud dan mengaktifkan Nayrex AI Assistant.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = NayrexTextSecondary
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.CloudSync, contentDescription = null, tint = NayrexCyan, modifier = Modifier.size(18.dp))
                    Text("Sinkronisasi Save Slot Cloud", style = MaterialTheme.typography.bodyMedium, color = NayrexTextPrimary)
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Wifi, contentDescription = null, tint = NayrexEmerald, modifier = Modifier.size(18.dp))
                    Text("Simulasi 2.5D Kantor & Lapangan 3D", style = MaterialTheme.typography.bodyMedium, color = NayrexTextPrimary)
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Security, contentDescription = null, tint = NayrexAmber, modifier = Modifier.size(18.dp))
                    Text("Data Terisolasi & Aman", style = MaterialTheme.typography.bodyMedium, color = NayrexTextPrimary)
                }

                if (checkingSilent) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(vertical = 8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = NayrexCyan)
                        Text("Memeriksa sesi Google...", style = MaterialTheme.typography.bodyMedium, color = NayrexTextSecondary)
                    }
                }

                GoogleSignInButton(
                    onAuthSuccess = onAuthSuccess,
                    onAuthError = { msg -> errorMessage = msg },
                    modifier = Modifier.fillMaxWidth()
                )

                errorMessage?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodyMedium,
                        color = NayrexCrimson,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}
