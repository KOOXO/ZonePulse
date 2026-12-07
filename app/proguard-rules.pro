# ZonePulse release R8 / ProGuard rules.

# --- Kotlinx Serialization & Supabase DTOs ---
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-keepclassmembers class * {
    @kotlinx.serialization.SerialName <fields>;
    @kotlinx.serialization.Serializable <fields>;
}
-keepclassmembers class * {
    *** Companion;
}
-keepclasseswithmembers class * {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,allowobfuscation,allowshrinking class * implements kotlinx.serialization.KSerializer

# Keep Supabase & Operator Account Data Models
-keep class com.zonepulse.app.data.account.** { *; }

# --- Room Database Entities & DAOs ---
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keepclassmembers class * {
    @androidx.room.Dao *;
    @androidx.room.TypeConverter *;
}

# --- DataStore & User Preferences ---
-keep class com.zonepulse.app.data.prefs.** { *; }
