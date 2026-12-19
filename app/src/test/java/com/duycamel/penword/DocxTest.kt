package com.duycamel.penword

import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.w3c.dom.Document
import org.w3c.dom.Element

class DocxTest {
    private val word = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"

    private fun export(text: String): Map<String, Document> {
        val bytes = object : ByteArrayOutputStream() {
            var closed = false
            override fun close() { closed = true }
        }
        Docx.write(bytes, text)
        assertFalse(bytes.closed)
        val parser = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
        }.newDocumentBuilder()
        val parts = mutableMapOf<String, Document>()
        ZipInputStream(bytes.toByteArray().inputStream()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                parts[entry.name] = parser.parse(zip.readBytes().inputStream())
            }
        }
        return parts
    }

    @Test fun emptyDocumentHasOneParagraphAndValidPackageLinks() {
        val parts = export("")
        val types = parts.getValue("[Content_Types].xml")
        val overrideNode = types.getElementsByTagNameNS("*", "Override").item(0) as Element
        val rels = parts.getValue("_rels/.rels")
        val link = rels.getElementsByTagNameNS("*", "Relationship").item(0) as Element
        assertEquals("word/document.xml", link.getAttribute("Target"))
        assertEquals("/word/document.xml", overrideNode.getAttribute("PartName"))
        val doc = parts.getValue("word/document.xml")
        assertEquals(1, doc.getElementsByTagNameNS(word, "p").length)
    }

    @Test fun preservesVietnameseBlankLinesTabsAndSpecialCharacters() {
        val first = "  Tôi đi học <A & B> 'x' \"y\" 📚  "
        val doc = export(first + "\r\n\r\nA\tB\rC\n").getValue("word/document.xml")
        val paragraphs = doc.getElementsByTagNameNS(word, "p")
        assertEquals(5, paragraphs.length)
        assertEquals(first, paragraphs.item(0).textContent)
        assertEquals("", paragraphs.item(1).textContent)
        assertEquals("AB", paragraphs.item(2).textContent)
        assertEquals(1, doc.getElementsByTagNameNS(word, "tab").length)
        assertEquals("C", paragraphs.item(3).textContent)
        assertEquals("", paragraphs.item(4).textContent)
        val t = doc.getElementsByTagNameNS(word, "t").item(0) as Element
        assertEquals("preserve", t.getAttribute("xml:space"))
    }

    @Test fun replacesInvalidXmlCharsAndIsolatedSurrogates() {
        val doc = export("a\u0000b\uD800c\uFFFFd").getValue("word/document.xml")
        assertEquals("a\uFFFDb\uFFFDc\uFFFDd", doc.documentElement.textContent)
    }
}
