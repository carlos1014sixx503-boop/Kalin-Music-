package com.unshoo.pixelmusic.presentation.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults.topAppBarColors
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.unshoo.pixelmusic.BuildConfig
import com.unshoo.pixelmusic.R
import com.unshoo.pixelmusic.ui.theme.KalinChromaticIcon
import com.unshoo.pixelmusic.ui.theme.KalinChromaticPainterIcon
import com.unshoo.pixelmusic.ui.theme.KalinGlassColors
import com.unshoo.pixelmusic.ui.theme.RoundedSans
import com.unshoo.pixelmusic.ui.theme.PixelPlayerStatusBarStyle
import com.unshoo.pixelmusic.ui.theme.kalinGlass3DSurface
import com.unshoo.pixelmusic.ui.theme.kalinIridescentRimBrush
import com.unshoo.pixelmusic.ui.theme.rememberIridescentSweepAngle
import androidx.compose.ui.res.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GenreGradientTopBar(
    title: String,
    startColor: Color,
    endColor: Color,
    contentColor: Color,
    scrollBehavior: TopAppBarScrollBehavior,
    onNavigationIconClick: () -> Unit,
) {
    val gradientBrush = remember(startColor, endColor) {
        Brush.verticalGradient(colors = listOf(startColor, endColor))
    }

    PixelPlayerStatusBarStyle(color = startColor)

    LargeTopAppBar(
        scrollBehavior = scrollBehavior,
        title = {
            Text(
                modifier = Modifier.padding(start = 6.dp),
                text = title,
                color = contentColor,
                fontFamily = RoundedSans
            )
        },
        expandedHeight = 160.dp,
        modifier = Modifier.background(brush = gradientBrush),
        navigationIcon = {
            IconButton(
                modifier = Modifier.padding(start = 10.dp),
                onClick = onNavigationIconClick,
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = contentColor
                )
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.auth_cd_back),
                    tint = startColor
                )
            }
        },
        colors = topAppBarColors(
            containerColor = Color.Transparent,
            scrolledContainerColor = Color.Transparent,
            titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            navigationIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer
        )
    )
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeGradientTopBar(
    onNavigationIconClick: () -> Unit,
    onMoreOptionsClick: () -> Unit,
    onBetaClick: () -> Unit,
    onStreamingClick: () -> Unit,
    onMenuClick: () -> Unit = {},
    isScrolled: Boolean = false,
) {
    val surfaceContainerHigh = MaterialTheme.colorScheme.surfaceContainerHighest

    PixelPlayerStatusBarStyle(color = surfaceContainerHigh)

    val animatedAlpha by animateFloatAsState(
        targetValue = if (isScrolled) 1f else 0f,
        animationSpec = tween(durationMillis = 300),
        label = "topbar_alpha_transition"
    )

    val topBarSweepAngle = rememberIridescentSweepAngle(durationMillis = 9500)

    TopAppBar(
        modifier = Modifier.background(
            Color(0xFF070411).copy(alpha = animatedAlpha * 0.85f)
        ),
        title = { },
        navigationIcon = {
            Surface(
                onClick = onBetaClick,
                shape = CircleShape,
                color = Color.Transparent,
                modifier = Modifier
                    .padding(start = 12.dp)
                    .kalinGlass3DSurface(
                        shape = CircleShape,
                        angleDegrees = topBarSweepAngle,
                        isActive = false,
                        borderWidth = 1.25.dp,
                        glossIntensity = 0.85f
                    )
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(start = 6.dp, end = 14.dp, top = 6.dp, bottom = 6.dp)
                ) {
                    Image(
                        painter = painterResource(R.drawable.kalin_music_logo),
                        contentDescription = stringResource(R.string.app_name),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .border(
                                width = 1.4.dp,
                                brush = kalinIridescentRimBrush(
                                    angleDegrees = topBarSweepAngle,
                                    alphaScale = 0.9f
                                ),
                                shape = CircleShape
                            )
                    )
                    Text(
                        text = stringResource(R.string.home_header_pill_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = RoundedSans,
                        fontWeight = FontWeight.Bold,
                        color = KalinGlassColors.PearlText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        actions = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(end = 14.dp)
            ) {
                FilledIconButton(
                    modifier = Modifier.kalinGlass3DSurface(
                        shape = CircleShape,
                        angleDegrees = topBarSweepAngle,
                        isActive = false,
                        borderWidth = 1.2.dp,
                        glossIntensity = 0.82f
                    ),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = Color.Transparent,
                        contentColor = KalinGlassColors.PearlText
                    ),
                    onClick = onStreamingClick
                ) {
                    KalinChromaticIcon(
                        imageVector = Icons.Rounded.Cloud,
                        contentDescription = stringResource(R.string.presentation_batch_g_streaming_title),
                        size = 21.dp,
                        aberrationOffset = 1.05.dp,
                        aberrationAlpha = 0.52f
                    )
                }
                FilledIconButton(
                    modifier = Modifier.kalinGlass3DSurface(
                        shape = CircleShape,
                        angleDegrees = topBarSweepAngle + 40f,
                        isActive = false,
                        borderWidth = 1.2.dp,
                        glossIntensity = 0.82f
                    ),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = Color.Transparent,
                        contentColor = KalinGlassColors.PearlText
                    ),
                    onClick = onMoreOptionsClick
                ) {
                    KalinChromaticPainterIcon(
                        painter = painterResource(R.drawable.round_newspaper_24),
                        contentDescription = stringResource(R.string.presentation_batch_g_topbar_cd_changelog),
                        size = 21.dp,
                        aberrationOffset = 1.05.dp,
                        aberrationAlpha = 0.52f
                    )
                }
                FilledIconButton(
                    modifier = Modifier.kalinGlass3DSurface(
                        shape = CircleShape,
                        angleDegrees = topBarSweepAngle + 80f,
                        isActive = false,
                        borderWidth = 1.2.dp,
                        glossIntensity = 0.82f
                    ),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = Color.Transparent,
                        contentColor = KalinGlassColors.PearlText
                    ),
                    onClick = onNavigationIconClick
                ) {
                    KalinChromaticPainterIcon(
                        painter = painterResource(R.drawable.rounded_settings_24),
                        contentDescription = stringResource(R.string.settings_top_bar_title),
                        size = 21.dp,
                        aberrationOffset = 1.05.dp,
                        aberrationAlpha = 0.52f
                    )
                }
            }
        },
        colors = topAppBarColors(
            containerColor = Color.Transparent
        )
    )
}
