# =============================================================================
# OmniMedia Android Release R8 / ProGuard Rules
# =============================================================================

# Preserve line numbers and annotations for readable release crash stack traces
-keepattributes SourceFile,LineNumberTable,*Annotation*,Signature,InnerClasses,EnclosingMethod
-renamesourcefileattribute SourceFile

# -----------------------------------------------------------------------------
# Java Serialization & Voyager Navigation Screens
# -----------------------------------------------------------------------------
-keep class * implements cafe.adriel.voyager.core.screen.Screen { *; }
-keep class * implements cafe.adriel.voyager.core.lifecycle.JavaSerializable { *; }
-keep class * implements dev.sander212.omnimedia.core.utils.PlatformSerializable { *; }
-keepclassmembers class * implements java.io.Serializable {
    static final long serialVersionUID;
    private static final java.io.ObjectStreamField[] serialPersistentFields;
    !static !transient <fields>;
    private void writeObject(java.io.ObjectOutputStream);
    private void readObject(java.io.ObjectInputStream);
    java.lang.Object writeReplace();
    java.lang.Object readResolve();
}
-keepnames class cafe.adriel.voyager.** { *; }

# -----------------------------------------------------------------------------
# Kotlinx Serialization (API DTOs & Firestore DTOs)
# -----------------------------------------------------------------------------
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class dev.sander212.omnimedia.**$$serializer { *; }
-keepclassmembers class dev.sander212.omnimedia.** {
    *** Companion;
}
-keepclasseswithmembers class dev.sander212.omnimedia.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep @kotlinx.serialization.Serializable class dev.sander212.omnimedia.** { *; }
-keep class dev.sander212.omnimedia.**.dto.** { *; }
-keep enum dev.sander212.omnimedia.** { *; }

# -----------------------------------------------------------------------------
# Firebase KMP (GitLive) & Firebase Android SDKs
# -----------------------------------------------------------------------------
-keep class dev.gitlive.firebase.** { *; }
-dontwarn dev.gitlive.firebase.**

# -----------------------------------------------------------------------------
# Koin Dependency Injection
# -----------------------------------------------------------------------------
-keep class org.koin.** { *; }
-dontwarn org.koin.**

# -----------------------------------------------------------------------------
# Ktor & OkHttp
# -----------------------------------------------------------------------------
-keep class io.ktor.** { *; }
-dontwarn io.ktor.**
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# -----------------------------------------------------------------------------
# Google Sign-In / Credential Manager / KMPAuth
# -----------------------------------------------------------------------------
-keep class com.mmk.kmpauth.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-keep class androidx.credentials.** { *; }
-dontwarn com.mmk.kmpauth.**

# -----------------------------------------------------------------------------
# Coil 3 & FileKit
# -----------------------------------------------------------------------------
-keep class coil3.** { *; }
-keep class io.github.vinceglb.filekit.** { *; }
-dontwarn coil3.**
-dontwarn io.github.vinceglb.filekit.**

# -----------------------------------------------------------------------------
# Kotlin Coroutines & AtomicFU
# -----------------------------------------------------------------------------
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-dontwarn kotlinx.coroutines.**
-dontwarn kotlinx.atomicfu.**
