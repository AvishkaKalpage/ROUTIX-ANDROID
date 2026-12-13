# ROUTIX release-specific ProGuard/R8 rules.
# Add rules only when a verified dependency requires them.

# Keep JavaScript bridge methods exposed to the router WebView.
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
