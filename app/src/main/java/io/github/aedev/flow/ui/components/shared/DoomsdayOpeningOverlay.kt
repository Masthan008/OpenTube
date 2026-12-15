package io.github.aedev.flow.ui.components.shared

import android.content.ContentResolver
import android.net.Uri
import android.provider.Settings
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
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
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import io.github.aedev.flow.R
import kotlinx.coroutines.delay

private val DoomsdayBackdrop = Color(0xFF050606)
private const val FIRST_FRAME_TIMEOUT_MS = 1_800L
private const val ACTIVE_PLAYBACK_WATCHDOG_MS = 11_000L
private const val WATCHDOG_POLL_MS = 250L
private const val EXIT_FADE_MS = 260

/**
 * Temporary Dec 18th event opening overlay: plays the mobile-cropped Doomsday clip cleanly on
 * launch without cropping the scene, with a centered Skip pill at lower-middle.
 */
@OptIn(UnstableApi::class)
@Composable
fun DoomsdayOpeningOverlay(
    onFirstFrame: () -> Unit,
    onDive: (Float) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnFirstFrame by rememberUpdatedState(onFirstFrame)
    val currentOnDive by rememberUpdatedState(onDive)
    val currentOnDone by rememberUpdatedState(onDone)

    val reduceMotion =
        remember(context) {
            runCatching {
                Settings.Global.getFloat(
                    context.contentResolver,
                    Settings.Global.ANIMATOR_DURATION_SCALE,
                    1f,
                ) == 0f
            }.getOrDefault(false)
        }

    if (reduceMotion) {
        LaunchedEffect(Unit) {
            currentOnFirstFrame()
            currentOnDive(1f)
            OpenTubeOpening.played = true
            currentOnDone()
        }
        return
    }

    var firstFrameRendered by remember { mutableStateOf(false) }
    var isLifecycleResumed by remember { mutableStateOf(true) }
    var finished by remember { mutableStateOf(false) }
    val exitProgress = remember { Animatable(0f) }

    val player =
        remember(context) {
            val videoUri =
                Uri
                    .Builder()
                    .scheme(ContentResolver.SCHEME_ANDROID_RESOURCE)
                    .authority(context.packageName)
                    .appendPath(R.raw.doomsday_opening.toString())
                    .build()

            ExoPlayer
                .Builder(context)
                .setHandleAudioBecomingNoisy(false)
                .build()
                .apply {
                    setAudioAttributes(
                        AudioAttributes
                            .Builder()
                            .setUsage(C.USAGE_ASSISTANCE_SONIFICATION)
                            .setContentType(C.CONTENT_TYPE_MOVIE)
                            .build(),
                        false,
                    )
                    volume = 0f
                    repeatMode = Player.REPEAT_MODE_OFF
                    setMediaItem(MediaItem.fromUri(videoUri))
                    prepare()
                    playWhenReady = true
                }
        }

    DisposableEffect(player, lifecycleOwner) {
        val listener =
            object : Player.Listener {
                override fun onRenderedFirstFrame() {
                    if (!firstFrameRendered) {
                        firstFrameRendered = true
                        currentOnFirstFrame()
                    }
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_ENDED) {
                        finished = true
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    if (!firstFrameRendered) {
                        firstFrameRendered = true
                        currentOnFirstFrame()
                    }
                    finished = true
                }
            }
        val lifecycleObserver =
            LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_PAUSE -> {
                        isLifecycleResumed = false
                        player.pause()
                    }

                    Lifecycle.Event.ON_RESUME -> {
                        isLifecycleResumed = true
                        if (!finished) player.play()
                    }

                    else -> {
                        Unit
                    }
                }
            }
        player.addListener(listener)
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            player.removeListener(listener)
            player.release()
        }
    }

    // Never hold Android's cold-start system splash longer than FIRST_FRAME_TIMEOUT_MS.
    LaunchedEffect(Unit) {
        delay(FIRST_FRAME_TIMEOUT_MS)
        if (!firstFrameRendered) {
            firstFrameRendered = true
            currentOnFirstFrame()
        }
    }

    // Active-playback watchdog: only counts time while Frame 1 is live and app is foregrounded.
    LaunchedEffect(firstFrameRendered) {
        if (!firstFrameRendered) return@LaunchedEffect
        var elapsedActiveMs = 0L
        while (!finished && elapsedActiveMs < ACTIVE_PLAYBACK_WATCHDOG_MS) {
            delay(WATCHDOG_POLL_MS)
            if (isLifecycleResumed && player.isPlaying) {
                elapsedActiveMs += WATCHDOG_POLL_MS
            }
        }
        finished = true
    }

    LaunchedEffect(finished) {
        if (!finished) return@LaunchedEffect
        exitProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(EXIT_FADE_MS, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)),
        ) {
            currentOnDive(value)
        }
        currentOnDive(1f)
        OpenTubeOpening.played = true
        currentOnDone()
    }

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .graphicsLayer { alpha = 1f - exitProgress.value }
                .background(DoomsdayBackdrop)
                .pointerInput(Unit) {
                    detectTapGestures { /* Swallow accidental taps beneath the video surface */ }
                },
    ) {
        AndroidView(
            factory = { ctx ->
                (LayoutInflater.from(ctx).inflate(R.layout.video_player_view, null) as PlayerView).apply {
                    layoutParams =
                        FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setShutterBackgroundColor(android.graphics.Color.rgb(5, 6, 6))
                }
            },
            update = { view ->
                if (view.player !== player) view.player = player
            },
            onRelease = { view ->
                view.player = null
            },
            modifier =
                Modifier
                    .fillMaxSize()
                    .clearAndSetSemantics {},
        )

        if (!finished) {
            OutlinedButton(
                onClick = { finished = true },
                shape = MaterialTheme.shapes.extraLarge,
                colors =
                    ButtonDefaults.outlinedButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f),
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 44.dp),
            ) {
                Text(
                    text = stringResource(R.string.onboarding_btn_skip),
                    style = MaterialTheme.typography.labelLarge,
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
