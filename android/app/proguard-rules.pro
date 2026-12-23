# Keep KuroFlow Rust JNI bridge symbols
-keep class com.kuroflow.anime.core.NativeCore { *; }
-keepclasseswithmembernames class * {
    native <methods>;
}
-keep class uniffi.** { *; }
-keep class com.sun.jna.** { *; }

# Keep Media3 ExoPlayer HLS, extractors, and subtitle decoders from R8 stripping
-keep class androidx.media3.exoplayer.hls.** { *; }
-keep class androidx.media3.exoplayer.source.** { *; }
-keep class androidx.media3.extractor.** { *; }
-keep class androidx.media3.datasource.** { *; }
-keep class androidx.media3.common.util.** { *; }
-dontwarn androidx.media3.**
