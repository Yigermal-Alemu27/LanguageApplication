package com.example.lelaflash;

import android.content.Context;
import android.media.MediaRecorder;
import android.os.Build;

import java.io.File;

/**
 * Records the learner's voice for a word and stores it inside the app:
 * files/recordings/<en|am|awn>/<word>.m4a
 * (Recordings bundled in assets/audio/... are also found by hasRecording.)
 */
public class Recorder {
    public static final String[] ASSET_EXTS = {".mp3", ".m4a", ".aac", ".wav", ".ogg"};
    private MediaRecorder rec;
    private File out;
    private boolean recording = false;

    public static String dirName(int lang) {
        return lang == Lang.AM ? "am" : lang == Lang.AWN ? "awn" : "en";
    }

    public static File file(Context c, Word w, int lang) {
        File d = new File(c.getFilesDir(), "recordings/" + dirName(lang));
        d.mkdirs();
        return new File(d, w.audioKey() + ".m4a");
    }

    public static boolean exists(Context c, Word w, int lang) {
        return file(c, w, lang).exists();
    }

    public static boolean hasAsset(Context c, Word w, int lang) {
        String base = "audio/" + dirName(lang) + "/" + w.audioKey();
        for (String ext : ASSET_EXTS) {
            try {
                c.getAssets().openFd(base + ext).close();
                return true;
            } catch (Exception ignored) { }
        }
        return false;
    }

    public static boolean hasRecording(Context c, Word w, int lang) {
        return exists(c, w, lang) || hasAsset(c, w, lang);
    }

    public static boolean delete(Context c, Word w, int lang) {
        return file(c, w, lang).delete();
    }

    public boolean isRecording() {
        return recording;
    }

    /** Starts recording (max 8 seconds). onMaxDuration runs when the time limit is reached. */
    @SuppressWarnings("deprecation")
    public void start(Context c, Word w, int lang, final Runnable onMaxDuration) throws Exception {
        out = file(c, w, lang);
        rec = Build.VERSION.SDK_INT >= 31 ? new MediaRecorder(c) : new MediaRecorder();
        try {
            rec.setAudioSource(MediaRecorder.AudioSource.MIC);
            rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            rec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            rec.setAudioEncodingBitRate(64000);
            rec.setAudioSamplingRate(44100);
            rec.setOutputFile(out.getAbsolutePath());
            rec.setMaxDuration(8000);
            rec.setOnInfoListener((mr, what, extra) -> {
                if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED && onMaxDuration != null) {
                    onMaxDuration.run();
                }
            });
            rec.prepare();
            rec.start();
            recording = true;
        } catch (Exception e) {
            release();
            if (out != null) out.delete();
            throw e;
        }
    }

    /** Stops and saves. Returns false if the recording was too short (it is then discarded). */
    public boolean stop() {
        if (!recording) return false;
        recording = false;
        boolean ok = true;
        try {
            rec.stop();
        } catch (RuntimeException e) {
            ok = false;
        }
        release();
        if (!ok && out != null) out.delete();
        return ok;
    }

    private void release() {
        if (rec != null) {
            try { rec.release(); } catch (Exception ignored) { }
            rec = null;
        }
    }
}
