# Preserve WebView @JavascriptInterface bridges used by VisualHtmlEditor
-keepattributes JavascriptInterface
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keepclassmembers class com.midey.outreachlab.ui.VisualHtmlEditorKt$* {
    @android.webkit.JavascriptInterface <methods>;
}

# Preserve Compose / Android components declared in AndroidManifest.xml
-keep public class com.midey.outreachlab.OutreachApp
-keep public class com.midey.outreachlab.MainActivity
-keep public class com.midey.outreachlab.overlay.FloatingButtonService
-keep public class com.midey.outreachlab.accessibility.RichPasteAccessibilityService

# Preserve Preferences DataStore protobuf messages & Reflection
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}

# Preserve biometric fragment/prompt classes if referenced via reflection
-keep class androidx.biometric.** { *; }
-dontwarn androidx.biometric.**

# Remove verbose debug logs in release builds for faster execution
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
}
