package com.example.lelaflash;

import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Past quiz scores stored in the database. */
public class HistoryActivity extends BaseActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_history);

        TextView tvBest = findViewById(R.id.tvBest);
        TextView tvEmpty = findViewById(R.id.tvEmpty);
        ListView lv = findViewById(R.id.lvHistory);
        final List<String> items = new ArrayList<>();
        final ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, items);
        lv.setAdapter(adapter);

        App.runAsync(() -> {
            DBHelper db = new DBHelper(this);
            List<String> loaded = db.getHistory();
            int best = loaded.isEmpty() ? 0 : db.getBestPercent();
            App.runOnMain(() -> {
                if (isFinishing() || isDestroyed()) return;
                items.clear();
                items.addAll(loaded);
                adapter.notifyDataSetChanged();
                if (items.isEmpty()) {
                    tvEmpty.setVisibility(View.VISIBLE);
                    tvBest.setVisibility(View.GONE);
                } else {
                    tvEmpty.setVisibility(View.GONE);
                    tvBest.setVisibility(View.VISIBLE);
                    tvBest.setText(getString(R.string.best_score, best));
                }
            });
        });
    }
}
