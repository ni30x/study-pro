package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.ui.components.LightPillar
import com.example.ui.viewmodel.StudyViewModel

// Pristine vector representation of the standard Google 'G' Logo
val GoogleGIcon: ImageVector
    get() = ImageVector.Builder(
        name = "GoogleGIcon",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(fill = androidx.compose.ui.graphics.SolidColor(Color(0xFFEA4335))) {
            moveTo(12f, 5.04f)
            curveTo(13.91f, 5.04f, 15.62f, 5.7f, 16.97f, 6.98f)
            lineTo(20.72f, 3.23f)
            curveTo(18.42f, 1.09f, 15.42f, 0f, 12f, 0f)
            curveTo(7.33f, 0f, 3.28f, 2.68f, 1.3f, 6.6f)
            lineTo(5.42f, 9.8f)
            curveTo(6.41f, 6.98f, 9.07f, 5.04f, 12f, 5.04f)
            close()
        }
        path(fill = androidx.compose.ui.graphics.SolidColor(Color(0xFF4285F4))) {
            moveTo(23.49f, 12.27f)
            curveTo(23.49f, 11.48f, 23.42f, 10.73f, 23.3f, 10f)
            horizontalLineTo(12f)
            verticalLineTo(14.51f)
            horizontalLineTo(18.47f)
            curveTo(18.18f, 15.99f, 17.34f, 17.24f, 16.08f, 18.09f)
            lineTo(20.09f, 21.2f)
            curveTo(22.43f, 19.04f, 23.49f, 15.93f, 23.49f, 12.27f)
            close()
        }
        path(fill = androidx.compose.ui.graphics.SolidColor(Color(0xFFFBBC05))) {
            moveTo(5.42f, 14.2f)
            lineTo(1.35f, 17.35f)
            curveTo(3.35f, 21.32f, 7.4f, 24f, 12f, 24f)
            curveTo(15.22f, 24f, 18.04f, 22.94f, 20.09f, 21.2f)
            lineTo(16.08f, 18.09f)
            curveTo(14.99f, 18.82f, 13.62f, 19.26f, 12f, 19.26f)
            curveTo(9.07f, 19.26f, 6.41f, 17.32f, 5.42f, 14.5f)
            close()
        }
        path(fill = androidx.compose.ui.graphics.SolidColor(Color(0xFF34A853))) {
            moveTo(5.42f, 14.2f)
            curveTo(5.17f, 13.43f, 5.03f, 12.63f, 5.03f, 11.8f)
            curveTo(5.03f, 10.97f, 5.17f, 10.17f, 5.42f, 9.4f)
            lineTo(1.3f, 6.2f)
            curveTo(0.48f, 7.88f, 0f, 9.78f, 0f, 11.8f)
            curveTo(0f, 13.82f, 0.48f, 15.72f, 1.3f, 17.4f)
            close()
        }
    }.build()

@Composable
fun GoogleSignInGate(
    viewModel: StudyViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isLoading by viewModel.firebaseIsLoading.collectAsState()
    val errorMsg by viewModel.firebaseError.collectAsState()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0C0E14)), // Deep Space Midnight Dark Theme
        contentAlignment = Alignment.Center
    ) {
        // --- COHESIVE SLATE AMBIENT GLOW BACKING ---
        LightPillar(
            modifier = Modifier.fillMaxSize(),
            topColor = Color(0xFF1E1B4B), // Custom Indigo
            bottomColor = Color(0xFF0F172A), // Custom Slate
            intensity = 0.55f,
            rotationSpeed = 0.3f
        )

        // --- CORE FOREGROUND CARD ---
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(28.dp)
        ) {
            // Animated App Logo Display
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF818CF8), Color(0xFF4F46E5))
                        )
                    )
                    .shadow(12.dp, RoundedCornerShape(24.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = "StudyPro App Icon",
                    tint = Color.White,
                    modifier = Modifier.size(40.dp)
                )
            }

            // Headings / Welcome Branding
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Welcome to StudyPro",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White,
                    letterSpacing = 0.5.sp,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Please authenticate with your Google account to secure offsite cloud backup, streak sync, and database storage parameters.",
                    fontSize = 13.sp,
                    color = Color.White.copy(alpha = 0.65f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // --- DECORATIVE AUTH BARRIELLE ---
            Column(
                modifier = Modifier.fillMaxWidth(0.9f),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        color = Color(0xFF818CF8),
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Opening Google Sign-In secure window...",
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        color = Color.White.copy(alpha = 0.5f)
                    )
                } else {
                    // --- THE PREMIUM MANDATOR_ONLY GOOGLE SIGN IN BUTTON ---
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .clip(RoundedCornerShape(26.dp))
                            .clickable {
                                viewModel.firebaseClearError()
                                val activity = context.findActivity()
                                if (activity != null) {
                                    viewModel.firebaseSignInWithGoogle(activity) { success ->
                                        if (success) {
                                            Toast.makeText(context, "Welcome to StudyPro!", Toast.LENGTH_SHORT).show()
                                        } else {
                                            Toast.makeText(context, "Could not sync Google Sign-In with Firebase.", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                } else {
                                    Toast.makeText(context, "Interactive Context Error", Toast.LENGTH_SHORT).show()
                                }
                            }
                            .border(
                                width = 1.dp,
                                color = Color.White.copy(alpha = 0.15f),
                                shape = RoundedCornerShape(26.dp)
                            )
                            .testTag("btn_google_signin"),
                        color = Color.White,
                        tonalElevation = 2.dp,
                        shadowElevation = 4.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = GoogleGIcon,
                                contentDescription = "Google Logo",
                                tint = Color.Unspecified,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "Sign in with Google",
                                color = Color(0xFF1E293B),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                errorMsg?.let { err ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 8.dp)
                    ) {
                        Text(
                            text = "Authentication Error: $err",
                            color = Color(0xFFEF4444),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )

                        val showsCertificateError = err.contains("hash", ignoreCase = true) || 
                                                    err.contains("certificate", ignoreCase = true) || 
                                                    err.contains("fingerprint", ignoreCase = true) || 
                                                    err.contains("signature", ignoreCase = true)

                        if (showsCertificateError) {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = Color(0xFF7F1D1D).copy(alpha = 0.45f)),
                                border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.4f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text("🔑", fontSize = 16.sp)
                                        Text(
                                            text = "Firebase Key Verification Required",
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        text = "Google Sign-In requires this app's certificate fingerprints in your Firebase project. To resolve, add these to your Firebase Console:",
                                        color = Color.White.copy(alpha = 0.85f),
                                        fontSize = 11.sp,
                                        lineHeight = 15.sp
                                    )

                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(Color.Black.copy(alpha = 0.3f), RoundedCornerShape(6.dp))
                                            .padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "SHA-1 Fingerprint (Copy this):",
                                            color = Color.White.copy(alpha = 0.5f),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        SelectionContainer {
                                            Text(
                                                text = "57:F2:F3:3C:F7:E3:C4:0A:02:5D:AF:3B:5F:66:DE:ED:71:41:09:0E",
                                                color = Color(0xFF818CF8),
                                                fontSize = 10.sp,
                                                fontFamily = FontFamily.Monospace
                                            )
                                        }

                                        Spacer(modifier = Modifier.height(4.dp))

                                        Text(
                                            text = "SHA-256 Fingerprint (Optional):",
                                            color = Color.White.copy(alpha = 0.5f),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        SelectionContainer {
                                            Text(
                                                text = "8B:80:97:E7:D5:A3:0E:7B:CB:4A:91:2E:78:47:63:8E:53:E3:93:BB:50:58:0F:D8:8E:45:36:FA:70:59:A9:4B",
                                                color = Color(0xFF34D399),
                                                fontSize = 10.sp,
                                                fontFamily = FontFamily.Monospace,
                                                lineHeight = 13.sp
                                            )
                                        }
                                    }

                                    Text(
                                        text = "Step-by-step setup guide:\n" +
                                                "1. Go to console.firebase.google.com and open project 'pro-study-nix'\n" +
                                                "2. Click the Gear ⚙️ icon -> 'Project settings'\n" +
                                                "3. Select the 'General' tab & scroll to 'Your apps'\n" +
                                                "4. Under package 'com.studypro', click 'Add fingerprint'\n" +
                                                "5. Paste the SHA-1 value from above and click Save.",
                                        color = Color(0xFFFCA5A5),
                                        fontSize = 11.sp,
                                        lineHeight = 15.sp
                                    )
                                }
                            }
                        }

                        if (err.contains("disabled", ignoreCase = true) || err.contains("not allowed", ignoreCase = true) || err.contains("provider", ignoreCase = true)) {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = Color(0xFF7F1D1D).copy(alpha = 0.45f)),
                                border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.4f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text("💡", fontSize = 16.sp)
                                        Text(
                                            text = "Firebase Setup Action Required",
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        text = "Please enable Google Sign-In inside your Firebase console. To do this:",
                                        color = Color.White.copy(alpha = 0.85f),
                                        fontSize = 11.sp,
                                        lineHeight = 15.sp
                                    )
                                    Text(
                                        text = "1. Go to console.firebase.google.com\n" +
                                                "2. Open your project 'pro-study-nix'\n" +
                                                "3. Under 'Build', select 'Authentication'\n" +
                                                "4. Click on the 'Sign-in method' tab\n" +
                                                "5. Add new provider 'Google', enable it and click Save.",
                                        color = Color(0xFFFCA5A5),
                                        fontSize = 11.sp,
                                        lineHeight = 15.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // --- SUBTLE PRIVACY POLICY DISCLOSURE AT BOTTOM ---
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = "STUDYPRO DIRECT INTENT AUTO-GATE - SECURED BY FIREBASE",
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.35f),
                textAlign = TextAlign.Center
            )
        }
    }
}

// Ext helper to retrieve Activity context in Composable hierarchy
fun android.content.Context.findActivity(): android.app.Activity? {
    var cur = this
    while (cur is android.content.ContextWrapper) {
        if (cur is android.app.Activity) return cur
        cur = cur.baseContext
    }
    return null
}
