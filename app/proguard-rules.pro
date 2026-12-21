# Keep class/method names readable for CrashGuard & reflection (Moshi, Firestore)
-dontobfuscate
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,SourceFile,LineNumberTable

# Keep @Keep annotated classes and members
-keep @androidx.annotation.Keep class * { *; }
-keepclasseswithmembers class * {
    @androidx.annotation.Keep <fields>;
    @androidx.annotation.Keep <methods>;
}

# Keep all game models and data/save classes for Moshi & Firestore reflection
-keep class com.example.model.** { *; }
-keep class com.example.data.** { *; }
-keep class com.example.BuildConfig { *; }

# Kotlin reflection metadata (used by Moshi KotlinJsonAdapterFactory)
-keep class kotlin.Metadata { *; }
-keepclassmembers class kotlin.Metadata { *; }
-keep class com.squareup.moshi.** { *; }

# Firebase & Credentials
-keep class com.google.firebase.firestore.** { *; }
-keep class com.google.firebase.auth.** { *; }
-keep class com.google.firebase.appcheck.** { *; }
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
-dontwarn org.slf4j.**
-dontwarn kotlin.reflect.jvm.internal.**
-dontwarn com.squareup.moshi.**
-dontwarn com.google.firebase.**
-dontwarn org.chromium.**
