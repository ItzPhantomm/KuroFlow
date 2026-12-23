//! Localhost loopback HLS proxy (`127.0.0.1:0` + per-session bearer token)
//! and `.m3u8` playlist rewriter for header injection / AES-128 key proxying.

use serde::{Deserialize, Serialize};
use thiserror::Error;

#[derive(Debug, Error)]
pub enum ProxyError {
    #[error("unauthorized proxy request")]
    Unauthorized,
    #[error("upstream failure: {0}")]
    Upstream(String),
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
pub struct ProxySession {
    pub port: u16,
    pub session_token: String,
}

impl ProxySession {
    pub fn stream_url(&self, stream_id: &str) -> String {
        format!(
            "http://127.0.0.1:{}/{}/stream/{stream_id}/index.m3u8",
            self.port, self.session_token
        )
    }

    pub fn is_authorized(&self, candidate_token: &str) -> bool {
        !self.session_token.is_empty() && self.session_token == candidate_token
    }

    /// Rewrites segment and `#EXT-X-KEY` URIs in an HLS playlist through the loopback proxy.
    pub fn rewrite_hls_manifest(&self, manifest: &str, base_url: &str) -> String {
        let base_prefix = base_url
            .rsplit_once('/')
            .map(|(dir, _)| dir)
            .unwrap_or(base_url);
        let proxy_prefix = format!("http://127.0.0.1:{}/{}/fetch?url=", self.port, self.session_token);

        manifest
            .lines()
            .map(|line| {
                let trimmed = line.trim();
                if trimmed.is_empty() {
                    return line.to_string();
                }
                if trimmed.starts_with("#EXT-X-KEY:") {
                    if let Some(uri_start) = trimmed.find("URI=\"") {
                        let rest = &trimmed[uri_start + 5..];
                        if let Some(uri_end) = rest.find('"') {
                            let raw_uri = &rest[..uri_end];
                            let abs = resolve_uri(base_prefix, raw_uri);
                            let rewritten = format!(
                                "{}{proxy_prefix}{}{}",
                                &trimmed[..uri_start + 5],
                                percent_encode(&abs),
                                &rest[uri_end..]
                            );
                            return rewritten;
                        }
                    }
                    return line.to_string();
                }
                if trimmed.starts_with('#') {
                    return line.to_string();
                }
                let abs = resolve_uri(base_prefix, trimmed);
                format!("{proxy_prefix}{}", percent_encode(&abs))
            })
            .collect::<Vec<_>>()
            .join("\n")
    }
}

fn resolve_uri(base_dir: &str, uri: &str) -> String {
    if uri.starts_with("http://") || uri.starts_with("https://") {
        uri.to_string()
    } else {
        format!(
            "{}/{}",
            base_dir.trim_end_matches('/'),
            uri.trim_start_matches('/')
        )
    }
}

fn percent_encode(input: &str) -> String {
    let mut out = String::with_capacity(input.len() + 16);
    for b in input.bytes() {
        match b {
            b'A'..=b'Z' | b'a'..=b'z' | b'0'..=b'9' | b'-' | b'_' | b'.' | b'~' => {
                out.push(b as char)
            }
            _ => out.push_str(&format!("%{b:02X}")),
        }
    }
    out
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn proxy_url_is_loopback_and_token_scoped() {
        let session = ProxySession {
            port: 49152,
            session_token: "deadbeef".to_string(),
        };
        assert_eq!(
            session.stream_url("ep1"),
            "http://127.0.0.1:49152/deadbeef/stream/ep1/index.m3u8"
        );
        assert!(session.is_authorized("deadbeef"));
        assert!(!session.is_authorized("wrong"));
    }

    #[test]
    fn rewrites_segments_and_aes_key_uri() {
        let session = ProxySession {
            port: 50000,
            session_token: "tok".to_string(),
        };
        let manifest = "#EXTM3U\n#EXT-X-KEY:METHOD=AES-128,URI=\"key.bin\"\n#EXTINF:6.0,\nseg0.ts\n";
        let out = session.rewrite_hls_manifest(manifest, "https://cdn.example/video/index.m3u8");
        assert!(out.contains("http://127.0.0.1:50000/tok/fetch?url=https%3A%2F%2Fcdn.example%2Fvideo%2Fkey.bin"));
        assert!(out.contains("http://127.0.0.1:50000/tok/fetch?url=https%3A%2F%2Fcdn.example%2Fvideo%2Fseg0.ts"));
    }
}
