# Keep MediaPipe JNI / Tasks classes intact for release minification
-keep class com.google.mediapipe.** { *; }
-dontwarn com.google.mediapipe.**

# Preserve JNI entry points and native method signatures.
-keepclasseswithmembernames,includedescriptorclasses class * {
    native <methods>;
}

# CameraX public APIs are used directly and are typically covered by its
# consumer rules; retain names for providers/listeners resolved by reflection.
-keep class androidx.camera.** { *; }
-keep class androidx.lifecycle.** { *; }
-keepclassmembers class * {
    @androidx.camera.core.ExperimentalGetImage <methods>;
}

# Preserve model metadata and Compose/UI introspection metadata.
-keepattributes *Annotation*
-keepattributes Signature
-keepattributes InnerClasses
-keepattributes EnclosingMethod
-keepattributes SourceFile,LineNumberTable
