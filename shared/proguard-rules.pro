# Wish desktop ProGuard rules. Compose's built-in default rules cover Compose, Skiko,
# coroutines, kotlinx.serialization annotations and AndroidX notes; these add the app's Room,
# Ktor and serialization entry points so shrinking/obfuscation stays compatible.

-keepattributes *Annotation*,InnerClasses,EnclosingMethod,Signature,Exceptions
-keepattributes RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations,AnnotationDefault
-keep class kotlin.Metadata { *; }
# Kotlin 2.5 metadata is newer than ProGuard 7.10's kotlin-metadata-jvm parser; skip parsing it.
-dontprocesskotlinmetadata
# ProGuard 7.10 can narrow an interface return type to a concrete class while leaving an interface
# checkcast in place, producing invalid bytecode (seen in Okio's buffer()/source() wrappers).
-optimizations !method/specialization/returntype,!method/propagation/returnvalue

# Room 3 generated implementation and database constructor. Room derives the generated impl name
# from WishDatabase's runtime class name, so the database class name itself must stay unobfuscated.
-keep class com.mt.wish.data.db.WishDatabase { *; }
-keep class com.mt.wish.data.db.WishDatabase_Impl { *; }
-keep class com.mt.wish.data.db.WishDao_Impl { *; }
-keep class com.mt.wish.data.db.WishDatabaseConstructor { *; }
-keepclassmembers class * extends androidx.room3.RoomDatabase {
    <init>();
}

# sqlite-bundled registers JNI natives through classes named BundledSQLiteDriverKt,
# BundledSQLiteConnectionKt and BundledSQLiteStatementKt. Desktop ProGuard does not read the
# dependency's META-INF/proguard rules, so keep the package unrenamed and its native holders alive.
-keep class androidx.sqlite.driver.bundled.** { *; }

# kotlinx.serialization: keep generated serializers and companion serializer entry points.
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    static <1>$* Companion;
}
-if @kotlinx.serialization.Serializable class ** {
    static **$* *;
}
-keepclassmembers class <2>$<3> {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class **$$serializer { *; }
-keepclassmembers class **$$serializer {
    private ** descriptor;
}

# Ktor discovers its OkHttp engine through ServiceLoader on the JVM. The interface name is also the
# META-INF/services resource name, so it must stay unrenamed.
-keep class io.ktor.client.HttpClientEngineContainer { *; }
-keep class io.ktor.client.engine.okhttp.OkHttpEngineContainer { *; }
-keep class io.ktor.client.engine.okhttp.OkHttpEngine { *; }
-keep class * implements io.ktor.client.HttpClientEngineContainer { *; }

# OkHttp selects its TLS platform dynamically; keep the small platform package intact.
-keep class okhttp3.internal.platform.** { *; }
-dontwarn okhttp3.internal.graal.**
-dontwarn org.graalvm.nativeimage.**
-dontwarn com.oracle.svm.**

-dontwarn org.slf4j.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn org.codehaus.mojo.animal_sniffer.**
-dontwarn javax.annotation.**
-dontwarn kotlinx.coroutines.debug.**
-dontwarn org.sqlite.**
