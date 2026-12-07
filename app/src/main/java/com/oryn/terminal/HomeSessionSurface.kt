package com.oryn.terminal

import android.content.SharedPreferences
import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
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
private fun homeGreetingDisplayMillis(): Long {
    val default = HomeGreetingPolicy.DISPLAY_MS
    return LocalAccessibilityManager.current
        ?.calculateRecommendedTimeoutMillis(default, containsText = true)
        ?.coerceAtLeast(default) ?: default
}

@Composable
internal fun rememberHomeGreeting(homeOpen: Boolean, enabled: Boolean): HomeGreeting? {
    val prefs = homeIllustrationPrefs(LocalContext.current)
    val displayMillis = homeGreetingDisplayMillis()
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
            delay(displayMillis)
            showing = null
        }
    }
    return showing.takeIf { enabled && homeOpen }
}

@Composable
internal fun HomeSessionSurface(
    bannerSpace: Dp, mascotEnabled: Boolean, greeting: HomeGreeting?,
    hasError: Boolean = false, canGreet: Boolean = true, content: @Composable ColumnScope.() -> Unit
) {
    val ui = LocalKlyroColors.current
    val diameter = 96.dp
    val overlap = if (mascotEnabled) diameter / 2 else 0.dp
    val enabled = mascotEnabled && canGreet && !hasError
    val motion = rememberHomeMotionEnabled()
    val displayMillis = homeGreetingDisplayMillis()
    var manualGreeting by remember(enabled) { mutableStateOf<HomeGreeting?>(null) }
    var tapVersion by remember(enabled) { mutableIntStateOf(0) }
    var repeatBubble by remember(enabled) { mutableStateOf(false) }
    val canRun = enabled && motion
    val bursts = remember(canRun) { HomeMascotTapBurst() }
    var running by remember(canRun) { mutableStateOf(false) }
    var returningWelcome by remember(enabled) { mutableStateOf(false) }
    var dismissedAutomatic by remember(enabled) { mutableStateOf<HomeGreeting?>(null) }
    val runProgress = remember(canRun) { Animatable(0f) }
    LaunchedEffect(running) {
        if (running) {
            runProgress.snapTo(0f)
            runProgress.animateTo(1f, tween(HOME_MASCOT_ESCAPE_MS, easing = LinearEasing))
            running = false
            runProgress.snapTo(0f)
        }
    }
    LaunchedEffect(greeting) { if (greeting == null) dismissedAutomatic = null }
    val visibleGreeting = if (enabled && !running) {
        manualGreeting ?: greeting.takeUnless { it == dismissedAutomatic }
    } else null
    // Keep the text stable through dismissal and replay without unmounting the live region.
    var lastGreeting by remember { mutableStateOf(HomeGreeting.RETURN) }
    SideEffect { if (visibleGreeting != null) lastGreeting = visibleGreeting }
    LaunchedEffect(tapVersion) {
        if (manualGreeting != null) {
            delay(displayMillis)
            manualGreeting = null
        }
    }
    val greetingProgress = remember(visibleGreeting, tapVersion, motion) { Animatable(0f) }
    LaunchedEffect(greetingProgress) {
        if (motion && visibleGreeting != null) {
            greetingProgress.animateTo(1f, tween(700, easing = LinearEasing))
        }
    }
    val smiling by remember(greetingProgress) {
        derivedStateOf { motion && visibleGreeting != null && greetingProgress.value < 0.68f }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().heightIn(min = (bannerSpace - overlap).coerceAtLeast(0.dp)),
            contentAlignment = Alignment.BottomCenter) {
            if (enabled) HomeGreetingBubble(
                visible = visibleGreeting != null,
                greeting = visibleGreeting ?: lastGreeting,
                motion = motion,
                replayProgress = if (motion && repeatBubble && manualGreeting != null && !running) {
                    { greetingProgress.value }
                } else null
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
                val palette = remember(ui.accentId, ui.accent, hasError) {
                    // Use the dark variant of the selected accent against the dark portrait.
                    val accent = if (ui.accentId.startsWith("mono-")) ui.accent
                    else KlyroColors.create(dark = true, accentId = ui.accentId).accent
                    KlyroMascotPalette(accent, hasError = hasError)
                }
                val tap = if (enabled && !running) {
                    val description = stringResource(R.string.home_mascot_description)
                    Modifier.semantics { contentDescription = description }.clickable(
                        role = Role.Button,
                        onClickLabel = stringResource(R.string.home_mascot_say_hello)
                    ) {
                        if (canRun && bursts.record(SystemClock.elapsedRealtime())) {
                            repeatBubble = false
                            manualGreeting = null
                            dismissedAutomatic = greeting
                            returningWelcome = true
                            running = true
                        } else {
                            repeatBubble = visibleGreeting != null
                            manualGreeting = visibleGreeting ?: if (returningWelcome) HomeGreeting.WELCOME
                                else HomeGreeting.RETURN
                            returningWelcome = false
                        }
                        tapVersion++
                    }
                } else Modifier
                Box(
                    Modifier.size(diameter).testTag("home-mascot-avatar").clip(CircleShape).then(tap)
                        .background(ui.sheet, CircleShape).padding(3.dp).clip(CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Image(painterResource(R.drawable.ic_klyro_launcher_background), null, Modifier.matchParentSize())
                    if (!running) {
                        val bodyTint = remember(palette) { ColorFilter.colorMatrix(palette.bodyMatrix()) }
                        val scale = Modifier.matchParentSize().graphicsLayer { scaleX = 1.36f; scaleY = 1.36f }
                        Image(painterResource(R.drawable.ic_klyro_ribbon_tint_mask), null, scale, colorFilter = bodyTint)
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
                if (running) {
                    HomeMascotEscape(diameter, LocalConfiguration.current.screenWidthDp.dp, palette, { runProgress.value },
                        modifier = Modifier.align(Alignment.TopCenter))
                }
            }
        }
    }
}

@Composable
private fun HomeGreetingBubble(
    visible: Boolean, greeting: HomeGreeting, motion: Boolean, replayProgress: (() -> Float)?
) {
    val ui = LocalKlyroColors.current
    AnimatedVisibility(
        visible = visible,
        enter = if (motion) {
            fadeIn(tween(160)) +
                slideInVertically(tween(300, easing = FastOutSlowInEasing)) { it / 4 } +
                scaleIn(tween(300, easing = FastOutSlowInEasing), 0.94f, TransformOrigin(0.5f, 1f))
        } else EnterTransition.None,
        exit = if (motion) fadeOut(tween(130)) else ExitTransition.None
    ) {
        Text(
            stringResource(if (greeting == HomeGreeting.WELCOME)
                R.string.home_welcome else R.string.home_welcome_back),
            Modifier.graphicsLayer {
                // A short response to repeat taps, without hiding text or moving the tap target.
                val progress = ((replayProgress?.invoke() ?: 1f) / .32f).coerceIn(0f, 1f)
                val scale = .96f + .04f * FastOutSlowInEasing.transform(progress)
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(0.5f, 1f)
            }.padding(horizontal = 12.dp, vertical = 4.dp)
                .background(ui.sheet, RoundedCornerShape(16.dp))
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .testTag("home-mascot-bubble")
                .semantics { liveRegion = LiveRegionMode.Polite },
            color = ui.foreground, style = MaterialTheme.typography.bodyMedium
        )
    }
}
