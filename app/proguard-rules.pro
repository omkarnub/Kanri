# ProGuard / R8 Rules for Kanri

# Room Database and legacy annotations
-keep class * extends androidx.room.RoomDatabase
-keep class * extends androidx.room.RoomDatabase$Callback
-dontwarn androidx.room.paging.**
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**

# Preserve stack trace line numbers & generic signatures without leaking local paths
-keepattributes Signature,Exceptions,SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Legacy SQLCipher package warnings if referenced transitively
-dontwarn net.sqlcipher.**
-dontwarn net.zetetic.**
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**

# Preserve WebView @JavascriptInterface callbacks (OnboardingScreen bridge)
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# Kotlin Reflection & Coroutines
-keepclassmembers class kotlin.Metadata {
    public <methods>;
}

# Strip verbose, debug, and info logs in release builds to protect financial privacy
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
