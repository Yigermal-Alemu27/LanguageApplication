package com.example.lelaflash;

import android.content.Intent;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Shows the topics. The "mode" extra decides which screen opens next. */
public class TopicListActivity extends BaseActivity {
    private final List<DBHelper.Topic> topics = new ArrayList<>();
    private final List<String> names = new ArrayList<>();
    private ArrayAdapter<String> adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_topics);

        final String mode = getIntent().getStringExtra("mode") == null
                ? "words" : getIntent().getStringExtra("mode");

        TextView title = findViewById(R.id.tvTitle);
        if (mode.equals("flash")) title.setText(R.string.title_flash_topics);
        else if (mode.equals("quiz")) title.setText(R.string.title_quiz_topics);
        else title.setText(R.string.title_topics);

        ListView lv = findViewById(R.id.lvTopics);
        adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, names);
        lv.setAdapter(adapter);
        lv.setOnItemClickListener((parent, view, position, id) -> {
            long topicId = position == 0 ? -1 : topics.get(position - 1).id;
            Class<?> target;
            if (mode.equals("flash")) target = FlashcardActivity.class;
            else if (mode.equals("quiz")) target = QuizActivity.class;
            else target = WordListActivity.class;

            Intent i = new Intent(this, target);
            i.putExtra("topicId", topicId);
            i.putExtra("topicName", names.get(position));
            startActivity(i);
        });

        App.runAsync(() -> {
            List<DBHelper.Topic> loaded = new DBHelper(this).getTopics();
            App.runOnMain(() -> {
                if (isFinishing() || isDestroyed()) return;
                topics.clear();
                topics.addAll(loaded);
                names.clear();
                names.add(getString(R.string.all_topics));
                for (DBHelper.Topic t : topics) names.add(t.name(this));
                adapter.notifyDataSetChanged();
            });
        });
    }
}
