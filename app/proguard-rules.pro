# Keep Application and MainActivity
-keep class com.iglesia.cancionero.CancioneroApp { *; }
-keep class com.iglesia.cancionero.MainActivity { *; }

# Keep domain enums used via valueOf
-keepclassmembers enum com.iglesia.cancionero.domain.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Keep Firestore/Firebase model classes
-keep class com.iglesia.cancionero.data.remote.** { *; }
-dontwarn com.google.firebase.**
-dontwarn com.google.android.gms.**
