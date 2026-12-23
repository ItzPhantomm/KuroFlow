package com.kuroflow.anime.core

import org.json.JSONObject

/**
 * JNI bridge to KuroFlow's Rust core (`libcore_ffi.so`).
 * All heavy GraphQL/JSON parsing and HLS manifest rewriting executes off the UI thread in Rust.
 */
object NativeCore {
    val isLoaded: Boolean = try {
        System.loadLibrary("core_ffi")
        true
    } catch (_: Throwable) {
        false
    }

    @JvmStatic
    private external fun nativeEngineStatus(): String

    @JvmStatic
    private external fun nativeSchemaSql(): String

    @JvmStatic
    private external fun nativeParseAniListPage(rawJson: String): String

    @JvmStatic
    private external fun nativeParseAniSkip(rawJson: String): String

    @JvmStatic
    private external fun nativeRewriteHlsManifest(
        manifest: String,
        baseUrl: String,
        port: Int,
        token: String,
    ): String

    fun engineStatusJson(): JSONObject {
        if (!isLoaded) {
            return JSONObject()
                .put("version", "0.1.0")
                .put("runtime", "jvm-fallback")
                .put("sandbox", "wasmi")
                .put("offlineReady", true)
        }
        return runCatching { JSONObject(nativeEngineStatus()) }.getOrElse { JSONObject() }
    }

    fun schemaSql(): String? = if (isLoaded) runCatching { nativeSchemaSql() }.getOrNull() else null

    fun parseAniListPageJson(rawJson: String): String? =
        if (isLoaded) runCatching { nativeParseAniListPage(rawJson) }.getOrNull() else null

    fun parseAniSkipJson(rawJson: String): String? =
        if (isLoaded) runCatching { nativeParseAniSkip(rawJson) }.getOrNull() else null

    fun rewriteHlsManifest(manifest: String, baseUrl: String, port: Int, token: String): String =
        if (isLoaded) runCatching {
            nativeRewriteHlsManifest(manifest, baseUrl, port, token)
        }.getOrDefault(manifest) else manifest
}
