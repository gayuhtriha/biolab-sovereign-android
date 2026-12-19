-keepattributes *Annotation*,InnerClasses,EnclosingMethod,Signature,RuntimeVisibleAnnotations,AnnotationDefault
-keep class id.gayuh.biolab.data.** { *; }
-keep class id.gayuh.biolab.network.** { *; }

# kotlinx.serialization
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class id.gayuh.biolab.**$$serializer { *; }
-keepclassmembers class id.gayuh.biolab.** {
    *** Companion;
}
-keepclasseswithmembers class id.gayuh.biolab.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# OkHttp & Okio
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Compile-time-only ErrorProne annotations referenced by Google Tink (security-crypto)
-dontwarn com.google.errorprone.annotations.**
