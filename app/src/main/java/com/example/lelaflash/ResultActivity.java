package com.example.lelaflash;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

/** Shows the quiz score and shares it with an implicit ACTION_SEND intent. */
public class ResultActivity extends BaseActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_result);

        final int score = getIntent().getIntExtra("score", 0);
        final int total = getIntent().getIntExtra("total", 0);
        final long topicId = getIntent().getLongExtra("topicId", -1);
        final String topicName = getIntent().getStringExtra("topicName") == null
                ? "" : getIntent().getStringExtra("topicName");

        ((TextView) findViewById(R.id.tvScore)).setText(getString(R.string.score_fmt, score, total));

        int percent = total == 0 ? 0 : score * 100 / total;
        int msg = percent >= 80 ? R.string.msg_great : percent >= 50 ? R.string.msg_good : R.string.msg_keep;
        ((TextView) findViewById(R.id.tvMessage)).setText(msg);

        // Implicit intent: any app that can send text (WhatsApp, Telegram, SMS, e-mail...) will respond
        findViewById(R.id.btnShare).setOnClickListener(v -> {
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("text/plain");
            send.putExtra(Intent.EXTRA_TEXT, getString(R.string.share_text, score, total, topicName));
            try {
                startActivity(Intent.createChooser(send, getString(R.string.share)));
            } catch (ActivityNotFoundException e) {
                Toast.makeText(this, R.string.no_share_app, Toast.LENGTH_LONG).show();
            }
        });

        findViewById(R.id.btnAgain).setOnClickListener(v -> {
            Intent i = new Intent(this, QuizActivity.class);
            i.putExtra("topicId", topicId);
            i.putExtra("topicName", topicName);
            startActivity(i);
            finish();
        });

        findViewById(R.id.btnHistory).setOnClickListener(v ->
                startActivity(new Intent(this, HistoryActivity.class)));

        findViewById(R.id.btnHome).setOnClickListener(v -> {
            Intent i = new Intent(this, MainActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(i);
            finish();
        });
    }
}
