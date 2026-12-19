package com.duycamel.penword

import java.io.File
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.IOException
import java.util.zip.ZipInputStream
import java.util.concurrent.Executor
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class NotebookTest {
    @get:Rule val temp = TemporaryFolder()
    private val dot = Drawing(400f, 300f, true, listOf(listOf(InkPoint(4f, 8f, 100L))))
    private val original = LessonLine("Tôi đi học", ink = dot)
    private val note = Lesson(lines = listOf(original), pending = dot.copy(camera = false))

    @Test fun migratesOldDraftOnlyOnceIncludingBlankLinesAndEmoji() {
        val store = NotebookStore(temp.root)
        val first = store.load("Bài 📚\r\n\r\nTiếng Việt\n")
        assertEquals("Bài 📚\n\nTiếng Việt\n", first.current.text)
        val second = first.add(note)
        store.save(second)
        val next = NotebookStore(temp.root).load("Dữ liệu cũ")
        assertEquals(second, next)
        assertEquals(1, next.active)
        assertEquals(note.pending, next.current.pending)
        assertEquals(dot, next.current.lines.single().ink)
        assertNull(next.current.lines.single().measuredSuggestion)
    }

    @Test fun interruptedWriteCannotReplaceSavedLesson() {
        val store = NotebookStore(temp.root)
        val book = Notebook(listOf(note))
        store.save(book)
        File(temp.root, "notebook.new").writeBytes(byteArrayOf(0, 42))
        assertEquals(book, NotebookStore(temp.root).load("cũ"))
        val changed = book.update(note.editLine(0, "Ngày mới"))
        store.save(changed)
        assertEquals(changed, NotebookStore(temp.root).load(""))
    }

    @Test fun rejectsDamagedFileInsteadOfLoadingOldTextOverIt() {
        File(temp.root, "notebook.bin").writeBytes(byteArrayOf(0))
        assertThrows(IOException::class.java) { NotebookStore(temp.root).load("cũ") }
    }

    @Test fun invalidLengthsAndUtf8LeaveTheFileUntouched() {
        val file = File(temp.root, "notebook.bin")
        for (length in listOf(-1, 1, 8_000_000, Int.MAX_VALUE)) {
            DataOutputStream(file.outputStream()).use { out ->
                out.writeInt(0x50574E42)
                out.writeInt(2)
                out.writeInt(0)
                out.writeInt(1)
                out.writeInt(length)
                out.writeByte(255) // invalid UTF-8, including when the declared length is one
                repeat(4) { out.writeInt(0) }
                out.writeBoolean(false)
            }
            val bytes = file.readBytes()
            val session = NotebookSession(NotebookStore(temp.root), Executor { it.run() })
            session.open(session.attach(), { fail("Unexpected migration"); "" }) { book, _ -> assertNull(book) }
            assertArrayEquals(bytes, file.readBytes())
        }
    }

    @Test fun roundTripsFiftyFourThousandSyntheticPoints() {
        val lines = (1..150).map { line ->
            val ink = Drawing(300f, 400f, true, List(15) { index ->
                List(24) { i -> InkPoint(i.toFloat() * 10, index.toFloat() * 10, (index * 24L + i) * 16L) }
            })
            LessonLine("Dòng thử nghiệm $line", ink = ink)
        }
        val book = Notebook(listOf(Lesson(lines = lines)))
        NotebookStore(temp.root).save(book)
        assertEquals(book, NotebookStore(temp.root).load(""))
    }

    @Test fun failureKeepsPendingInkAndEditsAcrossRecreation() {
        val store = NotebookStore(temp.root)
        val book = Notebook(listOf(note))
        store.save(book)
        val session = NotebookSession(store, Executor { it.run() })
        val owner = session.attach()
        val pending = book.update(note.copy(title = "Nháp chưa lưu"))
        assertTrue(File(temp.root, "notebook.new").mkdir())
        session.save(owner, pending, pending.update(pending.current.append(original)), true) { assertFalse(it) }
        assertEquals(book, store.load(""))
        val next = session.attach()
        session.open(next, { "" }) { draft, dirty ->
            assertTrue(dirty)
            assertEquals(pending, draft)
            assertEquals(note.pending, draft!!.current.pending)
        }
        session.save(owner, book, book, false) { fail("Stale Activity") }
        assertFalse(session.current(owner))
    }

    @Test fun serializedCommitKeepsTheLatestEditsExactlyOnce() {
        val queue = mutableListOf<Runnable>()
        val store = NotebookStore(temp.root)
        val session = NotebookSession(store, Executor { queue.add(it) })
        val owner = session.attach()
        val draft = Notebook(listOf(note))
        val committed = draft.update(note.append(original.copy(measuredSuggestion = "Tôi di học")))
        session.save(owner, draft, draft, false) { fail("Coalesced edit") }
        session.save(owner, draft, committed, true) { assertTrue(it) }
        session.detach(owner)
        session.open(session.attach(), { "" }) { copy, dirty ->
            assertFalse(dirty)
            assertEquals(committed, copy)
        }
        queue.forEach { it.run() }
        val restored = store.load("").current
        assertEquals("Tôi đi học\nTôi đi học", restored.text)
        assertNull(restored.pending)
        assertNull(restored.lines.first().measuredSuggestion)
        assertEquals("Tôi di học", restored.lines.last().measuredSuggestion)
    }

    @Test fun editAndInsertBeforeIdenticalLinesPreservesTheCorrectInk() {
        val second = original.copy(ink = dot.copy(camera = false))
        val lesson = note.copy(lines = listOf(original, second))
        val edit = lesson.edit("Tôi đi học\nTôi đi học!", lesson.text.length, 0, 1)
        assertEquals(original, edit.lines.first())
        assertEquals(second.copy(text = "Tôi đi học!"), edit.lines.last())
        val inserted = edit.edit("\n" + edit.text, 0, 0, 1)
        assertEquals(listOf(LessonLine("")) + edit.lines, inserted.lines)
        assertEquals(edit, inserted.edit(edit.text, 0, 1, 0))
        val middle = lesson.edit("Tôi đi học\n\nTôi đi học", original.text.length, 0, 1)
        assertEquals(listOf(original, LessonLine(""), second), middle.lines)
        assertEquals(lesson, middle.edit(lesson.text, original.text.length + 1, 1, 0))
        val fixed = lesson.edit("Tôi đã học\nTôi đi học", 5, 1, 1)
        assertEquals(listOf(original.copy(text = "Tôi đã học"), second), fixed.lines)
        assertEquals("Tôi đi học", inserted.editLine(1, "Tôi đã đi học").lines[1].original)
    }

    @Test fun keepsShortStrokesAndRejectsInvalidGeometry() {
        assertEquals(1, dot.strokes.single().size)
        assertThrows(IllegalArgumentException::class.java) { dot.copy(width = Float.NaN) }
        assertThrows(IllegalArgumentException::class.java) {
            dot.copy(strokes = listOf(listOf(InkPoint(1f, 2f, 2L), InkPoint(1f, 2f, 1L))))
        }
    }

    @Test fun mergedTextKeepsBothCoordinateSystemsAndOriginalsOnDisk() {
        val second = LessonLine("Ngày mai", ink = dot.copy(camera = false))
        val both = note.copy(lines = listOf(original, second))
        val joined = both.edit("Tôi đi học Ngày mai", original.text.length, 1, 1)
        val store = NotebookStore(temp.root)
        store.save(Notebook(listOf(joined)))
        val line = store.load("").current.lines.single()
        assertEquals("Tôi đi học Ngày mai", line.text)
        assertEquals(original.sources + second.sources, line.sources)
        assertEquals(listOf(second), both.edit("Ngày mai", 0, original.text.length + 1, 0).lines)
    }

    @Test fun firstOpenMigratesEvenIfNoNewEditsAreMade() {
        val store = NotebookStore(temp.root)
        val session = NotebookSession(store, Executor { it.run() })
        session.open(session.attach(), { "Bài cũ" }) { value, dirty ->
            assertFalse(dirty)
            assertEquals("Bài cũ", value!!.current.text)
        }
        assertEquals("Bài cũ", NotebookStore(temp.root).load("khác").current.text)
    }

    @Test fun versionOneWithCorrectedInkSurvivesUpgradeAndAnotherSave() {
        DataOutputStream(File(temp.root, "notebook.bin").outputStream()).use { out ->
            fun string(value: String) {
                val bytes = value.toByteArray()
                out.writeInt(bytes.size)
                out.write(bytes)
            }
            out.writeInt(0x50574E42)
            out.writeInt(1)
            out.writeInt(0) // active
            out.writeInt(1) // lessons
            repeat(3) { string("") }
            out.writeInt(1)
            string("I")
            string("i")
            out.writeBoolean(true)
            out.writeFloat(dot.width)
            out.writeFloat(dot.height)
            out.writeBoolean(true)
            out.writeInt(1)
            out.writeInt(1)
            out.writeFloat(4f)
            out.writeFloat(8f)
            out.writeLong(100L)
            out.writeBoolean(false) // no test suggestion
            out.writeBoolean(false) // no pending strokes
        }
        val store = NotebookStore(temp.root)
        val book = store.load("")
        assertEquals(LessonLine("I", "i", dot), book.current.lines.single())
        store.save(book)
        assertEquals(book, NotebookStore(temp.root).load(""))
    }

    @Test fun onlyModelSuggestionsAreTrimmedAndDeduplicated() {
        assertEquals(listOf("i", "í"), recognitionChoices(listOf("i", " i ", "i", "\n", "í")))
        assertEquals(5, recognitionChoices((1..10).map { it.toString() }).size)
        val edited = note.editLine(0, "  i   ")
        assertEquals("  i   ", edited.text)
    }

    @Test fun restoredTouchClockKeepsIntervalsAfterReboot() {
        val clock = InkClock()
        assertEquals(0L, clock.relative(1_000_000L, null))
        assertEquals(42L, clock.relative(1_000_042L, 0L))
        clock.reset()
        assertEquals(43L, clock.relative(4L, 42L))
        assertEquals(56L, clock.relative(17L, 43L))
        assertEquals(56L, clock.relative(15L, 56L))
    }

    @Test fun exportAfterCorrectionsIncludesMetadataButNotOriginalOrTestData() {
        val lesson = note.copy(subject = "Văn", title = "Tiêu đề", date = "19/12/2026",
            lines = listOf(original.copy(measuredSuggestion = "Chưa sửa"))).editLine(0, "Đã sửa")
        val bytes = ByteArrayOutputStream()
        Docx.write(bytes, lesson.text, lesson.subject, lesson.title, lesson.date)
        ZipInputStream(bytes.toByteArray().inputStream()).use { zip ->
            while (checkNotNull(zip.nextEntry).name != "word/document.xml") zip.closeEntry()
            val xml = zip.readBytes().toString(Charsets.UTF_8)
            for (text in listOf("Văn", "Tiêu đề", "19/12/2026", "Đã sửa")) assertTrue(xml.contains(text))
            assertFalse(xml.contains("Chưa sửa"))
            assertFalse(xml.contains(original.text))
        }
    }

    @Test fun erasingAMergedLinesMeasurementsKeepsOriginalInkAndOtherLines() {
        val first = original.copy(text = "Đã sửa", measuredSuggestion = "test-suggestion-A")
        val second = LessonLine("Gộp", ink = dot.copy(camera = false), measuredSuggestion = "test-suggestion-B")
        val last = original.copy(measuredSuggestion = "another-line")
        val lesson = note.copy(lines = listOf(first, second, last))
        val merged = lesson.edit("Đã sửa Gộp\nTôi đi học", first.text.length, 1, 1)
        val book = Notebook(listOf(merged, note))
        assertTrue(book.current.lines.first().hasMeasurement)
        val store = NotebookStore(temp.root)
        store.save(book)
        store.save(book.eraseMeasurements(0))
        val loaded = NotebookStore(temp.root).load("")
        val clean = loaded.current.lines.first()
        assertFalse(clean.hasMeasurement)
        assertEquals("Đã sửa Gộp", clean.text)
        assertEquals(original.sources + second.sources.map { it.copy(measuredSuggestion = null) }, clean.sources)
        assertEquals(last, loaded.current.lines.last())
        assertEquals(note, loaded.lessons[1])
        assertEquals(lesson.pending, loaded.current.pending)
        assertFalse(File(temp.root, "notebook.bin").readText().contains("test-suggestion"))
        assertFalse(File(temp.root, "notebook.new").exists())
    }
}
