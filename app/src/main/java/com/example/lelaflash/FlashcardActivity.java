package com.example.lelaflash;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ObjectAnimator;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Flip flashcards + listen (TextToSpeech) + speak the answer (RecognizerIntent) + self-check. */
public class FlashcardActivity extends BaseActivity {
    private static final String STATE_WORD_IDS = "word_ids";
    private static final String STATE_INDEX = "index";
    private static final String STATE_KNOWN = "known";
    private static final String STATE_BACK = "showing_back";
    private static final String STATE_FINISHED = "finished";
    private static final String STATE_FEEDBACK = "feedback";
    private static final String STATE_FEEDBACK_COLOR = "feedback_color";

    @Override
    protected boolean showThemeToggle() { return false; }

    private final List<Word> words = new ArrayList<>();
    private int index = 0, known = 0, from, to;
    private boolean showingBack = false, finished = false, pendingSpeak = false;
    private String feedbackText = "";
    private int feedbackColor = Color.BLACK;

    private DBHelper db;
    private Speaker speaker;
    private View card;
    private TextView tvCard, tvProgress, tvFeedback, tvHint;
    private View btnKnew, btnNotYet;

    // Result of the speech-recognition implicit intent
    private final ActivityResultLauncher<Intent> speechLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    ArrayList<String> heard = result.getData()
                            .getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
                    checkSpoken(heard);
                }
            });
    private final ActivityResultLauncher<String> micPermission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) {
                    if (words.isEmpty()) pendingSpeak = true;
                    else launchSpeechRecognizer();
                } else {
                    onMicPermissionDenied();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_flashcard);

        db = new DBHelper(this);
        speaker = new Speaker(this);
        from = Lang.getFrom(this);
        to = Lang.getTo(this);
        long topicId = getIntent().getLongExtra("topicId", -1);
        boolean favOnly = getIntent().getBooleanExtra("favOnly", false);

        card = findViewById(R.id.card);
        tvCard = findViewById(R.id.tvCard);
        tvProgress = findViewById(R.id.tvProgress);
        tvFeedback = findViewById(R.id.tvFeedback);
        tvHint = findViewById(R.id.tvHint);
        btnKnew = findViewById(R.id.btnKnew);
        btnNotYet = findViewById(R.id.btnNotYet);
        card.setCameraDistance(8000f * getResources().getDisplayMetrics().density);

        card.setOnClickListener(v -> flip());
        findViewById(R.id.btnListen).setOnClickListener(v -> listen());
        findViewById(R.id.btnSpeak).setOnClickListener(v -> speak());
        btnKnew.setOnClickListener(v -> next(true));
        btnNotYet.setOnClickListener(v -> next(false));

        final long[] savedIds = savedInstanceState != null ? savedInstanceState.getLongArray(STATE_WORD_IDS) : null;
        if (savedInstanceState != null) {
            index = savedInstanceState.getInt(STATE_INDEX, 0);
            known = savedInstanceState.getInt(STATE_KNOWN, 0);
            showingBack = savedInstanceState.getBoolean(STATE_BACK, false);
            finished = savedInstanceState.getBoolean(STATE_FINISHED, false);
            feedbackText = savedInstanceState.getString(STATE_FEEDBACK, "");
            feedbackColor = savedInstanceState.getInt(STATE_FEEDBACK_COLOR, Color.BLACK);
        }

        App.runAsync(() -> {
            List<Word> all = db.getWords(topicId, favOnly);
            List<Word> loaded = new ArrayList<>();
            if (savedIds != null && savedIds.length > 0) {
                Map<Long, Word> byId = new HashMap<>();
                for (Word w : all) byId.put(w.id, w);
                for (long id : savedIds) {
                    Word w = byId.get(id);
                    if (w != null) loaded.add(w);
                }
            } else {
                for (Word w : all) {
                    if (!w.get(from).isEmpty() && !w.get(to).isEmpty()) loaded.add(w);
                }
                Collections.shuffle(loaded);
            }
            App.runOnMain(() -> {
                if (isFinishing() || isDestroyed()) return;
                words.clear();
                words.addAll(loaded);
                if (words.isEmpty()) {
                    Toast.makeText(this, R.string.no_words, Toast.LENGTH_LONG).show();
                    finish();
                    return;
                }
                if (finished) {
                    showFinished();
                } else {
                    if (index >= words.size()) index = 0;
                    showCard(false);
                    if (pendingSpeak) {
                        pendingSpeak = false;
                        launchSpeechRecognizer();
                    }
                }
            });
        });
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        long[] ids = new long[words.size()];
        for (int i = 0; i < words.size(); i++) ids[i] = words.get(i).id;
        outState.putLongArray(STATE_WORD_IDS, ids);
        outState.putInt(STATE_INDEX, index);
        outState.putInt(STATE_KNOWN, known);
        outState.putBoolean(STATE_BACK, showingBack);
        outState.putBoolean(STATE_FINISHED, finished);
        outState.putString(STATE_FEEDBACK, feedbackText);
        outState.putInt(STATE_FEEDBACK_COLOR, feedbackColor);
    }

    private void showCard(boolean resetState) {
        if (resetState) {
            showingBack = false;
            feedbackText = "";
        }
        Word w = words.get(index);
        tvCard.setText(showingBack ? w.get(to) : w.get(from));
        tvProgress.setText(getString(R.string.progress, index + 1, words.size()));
        tvFeedback.setTextColor(feedbackColor);
        tvFeedback.setText(feedbackText);
        tvHint.setVisibility(showingBack ? View.INVISIBLE : View.VISIBLE);
    }

    private void showFinished() {
        finished = true;
        tvProgress.setText(getString(R.string.progress, words.size(), words.size()));
        tvCard.setText(getString(R.string.flash_done, known, words.size()));
        tvFeedback.setText("");
        tvHint.setVisibility(View.INVISIBLE);
        btnKnew.setEnabled(false);
        btnNotYet.setEnabled(false);
    }

    /** Flip animation: rotate to 90 degrees, swap the text, rotate back from -90. */
    private void flip() {
        if (finished || words.isEmpty()) return;
        final boolean toBack = !showingBack;
        ObjectAnimator out = ObjectAnimator.ofFloat(card, "rotationY", 0f, 90f);
        final ObjectAnimator in = ObjectAnimator.ofFloat(card, "rotationY", -90f, 0f);
        out.setDuration(150);
        in.setDuration(150);
        out.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                showingBack = toBack;
                Word w = words.get(index);
                tvCard.setText(showingBack ? w.get(to) : w.get(from));
                tvHint.setVisibility(View.INVISIBLE);
                in.start();
            }
        });
        out.start();
    }

    private void listen() {
        if (finished || words.isEmpty()) return;
        Word w = words.get(index);
        speaker.speak(w, showingBack ? to : from);
    }

    private void speak() {
        if (finished || words.isEmpty()) return;
        String tag = Lang.tag(to);
        if (tag == null) {
            Toast.makeText(this, R.string.no_voice_awngi, Toast.LENGTH_LONG).show();
            if (!showingBack) flip();   // no recogniser: show the answer so the learner can self-check
            return;
        }
        if (!hasMicPermission()) {
            requestMicPermission(micPermission, R.string.speak_rationale_msg);
            return;
        }
        launchSpeechRecognizer();
    }

    private void launchSpeechRecognizer() {
        if (finished || words.isEmpty()) return;
        String tag = Lang.tag(to);
        if (tag == null) return;
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, tag);
        i.putExtra(RecognizerIntent.EXTRA_PROMPT, getString(R.string.speak_prompt));
        i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5);
        try {
            speechLauncher.launch(i);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, R.string.no_recognizer, Toast.LENGTH_LONG).show();
        }
    }

    private void checkSpoken(List<String> heard) {
        if (heard == null || heard.isEmpty() || words.isEmpty()) return;
        String target = norm(words.get(index).get(to));
        boolean ok = false;
        for (String h : heard) {
            if (norm(h).equals(target)) { ok = true; break; }
        }
        String best = heard.get(0);
        if (ok) {
            feedbackColor = Color.rgb(46, 125, 50);
            feedbackText = getString(R.string.heard, best) + "  \u2714 " + getString(R.string.correct_msg);
        } else {
            feedbackColor = Color.rgb(198, 40, 40);
            feedbackText = getString(R.string.heard, best) + "\n"
                    + getString(R.string.wrong_msg, words.get(index).get(to));
        }
        tvFeedback.setTextColor(feedbackColor);
        tvFeedback.setText(feedbackText);
    }

    private static String norm(String s) {
        return s == null ? "" : s.toLowerCase(Locale.ROOT).replaceAll("[\\p{Punct}\\s]+", " ").trim();
    }

    /** Self-check: the learner says whether they knew the word. */
    private void next(boolean knew) {
        if (finished || words.isEmpty()) return;
        final long wordId = words.get(index).id;
        App.runAsync(() -> db.recordAnswer(wordId, knew));
        if (knew) known++;
        index++;
        if (index >= words.size()) {
            showFinished();
        } else {
            showCard(true);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (speaker != null) speaker.shutdown();
    }
}
