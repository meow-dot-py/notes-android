package dev.nestorida.notes.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.nestorida.notes.data.ChecklistItem
import dev.nestorida.notes.data.Note
import dev.nestorida.notes.data.NoteColor
import dev.nestorida.notes.data.NoteType
import dev.nestorida.notes.ui.components.MarkdownPreview
import dev.nestorida.notes.ui.theme.AppBackground
import dev.nestorida.notes.ui.theme.AppOnSurface
import dev.nestorida.notes.ui.theme.AppOnSurfaceMuted
import dev.nestorida.notes.ui.theme.AppOutline
import dev.nestorida.notes.ui.theme.AppPrimary
import dev.nestorida.notes.ui.theme.AppSurface
import dev.nestorida.notes.ui.theme.AppSurfaceVariant
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteEditorScreen(
    initialNote: Note,
    existingFolders: List<String>,
    onSaveNote: (Note, Boolean) -> Unit,
    onDeleteNote: (Note) -> Unit,
    onShareNote: (Note) -> Unit,
    onExportMarkdown: (Note) -> Unit,
    onNavigateBack: () -> Unit
) {
    var noteId by remember { mutableStateOf(initialNote.id) }
    var title by remember { mutableStateOf(initialNote.title) }
    var bodyField by remember {
        mutableStateOf(
            TextFieldValue(
                text = initialNote.content,
                selection = TextRange(initialNote.content.length)
            )
        )
    }
    var noteType by remember { mutableStateOf(initialNote.type) }
    val checklistItems = remember {
        mutableStateListOf<ChecklistItem>().apply {
            if (initialNote.checklist.isNotEmpty()) {
                addAll(initialNote.checklist)
            } else if (initialNote.type == NoteType.CHECKLIST) {
                add(ChecklistItem())
            }
        }
    }
    var folder by remember { mutableStateOf(initialNote.folder) }
    val tags = remember { mutableStateListOf<String>().apply { addAll(initialNote.tags) } }
    var noteColor by remember { mutableStateOf(initialNote.color) }
    var isPinned by remember { mutableStateOf(initialNote.isPinned) }
    var isPreview by remember { mutableStateOf(false) }

    var menuExpanded by remember { mutableStateOf(false) }
    var showFolderDialog by remember { mutableStateOf(false) }
    var showTagDialog by remember { mutableStateOf(false) }
    var showColorDialog by remember { mutableStateOf(false) }

    fun buildCurrentNote(): Note = Note(
        id = noteId,
        title = title,
        content = bodyField.text,
        type = noteType,
        checklist = checklistItems.toList(),
        folder = folder.trim(),
        tags = tags.toList(),
        color = noteColor,
        isPinned = isPinned,
        createdAt = initialNote.createdAt,
        updatedAt = System.currentTimeMillis()
    )

    fun saveAndExit() {
        val current = buildCurrentNote()
        if (!current.isEffectivelyEmpty() || noteId > 0L) {
            onSaveNote(current, true)
        } else {
            onNavigateBack()
        }
    }

    BackHandler {
        saveAndExit()
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                val current = buildCurrentNote()
                if (!current.isEffectivelyEmpty() || noteId > 0L) {
                    onSaveNote(current, false)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val accentColor = Color(noteColor.accentHex)

    Scaffold(
        containerColor = AppBackground,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = AppBackground,
                    titleContentColor = AppOnSurface
                ),
                navigationIcon = {
                    IconButton(onClick = { saveAndExit() }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = AppOnSurface
                        )
                    }
                },
                title = {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = AppSurfaceVariant,
                        modifier = Modifier.clickable { isPreview = !isPreview }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (isPreview) Icons.Default.Edit else Icons.Default.Visibility,
                                contentDescription = null,
                                tint = AppPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (isPreview) "Edit" else "Preview",
                                style = MaterialTheme.typography.labelMedium,
                                color = AppOnSurface
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { isPinned = !isPinned }) {
                        Icon(
                            imageVector = if (isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                            contentDescription = if (isPinned) "Unpin" else "Pin",
                            tint = if (isPinned) accentColor else AppOnSurfaceMuted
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
                                text = { Text("Share") },
                                leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onShareNote(buildCurrentNote())
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Export .md") },
                                leadingIcon = { Icon(Icons.Default.Download, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onExportMarkdown(buildCurrentNote())
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (noteType == NoteType.TEXT) "Switch to Checklist" else "Switch to Markdown"
                                    )
                                },
                                leadingIcon = { Icon(Icons.Default.SwapHoriz, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    if (noteType == NoteType.TEXT) {
                                        val converted = bodyField.text
                                            .lines()
                                            .map { it.trim() }
                                            .filter { it.isNotEmpty() }
                                            .map { line ->
                                                val checked = line.startsWith("- [x]", ignoreCase = true) ||
                                                    line.startsWith("* [x]", ignoreCase = true)
                                                val clean = line
                                                    .removePrefix("- [x]")
                                                    .removePrefix("- [X]")
                                                    .removePrefix("- [ ]")
                                                    .removePrefix("* [x]")
                                                    .removePrefix("* [X]")
                                                    .removePrefix("* [ ]")
                                                    .removePrefix("- ")
                                                    .trim()
                                                ChecklistItem(text = clean, checked = checked)
                                            }
                                        checklistItems.clear()
                                        checklistItems.addAll(converted.ifEmpty { listOf(ChecklistItem()) })
                                        noteType = NoteType.CHECKLIST
                                        isPreview = false
                                    } else {
                                        val md = checklistItems
                                            .filter { it.text.isNotBlank() }
                                            .joinToString("\n") { item ->
                                                val box = if (item.checked) "[x]" else "[ ]"
                                                "- $box ${item.text}"
                                            }
                                        bodyField = TextFieldValue(md, TextRange(md.length))
                                        noteType = NoteType.TEXT
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Delete") },
                                leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onDeleteNote(buildCurrentNote())
                                }
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (!isPreview && noteType == NoteType.TEXT) {
                MarkdownToolbar(
                    onInsert = { prefix, suffix, blockPrefix ->
                        bodyField = applyMarkdownAction(bodyField, prefix, suffix, blockPrefix)
                    }
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Metadata strip (Folder, Color, Tags)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = AppSurface,
                    border = BorderStroke(1.dp, AppOutline.copy(alpha = 0.7f)),
                    modifier = Modifier.clickable { showFolderDialog = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Folder,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = folder.ifBlank { "Folder" },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (folder.isBlank()) AppOnSurfaceMuted else AppOnSurface
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = AppSurface,
                    border = BorderStroke(1.dp, AppOutline.copy(alpha = 0.7f)),
                    modifier = Modifier.clickable { showColorDialog = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(13.dp)
                                .clip(CircleShape)
                                .background(accentColor)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Default.Palette,
                            contentDescription = "Color",
                            tint = AppOnSurfaceMuted,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                tags.forEach { tag ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = AppSurfaceVariant,
                        modifier = Modifier.clickable { tags.remove(tag) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "#$tag",
                                style = MaterialTheme.typography.labelMedium,
                                color = AppOnSurface
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Remove tag",
                                tint = AppOnSurfaceMuted,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = AppSurface,
                    border = BorderStroke(1.dp, AppOutline.copy(alpha = 0.7f)),
                    modifier = Modifier.clickable { showTagDialog = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            tint = AppPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Tag",
                            style = MaterialTheme.typography.labelMedium,
                            color = AppPrimary
                        )
                    }
                }
            }

            Text(
                text = "Updated ${formatFullTimestamp(initialNote.updatedAt)}",
                style = MaterialTheme.typography.labelMedium,
                color = AppOnSurfaceMuted.copy(alpha = 0.65f),
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp)
            )

            HorizontalDivider(color = AppOutline.copy(alpha = 0.4f))

            if (isPreview) {
                val previewMarkdown = when (noteType) {
                    NoteType.TEXT -> buildString {
                        if (title.isNotBlank()) append("# ").append(title.trim()).append("\n\n")
                        append(bodyField.text)
                    }
                    NoteType.CHECKLIST -> buildCurrentNote().checklistToMarkdownPreview()
                }
                MarkdownPreview(
                    markdown = previewMarkdown,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 18.dp)
                ) {
                    Spacer(modifier = Modifier.height(12.dp))
                    BasicTextField(
                        value = title,
                        onValueChange = { title = it },
                        textStyle = TextStyle(
                            color = AppOnSurface,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        cursorBrush = SolidColor(AppPrimary),
                        modifier = Modifier.fillMaxWidth(),
                        decorationBox = { innerTextField ->
                            Box {
                                if (title.isEmpty()) {
                                    Text(
                                        text = "Title",
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = AppOnSurfaceMuted.copy(alpha = 0.5f)
                                    )
                                }
                                innerTextField()
                            }
                        }
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    when (noteType) {
                        NoteType.TEXT -> {
                            BasicTextField(
                                value = bodyField,
                                onValueChange = { bodyField = it },
                                textStyle = TextStyle(
                                    color = AppOnSurface,
                                    fontSize = 15.5.sp,
                                    lineHeight = 24.sp,
                                    fontFamily = FontFamily.SansSerif
                                ),
                                cursorBrush = SolidColor(AppPrimary),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(bottom = 24.dp),
                                decorationBox = { innerTextField ->
                                    Box {
                                        if (bodyField.text.isEmpty()) {
                                            Text(
                                                text = "Write in Markdown or LaTeX (\$E = mc^2\$, \$\$...\$\$)...",
                                                fontSize = 15.5.sp,
                                                lineHeight = 24.sp,
                                                color = AppOnSurfaceMuted.copy(alpha = 0.45f)
                                            )
                                        }
                                        innerTextField()
                                    }
                                }
                            )
                        }

                        NoteType.CHECKLIST -> {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .imePadding(),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                itemsIndexed(checklistItems, key = { _, item -> item.id }) { index, item ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = item.checked,
                                            onCheckedChange = { checked ->
                                                checklistItems[index] = item.copy(checked = checked)
                                            },
                                            colors = CheckboxDefaults.colors(
                                                checkedColor = accentColor,
                                                uncheckedColor = AppOnSurfaceMuted
                                            )
                                        )
                                        BasicTextField(
                                            value = item.text,
                                            onValueChange = { updatedText ->
                                                checklistItems[index] = item.copy(text = updatedText)
                                            },
                                            textStyle = TextStyle(
                                                color = if (item.checked) AppOnSurfaceMuted else AppOnSurface,
                                                fontSize = 16.sp,
                                                textDecoration = if (item.checked) TextDecoration.LineThrough else TextDecoration.None
                                            ),
                                            cursorBrush = SolidColor(AppPrimary),
                                            modifier = Modifier.weight(1f),
                                            decorationBox = { innerTextField ->
                                                Box {
                                                    if (item.text.isEmpty()) {
                                                        Text(
                                                            text = "List item",
                                                            fontSize = 16.sp,
                                                            color = AppOnSurfaceMuted.copy(alpha = 0.45f)
                                                        )
                                                    }
                                                    innerTextField()
                                                }
                                            }
                                        )
                                        IconButton(
                                            onClick = {
                                                checklistItems.removeAt(index)
                                                if (checklistItems.isEmpty()) {
                                                    checklistItems.add(ChecklistItem())
                                                }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Remove item",
                                                tint = AppOnSurfaceMuted.copy(alpha = 0.7f),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }

                                item {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { checklistItems.add(ChecklistItem()) }
                                            .padding(horizontal = 12.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = null,
                                            tint = AppPrimary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = "Add item",
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = AppPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFolderDialog) {
        FolderPickerDialog(
            currentFolder = folder,
            existingFolders = existingFolders,
            onDismiss = { showFolderDialog = false },
            onSelect = { chosen ->
                folder = chosen.trim()
                showFolderDialog = false
            }
        )
    }

    if (showTagDialog) {
        AddTagDialog(
            onDismiss = { showTagDialog = false },
            onAdd = { newTag ->
                val clean = newTag.trim().removePrefix("#")
                if (clean.isNotEmpty() && tags.none { it.equals(clean, ignoreCase = true) }) {
                    tags.add(clean)
                }
                showTagDialog = false
            }
        )
    }

    if (showColorDialog) {
        ColorPickerDialog(
            selected = noteColor,
            onDismiss = { showColorDialog = false },
            onSelect = { picked ->
                noteColor = picked
                showColorDialog = false
            }
        )
    }
}

@Composable
private fun MarkdownToolbar(
    onInsert: (prefix: String, suffix: String, blockPrefix: Boolean) -> Unit
) {
    val actions = listOf(
        Triple("B", "**", "**") to false,
        Triple("I", "*", "*") to false,
        Triple("H1", "# ", "") to true,
        Triple("H2", "## ", "") to true,
        Triple("Code", "`", "`") to false,
        Triple("Block", "\n```\n", "\n```\n") to false,
        Triple("List", "- ", "") to true,
        Triple("Check", "- [ ] ", "") to true,
        Triple("\$x\$", "\$", "\$") to false,
        Triple("\$\$", "\n\$\$\n", "\n\$\$\n") to false,
        Triple("Quote", "> ", "") to true
    )

    Surface(
        color = AppSurface,
        border = BorderStroke(1.dp, AppOutline.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            actions.forEach { (triple, isLinePrefix) ->
                val (label, prefix, suffix) = triple
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = AppSurfaceVariant,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onInsert(prefix, suffix, isLinePrefix) }
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = AppOnSurface,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                    )
                }
            }
        }
    }
}

private fun applyMarkdownAction(
    current: TextFieldValue,
    prefix: String,
    suffix: String,
    linePrefix: Boolean
): TextFieldValue {
    val text = current.text
    val start = current.selection.min.coerceIn(0, text.length)
    val end = current.selection.max.coerceIn(0, text.length)

    if (linePrefix) {
        val lineStart = text.lastIndexOf('\n', (start - 1).coerceAtLeast(0))
            .let { if (it == -1 || start == 0) 0 else it + 1 }
        val newText = text.substring(0, lineStart) + prefix + text.substring(lineStart)
        val cursor = start + prefix.length
        return TextFieldValue(newText, TextRange(cursor))
    }

    val selected = text.substring(start, end)
    val inserted = "$prefix$selected$suffix"
    val newText = text.substring(0, start) + inserted + text.substring(end)
    val cursor = if (selected.isEmpty()) {
        start + prefix.length
    } else {
        start + inserted.length
    }
    return TextFieldValue(newText, TextRange(cursor))
}

@Composable
private fun FolderPickerDialog(
    currentFolder: String,
    existingFolders: List<String>,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit
) {
    var input by remember { mutableStateOf(currentFolder) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppSurface,
        title = { Text("Folder", color = AppOnSurface) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text("Folder name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (existingFolders.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        existingFolders.forEach { existing ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = AppSurfaceVariant,
                                modifier = Modifier.clickable { onSelect(existing) }
                            ) {
                                Text(
                                    text = existing,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AppOnSurface,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSelect(input) }) {
                Text("Save")
            }
        },
        dismissButton = {
            Row {
                if (currentFolder.isNotBlank()) {
                    TextButton(onClick = { onSelect("") }) {
                        Text("Clear")
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        }
    )
}

@Composable
private fun AddTagDialog(
    onDismiss: () -> Unit,
    onAdd: (String) -> Unit
) {
    var tagInput by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppSurface,
        title = { Text("Add tag", color = AppOnSurface) },
        text = {
            OutlinedTextField(
                value = tagInput,
                onValueChange = { tagInput = it },
                label = { Text("Tag name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { onAdd(tagInput) }) {
                Text("Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun ColorPickerDialog(
    selected: NoteColor,
    onDismiss: () -> Unit,
    onSelect: (NoteColor) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppSurface,
        title = { Text("Note color", color = AppOnSurface) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NoteColor.entries.chunked(4).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        row.forEach { colorOption ->
                            val isSelected = colorOption == selected
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onSelect(colorOption) }
                                    .padding(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(Color(colorOption.cardColorHex))
                                        .border(
                                            width = if (isSelected) 2.5.dp else 1.5.dp,
                                            color = Color(colorOption.accentHex),
                                            shape = CircleShape
                                        )
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = colorOption.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isSelected) AppOnSurface else AppOnSurfaceMuted
                                )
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

private fun formatFullTimestamp(millis: Long): String {
    val formatter = SimpleDateFormat("MMM d, yyyy · HH:mm", Locale.ENGLISH)
    return formatter.format(Date(millis))
}
