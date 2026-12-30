package com.unshoo.pixelmusic.presentation.components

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.unshoo.pixelmusic.data.kalin.KalinVisualPreferences
import com.unshoo.pixelmusic.ui.theme.KalinDisplayFontFamily
import com.unshoo.pixelmusic.ui.theme.KalinGlassColors
import com.unshoo.pixelmusic.ui.theme.kalinFrostedGrainOverlay
import com.unshoo.pixelmusic.ui.theme.kalinGlassBorderBrush

@Composable
fun KalinCollectionQuickAccessRow(
    downloadsCount: Int,
    favoritesCount: Int,
    playlistsCount: Int,
    onDownloadsClick: () -> Unit,
    onFavoritesClick: () -> Unit,
    onPlaylistsClick: () -> Unit,
    onImportYouTubeClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val visualState = KalinVisualPreferences.state.collectAsStateWithLifecycle().value
    val isMeshGrain = visualState.isMeshGrainActive

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 2.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Tu Colección",
                color = KalinGlassColors.PearlText,
                fontFamily = KalinDisplayFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 19.sp
            )

            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(50))
                    .clickable { KalinVisualPreferences.toggleBackdropStyle(context) }
                    .testTag("home_toggle_backdrop_style_button"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (isMeshGrain) {
                                Color.White.copy(alpha = 0.10f)
                            } else {
                                KalinGlassColors.AquaCyan.copy(alpha = 0.14f)
                            }
                        )
                        .kalinFrostedGrainOverlay(enabled = isMeshGrain, alpha = 0.30f)
                        .border(
                            width = 0.9.dp,
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    KalinGlassColors.AquaCyan.copy(alpha = 0.52f),
                                    KalinGlassColors.NovaViolet.copy(alpha = 0.44f)
                                )
                            ),
                            shape = RoundedCornerShape(50)
                        )
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = if (isMeshGrain) Icons.Rounded.Restore else Icons.Rounded.AutoAwesome,
                        contentDescription = if (isMeshGrain) {
                            "Volver al estilo anterior"
                        } else {
                            "Activar estilo Mesh Grain"
                        },
                        tint = KalinGlassColors.AquaCyan,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (isMeshGrain) "Volver al actual" else "Mesh · Grain",
                        color = KalinGlassColors.PearlText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            KalinQuickCard(
                label = "Descargadas",
                countText = "$downloadsCount offline",
                icon = Icons.Rounded.DownloadDone,
                accentColor = KalinGlassColors.IceBlueGlint,
                isMeshGrain = isMeshGrain,
                testTag = "home_quick_downloads_card",
                onClick = onDownloadsClick,
                modifier = Modifier.weight(1f)
            )
            KalinQuickCard(
                label = "Favoritos",
                countText = "$favoritesCount ${if (favoritesCount == 1) "tema" else "temas"}",
                icon = Icons.Rounded.Favorite,
                accentColor = KalinGlassColors.GlowMagenta,
                isMeshGrain = isMeshGrain,
                testTag = "home_quick_favorites_card",
                onClick = onFavoritesClick,
                modifier = Modifier.weight(1f)
            )
            KalinQuickCard(
                label = "Mis listas",
                countText = "$playlistsCount ${if (playlistsCount == 1) "lista" else "listas"}",
                icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                accentColor = KalinGlassColors.NeonPurple,
                isMeshGrain = isMeshGrain,
                testTag = "home_quick_playlists_card",
                onClick = onPlaylistsClick,
                modifier = Modifier.weight(1f)
            )
        }
        if (onImportYouTubeClick != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                KalinGlassColors.IceBlueGlint.copy(alpha = if (isMeshGrain) 0.16f else 0.22f),
                                KalinGlassColors.GlassFillElevated.copy(alpha = if (isMeshGrain) 0.44f else 0.66f),
                                KalinGlassColors.NeonPurple.copy(alpha = if (isMeshGrain) 0.18f else 0.26f)
                            )
                        )
                    )
                    .kalinFrostedGrainOverlay(enabled = isMeshGrain, alpha = 0.34f)
                    .border(
                        width = 1.dp,
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                KalinGlassColors.IceBlueGlint.copy(alpha = 0.65f),
                                KalinGlassColors.NeonPurple.copy(alpha = 0.55f)
                            )
                        ),
                        shape = RoundedCornerShape(18.dp)
                    )
                    .clickable(onClick = onImportYouTubeClick)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .testTag("home_import_youtube_playlist_card"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(KalinGlassColors.IceBlueGlint.copy(alpha = 0.22f))
                        .border(1.dp, KalinGlassColors.IceBlueGlint.copy(alpha = 0.58f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Link,
                        contentDescription = "Importar playlist de YouTube",
                        tint = KalinGlassColors.IceBlueGlint,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Importar playlists",
                        color = KalinGlassColors.PearlText,
                        fontFamily = KalinDisplayFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "YouTube · Spotify · Apple Music (enlaces públicos)",
                        color = KalinGlassColors.LavenderMuted,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = KalinGlassColors.IceBlueGlint,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun KalinQuickCard(
    label: String,
    countText: String,
    icon: ImageVector,
    accentColor: Color,
    isMeshGrain: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.verticalGradient(
                    colors = if (isMeshGrain) {
                        listOf(
                            accentColor.copy(alpha = 0.16f),
                            Color.White.copy(alpha = 0.06f),
                            KalinGlassColors.GlassFillCard.copy(alpha = 0.36f)
                        )
                    } else {
                        listOf(
                            accentColor.copy(alpha = 0.22f),
                            KalinGlassColors.GlassFillCard
                        )
                    }
                )
            )
            .kalinFrostedGrainOverlay(enabled = isMeshGrain, alpha = 0.34f)
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        accentColor.copy(alpha = if (isMeshGrain) 0.48f else 0.55f),
                        KalinGlassColors.RimBrightSilver.copy(alpha = if (isMeshGrain) 0.38f else 0.22f)
                    )
                ),
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.Start
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(accentColor.copy(alpha = 0.22f))
                .border(1.dp, accentColor.copy(alpha = 0.5f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accentColor,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = label,
            color = KalinGlassColors.PearlText,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = countText,
            color = KalinGlassColors.LavenderMuted,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
