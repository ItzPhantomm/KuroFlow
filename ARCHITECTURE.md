# KuroFlow Architecture (v0.4.0)

## Rust Core Workspace (`rust/`)

| Crate | Purpose |
| :--- | :--- |
| `core-net` | Request headers & rate-limiting contract |
| `core-db` | Canonical offline-first SQLite WAL + FTS5 schema & DTOs |
| `core-metadata` | AniList GraphQL page parser, HTML stripper, cover `#RRGGBB` → ARGB seed converter, AniSkip v2 parser |
| `core-extensions` | Sandboxed `wasmi`-ready extension contract (`SandboxLimits`) |
| `core-proxy` | Token-scoped loopback HLS proxy session + `.m3u8` segment & AES-128 key URI rewriter |
| `core-downloads` | Resumable download state & 4 Hz throttled progress model |
| `core-ffi` | `jni 0.21` `cdylib` (`libcore_ffi.so`) bridged to `com.kuroflow.anime.core.NativeCore` |

## Android App (`android/app/`)

- `core/NativeCore.kt` — Safe JNI loader for `libcore_ffi.so`
- `data/` — `AnimeModels.kt`, `KuroDatabase.kt` (WAL SQLite cache/history/bookmarks), `KuroPrefs.kt` (Theme Maker & API config), `AnimeRepository.kt` (AniList GraphQL + Ani.Zip episodes + AniSkip + `kuroflow-api.vercel.app` Jinx stream resolver)
- `ui/theme/Theme.kt` — `MaterialExpressiveTheme` + `MotionScheme.expressive()` + Monet + per-anime spring seed tinting + animated gradient support
- `ui/components/` — `BootOverlay.kt`, `Motion.kt`, `ThemeMaker.kt`, `AppreciationDialog.kt`
- `ui/screens/` — `HomeScreen`, `SearchScreen`, `DetailScreen`, `PlayerScreen` (Media3 ExoPlayer, auto-landscape, quality/captions/Sub-Dub pickers, drag gestures, lock, AniSkip, PiP), `LibrarySettingsScreens`
