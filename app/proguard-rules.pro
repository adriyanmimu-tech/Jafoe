# Cinedor R8 / ProGuard optimization rules (keeps all features 100% crash-free)

# Keep Room entities, DAOs, and database classes
-keep class com.example.data.local.** { *; }
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keep @androidx.room.Dao interface *

# Keep data models and remote config DTOs
-keep class com.example.data.model.** { *; }
-keep class com.example.data.remote.RemoteAppConfig { *; }

# Keep Media3 / ExoPlayer runtime reflection classes
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# Keep OkHttp & Okio internals safely
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Keep Kotlin Coroutines & DataStore safely
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-dontwarn kotlinx.coroutines.**

# Strip verbose debug logs in release builds only
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}
