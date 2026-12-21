# AirBridge release rules. R8 shrinks the release build; these keep what
# discovers classes at runtime and what has no consumer rules of its own.

# Ktor (CIO engine): the server engine is found by name, and Ktor plugins
# load classes reflectively.
-keep class io.ktor.** { *; }
-keep class * implements io.ktor.server.engine.ApplicationEngineFactory { *; }
-dontwarn io.ktor.**
-dontwarn org.slf4j.**

# Kotlin coroutines: internal fields are read by name.
-keepclassmembernames class kotlinx.coroutines.** { volatile <fields>; }
-dontwarn kotlinx.coroutines.**

# ZXing generates the QR matrix.
-keep class com.google.zxing.** { *; }

# org.json reads keys by name.
-keep class org.json.** { *; }
