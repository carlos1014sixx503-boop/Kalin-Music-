package com.unshoo.pixelmusic.presentation.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.unshoo.pixelmusic.data.model.Playlist
import com.unshoo.pixelmusic.data.model.Song
import com.unshoo.pixelmusic.data.model.isSmartPlaylist
import com.unshoo.pixelmusic.presentation.components.KalinImportYouTubePlaylistDialog
import com.unshoo.pixelmusic.presentation.components.MiniPlayerHeight
import com.unshoo.pixelmusic.presentation.components.SmartImage
import com.unshoo.pixelmusic.presentation.navigation.Screen
import com.unshoo.pixelmusic.presentation.navigation.navigateSafely
import com.unshoo.pixelmusic.presentation.viewmodel.KalinCollectionDownload
import com.unshoo.pixelmusic.presentation.viewmodel.KalinCollectionViewModel
import com.unshoo.pixelmusic.presentation.viewmodel.PlayerViewModel
import com.unshoo.pixelmusic.presentation.viewmodel.PlaylistViewModel
import com.unshoo.pixelmusic.ui.theme.KalinDisplayFontFamily
import com.unshoo.pixelmusic.ui.theme.KalinGlassColors
import com.unshoo.pixelmusic.ui.theme.KalinLiquidBackdrop
import com.unshoo.pixelmusic.ui.theme.kalinGlassBorderBrush
import com.unshoo.pixelmusic.utils.formatDuration
import java.util.Locale
import kotlinx.coroutines.flow.map

private enum class KalinCollectionTab(val routeKey: String, val label: String) {
    DOWNLOADS("downloads", "Descargadas"),
    FAVORITES("favorites", "Favoritos"),
    PLAYLISTS("playlists", "Mis listas");

    companion object {
        fun fromKey(key: String?): KalinCollectionTab =
            entries.firstOrNull { it.routeKey.equals(key, ignoreCase = true) } ?: DOWNLOADS
    }
}

@Composable
fun KalinCollectionScreen(
    initialTabKey: String,
    navController: NavController,
    playerViewModel: PlayerViewModel,
    collectionViewModel: KalinCollectionViewModel = hiltViewModel(),
    playlistViewModel: PlaylistViewModel = hiltViewModel()
) {
    var activeTab by rememberSaveable(initialTabKey) {
        mutableStateOf(KalinCollectionTab.fromKey(initialTabKey))
    }

    val downloadedItems by collectionViewModel.downloadedItems.collectAsStateWithLifecycle()
    val totalDownloadedBytes by collectionViewModel.totalDownloadedBytes.collectAsStateWithLifecycle()
    val favoriteSongs by collectionViewModel.favoriteSongs.collectAsStateWithLifecycle()
    val playlistUiState by playlistViewModel.uiState.collectAsStateWithLifecycle()
    val userPlaylists = remember(playlistUiState.playlists) {
        playlistUiState.playlists.filterNot { it.isSmartPlaylist }
    }
    val currentSong by remember(playerViewModel.stablePlayerState) {
        playerViewModel.stablePlayerState.map { it.currentSong }
    }.collectAsStateWithLifecycle(initialValue = null)

    val context = LocalContext.current
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    var showImportYouTubeDialog by remember { mutableStateOf(false) }
    var importYouTubeUrl by remember { mutableStateOf("") }
    var importYouTubeCustomName by remember { mutableStateOf("") }
    var isImportingYouTube by remember { mutableStateOf(false) }
    var importYouTubeProgress by remember { mutableStateOf<String?>(null) }
    var importYouTubeError by remember { mutableStateOf<String?>(null) }
    var pendingDeleteDownload by remember { mutableStateOf<KalinCollectionDownload?>(null) }
    var pendingDeletePlaylist by remember { mutableStateOf<Playlist?>(null) }

    val bottomInsetPadding = if (currentSong != null) MiniPlayerHeight + 92.dp else 96.dp

    Box(modifier = Modifier.fillMaxSize()) {
        KalinLiquidBackdrop(intensity = 0.88f)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(KalinGlassColors.GlassFillDark)
                        .border(1.dp, kalinGlassBorderBrush(), CircleShape)
                        .clickable { navController.popBackStack() }
                        .testTag("collection_back_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Volver",
                        tint = KalinGlassColors.PearlText,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Tu Colección",
                        color = KalinGlassColors.PearlText,
                        fontFamily = KalinDisplayFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Descargas offline, favoritos y listas de Kalin Music",
                        color = KalinGlassColors.LavenderMuted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Segmented tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(KalinGlassColors.GlassFillDock)
                    .border(1.dp, kalinGlassBorderBrush(0.26f, 0.34f, 0.28f), RoundedCornerShape(20.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                KalinCollectionTab.entries.forEach { tab ->
                    val count = when (tab) {
                        KalinCollectionTab.DOWNLOADS -> downloadedItems.size
                        KalinCollectionTab.FAVORITES -> favoriteSongs.size
                        KalinCollectionTab.PLAYLISTS -> userPlaylists.size
                    }
                    val selected = activeTab == tab
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (selected) {
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            KalinGlassColors.IceBlueGlint.copy(alpha = 0.28f),
                                            KalinGlassColors.NeonPurple.copy(alpha = 0.36f)
                                        )
                                    )
                                } else {
                                    Brush.horizontalGradient(
                                        colors = listOf(Color.Transparent, Color.Transparent)
                                    )
                                }
                            )
                            .then(
                                if (selected) {
                                    Modifier.border(
                                        1.dp,
                                        Brush.horizontalGradient(
                                            listOf(
                                                KalinGlassColors.IceBlueGlint.copy(alpha = 0.65f),
                                                KalinGlassColors.NeonPurple.copy(alpha = 0.65f)
                                            )
                                        ),
                                        RoundedCornerShape(16.dp)
                                    )
                                } else Modifier
                            )
                            .clickable { activeTab = tab }
                            .testTag("collection_tab_${tab.routeKey}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = tab.label,
                                color = if (selected) KalinGlassColors.PearlText else KalinGlassColors.LavenderMuted,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$count",
                                color = if (selected) KalinGlassColors.IceBlueGlint else KalinGlassColors.LavenderMuted.copy(alpha = 0.8f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            AnimatedContent(
                targetState = activeTab,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "kalin_collection_tab_transition",
                modifier = Modifier.weight(1f)
            ) { tab ->
                when (tab) {
                    KalinCollectionTab.DOWNLOADS -> DownloadsTabContent(
                        entries = downloadedItems,
                        totalBytes = totalDownloadedBytes,
                        bottomPadding = bottomInsetPadding,
                        onPlayAll = {
                            val songs = downloadedItems.map { it.item.song }
                            if (songs.isNotEmpty()) {
                                playerViewModel.showAndPlaySong(
                                    song = songs.first(),
                                    contextSongs = songs,
                                    queueName = "Descargadas",
                                    indexInQueue = 0
                                )
                            }
                        },
                        onShuffleAll = {
                            val songs = downloadedItems.map { it.item.song }
                            if (songs.isNotEmpty()) {
                                playerViewModel.playSongsShuffled(
                                    songsToPlay = songs,
                                    queueName = "Descargadas",
                                    startAtZero = true
                                )
                            }
                        },
                        onPlayItem = { index ->
                            val songs = downloadedItems.map { it.item.song }
                            playerViewModel.showAndPlaySong(
                                song = songs[index],
                                contextSongs = songs,
                                queueName = "Descargadas",
                                indexInQueue = index
                            )
                        },
                        onDeleteClick = { entry -> pendingDeleteDownload = entry }
                    )

                    KalinCollectionTab.FAVORITES -> FavoritesTabContent(
                        songs = favoriteSongs,
                        bottomPadding = bottomInsetPadding,
                        onPlayAll = {
                            if (favoriteSongs.isNotEmpty()) {
                                playerViewModel.showAndPlaySong(
                                    song = favoriteSongs.first(),
                                    contextSongs = favoriteSongs,
                                    queueName = "Favoritos",
                                    indexInQueue = 0
                                )
                            }
                        },
                        onShuffleAll = {
                            if (favoriteSongs.isNotEmpty()) {
                                playerViewModel.playSongsShuffled(
                                    songsToPlay = favoriteSongs,
                                    queueName = "Favoritos",
                                    startAtZero = true
                                )
                            }
                        },
                        onPlayItem = { index ->
                            playerViewModel.showAndPlaySong(
                                song = favoriteSongs[index],
                                contextSongs = favoriteSongs,
                                queueName = "Favoritos",
                                indexInQueue = index
                            )
                        },
                        onRemoveFavorite = { song ->
                            playerViewModel.toggleFavoriteSpecificSong(song, removing = true)
                            collectionViewModel.removeFavoriteSnapshot(song.id)
                        }
                    )

                    KalinCollectionTab.PLAYLISTS -> PlaylistsTabContent(
                        playlists = userPlaylists,
                        bottomPadding = bottomInsetPadding,
                        onCreateClick = {
                            newPlaylistName = ""
                            showCreatePlaylistDialog = true
                        },
                        onImportYouTubeClick = {
                            importYouTubeUrl = ""
                            importYouTubeCustomName = ""
                            importYouTubeError = null
                            showImportYouTubeDialog = true
                        },
                        onOpenPlaylist = { playlist ->
                            navController.navigateSafely(Screen.PlaylistDetail.createRoute(playlist.id))
                        },
                        onDeleteClick = { playlist ->
                            pendingDeletePlaylist = playlist
                        }
                    )
                }
            }
        }
    }

    if (showCreatePlaylistDialog) {
        AlertDialog(
            onDismissRequest = { showCreatePlaylistDialog = false },
            containerColor = Color(0xFF0E1736),
            titleContentColor = KalinGlassColors.PearlText,
            textContentColor = KalinGlassColors.LavenderMuted,
            title = {
                Text(
                    text = "Nueva lista",
                    fontFamily = KalinDisplayFontFamily,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    singleLine = true,
                    placeholder = { Text("Ej. Mis favoritas, Gimnasio...") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = KalinGlassColors.PearlText,
                        unfocusedTextColor = KalinGlassColors.PearlText,
                        focusedBorderColor = KalinGlassColors.IceBlueGlint,
                        unfocusedBorderColor = KalinGlassColors.RimBrightSilver,
                        cursorColor = KalinGlassColors.IceBlueGlint
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_playlist_name_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = newPlaylistName.trim()
                        if (trimmed.isNotEmpty()) {
                            playlistViewModel.createPlaylist(name = trimmed)
                            showCreatePlaylistDialog = false
                            newPlaylistName = ""
                        }
                    },
                    enabled = newPlaylistName.trim().isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KalinGlassColors.NeonPurple,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("create_playlist_confirm_button")
                ) {
                    Text("Crear")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylistDialog = false }) {
                    Text("Cancelar", color = KalinGlassColors.LavenderMuted)
                }
            }
        )
    }

    if (showImportYouTubeDialog) {
        KalinImportYouTubePlaylistDialog(
            urlValue = importYouTubeUrl,
            customNameValue = importYouTubeCustomName,
            isImporting = isImportingYouTube,
            errorMessage = importYouTubeError,
            progressText = importYouTubeProgress,
            onUrlChange = {
                importYouTubeUrl = it
                importYouTubeError = null
            },
            onCustomNameChange = { importYouTubeCustomName = it },
            onDismiss = {
                showImportYouTubeDialog = false
                importYouTubeProgress = null
                importYouTubeError = null
            },
            onImportConfirm = {
                isImportingYouTube = true
                importYouTubeProgress = "Leyendo playlist..."
                importYouTubeError = null
                playlistViewModel.importExternalPlaylist(
                    rawUrl = importYouTubeUrl,
                    customName = importYouTubeCustomName.takeIf { it.isNotBlank() },
                    onProgress = { msg -> importYouTubeProgress = msg }
                ) { result ->
                    isImportingYouTube = false
                    importYouTubeProgress = null
                    result.onSuccess { (name, count, sourceLabel) ->
                        showImportYouTubeDialog = false
                        importYouTubeUrl = ""
                        importYouTubeCustomName = ""
                        Toast.makeText(
                            context,
                            "Importada «$name» desde $sourceLabel ($count canciones)",
                            Toast.LENGTH_LONG
                        ).show()
                    }.onFailure { err ->
                        importYouTubeError = err.message ?: "No se pudo importar la lista."
                    }
                }
            }
        )
    }

    pendingDeleteDownload?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteDownload = null },
            containerColor = Color(0xFF0E1736),
            titleContentColor = KalinGlassColors.PearlText,
            textContentColor = KalinGlassColors.LavenderMuted,
            title = { Text("Eliminar descarga") },
            text = {
                Text("¿Deseas borrar \"${target.item.song.title}\" del almacenamiento del teléfono?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        collectionViewModel.deleteDownloadedItem(target)
                        pendingDeleteDownload = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFD946EF),
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("confirm_delete_download_button")
                ) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteDownload = null }) {
                    Text("Cancelar", color = KalinGlassColors.LavenderMuted)
                }
            }
        )
    }

    pendingDeletePlaylist?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeletePlaylist = null },
            containerColor = Color(0xFF0E1736),
            titleContentColor = KalinGlassColors.PearlText,
            textContentColor = KalinGlassColors.LavenderMuted,
            title = { Text("Eliminar lista") },
            text = {
                Text("¿Deseas eliminar la lista \"${target.name}\"? Las canciones no se borrarán de tu teléfono.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        playlistViewModel.deletePlaylist(target.id)
                        pendingDeletePlaylist = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFD946EF),
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("confirm_delete_playlist_button")
                ) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeletePlaylist = null }) {
                    Text("Cancelar", color = KalinGlassColors.LavenderMuted)
                }
            }
        )
    }
}

@Composable
private fun DownloadsTabContent(
    entries: List<KalinCollectionDownload>,
    totalBytes: Long,
    bottomPadding: androidx.compose.ui.unit.Dp,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit,
    onPlayItem: (Int) -> Unit,
    onDeleteClick: (KalinCollectionDownload) -> Unit
) {
    if (entries.isEmpty()) {
        CollectionEmptyState(
            icon = Icons.Rounded.DownloadDone,
            title = "Aún no hay descargas",
            subtitle = "Abre el menú ⋮ en el reproductor y pulsa «Descargar» para guardar canciones y escucharlas sin internet."
        )
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "downloads_summary") {
            CollectionSummaryBanner(
                headline = "${entries.size} ${if (entries.size == 1) "canción" else "canciones"} offline",
                subtitle = "Espacio usado: ${KalinCollectionViewModel.formatKalinBytes(totalBytes)}",
                onPlayAll = onPlayAll,
                onShuffleAll = onShuffleAll
            )
        }
        itemsIndexed(
            items = entries,
            key = { _, entry -> entry.item.file.absolutePath }
        ) { index, entry ->
            val song = entry.item.song
            val ext = entry.item.file.extension.uppercase(Locale.US).ifBlank { "AUDIO" }
            val sizeLabel = KalinCollectionViewModel.formatKalinBytes(entry.item.sizeBytes)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(KalinGlassColors.GlassFillCard)
                    .border(1.dp, kalinGlassBorderBrush(0.22f, 0.28f, 0.26f), RoundedCornerShape(18.dp))
                    .clickable { onPlayItem(index) }
                    .padding(start = 10.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(KalinGlassColors.CosmosSlate),
                    contentAlignment = Alignment.Center
                ) {
                    if (!song.albumArtUriString.isNullOrBlank()) {
                        SmartImage(
                            model = song.albumArtUriString,
                            contentDescription = song.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = KalinGlassColors.IceBlueGlint,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song.title,
                        color = KalinGlassColors.PearlText,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = song.displayArtist,
                        color = KalinGlassColors.LavenderMuted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.OfflinePin,
                            contentDescription = "Disponible sin conexión",
                            tint = KalinGlassColors.IceBlueGlint,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "$ext · $sizeLabel" + if (song.duration > 0L) " · ${formatDuration(song.duration)}" else "",
                            color = KalinGlassColors.IceBlueGlint.copy(alpha = 0.9f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                IconButton(
                    onClick = { onDeleteClick(entry) },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("delete_download_${song.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Eliminar descarga",
                        tint = KalinGlassColors.LavenderMuted,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FavoritesTabContent(
    songs: List<Song>,
    bottomPadding: androidx.compose.ui.unit.Dp,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit,
    onPlayItem: (Int) -> Unit,
    onRemoveFavorite: (Song) -> Unit
) {
    if (songs.isEmpty()) {
        CollectionEmptyState(
            icon = Icons.Rounded.Favorite,
            title = "Sin canciones favoritas",
            subtitle = "Toca el corazón en cualquier canción del reproductor para guardarla aquí al instante."
        )
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "favorites_summary") {
            CollectionSummaryBanner(
                headline = "${songs.size} ${if (songs.size == 1) "favorita" else "favoritas"}",
                subtitle = "Locales y online reunidas en un solo lugar",
                onPlayAll = onPlayAll,
                onShuffleAll = onShuffleAll
            )
        }
        itemsIndexed(
            items = songs,
            key = { _, song -> song.id }
        ) { index, song ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(KalinGlassColors.GlassFillCard)
                    .border(1.dp, kalinGlassBorderBrush(0.22f, 0.28f, 0.26f), RoundedCornerShape(18.dp))
                    .clickable { onPlayItem(index) }
                    .padding(start = 10.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(KalinGlassColors.CosmosSlate),
                    contentAlignment = Alignment.Center
                ) {
                    if (!song.albumArtUriString.isNullOrBlank()) {
                        SmartImage(
                            model = song.albumArtUriString,
                            contentDescription = song.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = KalinGlassColors.GlowMagenta,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song.title,
                        color = KalinGlassColors.PearlText,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = song.displayArtist + if (song.duration > 0L) " · ${formatDuration(song.duration)}" else "",
                        color = KalinGlassColors.LavenderMuted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = { onRemoveFavorite(song) },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("unfavorite_song_${song.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = "Quitar de favoritos",
                        tint = KalinGlassColors.GlowMagenta,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaylistsTabContent(
    playlists: List<Playlist>,
    bottomPadding: androidx.compose.ui.unit.Dp,
    onCreateClick: () -> Unit,
    onImportYouTubeClick: () -> Unit,
    onOpenPlaylist: (Playlist) -> Unit,
    onDeleteClick: (Playlist) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "create_playlist_header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                KalinGlassColors.GlassFillElevated,
                                KalinGlassColors.RoyalIndigo.copy(alpha = 0.55f)
                            )
                        )
                    )
                    .border(1.dp, kalinGlassBorderBrush(0.32f, 0.42f, 0.36f), RoundedCornerShape(20.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column {
                    Text(
                        text = "${playlists.size} ${if (playlists.size == 1) "lista creada" else "listas creadas"}",
                        color = KalinGlassColors.PearlText,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    Text(
                        text = "Crea listas propias o importa de YouTube, Spotify y Apple Music",
                        color = KalinGlassColors.LavenderMuted,
                        fontSize = 12.sp
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onCreateClick,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KalinGlassColors.NeonPurple,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("collection_new_playlist_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Nueva lista",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = onImportYouTubeClick,
                        shape = RoundedCornerShape(14.dp),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            KalinGlassColors.IceBlueGlint.copy(alpha = 0.72f)
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("collection_import_youtube_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Link,
                            contentDescription = null,
                            tint = KalinGlassColors.IceBlueGlint,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Importar",
                            color = KalinGlassColors.PearlText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (playlists.isEmpty()) {
            item(key = "playlists_empty") {
                Box(modifier = Modifier.fillMaxWidth().padding(top = 36.dp)) {
                    CollectionEmptyState(
                        icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                        title = "Crea o importa tu primera lista",
                        subtitle = "Pulsa «Nueva lista», «Importar» para pegar un enlace de YouTube, Spotify o Apple Music, o añade canciones desde el reproductor."
                    )
                }
            }
        } else {
            items(items = playlists, key = { it.id }) { playlist ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(KalinGlassColors.GlassFillCard)
                        .border(1.dp, kalinGlassBorderBrush(0.22f, 0.28f, 0.26f), RoundedCornerShape(18.dp))
                        .clickable { onOpenPlaylist(playlist) }
                        .padding(start = 10.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        KalinGlassColors.IceBlueGlint.copy(alpha = 0.35f),
                                        KalinGlassColors.NeonPurple.copy(alpha = 0.45f)
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!playlist.coverImageUri.isNullOrBlank()) {
                            SmartImage(
                                model = playlist.coverImageUri,
                                contentDescription = playlist.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                                contentDescription = null,
                                tint = KalinGlassColors.PearlText,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = playlist.name,
                            color = KalinGlassColors.PearlText,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val count = playlist.songIds.size
                        val sourceLabelAndColor = when (playlist.source.uppercase(Locale.US)) {
                            "YOUTUBE" -> " · YouTube" to KalinGlassColors.IceBlueGlint.copy(alpha = 0.92f)
                            "SPOTIFY" -> " · Spotify" to Color(0xFF1ED760)
                            "APPLE_MUSIC" -> " · Apple Music" to Color(0xFFFF5C8D)
                            else -> "" to KalinGlassColors.LavenderMuted
                        }
                        Text(
                            text = "$count ${if (count == 1) "canción" else "canciones"}${sourceLabelAndColor.first}",
                            color = sourceLabelAndColor.second,
                            fontSize = 12.sp
                        )
                    }
                    IconButton(
                        onClick = { onDeleteClick(playlist) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("delete_playlist_${playlist.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Eliminar lista",
                            tint = KalinGlassColors.LavenderMuted,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CollectionSummaryBanner(
    headline: String,
    subtitle: String,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        KalinGlassColors.GlassFillElevated,
                        KalinGlassColors.DeepTealNebula.copy(alpha = 0.42f)
                    )
                )
            )
            .border(1.dp, kalinGlassBorderBrush(0.32f, 0.36f, 0.42f), RoundedCornerShape(20.dp))
            .padding(16.dp)
    ) {
        Text(
            text = headline,
            color = KalinGlassColors.PearlText,
            fontFamily = KalinDisplayFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp
        )
        Text(
            text = subtitle,
            color = KalinGlassColors.LavenderMuted,
            fontSize = 12.sp
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onPlayAll,
                colors = ButtonDefaults.buttonColors(
                    containerColor = KalinGlassColors.IceBlueGlint,
                    contentColor = KalinGlassColors.VoidBlack
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("collection_play_all_button")
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Reproducir", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
            OutlinedButton(
                onClick = onShuffleAll,
                shape = RoundedCornerShape(14.dp),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    KalinGlassColors.NeonPurple.copy(alpha = 0.72f)
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("collection_shuffle_all_button")
            ) {
                Icon(
                    Icons.Rounded.Shuffle,
                    contentDescription = null,
                    tint = KalinGlassColors.PearlText,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Aleatorio", color = KalinGlassColors.PearlText, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun CollectionEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(
                            KalinGlassColors.IceBlueGlint.copy(alpha = 0.25f),
                            KalinGlassColors.NeonPurple.copy(alpha = 0.22f),
                            Color.Transparent
                        )
                    )
                )
                .border(1.dp, kalinGlassBorderBrush(0.30f, 0.36f, 0.32f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = KalinGlassColors.IceBlueGlint,
                modifier = Modifier.size(34.dp)
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            color = KalinGlassColors.PearlText,
            fontFamily = KalinDisplayFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            color = KalinGlassColors.LavenderMuted,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            lineHeight = 19.sp
        )
    }
}
