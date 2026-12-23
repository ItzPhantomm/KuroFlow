//! JNI bridge exposing KuroFlow Rust core parsers, HLS proxy rewriter, and schema SQL.

use core_db::SCHEMA_V1_SQL;
use core_downloads::{DownloadSnapshot, DownloadState};
use core_metadata::{parse_anilist_page, parse_aniskip};
use core_proxy::ProxySession;
use jni::objects::{JClass, JString};
use jni::sys::{jint, jstring};
use jni::JNIEnv;
use serde::{Deserialize, Serialize};
use thiserror::Error;

#[derive(Debug, Error, Serialize, Deserialize)]
pub enum CoreError {
    #[error("network: {0}")]
    Network(String),
    #[error("database: {0}")]
    Database(String),
    #[error("extension: {0}")]
    Extension(String),
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
#[serde(rename_all = "camelCase")]
pub struct EngineStatus {
    pub version: String,
    pub runtime: String,
    pub sandbox: String,
    pub offline_ready: bool,
}

pub fn engine_status() -> EngineStatus {
    EngineStatus {
        version: env!("CARGO_PKG_VERSION").to_string(),
        runtime: "rust-core".to_string(),
        sandbox: "wasmi".to_string(),
        offline_ready: true,
    }
}

pub fn sample_download_snapshot() -> DownloadSnapshot {
    DownloadSnapshot {
        anime_id: 1,
        episode_number: 1,
        completed_segments: 0,
        total_segments: 1,
        state: DownloadState::Queued,
    }
}

fn to_jstring(env: &mut JNIEnv, value: &str) -> jstring {
    env.new_string(value)
        .map(JString::into_raw)
        .unwrap_or(std::ptr::null_mut())
}

#[no_mangle]
pub extern "system" fn Java_com_kuroflow_anime_core_NativeCore_nativeEngineStatus(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    let json = serde_json::to_string(&engine_status()).unwrap_or_else(|_| "{}".to_string());
    to_jstring(&mut env, &json)
}

#[no_mangle]
pub extern "system" fn Java_com_kuroflow_anime_core_NativeCore_nativeSchemaSql(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    to_jstring(&mut env, SCHEMA_V1_SQL)
}

#[no_mangle]
pub extern "system" fn Java_com_kuroflow_anime_core_NativeCore_nativeParseAniListPage(
    mut env: JNIEnv,
    _class: JClass,
    raw_json: JString,
) -> jstring {
    let input: String = match env.get_string(&raw_json) {
        Ok(s) => s.into(),
        Err(_) => return to_jstring(&mut env, "[]"),
    };
    let json = match parse_anilist_page(&input) {
        Ok(items) => serde_json::to_string(&items).unwrap_or_else(|_| "[]".to_string()),
        Err(_) => "[]".to_string(),
    };
    to_jstring(&mut env, &json)
}

#[no_mangle]
pub extern "system" fn Java_com_kuroflow_anime_core_NativeCore_nativeParseAniSkip(
    mut env: JNIEnv,
    _class: JClass,
    raw_json: JString,
) -> jstring {
    let input: String = match env.get_string(&raw_json) {
        Ok(s) => s.into(),
        Err(_) => return to_jstring(&mut env, "[]"),
    };
    let json = match parse_aniskip(&input) {
        Ok(items) => serde_json::to_string(&items).unwrap_or_else(|_| "[]".to_string()),
        Err(_) => "[]".to_string(),
    };
    to_jstring(&mut env, &json)
}

#[no_mangle]
pub extern "system" fn Java_com_kuroflow_anime_core_NativeCore_nativeRewriteHlsManifest(
    mut env: JNIEnv,
    _class: JClass,
    manifest: JString,
    base_url: JString,
    port: jint,
    token: JString,
) -> jstring {
    let (Ok(m), Ok(b), Ok(t)) = (
        env.get_string(&manifest),
        env.get_string(&base_url),
        env.get_string(&token),
    ) else {
        return to_jstring(&mut env, "");
    };
    let session = ProxySession {
        port: port.clamp(0, u16::MAX as i32) as u16,
        session_token: t.into(),
    };
    let rewritten = session.rewrite_hls_manifest(m.to_str().unwrap_or(""), b.to_str().unwrap_or(""));
    to_jstring(&mut env, &rewritten)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn engine_status_reports_wasmi_sandbox() {
        let status = engine_status();
        assert_eq!(status.sandbox, "wasmi");
        assert!(status.offline_ready);
    }
}
