package com.example.lelaflash;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class App extends Application {
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    @Override
    public void onCreate() {
        super.onCreate();
        ThemeHelper.apply(this);
        if (ReminderReceiver.isEnabled(this)) ReminderReceiver.schedule(this);
        // Warm up / seed the SQLite database off the main thread on startup
        runAsync(() -> new DBHelper(this).getReadableDatabase());
    }

    /** Runs database or I/O work on a background worker thread. */
    public static void runAsync(Runnable task) {
        IO.execute(task);
    }

    /** Posts a UI update back onto the main thread. */
    public static void runOnMain(Runnable task) {
        MAIN.post(task);
    }
}
