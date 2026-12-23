<p align="center">
  <img src="./branding/final/kuroflow-symbol-app-icon-512.png" width="112" alt="KuroFlow — Stream Aperture mark" />
</p>

<h1 align="center">KuroFlow</h1>

<p align="center">
  <a href="https://github.com/ItzPhantomm/KuroFlow/releases/latest"><img src="https://img.shields.io/github/v/release/ItzPhantomm/KuroFlow?style=flat-square&color=5B4CE6&label=release" alt="Latest release" /></a>
  <a href="./LICENSE"><img src="https://img.shields.io/badge/license-MIT-06B6D4?style=flat-square" alt="MIT license" /></a>
  <img src="https://img.shields.io/badge/Android-13%2B-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android 13 or newer" />
  <img src="https://img.shields.io/badge/core-Rust-orange?style=flat-square&logo=rust" alt="Rust core" />
  <img src="https://img.shields.io/badge/UI-Material%203%20Expressive-A78BFA?style=flat-square" alt="Material 3 Expressive" />
</p>

<p align="center">
  <a href="https://github.com/ItzPhantomm/KuroFlow/releases/latest"><strong>Download APK (v0.4.0)</strong></a> ·
  <a href="https://kuroflow-api.vercel.app">Live API</a> ·
  <a href="./ARCHITECTURE.md">Architecture</a> ·
  <a href="./branding/BRAND.md">Brand Guide</a>
</p>

---

**KuroFlow** is a free, open-source, All-In-One (AIO) **Android anime streaming app** (`minSdk 33`, Android 13+) powered by a lean **Rust** core (`libcore_ffi.so`) and a **Material 3 Expressive** Jetpack Compose UI. Built under the **Complexity Ecosystem** — free forever, open by design.

---

## Key Features

- **Minimal Aesthetic Bootup Animation:** Animated **Stream Aperture** twin-arc sweep and spring play-wedge reveal dissolving smoothly into Home while AniList loads in the background.
- **Material 3 Expressive UI & Motion:**
  - Native Android 13+ **Monet Dynamic Color** plus smooth spring-animated **per-anime cover-art seed tinting** on Detail screens.
  - Morphing active-pill floating navigation dock, staggered spring entrances, tactile press bounce, and tonal shimmer skeletons.
  - **Full Theme Maker (1:1 LazyFlow port):** Curated presets (`Iris`, `Aurora`, `Sunset`, `Crimson`, `Ocean`), live preview card, draggable 2D HSV crosshair picker, HEX/RGB inputs, and animated 2–5 stop gradient builder with angle slider.
- **Real Anime, Episodes & Streaming:**
  - **AniList GraphQL** catalogue and search parsed off the UI thread in **Rust**.
  - **Ani.Zip** cross-DB episode titles, thumbnails, overviews, and air dates.
  - Connected by default to **[kuroflow-api.vercel.app](https://kuroflow-api.vercel.app)** (Jinx API consolidated for Vercel) for live **Sub / Dub** HLS stream resolution, captions, and intro/outro skip markers.
  - Also supports direct `.m3u8`/`.mp4` + `.vtt`/`.srt` URLs via **Custom URL**.
- **Full Landscape Media3 ExoPlayer:**
  - Auto-rotates to immersive landscape (`SENSOR_LANDSCAPE`) with transient system bars.
  - **Video Quality Control** (`Auto` + detected HLS resolutions), **Captions / Subtitles** picker, and **Sub / Dub** audio switcher.
  - **Prev / Next Episode** + **Auto-Next**, **Aspect Ratio** (`Fit` / `Zoom` / `Fill`), **Control Lock**, **Brightness & Volume** drag gestures, **Double-tap ±10s seek**, **AniSkip** floating pill / auto-skip, speed (`0.5x–2.0x`), and **PiP**.
- **Offline SQLite Cache:** App-private WAL-mode cache for anime metadata, saved library bookmarks, watch progress, and queued downloads.

---

## Architecture

- **`rust/`** — Cargo workspace (`core-net`, `core-db`, `core-metadata`, `core-extensions`, `core-proxy`, `core-downloads`, `core-ffi` JNI bridge)
- **`android/`** — Jetpack Compose + Material 3 Expressive (`1.5.0-alpha01`) + Media3 ExoPlayer (`1.5.1`) + Coil
- **`branding/`** — Stream Aperture logo concepts, SVG/PNG kit, web/app icons, and brand guide

See [ARCHITECTURE.md](./ARCHITECTURE.md) for the full module breakdown.

---

## License

MIT License — **Complexity Ecosystem**. Free forever. Open by design.
