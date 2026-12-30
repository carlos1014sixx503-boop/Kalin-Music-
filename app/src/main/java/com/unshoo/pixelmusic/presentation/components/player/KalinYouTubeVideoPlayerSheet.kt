package com.unshoo.pixelmusic.presentation.components.player

import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.unshoo.pixelmusic.data.youtube.YouTubeOkHttpDownloader
import com.unshoo.pixelmusic.data.youtube.YouTubeVideoResolution
import com.unshoo.pixelmusic.data.youtube.YouTubeVideoStream
import com.unshoo.pixelmusic.ui.theme.KalinDisplayFontFamily
import com.unshoo.pixelmusic.ui.theme.KalinGlassColors
import com.unshoo.pixelmusic.ui.theme.KalinLiquidBackdrop
import com.unshoo.pixelmusic.ui.theme.kalinFrostedGrainOverlay
import com.unshoo.pixelmusic.ui.theme.kalinGlassBorderBrush
import kotlinx.coroutines.delay
import timber.log.Timber

/**
 * Compact, prominent segmented pill letting the user switch anytime between
 * "Solo audio" and "Video" inside the Full Player (shown only for YouTube tracks).
 */
@Composable
fun KalinAudioVideoModeToggle(
    isVideoMode: Boolean,
    onSelectAudio: () -> Unit,
    onSelectVideo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pillShape = remember { RoundedCornerShape(50) }
    Row(
        modifier = modifier
            .clip(pillShape)
            .background(KalinGlassColors.MidnightLyricsBase.copy(alpha = 0.62f))
            .border(
                width = 1.dp,
                brush = kalinGlassBorderBrush(
                    brightAlpha = 0.34f,
                    violetAlpha = 0.42f,
                    cyanAlpha = 0.50f
                ),
                shape = pillShape
            )
            .padding(3.dp)
            .testTag("player_audio_video_toggle"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        ModeSegmentChip(
            label = "Audio",
            icon = Icons.Rounded.GraphicEq,
            selected = !isVideoMode,
            testTag = "player_mode_audio_button",
            onClick = onSelectAudio
        )
        ModeSegmentChip(
            label = "Video",
            icon = Icons.Rounded.Videocam,
            selected = isVideoMode,
            testTag = "player_mode_video_button",
            onClick = onSelectVideo
        )
    }
}

@Composable
private fun ModeSegmentChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val shape = remember { RoundedCornerShape(50) }
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(shape)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .clip(shape)
                .background(
                    if (selected) {
                        Brush.horizontalGradient(
                            colors = listOf(
                                KalinGlassColors.AquaCyan.copy(alpha = 0.92f),
                                Color(0xFF3E68E6).copy(alpha = 0.92f)
                            )
                        )
                    } else {
                        Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, Color.Transparent)
                        )
                    }
                )
                .padding(horizontal = 13.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) KalinGlassColors.MidnightLyricsBase else KalinGlassColors.PearlText.copy(alpha = 0.78f),
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                fontFamily = KalinDisplayFontFamily,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 12.sp,
                color = if (selected) KalinGlassColors.MidnightLyricsBase else KalinGlassColors.PearlText.copy(alpha = 0.80f),
                maxLines = 1
            )
        }
    }
}

/**
 * Isolated on-demand Video Player overlay for YouTube tracks with automatic multi-client
 * candidate failover, HTTP-Range-verified stream loading, and exact error diagnostics.
 */
@OptIn(UnstableApi::class)
@Composable
fun KalinYouTubeVideoPlayerSheet(
    videoId: String,
    title: String,
    artist: String,
    initialPositionMs: Long,
    resolveVideoCandidates: suspend (videoId: String, forceRefresh: Boolean) -> YouTubeVideoResolution,
    onRememberWorkingStream: (videoId: String, stream: YouTubeVideoStream) -> Unit,
    onInvalidateCache: (videoId: String) -> Unit,
    onExitToAudio: (positionMs: Long, resumeAudio: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestExitToAudio = rememberUpdatedState(onExitToAudio)
    val latestRememberWorking = rememberUpdatedState(onRememberWorkingStream)
    val latestInvalidateCache = rememberUpdatedState(onInvalidateCache)

    var isLoading by remember(videoId) { mutableStateOf(true) }
    var loadingMessage by remember(videoId) { mutableStateOf("Buscando video...") }
    var errorMessage by remember(videoId) { mutableStateOf<String?>(null) }
    var retryCounter by remember(videoId) { mutableIntStateOf(0) }
    var candidates by remember(videoId) { mutableStateOf<List<YouTubeVideoStream>>(emptyList()) }
    var candidateIndex by remember(videoId) { mutableIntStateOf(0) }
    var isExpandedView by remember { mutableStateOf(false) }

    val activeStream = candidates.getOrNull(candidateIndex)
    val latestVideoId = rememberUpdatedState(videoId)
    val latestCandidates = rememberUpdatedState(candidates)
    val latestCandidateIndex = rememberUpdatedState(candidateIndex)
    val latestActiveStream = rememberUpdatedState(activeStream)
    val latestPositionRef = remember(videoId) { mutableLongStateOf(initialPositionMs.coerceAtLeast(0L)) }
    val wasPlayingRef = remember(videoId) { mutableStateOf(true) }
    val lastPlaybackErrorRef = remember(videoId) { mutableStateOf<String?>(null) }

    // Create an isolated ExoPlayer strictly for this modal lifecycle
    val localVideoPlayer = remember(context) {
        ExoPlayer.Builder(context)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                /* handleAudioFocus = */ true
            )
            .build()
    }

    // Track playback errors with automatic failover to the next candidate stream
    DisposableEffect(localVideoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                val curIdx = latestCandidateIndex.value
                val curList = latestCandidates.value
                val curStream = latestActiveStream.value
                val curVideoId = latestVideoId.value
                val reason = error.cause?.message?.take(64)
                    ?: error.errorCodeName
                Timber.w(error, "KalinVideoPlayer error on candidate #%d (%s): %s", curIdx, curStream?.clientName, reason)
                lastPlaybackErrorRef.value = reason

                if (curIdx + 1 < curList.size) {
                    loadingMessage = "Probando alternativa (${curIdx + 2}/${curList.size})..."
                    isLoading = true
                    errorMessage = null
                    candidateIndex = curIdx + 1
                } else {
                    latestInvalidateCache.value(curVideoId)
                    val detail = curStream?.clientName?.takeIf { it.isNotBlank() }?.let { "$it · $reason" } ?: reason
                    errorMessage = "No se pudo reproducir el video ($detail)."
                    isLoading = false
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    isLoading = false
                    errorMessage = null
                    lastPlaybackErrorRef.value = null
                    latestActiveStream.value?.let { latestRememberWorking.value(latestVideoId.value, it) }
                } else if (playbackState == Player.STATE_ENDED) {
                    latestPositionRef.longValue = localVideoPlayer.duration.coerceAtLeast(0L)
                    wasPlayingRef.value = false
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (localVideoPlayer.playbackState == Player.STATE_READY) {
                    wasPlayingRef.value = isPlaying
                }
            }
        }
        localVideoPlayer.addListener(listener)
        onDispose {
            localVideoPlayer.removeListener(listener)
            runCatching { localVideoPlayer.release() }
        }
    }

    // Pause video automatically when the app goes to background so battery isn't wasted
    DisposableEffect(lifecycleOwner, localVideoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP || event == Lifecycle.Event.ON_PAUSE) {
                latestPositionRef.longValue = localVideoPlayer.currentPosition.coerceAtLeast(0L)
                localVideoPlayer.pause()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Keep latest video position updated so switching back to Solo audio is seamless
    LaunchedEffect(localVideoPlayer) {
        while (true) {
            if (localVideoPlayer.playbackState == Player.STATE_READY ||
                localVideoPlayer.playbackState == Player.STATE_BUFFERING
            ) {
                val pos = localVideoPlayer.currentPosition
                if (pos > 0L) latestPositionRef.longValue = pos
            }
            delay(500L)
        }
    }

    // Step 1: Fetch verified candidate list (forces fresh extraction on manual retry)
    LaunchedEffect(videoId, retryCounter) {
        isLoading = true
        loadingMessage = if (retryCounter > 0) "Buscando nuevos enlaces..." else "Buscando video..."
        errorMessage = null
        candidates = emptyList()
        candidateIndex = 0
        lastPlaybackErrorRef.value = null

        val resolution = resolveVideoCandidates(videoId, retryCounter > 0)
        if (resolution.streams.isEmpty()) {
            isLoading = false
            val cause = resolution.failureReason?.takeIf { it.isNotBlank() }
            errorMessage = if (cause != null) {
                "No se encontró un enlace reproducible ($cause)."
            } else {
                "Este tema no tiene video disponible para reproducir aquí."
            }
            return@LaunchedEffect
        }

        candidates = resolution.streams
        candidateIndex = 0
    }

    // Step 2: Prepare the currently selected candidate inside ExoPlayer
    LaunchedEffect(videoId, candidates, candidateIndex) {
        val stream = candidates.getOrNull(candidateIndex) ?: return@LaunchedEffect
        isLoading = true
        loadingMessage = "Cargando video ${stream.qualityLabel}..."
        errorMessage = null

        val videoItemBuilder = MediaItem.Builder().setUri(stream.videoUrl)
        if (stream.videoMimeType.isNotBlank()) {
            videoItemBuilder.setMimeType(stream.videoMimeType)
        }
        val videoSourceFactory = buildHttpDataSourceFactory(stream.videoHeaders)
        val vSource = ProgressiveMediaSource.Factory(videoSourceFactory)
            .createMediaSource(videoItemBuilder.build())

        val mediaSource = if (stream.isMuxed || stream.audioUrl.isNullOrBlank()) {
            vSource
        } else {
            val audioItemBuilder = MediaItem.Builder().setUri(stream.audioUrl)
            if (stream.audioMimeType.isNotBlank()) {
                audioItemBuilder.setMimeType(stream.audioMimeType)
            }
            val audioSourceFactory = buildHttpDataSourceFactory(stream.audioHeaders)
            val aSource = ProgressiveMediaSource.Factory(audioSourceFactory)
                .createMediaSource(audioItemBuilder.build())
            MergingMediaSource(vSource, aSource)
        }

        val seekTarget = latestPositionRef.longValue.coerceAtLeast(0L)
        if (seekTarget > 1500L) {
            localVideoPlayer.setMediaSource(mediaSource, seekTarget)
        } else {
            localVideoPlayer.setMediaSource(mediaSource, true)
        }
        localVideoPlayer.prepare()
        localVideoPlayer.playWhenReady = true
    }

    val exitAction = {
        val exitPos = localVideoPlayer.currentPosition
            .takeIf { it > 0L }
            ?: latestPositionRef.longValue
        val shouldResume = wasPlayingRef.value
        localVideoPlayer.pause()
        latestExitToAudio.value(exitPos.coerceAtLeast(0L), shouldResume)
    }

    BackHandler(onBack = exitAction)

    val openInYouTube = {
        val url = "https://www.youtube.com/watch?v=$videoId"
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.onFailure {
            Toast.makeText(context, "No se pudo abrir YouTube.", Toast.LENGTH_SHORT).show()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(KalinGlassColors.MidnightLyricsBase)
    ) {
        if (!isExpandedView) {
            KalinLiquidBackdrop(intensity = 0.65f)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(
                    horizontal = if (isExpandedView) 0.dp else 16.dp,
                    vertical = if (isExpandedView) 4.dp else 10.dp
                ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar: Solo audio / Video toggle + Close
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (isExpandedView) 12.dp else 0.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = exitAction,
                    modifier = Modifier.testTag("video_player_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Cerrar video y volver a audio",
                        tint = KalinGlassColors.PearlText
                    )
                }

                KalinAudioVideoModeToggle(
                    isVideoMode = true,
                    onSelectAudio = exitAction,
                    onSelectVideo = { }
                )

                IconButton(
                    onClick = { isExpandedView = !isExpandedView },
                    modifier = Modifier.testTag("video_player_expand_button")
                ) {
                    Icon(
                        imageVector = if (isExpandedView) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                        contentDescription = if (isExpandedView) "Reducir video" else "Ampliar video",
                        tint = KalinGlassColors.PearlText
                    )
                }
            }

            if (!isExpandedView) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            fontFamily = KalinDisplayFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = KalinGlassColors.PearlText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = artist,
                            fontSize = 13.sp,
                            color = KalinGlassColors.LavenderMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    activeStream?.qualityLabel?.takeIf { it.isNotBlank() }?.let { quality ->
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = quality,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = KalinGlassColors.AquaCyan,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(KalinGlassColors.AquaCyan.copy(alpha = 0.14f))
                                .border(
                                    0.8.dp,
                                    KalinGlassColors.AquaCyan.copy(alpha = 0.48f),
                                    RoundedCornerShape(8.dp)
                                )
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // Video Viewport Container
            val videoShape = if (isExpandedView) RoundedCornerShape(0.dp) else RoundedCornerShape(22.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (isExpandedView) Modifier.weight(6f)
                        else Modifier.aspectRatio(16f / 9f)
                    )
                    .clip(videoShape)
                    .background(Color.Black)
                    .then(
                        if (isExpandedView) Modifier
                        else Modifier.border(
                            width = 1.dp,
                            brush = kalinGlassBorderBrush(
                                brightAlpha = 0.30f,
                                violetAlpha = 0.44f,
                                cyanAlpha = 0.52f
                            ),
                            shape = videoShape
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (activeStream != null && errorMessage == null) {
                    AndroidView(
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                layoutParams = FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                player = localVideoPlayer
                                useController = true
                                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                                setShowNextButton(false)
                                setShowPreviousButton(false)
                                controllerShowTimeoutMs = 3000
                            }
                        },
                        update = { view ->
                            if (view.player !== localVideoPlayer) {
                                view.player = localVideoPlayer
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                if (isLoading) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.Black.copy(alpha = 0.58f))
                            .padding(horizontal = 20.dp, vertical = 16.dp)
                    ) {
                        CircularProgressIndicator(
                            color = KalinGlassColors.AquaCyan,
                            strokeWidth = 2.6.dp,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = loadingMessage,
                            color = KalinGlassColors.PearlText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                if (errorMessage != null && !isLoading) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(20.dp)
                    ) {
                        Text(
                            text = errorMessage.orEmpty(),
                            color = KalinGlassColors.PearlText,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(50))
                                    .clickable {
                                        latestInvalidateCache.value(videoId)
                                        retryCounter += 1
                                    }
                                    .testTag("video_player_retry_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(KalinGlassColors.AquaCyan.copy(alpha = 0.22f))
                                        .border(1.dp, KalinGlassColors.AquaCyan, RoundedCornerShape(50))
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "Reintentar",
                                        tint = KalinGlassColors.AquaCyan,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Reintentar",
                                        color = KalinGlassColors.PearlText,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            if (!isExpandedView) {
                Text(
                    text = "El audio en segundo plano está en pausa mientras ves el video para ahorrar batería.",
                    color = KalinGlassColors.LavenderMuted.copy(alpha = 0.80f),
                    fontSize = 11.5.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )

                // Bottom actions: Return to audio-only + Open in YouTube
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        KalinGlassColors.AquaCyan.copy(alpha = 0.22f),
                                        KalinGlassColors.NovaViolet.copy(alpha = 0.24f)
                                    )
                                )
                            )
                            .kalinFrostedGrainOverlay(enabled = true, alpha = 0.26f)
                            .border(
                                width = 1.dp,
                                color = KalinGlassColors.AquaCyan.copy(alpha = 0.56f),
                                shape = RoundedCornerShape(18.dp)
                            )
                            .clickable(onClick = exitAction)
                            .padding(vertical = 12.dp)
                            .testTag("video_return_to_audio_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = KalinGlassColors.AquaCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Volver a solo audio",
                                fontFamily = KalinDisplayFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = KalinGlassColors.PearlText
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(
                                width = 1.dp,
                                color = Color.White.copy(alpha = 0.22f),
                                shape = RoundedCornerShape(18.dp)
                            )
                            .clickable(onClick = { openInYouTube() })
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag("video_open_youtube_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = "Abrir en YouTube",
                                tint = KalinGlassColors.PearlText,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "YouTube",
                                fontFamily = KalinDisplayFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.5.sp,
                                color = KalinGlassColors.PearlText
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
private fun buildHttpDataSourceFactory(headers: Map<String, String>): DefaultHttpDataSource.Factory {
    val userAgent = headers.entries
        .firstOrNull { it.key.equals("User-Agent", ignoreCase = true) }
        ?.value
        ?: YouTubeOkHttpDownloader.DEFAULT_USER_AGENT
    val extraHeaders = headers.filterKeys { !it.equals("User-Agent", ignoreCase = true) }

    return DefaultHttpDataSource.Factory()
        .setUserAgent(userAgent)
        .setDefaultRequestProperties(extraHeaders)
        .setConnectTimeoutMs(15_000)
        .setReadTimeoutMs(25_000)
        .setAllowCrossProtocolRedirects(true)
}
