package com.gallerybridge.app.network

import org.junit.Assert.*
import org.junit.Test

class MailLibraryPolicyTest {
    private val root = MailLibraryPolicy.root("Models")
    private fun response(href: String, directory: Boolean, mime: String = "image/jpeg") = """
        <d:response><d:href>$href</d:href><d:propstat><d:prop>
        <d:resourcetype>${if (directory) "<d:collection/>" else ""}</d:resourcetype>
        <d:getcontenttype>$mime</d:getcontenttype><d:getcontentlength>12</d:getcontentlength>
        </d:prop><d:status>HTTP/1.1 200 OK</d:status></d:propstat></d:response>"""
    private fun xml(vararg responses: String) =
        "<d:multistatus xmlns:d=\"DAV:\">" + responses.joinToString("") + "</d:multistatus>"
    private val parent = response("/Models/", true)

    @Test fun exactParentAndChildrenAreRead() {
        val result = MailLibraryPolicy.parse(root, root, 207, xml(parent,
            response("/Models/Folder/", true), response("/Models/a%20b.jpg", false)))
        assertEquals(2, result.entries.size)
        assertTrue(result.entries.first().folder)
        assertEquals("a b.jpg", result.entries.last().name)
        assertTrue(result.entries.last().photo)
    }

    @Test fun confirmedEmptyFolder() {
        assertTrue(MailLibraryPolicy.parse(root, root, 207, xml(parent)).empty)
    }

    @Test fun invalidResponsesNeverBecomeEmptyFolders() {
        val invalid = listOf(xml(), xml(response("/Models/a.jpg", false)),
            xml(parent, response("https://example.org/Models/a.jpg", false)),
            xml(parent, response("/Elsewhere/a.jpg", false)),
            xml(parent, response("/Models/nested/a.jpg", false)),
            xml(parent, response("/Models/a%2Fb.jpg", false)),
            xml(parent, response("/Models/a.jpg", false), response("/Models/a.jpg", false)))
        for (body in invalid) {
            assertTrue(runCatching { MailLibraryPolicy.parse(root, root, 207, body) }.isFailure)
        }
        assertTrue(runCatching { MailLibraryPolicy.parse(root, root, 401, xml(parent)) }.isFailure)
    }

    @Test fun credentialsCannotBeSentToForeignOriginOrOutsideRoot() {
        for (id in listOf("http://webdav.cloud.mail.ru/Models/a.jpg",
            "https://webdav.cloud.mail.ru:444/Models/a.jpg",
            "https://webdav.cloud.mail.ru/Models2/a.jpg",
            "https://webdav.cloud.mail.ru/Models/a.jpg?token=1",
            "https://user@webdav.cloud.mail.ru/Models/a.jpg",
            "https://example.org/Models/a.jpg")) {
            assertTrue(runCatching { MailLibraryPolicy.checked(root, id) }.isFailure)
        }
    }
}
