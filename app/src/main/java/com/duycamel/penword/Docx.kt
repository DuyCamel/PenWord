package com.duycamel.penword

import java.io.FilterOutputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Minimal WordprocessingML document. The caller retains ownership of [write]'s stream. */
object Docx {
    private const val XML = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
    private const val WORD = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"

    fun write(output: OutputStream, text: String) = write(output, text, "", "", "")

    fun write(output: OutputStream, text: String, subject: String, title: String, date: String) {
        val wrapper = object : FilterOutputStream(output) {
            override fun write(b: ByteArray, off: Int, len: Int) = out.write(b, off, len)
            override fun close() = flush()
        }
        ZipOutputStream(wrapper).use { zip ->
            zip.part("[Content_Types].xml") {
                append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
                append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
                append("""<Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>""")
                append("</Types>")
            }
            zip.part("_rels/.rels") {
                append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
                append("""<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>""")
                append("</Relationships>")
            }
            zip.part("word/document.xml") {
                append("""<w:document xmlns:w="$WORD"><w:body>""")
                if (title.isNotBlank()) paragraphs(title, heading = true)
                if (subject.isNotBlank()) paragraphs("Môn $subject")
                if (date.isNotBlank()) paragraphs("Ngày $date")
                paragraphs(text)
                append("</w:body></w:document>")
            }
        }
    }

    private fun Appendable.paragraphs(text: String, heading: Boolean = false) {
        for (line in text.lineSequence()) {
            append("<w:p>")
            if (line.isNotEmpty()) {
                append("<w:r>")
                if (heading) append("""<w:rPr><w:b/><w:sz w:val="32"/></w:rPr>""")
                line.splitToSequence('\t').forEachIndexed { index, segment ->
                    if (index > 0) append("<w:tab/>")
                    append("""<w:t xml:space="preserve">""")
                    append(escape(segment))
                    append("</w:t>")
                }
                append("</w:r>")
            }
            append("</w:p>")
        }
    }

    private fun ZipOutputStream.part(name: String, writeBody: Appendable.() -> Unit) {
        putNextEntry(ZipEntry(name))
        val writer = bufferedWriter(Charsets.UTF_8)
        writer.append(XML)
        writer.writeBody()
        writer.flush()
        closeEntry()
    }

    // Keep supplementary characters intact and replace illegal XML 1.0 code points.
    private fun escape(value: String): String = buildString(value.length) {
        var i = 0
        while (i < value.length) {
            val cp = Character.codePointAt(value, i)
            when (cp) {
                38 -> append("&amp;")
                60 -> append("&lt;")
                62 -> append("&gt;")
                in 0x20..0xD7FF, in 0xE000..0xFFFD, in 0x10000..0x10FFFF -> appendCodePoint(cp)
                else -> append('\uFFFD')
            }
            i += Character.charCount(cp)
        }
    }
}
