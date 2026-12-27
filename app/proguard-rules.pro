# Keep youtubedl-android and its FFmpeg wrapper intact
-keep class com.yausername.** { *; }
-dontwarn com.yausername.**

# Keep Jackson annotations and deserialization metadata used by VideoInfo
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-keep class com.fasterxml.jackson.** { *; }
-dontwarn com.fasterxml.jackson.**

# Keep Apache Commons IO/Compress helpers referenced by youtubedl-android
-keep class org.apache.commons.** { *; }
-dontwarn org.apache.commons.**
