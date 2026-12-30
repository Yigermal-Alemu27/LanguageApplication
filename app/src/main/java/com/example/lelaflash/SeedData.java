package com.example.lelaflash;

import android.content.ContentValues;
import android.content.Context;
import android.database.sqlite.SQLiteDatabase;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Map;

/** Loads the built-in vocabulary from assets/words.txt the first time the database is created. */
final class SeedData {
    private SeedData() {}

    private static long topic(SQLiteDatabase db, String en, String am) {
        ContentValues v = new ContentValues();
        v.put("name_en", en);
        v.put("name_am", am);
        return db.insert("topics", null, v);
    }

    private static String col(String[] p, int idx) {
        return idx < p.length ? p[idx].trim() : "";
    }

    static void load(SQLiteDatabase db, Context ctx) {
        Map<String, Long> topics = new HashMap<>();
        topics.put("Greetings", topic(db, "Greetings", "ሰላምታ"));
        topics.put("School", topic(db, "School", "ትምህርት ቤት"));
        topics.put("Market", topic(db, "Market", "ገበያ"));
        topics.put("Health", topic(db, "Health", "ጤና"));

        try (BufferedReader br = new BufferedReader(
                new InputStreamReader(ctx.getAssets().open("words.txt"), "UTF-8"))) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.replace("\uFEFF", "").trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                String[] p = line.split("\\|", -1);
                if (p.length < 9) continue;
                Long tid = topics.get(col(p, 1));
                ContentValues v = new ContentValues();
                v.put("kind", col(p, 0).toUpperCase());
                v.put("topic_id", tid == null ? 0 : tid);
                v.put("english", col(p, 2));
                v.put("amharic", col(p, 3));
                v.put("awngi", col(p, 4));
                v.put("pos", col(p, 5));
                v.put("definition", col(p, 6));
                v.put("example", col(p, 7));
                v.put("synonyms", col(p, 8));
                v.put("definition_am", col(p, 9));
                v.put("example_am", col(p, 10));
                v.put("synonyms_am", col(p, 11));
                v.put("definition_awn", col(p, 12));
                v.put("example_awn", col(p, 13));
                v.put("synonyms_awn", col(p, 14));
                v.put("custom", 0);
                db.insert("words", null, v);
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}