package com.example.lelaflash;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.List;

/**
 * A list of words. Used for: one topic (Words Book), favourites, important phrases,
 * commonly used verbs and search history. Tap a word to see its meaning on the home screen.
 */
public class WordListActivity extends BaseActivity {
    private DBHelper db;
    private long topicId;
    private String topicName, kind;
    private boolean favOnly, history, topicMode, recMode;
    private int from, to;

    private final List<Word> all = new ArrayList<>();
    private final List<Word> shown = new ArrayList<>();
    private final List<String> lines = new ArrayList<>();
    private ArrayAdapter<String> adapter;
    private EditText etSearch;
    private TextView tvEmpty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_words);

        db = new DBHelper(this);
        String title = getIntent().getStringExtra("title");
        topicMode = (title == null);
        topicId = getIntent().getLongExtra("topicId", -1);
        topicName = getIntent().getStringExtra("topicName");
        kind = getIntent().getStringExtra("kind");
        favOnly = getIntent().getBooleanExtra("favOnly", false);
        history = getIntent().getBooleanExtra("history", false);
        recMode = getIntent().getBooleanExtra("recordings", false);
        setTitle(title != null ? title : topicName);

        findViewById(R.id.bottomBar).setVisibility(topicMode ? View.VISIBLE : View.GONE);

        etSearch = findViewById(R.id.etSearch);
        tvEmpty = findViewById(R.id.tvEmpty);
        ListView lv = findViewById(R.id.lvWords);
        adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, lines);
        lv.setAdapter(adapter);

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { refresh(); }
            @Override public void afterTextChanged(Editable s) { }
        });

        // Tap: open the word (with its meaning) on the dictionary home screen
        lv.setOnItemClickListener((p, v, pos, id) -> {
            Intent i = new Intent(this, MainActivity.class);
            i.putExtra("wordId", shown.get(pos).id);
            i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(i);
        });
        lv.setOnItemLongClickListener((p, v, pos, id) -> {
            showOptions(shown.get(pos));
            return true;
        });

        findViewById(R.id.btnFlash).setOnClickListener(v -> start(FlashcardActivity.class, false));
        findViewById(R.id.btnFav).setOnClickListener(v -> start(FlashcardActivity.class, true));
        findViewById(R.id.btnQuiz).setOnClickListener(v -> start(QuizActivity.class, false));
    }

    @Override
    protected void onResume() {
        super.onResume();
        from = Lang.getFrom(this);
        to = Lang.getTo(this);
        App.runAsync(() -> {
            List<Word> loaded = history ? db.getHistoryWords() : db.getWords(topicId, favOnly, kind);
            App.runOnMain(() -> {
                if (isFinishing() || isDestroyed()) return;
                all.clear();
                all.addAll(loaded);
                refresh();
            });
        });
    }

    private void start(Class<?> cls, boolean favOnlyFlag) {
        Intent i = new Intent(this, cls);
        i.putExtra("topicId", topicId);
        i.putExtra("topicName", topicName);
        i.putExtra("favOnly", favOnlyFlag);
        startActivity(i);
    }

    private void refresh() {
        String q = etSearch.getText().toString().trim().toLowerCase();
        shown.clear();
        lines.clear();
        for (Word w : all) {
            if (recMode) {
                if (!q.isEmpty() && !(w.english + " " + w.amharic + " " + w.awngi).toLowerCase().contains(q)) continue;
                shown.add(w);
                lines.add(w.english + "     AM " + (Recorder.hasRecording(this, w, Lang.AM) ? "\u2714" : "\u2718")
                        + "     AWN " + (Recorder.hasRecording(this, w, Lang.AWN) ? "\u2714" : "\u2718"));
                continue;
            }
            String a = w.get(from), b = w.get(to);
            if (a.isEmpty() && b.isEmpty()) continue;
            if (!q.isEmpty() && !(w.english + " " + w.amharic + " " + w.awngi).toLowerCase().contains(q)) continue;
            shown.add(w);
            lines.add((w.fav ? "\u2605 " : "") + (a.isEmpty() ? "\u2014" : a)
                    + "   \u2192   " + (b.isEmpty() ? "\u2014" : b));
        }
        adapter.notifyDataSetChanged();
        if (lines.isEmpty()) {
            tvEmpty.setText(history ? R.string.history_empty : favOnly ? R.string.fav_empty : R.string.list_empty);
            tvEmpty.setVisibility(View.VISIBLE);
        } else {
            tvEmpty.setVisibility(View.GONE);
        }
    }

    private void showOptions(final Word w) {
        final List<String> items = new ArrayList<>();
        items.add(getString(w.fav ? R.string.fav_remove : R.string.fav_add));
        if (w.custom) items.add(getString(R.string.delete_word));
        new AlertDialog.Builder(this)
                .setItems(items.toArray(new String[0]), (d, which) -> {
                    if (which == 0) {
                        final boolean nextFav = !w.fav;
                        w.fav = nextFav;
                        App.runAsync(() -> db.setFavourite(w.id, nextFav));
                        if (favOnly && !w.fav) all.remove(w);
                    } else {
                        App.runAsync(() -> db.deleteWord(w.id));
                        all.remove(w);
                        Toast.makeText(this, R.string.deleted, Toast.LENGTH_SHORT).show();
                    }
                    refresh();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }
}
