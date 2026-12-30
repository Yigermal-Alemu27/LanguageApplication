package com.example.lelaflash;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Locale;

/** Language helpers: which languages exist and which pair the learner chose. */
public class Lang {
    public static final int EN = 0, AM = 1, AWN = 2;

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("lela", Context.MODE_PRIVATE);
    }

    public static int getFrom(Context c) { return prefs(c).getInt("from", EN); }
    public static int getTo(Context c) { return prefs(c).getInt("to", AM); }

    public static void setPair(Context c, int from, int to) {
        prefs(c).edit().putInt("from", from).putInt("to", to).apply();
    }

    /** Locale for TextToSpeech. Awngi has no Android voice, so it returns null. */
    public static Locale locale(int lang) {
        if (lang == EN) return Locale.US;
        if (lang == AM) return Locale.forLanguageTag("am-ET");
        return null;
    }

    /** Language tag for RecognizerIntent. Null for Awngi (not supported). */
    public static String tag(int lang) {
        if (lang == EN) return "en-US";
        if (lang == AM) return "am-ET";
        return null;
    }

    public static String shortName(int lang) {
        return lang == EN ? "EN" : lang == AM ? "AM" : "AWN";
    }

    /** True when the app interface is currently shown in Amharic. */
    public static boolean isAmharicUi(Context c) {
        return c.getResources().getConfiguration().getLocales().get(0).getLanguage().equals("am");
    }
}
