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

@Composable
private fun GalleryPhoto(
    media: Media,
    modifier: Modifier,
    contentScale: ContentScale = ContentScale.Fit,
    onAspectRatio: (Float) -> Unit = {}
) {
    CachedGalleryImage(
        media = media,
        modifier = modifier,
        contentScale = contentScale,
        onAspectRatio = onAspectRatio
    )
}

@Composable
internal fun JustifiedPhotoRow(
    row: JustifiedRows.Row,
    selected: Set<String>,
    enabled: Boolean,
    spacing: Dp,
    onOpen: (Media) -> Unit,
    onSelection: (Media, Boolean) -> Unit,
    onAspectRatio: (Media, Float) -> Unit
) {
    PhotoMosaicRow(
        entries = row.photos, id = { it.url }, proportions = row.widths,
        rowWidth = (row.widths.sum() + spacing.value * (row.photos.size - 1)).dp,
        imageHeight = row.height.dp, spacing = spacing
    ) { media, modifier, height ->
            val checked = media.url in selected
            Box(
                modifier.height(height)
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .border(
                        width = if (checked) 1.5.dp else 0.dp,
                        color = MaterialTheme.colorScheme.primary,
                        shape = MaterialTheme.shapes.medium
                    )
            ) {
                GalleryPhoto(
                    media = media,
                    modifier = Modifier.fillMaxSize()
                        .testTag("gallery-mosaic-photo-${media.url}")
                        .clickable { onOpen(media) }
                        .semantics { contentDescription = "Открыть фото: ${media.name}" },
                    onAspectRatio = { onAspectRatio(media, it) }
                )
                Box(Modifier.align(Alignment.TopEnd).padding(2.dp)) {
                    CompactPhotoSelection(
                        checked = checked,
                        enabled = enabled,
                        photoName = media.name,
                        onClick = { onSelection(media, !checked) }
                    )
                }
            }
    }
}


/**
 * The visual mark is deliberately 26 dp, while the transparent 44 dp hit area
 * stays usable. The old 44 dp filled square obscured narrow portrait photos.
 */
@Composable
internal fun CompactPhotoSelection(
    checked: Boolean,
    enabled: Boolean,
    photoName: String,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier.size(44.dp)
            .testTag("gallery-photo-selection")
            .clickable(enabled = enabled, role = Role.Checkbox, onClick = onClick)
            .semantics {
                contentDescription = if (checked) "Снять выделение: $photoName"
                    else "Выбрать фото: $photoName"
                stateDescription = if (checked) "Выбрано" else "Не выбрано"
            },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.size(26.dp).testTag("gallery-photo-selection-visual"),
            shape = CircleShape,
            color = if (checked) colors.primary else Color.Black.copy(alpha = 0.48f),
            border = androidx.compose.foundation.BorderStroke(
                1.dp, if (checked) colors.primary else Color.White.copy(alpha = 0.9f)
            )
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (checked) {
                    Icon(Icons.Filled.Check, contentDescription = null,
                        modifier = Modifier.size(18.dp), tint = colors.onPrimary)
                }
            }
        }
    }
}

/** Source adapter for existing online galleries, retaining selection and session callbacks. */
@Composable
internal fun FullscreenPhotoViewer(
    photos: List<Media>,
    initialIndex: Int,
    selected: Set<String>,
    onSelection: (Media, Boolean) -> Unit,
    onClose: () -> Unit,
    onPhotoChanged: (Media) -> Unit = {}
) {
    SharedFullscreenPhotoViewer(
        photos = photos, initialIndex = initialIndex,
        photoId = { it.url }, photoName = { it.name },
        onClose = onClose, onPhotoChanged = onPhotoChanged,
        selected = selected, onSelection = onSelection
    ) { media, _, modifier, onRatio ->
        GalleryPhoto(media, modifier, onAspectRatio = onRatio)
    }
}
