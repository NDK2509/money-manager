# Keep Room entities, DAOs, and generated database implementations
-keep class * extends androidx.room.RoomDatabase
-keep class com.xiaomi.moneymanager.data.MoneyDatabase_Impl { *; }
-keep @androidx.room.Entity class *
-keep @androidx.room.Dao class *
-dontwarn androidx.room.paging.**

# Keep reflection targets for HyperOS SystemProperties & WindowManager blur checks
-keepclassmembers class android.os.SystemProperties {
    public static java.lang.String get(java.lang.String, java.lang.String);
}

# ML Kit GenAI Prompt (AICore) R8 rules
-dontwarn com.google.mlkit.genai.**
