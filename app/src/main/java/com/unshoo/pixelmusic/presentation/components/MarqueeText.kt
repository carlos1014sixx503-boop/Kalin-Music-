package com.unshoo.pixelmusic.presentation.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.MarqueeSpacing
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Constraints

@Composable
private fun StyledTextLayer(
    text: String,
    style: TextStyle,
    textAlign: TextAlign? = null,
    maxLines: Int = 1,
    softWrap: Boolean = false,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null,
    modifier: Modifier = Modifier,
    outlineColor: Color? = null,
    outlineWidthPx: Float = 0f
) {
    if (outlineColor != null && outlineWidthPx > 0f) {
        Box(modifier = modifier) {
            Text(
                text = text,
                style = style.copy(
                    color = outlineColor,
                    drawStyle = Stroke(
                        width = outlineWidthPx,
                        join = StrokeJoin.Round,
                        miter = 4f
                    ),
                    shadow = null
                ),
                textAlign = textAlign,
                maxLines = maxLines,
                softWrap = softWrap
            )
            Text(
                text = text,
                style = style,
                textAlign = textAlign,
                maxLines = maxLines,
                softWrap = softWrap,
                onTextLayout = onTextLayout ?: {}
            )
        }
    } else {
        Text(
            text = text,
            style = style,
            textAlign = textAlign,
            maxLines = maxLines,
            softWrap = softWrap,
            onTextLayout = onTextLayout ?: {},
            modifier = modifier
        )
    }
}

@Composable
fun AutoScrollingTextOnDemand(
    text: String,
    style: TextStyle,
    gradientEdgeColor: Color,
    expansionFractionProvider: () -> Float,
    modifier: Modifier = Modifier,
    canScroll: Boolean = true,
    outlineColor: Color? = null,
    outlineWidthPx: Float = 0f
) {
    var overflow by remember(text, style) { mutableStateOf(false) }
    val canStart by remember(text, style) { derivedStateOf { expansionFractionProvider() > 0.99f && overflow } }


    if (!overflow) {
        StyledTextLayer(
            text = text,
            style = style,
            maxLines = 1,
            softWrap = false,
            onTextLayout = { res: TextLayoutResult -> overflow = res.hasVisualOverflow },
            modifier = modifier,
            outlineColor = outlineColor,
            outlineWidthPx = outlineWidthPx
        )
    } else {
        AutoScrollingText(
            text = text,
            style = style,
            textAlign = TextAlign.Start,
            gradientEdgeColor = gradientEdgeColor,
            modifier = modifier,
            canScroll = canScroll && canStart,
            outlineColor = outlineColor,
            outlineWidthPx = outlineWidthPx
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AutoScrollingText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle,
    textAlign: TextAlign? = null,
    gradientEdgeColor: Color,
    gradientWidth: Dp = 24.dp,
    canScroll: Boolean = true,
    outlineColor: Color? = null,
    outlineWidthPx: Float = 0f
) {
    SubcomposeLayout(modifier = modifier.clipToBounds()) { constraints ->
        val textPlaceable = subcompose("text") {
            Text(text = text, style = style, maxLines = 1)
        }[0].measure(constraints.copy(maxWidth = Int.MAX_VALUE))

        val isOverflowing = textPlaceable.width > constraints.maxWidth

        val content = @Composable {
            if (isOverflowing && canScroll) {
                val initialDelayMillis = 2000
                val fadeAnimationDuration = 500

                var isScrolling by remember(text, canScroll) { mutableStateOf(false) }
                LaunchedEffect(text, canScroll) {
                    isScrolling = false
                    kotlinx.coroutines.delay(initialDelayMillis.toLong())
                    isScrolling = true
                }

                val animatedLeftGradientStartColor by animateColorAsState(
                    targetValue = if (isScrolling) Color.Transparent else gradientEdgeColor,
                    animationSpec = tween(durationMillis = fadeAnimationDuration),
                    label = "LeftGradientStartColor"
                )

                Box(
                    modifier = Modifier
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                        .drawWithContent {
                            drawContent()
                            val gradientWidthPx = gradientWidth.toPx()

                            drawRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(animatedLeftGradientStartColor, gradientEdgeColor),
                                    startX = 0f,
                                    endX = gradientWidthPx
                                ),
                                blendMode = BlendMode.DstIn
                            )
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(gradientEdgeColor, Color.Transparent),
                                    startX = size.width - gradientWidthPx,
                                    endX = size.width
                                ),
                                blendMode = BlendMode.DstIn
                            )
                        }
                ) {
                    StyledTextLayer(
                        text = text,
                        style = style,
                        textAlign = textAlign,
                        maxLines = 1,
                        softWrap = false,
                        outlineColor = outlineColor,
                        outlineWidthPx = outlineWidthPx,
                        modifier = Modifier.basicMarquee(
                            iterations = Int.MAX_VALUE,
                            spacing = MarqueeSpacing(gradientWidth + 6.dp),
                            velocity = 25.dp,
                            initialDelayMillis = initialDelayMillis
                        )
                    )
                }
            } else if (isOverflowing) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                        .drawWithContent {
                            drawContent()
                            val gradientWidthPx = gradientWidth.toPx()
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(gradientEdgeColor, Color.Transparent),
                                    startX = size.width - gradientWidthPx,
                                    endX = size.width
                                ),
                                blendMode = BlendMode.DstIn
                            )
                        }
                ) {
                    StyledTextLayer(
                        text = text,
                        style = style,
                        textAlign = textAlign,
                        maxLines = 1,
                        softWrap = false,
                        outlineColor = outlineColor,
                        outlineWidthPx = outlineWidthPx,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else {
                StyledTextLayer(
                    text = text,
                    style = style,
                    textAlign = textAlign,
                    maxLines = 1,
                    softWrap = false,
                    outlineColor = outlineColor,
                    outlineWidthPx = outlineWidthPx
                )
            }
        }

        val contentPlaceable = subcompose("content", content)[0].measure(constraints)
        val targetWidth = constraints.maxWidth.takeIf { it != Constraints.Infinity } ?: contentPlaceable.width

        layout(targetWidth, contentPlaceable.height) {
            contentPlaceable.place(0, 0)
        }
    }
}
