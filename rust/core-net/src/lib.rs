//! Shared HTTP & rate-limiting configuration for KuroFlow.
//! Phase 1 adds the pooled `reqwest` (rustls-tls, HTTP/2) client.

use serde::{Deserialize, Serialize};
use thiserror::Error;

#[derive(Debug, Error)]
pub enum NetError {
    #[error("request failed for {url}: {reason}")]
    RequestFailed { url: String, reason: String },
    #[error("rate limited by host: {host}")]
    RateLimited { host: String },
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
pub struct RequestHeaders {
    pub user_agent: String,
    pub referer: Option<String>,
    pub origin: Option<String>,
}

impl Default for RequestHeaders {
    fn default() -> Self {
        Self {
            user_agent: "KuroFlow/0.1 (Android; Complexity Ecosystem)".to_string(),
            referer: None,
            origin: None,
        }
    }
}
