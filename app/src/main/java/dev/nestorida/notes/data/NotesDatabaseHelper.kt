package dev.nestorida.notes.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject

class NotesDatabaseHelper(context: Context) : SQLiteOpenHelper(
    context,
    DATABASE_NAME,
    null,
    DATABASE_VERSION
) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_NOTES (
                $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_TITLE TEXT NOT NULL DEFAULT '',
                $COL_CONTENT TEXT NOT NULL DEFAULT '',
                $COL_NOTE_TYPE TEXT NOT NULL DEFAULT 'TEXT',
                $COL_CHECKLIST_JSON TEXT NOT NULL DEFAULT '[]',
                $COL_FOLDER TEXT NOT NULL DEFAULT '',
                $COL_TAGS TEXT NOT NULL DEFAULT '',
                $COL_COLOR_KEY TEXT NOT NULL DEFAULT 'default',
                $COL_IS_PINNED INTEGER NOT NULL DEFAULT 0,
                $COL_CREATED_AT INTEGER NOT NULL,
                $COL_UPDATED_AT INTEGER NOT NULL
            )
            """.trimIndent()
        )
        insertWelcomeNote(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Initial version 1
    }

    private fun insertWelcomeNote(db: SQLiteDatabase) {
        val now = System.currentTimeMillis()
        val welcomeBody = """
            Your offline **Markdown** + **LaTeX** notebook.

            ### Quick Formatting
            - Use **bold**, *italic*, `inline code`, and [links](https://example.com)
            - Create checklists directly or with `- [ ]` syntax
            - Organize notes with **folders**, **tags**, and **colors**

            ### LaTeX Math Examples
            Inline math works like ${'$'}E = mc^2${'$'} or ${'$'}\nabla \cdot \mathbf{E} = \frac{\rho}{\varepsilon_0}${'$'}.

            Block math works with double dollar signs:

            $${'$'}
            \int_0^\infty e^{-x^2}\,dx = \frac{\sqrt{\pi}}{2}
            $${'$'}

            ```python
            def greet(name: str) -> str:
                return f"Hello, {name}!"
            ```

            - [x] Tap **Preview** in the top bar to see rendered output
            - [ ] Start migrating your notes or import `.md` files
        """.trimIndent()

        val values = ContentValues().apply {
            put(COL_TITLE, "Welcome to Notes")
            put(COL_CONTENT, welcomeBody)
            put(COL_NOTE_TYPE, NoteType.TEXT.dbValue)
            put(COL_CHECKLIST_JSON, "[]")
            put(COL_FOLDER, "Getting Started")
            put(COL_TAGS, "markdown,latex")
            put(COL_COLOR_KEY, NoteColor.INDIGO.key)
            put(COL_IS_PINNED, 1)
            put(COL_CREATED_AT, now)
            put(COL_UPDATED_AT, now)
        }
        db.insert(TABLE_NOTES, null, values)
    }

    fun getAllNotes(): List<Note> {
        val notes = mutableListOf<Note>()
        readableDatabase.query(
            TABLE_NOTES,
            null,
            null,
            null,
            null,
            null,
            "$COL_IS_PINNED DESC, $COL_UPDATED_AT DESC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                notes.add(cursor.toNote())
            }
        }
        return notes
    }

    fun getNoteById(id: Long): Note? {
        readableDatabase.query(
            TABLE_NOTES,
            null,
            "$COL_ID = ?",
            arrayOf(id.toString()),
            null,
            null,
            null
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.toNote() else null
        }
    }

    fun upsertNote(note: Note): Long {
        val values = ContentValues().apply {
            put(COL_TITLE, note.title)
            put(COL_CONTENT, note.content)
            put(COL_NOTE_TYPE, note.type.dbValue)
            put(COL_CHECKLIST_JSON, encodeChecklist(note.checklist))
            put(COL_FOLDER, note.folder.trim())
            put(COL_TAGS, note.tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString(","))
            put(COL_COLOR_KEY, note.color.key)
            put(COL_IS_PINNED, if (note.isPinned) 1 else 0)
            put(COL_CREATED_AT, note.createdAt)
            put(COL_UPDATED_AT, note.updatedAt)
        }

        return if (note.id > 0L) {
            writableDatabase.update(
                TABLE_NOTES,
                values,
                "$COL_ID = ?",
                arrayOf(note.id.toString())
            )
            note.id
        } else {
            writableDatabase.insert(TABLE_NOTES, null, values)
        }
    }

    fun deleteNote(id: Long) {
        writableDatabase.delete(TABLE_NOTES, "$COL_ID = ?", arrayOf(id.toString()))
    }

    fun togglePin(id: Long, pinned: Boolean) {
        val values = ContentValues().apply {
            put(COL_IS_PINNED, if (pinned) 1 else 0)
        }
        writableDatabase.update(TABLE_NOTES, values, "$COL_ID = ?", arrayOf(id.toString()))
    }

    private fun Cursor.toNote(): Note {
        val id = getLong(getColumnIndexOrThrow(COL_ID))
        val title = getString(getColumnIndexOrThrow(COL_TITLE))
        val content = getString(getColumnIndexOrThrow(COL_CONTENT))
        val type = NoteType.fromDb(getString(getColumnIndexOrThrow(COL_NOTE_TYPE)))
        val checklistJson = getString(getColumnIndexOrThrow(COL_CHECKLIST_JSON))
        val folder = getString(getColumnIndexOrThrow(COL_FOLDER))
        val rawTags = getString(getColumnIndexOrThrow(COL_TAGS))
        val color = NoteColor.fromKey(getString(getColumnIndexOrThrow(COL_COLOR_KEY)))
        val isPinned = getInt(getColumnIndexOrThrow(COL_IS_PINNED)) == 1
        val createdAt = getLong(getColumnIndexOrThrow(COL_CREATED_AT))
        val updatedAt = getLong(getColumnIndexOrThrow(COL_UPDATED_AT))

        val tags = rawTags
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()

        return Note(
            id = id,
            title = title,
            content = content,
            type = type,
            checklist = decodeChecklist(checklistJson),
            folder = folder,
            tags = tags,
            color = color,
            isPinned = isPinned,
            createdAt = createdAt,
            updatedAt = updatedAt
        )
    }

    private fun encodeChecklist(items: List<ChecklistItem>): String {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("text", item.text)
                    put("checked", item.checked)
                }
            )
        }
        return arr.toString()
    }

    private fun decodeChecklist(raw: String): List<ChecklistItem> {
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        ChecklistItem(
                            id = obj.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                            text = obj.optString("text", ""),
                            checked = obj.optBoolean("checked", false)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    companion object {
        private const val DATABASE_NAME = "notes.db"
        private const val DATABASE_VERSION = 1

        private const val TABLE_NOTES = "notes"
        private const val COL_ID = "id"
        private const val COL_TITLE = "title"
        private const val COL_CONTENT = "content"
        private const val COL_NOTE_TYPE = "note_type"
        private const val COL_CHECKLIST_JSON = "checklist_json"
        private const val COL_FOLDER = "folder"
        private const val COL_TAGS = "tags"
        private const val COL_COLOR_KEY = "color_key"
        private const val COL_IS_PINNED = "is_pinned"
        private const val COL_CREATED_AT = "created_at"
        private const val COL_UPDATED_AT = "updated_at"
    }
}
