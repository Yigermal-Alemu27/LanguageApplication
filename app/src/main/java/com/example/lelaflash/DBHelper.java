package com.example.lelaflash;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** SQLite database: topics, words, search history and quiz results (fully offline). */
public class DBHelper extends SQLiteOpenHelper {
    private static final String DB_NAME = "lelaflash.db";
    private static final int DB_VERSION = 4;
    private final Context ctx;

    public static class Topic {
        public long id;
        public String nameEn, nameAm;

        public String name(Context c) {
            if (Lang.isAmharicUi(c) && nameAm != null && !nameAm.isEmpty()) return nameAm;
            return nameEn;
        }
    }

    public DBHelper(Context c) {
        super(c, DB_NAME, null, DB_VERSION);
        ctx = c.getApplicationContext();
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE topics(_id INTEGER PRIMARY KEY AUTOINCREMENT, name_en TEXT, name_am TEXT)");
        db.execSQL("CREATE TABLE words(_id INTEGER PRIMARY KEY AUTOINCREMENT, topic_id INTEGER, kind TEXT DEFAULT 'W', "
                + "english TEXT, amharic TEXT, awngi TEXT, pos TEXT, "
                + "definition TEXT, example TEXT, synonyms TEXT, "
                + "definition_am TEXT, example_am TEXT, synonyms_am TEXT, "
                + "definition_awn TEXT, example_awn TEXT, synonyms_awn TEXT, "
                + "custom INTEGER DEFAULT 0, fav INTEGER DEFAULT 0, correct INTEGER DEFAULT 0, wrong INTEGER DEFAULT 0)");
        db.execSQL("CREATE TABLE history(_id INTEGER PRIMARY KEY AUTOINCREMENT, word_id INTEGER, taken_at INTEGER)");
        db.execSQL("CREATE TABLE results(_id INTEGER PRIMARY KEY AUTOINCREMENT, topic_name TEXT, "
                + "score INTEGER, total INTEGER, taken_at INTEGER, pair TEXT)");
        SeedData.load(db, ctx);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldV, int newV) {
        db.execSQL("DROP TABLE IF EXISTS topics");
        db.execSQL("DROP TABLE IF EXISTS words");
        db.execSQL("DROP TABLE IF EXISTS history");
        db.execSQL("DROP TABLE IF EXISTS results");
        onCreate(db);
    }

    // ---------- helpers ----------
    private static String nz(String s) { return s == null ? "" : s; }

    private static String str(Cursor c, String col) {
        return nz(c.getString(c.getColumnIndexOrThrow(col)));
    }

    private static int num(Cursor c, String col) {
        return c.getInt(c.getColumnIndexOrThrow(col));
    }

    private Word wordFrom(Cursor c) {
        Word w = new Word();
        w.id = c.getLong(c.getColumnIndexOrThrow("_id"));
        w.topicId = c.getLong(c.getColumnIndexOrThrow("topic_id"));
        w.kind = str(c, "kind");
        w.english = str(c, "english");
        w.amharic = str(c, "amharic");
        w.awngi = str(c, "awngi");
        w.pos = str(c, "pos");
        w.definition = str(c, "definition");
        w.example = str(c, "example");
        w.synonyms = str(c, "synonyms");
        w.definitionAm = str(c, "definition_am");
        w.exampleAm = str(c, "example_am");
        w.synonymsAm = str(c, "synonyms_am");
        w.definitionAwn = str(c, "definition_awn");
        w.exampleAwn = str(c, "example_awn");
        w.synonymsAwn = str(c, "synonyms_awn");
        w.custom = num(c, "custom") == 1;
        w.fav = num(c, "fav") == 1;
        w.correct = num(c, "correct");
        w.wrong = num(c, "wrong");
        return w;
    }

    // ---------- topics ----------
    public List<Topic> getTopics() {
        List<Topic> out = new ArrayList<>();
        Cursor c = getReadableDatabase().query("topics", null, null, null, null, null, "_id");
        while (c.moveToNext()) {
            Topic t = new Topic();
            t.id = c.getLong(c.getColumnIndexOrThrow("_id"));
            t.nameEn = c.getString(c.getColumnIndexOrThrow("name_en"));
            t.nameAm = c.getString(c.getColumnIndexOrThrow("name_am"));
            out.add(t);
        }
        c.close();
        return out;
    }

    // ---------- words ----------
    public List<Word> getWords(long topicId, boolean favOnly) {
        return getWords(topicId, favOnly, null);
    }

    /** topicId <= 0 means all topics; kind null means all kinds (W, P, V). */
    public List<Word> getWords(long topicId, boolean favOnly, String kind) {
        List<Word> out = new ArrayList<>();
        StringBuilder sel = new StringBuilder("1=1");
        List<String> args = new ArrayList<>();
        if (topicId > 0) {
            sel.append(" AND topic_id=?");
            args.add(String.valueOf(topicId));
        }
        if (favOnly) sel.append(" AND fav=1");
        if (kind != null) {
            sel.append(" AND kind=?");
            args.add(kind);
        }
        Cursor c = getReadableDatabase().query("words", null, sel.toString(),
                args.toArray(new String[0]), null, null, "_id");
        while (c.moveToNext()) out.add(wordFrom(c));
        c.close();
        return out;
    }

    public Word getWord(long id) {
        Cursor c = getReadableDatabase().query("words", null, "_id=?",
                new String[]{String.valueOf(id)}, null, null, null);
        Word w = c.moveToFirst() ? wordFrom(c) : null;
        c.close();
        return w;
    }

    private static String columnFor(int lang) {
        return lang == Lang.EN ? "english" : lang == Lang.AM ? "amharic" : "awngi";
    }

    /** Search in all three languages. Words that start with the text come first. */
    public List<Word> search(String q, int limit) {
        List<Word> out = new ArrayList<>();
        q = q.replace("%", "").replace("_", "").trim();
        if (q.isEmpty()) return out;
        String contains = "%" + q + "%", starts = q + "%";
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT * FROM words WHERE english LIKE ? OR amharic LIKE ? OR awngi LIKE ? "
                        + "ORDER BY CASE WHEN english LIKE ? OR amharic LIKE ? OR awngi LIKE ? THEN 0 ELSE 1 END, english "
                        + "LIMIT " + limit,
                new String[]{contains, contains, contains, starts, starts, starts});
        while (c.moveToNext()) out.add(wordFrom(c));
        c.close();
        return out;
    }

    /** Search only in the selected language pair. Words that start with the text come first. */
    public List<Word> search(String q, int fromLang, int toLang, int limit) {
        List<Word> out = new ArrayList<>();
        q = q.replace("%", "").replace("_", "").trim();
        if (q.isEmpty()) return out;
        String cFrom = columnFor(fromLang);
        String cTo = columnFor(toLang);
        String contains = "%" + q + "%", starts = q + "%";
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT * FROM words WHERE " + cFrom + " LIKE ? OR " + cTo + " LIKE ? "
                        + "ORDER BY CASE WHEN " + cFrom + " LIKE ? OR " + cTo + " LIKE ? THEN 0 ELSE 1 END, " + cFrom + " "
                        + "LIMIT " + limit,
                new String[]{contains, contains, starts, starts});
        while (c.moveToNext()) out.add(wordFrom(c));
        c.close();
        return out;
    }

    public long addWord(long topicId, String en, String am, String awn) {
        ContentValues v = new ContentValues();
        v.put("topic_id", topicId);
        v.put("kind", "W");
        v.put("english", en);
        v.put("amharic", am);
        v.put("awngi", awn);
        v.put("custom", 1);
        return getWritableDatabase().insert("words", null, v);
    }

    public void updateAwngi(long id, String awngi) {
        ContentValues v = new ContentValues();
        v.put("awngi", awngi);
        getWritableDatabase().update("words", v, "_id=?", new String[]{String.valueOf(id)});
    }

    public void deleteWord(long id) {
        getWritableDatabase().delete("words", "_id=? AND custom=1", new String[]{String.valueOf(id)});
    }

    public void setFavourite(long id, boolean fav) {
        ContentValues v = new ContentValues();
        v.put("fav", fav ? 1 : 0);
        getWritableDatabase().update("words", v, "_id=?", new String[]{String.valueOf(id)});
    }

    public void recordAnswer(long id, boolean ok) {
        getWritableDatabase().execSQL("UPDATE words SET "
                + (ok ? "correct=correct+1" : "wrong=wrong+1") + " WHERE _id=?", new Object[]{id});
    }

    // ---------- search history ----------
    public void addHistory(long wordId) {
        SQLiteDatabase db = getWritableDatabase();
        db.delete("history", "word_id=?", new String[]{String.valueOf(wordId)});
        ContentValues v = new ContentValues();
        v.put("word_id", wordId);
        v.put("taken_at", System.currentTimeMillis());
        db.insert("history", null, v);
    }

    public List<Word> getHistoryWords() {
        List<Word> out = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT w.* FROM history h JOIN words w ON w._id=h.word_id "
                        + "ORDER BY h.taken_at DESC LIMIT 100", null);
        while (c.moveToNext()) out.add(wordFrom(c));
        c.close();
        return out;
    }

    // ---------- quiz results ----------
    public void addResult(String topicName, int score, int total, String pair) {
        ContentValues v = new ContentValues();
        v.put("topic_name", topicName);
        v.put("score", score);
        v.put("total", total);
        v.put("taken_at", System.currentTimeMillis());
        v.put("pair", pair);
        getWritableDatabase().insert("results", null, v);
    }

    public List<String> getHistory() {
        List<String> out = new ArrayList<>();
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US);
        Cursor c = getReadableDatabase().query("results", null, null, null, null, null, "taken_at DESC");
        while (c.moveToNext()) {
            out.add(str(c, "topic_name") + "\n"
                    + num(c, "score") + " / " + num(c, "total") + "     "
                    + f.format(new Date(c.getLong(c.getColumnIndexOrThrow("taken_at")))) + "     "
                    + str(c, "pair"));
        }
        c.close();
        return out;
    }

    public int getBestPercent() {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT MAX(score*100/total) FROM results WHERE total>0", null);
        int v = 0;
        if (c.moveToFirst()) v = c.getInt(0);
        c.close();
        return v;
    }
}