package com.mrdastbaaf.mdbapp.features.player.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.mrdastbaaf.mdbapp.R
import com.mrdastbaaf.mdbapp.core.error.Failure
import com.mrdastbaaf.mdbapp.core.security.SecureScreen
import com.mrdastbaaf.mdbapp.core.ui.component.WatermarkOverlay
import com.mrdastbaaf.mdbapp.core.ui.theme.Spacing
import com.mrdastbaaf.mdbapp.core.util.ExternalLinks
import com.mrdastbaaf.mdbapp.core.util.PersianFormat
import com.mrdastbaaf.mdbapp.features.catalogue.domain.model.Lesson
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

// The player is a dark surface on purpose: it matches the web player (stone
// palette) rather than the light app shell, so the video is not framed by a
// white page.
private val PlayerBackground = Color(0xFF0C0A09)
private val PlayerSurface = Color(0xFF1C1917)
private val PlayerSurfaceHigh = Color(0xFF292524)
private val PlayerMuted = Color(0xFFA8A29E)

/**
 * The lesson player.
 *
 * Wrapped in [SecureScreen], so `FLAG_SECURE` is on for exactly as long as this
 * screen is visible: no screenshots, no screen recording, and a blank recents
 * thumbnail.
 *
 * v1.7.9 — the layout now matches the web player: the video sits at the top,
 * the course's lesson list («سرفصل‌ها») sits below it, and tapping a row swaps
 * the stream in place. The quality selector is a pill on the video itself and
 * lists exactly the renditions the player found in the manifest.
 *
 * The watermark is drawn **client-side**. It deters re-recording and attributes
 * a leak, but it is not content protection — a modified client can simply not
 * draw it, and nothing here changes that. The honest limit is documented in the
 * README; the real fix is server-side signed segment URLs.
 */
@Composable
fun PlayerScreen(
    onBack: () -> Unit,
    viewModel: PlayerViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val course by viewModel.course.collectAsStateWithLifecycle()
    val activeLessonId by viewModel.activeLessonId.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val lessons = course?.lessons.orEmpty()
    val activeLesson = lessons.firstOrNull { it.id == activeLessonId }
    val courseTitle = course?.course?.title.orEmpty()

    // 16:9 until the player reports the real frame — some courses are vertical
    // (608x1080), and a fixed landscape box would shrink them to a sliver.
    var videoAspect by remember { mutableFloatStateOf(16f / 9f) }

    SecureScreen {
        Scaffold(
            containerColor = PlayerBackground,
            topBar = {
                PlayerTopBar(
                    title = activeLesson?.title ?: stringResource(R.string.player_title),
                    subtitle = courseTitle,
                    onBack = onBack,
                )
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(PlayerBackground)
                    .padding(innerPadding),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(videoAspect.coerceIn(0.75f, 16f / 9f))
                        .background(Color.Black),
                    contentAlignment = Alignment.Center,
                ) {
                    when (val current = state) {
                        PlayerUiState.Loading -> CircularProgressIndicator(color = Color.White)

                        is PlayerUiState.Error -> PlayerError(
                            failure = current.failure,
                            onRetry = viewModel::open,
                            onOpenMembership = {
                                ExternalLinks.open(context, ExternalLinks.MEMBERSHIP_URL)
                            },
                        )

                        is PlayerUiState.Ready -> ReadyContent(
                            state = current,
                            viewModel = viewModel,
                            onVideoAspect = { aspect ->
                                if (aspect > 0f) videoAspect = aspect
                            },
                        )
                    }
                }

                if (lessons.isNotEmpty()) {
                    Syllabus(
                        lessons = lessons,
                        activeLessonId = activeLessonId,
                        courseOwned = course?.course?.owned == true,
                        onSelectLesson = viewModel::selectLesson,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlayerTopBar(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
) {
    TopAppBar(
        title = {
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = PlayerMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_left),
                    contentDescription = stringResource(R.string.action_back),
                    tint = Color.White,
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = PlayerBackground,
            titleContentColor = Color.White,
            navigationIconContentColor = Color.White,
        ),
    )
}

/**
 * Playback, and the two ways of changing quality.
 *
 * **HLS** — one `master.m3u8` for the whole lesson. The qualities are renditions
 * *inside* that file, so swapping the URL is not a quality change; it would
 * restart the stream and throw away adaptive switching. The menu therefore lists
 * the video tracks the player discovered and pins one through
 * [ExoPlayer]'s track selection, which switches mid-playback at the next
 * segment boundary.
 *
 * **MP4** — the legacy shape: the server sends one URL per quality, and choosing
 * one builds a new player at the current position. Kept because lessons that
 * have not been converted yet still arrive that way.
 */
@Composable
private fun ReadyContent(
    state: PlayerUiState.Ready,
    viewModel: PlayerViewModel,
    onVideoAspect: (Float) -> Unit,
) {
    val session = state.session

    // 0 is "auto". For MP4 it indexes `qualities`; for HLS it indexes the
    // tracks the player reported.
    var selectedIndex by remember(session.videoUrl) { mutableIntStateOf(0) }
    var resumeAt by remember(session.videoUrl) { mutableLongStateOf(state.startPositionMillis) }
    var tracks by remember(session.videoUrl) { mutableStateOf<List<VideoTrack>>(emptyList()) }

    val hlsLabels = tracks.map { it.label }
    val labels = if (session.isHls) hlsLabels else session.qualities.map { it.label }

    val pinned = if (session.isHls) tracks.getOrNull(selectedIndex - 1) else null
    val activeUrl = if (session.isHls) {
        session.videoUrl
    } else {
        session.qualities.getOrNull(selectedIndex - 1)?.url ?: session.videoUrl
    }
    val activeLabel = labels.getOrNull(selectedIndex - 1)
        ?: stringResource(R.string.player_quality_auto)

    Box(modifier = Modifier.fillMaxSize()) {
        VideoSurface(
            videoUrl = activeUrl,
            // Explicit for HLS: an .m3u8 behind a proxy or a signed URL has no
            // usable extension, and a player that guesses wrong treats a
            // playlist as a video file and shows nothing.
            mimeType = if (session.isHls) MimeTypes.APPLICATION_M3U8 else null,
            pinnedTrack = pinned,
            watermarkText = session.watermarkText,
            startPositionMillis = resumeAt,
            onTracksDiscovered = { discovered ->
                if (session.isHls && discovered != tracks) tracks = discovered
            },
            onVideoAspect = onVideoAspect,
            onProgress = { position, duration ->
                resumeAt = position
                viewModel.onPositionChanged(position, duration)
            },
            onStopped = viewModel::onStopped,
        )

        QualityBadge(
            activeLabel = activeLabel,
            qualities = labels,
            selectedIndex = selectedIndex,
            onSelect = { selectedIndex = it },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(Spacing.sm),
        )
    }
}

/**
 * Media3 marks part of its UI surface `@UnstableApi`, which is an opt-in error
 * rather than a warning — without this the module does not compile.
 */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun VideoSurface(
    videoUrl: String,
    mimeType: String?,
    pinnedTrack: VideoTrack?,
    watermarkText: String,
    startPositionMillis: Long,
    onTracksDiscovered: (List<VideoTrack>) -> Unit,
    onVideoAspect: (Float) -> Unit,
    onProgress: (positionMillis: Long, durationMillis: Long) -> Unit,
    onStopped: (positionMillis: Long, durationMillis: Long) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // The listener and the loops below outlive a recomposition; these keep them
    // pointing at the current lambdas instead of the first ones.
    val currentOnTracksDiscovered by rememberUpdatedState(onTracksDiscovered)
    val currentOnVideoAspect by rememberUpdatedState(onVideoAspect)
    val currentOnProgress by rememberUpdatedState(onProgress)
    val currentOnStopped by rememberUpdatedState(onStopped)

    // Keyed on the URL: a new source (a different MP4 quality, or a re-issued
    // ticket) builds a new player rather than reusing one that holds the old
    // media item. An HLS quality change keeps the same URL, so the player — and
    // the playback position — survive it.
    val exoPlayer = remember(videoUrl) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(
                MediaItem.Builder()
                    .setUri(videoUrl)
                    .apply { if (mimeType != null) setMimeType(mimeType) }
                    .build(),
            )
            if (startPositionMillis > 0L) seekTo(startPositionMillis)
            prepare()
            playWhenReady = true
        }
    }

    // The menu can only list what the manifest actually contains, so the tracks
    // come from the player, not from a hardcoded 480/720/1080.
    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onTracksChanged(tracks: Tracks) {
                currentOnTracksDiscovered(tracks.videoRenditions())
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    val rotated = videoSize.unappliedRotationDegrees % 180 != 0
                    val width = if (rotated) videoSize.height else videoSize.width
                    val height = if (rotated) videoSize.width else videoSize.height
                    if (width > 0 && height > 0) {
                        currentOnVideoAspect(width.toFloat() / height.toFloat())
                    }
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose { exoPlayer.removeListener(listener) }
    }

    // Applying the pin is what a quality change *is* for HLS. Null means auto:
    // clearing the constraints hands the decision back to the player's
    // adaptation. A pin sets both the floor and the ceiling, so choosing 720p
    // really plays 720p even when the network could afford 1080p.
    LaunchedEffect(exoPlayer, pinnedTrack) {
        val parameters = exoPlayer.trackSelectionParameters.buildUpon()
        if (pinnedTrack == null) {
            parameters.clearVideoSizeConstraints()
        } else {
            val width = pinnedTrack.width.takeIf { it > 0 }
            if (width != null) {
                parameters.setMinVideoSize(width, pinnedTrack.height)
                parameters.setMaxVideoSize(width, pinnedTrack.height)
            } else {
                parameters.setMinVideoSize(0, 0)
                parameters.setMaxVideoSize(Int.MAX_VALUE, pinnedTrack.height)
            }
        }
        exoPlayer.trackSelectionParameters = parameters.build()
    }

    DisposableEffect(lifecycleOwner, exoPlayer) {
        // A video that keeps playing in the background is both a battery problem
        // and an access problem: the ticket is 15 minutes long, and audio-only
        // playback after the user left the screen is not something they asked
        // for.
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) exoPlayer.pause()
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            currentOnStopped(exoPlayer.currentPosition, exoPlayer.duration.coerceAtLeast(0L))
            exoPlayer.release()
        }
    }

    LaunchedEffect(exoPlayer) {
        while (isActive) {
            delay(PROGRESS_TICK_MILLIS)
            if (exoPlayer.isPlaying) {
                currentOnProgress(exoPlayer.currentPosition, exoPlayer.duration.coerceAtLeast(0L))
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    this.player = exoPlayer
                    useController = true
                    keepScreenOn = true
                    setShowNextButton(false)
                    setShowPreviousButton(false)
                }
            },
            // The factory runs once; without this, a new source would keep the
            // old, already-released player attached to the view.
            update = { view -> view.player = exoPlayer },
            modifier = Modifier.fillMaxSize(),
        )

        // Tiled and drifting: a corner label is trivially cropped out of a
        // screen recording, this is not.
        WatermarkOverlay(
            text = watermarkText,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/**
 * One video rendition the manifest offers.
 *
 * [label] is what the menu shows; [height] is what the pin is expressed in,
 * because `setMaxVideoSize` speaks in pixels and not in names.
 */
private data class VideoTrack(
    val label: String,
    val width: Int,
    val height: Int,
)

/**
 * Video renditions of an HLS manifest, highest first — the order a viewer
 * expects in a quality menu.
 *
 * A manifest with no `RESOLUTION` attribute yields an empty list, and then the
 * menu is hidden rather than showing an "auto" that is the only choice.
 */
@androidx.annotation.OptIn(UnstableApi::class)
private fun Tracks.videoRenditions(): List<VideoTrack> =
    groups
        .filter { it.type == C.TRACK_TYPE_VIDEO }
        .flatMap { group ->
            (0 until group.length).mapNotNull { index ->
                group.getTrackFormat(index).height?.takeIf { it > 0 }?.let { height ->
                    VideoTrack(
                        // Persian digits on screen, ASCII on the wire.
                        label = "${PersianFormat.toPersianDigits(height.toString())}p",
                        width = group.getTrackFormat(index).width ?: 0,
                        height = height,
                    )
                }
            }
        }
        .distinctBy { it.height }
        .sortedByDescending { it.height }

/**
 * The quality pill on the video, with the same choices the web player offers:
 * «خودکار» plus one row per rendition, the active one ticked.
 *
 * Always visible — even with a single rendition it tells the viewer that the
 * quality is automatic, which is what the web's static «کیفیت: خودکار» does.
 */
@Composable
private fun QualityBadge(
    activeLabel: String,
    qualities: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val canChoose = qualities.isNotEmpty()

    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(Color.Black.copy(alpha = 0.55f))
                .then(if (canChoose) Modifier.clickable { expanded = true } else Modifier)
                .padding(horizontal = Spacing.sm + Spacing.xs, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(R.string.player_quality_badge, activeLabel),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
            )
            if (canChoose) {
                Icon(
                    painter = painterResource(R.drawable.ic_chevron_down),
                    contentDescription = stringResource(R.string.player_quality_change),
                    tint = Color.White,
                    modifier = Modifier.size(14.dp),
                )
            }
        }

        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            QualityItem(
                text = stringResource(R.string.player_quality_auto),
                selected = selectedIndex == 0,
                onClick = {
                    onSelect(0)
                    expanded = false
                },
            )
            qualities.forEachIndexed { index, qualityLabel ->
                QualityItem(
                    text = qualityLabel,
                    selected = selectedIndex == index + 1,
                    onClick = {
                        onSelect(index + 1)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun QualityItem(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                Text(
                    text = text,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                )
                if (selected) {
                    Icon(
                        painter = painterResource(R.drawable.ic_tick_circle),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        },
        onClick = onClick,
    )
}

/**
 * The course's lessons under the video — the web player's «سرفصل‌ها» tab.
 *
 * A row is only tappable when the course is owned or the lesson is a free
 * preview; the server still makes the final decision when the ticket is asked
 * for, so the lock is advisory and never the only gate.
 */
@Composable
private fun Syllabus(
    lessons: List<Lesson>,
    activeLessonId: String,
    courseOwned: Boolean,
    onSelectLesson: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(PlayerBackground),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.md, vertical = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Box(
                modifier = Modifier
                    .size(width = 4.dp, height = 16.dp)
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.primary),
            )
            Text(
                text = stringResource(
                    R.string.player_syllabus_title,
                    PersianFormat.formatNumber(lessons.size.toLong()),
                ),
                style = MaterialTheme.typography.titleSmall,
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = Spacing.md,
                end = Spacing.md,
                bottom = Spacing.lg,
            ),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            itemsIndexed(items = lessons, key = { _, lesson -> lesson.id }) { index, lesson ->
                LessonRow(
                    index = index + 1,
                    lesson = lesson,
                    current = lesson.id == activeLessonId,
                    locked = !courseOwned && !lesson.isFreePreview,
                    onClick = { onSelectLesson(lesson.id) },
                )
            }
        }
    }
}

@Composable
private fun LessonRow(
    index: Int,
    lesson: Lesson,
    current: Boolean,
    locked: Boolean,
    onClick: () -> Unit,
) {
    val primary = MaterialTheme.colorScheme.primary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (current) primary.copy(alpha = 0.20f) else PlayerSurface)
            .clickable(enabled = !locked, onClick = onClick)
            .padding(horizontal = Spacing.sm + Spacing.xs, vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(if (current) primary else PlayerSurfaceHigh),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = PersianFormat.formatNumber(index.toLong()),
                style = MaterialTheme.typography.labelSmall,
                color = if (current) MaterialTheme.colorScheme.onPrimary else PlayerMuted,
                fontWeight = FontWeight.SemiBold,
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = lesson.title,
                style = MaterialTheme.typography.bodySmall,
                color = if (locked) PlayerMuted else Color.White,
                fontWeight = if (current) FontWeight.Bold else FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            lesson.durationMinutes?.let { minutes ->
                Text(
                    text = PersianFormat.formatDurationMinutes(minutes),
                    style = MaterialTheme.typography.labelSmall,
                    color = PlayerMuted,
                )
            }
        }

        when {
            locked -> Icon(
                painter = painterResource(R.drawable.ic_lock),
                contentDescription = stringResource(R.string.course_detail_locked),
                tint = PlayerMuted,
                modifier = Modifier.size(16.dp),
            )

            current -> Icon(
                painter = painterResource(R.drawable.ic_play),
                contentDescription = null,
                tint = primary,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun PlayerError(
    failure: Failure,
    onRetry: () -> Unit,
    onOpenMembership: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = Spacing.lg, vertical = Spacing.md),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = failure.userMessage ?: stringResource(R.string.player_error_generic),
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )

        // A 403 is not a bug — the server is saying "this lesson needs a
        // subscription". Offering retry there would just loop.
        if (failure is Failure.Forbidden) {
            Button(
                onClick = onOpenMembership,
                modifier = Modifier.padding(top = Spacing.md),
            ) {
                Text(stringResource(R.string.access_renew))
            }
        } else if (failure.isRetryable || failure is Failure.Unauthorized) {
            OutlinedButton(
                onClick = onRetry,
                modifier = Modifier.padding(top = Spacing.md),
            ) {
                Text(stringResource(R.string.action_retry))
            }
        }
    }
}

/** How often the playback position is read from the player. */
private const val PROGRESS_TICK_MILLIS = 5_000L
