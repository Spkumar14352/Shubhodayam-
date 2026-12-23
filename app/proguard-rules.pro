# Shubhodayam Release ProGuard / R8 Keep Rules (prepared for post-QA R8 activation;
# isMinifyEnabled remains false in app/build.gradle.kts until physical-device regression
# QA of the shrunk release variant is completed).

# Preserve line numbers for crash de-obfuscation while hiding source filenames.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-keepattributes Signature,RuntimeVisibleAnnotations,AnnotationDefault,InnerClasses,EnclosingMethod

# BuildConfig & Application entrypoints
-keep class com.example.BuildConfig { *; }

# Moshi / Retrofit / OkHttp reflection safety
-keepclassmembers class * {
    @com.squareup.moshi.* <methods>;
}
-keep @com.squareup.moshi.JsonClass class * { *; }
-keep class com.example.data.model.** { *; }
-keep class com.example.data.phase4c.** { *; }
-keep class com.example.data.temple.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn retrofit2.**

# WorkManager workers (instantiated reflectively by class name)
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Media3 / ExoPlayer & YouTube player
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**
-keep class com.pierfrancescosoffritti.androidyoutubeplayer.** { *; }
-dontwarn com.pierfrancescosoffritti.androidyoutubeplayer.**

# Google Mobile Ads & UMP consent SDK
-keep public class com.google.android.gms.ads.** { public *; }
-keep public class com.google.android.ump.** { public *; }
-dontwarn com.google.android.gms.**

# ZXing QR/card helpers & astronomy library
-keep class com.google.zxing.** { *; }
-dontwarn com.google.zxing.**
-dontwarn io.github.cosinekitty.astronomy.**
