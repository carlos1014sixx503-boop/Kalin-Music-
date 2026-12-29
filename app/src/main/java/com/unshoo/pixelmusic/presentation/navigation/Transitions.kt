package com.unshoo.pixelmusic.presentation.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.ui.graphics.TransformOrigin
import com.unshoo.pixelmusic.data.kalin.KalinTransitionStyle
import com.unshoo.pixelmusic.data.kalin.KalinVisualPreferences

private val EmphasizedEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
private val EmphasizedDecelerateEasing = CubicBezierEasing(0.18f, 0.88f, 0.32f, 1f)
private val EmphasizedAccelerateEasing = CubicBezierEasing(0.32f, 0f, 0.82f, 0.16f)

const val TRANSITION_DURATION = 500

fun enterTransition(): EnterTransition {
    val state = KalinVisualPreferences.state.value
    if (state.reduceAnimationsEnabled) return EnterTransition.None
    return when (state.transitionStyle) {
        KalinTransitionStyle.CAROUSEL -> slideInHorizontally(
            animationSpec = tween(TRANSITION_DURATION, easing = EmphasizedDecelerateEasing),
            initialOffsetX = { (it * 0.65f).toInt() }
        ) + scaleIn(
            animationSpec = tween(TRANSITION_DURATION, easing = EmphasizedDecelerateEasing),
            initialScale = 0.82f,
            transformOrigin = TransformOrigin(0.5f, 0.5f)
        ) + fadeIn(animationSpec = tween(TRANSITION_DURATION - 120, easing = EmphasizedEasing))

        KalinTransitionStyle.ZIPPER -> fadeIn(
            animationSpec = tween(TRANSITION_DURATION / 2 + 80, easing = EmphasizedDecelerateEasing)
        ) + scaleIn(
            animationSpec = tween(TRANSITION_DURATION, easing = EmphasizedDecelerateEasing),
            initialScale = 0.90f,
            transformOrigin = TransformOrigin(0.5f, 0.5f)
        )

        KalinTransitionStyle.ZOOM_OUT -> scaleIn(
            animationSpec = tween(TRANSITION_DURATION, easing = EmphasizedDecelerateEasing),
            initialScale = 1.38f,
            transformOrigin = TransformOrigin(0.5f, 0.5f)
        ) + fadeIn(animationSpec = tween(TRANSITION_DURATION - 100, easing = EmphasizedEasing))
    }
}

fun exitTransition(): ExitTransition {
    val state = KalinVisualPreferences.state.value
    if (state.reduceAnimationsEnabled) return ExitTransition.None
    return when (state.transitionStyle) {
        KalinTransitionStyle.CAROUSEL -> slideOutHorizontally(
            animationSpec = tween(TRANSITION_DURATION, easing = EmphasizedAccelerateEasing),
            targetOffsetX = { -(it * 0.55f).toInt() }
        ) + scaleOut(
            animationSpec = tween(TRANSITION_DURATION, easing = EmphasizedAccelerateEasing),
            targetScale = 0.82f,
            transformOrigin = TransformOrigin(0.5f, 0.5f)
        ) + fadeOut(animationSpec = tween(TRANSITION_DURATION - 100, easing = EmphasizedAccelerateEasing))

        KalinTransitionStyle.ZIPPER -> fadeOut(
            animationSpec = tween(TRANSITION_DURATION / 2, easing = EmphasizedAccelerateEasing)
        )

        KalinTransitionStyle.ZOOM_OUT -> scaleOut(
            animationSpec = tween(TRANSITION_DURATION, easing = EmphasizedAccelerateEasing),
            targetScale = 0.62f,
            transformOrigin = TransformOrigin(0.5f, 0.5f)
        ) + fadeOut(animationSpec = tween(TRANSITION_DURATION - 100, easing = EmphasizedAccelerateEasing))
    }
}

fun popEnterTransition(): EnterTransition {
    val state = KalinVisualPreferences.state.value
    if (state.reduceAnimationsEnabled) return EnterTransition.None
    return when (state.transitionStyle) {
        KalinTransitionStyle.CAROUSEL -> slideInHorizontally(
            animationSpec = tween(TRANSITION_DURATION, easing = EmphasizedDecelerateEasing),
            initialOffsetX = { -(it * 0.55f).toInt() }
        ) + scaleIn(
            animationSpec = tween(TRANSITION_DURATION, easing = EmphasizedDecelerateEasing),
            initialScale = 0.82f,
            transformOrigin = TransformOrigin(0.5f, 0.5f)
        ) + fadeIn(animationSpec = tween(TRANSITION_DURATION - 120, easing = EmphasizedDecelerateEasing))

        KalinTransitionStyle.ZIPPER -> fadeIn(
            animationSpec = tween(TRANSITION_DURATION / 2 + 80, easing = EmphasizedDecelerateEasing)
        ) + scaleIn(
            animationSpec = tween(TRANSITION_DURATION, easing = EmphasizedDecelerateEasing),
            initialScale = 0.90f,
            transformOrigin = TransformOrigin(0.5f, 0.5f)
        )

        KalinTransitionStyle.ZOOM_OUT -> scaleIn(
            animationSpec = tween(TRANSITION_DURATION, easing = EmphasizedDecelerateEasing),
            initialScale = 0.62f,
            transformOrigin = TransformOrigin(0.5f, 0.5f)
        ) + fadeIn(animationSpec = tween(TRANSITION_DURATION - 100, easing = EmphasizedDecelerateEasing))
    }
}

fun popExitTransition(): ExitTransition {
    val state = KalinVisualPreferences.state.value
    if (state.reduceAnimationsEnabled) return ExitTransition.None
    return when (state.transitionStyle) {
        KalinTransitionStyle.CAROUSEL -> slideOutHorizontally(
            animationSpec = tween(TRANSITION_DURATION, easing = EmphasizedAccelerateEasing),
            targetOffsetX = { (it * 0.65f).toInt() }
        ) + scaleOut(
            animationSpec = tween(TRANSITION_DURATION, easing = EmphasizedAccelerateEasing),
            targetScale = 0.82f,
            transformOrigin = TransformOrigin(0.5f, 0.5f)
        ) + fadeOut(animationSpec = tween(TRANSITION_DURATION - 100, easing = EmphasizedAccelerateEasing))

        KalinTransitionStyle.ZIPPER -> fadeOut(
            animationSpec = tween(TRANSITION_DURATION / 2, easing = EmphasizedAccelerateEasing)
        )

        KalinTransitionStyle.ZOOM_OUT -> scaleOut(
            animationSpec = tween(TRANSITION_DURATION, easing = EmphasizedAccelerateEasing),
            targetScale = 1.38f,
            transformOrigin = TransformOrigin(0.5f, 0.5f)
        ) + fadeOut(animationSpec = tween(TRANSITION_DURATION - 100, easing = EmphasizedAccelerateEasing))
    }
}
