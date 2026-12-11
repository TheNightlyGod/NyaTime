# NyaTime R8 / ProGuard rules
-keep class xyz.lukioff.nyatime.widget.NyaClockWidgetProvider { *; }
-keep class xyz.lukioff.nyatime.widget.LiveClockService { *; }
-keep class xyz.lukioff.nyatime.widget.ClockWatchdogWorker { *; }
-keep class xyz.lukioff.nyatime.data.ThemeMode { *; }
-keep class xyz.lukioff.nyatime.data.WidgetBackgroundStyle { *; }
-keep class xyz.lukioff.nyatime.data.AutoShuffleInterval { *; }

# Keep Android RemoteViews reflective method targets
-keepclassmembers class android.widget.ViewFlipper {
    public void setFlipInterval(int);
}

# Keep RoomDatabase generated implementations (WorkManager WorkDatabase_Impl) under R8 full mode
-keep class * extends androidx.room.RoomDatabase {
    public <init>();
}
-keep class androidx.work.impl.WorkDatabase_Impl {
    public <init>();
}

# Keep WorkManager Workers & AndroidX Startup Initializers
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class * implements androidx.startup.Initializer {
    public <init>();
}
