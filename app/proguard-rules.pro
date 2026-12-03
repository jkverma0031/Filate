# Filate ProGuard / R8 Rules

# Keep Kotlinx Serialization routes & data models
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-keepclassmembers class * {
    *** Companion;
}
-keepclasseswithmembers class * {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class * {
    @kotlinx.serialization.SerialName <fields>;
}
-keep,includedescriptorclasses class com.chiezy.filemanager.ui.navigation.** { *; }
-keep,includedescriptorclasses class com.chiezy.filemanager.data.model.** { *; }
-keep,includedescriptorclasses class com.chiezy.filemanager.tools.model.** { *; }

# Keep Activity Component Aliases (for Pro launcher icon switching)
-keep class com.chiezy.filemanager.LauncherDefault { *; }
-keep class com.chiezy.filemanager.LauncherPro { *; }
-keep class com.chiezy.filemanager.MainActivity { *; }

# Keep Google Play Billing
-keep class com.android.billingclient.** { *; }

# Keep Google AdMob & UMP
-keep class com.google.android.gms.ads.** { *; }
-keep class com.google.android.ump.** { *; }

# Keep Coil & Media3
-keep class io.coilkt.** { *; }
-keep class androidx.media3.** { *; }

# Keep Zip4j & Security Crypto
-keep class net.lingala.zip4j.** { *; }
-keep class androidx.security.crypto.** { *; }

# Keep Room databases & generated _Impl constructors (required by WorkManager in R8 full mode)
-keep class * extends androidx.room.RoomDatabase {
    <init>();
}
-keep class androidx.work.** { *; }
-keep class * extends androidx.startup.Initializer {
    <init>();
}

# Strip debug/verbose logs in release builds
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
