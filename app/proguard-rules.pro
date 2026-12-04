-keep class com.seniorenlauncher.data.model.** { *; }
-keep class com.seniorenlauncher.data.api.** { *; }
-keep class com.seniorenlauncher.data.db.** { *; }
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *

# Strip verbose/debug/info logs from release builds to prevent PII leakage in Logcat
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
