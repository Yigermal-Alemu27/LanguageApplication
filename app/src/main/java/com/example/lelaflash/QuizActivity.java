package com.example.lelaflash;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.drawable.DrawableCompat;
import androidx.core.view.ViewCompat;

import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Multiple-choice quiz. Saves the score and opens the result screen. */
public class QuizActivity extends BaseActivity {
    private static final String STATE_QUESTION_IDS = "question_ids";
    private static final String STATE_OPTIONS = "option_texts";
    private static final String STATE_IDX = "idx";
    private static final String STATE_SCORE = "score";
    private static final String STATE_ANSWERED = "answered";
    private static final String STATE_CHOSEN = "chosen_idx";

    private static final int COLOR_CORRECT = Color.rgb(46, 125, 50);
    private static final int COLOR_WRONG = Color.rgb(198, 40, 40);

    @Override
    protected boolean showThemeToggle() { return false; }

    private static final int MAX_QUESTIONS = 10;

    private final List<Word> questions = new ArrayList<>();
    private final List<Word> pool = new ArrayList<>();
    private final ArrayList<String> currentOptions = new ArrayList<>();
    private final MaterialButton[] opts = new MaterialButton[4];
    private final Handler handler = new Handler(Looper.getMainLooper());

    private DBHelper db;
    private Speaker speaker;
    private TextView tvProgress, tvWord, tvFeedback;
    private int defaultColor;
    private int idx = 0, score = 0, from, to, chosenIndex = -1;
    private boolean answered = false;
    private long topicId;
    private String topicName;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_quiz);

        db = new DBHelper(this);
        speaker = new Speaker(this);
        from = Lang.getFrom(this);
        to = Lang.getTo(this);
        topicId = getIntent().getLongExtra("topicId", -1);
        topicName = getIntent().getStringExtra("topicName");

        tvProgress = findViewById(R.id.tvProgress);
        tvWord = findViewById(R.id.tvWord);
        tvFeedback = findViewById(R.id.tvFeedback);
        defaultColor = ContextCompat.getColor(this, R.color.primary);

        int[] ids = {R.id.opt0, R.id.opt1, R.id.opt2, R.id.opt3};
        for (int i = 0; i < 4; i++) {
            opts[i] = findViewById(ids[i]);
            final int optionIdx = i;
            opts[i].setOnClickListener(v -> answer(optionIdx));
        }
        findViewById(R.id.btnListen).setOnClickListener(v -> {
            if (idx < questions.size()) speaker.speak(questions.get(idx), from);
        });

        final long[] savedIds = savedInstanceState != null ? savedInstanceState.getLongArray(STATE_QUESTION_IDS) : null;
        final ArrayList<String> savedOpts = savedInstanceState != null
                ? savedInstanceState.getStringArrayList(STATE_OPTIONS) : null;
        if (savedInstanceState != null) {
            idx = savedInstanceState.getInt(STATE_IDX, 0);
            score = savedInstanceState.getInt(STATE_SCORE, 0);
            answered = savedInstanceState.getBoolean(STATE_ANSWERED, false);
            chosenIndex = savedInstanceState.getInt(STATE_CHOSEN, -1);
        }

        App.runAsync(() -> {
            List<Word> allWords = db.getWords(-1, false);
            List<Word> loadedPool = new ArrayList<>();
            for (Word w : allWords) {
                if (!w.get(from).isEmpty() && !w.get(to).isEmpty()) loadedPool.add(w);
            }
            List<Word> loadedQuestions = new ArrayList<>();
            if (savedIds != null && savedIds.length > 0) {
                Map<Long, Word> byId = new HashMap<>();
                for (Word w : loadedPool) byId.put(w.id, w);
                for (long id : savedIds) {
                    Word w = byId.get(id);
                    if (w != null) loadedQuestions.add(w);
                }
            } else {
                for (Word w : loadedPool) {
                    if (topicId <= 0 || w.topicId == topicId) loadedQuestions.add(w);
                }
                Collections.shuffle(loadedQuestions);
                while (loadedQuestions.size() > MAX_QUESTIONS) {
                    loadedQuestions.remove(loadedQuestions.size() - 1);
                }
            }

            App.runOnMain(() -> {
                if (isFinishing() || isDestroyed()) return;
                pool.clear();
                pool.addAll(loadedPool);
                questions.clear();
                questions.addAll(loadedQuestions);
                if (questions.isEmpty() || pool.size() < 2) {
                    Toast.makeText(this, R.string.no_words, Toast.LENGTH_LONG).show();
                    finish();
                    return;
                }
                if (idx >= questions.size()) idx = 0;
                if (savedOpts != null && !savedOpts.isEmpty()) {
                    currentOptions.clear();
                    currentOptions.addAll(savedOpts);
                    bindCurrentQuestion();
                    if (answered && chosenIndex >= 0 && chosenIndex < opts.length) {
                        applyAnswerVisuals(chosenIndex);
                        scheduleAdvance();
                    }
                } else {
                    loadQuestion();
                }
            });
        });
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        long[] ids = new long[questions.size()];
        for (int i = 0; i < questions.size(); i++) ids[i] = questions.get(i).id;
        outState.putLongArray(STATE_QUESTION_IDS, ids);
        outState.putStringArrayList(STATE_OPTIONS, new ArrayList<>(currentOptions));
        outState.putInt(STATE_IDX, idx);
        outState.putInt(STATE_SCORE, score);
        outState.putBoolean(STATE_ANSWERED, answered);
        outState.putInt(STATE_CHOSEN, chosenIndex);
    }

    private void loadQuestion() {
        Word q = questions.get(idx);
        answered = false;
        chosenIndex = -1;

        String correct = q.get(to);
        currentOptions.clear();
        currentOptions.add(correct);
        List<Word> others = new ArrayList<>(pool);
        Collections.shuffle(others);
        for (Word w : others) {
            if (currentOptions.size() >= 4) break;
            String t = w.get(to);
            if (!currentOptions.contains(t)) currentOptions.add(t);
        }
        Collections.shuffle(currentOptions);
        bindCurrentQuestion();
    }

    private void bindCurrentQuestion() {
        Word q = questions.get(idx);
        tvProgress.setText(getString(R.string.question_of, idx + 1, questions.size()));
        tvWord.setText(q.get(from));
        tvFeedback.setText("");
        tvFeedback.setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, null, null);

        for (int i = 0; i < 4; i++) {
            if (i < currentOptions.size()) {
                opts[i].setVisibility(View.VISIBLE);
                opts[i].setText(currentOptions.get(i));
                opts[i].setEnabled(true);
                opts[i].setIcon(null);
                opts[i].setTextColor(Color.WHITE);
                ViewCompat.setBackgroundTintList(opts[i], ColorStateList.valueOf(defaultColor));
            } else {
                opts[i].setVisibility(View.GONE);
            }
        }
    }

    private void answer(int optionIdx) {
        if (answered || idx >= questions.size()) return;
        answered = true;
        chosenIndex = optionIdx;
        Word q = questions.get(idx);
        boolean ok = opts[optionIdx].getText().toString().equals(q.get(to));
        if (ok) score++;
        final long wordId = q.id;
        App.runAsync(() -> db.recordAnswer(wordId, ok));

        applyAnswerVisuals(optionIdx);
        scheduleAdvance();
    }

    private void applyAnswerVisuals(int optionIdx) {
        Word q = questions.get(idx);
        String correct = q.get(to);
        MaterialButton chosen = opts[optionIdx];
        boolean ok = chosen.getText().toString().equals(correct);

        for (MaterialButton b : opts) {
            b.setEnabled(false);
            if (b.getText().toString().equals(correct)) {
                tint(b, COLOR_CORRECT);
                b.setIconResource(R.drawable.ic_check);
                b.setIconTint(ColorStateList.valueOf(Color.WHITE));
            }
        }
        if (!ok) {
            tint(chosen, COLOR_WRONG);
            chosen.setIconResource(R.drawable.ic_wrong);
            chosen.setIconTint(ColorStateList.valueOf(Color.WHITE));
        }

        int color = ok ? COLOR_CORRECT : COLOR_WRONG;
        tvFeedback.setTextColor(color);
        tvFeedback.setText(ok ? getString(R.string.correct) : getString(R.string.wrong, correct));

        Drawable icon = ContextCompat.getDrawable(this, ok ? R.drawable.ic_check : R.drawable.ic_wrong);
        if (icon != null) {
            icon = DrawableCompat.wrap(icon.mutate());
            DrawableCompat.setTint(icon, color);
            tvFeedback.setCompoundDrawablesRelativeWithIntrinsicBounds(icon, null, null, null);
        }
    }

    private void scheduleAdvance() {
        handler.postDelayed(() -> {
            idx++;
            if (idx < questions.size()) loadQuestion();
            else finishQuiz();
        }, 1200);
    }

    private void tint(MaterialButton b, int color) {
        ViewCompat.setBackgroundTintList(b, ColorStateList.valueOf(color));
    }

    private void finishQuiz() {
        final String tName = topicName == null ? "" : topicName;
        final int total = questions.size();
        final String pair = Lang.shortName(from) + " \u2192 " + Lang.shortName(to);
        App.runAsync(() -> db.addResult(tName, score, total, pair));

        Intent i = new Intent(this, ResultActivity.class);
        i.putExtra("score", score);
        i.putExtra("total", total);
        i.putExtra("topicId", topicId);
        i.putExtra("topicName", topicName);
        startActivity(i);
        finish();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacksAndMessages(null);
        if (speaker != null) speaker.shutdown();
    }
}
