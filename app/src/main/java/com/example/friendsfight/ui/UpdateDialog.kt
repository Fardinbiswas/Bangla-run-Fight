package com.example.friendsfight.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.friendsfight.update.UpdateCheckResult

/**
 * Game-themed startup/main-menu update notification dialog for Bangla City Protector.
 * Pressing UPDATE NOW opens the latest GitHub release/APK download without falsely marking
 * the update as installed. Pressing SKIP dismisses only for the current session.
 */
@Composable
fun UpdateDialog(
    update: UpdateCheckResult.UpdateAvailable,
    onSkip: () -> Unit
) {
    val context = LocalContext.current
    var statusMessage by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onSkip,
        properties = DialogProperties(dismissOnBackPress = true, dismissOnClickOutside = false)
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF101B33)),
            border = BorderStroke(2.2.dp, Color(0xFFFFD700)),
            modifier = Modifier.fillMaxWidth().padding(4.dp)
        ) {
            Column(
                modifier = Modifier
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF162749), Color(0xFF0E172C))
                        )
                    )
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.RocketLaunch,
                    contentDescription = null,
                    tint = Color(0xFFFFCA28),
                    modifier = Modifier.size(38.dp)
                )

                Text(
                    text = "Bangla City Protector",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color(0xFFFFD700),
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "🚀 নতুন আপডেট পাওয়া গেছে!",
                    style = MaterialTheme.typography.titleSmall,
                    color = Color(0xFF69F0AE),
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF091224),
                    border = BorderStroke(1.dp, Color(0xFF40C4FF).copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(horizontalAlignment = Alignment.Start) {
                            Text("Current Version", style = MaterialTheme.typography.labelSmall, color = Color.LightGray)
                            Text("v${update.currentVersion}", style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Latest Version", style = MaterialTheme.typography.labelSmall, color = Color(0xFF80D8FF))
                            Text(update.release.tagName, style = MaterialTheme.typography.titleSmall, color = Color(0xFFFFD700), fontWeight = FontWeight.Black)
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 170.dp)
                        .background(Color(0x66060D1A), RoundedCornerShape(12.dp))
                        .padding(12.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "What's New",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFFFCA28),
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = update.release.releaseNotes.ifBlank {
                            "New features, improvements and bug fixes are ready to install."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.92f)
                    )
                }

                if (statusMessage.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isError) Color(0xCC7F0000) else Color(0xCC0B3D2E),
                        border = BorderStroke(1.dp, if (isError) Color(0xFFFF5252) else Color(0xFF69F0AE)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = statusMessage,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onSkip,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.45f)),
                        modifier = Modifier.weight(1f).height(46.dp)
                    ) {
                        Text("SKIP", color = Color.White, fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = {
                            val apkUrl = update.release.apkDownloadUrl
                            if (apkUrl.isNullOrBlank()) {
                                isError = true
                                statusMessage = "APK download asset (BanglaCityProtector.apk) is missing in this release. Opening GitHub release page..."
                                openExternalUrl(context, update.release.releasePageUrl)
                            } else {
                                val opened = openExternalUrl(context, apkUrl)
                                if (opened) {
                                    isError = false
                                    statusMessage = "Downloading ${update.release.apkAssetName ?: "APK"}. When finished, open it and allow 'Install unknown apps' if Android asks."
                                } else {
                                    isError = true
                                    statusMessage = "Could not open browser. Visit GitHub Releases manually."
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFB300)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1.35f).height(46.dp)
                    ) {
                        Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("UPDATE NOW", color = Color.Black, fontWeight = FontWeight.Black)
                    }
                }
            }
        }
    }
}

private fun openExternalUrl(context: Context, url: String): Boolean {
    return try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: Exception) {
        false
    }
}
