package dev.nestorida.notes

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import dev.nestorida.notes.data.ChecklistItem
import dev.nestorida.notes.data.Note
import dev.nestorida.notes.data.NoteType
import dev.nestorida.notes.data.NotesRepository
import dev.nestorida.notes.data.parseImportedMarkdown
import dev.nestorida.notes.ui.screens.NoteEditorScreen
import dev.nestorida.notes.ui.screens.NotesListScreen
import dev.nestorida.notes.ui.theme.NotesTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private lateinit var repository: NotesRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        repository = NotesRepository(applicationContext)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContent {
            NotesTheme {
                val notes by repository.notes.collectAsState()
                var editingNote by remember { mutableStateOf<Note?>(null) }
                var pendingExportNote by remember { mutableStateOf<Note?>(null) }
                val snackbarHostState = remember { SnackbarHostState() }
                val scope = rememberCoroutineScope()

                val importLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { uri: Uri? ->
                    if (uri == null) return@rememberLauncherForActivityResult
                    scope.launch {
                        runCatching {
                            val name = resolveFileName(uri) ?: "Imported Note.md"
                            val rawText = contentResolver.openInputStream(uri)
                                ?.bufferedReader()
                                ?.use { it.readText() }
                                ?: ""
                            val parsed = parseImportedMarkdown(name, rawText)
                            val savedId = repository.saveNote(parsed)
                            editingNote = repository.getNoteById(savedId) ?: parsed.copy(id = savedId)
                        }.onFailure {
                            snackbarHostState.showSnackbar("Failed to import file")
                        }
                    }
                }

                val exportLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.CreateDocument("text/markdown")
                ) { uri: Uri? ->
                    val noteToExport = pendingExportNote
                    pendingExportNote = null
                    if (uri == null || noteToExport == null) return@rememberLauncherForActivityResult
                    scope.launch {
                        runCatching {
                            contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { writer ->
                                writer.write(noteToExport.toExportMarkdown())
                            }
                            snackbarHostState.showSnackbar("Exported .md file")
                        }.onFailure {
                            snackbarHostState.showSnackbar("Export failed")
                        }
                    }
                }

                val activeNote = editingNote
                if (activeNote != null) {
                    val existingFolders = remember(notes) {
                        notes.map { it.folder.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
                    }
                    NoteEditorScreen(
                        initialNote = activeNote,
                        existingFolders = existingFolders,
                        onSaveNote = { updated, exitAfter ->
                            scope.launch {
                                val savedId = repository.saveNote(updated)
                                if (exitAfter) {
                                    editingNote = null
                                } else if (editingNote?.id == 0L) {
                                    editingNote = updated.copy(id = savedId)
                                }
                            }
                        },
                        onDeleteNote = { toDelete ->
                            editingNote = null
                            if (toDelete.id > 0L) {
                                scope.launch {
                                    repository.deleteNote(toDelete.id)
                                    val result = snackbarHostState.showSnackbar(
                                        message = "Note deleted",
                                        actionLabel = "Undo",
                                        duration = SnackbarDuration.Short
                                    )
                                    if (result == SnackbarResult.ActionPerformed) {
                                        repository.restoreNote(toDelete)
                                    }
                                }
                            }
                        },
                        onShareNote = { shareNote(it) },
                        onExportMarkdown = { noteToExport ->
                            pendingExportNote = noteToExport
                            val safeName = noteToExport.title
                                .trim()
                                .replace(Regex("""[^a-zA-Z0-9._ -]"""), "_")
                                .ifBlank { "note" }
                            exportLauncher.launch("$safeName.md")
                        },
                        onNavigateBack = { editingNote = null }
                    )
                } else {
                    NotesListScreen(
                        notes = notes,
                        snackbarHostState = snackbarHostState,
                        onCreateTextNote = {
                            editingNote = Note(type = NoteType.TEXT)
                        },
                        onCreateChecklistNote = {
                            editingNote = Note(
                                type = NoteType.CHECKLIST,
                                checklist = listOf(ChecklistItem())
                            )
                        },
                        onOpenNote = { note -> editingNote = note },
                        onTogglePin = { note ->
                            scope.launch { repository.togglePin(note.id, !note.isPinned) }
                        },
                        onShareNote = { shareNote(it) },
                        onDeleteNote = { note ->
                            scope.launch {
                                repository.deleteNote(note.id)
                                val result = snackbarHostState.showSnackbar(
                                    message = "Note deleted",
                                    actionLabel = "Undo",
                                    duration = SnackbarDuration.Short
                                )
                                if (result == SnackbarResult.ActionPerformed) {
                                    repository.restoreNote(note)
                                }
                            }
                        },
                        onImportMarkdown = {
                            importLauncher.launch(arrayOf("text/*", "*/*"))
                        }
                    )
                }
            }
        }
    }

    private fun shareNote(note: Note) {
        val text = note.toExportMarkdown().trim()
        if (text.isEmpty()) return
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, note.title.ifBlank { "Note" })
            putExtra(Intent.EXTRA_TEXT, text)
        }
        startActivity(Intent.createChooser(intent, "Share note"))
    }

    private fun resolveFileName(uri: Uri): String? {
        contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) {
                return cursor.getString(idx)
            }
        }
        return uri.lastPathSegment
    }
}
