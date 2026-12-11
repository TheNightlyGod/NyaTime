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
    public void setAutoStart(boolean);
}
