package com.gallerybridge.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.gallerybridge.app.network.LibraryListing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Read-only viewer; only the settled page requests a photo from its provider. */
@Composable
internal fun LibraryFullscreenViewer(
    photos: List<LibraryListing.Entry>,
    initialId: String,
    load: suspend (LibraryListing.Entry) -> Any,
    onClose: () -> Unit
) {
    val initial = photos.indexOfFirst { it.id == initialId }
    if (initial < 0) return
    val pager = rememberPagerState(initialPage = initial, pageCount = { photos.size })
    val scope = rememberCoroutineScope()
    var zoom by remember(pager.currentPage) { mutableFloatStateOf(1f) }
    var panX by remember(pager.currentPage) { mutableFloatStateOf(0f) }
    var panY by remember(pager.currentPage) { mutableFloatStateOf(0f) }
    var controls by remember { mutableStateOf(true) }
    Dialog(onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black).testTag("library-fullscreen")) {
            HorizontalPager(state = pager, key = { photos[it].id },
                userScrollEnabled = zoom <= 1.01f,
                modifier = Modifier.fillMaxSize().testTag("library-photo-pager")) { index ->
                val entry = photos[index]
                val active = index == pager.settledPage && !pager.isScrollInProgress
                var model by remember(entry.id, active) { mutableStateOf<Any?>(null) }
                var failed by remember(entry.id, active) { mutableStateOf(false) }
                var attempt by remember(entry.id) { mutableIntStateOf(0) }
                var ratio by remember(entry.id, active) { mutableFloatStateOf(0f) }
                LaunchedEffect(entry.id, active, attempt) {
                    if (active) {
                        failed = false
                        model = null
                        try {
                            model = load(entry)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            failed = true
                        }
                    }
                }
                BoxWithConstraints(Modifier.fillMaxSize().clipToBounds(),
                    contentAlignment = Alignment.Center) {
                    val width = constraints.maxWidth.toFloat()
                    val height = constraints.maxHeight.toFloat()
                    val current = index == pager.currentPage
                    val scale = if (current) zoom else 1f
                    val bounds = PhotoZoomMath.bounds(width, height, ratio, scale)
                    val transform = rememberTransformableState { change, offset, _ ->
                        if (current && model != null && !failed) {
                            val next = (zoom * change).coerceIn(1f, PhotoZoomMath.MAX_SCALE)
                            val nextBounds = PhotoZoomMath.bounds(width, height, ratio, next)
                            zoom = next
                            panX = (panX + offset.x).coerceIn(-nextBounds.x, nextBounds.x)
                            panY = (panY + offset.y).coerceIn(-nextBounds.y, nextBounds.y)
                        }
                    }
                    Box(Modifier.fillMaxSize()
                        .testTag(if (current) "library-fullscreen-image" else "library-fullscreen-other")
                        .pointerInput(entry.id, ratio) {
                            detectTapGestures(onTap = { controls = !controls },
                                onDoubleTap = {
                                    if (current && model != null && !failed) {
                                        zoom = if (zoom > 1.01f) 1f else
                                            PhotoZoomMath.doubleTapScale(width, height, ratio)
                                        panX = 0f
                                        panY = 0f
                                    }
                                })
                        }
                        .transformable(transform, canPan = { current && zoom > 1.01f }),
                        contentAlignment = Alignment.Center) {
                        val image = model
                        when {
                            failed -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Не удалось открыть фотографию.", color = Color.White)
                                Button(onClick = { attempt++ }, modifier = Modifier.testTag("library-photo-retry")) {
                                    Text("Повторить")
                                }
                            }
                            image == null -> if (active) CircularProgressIndicator()
                            else -> AsyncImage(model = image, contentDescription = entry.name,
                                modifier = Modifier.fillMaxSize().graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                    translationX = if (current) panX.coerceIn(-bounds.x, bounds.x) else 0f
                                    translationY = if (current) panY.coerceIn(-bounds.y, bounds.y) else 0f
                                }, contentScale = ContentScale.Fit,
                                onSuccess = { result ->
                                    val size = result.painter.intrinsicSize
                                    if (size.width > 0f && size.height > 0f) ratio = size.width / size.height
                                }, onError = { failed = true })
                        }
                    }
                }
            }
            if (controls) {
                Surface(Modifier.align(Alignment.TopCenter).fillMaxWidth(),
                    color = Color.Black.copy(alpha = 0.7f)) {
                    Row(Modifier.statusBarsPadding().padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = onClose, modifier = Modifier.testTag("library-photo-close")) {
                            Text("Закрыть фото", color = Color.White)
                        }
                        Text("${pager.currentPage + 1} / ${photos.size}",
                            color = Color.White, modifier = Modifier.weight(1f)
                                .testTag("library-photo-position"))
                    }
                }
                Surface(Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                    color = Color.Black.copy(alpha = 0.7f)) {
                    Column(Modifier.navigationBarsPadding().padding(8.dp)) {
                        Text(photos[pager.currentPage].name, color = Color.White,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(enabled = pager.currentPage > 0,
                                onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } },
                                modifier = Modifier.testTag("library-photo-previous")) { Text("Назад") }
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = { zoom = 1f; panX = 0f; panY = 0f }) { Text("Масштаб 1:1") }
                            Spacer(Modifier.weight(1f))
                            TextButton(enabled = pager.currentPage < photos.lastIndex,
                                onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
                                modifier = Modifier.testTag("library-photo-next")) { Text("Далее") }
                        }
                    }
                }
            }
        }
    }
}
