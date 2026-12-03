# ProGuard / R8 rules for Muse Multi Safe.
# The scanned release_7 APK had single-letter classes inside the app
# package even though the original repo claimed to -keep that package.
# This file keeps the whole app package so a release build stays
# attributable to its source classes.
-keep class com.museai.safecontainer.** { *; }

# Keep AndroidX WebKit multi-profile interfaces & boundary classes
-keep class androidx.webkit.** { *; }
-dontwarn androidx.webkit.**

# Keep WebView JS/ChromeClient callbacks and @JavascriptInterface bridge invoked by framework
-keepattributes JavascriptInterface,RuntimeVisibleAnnotations
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keepclassmembers class * extends android.webkit.WebChromeClient {
    public *;
}
-keepclassmembers class * extends android.webkit.WebViewClient {
    public *;
}
