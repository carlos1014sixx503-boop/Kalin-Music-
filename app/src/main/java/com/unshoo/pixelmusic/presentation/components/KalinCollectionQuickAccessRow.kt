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
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.unshoo.pixelmusic.ui.theme.KalinDisplayFontFamily
import com.unshoo.pixelmusic.ui.theme.KalinGlassColors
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
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Text(
            text = "Tu Colección",
            color = KalinGlassColors.PearlText,
            fontFamily = KalinDisplayFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 19.sp,
            modifier = Modifier.padding(start = 2.dp, bottom = 10.dp)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            KalinQuickCard(
                label = "Descargadas",
                countText = "$downloadsCount offline",
                icon = Icons.Rounded.DownloadDone,
                accentColor = KalinGlassColors.IceBlueGlint,
                testTag = "home_quick_downloads_card",
                onClick = onDownloadsClick,
                modifier = Modifier.weight(1f)
            )
            KalinQuickCard(
                label = "Favoritos",
                countText = "$favoritesCount ${if (favoritesCount == 1) "tema" else "temas"}",
                icon = Icons.Rounded.Favorite,
                accentColor = KalinGlassColors.GlowMagenta,
                testTag = "home_quick_favorites_card",
                onClick = onFavoritesClick,
                modifier = Modifier.weight(1f)
            )
            KalinQuickCard(
                label = "Mis listas",
                countText = "$playlistsCount ${if (playlistsCount == 1) "lista" else "listas"}",
                icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                accentColor = KalinGlassColors.NeonPurple,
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
                                KalinGlassColors.IceBlueGlint.copy(alpha = 0.22f),
                                KalinGlassColors.GlassFillElevated,
                                KalinGlassColors.NeonPurple.copy(alpha = 0.26f)
                            )
                        )
                    )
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
                        text = "Importar playlist de YouTube",
                        color = KalinGlassColors.PearlText,
                        fontFamily = KalinDisplayFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Pega un enlace público o no listado (sin iniciar sesión)",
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
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.22f),
                        KalinGlassColors.GlassFillCard
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.55f),
                        KalinGlassColors.RimBrightSilver.copy(alpha = 0.22f)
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
