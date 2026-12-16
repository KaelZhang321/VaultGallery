# Keep kotlinx.serialization models & serializers
-keepattributes *Annotation*, InnerClasses, Signature
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.vaultgallery.app.**$$serializer { *; }
-keepclassmembers class com.vaultgallery.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.vaultgallery.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep youtubedl-android, FFmpeg & Jackson/JSON internals used by Seal engine
-keep class com.yausername.** { *; }
-dontwarn com.yausername.**
-dontwarn org.apache.commons.**
-dontwarn com.fasterxml.jackson.**
-keep class com.fasterxml.jackson.** { *; }

# Keep Media3 / ExoPlayer & MediaSession
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# Keep Room entities & DAOs
-keep class com.vaultgallery.app.data.** { *; }
-keep class * extends androidx.room.RoomDatabase { *; }

# Keep OkHttp / Conscrypt optional refs
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Keep ONNX Runtime Android JNI & Java bindings for offline SigLIP 2 inference
-keep class ai.onnxruntime.** { *; }
-dontwarn ai.onnxruntime.**
