package com.example.lelaflash;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.res.AssetFileDescriptor;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.speech.tts.TextToSpeech;
import android.speech.tts.Voice;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import java.io.File;
import java.io.FileInputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Voice output (the "Listen" buttons). Order of attempts for a word:
 * 1) a recorded file in files/recordings/<en|am|awn>/<word>.m4a
 * 2) a bundled file in assets/audio/<en|am|awn>/<word>.(mp3|m4a|aac|wav|ogg)
 * 3) the phone's default text-to-speech engine
 * 4) for Amharic: eSpeak NG or any other installed TTS engine supporting Amharic
 */
public class Speaker implements TextToSpeech.OnInitListener {
    private static boolean dialogShown = false;

    private final Context ctx;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private TextToSpeech tts;
    private TextToSpeech altEngine;
    private String altPackage;
    private boolean altReady = false;
    private String pendingAmharic;
    private MediaPlayer player;
    private boolean ready = false;

    public Speaker(Context context) {
        ctx = context;
        tts = new TextToSpeech(context, this);
    }

    @Override
    public void onInit(int status) {
        ready = (status == TextToSpeech.SUCCESS);
    }

    /** Speak a dictionary word (looks for a recording first). */
    public void speak(Word w, int lang) {
        String text = w.get(lang);
        if (text.isEmpty()) return;
        if (playRecording(w, lang)) return;
        if (lang == Lang.AWN) {
            Toast.makeText(ctx, R.string.no_recording, Toast.LENGTH_LONG).show();
            return;
        }
        speakTts(text, lang);
    }

    /** Speak plain text (for example the example sentence). */
    public void speak(String text, int lang) {
        if (text == null || text.isEmpty()) return;
        if (lang == Lang.AWN) {
            Toast.makeText(ctx, R.string.no_recording, Toast.LENGTH_LONG).show();
            return;
        }
        speakTts(text, lang);
    }

    // ---------------------------------------------------------------- recordings
    /** 1) the learner's own recording  2) audio bundled in assets/audio/<lang>/ */
    private boolean playRecording(Word w, int lang) {
        File f = Recorder.file(ctx, w, lang);
        if (f.exists() && playFile(f)) return true;
        String base = "audio/" + Recorder.dirName(lang) + "/" + w.audioKey();
        for (String ext : Recorder.ASSET_EXTS) {
            if (playAsset(base + ext)) return true;
        }
        return false;
    }

    private boolean playFile(File f) {
        try {
            stopPlayer();
            player = new MediaPlayer();
            FileInputStream fis = new FileInputStream(f);
            player.setDataSource(fis.getFD());
            fis.close();
            player.prepare();
            player.setOnCompletionListener(mp -> stopPlayer());
            player.start();
            return true;
        } catch (Exception e) {
            stopPlayer();
            return false;
        }
    }

    private boolean playAsset(String path) {
        try {
            AssetFileDescriptor fd = ctx.getAssets().openFd(path);
            stopPlayer();
            player = new MediaPlayer();
            player.setDataSource(fd.getFileDescriptor(), fd.getStartOffset(), fd.getLength());
            fd.close();
            player.prepare();
            player.setOnCompletionListener(mp -> stopPlayer());
            player.start();
            return true;
        } catch (Exception e) {
            stopPlayer();
            return false;
        }
    }

    private void stopPlayer() {
        if (player != null) {
            try { player.release(); } catch (Exception ignored) { }
            player = null;
        }
    }

    // ---------------------------------------------------------------- text-to-speech
    private void speakTts(String text, int lang) {
        if (!ready) {
            Toast.makeText(ctx, R.string.tts_not_ready, Toast.LENGTH_SHORT).show();
            return;
        }
        if (speakWith(tts, text, lang)) return;

        // Default engine has no voice for Amharic; try eSpeak NG or any other installed engine
        if (lang == Lang.AM && speakAmharicWithInstalledEngines(text)) return;
        showMissingVoice();
    }

    private boolean speakWith(TextToSpeech engine, String text, int lang) {
        if (engine == null) return false;
        if (lang == Lang.AM) {
            Locale[] tries = {
                    Locale.forLanguageTag("am-ET"),
                    new Locale("am"),
                    new Locale("amh")
            };
            for (Locale loc : tries) {
                int r = engine.setLanguage(loc);
                if (r >= TextToSpeech.LANG_AVAILABLE) {
                    engine.setSpeechRate(0.9f);
                    engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "word");
                    return true;
                }
            }
            try {
                Set<Voice> voices = engine.getVoices();
                if (voices != null) {
                    for (Voice v : voices) {
                        Locale vl = v.getLocale();
                        if (vl == null) continue;
                        String code = vl.getLanguage().toLowerCase(Locale.ROOT);
                        if (code.equals("am") || code.equals("amh")) {
                            if (engine.setVoice(v) >= TextToSpeech.SUCCESS) {
                                engine.setSpeechRate(0.9f);
                                engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "word");
                                return true;
                            }
                        }
                    }
                }
            } catch (Exception ignored) { }
            return false;
        }

        int r = engine.setLanguage(Lang.locale(lang));
        if (r < TextToSpeech.LANG_AVAILABLE) return false;
        engine.setSpeechRate(0.9f);
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "word");
        return true;
    }

    private boolean speakAmharicWithInstalledEngines(String text) {
        List<String> candidates = new ArrayList<>();
        String defPkg = tts.getDefaultEngine();
        try {
            // Put eSpeak engines first
            for (TextToSpeech.EngineInfo e : tts.getEngines()) {
                if (e.name == null || e.name.equals(defPkg)) continue;
                if (e.name.toLowerCase(Locale.ROOT).contains("espeak")) candidates.add(e.name);
            }
            // Add any other non-default TTS engines
            for (TextToSpeech.EngineInfo e : tts.getEngines()) {
                if (e.name == null || e.name.equals(defPkg)) continue;
                if (!candidates.contains(e.name)) candidates.add(e.name);
            }
        } catch (Exception ignored) { }

        if (candidates.isEmpty()) return false;

        if (altEngine != null && altReady && speakWith(altEngine, text, Lang.AM)) {
            return true;
        }

        pendingAmharic = text;
        tryEngineAt(candidates, 0);
        return true;
    }

    private void tryEngineAt(List<String> candidates, int idx) {
        if (idx >= candidates.size()) {
            pendingAmharic = null;
            showMissingVoice();
            return;
        }
        String pkg = candidates.get(idx);
        if (altEngine != null && pkg.equals(altPackage) && altReady) {
            String t = pendingAmharic;
            pendingAmharic = null;
            if (t == null || !speakWith(altEngine, t, Lang.AM)) {
                tryEngineAt(candidates, idx + 1);
            }
            return;
        }

        if (altEngine != null) {
            try { altEngine.stop(); altEngine.shutdown(); } catch (Exception ignored) { }
            altEngine = null;
            altReady = false;
        }
        altPackage = pkg;
        altEngine = new TextToSpeech(ctx, status -> mainHandler.post(() -> {
            altReady = (status == TextToSpeech.SUCCESS);
            String t = pendingAmharic;
            if (altReady && t != null && speakWith(altEngine, t, Lang.AM)) {
                pendingAmharic = null;
            } else {
                tryEngineAt(candidates, idx + 1);
            }
        }), pkg);
    }

    // ---------------------------------------------------------------- help dialog
    private void showMissingVoice() {
        mainHandler.post(() -> {
            if (!(ctx instanceof Activity) || dialogShown) {
                Toast.makeText(ctx, R.string.tts_dialog_short, Toast.LENGTH_LONG).show();
                return;
            }
            dialogShown = true;
            new AlertDialog.Builder(ctx)
                    .setTitle(R.string.tts_dialog_title)
                    .setMessage(R.string.tts_dialog_msg)
                    .setPositiveButton(R.string.open_voice_settings, (d, i) -> openTtsSettings())
                    .setNeutralButton(R.string.install_voice_data, (d, i) -> openStoreSearch())
                    .setNegativeButton(R.string.ok, null)
                    .show();
        });
    }

    private void openStoreSearch() {
        try {
            ctx.startActivity(new Intent(Intent.ACTION_VIEW,
                    Uri.parse("market://search?q=espeak%20ng&c=apps")));
        } catch (Exception e) {
            try {
                ctx.startActivity(new Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://play.google.com/store/search?q=espeak%20ng&c=apps")));
            } catch (Exception ex) {
                Toast.makeText(ctx, R.string.no_browser_app, Toast.LENGTH_LONG).show();
            }
        }
    }

    private void openTtsSettings() {
        try {
            ctx.startActivity(new Intent("com.android.settings.TTS_SETTINGS"));
        } catch (Exception e) {
            try {
                ctx.startActivity(new Intent(Settings.ACTION_SETTINGS));
            } catch (Exception ex) {
                Toast.makeText(ctx, R.string.no_browser_app, Toast.LENGTH_LONG).show();
            }
        }
    }

    public void shutdown() {
        stopPlayer();
        mainHandler.removeCallbacksAndMessages(null);
        if (altEngine != null) {
            altEngine.stop();
            altEngine.shutdown();
            altEngine = null;
        }
        if (tts != null) {
            tts.stop();
            tts.shutdown();
            tts = null;
        }
    }
}