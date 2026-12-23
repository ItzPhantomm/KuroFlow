# Keep KuroFlow Rust JNI bridge symbols
-keep class com.kuroflow.anime.core.NativeCore { *; }
-keepclasseswithmembernames class * {
    native <methods>;
}
-keep class uniffi.** { *; }
-keep class com.sun.jna.** { *; }
