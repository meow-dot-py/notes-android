package dev.nestorida.notes.data

import java.util.UUID

enum class NoteType(val dbValue: String) {
    TEXT("TEXT"),
    CHECKLIST("CHECKLIST");

    companion object {
        fun fromDb(value: String?): NoteType =
            entries.firstOrNull { it.dbValue == value } ?: TEXT
    }
}

data class ChecklistItem(
    val id: String = UUID.randomUUID().toString(),
    val text: String = "",
    val checked: Boolean = false
)

enum class NoteColor(
    val key: String,
    val label: String,
    val cardColorHex: Long,
    val accentHex: Long
) {
    DEFAULT("default", "Default", 0xFF181B22, 0xFF8EA4FF),
    SLATE("slate", "Slate", 0xFF1E2430, 0xFF94A3B8),
    INDIGO("indigo", "Indigo", 0xFF1B2036, 0xFF818CF8),
    TEAL("teal", "Teal", 0xFF16282B, 0xFF2DD4BF),
    EMERALD("emerald", "Emerald", 0xFF172720, 0xFF34D399),
    AMBER("amber", "Amber", 0xFF282217, 0xFFFBBF24),
    ROSE("rose", "Rose", 0xFF2A1A20, 0xFFFB7185),
    VIOLET("violet", "Violet", 0xFF231B31, 0xFFA78BFA);

    companion object {
        fun fromKey(key: String?): NoteColor =
            entries.firstOrNull { it.key == key } ?: DEFAULT
    }
}

data class Note(
    val id: Long = 0L,
    val title: String = "",
    val content: String = "",
    val type: NoteType = NoteType.TEXT,
    val checklist: List<ChecklistItem> = emptyList(),
    val folder: String = "",
    val tags: List<String> = emptyList(),
    val color: NoteColor = NoteColor.DEFAULT,
    val isPinned: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun isEffectivelyEmpty(): Boolean {
        val hasTitle = title.isNotBlank()
        val hasBody = when (type) {
            NoteType.TEXT -> content.isNotBlank()
            NoteType.CHECKLIST -> checklist.any { it.text.isNotBlank() }
        }
        return !hasTitle && !hasBody
    }

    fun toExportMarkdown(): String = buildString {
        if (title.isNotBlank()) {
            append("# ").append(title.trim()).append("\n\n")
        }
        if (folder.isNotBlank() || tags.isNotEmpty()) {
            if (folder.isNotBlank()) {
                append("Folder: `").append(folder.trim()).append("`")
                if (tags.isNotEmpty()) append(" · ")
            }
            if (tags.isNotEmpty()) {
                append(tags.joinToString(" ") { "#${it.trim()}" })
            }
            append("\n\n")
        }
        when (type) {
            NoteType.TEXT -> append(content.trimEnd())
            NoteType.CHECKLIST -> {
                checklist.filter { it.text.isNotBlank() }.forEach { item ->
                    val box = if (item.checked) "[x]" else "[ ]"
                    append("- ").append(box).append(" ").append(item.text.trim()).append("\n")
                }
            }
        }
    }.trimEnd() + "\n"

    fun checklistToMarkdownPreview(): String = buildString {
        if (title.isNotBlank()) {
            append("# ").append(title.trim()).append("\n\n")
        }
        checklist.filter { it.text.isNotBlank() }.forEach { item ->
            val box = if (item.checked) "[x]" else "[ ]"
            append("- ").append(box).append(" ").append(item.text.trim()).append("\n")
        }
    }
}

fun parseImportedMarkdown(fileName: String, rawText: String): Note {
    val lines = rawText.replace("\r\n", "\n").lines()
    var title = fileName.substringBeforeLast('.').ifBlank { "Imported Note" }
    var bodyLines = lines

    val firstNonBlankIdx = lines.indexOfFirst { it.isNotBlank() }
    if (firstNonBlankIdx >= 0) {
        val firstLine = lines[firstNonBlankIdx].trim()
        if (firstLine.startsWith("# ")) {
            title = firstLine.removePrefix("# ").trim().ifBlank { title }
            bodyLines = lines.drop(firstNonBlankIdx + 1)
                .dropWhile { it.isBlank() }
        }
    }

    val nonEmptyBody = bodyLines.filter { it.isNotBlank() }
    val checklistRegex = Regex("""^\s*[-*]\s+\[([ xX])]\s+(.*)$""")
    val looksLikeChecklist = nonEmptyBody.isNotEmpty() &&
        nonEmptyBody.all { checklistRegex.matches(it) }

    val now = System.currentTimeMillis()
    return if (looksLikeChecklist) {
        val items = nonEmptyBody.mapNotNull { line ->
            checklistRegex.matchEntire(line)?.let { match ->
                val checked = match.groupValues[1].equals("x", ignoreCase = true)
                val text = match.groupValues[2].trim()
                ChecklistItem(text = text, checked = checked)
            }
        }
        Note(
            title = title,
            type = NoteType.CHECKLIST,
            checklist = items,
            createdAt = now,
            updatedAt = now
        )
    } else {
        Note(
            title = title,
            content = bodyLines.joinToString("\n").trimEnd(),
            type = NoteType.TEXT,
            createdAt = now,
            updatedAt = now
        )
    }
}
