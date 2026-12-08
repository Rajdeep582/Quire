# Quire R8 rules. kotlinx.serialization, Room, Hilt and supabase-kt ship their own consumer rules.

# Ktor discovers its HTTP engine through ServiceLoader.
-keep class * implements io.ktor.client.HttpClientEngineContainer { *; }
-keep class io.ktor.client.engine.okhttp.** { *; }
-dontwarn org.slf4j.**
-dontwarn java.lang.management.**

# Bouncy Castle is used directly (Argon2id, HKDF); unused providers reference absent JDK classes.
-dontwarn org.bouncycastle.**
-dontwarn javax.naming.**

# Keep @Serializable route keys and models stable for saved back stacks.
-keepclassmembers @kotlinx.serialization.Serializable class com.rajdeepbiswas.quire.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
