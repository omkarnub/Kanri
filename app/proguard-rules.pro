# ProGuard / R8 Full Mode Rules for Kanri

# Room Database, Entities, DAOs, and Migrations
-keep class * extends androidx.room.RoomDatabase {
    public <init>();
}
-keep class * extends androidx.room.RoomDatabase$Callback
-keep @androidx.room.Entity class * {
    <init>(...);
    <fields>;
}
-keep @androidx.room.Dao interface * { *; }
-dontwarn androidx.room.paging.**
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**

# SQLCipher (net.zetetic) JNI & native bindings
-keep class net.zetetic.database.sqlcipher.** { *; }
-keep class net.zetetic.database.** { *; }
-dontwarn net.sqlcipher.**
-dontwarn net.zetetic.**

# WorkManager Workers (instantiated reflectively via (Context, WorkerParameters))
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Pixel DotTiles AppWidgetProviders (instantiated reflectively in BasePixelWidgetProvider.triggerUpdate)
-keep class * extends com.omkarnub.kanri.widget.providers.BasePixelWidgetProvider {
    public <init>();
}

# AndroidX BiometricPrompt & Fragment reflection safety
-keep class * extends androidx.biometric.BiometricPrompt$AuthenticationCallback { *; }

# Keep @Keep annotated symbols and enum reflection helpers
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Preserve WebView @JavascriptInterface callbacks (OnboardingScreen & GlassBackgroundView bridges)
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
    @android.webkit.JavascriptInterface <fields>;
}

# Preserve stack trace line numbers & generic signatures without leaking local file paths
-keepattributes Signature,Exceptions,InnerClasses,EnclosingMethod,SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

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
