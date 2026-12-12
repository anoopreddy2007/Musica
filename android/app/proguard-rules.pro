# Keep Retrofit & Gson data models
-keep class com.musica.app.data.model.** { *; }
-keep class com.musica.app.data.local.** { *; }
-keepattributes Signature,InnerClasses,EnclosingMethod
-keepattributes RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations

# Keep NewPipeExtractor & Rhino JS engine classes
-keep class org.schabi.newpipe.** { *; }
-keep class org.mozilla.javascript.** { *; }
-dontwarn org.schabi.newpipe.**
-dontwarn org.mozilla.javascript.**

# Keep Media3 / ExoPlayer & Coil
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**
