package com.gallerybridge.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gallerybridge.app.core.CatalogRemoval

@Composable
internal fun CatalogRemovalDialog(
    rows: List<CatalogRemoval.Row>,
    byModel: Boolean,
    onDismiss: () -> Unit,
    onRemove: (List<String>) -> Boolean
) {
    var selected by remember { mutableStateOf(emptySet<String>()) }
    var confirmedUrls by remember { mutableStateOf<List<String>?>(null) }
    var error by remember { mutableStateOf(false) }
    val urls = remember(rows, selected) { CatalogRemoval.selectedUrls(rows, selected) }
    val pending = confirmedUrls
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (pending != null) "Убрать записи из каталога?"
            else if (byModel) "Выбор моделей" else "Выбор публикаций") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (pending == null) {
                    Text(if (byModel)
                        "Для каждой выбранной модели будут выбраны все её записи каталога, включая скрытые фильтрами."
                        else "Можно выбрать записи из текущего списка.")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { selected = rows.mapTo(HashSet()) { it.key } },
                            modifier = Modifier.testTag("catalog-remove-all")) { Text("Выбрать все") }
                        TextButton(onClick = { selected = emptySet() }) { Text("Снять выбор") }
                    }
                    Text("Выбрано записей: ${urls.size}")
                    LazyColumn(Modifier.heightIn(max = 280.dp)) {
                        items(rows, key = { it.key }) { row ->
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = row.key in selected, onCheckedChange = { checked ->
                                    selected = if (checked) selected + row.key else selected - row.key
                                }, modifier = Modifier.testTag("catalog-remove:" + row.key))
                                Column(Modifier.weight(1f)) {
                                    Text(row.label, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    if (byModel) Text("Записей: ${row.urls.size}",
                                        style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                } else {
                    Text("Будет убрано записей: ${pending.size}. Фотографии и папки в облаках, история, избранное и очередь не изменятся.")
                    Text("Записи могут снова появиться при повторном импорте или завершении передачи.",
                        style = MaterialTheme.typography.bodySmall)
                }
                if (error) Text("Не удалось сохранить каталог. Повторите попытку.",
                    color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(
                enabled = if (pending == null) urls.isNotEmpty() else pending.isNotEmpty(),
                onClick = {
                    if (pending == null) confirmedUrls = urls.toList()
                    else if (onRemove(pending)) onDismiss()
                    else error = true
                },
                modifier = Modifier.testTag("catalog-remove-confirm")
            ) { Text(if (pending == null) "Продолжить" else "Убрать") }
        },
        dismissButton = {
            TextButton(onClick = {
                if (pending == null) onDismiss()
                else { confirmedUrls = null; error = false }
            }) { Text(if (pending == null) "Отмена" else "Назад") }
        }
    )
}
