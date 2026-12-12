package com.symphonysimper.launcher.ui.theme

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.material3.MotionScheme

private const val Snap = 2f

private val DefaultSpatial = spring<Any?>(0.8f, 380f * Snap)
private val FastSpatial = spring<Any?>(0.6f, 800f * Snap)
private val SlowSpatial = spring<Any?>(0.8f, 200f * Snap)
private val DefaultEffects = spring<Any?>(1f, 1600f * Snap)
private val FastEffects = spring<Any?>(1f, 3800f * Snap)
private val SlowEffects = spring<Any?>(1f, 800f * Snap)

// Material3's standard scheme also casts one shared spring per role. A spring per call would allocate on every read.
@Suppress("UNCHECKED_CAST")
private fun <T> SpringSpec<Any?>.of() = this as FiniteAnimationSpec<T>

object LauncherMotion : MotionScheme {
    override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> = DefaultSpatial.of()

    override fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> = FastSpatial.of()

    override fun <T> slowSpatialSpec(): FiniteAnimationSpec<T> = SlowSpatial.of()

    override fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> = DefaultEffects.of()

    override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> = FastEffects.of()

    override fun <T> slowEffectsSpec(): FiniteAnimationSpec<T> = SlowEffects.of()
}
