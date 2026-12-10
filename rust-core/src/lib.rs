use rusqlite::{params, Connection};
use serde::{Deserialize, Serialize};
use std::sync::Mutex;
use std::time::{SystemTime, UNIX_EPOCH};

uniffi::setup_scaffolding!();

#[derive(Debug, thiserror::Error, uniffi::Error)]
pub enum CoreError {
    #[error("Database error: {msg}")]
    Database { msg: String },
    #[error("Serialization error: {msg}")]
    Serialization { msg: String },
}

#[derive(Debug, Clone, Serialize, Deserialize, uniffi::Record)]
#[serde(rename_all = "camelCase")]
pub struct NoteRecord {
    pub id: String,
    pub title: String,
    pub content: String,
    pub pinned: bool,
    pub updated_at: i64,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Enum)]
pub enum NoteBlockKind {
    Heading,
    ChecklistUnchecked,
    ChecklistChecked,
    Bullet,
    Paragraph,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct NoteBlock {
    pub line_index: u32,
    pub kind: NoteBlockKind,
    pub text: String,
}

fn now_millis() -> i64 {
    SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .map(|d| d.as_millis() as i64)
        .unwrap_or(0)
}

#[derive(uniffi::Object)]
pub struct IslandCore {
    conn: Mutex<Connection>,
}

#[uniffi::export]
impl IslandCore {
    #[uniffi::constructor]
    pub fn new(db_path: String) -> Result<Self, CoreError> {
        let conn = if db_path == ":memory:" {
            Connection::open_in_memory()
        } else {
            Connection::open(&db_path)
        }
        .map_err(|e| CoreError::Database { msg: e.to_string() })?;

        conn.execute_batch(
            "CREATE TABLE IF NOT EXISTS notes (
                id TEXT PRIMARY KEY,
                title TEXT NOT NULL,
                content TEXT NOT NULL,
                pinned INTEGER NOT NULL DEFAULT 0,
                updated_at INTEGER NOT NULL
            );
            CREATE INDEX IF NOT EXISTS idx_notes_pin_time ON notes (pinned DESC, updated_at DESC);",
        )
        .map_err(|e| CoreError::Database { msg: e.to_string() })?;

        let count: i64 = conn
            .query_row("SELECT COUNT(*) FROM notes", [], |row| row.get(0))
            .unwrap_or(0);

        if count == 0 {
            let welcome = NoteRecord {
                id: "welcome-android".to_string(),
                title: "Catatan Cepat Dynamic Island".to_string(),
                content: "- [x] Aktifkan izin Overlay & Notification Access\n- [ ] Putar lagu di Spotify (Gratis / Premium)\n- [ ] Tap Dynamic Island untuk buka Music & Notes\n\nEngine Notes & warna album ditenagai Rust native!".to_string(),
                pinned: true,
                updated_at: now_millis(),
            };
            let _ = conn.execute(
                "INSERT INTO notes (id, title, content, pinned, updated_at) VALUES (?1, ?2, ?3, ?4, ?5)",
                params![
                    welcome.id,
                    welcome.title,
                    welcome.content,
                    if welcome.pinned { 1 } else { 0 },
                    welcome.updated_at
                ],
            );
        }

        Ok(Self {
            conn: Mutex::new(conn),
        })
    }

    pub fn list_notes(&self, query: String) -> Result<Vec<NoteRecord>, CoreError> {
        let conn = self.conn.lock().map_err(|e| CoreError::Database {
            msg: e.to_string(),
        })?;

        let trimmed = query.trim();
        let mut results = Vec::new();

        if trimmed.is_empty() {
            let mut stmt = conn
                .prepare("SELECT id, title, content, pinned, updated_at FROM notes ORDER BY pinned DESC, updated_at DESC")
                .map_err(|e| CoreError::Database { msg: e.to_string() })?;
            let rows = stmt
                .query_map([], |row| {
                    Ok(NoteRecord {
                        id: row.get(0)?,
                        title: row.get(1)?,
                        content: row.get(2)?,
                        pinned: row.get::<_, i64>(3)? != 0,
                        updated_at: row.get(4)?,
                    })
                })
                .map_err(|e| CoreError::Database { msg: e.to_string() })?;
            for r in rows.flatten() {
                results.push(r);
            }
        } else {
            let pattern = format!("%{}%", trimmed.to_lowercase());
            let mut stmt = conn
                .prepare(
                    "SELECT id, title, content, pinned, updated_at FROM notes
                     WHERE LOWER(title) LIKE ?1 OR LOWER(content) LIKE ?1
                     ORDER BY pinned DESC, updated_at DESC",
                )
                .map_err(|e| CoreError::Database { msg: e.to_string() })?;
            let rows = stmt
                .query_map(params![pattern], |row| {
                    Ok(NoteRecord {
                        id: row.get(0)?,
                        title: row.get(1)?,
                        content: row.get(2)?,
                        pinned: row.get::<_, i64>(3)? != 0,
                        updated_at: row.get(4)?,
                    })
                })
                .map_err(|e| CoreError::Database { msg: e.to_string() })?;
            for r in rows.flatten() {
                results.push(r);
            }
        }

        Ok(results)
    }

    pub fn upsert_note(
        &self,
        id: String,
        title: String,
        content: String,
        pinned: bool,
    ) -> Result<NoteRecord, CoreError> {
        let conn = self.conn.lock().map_err(|e| CoreError::Database {
            msg: e.to_string(),
        })?;
        let ts = now_millis();
        let final_id = if id.trim().is_empty() {
            format!("note-{}", ts)
        } else {
            id
        };

        conn.execute(
            "INSERT INTO notes (id, title, content, pinned, updated_at)
             VALUES (?1, ?2, ?3, ?4, ?5)
             ON CONFLICT(id) DO UPDATE SET
               title = excluded.title,
               content = excluded.content,
               pinned = excluded.pinned,
               updated_at = excluded.updated_at",
            params![final_id, title, content, if pinned { 1 } else { 0 }, ts],
        )
        .map_err(|e| CoreError::Database { msg: e.to_string() })?;

        Ok(NoteRecord {
            id: final_id,
            title,
            content,
            pinned,
            updated_at: ts,
        })
    }

    pub fn delete_note(&self, id: String) -> Result<bool, CoreError> {
        let conn = self.conn.lock().map_err(|e| CoreError::Database {
            msg: e.to_string(),
        })?;
        let affected = conn
            .execute("DELETE FROM notes WHERE id = ?1", params![id])
            .map_err(|e| CoreError::Database { msg: e.to_string() })?;
        Ok(affected > 0)
    }

    pub fn toggle_checklist_line(
        &self,
        id: String,
        line_index: u32,
    ) -> Result<Option<NoteRecord>, CoreError> {
        let conn = self.conn.lock().map_err(|e| CoreError::Database {
            msg: e.to_string(),
        })?;

        let existing: Option<NoteRecord> = conn
            .query_row(
                "SELECT id, title, content, pinned, updated_at FROM notes WHERE id = ?1",
                params![id],
                |row| {
                    Ok(NoteRecord {
                        id: row.get(0)?,
                        title: row.get(1)?,
                        content: row.get(2)?,
                        pinned: row.get::<_, i64>(3)? != 0,
                        updated_at: row.get(4)?,
                    })
                },
            )
            .ok();

        let Some(mut note) = existing else {
            return Ok(None);
        };

        let mut lines: Vec<String> = note.content.lines().map(|s| s.to_string()).collect();
        let idx = line_index as usize;
        if idx < lines.len() {
            let line = &lines[idx];
            if line.trim_start().starts_with("- [ ] ") {
                lines[idx] = line.replacen("- [ ] ", "- [x] ", 1);
            } else if line.trim_start().starts_with("- [x] ") {
                lines[idx] = line.replacen("- [x] ", "- [ ] ", 1);
            }
        }

        note.content = lines.join("\n");
        note.updated_at = now_millis();

        conn.execute(
            "UPDATE notes SET content = ?1, updated_at = ?2 WHERE id = ?3",
            params![note.content, note.updated_at, note.id],
        )
        .map_err(|e| CoreError::Database { msg: e.to_string() })?;

        Ok(Some(note))
    }

    /// Exports all notes as JSON compatible with Island Studio Windows localStorage format
    pub fn export_sync_json(&self) -> Result<String, CoreError> {
        let notes = self.list_notes(String::new())?;
        serde_json::to_string_pretty(&notes)
            .map_err(|e| CoreError::Serialization { msg: e.to_string() })
    }

    /// Imports notes from JSON using last-write-wins (updatedAt) conflict resolution
    pub fn import_sync_json(&self, json_payload: String) -> Result<u32, CoreError> {
        let incoming: Vec<NoteRecord> = serde_json::from_str(&json_payload)
            .map_err(|e| CoreError::Serialization { msg: e.to_string() })?;

        let conn = self.conn.lock().map_err(|e| CoreError::Database {
            msg: e.to_string(),
        })?;

        let mut merged: u32 = 0;
        for item in incoming {
            let current_ts: Option<i64> = conn
                .query_row(
                    "SELECT updated_at FROM notes WHERE id = ?1",
                    params![item.id],
                    |row| row.get(0),
                )
                .ok();

            if current_ts.map(|ts| item.updated_at > ts).unwrap_or(true) {
                conn.execute(
                    "INSERT INTO notes (id, title, content, pinned, updated_at)
                     VALUES (?1, ?2, ?3, ?4, ?5)
                     ON CONFLICT(id) DO UPDATE SET
                       title = excluded.title,
                       content = excluded.content,
                       pinned = excluded.pinned,
                       updated_at = excluded.updated_at",
                    params![
                        item.id,
                        item.title,
                        item.content,
                        if item.pinned { 1 } else { 0 },
                        item.updated_at
                    ],
                )
                .map_err(|e| CoreError::Database { msg: e.to_string() })?;
                merged += 1;
            }
        }

        Ok(merged)
    }
}

/// Fast Markdown-lite & checklist parser for Compose rendering
#[uniffi::export]
pub fn parse_note_blocks(content: String) -> Vec<NoteBlock> {
    content
        .lines()
        .enumerate()
        .map(|(idx, line)| {
            let trimmed = line.trim_start();
            let (kind, text) = if let Some(rest) = trimmed.strip_prefix("# ") {
                (NoteBlockKind::Heading, rest.to_string())
            } else if let Some(rest) = trimmed.strip_prefix("- [ ] ") {
                (NoteBlockKind::ChecklistUnchecked, rest.to_string())
            } else if let Some(rest) = trimmed.strip_prefix("- [x] ") {
                (NoteBlockKind::ChecklistChecked, rest.to_string())
            } else if let Some(rest) = trimmed
                .strip_prefix("• ")
                .or_else(|| trimmed.strip_prefix("- "))
            {
                (NoteBlockKind::Bullet, rest.to_string())
            } else {
                (NoteBlockKind::Paragraph, line.to_string())
            };

            NoteBlock {
                line_index: idx as u32,
                kind,
                text,
            }
        })
        .collect()
}

/// Extracts a vibrant dominant ARGB color (0xFFRRGGBB) from raw RGBA8888 album art bytes.
/// Skips near-black/near-white pixels and weights saturated colors for Apple-style ambient glow.
#[uniffi::export]
pub fn extract_dominant_color(rgba_bytes: Vec<u8>) -> u32 {
    if rgba_bytes.len() < 4 {
        return 0xFF1DB954; // Default Spotify Emerald
    }

    let mut r_sum: f64 = 0.0;
    let mut g_sum: f64 = 0.0;
    let mut b_sum: f64 = 0.0;
    let mut w_sum: f64 = 0.0;

    // Stride by 16 bytes (every 4th pixel) for sub-millisecond performance
    let mut i = 0;
    while i + 3 < rgba_bytes.len() {
        let r = rgba_bytes[i] as f64;
        let g = rgba_bytes[i + 1] as f64;
        let b = rgba_bytes[i + 2] as f64;
        let a = rgba_bytes[i + 3];
        i += 16;

        if a < 128 {
            continue;
        }

        let max_c = r.max(g).max(b);
        let min_c = r.min(g).min(b);
        let lum = (max_c + min_c) / 2.0;

        // Ignore very dark or washed-out pixels
        if lum < 28.0 || lum > 235.0 {
            continue;
        }

        let sat = if max_c > 0.0 {
            (max_c - min_c) / max_c
        } else {
            0.0
        };
        let weight = 0.15 + sat * sat * 2.5;

        r_sum += r * weight;
        g_sum += g * weight;
        b_sum += b * weight;
        w_sum += weight;
    }

    if w_sum <= 0.001 {
        return 0xFF1DB954;
    }

    let r = (r_sum / w_sum).clamp(0.0, 255.0) as u32;
    let g = (g_sum / w_sum).clamp(0.0, 255.0) as u32;
    let b = (b_sum / w_sum).clamp(0.0, 255.0) as u32;

    0xFF00_0000 | (r << 16) | (g << 8) | b
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_notes_crud_and_checklist() {
        let core = IslandCore::new(":memory:".to_string()).unwrap();
        let created = core
            .upsert_note(
                "".to_string(),
                "Test".to_string(),
                "- [ ] Item A\n- [x] Item B".to_string(),
                false,
            )
            .unwrap();
        let toggled = core
            .toggle_checklist_line(created.id.clone(), 0)
            .unwrap()
            .unwrap();
        assert!(toggled.content.starts_with("- [x] Item A"));

        let json = core.export_sync_json().unwrap();
        assert!(json.contains("Item A"));
    }

    #[test]
    fn test_dominant_color() {
        // Pure vibrant orange-red pixels
        let mut pixels = Vec::new();
        for _ in 0..64 {
            pixels.extend_from_slice(&[240, 90, 30, 255]);
        }
        let color = extract_dominant_color(pixels);
        assert_eq!(color, 0xFFF05A1E);
    }
}
