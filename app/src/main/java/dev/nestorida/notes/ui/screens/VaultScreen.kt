package dev.nestorida.notes.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.nestorida.notes.data.Note
import dev.nestorida.notes.data.NoteType
import dev.nestorida.notes.ui.theme.AppBackground
import dev.nestorida.notes.ui.theme.AppOnSurface
import dev.nestorida.notes.ui.theme.AppOnSurfaceMuted
import dev.nestorida.notes.ui.theme.AppOutline
import dev.nestorida.notes.ui.theme.AppPrimary
import dev.nestorida.notes.ui.theme.AppSurface
import dev.nestorida.notes.ui.theme.AppSurfaceVariant
import dev.nestorida.notes.vault.VaultTriggerManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaultScreen(
    vaultNotes: List<Note>,
    mainNotes: List<Note>,
    snackbarHostState: SnackbarHostState,
    onCreateTextNote: () -> Unit,
    onCreateChecklistNote: () -> Unit,
    onOpenNote: (Note) -> Unit,
    onTogglePin: (Note) -> Unit,
    onMoveToMain: (Note) -> Unit,
    onMoveFromMain: (Note) -> Unit,
    onShareNote: (Note) -> Unit,
    onDeleteNote: (Note) -> Unit,
    onImportMarkdown: () -> Unit,
    onChangeTriggerCode: (String) -> Unit,
    onLockAndExit: () -> Unit
) {
    BackHandler { onLockAndExit() }

    var searchVisible by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedFolder by remember { mutableStateOf<String?>(null) }
    var selectedTag by remember { mutableStateOf<String?>(null) }
    var menuExpanded by remember { mutableStateOf(false) }
    var showMoveFromMainDialog by remember { mutableStateOf(false) }
    var showChangeCodeDialog by remember { mutableStateOf(false) }

    val folders = remember(vaultNotes) {
        vaultNotes.map { it.folder.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()
    }
    val tags = remember(vaultNotes) {
        vaultNotes.flatMap { it.tags }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()
    }

    val filteredNotes = remember(vaultNotes, searchQuery, selectedFolder, selectedTag) {
        val q = searchQuery.trim().lowercase()
        vaultNotes.filter { note ->
            val matchesFolder = selectedFolder == null || note.folder.equals(selectedFolder, ignoreCase = true)
            val matchesTag = selectedTag == null || note.tags.any { it.equals(selectedTag, ignoreCase = true) }
            val matchesQuery = q.isEmpty() ||
                note.title.lowercase().contains(q) ||
                note.content.lowercase().contains(q) ||
                note.folder.lowercase().contains(q) ||
                note.tags.any { it.lowercase().contains(q) } ||
                note.checklist.any { it.text.lowercase().contains(q) }
            matchesFolder && matchesTag && matchesQuery
        }
    }

    Scaffold(
        containerColor = AppBackground,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = AppBackground,
                    titleContentColor = AppOnSurface
                ),
                navigationIcon = {
                    IconButton(onClick = onLockAndExit) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Lock and exit",
                            tint = AppOnSurface
                        )
                    }
                },
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = AppPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Private",
                            style = MaterialTheme.typography.headlineSmall,
                            color = AppOnSurface
                        )
                    }
                },
                actions = {
                    IconButton(onClick = {
                        searchVisible = !searchVisible
                        if (!searchVisible) searchQuery = ""
                    }) {
                        Icon(
                            imageVector = if (searchVisible) Icons.Default.Close else Icons.Default.Search,
                            contentDescription = "Search",
                            tint = AppOnSurface
                        )
                    }
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "More",
                                tint = AppOnSurface
                            )
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Move note from Main") },
                                leadingIcon = {
                                    Icon(Icons.AutoMirrored.Filled.DriveFileMove, contentDescription = null)
                                },
                                onClick = {
                                    menuExpanded = false
                                    showMoveFromMainDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Import .md / .txt") },
                                leadingIcon = { Icon(Icons.Default.FileOpen, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onImportMarkdown()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Change secret code") },
                                leadingIcon = { Icon(Icons.Default.Key, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    showChangeCodeDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Lock") },
                                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onLockAndExit()
                                }
                            )
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SmallFloatingActionButton(
                    onClick = onCreateChecklistNote,
                    containerColor = AppSurfaceVariant,
                    contentColor = AppOnSurface
                ) {
                    Icon(
                        imageVector = Icons.Default.Checklist,
                        contentDescription = "New private checklist"
                    )
                }
                FloatingActionButton(
                    onClick = onCreateTextNote,
                    containerColor = AppPrimary,
                    contentColor = Color(0xFF0E1428)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "New private note"
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (searchVisible) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search private notes...") },
                    singleLine = true,
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null, tint = AppOnSurfaceMuted)
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear", tint = AppOnSurfaceMuted)
                            }
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = AppSurface,
                        unfocusedContainerColor = AppSurface,
                        focusedBorderColor = AppPrimary,
                        unfocusedBorderColor = AppOutline,
                        focusedTextColor = AppOnSurface,
                        unfocusedTextColor = AppOnSurface
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }

            if (folders.isNotEmpty() || tags.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedFolder == null && selectedTag == null,
                        onClick = {
                            selectedFolder = null
                            selectedTag = null
                        },
                        label = { Text("All") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AppPrimary.copy(alpha = 0.2f),
                            selectedLabelColor = AppPrimary
                        )
                    )
                    folders.forEach { folder ->
                        FilterChip(
                            selected = selectedFolder == folder,
                            onClick = {
                                selectedFolder = if (selectedFolder == folder) null else folder
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Folder,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(folder) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AppPrimary.copy(alpha = 0.2f),
                                selectedLabelColor = AppPrimary,
                                selectedLeadingIconColor = AppPrimary
                            )
                        )
                    }
                    tags.forEach { tag ->
                        FilterChip(
                            selected = selectedTag == tag,
                            onClick = {
                                selectedTag = if (selectedTag == tag) null else tag
                            },
                            label = { Text("#$tag") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color(0xFF7DD3FC).copy(alpha = 0.18f),
                                selectedLabelColor = Color(0xFF7DD3FC)
                            )
                        )
                    }
                }
            }

            if (filteredNotes.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = AppPrimary.copy(alpha = 0.65f),
                            modifier = Modifier.size(46.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = if (vaultNotes.isEmpty()) "No private notes yet" else "No matching notes",
                            style = MaterialTheme.typography.titleMedium,
                            color = AppOnSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (vaultNotes.isEmpty()) {
                                "Tap + to create one or move a note from Main via the menu"
                            } else {
                                "Try clearing your search or filters"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = AppOnSurfaceMuted
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 120.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredNotes, key = { it.id }) { note ->
                        VaultNoteCard(
                            note = note,
                            onClick = { onOpenNote(note) },
                            onTogglePin = { onTogglePin(note) },
                            onMoveToMain = { onMoveToMain(note) },
                            onShare = { onShareNote(note) },
                            onDelete = { onDeleteNote(note) }
                        )
                    }
                }
            }
        }
    }

    if (showMoveFromMainDialog) {
        MoveFromMainDialog(
            mainNotes = mainNotes,
            onDismiss = { showMoveFromMainDialog = false },
            onSelect = { chosen ->
                showMoveFromMainDialog = false
                onMoveFromMain(chosen)
            }
        )
    }

    if (showChangeCodeDialog) {
        TriggerCodeDialog(
            isInitialSetup = false,
            onDismiss = { showChangeCodeDialog = false },
            onConfirm = { newCode ->
                showChangeCodeDialog = false
                onChangeTriggerCode(newCode)
            }
        )
    }
}

@Composable
private fun VaultNoteCard(
    note: Note,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onMoveToMain: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val cardColor = Color(note.color.cardColorHex)
    val accentColor = Color(note.color.accentHex)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = cardColor,
        border = BorderStroke(
            width = 1.dp,
            color = if (note.isPinned) accentColor.copy(alpha = 0.55f) else AppOutline.copy(alpha = 0.65f)
        )
    ) {
        Column(modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = note.title.ifBlank { "Untitled" },
                    style = MaterialTheme.typography.titleMedium,
                    color = AppOnSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (note.isPinned) {
                    Icon(
                        imageVector = Icons.Filled.PushPin,
                        contentDescription = "Pinned",
                        tint = accentColor,
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .size(16.dp)
                    )
                }
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "More options",
                            tint = AppOnSurfaceMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(if (note.isPinned) "Unpin" else "Pin to top") },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (note.isPinned) Icons.Outlined.PushPin else Icons.Filled.PushPin,
                                    contentDescription = null
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onTogglePin()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Move to Main") },
                            leadingIcon = {
                                Icon(Icons.AutoMirrored.Filled.DriveFileMove, contentDescription = null)
                            },
                            onClick = {
                                menuExpanded = false
                                onMoveToMain()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Share") },
                            leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onShare()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete") },
                            leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            when (note.type) {
                NoteType.TEXT -> {
                    val snippet = note.content
                        .lineSequence()
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .take(4)
                        .joinToString("\n")
                    if (snippet.isNotEmpty()) {
                        Text(
                            text = snippet,
                            style = MaterialTheme.typography.bodyMedium,
                            color = AppOnSurfaceMuted,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                    }
                }

                NoteType.CHECKLIST -> {
                    val nonBlank = note.checklist.filter { it.text.isNotBlank() }
                    val doneCount = nonBlank.count { it.checked }
                    if (nonBlank.isNotEmpty()) {
                        Text(
                            text = "$doneCount/${nonBlank.size} completed",
                            style = MaterialTheme.typography.labelMedium,
                            color = accentColor
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        nonBlank.take(3).forEach { item ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(vertical = 1.dp, horizontal = 2.dp)
                            ) {
                                Icon(
                                    imageVector = if (item.checked) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                                    contentDescription = null,
                                    tint = if (item.checked) accentColor else AppOnSurfaceMuted,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = item.text,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        textDecoration = if (item.checked) TextDecoration.LineThrough else TextDecoration.None
                                    ),
                                    color = if (item.checked) AppOnSurfaceMuted.copy(alpha = 0.65f) else AppOnSurfaceMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (note.folder.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = AppSurfaceVariant.copy(alpha = 0.85f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Folder,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = note.folder,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AppOnSurface,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    note.tags.take(3).forEach { tag ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color.White.copy(alpha = 0.06f)
                        ) {
                            Text(
                                text = "#$tag",
                                style = MaterialTheme.typography.labelMedium,
                                color = AppOnSurfaceMuted,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                maxLines = 1
                            )
                        }
                    }
                }
                Text(
                    text = formatVaultTimestamp(note.updatedAt),
                    style = MaterialTheme.typography.labelMedium,
                    color = AppOnSurfaceMuted.copy(alpha = 0.75f)
                )
            }
        }
    }
}

@Composable
private fun MoveFromMainDialog(
    mainNotes: List<Note>,
    onDismiss: () -> Unit,
    onSelect: (Note) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppSurface,
        title = { Text("Move note from Main", color = AppOnSurface) },
        text = {
            if (mainNotes.isEmpty()) {
                Text(
                    text = "No notes available in Main.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppOnSurfaceMuted
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(mainNotes, key = { it.id }) { note ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = AppSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelect(note) }
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = note.title.ifBlank { "Untitled" },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = AppOnSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (note.folder.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = note.folder,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = AppPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

@Composable
fun TriggerCodeDialog(
    isInitialSetup: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var code by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var showCode by remember { mutableStateOf(false) }

    val trimmed = code.trim()
    val trimmedConfirm = confirm.trim()
    val validationError = when {
        trimmed.isEmpty() -> null
        trimmed.length < 2 -> "Use at least 2 characters"
        trimmed.equals(VaultTriggerManager.BOOTSTRAP_CODE, ignoreCase = true) ->
            "Choose a code different from ${VaultTriggerManager.BOOTSTRAP_CODE}"
        trimmedConfirm.isNotEmpty() && trimmed != trimmedConfirm -> "Codes do not match"
        else -> null
    }
    val canSave = trimmed.length >= 2 &&
        !trimmed.equals(VaultTriggerManager.BOOTSTRAP_CODE, ignoreCase = true) &&
        trimmed == trimmedConfirm

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppSurface,
        title = {
            Text(
                text = if (isInitialSetup) "Set your secret code" else "Change secret code",
                color = AppOnSurface
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Enter this code in the main search bar and press Search/Enter to unlock with your fingerprint.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppOnSurfaceMuted
                )
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it },
                    label = { Text("Secret code") },
                    singleLine = true,
                    visualTransformation = if (showCode) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showCode = !showCode }) {
                            Icon(
                                imageVector = if (showCode) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showCode) "Hide" else "Show"
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = confirm,
                    onValueChange = { confirm = it },
                    label = { Text("Confirm code") },
                    singleLine = true,
                    visualTransformation = if (showCode) VisualTransformation.None else PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (validationError != null) {
                    Text(
                        text = validationError,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = canSave,
                onClick = { onConfirm(trimmed) }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

private fun formatVaultTimestamp(millis: Long): String {
    val formatter = SimpleDateFormat("MMM d, HH:mm", Locale.ENGLISH)
    return formatter.format(Date(millis))
}
