package com.example.lelaflash;

import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.List;

/** Lets the learner add their own words (stored in the same database). */
public class AddWordActivity extends BaseActivity {
    private static final String STATE_TOPIC_POS = "topic_pos";
    private final List<DBHelper.Topic> topics = new ArrayList<>();
    private final List<String> names = new ArrayList<>();
    private ArrayAdapter<String> adapter;
    private Spinner spTopic;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_word);

        final DBHelper db = new DBHelper(this);
        spTopic = findViewById(R.id.spTopic);
        adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, names);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spTopic.setAdapter(adapter);
        final int savedPos = savedInstanceState != null ? savedInstanceState.getInt(STATE_TOPIC_POS, 0) : 0;

        App.runAsync(() -> {
            List<DBHelper.Topic> loaded = db.getTopics();
            App.runOnMain(() -> {
                if (isFinishing() || isDestroyed()) return;
                topics.clear();
                topics.addAll(loaded);
                names.clear();
                for (DBHelper.Topic t : topics) names.add(t.name(this));
                adapter.notifyDataSetChanged();
                if (savedPos >= 0 && savedPos < names.size()) spTopic.setSelection(savedPos);
            });
        });

        final EditText etEn = findViewById(R.id.etEnglish);
        final EditText etAm = findViewById(R.id.etAmharic);
        final EditText etAwn = findViewById(R.id.etAwngi);

        findViewById(R.id.btnSave).setOnClickListener(v -> {
            String en = etEn.getText().toString().trim();
            String am = etAm.getText().toString().trim();
            String awn = etAwn.getText().toString().trim();
            int filled = (en.isEmpty() ? 0 : 1) + (am.isEmpty() ? 0 : 1) + (awn.isEmpty() ? 0 : 1);
            if (filled < 2) {
                Toast.makeText(this, R.string.need_two, Toast.LENGTH_SHORT).show();
                return;
            }
            if (topics.isEmpty()) return;
            long topicId = topics.get(spTopic.getSelectedItemPosition()).id;
            App.runAsync(() -> {
                db.addWord(topicId, en, am, awn);
                App.runOnMain(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    Toast.makeText(this, R.string.saved, Toast.LENGTH_SHORT).show();
                    etEn.setText("");
                    etAm.setText("");
                    etAwn.setText("");
                    etEn.requestFocus();
                });
            });
        });
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (spTopic != null) outState.putInt(STATE_TOPIC_POS, spTopic.getSelectedItemPosition());
    }
}
