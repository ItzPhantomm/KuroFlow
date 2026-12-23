//! Metadata parsers (AniList GraphQL, AniSkip REST) & DTOs executed off the UI thread.

use serde::{Deserialize, Serialize};
use serde_json::Value;
use thiserror::Error;

#[derive(Debug, Error)]
pub enum MetadataError {
    #[error("network error: {0}")]
    Network(String),
    #[error("parse error: {0}")]
    Parse(String),
}

#[derive(Debug, Clone, Copy, Serialize, Deserialize, PartialEq, Eq)]
pub enum SyncProvider {
    AniList,
    MyAnimeList,
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
pub struct SkipInterval {
    pub kind: SkipKind,
    pub start_sec: f64,
    pub end_sec: f64,
}

#[derive(Debug, Clone, Copy, Serialize, Deserialize, PartialEq, Eq)]
pub enum SkipKind {
    Opening,
    Ending,
    Recap,
}

impl SkipInterval {
    pub fn contains(&self, position_sec: f64) -> bool {
        position_sec >= self.start_sec && position_sec < self.end_sec
    }
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
#[serde(rename_all = "camelCase")]
pub struct ParsedAnime {
    pub id: i64,
    pub mal_id: Option<i64>,
    pub title: String,
    pub title_native: Option<String>,
    pub description: String,
    pub cover_url: Option<String>,
    pub banner_url: Option<String>,
    pub seed_color_argb: i64,
    pub episodes_total: Option<i32>,
    pub next_airing_episode: Option<i32>,
    pub status: String,
    pub format: String,
    pub score: Option<i32>,
    pub season_year: Option<i32>,
    pub genres: Vec<String>,
}

/// Converts a CSS `#RRGGBB` color string from AniList into an opaque ARGB integer.
pub fn parse_hex_color(hex: Option<&str>) -> i64 {
    let cleaned = hex.unwrap_or("").trim().trim_start_matches('#');
    if cleaned.len() == 6 {
        if let Ok(rgb) = u32::from_str_radix(cleaned, 16) {
            return (0xFF00_0000u32 | rgb) as i64;
        }
    }
    0xFF5B_4CE6 // KuroFlow Iris fallback
}

/// Strips lightweight HTML tags from AniList descriptions.
pub fn strip_html(raw: &str) -> String {
    let mut out = String::with_capacity(raw.len());
    let mut in_tag = false;
    for ch in raw.chars() {
        match ch {
            '<' => in_tag = true,
            '>' => in_tag = false,
            _ if !in_tag => out.push(ch),
            _ => {}
        }
    }
    out.replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#039;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("  ", " ")
        .trim()
        .to_string()
}

/// Parses an AniList GraphQL `data.Page.media` payload into compact DTOs.
pub fn parse_anilist_page(raw_json: &str) -> Result<Vec<ParsedAnime>, MetadataError> {
    let root: Value =
        serde_json::from_str(raw_json).map_err(|e| MetadataError::Parse(e.to_string()))?;
    let media = root
        .pointer("/data/Page/media")
        .and_then(Value::as_array)
        .ok_or_else(|| MetadataError::Parse("missing data.Page.media array".to_string()))?;

    let mut items = Vec::with_capacity(media.len());
    for entry in media {
        let Some(id) = entry.get("id").and_then(Value::as_i64) else {
            continue;
        };
        let title_obj = entry.get("title");
        let title = title_obj
            .and_then(|t| t.get("english").or_else(|| t.get("romaji")))
            .and_then(Value::as_str)
            .filter(|s| !s.is_empty())
            .or_else(|| title_obj.and_then(|t| t.get("romaji")).and_then(Value::as_str))
            .unwrap_or("Untitled")
            .to_string();

        let genres = entry
            .get("genres")
            .and_then(Value::as_array)
            .map(|arr| {
                arr.iter()
                    .filter_map(Value::as_str)
                    .map(ToString::to_string)
                    .collect()
            })
            .unwrap_or_default();

        items.push(ParsedAnime {
            id,
            mal_id: entry.get("idMal").and_then(Value::as_i64),
            title,
            title_native: title_obj
                .and_then(|t| t.get("native"))
                .and_then(Value::as_str)
                .map(ToString::to_string),
            description: entry
                .get("description")
                .and_then(Value::as_str)
                .map(strip_html)
                .unwrap_or_default(),
            cover_url: entry
                .pointer("/coverImage/extraLarge")
                .or_else(|| entry.pointer("/coverImage/large"))
                .and_then(Value::as_str)
                .map(ToString::to_string),
            banner_url: entry
                .get("bannerImage")
                .and_then(Value::as_str)
                .map(ToString::to_string),
            seed_color_argb: parse_hex_color(
                entry.pointer("/coverImage/color").and_then(Value::as_str),
            ),
            episodes_total: entry
                .get("episodes")
                .and_then(Value::as_i64)
                .map(|v| v as i32),
            next_airing_episode: entry
                .pointer("/nextAiringEpisode/episode")
                .and_then(Value::as_i64)
                .map(|v| v as i32),
            status: entry
                .get("status")
                .and_then(Value::as_str)
                .unwrap_or("UNKNOWN")
                .to_string(),
            format: entry
                .get("format")
                .and_then(Value::as_str)
                .unwrap_or("TV")
                .to_string(),
            score: entry
                .get("averageScore")
                .and_then(Value::as_i64)
                .map(|v| v as i32),
            season_year: entry
                .get("seasonYear")
                .and_then(Value::as_i64)
                .map(|v| v as i32),
            genres,
        });
    }
    Ok(items)
}

/// Parses an AniSkip v2 JSON payload into typed skip intervals.
pub fn parse_aniskip(raw_json: &str) -> Result<Vec<SkipInterval>, MetadataError> {
    let root: Value =
        serde_json::from_str(raw_json).map_err(|e| MetadataError::Parse(e.to_string()))?;
    let Some(results) = root.get("results").and_then(Value::as_array) else {
        return Ok(Vec::new());
    };
    let mut intervals = Vec::new();
    for entry in results {
        let kind = match entry.get("skipType").and_then(Value::as_str) {
            Some("op") | Some("mixed-op") => SkipKind::Opening,
            Some("ed") | Some("mixed-ed") => SkipKind::Ending,
            Some("recap") => SkipKind::Recap,
            _ => continue,
        };
        let start = entry
            .pointer("/interval/startTime")
            .and_then(Value::as_f64);
        let end = entry.pointer("/interval/endTime").and_then(Value::as_f64);
        if let (Some(start_sec), Some(end_sec)) = (start, end) {
            if end_sec > start_sec {
                intervals.push(SkipInterval {
                    kind,
                    start_sec,
                    end_sec,
                });
            }
        }
    }
    Ok(intervals)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn skip_interval_bounds_are_half_open() {
        let op = SkipInterval {
            kind: SkipKind::Opening,
            start_sec: 12.0,
            end_sec: 102.0,
        };
        assert!(!op.contains(11.9));
        assert!(op.contains(12.0));
        assert!(op.contains(60.0));
        assert!(!op.contains(102.0));
    }

    #[test]
    fn parses_anilist_page_and_seed_color() {
        let sample = r##"{
          "data": { "Page": { "media": [
            {
              "id": 154587,
              "idMal": 52991,
              "title": { "romaji": "Sousou no Frieren", "english": "Frieren: Beyond Journey's End", "native": "葬送のフリーレン" },
              "description": "An <i>elf</i> mage journeys.",
              "coverImage": { "extraLarge": "https://img/frieren.jpg", "color": "#88C9A1" },
              "episodes": 28,
              "status": "FINISHED",
              "format": "TV",
              "averageScore": 91,
              "seasonYear": 2023,
              "genres": ["Adventure", "Fantasy"]
            }
          ] } }
        }"##;
        let items = parse_anilist_page(sample).unwrap();
        assert_eq!(items.len(), 1);
        assert_eq!(items[0].id, 154587);
        assert_eq!(items[0].mal_id, Some(52991));
        assert_eq!(items[0].seed_color_argb, 0xFF88_C9A1);
        assert_eq!(items[0].description, "An elf mage journeys.");
    }

    #[test]
    fn parses_aniskip_intervals() {
        let sample = r#"{
          "found": true,
          "results": [
            { "skipType": "op", "interval": { "startTime": 10.5, "endTime": 100.5 } },
            { "skipType": "ed", "interval": { "startTime": 1320.0, "endTime": 1410.0 } }
          ]
        }"#;
        let intervals = parse_aniskip(sample).unwrap();
        assert_eq!(intervals.len(), 2);
        assert_eq!(intervals[0].kind, SkipKind::Opening);
        assert_eq!(intervals[1].kind, SkipKind::Ending);
    }
}
