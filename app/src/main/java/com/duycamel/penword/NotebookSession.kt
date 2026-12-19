package com.duycamel.penword

import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicLong

/** The application owns one serial disk queue, even while Activities are replaced. */
class NotebookSession(private val store: NotebookStore, private val disk: Executor) {
    private val revision = AtomicLong()
    private var cached: Notebook? = null // disk worker only, includes unsaved edits on failure
    private var dirty = false
    private var owner = 0L // UI thread only

    fun attach(): Long = ++owner
    fun current(id: Long) = owner == id
    fun detach(id: Long) { if (current(id)) owner++ }

    fun open(id: Long, legacy: () -> String, done: (Notebook?, Boolean) -> Unit) {
        if (!current(id)) return
        disk.execute {
            try {
                if (cached == null) {
                    val draft = if (store.missing) legacy() else ""
                    val loaded = store.load(draft)
                    cached = loaded
                    if (draft.isNotEmpty()) {
                        // Keep the existing preference as a fallback if migration cannot finish.
                        dirty = runCatching { store.save(loaded) }.isFailure
                    }
                }
            } catch (_: Exception) {
                done(null, false)
                return@execute
            }
            done(cached, dirty)
        }
    }

    /** Ordinary edits may coalesce. A commit must first persist its original strokes. */
    fun save(id: Long, before: Notebook, after: Notebook, commit: Boolean, done: (Boolean) -> Unit) {
        if (!current(id)) return
        val token = revision.incrementAndGet()
        disk.execute {
            if (!commit && token != revision.get()) return@execute
            cached = before
            dirty = true
            val ok = try {
                if (commit) store.save(before)
                store.save(after)
                cached = after
                dirty = false
                true
            } catch (_: Exception) {
                false
            }
            done(ok)
        }
    }
}
