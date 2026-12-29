# Keep Room database and entities
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep @androidx.room.Entity class * { *; }
-dontwarn androidx.room.paging.**

# Keep Data models and enums used via Room/valueOf
-keepclassmembers enum com.iglesia.cancionero.domain.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Keep Application and MainActivity
-keep class com.iglesia.cancionero.CancioneroApp { *; }
-keep class com.iglesia.cancionero.MainActivity { *; }
