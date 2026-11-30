# Filate ProGuard / R8 Rules

# Keep Kotlin Serialization routes & models
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.chiezy.filemanager.ui.navigation.**$$serializer { *; }
-keepclassmembers class com.chiezy.filemanager.ui.navigation.** {
    *** Companion;
}

# Keep Google Play Billing
-keep class com.android.billingclient.** { *; }

# Keep Zip4j & Security Crypto
-keep class net.lingala.zip4j.** { *; }

# Strip debug/verbose logs in release builds
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
