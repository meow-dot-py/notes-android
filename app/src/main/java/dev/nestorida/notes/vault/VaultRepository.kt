package dev.nestorida.notes.vault

import android.content.Context
import dev.nestorida.notes.data.ChecklistItem
import dev.nestorida.notes.data.Note
import dev.nestorida.notes.data.NoteColor
import dev.nestorida.notes.data.NoteType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

class VaultRepository(context: Context) {
    private val appContext = context.applicationContext
    private val vaultFile = File(appContext.filesDir, "vault.enc")
    private val tempFile = File(appContext.filesDir, "vault.enc.tmp")
    private val mutex = Mutex()

    private val _notes = MutableStateFlow<List<Note>>(emptyList())
    val notes: StateFlow<List<Note>> = _notes.asStateFlow()

    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    suspend fun unlock(): List<Note> = withContext(Dispatchers.IO) {
        mutex.withLock {
            val loaded = readAndDecryptNotes()
            _notes.value = loaded
            _isUnlocked.value = true
            loaded
        }
    }

    fun lock() {
        _notes.value = emptyList()
        _isUnlocked.value = false
    }

    suspend fun getNoteById(id: Long): Note? = withContext(Dispatchers.IO) {
        _notes.value.firstOrNull { it.id == id }
    }

    suspend fun saveNote(note: Note): Long = withContext(Dispatchers.IO) {
        mutex.withLock {
            val current = _notes.value.toMutableList()
            val now = System.currentTimeMillis()
            val assignedId = if (note.id > 0L && current.any { it.id == note.id }) {
                val idx = current.indexOfFirst { it.id == note.id }
                current[idx] = note.copy(
                    folder = note.folder.trim(),
                    tags = note.tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
                    updatedAt = now
                )
                note.id
            } else {
                val nextId = (current.maxOfOrNull { it.id } ?: 0L) + 1L
                current.add(
                    note.copy(
                        id = nextId,
                        folder = note.folder.trim(),
                        tags = note.tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
                        updatedAt = now
                    )
                )
                nextId
            }
            val sorted = sortNotes(current)
            encryptAndWriteNotes(sorted)
            _notes.value = sorted
            assignedId
        }
    }

    suspend fun restoreNote(note: Note): Long = withContext(Dispatchers.IO) {
        mutex.withLock {
            val current = _notes.value.toMutableList()
            val nextId = (current.maxOfOrNull { it.id } ?: 0L) + 1L
            current.add(note.copy(id = nextId))
            val sorted = sortNotes(current)
            encryptAndWriteNotes(sorted)
            _notes.value = sorted
            nextId
        }
    }

    suspend fun deleteNote(id: Long) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val updated = _notes.value.filterNot { it.id == id }
            encryptAndWriteNotes(updated)
            _notes.value = updated
        }
    }

    suspend fun togglePin(id: Long, pinned: Boolean) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val updated = sortNotes(
                _notes.value.map { if (it.id == id) it.copy(isPinned = pinned) else it }
            )
            encryptAndWriteNotes(updated)
            _notes.value = updated
        }
    }

    private fun sortNotes(list: List<Note>): List<Note> =
        list.sortedWith(compareByDescending<Note> { it.isPinned }.thenByDescending { it.updatedAt })

    private fun readAndDecryptNotes(): List<Note> {
        if (!vaultFile.exists()) return emptyList()
        val encrypted = vaultFile.readBytes()
        if (encrypted.isEmpty()) return emptyList()
        val jsonText = VaultCrypto.decrypt(encrypted).toString(Charsets.UTF_8)
        return sortNotes(decodeNotes(jsonText))
    }

    private fun encryptAndWriteNotes(notes: List<Note>) {
        val jsonBytes = encodeNotes(notes).toByteArray(Charsets.UTF_8)
        val encrypted = VaultCrypto.encrypt(jsonBytes)
        tempFile.writeBytes(encrypted)
        if (!tempFile.renameTo(vaultFile)) {
            vaultFile.writeBytes(encrypted)
            tempFile.delete()
        }
    }

    private fun encodeNotes(notes: List<Note>): String {
        val arr = JSONArray()
        notes.forEach { note ->
            val checklistArr = JSONArray()
            note.checklist.forEach { item ->
                checklistArr.put(
                    JSONObject().apply {
                        put("id", item.id)
                        put("text", item.text)
                        put("checked", item.checked)
                    }
                )
            }
            val tagsArr = JSONArray()
            note.tags.forEach { tagsArr.put(it) }

            arr.put(
                JSONObject().apply {
                    put("id", note.id)
                    put("title", note.title)
                    put("content", note.content)
                    put("type", note.type.dbValue)
                    put("checklist", checklistArr)
                    put("folder", note.folder)
                    put("tags", tagsArr)
                    put("color", note.color.key)
                    put("isPinned", note.isPinned)
                    put("createdAt", note.createdAt)
                    put("updatedAt", note.updatedAt)
                }
            )
        }
        return arr.toString()
    }

    private fun decodeNotes(raw: String): List<Note> {
        if (raw.isBlank()) return emptyList()
        val arr = JSONArray(raw)
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val checklistArr = obj.optJSONArray("checklist") ?: JSONArray()
                val checklist = buildList {
                    for (j in 0 until checklistArr.length()) {
                        val itemObj = checklistArr.getJSONObject(j)
                        add(
                            ChecklistItem(
                                id = itemObj.optString("id").ifBlank { UUID.randomUUID().toString() },
                                text = itemObj.optString("text", ""),
                                checked = itemObj.optBoolean("checked", false)
                            )
                        )
                    }
                }
                val tagsArr = obj.optJSONArray("tags") ?: JSONArray()
                val tags = buildList {
                    for (j in 0 until tagsArr.length()) {
                        val t = tagsArr.optString(j).trim()
                        if (t.isNotEmpty()) add(t)
                    }
                }
                add(
                    Note(
                        id = obj.optLong("id", 0L),
                        title = obj.optString("title", ""),
                        content = obj.optString("content", ""),
                        type = NoteType.fromDb(obj.optString("type", "TEXT")),
                        checklist = checklist,
                        folder = obj.optString("folder", ""),
                        tags = tags,
                        color = NoteColor.fromKey(obj.optString("color", "default")),
                        isPinned = obj.optBoolean("isPinned", false),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                    )
                )
            }
        }
    }
}
