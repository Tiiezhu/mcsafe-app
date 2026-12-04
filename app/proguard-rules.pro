# ProGuard / R8 rules for MCSafe App (v1.4.0).
# Full obfuscation is ON (minifyEnabled + shrinkResources in the
# release build type). Only the minimum is kept: the entry points R8
# cannot see are the @JavascriptInterface bridge methods (called by
# name from JavaScript) and the WebView client callbacks. Everything
# else — including all app classes — may be renamed and shrunk.
# The old blanket "-keep class com.mca.app.**" defeated obfuscation
# entirely and is gone on purpose. This is a deterrent against
# casual repackaging, not a guarantee (see SECURITY.md).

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
