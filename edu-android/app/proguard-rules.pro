# Release shrinking rules for the Lyceum app (R8).
#
# Most of what needs keeping already comes with its library:
#   kotlinx.serialization  generated serializers for every @Serializable model
#   OkHttp / Okio          their own consumer rules
#   WebView bridges        @JavascriptInterface methods (proguard-android-optimize.txt)
#
# Keep line numbers so a Play Console crash report can be retraced with the
# mapping file (upload app/build/outputs/mapping/release/mapping.txt with the bundle).
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# security-crypto pulls in Tink, which references Error Prone's compile-time-only
# annotations. They are never loaded at runtime.
-dontwarn com.google.errorprone.annotations.**
