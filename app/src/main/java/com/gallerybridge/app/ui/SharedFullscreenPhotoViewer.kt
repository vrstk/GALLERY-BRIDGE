package com.gallerybridge.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.text.style.TextOverflow
import com.gallerybridge.app.core.JustifiedRows
import com.gallerybridge.app.core.Media
import kotlin.math.max

import kotlinx.coroutines.launch

/** Shared fullscreen UI; source adapters own loading, credentials and cache policy. */
@Composable
internal fun <T> SharedFullscreenPhotoViewer(
    photos: List<T>,
    initialIndex: Int,
    photoId: (T) -> String,
    photoName: (T) -> String,
    onClose: () -> Unit,
    onPhotoChanged: (T) -> Unit = {},
    selected: Set<String> = emptySet(),
    onSelection: ((T, Boolean) -> Unit)? = null,
    library: Boolean = false,
    render: @Composable (T, Boolean, Modifier, (Float) -> Unit) -> Unit
) {
    if (photos.isEmpty()) return
    val pager = rememberPagerState(
        initialPage = initialIndex.coerceIn(0, photos.lastIndex),
        pageCount = { photos.size }
    )
    val scope = rememberCoroutineScope()
    val tag = if (library) "library-photo" else "fullscreen-photo"
    var controlsVisible by rememberSaveable { mutableStateOf(true) }
    var zoomPhoto by rememberSaveable {
        mutableStateOf(photoId(photos[initialIndex.coerceIn(0, photos.lastIndex)]))
    }
    var zoom by rememberSaveable { mutableFloatStateOf(1f) }
    var panX by rememberSaveable { mutableFloatStateOf(0f) }
    var panY by rememberSaveable { mutableFloatStateOf(0f) }
    var activeAspectRatio by remember { mutableFloatStateOf(0f) }
    var viewerSize by remember { mutableStateOf(IntSize.Zero) }

    // Switching pictures resets the transform, but rotation restores it for the
    // current picture. A stored transform must never disable swiping on a new one.
    LaunchedEffect(pager.currentPage, photos) {
        val current = photos[pager.currentPage.coerceIn(0, photos.lastIndex)]
        val newPhoto = photoId(current)
        onPhotoChanged(current)
        if (zoomPhoto != newPhoto) {
            zoomPhoto = newPhoto
            zoom = 1f
            panX = 0f
            panY = 0f
            activeAspectRatio = 0f
        }
    }
    BackHandler(onBack = onClose)
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val view = LocalView.current
        val window = (view.parent as? DialogWindowProvider)?.window
        DisposableEffect(window) {
            onDispose {
                // Never leave the host Activity with hidden system bars.
                window?.let {
                    WindowCompat.getInsetsController(it, view).show(
                        WindowInsetsCompat.Type.systemBars()
                    )
                }
            }
        }
        SideEffect {
            window?.let {
                val controller = WindowCompat.getInsetsController(it, view)
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                if (controlsVisible) controller.show(WindowInsetsCompat.Type.systemBars())
                else controller.hide(WindowInsetsCompat.Type.systemBars())
            }
        }

        Box(
            Modifier.fillMaxSize().background(Color.Black)
                .onSizeChanged { viewerSize = it }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { controlsVisible = !controlsVisible },
                        onDoubleTap = {
                            zoom = if (zoom > 1.01f) 1f
                                else PhotoZoomMath.doubleTapScale(
                                    viewerSize.width.toFloat(),
                                    viewerSize.height.toFloat(),
                                    activeAspectRatio
                                )
                            panX = 0f
                            panY = 0f
                        }
                    )
                }
                .testTag(if (library) "library-fullscreen" else "fullscreen-photo-viewer")
        ) {
            HorizontalPager(
                state = pager,
                key = { photoId(photos[it]) },
                userScrollEnabled = zoom <= 1.01f,
                modifier = Modifier.fillMaxSize().testTag("$tag-pager")
            ) { page ->
                val media = photos[page]
                var ratio by rememberSaveable(photoId(media)) { mutableFloatStateOf(0f) }
                val settled = page == pager.settledPage && !pager.isScrollInProgress
                BoxWithConstraints(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    val boundsWidth = constraints.maxWidth.toFloat()
                    val boundsHeight = constraints.maxHeight.toFloat()
                    val isCurrent = page == pager.currentPage
                    val currentScale = if (isCurrent) zoom else 1f
                    val bounds = PhotoZoomMath.bounds(
                        boundsWidth, boundsHeight, ratio, currentScale
                    )
                    val transform = rememberTransformableState { zoomChange, offset, _ ->
                        if (isCurrent) {
                            val candidate = (zoom * zoomChange).coerceIn(1f, PhotoZoomMath.MAX_SCALE)
                            val next = PhotoZoomMath.bounds(
                                boundsWidth, boundsHeight, ratio, candidate
                            )
                            zoom = candidate
                            if (candidate > 1.01f) {
                                panX = (panX + offset.x).coerceIn(-next.x, next.x)
                                panY = (panY + offset.y).coerceIn(-next.y, next.y)
                            } else {
                                panX = 0f
                                panY = 0f
                            }
                        }
                    }
                    Box(
                        modifier = Modifier.fillMaxSize().clipToBounds()
                            .testTag(if (isCurrent) {
                                if (library) "library-fullscreen-image" else "$tag-image"
                            } else if (library) "library-fullscreen-other" else "$tag-image-other")
                            .transformable(
                                state = transform,
                                canPan = { isCurrent && zoom > 1.01f }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        render(
                            media, settled,
                            Modifier.fillMaxSize().graphicsLayer {
                                scaleX = currentScale
                                scaleY = currentScale
                                translationX = if (isCurrent) panX.coerceIn(-bounds.x, bounds.x)
                                    else 0f
                                translationY = if (isCurrent) panY.coerceIn(-bounds.y, bounds.y)
                                    else 0f
                            },
                            { measured ->
                                if (measured > 0f && measured.isFinite()) {
                                    if (ratio != measured) ratio = measured
                                    if (isCurrent) activeAspectRatio = measured
                                }
                            }
                        )
                    }
                }
            }

            if (controlsVisible) {
                Row(
                    modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth()
                        .testTag("$tag-controls-top")
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.52f), Color.Transparent)
                            )
                        )
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onClose, modifier = Modifier.size(40.dp).testTag("$tag-close")) {
                        Icon(Icons.Outlined.Close, contentDescription = "Закрыть фото",
                            tint = Color.White)
                    }
                    Text(
                        "${pager.currentPage + 1} / ${photos.size}",
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f).padding(start = 8.dp)
                            .testTag("$tag-position")
                    )
                    val current = photos[pager.currentPage.coerceIn(0, photos.lastIndex)]
                    if (onSelection != null) Checkbox(
                        checked = photoId(current) in selected,
                        onCheckedChange = { onSelection(current, it) },
                        modifier = Modifier.testTag("fullscreen-photo-selection"),
                        colors = CheckboxDefaults.colors(
                            checkedColor = MaterialTheme.colorScheme.primary,
                            uncheckedColor = Color.White,
                            checkmarkColor = MaterialTheme.colorScheme.onPrimary
                        )
                    )
                }
            }

            if (controlsVisible) {
                Box(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                        .testTag("$tag-controls-bottom")
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.52f))
                            )
                        )
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            photoName(photos[pager.currentPage.coerceIn(0, photos.lastIndex)]),
                            color = Color.White,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (library) Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(enabled = pager.currentPage > 0,
                                onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } },
                                modifier = Modifier.testTag("library-photo-previous")) { Text("Назад") }
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = { zoom = 1f; panX = 0f; panY = 0f }) { Text("По экрану") }
                            Spacer(Modifier.weight(1f))
                            TextButton(enabled = pager.currentPage < photos.lastIndex,
                                onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
                                modifier = Modifier.testTag("library-photo-next")) { Text("Далее") }
                        } else Text(
                            "Свайп — другое фото · Двойное касание — масштаб",
                            color = Color.White.copy(alpha = 0.7f),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 2
                        )
                    }
                }
            }
        }
    }
}
