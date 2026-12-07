package dev.nestorida.notes.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class NotesRepository(context: Context) {
    private val db = NotesDatabaseHelper(context.applicationContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _notes = MutableStateFlow<List<Note>>(emptyList())
    val notes: StateFlow<List<Note>> = _notes.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        scope.launch {
            _notes.value = db.getAllNotes()
        }
    }

    suspend fun getNoteById(id: Long): Note? = withContext(Dispatchers.IO) {
        db.getNoteById(id)
    }

    suspend fun saveNote(note: Note): Long = withContext(Dispatchers.IO) {
        val savedId = db.upsertNote(note.copy(updatedAt = System.currentTimeMillis()))
        _notes.value = db.getAllNotes()
        savedId
    }

    suspend fun restoreNote(note: Note): Long = withContext(Dispatchers.IO) {
        val savedId = db.upsertNote(note.copy(id = 0L))
        _notes.value = db.getAllNotes()
        savedId
    }

    suspend fun deleteNote(id: Long) = withContext(Dispatchers.IO) {
        db.deleteNote(id)
        _notes.value = db.getAllNotes()
    }

    suspend fun togglePin(id: Long, pinned: Boolean) = withContext(Dispatchers.IO) {
        db.togglePin(id, pinned)
        _notes.value = db.getAllNotes()
    }
}
