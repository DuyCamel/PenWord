package com.duycamel.penword

/** All snapshots handed to the disk worker contain immutable strokes. */
data class InkPoint(val x: Float, val y: Float, val time: Long)

/** A restored line may predate the last reboot, so start a fresh time origin on resume. */
internal class InkClock {
    private var origin: Long? = null
    private var offset = 0L

    fun reset() { origin = null }

    fun relative(stamp: Long, previous: Long?): Long {
        if (previous == null || origin == null) {
            origin = stamp
            offset = previous?.plus(1L) ?: 0L
        }
        return maxOf(previous ?: 0L, offset + (stamp - checkNotNull(origin)))
    }
}

/** Only model candidates are normalized. Keep the user's approved text verbatim. */
internal fun recognitionChoices(values: List<String>): List<String> = values.asSequence()
    .map { it.replace('\n', ' ').replace('\r', ' ').trim() }
    .filter { it.isNotEmpty() }
    .distinct()
    .take(5)
    .toList()

data class Drawing(
    val width: Float,
    val height: Float,
    val camera: Boolean,
    val strokes: List<List<InkPoint>>
) {
    init {
        require(width.isFinite() && height.isFinite() && width > 0 && height > 0)
        require(strokes.isNotEmpty())
        var last = -1L
        for (stroke in strokes) {
            require(stroke.isNotEmpty())
            for (p in stroke) {
                require(p.x.isFinite() && p.y.isFinite() && p.time >= 0 && p.time >= last)
                last = p.time
            }
        }
    }
}

data class InkSource(val original: String, val ink: Drawing, val measuredSuggestion: String?)

data class LessonLine(
    val text: String,
    // First approved version. The recognizer's unedited output is opt-in only.
    val original: String = text,
    val ink: Drawing? = null,
    val measuredSuggestion: String? = null,
    val otherSources: List<InkSource> = emptyList()
) {
    val sources get() = if (ink == null) otherSources
        else listOf(InkSource(original, ink, measuredSuggestion)) + otherSources
    val hasMeasurement get() = measuredSuggestion != null || otherSources.any { it.measuredSuggestion != null }

    fun withoutMeasurements() = copy(
        measuredSuggestion = null,
        otherSources = otherSources.map { it.copy(measuredSuggestion = null) }
    )
}

data class Lesson(
    val subject: String = "",
    val title: String = "",
    val date: String = "",
    val lines: List<LessonLine> = emptyList(),
    val pending: Drawing? = null
) {
    val text get() = lines.joinToString("\n") { it.text }

    fun append(line: LessonLine): Lesson {
        val body = if (lines.lastOrNull() == LessonLine("")) lines.dropLast(1) else lines
        return copy(lines = body + line, pending = null)
    }

    fun editLine(index: Int, text: String) = copy(lines = lines.toMutableList().apply {
        this[index] = this[index].copy(text = text)
    })

    /** Use the actual edit range. Matching by text would mix up repeated identical lines. */
    fun edit(value: String, start: Int, removed: Int, added: Int): Lesson {
        if (lines.isEmpty()) return copy(lines = value.split('\n').map { LessonLine(it) })
        // Visit just the affected text. Rebuilding and splitting the full document on each
        // keystroke makes long lessons expensive and loses the identity of repeated lines.
        var first = 0
        var lineStart = 0
        while (lineStart + lines[first].text.length < start) {
            lineStart += lines[first++].text.length + 1
        }
        var end = first
        var endStart = lineStart
        while (endStart + lines[end].text.length < start + removed) {
            endStart += lines[end++].text.length + 1
        }
        val tail = endStart + lines[end].text.length + added - removed
        val changed = value.substring(lineStart, tail).split('\n')
        // Removing a complete line (including its newline) must keep the next line's ink.
        val keepLast = start == lineStart && endStart == start + removed
        val source = if (keepLast) lines[end] else lines[first]
        val keepAt = if (keepLast) changed.lastIndex else 0
        val replacement = changed.mapIndexed { i, part ->
            when {
                // Joining lines keeps each original coordinate space, including camera vs touch.
                end > first && changed.size == 1 && !keepLast && lines[end].sources.isNotEmpty() ->
                    source.copy(text = part, otherSources = source.otherSources + lines[end].sources)
                end > first && i == changed.lastIndex && i != keepAt ->
                    lines[end].copy(text = part)
                i == keepAt && (source.ink != null || source.otherSources.isNotEmpty() || source.original != source.text) ->
                    source.copy(text = part)
                else -> LessonLine(part)
            }
        }
        return copy(lines = lines.take(first) + replacement + lines.drop(end + 1))
    }
}

data class Notebook(val lessons: List<Lesson>, val active: Int = 0) {
    init { require(active in lessons.indices) }

    val current get() = lessons[active]

    fun update(lesson: Lesson) = copy(lessons = lessons.toMutableList().apply { this[active] = lesson })
    fun add(lesson: Lesson) = Notebook(lessons + lesson, lessons.size)

    fun eraseMeasurements(index: Int): Notebook {
        val result = current.lines.toMutableList()
        result[index] = result[index].withoutMeasurements()
        return update(current.copy(lines = result))
    }

    companion object {
        fun migrate(legacyDraft: String) = Notebook(listOf(Lesson(
            lines = legacyDraft.lineSequence().map { LessonLine(it) }.toList()
        )))
    }
}
