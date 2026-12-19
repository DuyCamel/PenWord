package com.duycamel.penword

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** One serial worker owns this file. Never replace unreadable data with an empty notebook. */
class NotebookStore(directory: File) {
    private val target = File(directory, "notebook.bin")
    private val staging = File(directory, "notebook.new")

    val missing get() = Files.notExists(target.toPath())

    fun load(legacyDraft: String): Notebook {
        if (missing) return Notebook.migrate(legacyDraft)
        return DataInputStream(target.inputStream().buffered()).use { input ->
            with(input) {
                check(readInt() == MAGIC)
                val version = readInt()
                check(version in 1..VERSION)
                val active = readInt()
                val lessons = items {
                    Lesson(string(), string(), string(), items {
                        LessonLine(string(), string(), drawing(), if (readBoolean()) string() else null,
                            if (version == 1) emptyList() else items {
                                InkSource(string(), checkNotNull(drawing()), if (readBoolean()) string() else null)
                            })
                    }, drawing())
                }
                check(read() == -1)
                Notebook(lessons, active)
            }
        }
    }

    fun save(book: Notebook) {
        FileOutputStream(staging).use { file ->
            val output = DataOutputStream(file.buffered())
            with(output) {
                writeInt(MAGIC)
                writeInt(VERSION)
                writeInt(book.active)
                count(book.lessons.size)
                for (lesson in book.lessons) {
                    string(lesson.subject)
                    string(lesson.title)
                    string(lesson.date)
                    count(lesson.lines.size)
                    for (line in lesson.lines) {
                        string(line.text)
                        string(line.original)
                        drawing(line.ink)
                        writeBoolean(line.measuredSuggestion != null)
                        line.measuredSuggestion?.let { string(it) }
                        count(line.otherSources.size)
                        for (source in line.otherSources) {
                            string(source.original)
                            drawing(source.ink)
                            writeBoolean(source.measuredSuggestion != null)
                            source.measuredSuggestion?.let { string(it) }
                        }
                    }
                    drawing(lesson.pending)
                }
                flush()
                file.fd.sync()
            }
        }
        Files.move(staging.toPath(), target.toPath(),
            StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
    }

    private fun DataOutputStream.count(value: Int) {
        require(value in 0..MAX_COUNT)
        writeInt(value)
    }

    private fun DataInputStream.count() = readInt().also { require(it in 0..MAX_COUNT) }

    private fun <T> DataInputStream.items(readItem: () -> T): List<T> {
        val size = count()
        return buildList { repeat(size) { add(readItem()) } }
    }

    private fun DataOutputStream.string(value: String) {
        val bytes = value.toByteArray()
        count(bytes.size)
        write(bytes)
    }

    private fun DataInputStream.string(): String {
        val size = count()
        // This is a local regular file. Reject truncated lengths before allocating the buffer.
        if (size > available()) throw java.io.EOFException()
        return ByteArray(size).also { readFully(it) }.decodeToString(throwOnInvalidSequence = true)
    }

    private fun DataOutputStream.drawing(value: Drawing?) {
        writeBoolean(value != null)
        if (value == null) return
        writeFloat(value.width)
        writeFloat(value.height)
        writeBoolean(value.camera)
        count(value.strokes.size)
        for (stroke in value.strokes) {
            count(stroke.size)
            for (point in stroke) {
                writeFloat(point.x)
                writeFloat(point.y)
                writeLong(point.time)
            }
        }
    }

    private fun DataInputStream.drawing(): Drawing? {
        if (!readBoolean()) return null
        return Drawing(readFloat(), readFloat(), readBoolean(), items {
            items { InkPoint(readFloat(), readFloat(), readLong()) }
        })
    }

    private companion object {
        const val MAGIC = 0x50574E42
        const val VERSION = 2
        const val MAX_COUNT = 8_388_608
    }
}
