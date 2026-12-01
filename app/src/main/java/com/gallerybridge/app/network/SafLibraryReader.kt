package com.gallerybridge.app.network

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** Read-only SAF queries. No create, write, rename, delete, or transfer calls. */
internal object SafLibraryReader {
    suspend fun list(context: Context, rawTree: String, folderId: String?): LibraryListing.Snapshot =
        withContext(Dispatchers.IO) {
            val tree = Uri.parse(rawTree)
            require(tree.scheme == "content" && DocumentsContract.isTreeUri(tree)) {
                "Выберите папку в настройках Android."
            }
            val resolver = context.contentResolver
            require(resolver.persistedUriPermissions.any { it.uri == tree && it.isReadPermission }) {
                "Доступ к папке отозван. Выберите её снова."
            }
            val id = folderId ?: DocumentsContract.getTreeDocumentId(tree)
            val directoryUri = DocumentsContract.buildDocumentUriUsingTree(tree, id)
            val verified = resolver.query(directoryUri,
                arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_MIME_TYPE), null, null, null)
                ?.use { cursor ->
                    cursor.moveToFirst() && cursor.getString(0) == id &&
                        cursor.getString(1) == Document.MIME_TYPE_DIR && !cursor.moveToNext()
                } ?: false
            require(verified) { "Провайдер не подтвердил доступность папки." }
            ensureActive()
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, id)
            val projection = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME,
                Document.COLUMN_MIME_TYPE, Document.COLUMN_SIZE)
            val cursor = resolver.query(children, projection, null, null, null)
                ?: error("Провайдер не вернул содержимое папки.")
            cursor.use { c ->
                val rows = mutableListOf<LibraryListing.Entry>()
                while (rows.size <= LibraryListing.LIMIT && c.moveToNext()) {
                    ensureActive()
                    rows += LibraryListing.Entry(c.getString(0).orEmpty(), c.getString(1).orEmpty(),
                        c.getString(2).orEmpty(),
                        if (c.isNull(3)) null else c.getLong(3).takeIf { it >= 0 })
                }
                check(c.extras.getString(DocumentsContract.EXTRA_ERROR).isNullOrBlank()) {
                    "Провайдер сообщил об ошибке чтения папки."
                }
                LibraryListing.snapshot(rows, c.extras.getBoolean(DocumentsContract.EXTRA_LOADING, false))
            }
        }

    fun photoUri(rawTree: String, entry: LibraryListing.Entry): Uri {
        require(entry.photo && !entry.folder)
        return DocumentsContract.buildDocumentUriUsingTree(Uri.parse(rawTree), entry.id)
    }
}
