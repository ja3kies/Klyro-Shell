package com.oryn.terminal

import android.content.SharedPreferences
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.findViewTreeLifecycleOwner
import com.oryn.terminal.ui.KlyroColors
import com.oryn.terminal.ui.KlyroUiMetrics
import com.oryn.terminal.ui.LocalKlyroColors
import kotlinx.coroutines.delay

internal const val HOME_MASCOT_ENABLED = "mascot_enabled"

@Composable
internal fun rememberHomeMascotEnabled(): Boolean {
    val prefs = homeIllustrationPrefs(LocalContext.current)
    var enabled by remember(prefs) { mutableStateOf(prefs.getBoolean(HOME_MASCOT_ENABLED, true)) }
    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == HOME_MASCOT_ENABLED || key == null) enabled = prefs.getBoolean(HOME_MASCOT_ENABLED, true)
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return enabled
}

@Composable
internal fun rememberHomeGreeting(homeOpen: Boolean, enabled: Boolean): HomeGreeting? {
    val prefs = homeIllustrationPrefs(LocalContext.current)
    val lifecycle = LocalView.current.findViewTreeLifecycleOwner()?.lifecycle
    var pending by remember { mutableStateOf<HomeGreeting?>(null) }
    var showing by remember { mutableStateOf<HomeGreeting?>(null) }
    DisposableEffect(lifecycle, prefs) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    val now = System.currentTimeMillis()
                    pending = HomeGreetingPolicy.onForeground(prefs.getLong("last_use", 0L), now,
                        prefs.getBoolean("welcomed", false))
                    prefs.edit().putLong("last_use", now).apply()
                }
                Lifecycle.Event.ON_STOP -> {
                    pending = null
                    showing = null
                    prefs.edit().putLong("last_use", System.currentTimeMillis()).apply()
                }
                else -> Unit
            }
        }
        lifecycle?.addObserver(observer)
        onDispose { lifecycle?.removeObserver(observer) }
    }
    LaunchedEffect(homeOpen, enabled, pending) {
        if (!enabled || !homeOpen) showing = null
        if (!enabled) pending = null
        if (enabled && homeOpen && pending != null) {
            showing = pending
            pending = null
            prefs.edit().putBoolean("welcomed", true).apply()
        }
    }
    LaunchedEffect(showing) {
        if (showing != null) {
            delay(HomeGreetingPolicy.DISPLAY_MS)
            showing = null
        }
    }
    return showing.takeIf { enabled && homeOpen }
}

@Composable
internal fun HomeSessionSurface(
    bannerSpace: Dp, mascotEnabled: Boolean, greeting: HomeGreeting?,
    hasError: Boolean = false, content: @Composable ColumnScope.() -> Unit
) {
    val ui = LocalKlyroColors.current
    val diameter = 96.dp
    val overlap = if (mascotEnabled) diameter / 2 else 0.dp
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().heightIn(min = (bannerSpace - overlap).coerceAtLeast(0.dp)),
            contentAlignment = Alignment.BottomCenter) {
            if (mascotEnabled && !hasError && greeting != null) Text(
                stringResource(if (greeting == HomeGreeting.WELCOME) R.string.home_welcome else R.string.home_welcome_back),
                Modifier.padding(horizontal = 12.dp, vertical = 4.dp).background(ui.sheet, RoundedCornerShape(16.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp).semantics { liveRegion = LiveRegionMode.Polite },
                color = ui.foreground, style = MaterialTheme.typography.bodyMedium
            )
        }
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.fillMaxWidth().padding(top = overlap)
                    .background(ui.sheet, RoundedCornerShape(KlyroUiMetrics.cardCorner))
                    .padding(top = overlap).padding(KlyroUiMetrics.spaceMd),
                verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)
            ) {
                if (mascotEnabled) Text(
                    stringResource(R.string.home_mascot_handle),
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                    color = ui.foreground, style = MaterialTheme.typography.labelMedium
                )
                Column(verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm), content = content)
            }
            if (mascotEnabled) {
                val motion = rememberHomeMotionEnabled()
                val greetingProgress = remember(greeting, motion, hasError) { Animatable(0f) }
                LaunchedEffect(greeting, motion, hasError) {
                    if (motion && greeting != null && !hasError) {
                        greetingProgress.animateTo(1f, tween(820, easing = LinearEasing))
                    }
                }
                val smiling by remember(greetingProgress) {
                    derivedStateOf { greetingProgress.value in 0.15f..0.83f }
                }
                Box(
                    Modifier.size(diameter).testTag("home-mascot-avatar")
                        .background(ui.sheet, CircleShape).padding(3.dp).clip(CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Image(painterResource(R.drawable.ic_klyro_launcher_background), null, Modifier.matchParentSize())
                    val palette = remember(ui.accentId, ui.accent, hasError) {
                        // Use the dark variant of the selected accent against the dark portrait.
                        val accent = if (ui.accentId.startsWith("mono-")) ui.accent
                        else KlyroColors.create(dark = true, accentId = ui.accentId).accent
                        KlyroMascotPalette(accent, hasError = hasError)
                    }
                    val bodyTint = remember(palette) { ColorFilter.colorMatrix(palette.bodyMatrix()) }
                    val scale = Modifier.matchParentSize().graphicsLayer { scaleX = 1.36f; scaleY = 1.36f }
                    Image(painterResource(R.drawable.ic_klyro_ribbon_body), null, scale, colorFilter = bodyTint)
                    Image(
                        painterResource(when {
                            hasError -> R.drawable.ic_klyro_ribbon_error
                            smiling -> R.drawable.ic_klyro_ribbon_hello
                            else -> R.drawable.ic_klyro_ribbon_rest
                        }),
                        contentDescription = null,
                        modifier = scale.testTag(when {
                            hasError -> "home-mascot-error"
                            smiling -> "home-mascot-greeting"
                            else -> "home-mascot-resting"
                        }),
                        colorFilter = ColorFilter.tint(when {
                            hasError -> palette.error
                            smiling -> palette.greeting
                            else -> palette.rest
                        })
                    )
                }
            }
        }
    }
}
