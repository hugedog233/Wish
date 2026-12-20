# Wish Android R8 rules. Keep only what reflection/serialization requires so the release APK can
# shrink and optimize the rest of the app and its dependencies.

-keepattributes *Annotation*,InnerClasses,EnclosingMethod,Signature,Exceptions
-keepattributes RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations,AnnotationDefault
-keep class kotlin.Metadata { *; }

# kotlinx.serialization: keep generated serializers and companion serializer entry points.
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    static <1>$* Companion;
}
-keepnames @kotlinx.serialization.internal.NamedCompanion class *
-if @kotlinx.serialization.internal.NamedCompanion class *
-keepclassmembernames class * {
    static <1> *;
}
-if @kotlinx.serialization.Serializable class ** {
    static **$* *;
}
-keepclassmembers class <2>$<3> {
    kotlinx.serialization.KSerializer serializer(...);
}
-if @kotlinx.serialization.Serializable class ** {
    public static ** INSTANCE;
}
-keepclassmembers class <1> {
    public static <1> INSTANCE;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class **$$serializer { *; }
-keepclassmembers class **$$serializer {
    private ** descriptor;
}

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
# BundledSQLiteConnectionKt and BundledSQLiteStatementKt. Keep the package unrenamed and its native
# holders alive even if dependency metadata is not merged by a build path.
-keep class androidx.sqlite.driver.bundled.** { *; }

# Ktor discovers its OkHttp engine through ServiceLoader on JVM/Android. The interface name is also
# the META-INF/services resource name, so it must stay unrenamed.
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
