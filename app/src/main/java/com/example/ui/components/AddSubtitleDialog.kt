package com.example.ui.components

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.ui.theme.CinemaCoral
import com.example.ui.theme.CinemaGradientColors
import com.example.ui.theme.CinemaPeach
import com.example.ui.theme.CinemaTintedSurface
import com.example.ui.theme.CinedorIcons
import com.example.ui.theme.GlassHairline
import com.example.ui.theme.GlassSoftRim
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Obsidian Luxe modal dialog to attach a custom subtitle file (.srt / .vtt / .ass)
 * from device storage or paste a direct subtitle URL, with optional auto-Bangla translation.
 */
@Composable
fun AddSubtitleDialog(
    onAddSubtitleFile: (uri: Uri, displayName: String, translateToBangla: Boolean) -> Unit,
    onAddSubtitleUrl: (url: String, label: String, translateToBangla: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var subtitleUrl by remember { mutableStateOf("") }
    var subtitleLabel by remember { mutableStateOf("") }
    var translateToBangla by remember { mutableStateOf(true) }
    var urlError by remember { mutableStateOf<String?>(null) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { pickedUri ->
        if (pickedUri != null) {
            var resolvedName = "Custom Subtitle.srt"
            runCatching {
                context.contentResolver.query(
                    pickedUri,
                    arrayOf(OpenableColumns.DISPLAY_NAME),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) {
                            resolvedName = cursor.getString(idx)?.takeIf { it.isNotBlank() } ?: resolvedName
                        }
                    }
                }
            }
            onAddSubtitleFile(pickedUri, resolvedName, translateToBangla)
            onDismiss()
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = ObsidianSurface,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, GlassHairline, RoundedCornerShape(22.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = CinedorIcons.ClosedCaption,
                            contentDescription = null,
                            tint = CinemaPeach,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Add Subtitle",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Auto Bangla conversion toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(ObsidianCard)
                        .border(0.8.dp, GlassSoftRim, RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "বাংলায় অনুবাদ (Auto Bangla)",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = TextPrimary
                        )
                        Text(
                            text = "Converts English subtitles into বাংলা automatically",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = translateToBangla,
                        onCheckedChange = { translateToBangla = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ObsidianBackground,
                            checkedTrackColor = CinemaCoral,
                            uncheckedThumbColor = TextSecondary,
                            uncheckedTrackColor = ObsidianSurface
                        )
                    )
                }

                // Device storage picker (.srt / .vtt / .ass)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .clip(CircleShape)
                        .background(Brush.horizontalGradient(CinemaGradientColors))
                        .clickable {
                            filePickerLauncher.launch(arrayOf("*/*"))
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = CinedorIcons.FolderCopy,
                            contentDescription = null,
                            tint = ObsidianBackground,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Select File (.SRT / .VTT / .ASS)",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = ObsidianBackground
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(modifier = Modifier.weight(1f), color = GlassSoftRim)
                    Text(
                        text = "OR PASTE LINK",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                    HorizontalDivider(modifier = Modifier.weight(1f), color = GlassSoftRim)
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ObsidianCard)
                        .border(0.85.dp, GlassSoftRim, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 11.dp)
                ) {
                    if (subtitleUrl.isEmpty()) {
                        Text(
                            text = "https://example.com/movie.srt or .vtt",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    }
                    BasicTextField(
                        value = subtitleUrl,
                        onValueChange = {
                            subtitleUrl = it
                            urlError = null
                        },
                        singleLine = true,
                        textStyle = TextStyle(color = TextPrimary, fontSize = 13.5.sp),
                        cursorBrush = SolidColor(CinemaPeach),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ObsidianCard)
                        .border(0.85.dp, GlassSoftRim, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    if (subtitleLabel.isEmpty()) {
                        Text(
                            text = "Label (optional, e.g. বাংলা Custom)",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    }
                    BasicTextField(
                        value = subtitleLabel,
                        onValueChange = { subtitleLabel = it },
                        singleLine = true,
                        textStyle = TextStyle(color = TextPrimary, fontSize = 13.5.sp),
                        cursorBrush = SolidColor(CinemaPeach),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (urlError != null) {
                    Text(
                        text = urlError!!,
                        style = MaterialTheme.typography.labelSmall,
                        color = CinemaCoral
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .clip(CircleShape)
                        .background(CinemaTintedSurface)
                        .border(0.85.dp, CinemaCoral.copy(alpha = 0.6f), CircleShape)
                        .clickable {
                            val clean = subtitleUrl.trim()
                            if (!clean.startsWith("http://", true) && !clean.startsWith("https://", true)) {
                                urlError = "Enter a valid http:// or https:// subtitle link"
                            } else {
                                onAddSubtitleUrl(
                                    clean,
                                    subtitleLabel.trim().ifBlank { if (translateToBangla) "বাংলা (Link)" else "Custom Link" },
                                    translateToBangla
                                )
                                onDismiss()
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Load Subtitle URL",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = CinemaPeach
                    )
                }
            }
        }
    }
}
