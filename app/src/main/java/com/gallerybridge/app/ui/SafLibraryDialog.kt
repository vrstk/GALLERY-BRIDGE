package com.gallerybridge.app.ui

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.ui.graphics.asImageBitmap
import coil3.imageLoader
import coil3.toBitmap
import coil3.request.SuccessResult
import coil3.request.allowHardware
import kotlinx.coroutines.ensureActive
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import com.gallerybridge.app.R
import com.gallerybridge.app.network.LibraryFolderPresentation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.request.ImageRequest
import coil3.request.CachePolicy
import com.gallerybridge.app.network.LibraryListing
import com.gallerybridge.app.network.LibraryMosaicRows
import com.gallerybridge.app.network.MailLibraryReader
import com.gallerybridge.app.network.SafLibraryReader
import kotlinx.coroutines.CancellationException

@Composable
internal fun SafLibraryDialog(rawTree: String, rootName: String, onClose: () -> Unit,
    embedded: Boolean = false) {
    val context = LocalContext.current.applicationContext
    key(rawTree) {
        LibraryBrowserDialog(rootName, onClose,
            load = { id -> SafLibraryReader.list(context, rawTree, id) },
            photoModel = { entry ->
                ImageRequest.Builder(context).data(SafLibraryReader.photoUri(rawTree, entry))
                    .diskCachePolicy(CachePolicy.DISABLED).memoryCachePolicy(CachePolicy.DISABLED).build()
            }, thumbnailModel = { entry ->
                val request = ImageRequest.Builder(context).data(SafLibraryReader.photoUri(rawTree, entry))
                    .size(256, 256).allowHardware(false).diskCachePolicy(CachePolicy.DISABLED)
                    .memoryCachePolicy(CachePolicy.DISABLED).build()
                val result = context.imageLoader.execute(request)
                check(result is SuccessResult) { "Не удалось прочитать миниатюру." }
                result.image.toBitmap()
            }, embedded = embedded)
    }
}

@Composable
internal fun MailLibraryDialog(root: String, email: String, password: String, onClose: () -> Unit,
    embedded: Boolean = false) {
    val context = LocalContext.current.applicationContext
    key(root, email, password) {
        val reader = remember(root, email, password) { MailLibraryReader(root, email, password) }
        LibraryBrowserDialog(root.ifBlank { "Облако Mail" }, onClose,
            load = reader::list, photoModel = { entry ->
                ImageRequest.Builder(context).data(reader.photo(entry))
                    .diskCachePolicy(CachePolicy.DISABLED).memoryCachePolicy(CachePolicy.DISABLED).build()
            }, title = "Медиатека Mail WebDAV",
            thumbnailModel = { entry ->
                reader.thumbnail(entry)
            }, gridNotice = "Миниатюры Mail требуют загрузки файла (до 4 МиБ на снимок).",
            embedded = embedded)
    }
}

@Composable
internal fun LibraryBrowserDialog(
    rootName: String,
    onClose: () -> Unit,
    load: suspend (String?) -> LibraryListing.Snapshot,
    photoModel: suspend (LibraryListing.Entry) -> Any,
    title: String = "Медиатека Android / облака",
    thumbnailModel: (suspend (LibraryListing.Entry) -> Bitmap)? = null,
    gridNotice: String? = null,
    embedded: Boolean = false
) {
    var trail by remember { mutableStateOf(emptyList<LibraryListing.Entry>()) }
    var snapshot by remember { mutableStateOf<LibraryListing.Snapshot?>(null) }
    var failed by remember { mutableStateOf(false) }
    var revision by remember { mutableIntStateOf(0) }
    var page by remember { mutableIntStateOf(0) }
    var grid by remember { mutableStateOf(false) }
    var photo by remember { mutableStateOf<LibraryListing.Entry?>(null) }
    var query by remember { mutableStateOf("") }
    var searchOpen by remember { mutableStateOf(false) }
    var details by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var filter by remember { mutableStateOf(LibraryListing.Filter.ALL) }
    var sort by remember { mutableStateOf(LibraryListing.Sort.NAME_ASC) }
    val visible = remember(snapshot, query, filter, sort) {
        snapshot?.let { LibraryListing.view(it, query, filter, sort) }
    }
    val folderId = trail.lastOrNull()?.id
    val opened = photo
    val listState = key(folderId, revision, page, query, filter, sort) { rememberLazyListState() }
    val gridState = key(folderId, revision, page, query, filter, sort) { rememberLazyListState() }
    val ratios = remember(folderId, revision) { mutableStateMapOf<String, Float>() }
    val thumbnailCache = remember(folderId, revision) { LibraryThumbnailCache() }
    LaunchedEffect(folderId, revision) {
        snapshot = null
        failed = false
        page = 0
        try {
            snapshot = load(folderId)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            failed = true
        }
    }

    val navigateUp: () -> Unit = {
        if (photo != null) photo = null
        else if (trail.isNotEmpty()) {
            snapshot = null
            failed = false
            query = ""
            searchOpen = false
            details = false
            filter = LibraryListing.Filter.ALL
            trail = trail.dropLast(1)
        } else onClose()
    }
    BackHandler(enabled = embedded && opened == null, onBack = navigateUp)
    val browser: @Composable () -> Unit = {
        Surface(Modifier.fillMaxSize().padding(if (embedded) 0.dp else 4.dp),
            shape = if (embedded) androidx.compose.ui.graphics.RectangleShape else MaterialTheme.shapes.medium) {
            Column(Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(enabled = trail.isNotEmpty() || embedded,
                        onClick = navigateUp, modifier = Modifier.testTag("library-back")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Назад")
                    }
                    Column(Modifier.weight(1f)) {
                        Text(trail.lastOrNull()?.let { LibraryFolderPresentation.describe(it.name).title } ?: rootName,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("library-folder-title"))
                        visible?.let { result ->
                            Text("${result.entries.size} из ${snapshot?.entries?.size ?: 0}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    IconButton(onClick = {
                        searchOpen = !searchOpen
                        if (!searchOpen) { query = ""; page = 0 }
                    }, enabled = snapshot != null, modifier = Modifier.testTag("library-search-toggle")) {
                        Icon(Icons.Outlined.Search, contentDescription = "Поиск")
                    }
                    if (thumbnailModel != null) IconButton(
                        onClick = { grid = !grid },
                        modifier = Modifier.testTag("library-grid-toggle")
                    ) {
                        if (grid) Icon(Icons.AutoMirrored.Outlined.List, contentDescription = "Список")
                        else Icon(painterResource(R.drawable.ic_galleries), contentDescription = "Мозаика")
                    }
                    Box {
                        IconButton(onClick = { menu = true },
                            modifier = Modifier.testTag("library-sort-filter")) {
                            Icon(Icons.Outlined.MoreVert, contentDescription = "Действия и вид")
                        }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(text = { Text("Обновить") }, onClick = {
                                menu = false
                                snapshot = null
                                failed = false
                                revision++
                            }, modifier = Modifier.testTag("library-refresh"))
                            DropdownMenuItem(text = { Text(if (details) "Скрыть сведения" else "Сведения") },
                                onClick = { details = !details; menu = false },
                                modifier = Modifier.testTag("library-details"))
                            DropdownMenuItem(text = { Text(if (embedded) "К хранилищам" else "Закрыть") },
                                onClick = { menu = false; onClose() },
                                modifier = Modifier.testTag("library-close"))
                            HorizontalDivider()
                            LibraryListing.Filter.entries.forEach { option ->
                                DropdownMenuItem(text = { Text(
                                    (if (filter == option) "✓ " else "") + option.label) },
                                    onClick = { filter = option; page = 0; menu = false },
                                    modifier = Modifier.testTag("library-filter:" + option.name))
                            }
                            HorizontalDivider()
                            LibraryListing.Sort.entries.forEach { option ->
                                DropdownMenuItem(text = { Text(
                                    (if (sort == option) "✓ " else "") + option.label) },
                                    onClick = { sort = option; page = 0; menu = false },
                                    modifier = Modifier.testTag("library-sort:" + option.name))
                            }
                        }
                    }
                }
                if (details) {
                    Text(title, style = MaterialTheme.typography.labelMedium)
                    Text((listOf(rootName) + trail.map { it.name }).joinToString(" / "),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.testTag("library-full-path"))
                    Text("Только чтение. Наличие файла у провайдера не подтверждает синхронизацию с облаком.",
                        style = MaterialTheme.typography.bodySmall)
                    if (gridNotice != null) Text(gridNotice, style = MaterialTheme.typography.bodySmall)
                }
                val result = visible
                when {
                    failed -> Text("Не удалось прочитать папку. Проверьте доступ и повторите попытку.",
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("library-error"))
                    result == null -> {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        Text("Чтение папки…")
                    }
                    else -> {
                        if (result.incomplete) Text(
                            "Список неполный: провайдер ещё загружает данные или достигнут предел 2000 записей. Обновите список или откройте вложенную папку.",
                            color = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.testTag("library-incomplete"))
                        if (searchOpen) OutlinedTextField(
                            value = query, onValueChange = { query = it; page = 0 },
                            label = { Text("Поиск по имени") }, singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("library-search")
                        )
                        if (result.entries.isEmpty()) {
                            when {
                                snapshot?.empty == true -> Text("Папка пуста.", Modifier.testTag("library-empty"))
                                query.isNotBlank() || filter != LibraryListing.Filter.ALL ->
                                    Text("Нет совпадений среди полученных записей.",
                                        Modifier.testTag("library-no-matches"))
                                else -> Text("Пока нет полученных записей.")
                            }
                        } else {
                            val open: (LibraryListing.Entry) -> Unit = { entry ->
                                if (entry.folder) {
                                    snapshot = null
                                    failed = false
                                    query = ""
                                    searchOpen = false
                                    details = false
                                    filter = LibraryListing.Filter.ALL
                                    trail = trail + entry
                                } else if (entry.photo) photo = entry
                            }
                            key(folderId, revision, page, grid) {
                                if (grid && thumbnailModel != null) {
                                    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                                        val width = maxWidth.value
                                        val entries = result.page(page)
                                        val rows = remember(entries, width) {
                                            LibraryMosaicRows.plan(entries, width)
                                        }
                                        LazyColumn(
                                            state = gridState,
                                            modifier = Modifier.fillMaxSize().testTag("library-grid"),
                                            verticalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            items(rows, key = { it.key }) { row ->
                                                if (!row.photos) {
                                                    val entry = row.entries.single()
                                                    LibraryEntryRow(entry) { open(entry) }
                                                } else if (width > 0f) {
                                                    val layout = LibraryMosaicRows.fit(row, ratios, width)
                                                    Row(
                                                        Modifier.width(layout.width.dp),
                                                        horizontalArrangement = Arrangement.spacedBy(LibraryMosaicRows.GAP.dp)
                                                    ) {
                                                        row.entries.forEachIndexed { index, entry ->
                                                            key(entry.id) {
                                                                LibraryThumbnail(
                                                                    entry, thumbnailModel, thumbnailCache,
                                                                    modifier = Modifier.weight(layout.ratios[index]),
                                                                    imageHeight = layout.height.dp,
                                                                    onRatio = { measured ->
                                                                        if (ratios[entry.id] != measured)
                                                                            ratios[entry.id] = measured
                                                                    }
                                                                ) { open(entry) }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                } else LazyColumn(Modifier.weight(1f).fillMaxWidth().testTag("library-list"), state = listState) {
                                    items(result.page(page), key = { it.id }) { entry ->
                                        LibraryEntryRow(entry) { open(entry) }
                                    }
                                }
                            }
                            if (result.pages > 1) Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(enabled = page > 0, onClick = { page-- }) { Text("Предыдущая") }
                                Text("${page + 1} / ${result.pages}", Modifier.weight(1f))
                                TextButton(enabled = page + 1 < result.pages, onClick = { page++ }) {
                                    Text("Следующая")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (opened != null) {
        val photos = remember(visible) { visible?.entries.orEmpty().filter { it.photo } }
        LibraryFullscreenViewer(photos, opened.id, photoModel, onClose = { photo = null })
    } else if (embedded) browser()
    else Dialog(onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)) { browser() }
}

@Composable
private fun LibraryEntryRow(entry: LibraryListing.Entry, onOpen: () -> Unit) {
    if (entry.folder) {
        LibraryFolderCard(entry, onOpen)
        return
    }
    TextButton(enabled = entry.folder || entry.photo, onClick = onOpen,
        modifier = Modifier.fillMaxWidth().testTag("library-entry:" + entry.id)) {
        Column(Modifier.fillMaxWidth()) {
            Text(entry.name, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(if (entry.folder) "Папка" else if (entry.photo) "Фото" else "Другой файл",
                style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** No folder enumeration or image fetch is triggered by rendering a card. */
@Composable
private fun LibraryFolderCard(entry: LibraryListing.Entry, onOpen: () -> Unit) {
    val card = remember(entry.name) { LibraryFolderPresentation.describe(entry.name) }
    OutlinedCard(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
            .testTag("library-entry:" + entry.id)
    ) {
        Row(Modifier.fillMaxWidth().padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (card.kind == LibraryFolderPresentation.Kind.FOLDER) {
                        Icon(painterResource(R.drawable.ic_folder), contentDescription = null,
                            modifier = Modifier.size(24.dp))
                    } else {
                        Text(when (card.kind) {
                            LibraryFolderPresentation.Kind.MODEL -> "♀"
                            LibraryFolderPresentation.Kind.GALLERY -> "▧"
                            else -> "▤"
                        }, style = MaterialTheme.typography.headlineSmall)
                    }
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(card.title, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleSmall)
                Text(listOfNotNull(card.kind.label, card.date?.toString()).joinToString(" · "),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("›", style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** A thumbnail failure never disables opening the original photo. */
@Composable
private fun LibraryThumbnail(
    entry: LibraryListing.Entry,
    load: suspend (LibraryListing.Entry) -> Bitmap,
    cache: LibraryThumbnailCache,
    modifier: Modifier,
    imageHeight: androidx.compose.ui.unit.Dp,
    onRatio: (Float) -> Unit,
    onOpen: () -> Unit
) {
    var model by remember(cache, entry.id) { mutableStateOf(cache.get(entry.id)) }
    var failed by remember(cache, entry.id) { mutableStateOf(false) }
    LaunchedEffect(cache, entry.id) {
        try {
            val bitmap = model ?: cache.get(entry.id) ?: load(entry)
            coroutineContext.ensureActive()
            cache.put(entry.id, bitmap)
            model = bitmap
            if (bitmap.width > 0 && bitmap.height > 0) onRatio(bitmap.width.toFloat() / bitmap.height)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            failed = true
        }
    }
    Column(modifier.clip(MaterialTheme.shapes.small)
        .clickable(onClick = onOpen).testTag("library-thumbnail:" + entry.id)) {
        Surface(Modifier.fillMaxWidth().height(imageHeight),
            color = MaterialTheme.colorScheme.surfaceContainerHighest) {
            Box(contentAlignment = Alignment.Center) {
                val image = model
                when {
                    failed -> Text("Открыть фото", style = MaterialTheme.typography.labelSmall)
                    image == null -> CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    else -> Image(bitmap = remember(image) { image.asImageBitmap() },
                        contentDescription = entry.name,
                        modifier = Modifier.fillMaxSize().testTag("library-thumbnail-ready:" + entry.id),
                        contentScale = ContentScale.Fit)
                }
            }
        }
        Text(entry.name, Modifier.padding(4.dp), maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelSmall)
    }
}
