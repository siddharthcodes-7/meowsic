# Meowsic Release R8 / ProGuard Configuration

# Retain source file & line numbers for crash stack traces while keeping symbols obfuscated
-keepattributes SourceFile,LineNumberTable
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keep class kotlin.Metadata { *; }

# Core Android Entrypoints
-keep public class com.surya.meowsic.MeowsicApplication
-keep public class com.surya.meowsic.MainActivity
-keep public class com.surya.meowsic.service.MusicService { *; }

# Domain & Local Models (Room Database, Entities, DAOs, Projections, Downloads)
-keep class com.surya.meowsic.domain.** { *; }
-keep class * extends androidx.room.RoomDatabase
-keep class com.surya.meowsic.data.local.database.MeowsicDatabase { *; }
-keep @androidx.room.Entity class com.surya.meowsic.data.local.entities.** { *; }
-keep @androidx.room.Dao interface com.surya.meowsic.data.local.dao.** { *; }
-keep @androidx.room.Dao class com.surya.meowsic.data.local.dao.** { *; }
-keep class com.surya.meowsic.data.local.model.** { *; }

# NewPipe Extractor & Mozilla Rhino JS Engine (YouTube extraction)
-keep class org.schabi.newpipe.** { *; }
-dontwarn org.schabi.newpipe.**
-keep class org.mozilla.javascript.** { *; }
-dontwarn org.mozilla.javascript.**
-keep class org.mozilla.classfile.** { *; }
-dontwarn org.mozilla.classfile.**
-dontwarn com.google.re2j.Matcher
-dontwarn com.google.re2j.Pattern
-dontwarn javax.script.**

# AndroidX Media3 / ExoPlayer
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# OkHttp / Okio / Optional TLS platform checks
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn org.codehaus.mojo.animal_sniffer.IgnoreJRERequirement

# Strip verbose/debug Log calls in release builds (error & warning kept minimal)
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
}
