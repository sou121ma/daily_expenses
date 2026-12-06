# Keep Room database entities and generated implementations for R8 release builds
-keepattributes Signature,InnerClasses,EnclosingMethod,RuntimeVisibleAnnotations
-keep class com.example.data.** { *; }
-keep @androidx.annotation.Keep class * { *; }
