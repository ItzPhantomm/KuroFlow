//! Offline-first SQLite WAL + FTS5 schema definitions for KuroFlow.
//! Phase 1 wires `rusqlite` (bundled) + migrations over these canonical SQL statements.

use serde::{Deserialize, Serialize};
use thiserror::Error;

#[derive(Debug, Error)]
pub enum DbError {
    #[error("database error: {0}")]
    Storage(String),
    #[error("record not found: {0}")]
    NotFound(String),
}

pub const SCHEMA_V1_SQL: &str = r#"
PRAGMA journal_mode = WAL;
PRAGMA synchronous = NORMAL;
PRAGMA foreign_keys = ON;

CREATE TABLE IF NOT EXISTS anime (
    id              INTEGER PRIMARY KEY,
    mal_id          INTEGER,
    tmdb_id         INTEGER,
    title_romaji    TEXT NOT NULL,
    title_english   TEXT,
    title_native    TEXT,
    cover_url       TEXT,
    banner_url      TEXT,
    seed_color_argb INTEGER,
    episodes_total  INTEGER,
    status          TEXT NOT NULL,
    updated_at      INTEGER NOT NULL
);

CREATE VIRTUAL TABLE IF NOT EXISTS anime_fts USING fts5(
    title_romaji,
    title_english,
    title_native,
    content='anime',
    content_rowid='id'
);

CREATE TABLE IF NOT EXISTS watch_history (
    anime_id        INTEGER NOT NULL,
    episode_number  INTEGER NOT NULL,
    position_ms     INTEGER NOT NULL,
    duration_ms     INTEGER NOT NULL,
    watched_at      INTEGER NOT NULL,
    PRIMARY KEY (anime_id, episode_number),
    FOREIGN KEY (anime_id) REFERENCES anime(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS sync_outbox (
    id              INTEGER PRIMARY KEY AUTOINCREMENT,
    provider        TEXT NOT NULL,
    anime_id        INTEGER NOT NULL,
    payload_json    TEXT NOT NULL,
    created_at      INTEGER NOT NULL
);
"#;

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
pub struct AnimeSummary {
    pub id: i64,
    pub title: String,
    pub cover_url: Option<String>,
    pub seed_color_argb: Option<i64>,
    pub episodes_total: Option<i32>,
    pub status: String,
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn schema_enables_wal_and_fts5() {
        assert!(SCHEMA_V1_SQL.contains("journal_mode = WAL"));
        assert!(SCHEMA_V1_SQL.contains("USING fts5"));
        assert!(SCHEMA_V1_SQL.contains("sync_outbox"));
    }
}
