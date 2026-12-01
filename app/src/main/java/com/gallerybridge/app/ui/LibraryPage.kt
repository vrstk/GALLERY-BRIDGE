package com.gallerybridge.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

private enum class LibrarySource { ANDROID, MAIL }

/** Keep provider roots separate: no merging by filename or assumed synchronization. */
@Composable
internal fun LibraryPage(
    treeUri: String,
    treeName: String,
    folderReady: Boolean,
    mailRoot: String,
    email: String,
    password: String,
    onFolderSettings: () -> Unit,
    onMailSettings: () -> Unit
) {
    var source by remember { mutableStateOf<LibrarySource?>(null) }
    when (source) {
        LibrarySource.ANDROID -> SafLibraryDialog(treeUri, treeName,
            onClose = { source = null }, embedded = true)
        LibrarySource.MAIL -> MailLibraryDialog(mailRoot, email, password,
            onClose = { source = null }, embedded = true)
        null -> GalleryPageColumn {
            LibraryStorageChooser(
                folderSelected = treeUri.isNotBlank(),
                folderReady = folderReady,
                folderName = treeName,
                mailConfigured = email.isNotBlank() && password.isNotBlank(),
                mailRoot = mailRoot,
                onAndroid = { source = LibrarySource.ANDROID },
                onMail = { source = LibrarySource.MAIL },
                onFolderSettings = onFolderSettings,
                onMailSettings = onMailSettings
            )
        }
    }
}

@Composable
internal fun LibraryStorageChooser(
    folderSelected: Boolean,
    folderReady: Boolean,
    folderName: String,
    mailConfigured: Boolean,
    mailRoot: String,
    onAndroid: () -> Unit,
    onMail: () -> Unit,
    onFolderSettings: () -> Unit,
    onMailSettings: () -> Unit
) {
    Text("Выберите хранилище", style = MaterialTheme.typography.titleLarge)
    Text("Просмотр файлов в режиме чтения. Хранилища показываются отдельно.",
        style = MaterialTheme.typography.bodyMedium)
    LibrarySourceCard(
        title = "Android / облачная папка",
        subtitle = if (folderSelected) folderName else "Папка не выбрана",
        status = when {
            folderReady -> "Доступ предоставлен"
            folderSelected -> "Проверьте разрешение Android"
            else -> "Требуется настройка"
        },
        canOpen = folderSelected,
        tag = "library-source-android",
        onOpen = onAndroid, onSettings = onFolderSettings
    )
    LibrarySourceCard(
        title = "Mail WebDAV",
        subtitle = mailRoot.ifBlank { "Корневая папка" },
        status = if (mailConfigured) "Данные указаны · доступ проверяется при открытии"
            else "Требуется настройка",
        canOpen = mailConfigured,
        tag = "library-source-mail",
        onOpen = onMail, onSettings = onMailSettings
    )
}

@Composable
private fun LibrarySourceCard(
    title: String, subtitle: String, status: String,
    canOpen: Boolean, tag: String, onOpen: () -> Unit, onSettings: () -> Unit
) {
    OutlinedCard(Modifier.fillMaxWidth().testTag(tag)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium)
            Text(status, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onOpen, enabled = canOpen,
                    modifier = Modifier.testTag("$tag-open")) { Text("Открыть") }
                TextButton(onClick = onSettings,
                    modifier = Modifier.testTag("$tag-settings")) { Text("Настроить") }
            }
        }
    }
}
