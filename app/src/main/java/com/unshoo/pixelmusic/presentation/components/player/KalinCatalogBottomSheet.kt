package com.unshoo.pixelmusic.presentation.components.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.unshoo.pixelmusic.data.kalin.KalinVisualPreferences
import com.unshoo.pixelmusic.data.model.Song
import com.unshoo.pixelmusic.data.youtube.YouTubeAlbumDetail
import com.unshoo.pixelmusic.data.youtube.YouTubeAlbumRelease
import com.unshoo.pixelmusic.data.youtube.YouTubeArtistDiscography
import com.unshoo.pixelmusic.presentation.components.SmartImage
import com.unshoo.pixelmusic.presentation.viewmodel.KalinCatalogSheetState
import com.unshoo.pixelmusic.ui.theme.KalinDisplayFontFamily
import com.unshoo.pixelmusic.ui.theme.KalinGlassColors
import com.unshoo.pixelmusic.ui.theme.KalinLiquidGlassStyle
import com.unshoo.pixelmusic.ui.theme.KalinLiquidGlassTier
import com.unshoo.pixelmusic.ui.theme.kalinLiquidGlass
import com.unshoo.pixelmusic.utils.formatDuration

/**
 * Liquid Glass modal bottom sheet rendering:
 * - Real Artist Discography (top audio songs, albums, and singles)
 * - Real Album tracklist or Single view (strictly 1 song when it's a single)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KalinCatalogBottomSheet(
    state: KalinCatalogSheetState,
    onSongSelected: (Song, List<Song>, String) -> Unit,
    onReleaseSelected: (YouTubeAlbumRelease) -> Unit,
    onBack: () -> Unit,
    onDismiss: () -> Unit
) {
    if (state is KalinCatalogSheetState.Closed) return

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val palette = KalinVisualPreferences.state.collectAsStateWithLifecycle().value.palette

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF0E1529).copy(alpha = 0.94f),
        contentColor = KalinGlassColors.PearlText,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 18.dp)
                .testTag("kalin_catalog_sheet")
        ) {
            when (state) {
                is KalinCatalogSheetState.Loading -> {
                    CatalogHeaderRow(
                        label = state.header,
                        title = state.subtitle,
                        showBack = false,
                        accent = palette.primaryGlow,
                        onBack = onBack,
                        onDismiss = onDismiss
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = palette.primaryGlow)
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Cargando ${state.header.lowercase()}…",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = KalinDisplayFontFamily
                                ),
                                color = Color.White.copy(alpha = 0.72f)
                            )
                        }
                    }
                }

                is KalinCatalogSheetState.Error -> {
                    CatalogHeaderRow(
                        label = state.header,
                        title = state.subtitle,
                        showBack = false,
                        accent = palette.primaryGlow,
                        onBack = onBack,
                        onDismiss = onDismiss
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                            .padding(horizontal = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = KalinDisplayFontFamily
                            ),
                            color = Color.White.copy(alpha = 0.78f)
                        )
                    }
                }

                is KalinCatalogSheetState.ArtistDiscography -> {
                    ArtistDiscographyContent(
                        discography = state.discography,
                        accentPrimary = palette.primaryGlow,
                        accentSecondary = palette.accentGlow,
                        onSongSelected = onSongSelected,
                        onReleaseSelected = onReleaseSelected,
                        onDismiss = onDismiss
                    )
                }

                is KalinCatalogSheetState.AlbumView -> {
                    AlbumOrSingleContent(
                        detail = state.detail,
                        showBack = state.parentDiscography != null,
                        accentPrimary = palette.primaryGlow,
                        accentSecondary = palette.accentGlow,
                        onSongSelected = onSongSelected,
                        onBack = onBack,
                        onDismiss = onDismiss
                    )
                }

                KalinCatalogSheetState.Closed -> Unit
            }
        }
    }
}

@Composable
private fun CatalogHeaderRow(
    label: String,
    title: String,
    showBack: Boolean,
    accent: Color,
    onBack: () -> Unit,
    onDismiss: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showBack) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("catalog_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Volver",
                    tint = KalinGlassColors.PearlText
                )
            }
        }
        Column(modifier = Modifier.weight(1f).padding(start = if (showBack) 4.dp else 4.dp)) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = KalinDisplayFontFamily,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                ),
                color = accent
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = KalinDisplayFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = KalinGlassColors.PearlText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(
            onClick = onDismiss,
            modifier = Modifier.testTag("catalog_close_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Cerrar",
                tint = KalinGlassColors.PearlText
            )
        }
    }
}

@Composable
private fun ArtistDiscographyContent(
    discography: YouTubeArtistDiscography,
    accentPrimary: Color,
    accentSecondary: Color,
    onSongSelected: (Song, List<Song>, String) -> Unit,
    onReleaseSelected: (YouTubeAlbumRelease) -> Unit,
    onDismiss: () -> Unit
) {
    // Hero artist row
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (!discography.avatarUrl.isNullOrBlank()) {
            SmartImage(
                model = discography.avatarUrl,
                contentDescription = discography.artistName,
                shape = CircleShape,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(58.dp)
                    .border(1.5.dp, accentPrimary.copy(alpha = 0.7f), CircleShape)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(accentPrimary.copy(alpha = 0.22f))
                    .border(1.2.dp, accentPrimary.copy(alpha = 0.6f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = accentPrimary,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "DISCOGRAFÍA",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = KalinDisplayFontFamily,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.9.sp
                ),
                color = accentPrimary
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = discography.artistName,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = KalinDisplayFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = KalinGlassColors.PearlText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (discography.isVerified) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Rounded.Verified,
                        contentDescription = "Verificado",
                        tint = accentPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            val metaParts = buildList {
                if (discography.albums.isNotEmpty()) add("${discography.albums.size} álbumes")
                if (discography.singles.isNotEmpty()) add("${discography.singles.size} sencillos")
                if (isEmpty() && discography.topSongs.isNotEmpty()) add("${discography.topSongs.size} canciones")
            }.joinToString(" · ")
            if (metaParts.isNotBlank()) {
                Text(
                    text = metaParts,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = KalinDisplayFontFamily),
                    color = Color.White.copy(alpha = 0.68f)
                )
            }
        }
        IconButton(onClick = onDismiss) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Cerrar",
                tint = KalinGlassColors.PearlText
            )
        }
    }

    Spacer(modifier = Modifier.height(8.dp))

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 520.dp),
        contentPadding = PaddingValues(bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (discography.albums.isNotEmpty()) {
            item {
                SectionTitle("Álbumes", accentPrimary)
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(discography.albums, key = { it.url }) { release ->
                        ReleaseGlassCard(
                            release = release,
                            accentPrimary = accentPrimary,
                            accentSecondary = accentSecondary,
                            onClick = { onReleaseSelected(release) }
                        )
                    }
                }
            }
        }

        if (discography.singles.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(4.dp))
                SectionTitle("Sencillos", accentSecondary)
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(discography.singles, key = { it.url }) { release ->
                        ReleaseGlassCard(
                            release = release,
                            accentPrimary = accentSecondary,
                            accentSecondary = accentPrimary,
                            onClick = { onReleaseSelected(release) }
                        )
                    }
                }
            }
        }

        if (discography.topSongs.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(4.dp))
                SectionTitle("Canciones populares", accentPrimary)
            }
            itemsIndexed(discography.topSongs, key = { _, song -> song.id }) { index, song ->
                CatalogTrackRow(
                    index = index + 1,
                    song = song,
                    accentPrimary = accentPrimary,
                    accentSecondary = accentSecondary,
                    onClick = {
                        onSongSelected(song, discography.topSongs, discography.artistName)
                    },
                    modifier = Modifier.padding(horizontal = 18.dp)
                )
            }
        }
    }
}

@Composable
private fun AlbumOrSingleContent(
    detail: YouTubeAlbumDetail,
    showBack: Boolean,
    accentPrimary: Color,
    accentSecondary: Color,
    onSongSelected: (Song, List<Song>, String) -> Unit,
    onBack: () -> Unit,
    onDismiss: () -> Unit
) {
    val badgeLabel = if (detail.isSingle) "Sencillo" else "Álbum"
    CatalogHeaderRow(
        label = badgeLabel,
        title = detail.title,
        showBack = showBack,
        accent = accentPrimary,
        onBack = onBack,
        onDismiss = onDismiss
    )

    // Cover + info banner
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 6.dp)
            .kalinLiquidGlass(
                shape = RoundedCornerShape(22.dp),
                tier = KalinLiquidGlassTier.CARD_POLISHED,
                style = KalinLiquidGlassStyle(
                    tintColor = Color(0xFF17223B),
                    tintAlpha = 0.42f,
                    milkyVeilAlpha = 0.08f,
                    cyanEdgeColor = accentPrimary,
                    violetEdgeColor = accentSecondary,
                    lateralGlowAlpha = 0.36f,
                    ambientShadowElevation = 6.dp,
                    grainAlpha = 0.14f
                ),
                dynamicGlow = accentPrimary
            )
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (!detail.artworkUrl.isNullOrBlank()) {
            SmartImage(
                model = detail.artworkUrl,
                contentDescription = detail.title,
                shape = RoundedCornerShape(14.dp),
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(72.dp)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accentPrimary.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Album,
                    contentDescription = null,
                    tint = accentPrimary,
                    modifier = Modifier.size(34.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = detail.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = KalinDisplayFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = KalinGlassColors.PearlText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            val subtitle = buildList {
                if (detail.artist.isNotBlank()) add(detail.artist)
                if (!detail.year.isNullOrBlank()) add(detail.year)
                add(if (detail.isSingle) "Sencillo · 1 canción" else "${detail.songs.size} canciones")
            }.joinToString(" · ")
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = KalinDisplayFontFamily),
                color = Color.White.copy(alpha = 0.72f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }

    Spacer(modifier = Modifier.height(10.dp))

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 420.dp),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        itemsIndexed(detail.songs, key = { idx, item -> "${item.id}_$idx" }) { idx, item ->
            CatalogTrackRow(
                index = idx + 1,
                song = item,
                accentPrimary = accentPrimary,
                accentSecondary = accentSecondary,
                onClick = { onSongSelected(item, detail.songs, detail.title) }
            )
        }
    }
}

@Composable
private fun SectionTitle(title: String, accent: Color) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(
            fontFamily = KalinDisplayFontFamily,
            fontWeight = FontWeight.Bold
        ),
        color = accent,
        modifier = Modifier.padding(horizontal = 18.dp)
    )
}

@Composable
private fun ReleaseGlassCard(
    release: YouTubeAlbumRelease,
    accentPrimary: Color,
    accentSecondary: Color,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(138.dp)
            .kalinLiquidGlass(
                shape = RoundedCornerShape(18.dp),
                tier = KalinLiquidGlassTier.CARD_POLISHED,
                style = KalinLiquidGlassStyle(
                    tintColor = Color(0xFF17223B),
                    tintAlpha = 0.40f,
                    milkyVeilAlpha = 0.08f,
                    cyanEdgeColor = accentPrimary,
                    violetEdgeColor = accentSecondary,
                    lateralGlowAlpha = 0.34f,
                    ambientShadowElevation = 6.dp,
                    grainAlpha = 0.14f
                ),
                dynamicGlow = accentPrimary
            )
            .clickable(onClick = onClick)
            .padding(10.dp)
            .testTag("catalog_release_${release.id}")
    ) {
        if (!release.artworkUrl.isNullOrBlank()) {
            SmartImage(
                model = release.artworkUrl,
                contentDescription = release.title,
                shape = RoundedCornerShape(12.dp),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(118.dp)
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(118.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accentPrimary.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Album,
                    contentDescription = null,
                    tint = accentPrimary,
                    modifier = Modifier.size(34.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = release.title,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = KalinDisplayFontFamily,
                fontWeight = FontWeight.SemiBold
            ),
            color = KalinGlassColors.PearlText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        val meta = buildList {
            if (!release.year.isNullOrBlank()) add(release.year)
            if (release.isSingle) add("Sencillo")
            else if (release.trackCount > 0) add("${release.trackCount} pistas")
        }.joinToString(" · ")
        if (meta.isNotBlank()) {
            Text(
                text = meta,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = KalinDisplayFontFamily),
                color = Color.White.copy(alpha = 0.65f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CatalogTrackRow(
    index: Int,
    song: Song,
    accentPrimary: Color,
    accentSecondary: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .kalinLiquidGlass(
                shape = RoundedCornerShape(16.dp),
                tier = KalinLiquidGlassTier.CARD_POLISHED,
                style = KalinLiquidGlassStyle(
                    tintColor = Color(0xFF14224A),
                    tintAlpha = 0.36f,
                    milkyVeilAlpha = 0.07f,
                    cyanEdgeColor = accentPrimary,
                    violetEdgeColor = accentSecondary,
                    lateralGlowAlpha = 0.28f,
                    ambientShadowElevation = 4.dp,
                    grainAlpha = 0.12f
                ),
                dynamicGlow = accentPrimary
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = index.toString(),
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = KalinDisplayFontFamily,
                fontWeight = FontWeight.Bold
            ),
            color = Color.White.copy(alpha = 0.56f),
            modifier = Modifier.width(22.dp)
        )
        SmartImage(
            model = song.albumArtUriString,
            contentDescription = song.title,
            shape = RoundedCornerShape(10.dp),
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(44.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = KalinDisplayFontFamily,
                    fontWeight = FontWeight.SemiBold
                ),
                color = KalinGlassColors.PearlText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = buildString {
                    append(song.displayArtist)
                    if (song.duration > 0L) {
                        append(" · ")
                        append(formatDuration(song.duration))
                    }
                },
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = KalinDisplayFontFamily),
                color = Color.White.copy(alpha = 0.68f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.Rounded.PlayArrow,
            contentDescription = "Reproducir",
            tint = accentPrimary,
            modifier = Modifier.size(22.dp)
        )
    }
}
