package com.gallerybridge.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import coil3.compose.AsyncImage
import com.gallerybridge.app.network.LibraryListing
import kotlinx.coroutines.CancellationException

/** Read-only adapter. Only the settled page starts a provider read; no selection. */
@Composable
internal fun LibraryFullscreenViewer(
    photos: List<LibraryListing.Entry>,
    initialId: String,
    load: suspend (LibraryListing.Entry) -> Any,
    onClose: () -> Unit
) {
    val initial = photos.indexOfFirst { it.id == initialId }
    if (initial < 0) return
    SharedFullscreenPhotoViewer(
        photos = photos, initialIndex = initial,
        photoId = { it.id }, photoName = { it.name },
        onClose = onClose, library = true
    ) { entry, active, modifier, onRatio ->
        LibraryPhotoContent(entry, active, load, modifier, onRatio)
    }
}

@Composable
private fun LibraryPhotoContent(
    entry: LibraryListing.Entry,
    active: Boolean,
    load: suspend (LibraryListing.Entry) -> Any,
    modifier: Modifier,
    onRatio: (Float) -> Unit
) {
    // Drop full-size images when their page is no longer active; the thumbnail
    // cache remains independent. Never pass private credentials to Coil.
    var model by remember(entry.id, active) { mutableStateOf<Any?>(null) }
    var failed by remember(entry.id, active) { mutableStateOf(false) }
    var attempt by remember(entry.id) { mutableIntStateOf(0) }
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
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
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
                modifier = modifier, contentScale = ContentScale.Fit,
                onSuccess = { result ->
                    val size = result.painter.intrinsicSize
                    if (size.width > 0f && size.height > 0f) onRatio(size.width / size.height)
                }, onError = { failed = true })
        }
    }
}
