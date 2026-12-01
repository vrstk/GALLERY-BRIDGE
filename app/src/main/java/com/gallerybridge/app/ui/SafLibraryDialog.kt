package com.gallerybridge.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.CachePolicy
import com.gallerybridge.app.network.LibraryListing
import com.gallerybridge.app.network.MailLibraryReader
import com.gallerybridge.app.network.SafLibraryReader
import kotlinx.coroutines.CancellationException

@Composable
internal fun SafLibraryDialog(rawTree: String, rootName: String, onClose: () -> Unit) {
    val context = LocalContext.current.applicationContext
    key(rawTree) {
        LibraryBrowserDialog(rootName, onClose,
            load = { id -> SafLibraryReader.list(context, rawTree, id) },
            photoModel = { entry ->
                ImageRequest.Builder(context).data(SafLibraryReader.photoUri(rawTree, entry))
                    .diskCachePolicy(CachePolicy.DISABLED).memoryCachePolicy(CachePolicy.DISABLED).build()
            })
    }
}

@Composable
internal fun MailLibraryDialog(root: String, email: String, password: String, onClose: () -> Unit) {
    val context = LocalContext.current.applicationContext
    key(root, email, password) {
        val reader = remember(root, email, password) { MailLibraryReader(root, email, password) }
        LibraryBrowserDialog(root.ifBlank { "Облако Mail" }, onClose,
            load = reader::list, photoModel = { entry ->
                ImageRequest.Builder(context).data(reader.photo(entry))
                    .diskCachePolicy(CachePolicy.DISABLED).memoryCachePolicy(CachePolicy.DISABLED).build()
            }, title = "Медиатека Mail WebDAV")
    }
}

@Composable
internal fun LibraryBrowserDialog(
    rootName: String,
    onClose: () -> Unit,
    load: suspend (String?) -> LibraryListing.Snapshot,
    photoModel: suspend (LibraryListing.Entry) -> Any,
    title: String = "Медиатека Android / облака"
) {
    var trail by remember { mutableStateOf(emptyList<LibraryListing.Entry>()) }
    var snapshot by remember { mutableStateOf<LibraryListing.Snapshot?>(null) }
    var failed by remember { mutableStateOf(false) }
    var revision by remember { mutableIntStateOf(0) }
    var page by remember { mutableIntStateOf(0) }
    var photo by remember { mutableStateOf<LibraryListing.Entry?>(null) }
    val folderId = trail.lastOrNull()?.id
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

    Dialog(onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize().padding(12.dp), shape = MaterialTheme.shapes.large) {
            Column(Modifier.fillMaxSize().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, Modifier.weight(1f),
                        style = MaterialTheme.typography.titleLarge)
                    TextButton(onClick = onClose) { Text("Закрыть") }
                }
                Text((listOf(rootName) + trail.map { it.name }).joinToString(" / "),
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("Только чтение. Наличие файла у провайдера не подтверждает синхронизацию с облаком.",
                    style = MaterialTheme.typography.bodySmall)
                Row {
                    TextButton(enabled = photo != null || trail.isNotEmpty(), onClick = {
                        if (photo != null) photo = null else {
                            snapshot = null
                            failed = false
                            trail = trail.dropLast(1)
                        }
                    }) { Text("Назад") }
                    TextButton(onClick = {
                        photo = null
                        snapshot = null
                        failed = false
                        revision++
                    }) { Text("Обновить") }
                }
                val selected = photo
                val result = snapshot
                when {
                    selected != null -> {
                        Text(selected.name, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        var imageFailed by remember(selected.id) { mutableStateOf(false) }
                        var model by remember(selected.id) { mutableStateOf<Any?>(null) }
                        LaunchedEffect(selected.id) {
                            try {
                                model = photoModel(selected)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                imageFailed = true
                            }
                        }
                        if (imageFailed) Text("Не удалось открыть фотографию.",
                            color = MaterialTheme.colorScheme.error)
                        else if (model == null) LinearProgressIndicator(Modifier.fillMaxWidth())
                        else AsyncImage(model = model,
                            contentDescription = selected.name,
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            contentScale = ContentScale.Fit,
                            onError = { imageFailed = true })
                    }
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
                        if (result.empty) Text("Папка пуста.", Modifier.testTag("library-empty"))
                        else {
                            Text("Получено записей: ${result.entries.size}")
                            key(folderId, revision, page) {
                                LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                                    items(result.page(page), key = { it.id }) { entry ->
                                        TextButton(
                                            enabled = entry.folder || entry.photo,
                                            onClick = {
                                                if (entry.folder) {
                                                    snapshot = null
                                                    failed = false
                                                    trail = trail + entry
                                                } else if (entry.photo) photo = entry
                                            },
                                            modifier = Modifier.fillMaxWidth().testTag("library-entry:" + entry.id)
                                        ) {
                                            Column(Modifier.fillMaxWidth()) {
                                                Text(entry.name, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                                Text(if (entry.folder) "Папка" else if (entry.photo) "Фото" else "Другой файл",
                                                    style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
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
}
