# Preserve Firestore & Firebase Auth model classes used via reflection
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keep @androidx.annotation.Keep class * { *; }
-keep class com.example.data.** { *; }
-keepclassmembers class com.example.data.** {
    public <init>(...);
    <fields>;
    <methods>;
}

# Preserve WebRTC JNI classes
-keep class org.webrtc.** { *; }
-dontwarn org.webrtc.**

# Preserve Credential Manager & Google Identity classes
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-dontwarn androidx.credentials.**
