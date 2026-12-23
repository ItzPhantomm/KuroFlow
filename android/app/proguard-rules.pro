# Keep KuroFlow Rust JNI bridge symbols
-keep class com.kuroflow.anime.core.NativeCore { *; }
-keepclasseswithmembernames class * {
    native <methods>;
}
-keep class uniffi.** { *; }
-keep class com.sun.jna.** { *; }

# Keep Media3 ExoPlayer (HLS, extractors, subtitle parsers, decoders, datasources)
# so R8 never strips classes instantiated reflectively by DefaultMediaSourceFactory
-keep class androidx.media3.exoplayer.** { *; }
-keep class androidx.media3.extractor.** { *; }
-keep class androidx.media3.datasource.** { *; }
-keep class androidx.media3.decoder.** { *; }
-keep class androidx.media3.common.** { *; }
-keep class androidx.media3.ui.** { *; }
-dontwarn androidx.media3.**
