package dev.nestorida.notes

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import dev.nestorida.notes.data.ChecklistItem
import dev.nestorida.notes.data.Note
import dev.nestorida.notes.data.NoteType
import dev.nestorida.notes.data.NotesRepository
import dev.nestorida.notes.data.parseImportedMarkdown
import dev.nestorida.notes.ui.screens.NoteEditorScreen
import dev.nestorida.notes.ui.screens.NotesListScreen
import dev.nestorida.notes.ui.screens.TriggerCodeDialog
import dev.nestorida.notes.ui.screens.VaultScreen
import dev.nestorida.notes.ui.theme.NotesTheme
import dev.nestorida.notes.vault.BiometricAuthHelper
import dev.nestorida.notes.vault.TriggerMatch
import dev.nestorida.notes.vault.VaultRepository
import dev.nestorida.notes.vault.VaultTriggerManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

class MainActivity : FragmentActivity() {
    private lateinit var repository: NotesRepository
    private lateinit var vaultRepository: VaultRepository
    private lateinit var vaultTriggerManager: VaultTriggerManager

    private var isVaultActive by mutableStateOf(false)
    private var showInitialSetupDialog by mutableStateOf(false)
    private var editingVaultNote by mutableStateOf<Note?>(null)
    private var suppressNextAutoLock = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        repository = NotesRepository(applicationContext)
        vaultRepository = VaultRepository(applicationContext)
        vaultTriggerManager = VaultTriggerManager(applicationContext)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContent {
            NotesTheme {
                val notes by repository.notes.collectAsState()
                val vaultNotes by vaultRepository.notes.collectAsState()
                var editingNote by remember { mutableStateOf<Note?>(null) }
                var pendingExportNote by remember { mutableStateOf<Note?>(null) }
                var importIntoVault by remember { mutableStateOf(false) }
                val snackbarHostState = remember { SnackbarHostState() }
                val scope = rememberCoroutineScope()

                LaunchedEffect(isVaultActive, showInitialSetupDialog) {
                    if (isVaultActive || showInitialSetupDialog) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    }
                }

                val importLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { uri: Uri? ->
                    val targetVault = importIntoVault
                    importIntoVault = false
                    suppressNextAutoLock = false
                    if (uri == null) return@rememberLauncherForActivityResult
                    scope.launch {
                        runCatching {
                            val parsed = withContext(Dispatchers.IO) {
                                val name = resolveFileName(uri) ?: "Imported Note.md"
                                val maxBytes = 5 * 1024 * 1024
                                val rawText = contentResolver.openInputStream(uri)?.use { input ->
                                    val buffer = ByteArray(8192)
                                    val out = ByteArrayOutputStream()
                                    var total = 0
                                    while (true) {
                                        val read = input.read(buffer)
                                        if (read == -1) break
                                        total += read
                                        if (total > maxBytes) {
                                            throw IllegalArgumentException("File is too large to import (max 5 MB)")
                                        }
                                        out.write(buffer, 0, read)
                                    }
                                    out.toByteArray().toString(Charsets.UTF_8)
                                } ?: ""
                                parseImportedMarkdown(name, rawText)
                            }
                            if (targetVault && isVaultActive) {
                                val savedId = vaultRepository.saveNote(parsed)
                                editingVaultNote = vaultRepository.getNoteById(savedId) ?: parsed.copy(id = savedId)
                            } else {
                                val savedId = repository.saveNote(parsed)
                                editingNote = repository.getNoteById(savedId) ?: parsed.copy(id = savedId)
                            }
                        }.onFailure { err ->
                            snackbarHostState.showSnackbar(err.message ?: "Failed to import file")
                        }
                    }
                }

                val exportLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.CreateDocument("text/markdown")
                ) { uri: Uri? ->
                    val noteToExport = pendingExportNote
                    pendingExportNote = null
                    suppressNextAutoLock = false
                    if (uri == null || noteToExport == null) return@rememberLauncherForActivityResult
                    scope.launch {
                        runCatching {
                            withContext(Dispatchers.IO) {
                                contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { writer ->
                                    writer.write(noteToExport.toExportMarkdown())
                                } ?: error("Could not open output stream")
                            }
                            snackbarHostState.showSnackbar("Exported .md file")
                        }.onFailure {
                            snackbarHostState.showSnackbar("Export failed")
                        }
                    }
                }

                if (isVaultActive) {
                    val activeVaultNote = editingVaultNote
                    if (activeVaultNote != null) {
                        val vaultFolders = remember(vaultNotes) {
                            vaultNotes.map { it.folder.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
                        }
                        key(activeVaultNote.id) {
                            NoteEditorScreen(
                                initialNote = activeVaultNote,
                                existingFolders = vaultFolders,
                                onSaveNote = { updated, exitAfter ->
                                    scope.launch {
                                        val savedId = vaultRepository.saveNote(updated)
                                        if (exitAfter) {
                                            editingVaultNote = null
                                        } else if (editingVaultNote?.id == 0L) {
                                            editingVaultNote = updated.copy(id = savedId)
                                        }
                                    }
                                },
                                onDeleteNote = { toDelete ->
                                    editingVaultNote = null
                                    if (toDelete.id > 0L) {
                                        scope.launch {
                                            vaultRepository.deleteNote(toDelete.id)
                                            val result = snackbarHostState.showSnackbar(
                                                message = "Note deleted",
                                                actionLabel = "Undo",
                                                duration = SnackbarDuration.Short
                                            )
                                            if (result == SnackbarResult.ActionPerformed) {
                                                vaultRepository.restoreNote(toDelete)
                                            }
                                        }
                                    }
                                },
                                onShareNote = {
                                    suppressNextAutoLock = true
                                    shareNote(it)
                                },
                                onExportMarkdown = { noteToExport ->
                                    suppressNextAutoLock = true
                                    pendingExportNote = noteToExport
                                    val safeName = noteToExport.title
                                        .trim()
                                        .replace(Regex("""[^a-zA-Z0-9._ -]"""), "_")
                                        .ifBlank { "note" }
                                    runCatching {
                                        exportLauncher.launch("$safeName.md")
                                    }.onFailure {
                                        suppressNextAutoLock = false
                                        pendingExportNote = null
                                        scope.launch { snackbarHostState.showSnackbar("No file picker available") }
                                    }
                                },
                                onNavigateBack = { editingVaultNote = null }
                            )
                        }
                    } else {
                        VaultScreen(
                            vaultNotes = vaultNotes,
                            mainNotes = notes,
                            snackbarHostState = snackbarHostState,
                            onCreateTextNote = {
                                editingVaultNote = Note(type = NoteType.TEXT)
                            },
                            onCreateChecklistNote = {
                                editingVaultNote = Note(
                                    type = NoteType.CHECKLIST,
                                    checklist = listOf(ChecklistItem())
                                )
                            },
                            onOpenNote = { note -> editingVaultNote = note },
                            onTogglePin = { note ->
                                scope.launch { vaultRepository.togglePin(note.id, !note.isPinned) }
                            },
                            onMoveToMain = { note ->
                                scope.launch {
                                    repository.saveNote(note.copy(id = 0L))
                                    vaultRepository.deleteNote(note.id)
                                    snackbarHostState.showSnackbar("Moved to Main")
                                }
                            },
                            onMoveFromMain = { mainNote ->
                                scope.launch {
                                    vaultRepository.saveNote(mainNote.copy(id = 0L))
                                    repository.deleteNote(mainNote.id)
                                    snackbarHostState.showSnackbar("Moved to Private")
                                }
                            },
                            onShareNote = {
                                suppressNextAutoLock = true
                                shareNote(it)
                            },
                            onDeleteNote = { note ->
                                scope.launch {
                                    vaultRepository.deleteNote(note.id)
                                    val result = snackbarHostState.showSnackbar(
                                        message = "Note deleted",
                                        actionLabel = "Undo",
                                        duration = SnackbarDuration.Short
                                    )
                                    if (result == SnackbarResult.ActionPerformed) {
                                        vaultRepository.restoreNote(note)
                                    }
                                }
                            },
                            onImportMarkdown = {
                                suppressNextAutoLock = true
                                importIntoVault = true
                                runCatching {
                                    importLauncher.launch(arrayOf("text/*", "*/*"))
                                }.onFailure {
                                    suppressNextAutoLock = false
                                    importIntoVault = false
                                    scope.launch { snackbarHostState.showSnackbar("No file picker available") }
                                }
                            },
                            onChangeTriggerCode = { newCode ->
                                runCatching {
                                    vaultTriggerManager.setTriggerCode(newCode)
                                }.onSuccess {
                                    scope.launch { snackbarHostState.showSnackbar("Secret code updated") }
                                }.onFailure { err ->
                                    scope.launch {
                                        snackbarHostState.showSnackbar(err.message ?: "Could not update code")
                                    }
                                }
                            },
                            onLockAndExit = { lockVaultSession() }
                        )
                    }
                } else {
                    val activeNote = editingNote
                    if (activeNote != null) {
                        val existingFolders = remember(notes) {
                            notes.map { it.folder.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
                        }
                        key(activeNote.id) {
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
                                    runCatching {
                                        exportLauncher.launch("$safeName.md")
                                    }.onFailure {
                                        pendingExportNote = null
                                        scope.launch { snackbarHostState.showSnackbar("No file picker available") }
                                    }
                                },
                                onNavigateBack = { editingNote = null }
                            )
                        }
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
                                importIntoVault = false
                                runCatching {
                                    importLauncher.launch(arrayOf("text/*", "*/*"))
                                }.onFailure {
                                    scope.launch { snackbarHostState.showSnackbar("No file picker available") }
                                }
                            },
                            onSearchSubmit = { query ->
                                when (vaultTriggerManager.checkTrigger(query)) {
                                    TriggerMatch.FIRST_TIME_SETUP -> {
                                        BiometricAuthHelper.authenticate(
                                            activity = this@MainActivity,
                                            onSuccess = { showInitialSetupDialog = true },
                                            onError = { msg ->
                                                scope.launch { snackbarHostState.showSnackbar(msg) }
                                            }
                                        )
                                        true
                                    }

                                    TriggerMatch.UNLOCK_VAULT -> {
                                        BiometricAuthHelper.authenticate(
                                            activity = this@MainActivity,
                                            onSuccess = {
                                                scope.launch {
                                                    runCatching {
                                                        vaultRepository.unlock()
                                                        isVaultActive = true
                                                    }.onFailure {
                                                        snackbarHostState.showSnackbar("Could not decrypt private notes")
                                                    }
                                                }
                                            },
                                            onError = { msg ->
                                                scope.launch { snackbarHostState.showSnackbar(msg) }
                                            }
                                        )
                                        true
                                    }

                                    TriggerMatch.NONE -> false
                                }
                            }
                        )
                    }
                }

                if (showInitialSetupDialog) {
                    TriggerCodeDialog(
                        isInitialSetup = true,
                        onDismiss = { showInitialSetupDialog = false },
                        onConfirm = { newCode ->
                            runCatching {
                                vaultTriggerManager.setTriggerCode(newCode)
                            }.onSuccess {
                                showInitialSetupDialog = false
                                scope.launch {
                                    runCatching {
                                        vaultRepository.unlock()
                                        isVaultActive = true
                                    }.onFailure {
                                        snackbarHostState.showSnackbar("Could not initialize private storage")
                                    }
                                }
                            }.onFailure { err ->
                                scope.launch {
                                    snackbarHostState.showSnackbar(err.message ?: "Invalid code")
                                }
                            }
                        }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        suppressNextAutoLock = false
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations && !suppressNextAutoLock) {
            lockVaultSession()
        }
    }

    private fun lockVaultSession() {
        vaultRepository.lock()
        isVaultActive = false
        editingVaultNote = null
        showInitialSetupDialog = false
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
        runCatching {
            contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) {
                    return cursor.getString(idx)
                }
            }
        }
        return uri.lastPathSegment
    }
}
