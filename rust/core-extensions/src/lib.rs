//! Sandboxed source extension runtime contract.
//! Primary runtime: `wasmi` (deterministic fuel metering, linear memory cap, zero FS/socket access).

use serde::{Deserialize, Serialize};
use thiserror::Error;

#[derive(Debug, Error)]
pub enum ExtensionError {
    #[error("extension fuel limit exceeded")]
    FuelExhausted,
    #[error("sandbox violation: {0}")]
    SandboxViolation(String),
    #[error("extension failed: {0}")]
    Runtime(String),
}

#[derive(Debug, Clone, Copy, Serialize, Deserialize, PartialEq, Eq)]
pub struct SandboxLimits {
    /// Maximum deterministic instruction fuel per invocation.
    pub max_fuel: u64,
    /// Maximum linear memory allocation in bytes (default 16 MiB).
    pub max_memory_bytes: usize,
    /// Maximum HTTP requests allowed per invocation.
    pub max_http_calls: u32,
}

impl Default for SandboxLimits {
    fn default() -> Self {
        Self {
            max_fuel: 5_000_000,
            max_memory_bytes: 16 * 1024 * 1024,
            max_http_calls: 12,
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
pub struct StreamCandidate {
    pub url: String,
    pub quality: String,
    pub is_hls: bool,
    pub referer: Option<String>,
}

/// Implemented in Phase 2 by `WasmiExtensionEngine`.
pub trait ExtensionEngine: Send + Sync {
    fn id(&self) -> &str;
    fn name(&self) -> &str;
    fn limits(&self) -> SandboxLimits;
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn default_sandbox_limits_are_bounded() {
        let limits = SandboxLimits::default();
        assert_eq!(limits.max_memory_bytes, 16 * 1024 * 1024);
        assert!(limits.max_fuel > 0);
        assert!(limits.max_http_calls <= 32);
    }
}
