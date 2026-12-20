# --- Kotlinx Serialization ---
-keepattributes *Annotation*, InnerClasses, Signature, Exceptions
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class id.lolos.cpns.**$$serializer { *; }
-keepclassmembers class id.lolos.cpns.** {
    *** Companion;
}
-keepclasseswithmembers class id.lolos.cpns.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# --- OkHttp / Okio ---
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# --- Coroutines ---
-dontwarn kotlinx.coroutines.**

# --- App ---
-keep class id.lolos.cpns.core.** { *; }
