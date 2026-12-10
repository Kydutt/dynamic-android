package com.islandstudio.android.core

import android.content.Context
import android.graphics.Bitmap
import uniffi.island_core.IslandCore
import uniffi.island_core.NoteBlockKind
import uniffi.island_core.NoteRecord
import uniffi.island_core.extractDominantColor as rustExtractDominantColor
import uniffi.island_core.parseNoteBlocks as rustParseNoteBlocks
import java.io.File
import java.nio.ByteBuffer

data class IslandNote(
    val id: String,
    val title: String,
    val content: String,
    val pinned: Boolean,
    val updatedAt: Long,
)

enum class NoteBlockType {
    HEADING,
    CHECKLIST_UNCHECKED,
    CHECKLIST_CHECKED,
    BULLET,
    PARAGRAPH,
}

data class ParsedNoteBlock(
    val lineIndex: Int,
    val type: NoteBlockType,
    val text: String,
)

/**
 * Direct UniFFI bridge to the compiled native Rust engine (`libisland_core.so`).
 */
class CoreEngineBridge(context: Context) {
    private val dbPath: String = File(context.filesDir, "island_notes.db").absolutePath
    private val rustCore: IslandCore? = runCatching { IslandCore(dbPath) }.getOrNull()

    val isRustActive: Boolean
        get() = rustCore != null

    fun listNotes(query: String = ""): List<IslandNote> {
        val core = rustCore ?: return emptyList()
        return runCatching { core.listNotes(query).map { it.toDomain() } }.getOrDefault(emptyList())
    }

    fun upsertNote(id: String, title: String, content: String, pinned: Boolean): IslandNote {
        val core = rustCore
        if (core != null) {
            return core.upsertNote(id, title, content, pinned).toDomain()
        }
        return IslandNote(id.ifBlank { "note-${System.currentTimeMillis()}" }, title, content, pinned, System.currentTimeMillis())
    }

    fun deleteNote(id: String): Boolean {
        val core = rustCore ?: return false
        return runCatching { core.deleteNote(id) }.getOrDefault(false)
    }

    fun toggleChecklistLine(id: String, lineIndex: Int): IslandNote? {
        val core = rustCore ?: return null
        return runCatching { core.toggleChecklistLine(id, lineIndex.toUInt())?.toDomain() }.getOrNull()
    }

    fun exportSyncJson(): String {
        val core = rustCore ?: return "[]"
        return runCatching { core.exportSyncJson() }.getOrDefault("[]")
    }

    fun importSyncJson(jsonPayload: String): Int {
        val core = rustCore ?: return 0
        return runCatching { core.importSyncJson(jsonPayload).toInt() }.getOrDefault(0)
    }

    fun parseNoteBlocks(content: String): List<ParsedNoteBlock> {
        return runCatching {
            rustParseNoteBlocks(content).map { b ->
                val mappedType = when (b.kind) {
                    NoteBlockKind.HEADING -> NoteBlockType.HEADING
                    NoteBlockKind.CHECKLIST_UNCHECKED -> NoteBlockType.CHECKLIST_UNCHECKED
                    NoteBlockKind.CHECKLIST_CHECKED -> NoteBlockType.CHECKLIST_CHECKED
                    NoteBlockKind.BULLET -> NoteBlockType.BULLET
                    NoteBlockKind.PARAGRAPH -> NoteBlockType.PARAGRAPH
                }
                ParsedNoteBlock(b.lineIndex.toInt(), mappedType, b.text)
            }
        }.getOrElse {
            content.lines().mapIndexed { idx, line -> ParsedNoteBlock(idx, NoteBlockType.PARAGRAPH, line) }
        }
    }

    fun extractDominantColor(bitmap: Bitmap?): Int {
        if (bitmap == null) return 0xFF1DB954.toInt()
        val scaled = Bitmap.createScaledBitmap(bitmap, 48, 48, true)
        val rgba = ByteBuffer.allocate(scaled.byteCount)
        scaled.copyPixelsToBuffer(rgba)
        return runCatching { rustExtractDominantColor(rgba.array()).toInt() }.getOrDefault(0xFF1DB954.toInt())
    }

    private fun NoteRecord.toDomain(): IslandNote = IslandNote(
        id = id,
        title = title,
        content = content,
        pinned = pinned,
        updatedAt = updatedAt,
    )
}
