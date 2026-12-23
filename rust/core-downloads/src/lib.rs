//! Resumable HLS/MP4 download queue with 4 Hz throttled progress emissions.

use serde::{Deserialize, Serialize};
use thiserror::Error;

pub const PROGRESS_THROTTLE_MS: u64 = 250;

#[derive(Debug, Error)]
pub enum DownloadError {
    #[error("insufficient storage: need {required_bytes} bytes")]
    InsufficientStorage { required_bytes: u64 },
    #[error("download failed: {0}")]
    Failed(String),
}

#[derive(Debug, Clone, Copy, Serialize, Deserialize, PartialEq, Eq)]
pub enum DownloadState {
    Queued,
    Downloading,
    Paused,
    Completed,
    Failed,
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
pub struct DownloadSnapshot {
    pub anime_id: i64,
    pub episode_number: i32,
    pub completed_segments: u32,
    pub total_segments: u32,
    pub state: DownloadState,
}

impl DownloadSnapshot {
    pub fn progress_fraction(&self) -> f32 {
        if self.total_segments == 0 {
            0.0
        } else {
            (self.completed_segments as f32 / self.total_segments as f32).clamp(0.0, 1.0)
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn progress_fraction_is_clamped_and_safe_at_zero() {
        let empty = DownloadSnapshot {
            anime_id: 1,
            episode_number: 1,
            completed_segments: 0,
            total_segments: 0,
            state: DownloadState::Queued,
        };
        assert_eq!(empty.progress_fraction(), 0.0);

        let half = DownloadSnapshot {
            completed_segments: 5,
            total_segments: 10,
            ..empty
        };
        assert_eq!(half.progress_fraction(), 0.5);
    }
}
