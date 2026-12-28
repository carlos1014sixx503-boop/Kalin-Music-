package com.unshoo.pixelmusic.presentation.components

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.unshoo.pixelmusic.data.kalin.KalinPlaylistSource
import com.unshoo.pixelmusic.ui.theme.KalinDisplayFontFamily
import com.unshoo.pixelmusic.ui.theme.KalinGlassColors

@Composable
fun KalinImportYouTubePlaylistDialog(
    urlValue: String,
    customNameValue: String,
    isImporting: Boolean,
    errorMessage: String?,
    progressText: String? = null,
    onUrlChange: (String) -> Unit,
    onCustomNameChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onImportConfirm: () -> Unit
) {
    val context = LocalContext.current
    val detectedSource = remember(urlValue) { KalinPlaylistSource.detectFromInput(urlValue) }

    AlertDialog(
        onDismissRequest = { if (!isImporting) onDismiss() },
        containerColor = Color(0xFF0E1736),
        titleContentColor = KalinGlassColors.PearlText,
        textContentColor = KalinGlassColors.LavenderMuted,
        shape = RoundedCornerShape(24.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Link,
                    contentDescription = null,
                    tint = KalinGlassColors.IceBlueGlint,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Importar playlist",
                    fontFamily = KalinDisplayFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 19.sp
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SourceBadgePill(
                        label = "YouTube",
                        accent = KalinGlassColors.IceBlueGlint,
                        highlighted = detectedSource == KalinPlaylistSource.YOUTUBE,
                        modifier = Modifier.weight(1f)
                    )
                    SourceBadgePill(
                        label = "Spotify",
                        accent = Color(0xFF1ED760),
                        highlighted = detectedSource == KalinPlaylistSource.SPOTIFY,
                        modifier = Modifier.weight(1f)
                    )
                    SourceBadgePill(
                        label = "Apple",
                        accent = Color(0xFFFF5C8D),
                        highlighted = detectedSource == KalinPlaylistSource.APPLE_MUSIC,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text(
                    text = "Pega un enlace público de YouTube, Spotify o Apple Music (no requiere iniciar sesión). En Spotify y Apple Music se emparejan hasta 40 canciones automáticamente.",
                    color = KalinGlassColors.LavenderMuted,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )

                OutlinedTextField(
                    value = urlValue,
                    onValueChange = onUrlChange,
                    enabled = !isImporting,
                    singleLine = true,
                    label = { Text("Enlace de la lista") },
                    placeholder = { Text("YouTube, Spotify o Apple Music") },
                    trailingIcon = {
                        IconButton(
                            enabled = !isImporting,
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                val pasted = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty().trim()
                                if (pasted.isNotEmpty()) {
                                    onUrlChange(pasted)
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("yt_import_paste_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentPaste,
                                contentDescription = "Pegar enlace",
                                tint = KalinGlassColors.IceBlueGlint
                            )
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = KalinGlassColors.PearlText,
                        unfocusedTextColor = KalinGlassColors.PearlText,
                        focusedBorderColor = KalinGlassColors.IceBlueGlint,
                        unfocusedBorderColor = KalinGlassColors.RimBrightSilver,
                        focusedLabelColor = KalinGlassColors.IceBlueGlint,
                        unfocusedLabelColor = KalinGlassColors.LavenderMuted,
                        cursorColor = KalinGlassColors.IceBlueGlint
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("yt_import_url_input")
                )

                OutlinedTextField(
                    value = customNameValue,
                    onValueChange = onCustomNameChange,
                    enabled = !isImporting,
                    singleLine = true,
                    label = { Text("Nombre (opcional)") },
                    placeholder = { Text("Usa el nombre original si lo dejas vacío") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = KalinGlassColors.PearlText,
                        unfocusedTextColor = KalinGlassColors.PearlText,
                        focusedBorderColor = KalinGlassColors.NeonPurple,
                        unfocusedBorderColor = KalinGlassColors.RimBrightSilver,
                        focusedLabelColor = KalinGlassColors.NeonPurple,
                        unfocusedLabelColor = KalinGlassColors.LavenderMuted,
                        cursorColor = KalinGlassColors.NeonPurple
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("yt_import_name_input")
                )

                if (isImporting) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = KalinGlassColors.IceBlueGlint,
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = progressText?.takeIf { it.isNotBlank() } ?: "Leyendo canciones de la lista...",
                            color = KalinGlassColors.IceBlueGlint,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                } else if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        color = Color(0xFFFF8AA6),
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onImportConfirm,
                enabled = !isImporting && urlValue.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = KalinGlassColors.IceBlueGlint,
                    contentColor = KalinGlassColors.VoidBlack
                ),
                modifier = Modifier.testTag("yt_import_confirm_button")
            ) {
                Text(
                    text = if (isImporting) "Importando..." else "Importar",
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isImporting
            ) {
                Text("Cancelar", color = KalinGlassColors.LavenderMuted)
            }
        }
    )
}

@Composable
private fun SourceBadgePill(
    label: String,
    accent: Color,
    highlighted: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (highlighted) accent.copy(alpha = 0.28f) else KalinGlassColors.GlassFillDark)
            .border(
                width = 1.dp,
                color = if (highlighted) accent.copy(alpha = 0.85f) else KalinGlassColors.RimBrightSilver.copy(alpha = 0.18f),
                shape = RoundedCornerShape(10.dp)
            )
            .padding(vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (highlighted) accent else KalinGlassColors.LavenderMuted,
            fontSize = 11.sp,
            fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}
