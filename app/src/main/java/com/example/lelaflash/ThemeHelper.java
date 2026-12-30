package com.example.lelaflash;

import android.content.Context;

import androidx.appcompat.app.AppCompatDelegate;

/** Remembers the user's light / dark choice and applies it to the whole app. */
public final class ThemeHelper {
    private static final String PREFS = "settings";
    private static final String KEY_DARK = "dark_mode";

    private ThemeHelper() { }

    public static boolean isDark(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_DARK, false);
    }

    /** Applies the saved choice. Called once when the app starts. */
    public static void apply(Context c) {
        AppCompatDelegate.setDefaultNightMode(isDark(c)
                ? AppCompatDelegate.MODE_NIGHT_YES
                : AppCompatDelegate.MODE_NIGHT_NO);
    }

    /** Switches between light and dark, saves it, and redraws the open screens. */
    public static void toggle(Context c) {
        boolean dark = !isDark(c);
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_DARK, dark).apply();
        apply(c);
    }
}
