package com.example.lelaflash;
import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.pm.PackageManager;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.MenuItem;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.appcompat.app.ActionBarDrawerToggle;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;

import com.google.android.material.navigation.NavigationView;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/** Dictionary home: search a word, see only that word with its meaning. Navigation drawer for the rest. */
public class MainActivity extends BaseActivity {
    private DrawerLayout drawer;
    private ActionBarDrawerToggle toggle;







    
    private Spinner spFrom, spTo;
    private EditText etSearch;
    private ListView lvSuggest;
    private View emptyState, scrollResult, rowExample;
    private TextView tvFrom, tvPos, tvTranslation, tvAll, tvExample, tvDefinition, tvSynonyms;
    private ImageView ivFav, ivRecFrom, ivRecTo, ivWordImage;

    private static final String STATE_WORD_ID = "current_word_id";
    private static final String STATE_PENDING_LANG = "pending_lang";

    private DBHelper db;
    private Speaker speaker;
    private int from, to;
    private Word current;
    private boolean suppress = false;
    private boolean pendingRecord = false;
    private int searchSeq = 0;
    private int imageSeq = 0;

    // voice recording of local-language words
    private final Recorder recorder = new Recorder();
    private ImageView recordingIcon, pendingIcon;
    private int pendingLang = -1;
    private final ActivityResultLauncher<String> micPermission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), this::onMicPermissionResult);
    private final ActivityResultLauncher<String> notifPermission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) enableDailyReminder();
                else Toast.makeText(this, R.string.notif_denied, Toast.LENGTH_LONG).show();
            });

    private final List<Word> suggestions = new ArrayList<>();
    private final List<String> suggestLines = new ArrayList<>();
    private ArrayAdapter<String> suggestAdapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        db = new DBHelper(this);
        speaker = new Speaker(this);
        from = Lang.getFrom(this);
        to = Lang.getTo(this);

        setupDrawer();
        bindViews();
        setupSpinners();
        setupSearch();
        setupResultButtons();
        if (savedInstanceState != null) {
            pendingLang = savedInstanceState.getInt(STATE_PENDING_LANG, -1);
        }
        long savedId = savedInstanceState != null ? savedInstanceState.getLong(STATE_WORD_ID, -1L) : -1L;
        if (!handleIntent(getIntent()) && savedId > 0) {
            loadWordById(savedId, false);
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (current != null) outState.putLong(STATE_WORD_ID, current.id);
        outState.putInt(STATE_PENDING_LANG, pendingLang);
    }

    @Override
    protected void onRestoreInstanceState(@NonNull Bundle savedInstanceState) {
        suppress = true;
        super.onRestoreInstanceState(savedInstanceState);
        suppress = false;
    }

    @Override
    protected void onNewIntent(@NonNull Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent);
    }

    /**
     * A list screen can open a word here with the "wordId" extra.
     */
    private boolean handleIntent(Intent intent) {
        long id = intent.getLongExtra("wordId", -1);
        if (id > 0) {
            loadWordById(id, true);
            intent.removeExtra("wordId");
            return true;
        }
        return false;
    }

    private void loadWordById(long id, boolean addHistory) {
        App.runAsync(() -> {
            Word w = db.getWord(id);
            App.runOnMain(() -> {
                if (w != null && !isFinishing() && !isDestroyed()) {
                    setSearchText(headword(w));
                    showWord(w, addHistory);
                    if (pendingRecord && pendingLang >= 0) {
                        pendingRecord = false;
                        ImageView icon = pendingLang == from ? ivRecFrom : ivRecTo;
                        if (icon != null) toggleRecord(pendingLang, icon);
                    }
                }
            });
        });
    }

    // ------------------------------------------------------------------ drawer
    private void setupDrawer() {
        drawer = findViewById(R.id.drawer);
        toggle = new ActionBarDrawerToggle(this, drawer, R.string.nav_open, R.string.nav_close);
        drawer.addDrawerListener(toggle);
        toggle.syncState();
        if (getSupportActionBar() != null) getSupportActionBar().setDisplayHomeAsUpEnabled(true);

        NavigationView nav = findViewById(R.id.navView);
        nav.setNavigationItemSelectedListener(item -> {
            drawer.closeDrawer(GravityCompat.START);
            onNav(item.getItemId());
            return true;
        });

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (drawer.isDrawerOpen(GravityCompat.START)) {
                    drawer.closeDrawer(GravityCompat.START);
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        return toggle.onOptionsItemSelected(item) || super.onOptionsItemSelected(item);
    }

    private void onNav(int id) {
        if (id == R.id.nav_home) {
            setSearchText("");
            current = null;
            clearWordImage();
            scrollResult.setVisibility(View.GONE);
            lvSuggest.setVisibility(View.GONE);
            emptyState.setVisibility(View.VISIBLE);
        } else if (id == R.id.nav_words_book) {
            openTopics("words");
        } else if (id == R.id.nav_history) {
            openList(R.string.menu_history, null, false, true);
        } else if (id == R.id.nav_favourites) {
            openList(R.string.menu_favourites, null, true, false);
        } else if (id == R.id.nav_phrases) {
            openList(R.string.menu_phrases, "P", false, false);
        } else if (id == R.id.nav_verbs) {
            openList(R.string.menu_verbs, "V", false, false);
        } else if (id == R.id.nav_flash) {
            openTopics("flash");
        } else if (id == R.id.nav_quiz) {
            openTopics("quiz");
        } else if (id == R.id.nav_scores) {
            startActivity(new Intent(this, HistoryActivity.class));
        } else if (id == R.id.nav_add) {
            startActivity(new Intent(this, AddWordActivity.class));
        } else if (id == R.id.nav_reminder) {
            toggleReminder();
        } else if (id == R.id.nav_language) {
            String tag = Lang.isAmharicUi(this) ? "en" : "am";
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag));
        } else if (id == R.id.nav_recordings) {
            openRecordings();
        } else if (id == R.id.nav_about) {
            new AlertDialog.Builder(this)
                    .setTitle(R.string.about_title)
                    .setMessage(R.string.about_text)
                    .setPositiveButton(R.string.ok, null)
                    .show();
        } else if (id == R.id.nav_exit) {
            finishAffinity();
        }
    }

    private void openTopics(String mode) {
        Intent i = new Intent(this, TopicListActivity.class);
        i.putExtra("mode", mode);
        startActivity(i);
    }

    private void openList(int titleRes, String kind, boolean favOnly, boolean history) {
        Intent i = new Intent(this, WordListActivity.class);
        i.putExtra("title", getString(titleRes));
        i.putExtra("kind", kind);
        i.putExtra("favOnly", favOnly);
        i.putExtra("history", history);
        i.putExtra("topicId", -1L);
        startActivity(i);
    }

    // ------------------------------------------------------------------ views
    private void bindViews() {
        spFrom = findViewById(R.id.spFrom);
        spTo = findViewById(R.id.spTo);
        etSearch = findViewById(R.id.etSearch);
        lvSuggest = findViewById(R.id.lvSuggest);
        emptyState = findViewById(R.id.emptyState);
        scrollResult = findViewById(R.id.scrollResult);
        rowExample = findViewById(R.id.rowExample);
        tvFrom = findViewById(R.id.tvFrom);
        tvPos = findViewById(R.id.tvPos);
        tvTranslation = findViewById(R.id.tvTranslation);
        tvAll = findViewById(R.id.tvAll);
        tvExample = findViewById(R.id.tvExample);
        tvDefinition = findViewById(R.id.tvDefinition);
        tvSynonyms = findViewById(R.id.tvSynonyms);
        ivFav = findViewById(R.id.ivFav);
        ivRecFrom = findViewById(R.id.ivRecFrom);
        ivRecTo = findViewById(R.id.ivRecTo);
        ivWordImage = findViewById(R.id.ivWordImage);
    }

    private ArrayAdapter<CharSequence> makeAdapter() {
        ArrayAdapter<CharSequence> a = ArrayAdapter.createFromResource(
                this, R.array.languages, android.R.layout.simple_spinner_item);
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        return a;
    }

    private void setupSpinners() {
        spFrom.setAdapter(makeAdapter());
        spTo.setAdapter(makeAdapter());
        spFrom.setSelection(from);
        spTo.setSelection(to);

        AdapterView.OnItemSelectedListener listener = new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                int f = spFrom.getSelectedItemPosition();
                int t = spTo.getSelectedItemPosition();
                if (f == t) {
                    t = (f + 1) % 3;
                    spTo.setSelection(t);
                    Toast.makeText(MainActivity.this, R.string.choose_different, Toast.LENGTH_SHORT).show();
                }
                Lang.setPair(MainActivity.this, f, t);
                from = f;
                to = t;
                if (current != null) showWord(current, false);
                else updateSuggestions();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        };
        spFrom.setOnItemSelectedListener(listener);
        spTo.setOnItemSelectedListener(listener);

        findViewById(R.id.btnSwap).setOnClickListener(v -> {
            int f = spFrom.getSelectedItemPosition();
            spFrom.setSelection(spTo.getSelectedItemPosition());
            spTo.setSelection(f);
        });
    }

    // ------------------------------------------------------------------ search
    private void setupSearch() {
        suggestAdapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, suggestLines);
        lvSuggest.setAdapter(suggestAdapter);
        lvSuggest.setOnItemClickListener((p, v, pos, id) -> {
            Word w = suggestions.get(pos);
            setSearchText(headword(w));
            showWord(w, true);
        });

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
                if (!suppress) updateSuggestions();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        etSearch.setOnEditorActionListener((v, actionId, event) -> {
            if (!suggestions.isEmpty()) {
                Word w = suggestions.get(0);
                setSearchText(headword(w));
                showWord(w, true);
            } else if (!etSearch.getText().toString().trim().isEmpty()) {
                Toast.makeText(this, R.string.not_found, Toast.LENGTH_LONG).show();
            }
            return true;
        });
    }

    private void updateSuggestions() {
        final String q = etSearch.getText().toString().trim();
        final int seq = ++searchSeq;
        final int fromLang = from;
        final int toLang = to;
        if (q.isEmpty()) {
            suggestions.clear();
            suggestLines.clear();
            suggestAdapter.notifyDataSetChanged();
            lvSuggest.setVisibility(View.GONE);
            return;
        }
        App.runAsync(() -> {
            List<Word> found = db.search(q, fromLang, toLang, 12);
            App.runOnMain(() -> {
                if (seq != searchSeq || isFinishing() || isDestroyed()) return;
                suggestions.clear();
                suggestLines.clear();
                suggestions.addAll(found);
                for (Word w : suggestions) {
                    String a = headword(w);
                    String b = w.get(to);
                    suggestLines.add(b.isEmpty() || b.equals(a) ? a : a + "   \u2014   " + b);
                }
                if (suggestions.isEmpty()) suggestLines.add(getString(R.string.not_found));
                suggestAdapter.notifyDataSetChanged();
                lvSuggest.setVisibility(View.VISIBLE);
            });
        });
    }

    private String headword(Word w) {
        String a = w.get(from);
        if (!a.isEmpty()) return a;
        if (!w.english.isEmpty()) return w.english;
        return w.amharic.isEmpty() ? w.awngi : w.amharic;
    }

    private void setSearchText(String s) {
        suppress = true;
        etSearch.setText(s);
        etSearch.setSelection(etSearch.getText().length());
        suppress = false;
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(etSearch.getWindowToken(), 0);
        etSearch.clearFocus();
    }

    // ------------------------------------------------------------------ result card
    private static String orDash(String s) {
        return s.isEmpty() ? "\u2014" : s;
    }

    private String translationLine(Word w, int lang) {
        if (lang == Lang.EN) return getString(R.string.hint_english) + ": " + orDash(w.english);
        if (lang == Lang.AM) return getString(R.string.hint_amharic) + ": " + orDash(w.amharic);
        String awn = w.awngi.isEmpty() ? "\u2014 (" + getString(R.string.not_added_yet) + ")" : w.awngi;
        return getString(R.string.hint_awngi) + ": " + awn;
    }

    private CharSequence labelled(String label, String text) {
        SpannableStringBuilder sb = new SpannableStringBuilder(label + ": " + text);
        int end = label.length() + 1;
        sb.setSpan(new StyleSpan(Typeface.BOLD), 0, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.setSpan(new ForegroundColorSpan(ContextCompat.getColor(this, R.color.text_accent)), 0, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return sb;
    }

    private void showWord(Word w, boolean addHistory) {
        current = w;
        if (addHistory) {
            final long wordId = w.id;
            App.runAsync(() -> db.addHistory(wordId));
        }
        lvSuggest.setVisibility(View.GONE);
        emptyState.setVisibility(View.GONE);
        scrollResult.setVisibility(View.VISIBLE);
        hideKeyboard();

        tvFrom.setText(headword(w));
        String tr = w.get(to);
        tvTranslation.setText(tr.isEmpty() ? "\u2014 (" + getString(R.string.not_added_yet) + ")" : tr);
        tvPos.setText(w.pos.isEmpty() ? "" : getString(R.string.pos_label, w.pos));
        ivFav.setImageResource(w.fav ? R.drawable.ic_heart : R.drawable.ic_heart_outline);

        String allLines = translationLine(w, from) + "\n" + translationLine(w, to);
        tvAll.setText(allLines);
        findViewById(R.id.btnEditAwngi).setVisibility(View.GONE);

        String ex = w.example(to);
        boolean hasEx = !ex.isEmpty();
        rowExample.setVisibility(hasEx ? View.VISIBLE : View.GONE);
        tvExample.setVisibility(hasEx ? View.VISIBLE : View.GONE);
        tvExample.setText(ex);

        String def = w.definition(to);
        tvDefinition.setVisibility(def.isEmpty() ? View.GONE : View.VISIBLE);
        tvDefinition.setText(def.isEmpty() ? "" : labelled(getString(R.string.definition_label), def));

        String syn = w.synonyms(to);
        tvSynonyms.setVisibility(syn.isEmpty() ? View.GONE : View.VISIBLE);
        tvSynonyms.setText(syn.isEmpty() ? "" : labelled(getString(R.string.synonyms_label), syn.replace(",", ", ")));

        loadWordImage(w);
    }

    private void loadWordImage(Word w) {
        final int seq = ++imageSeq;
        final String key = w.audioKey();
        final String desc = headword(w);
        clearWordImage();
        App.runAsync(() -> {
            Bitmap found = null;
            String base = "images/" + key;
            String[] exts = {".jpg", ".jpeg", ".png", ".webp"};
            for (String ext : exts) {
                try (InputStream is = getAssets().open(base + ext)) {
                    Bitmap bmp = BitmapFactory.decodeStream(is);
                    if (bmp != null) {
                        found = bmp;
                        break;
                    }
                } catch (Exception ignored) { }
            }
            final Bitmap result = found;
            App.runOnMain(() -> {
                if (seq != imageSeq || isFinishing() || isDestroyed()) return;
                if (result != null) {
                    ivWordImage.setImageBitmap(result);
                    ivWordImage.setContentDescription(desc);
                    ivWordImage.setVisibility(View.VISIBLE);
                } else {
                    clearWordImage();
                }
            });
        });
    }

    private void clearWordImage() {
        ivWordImage.setImageDrawable(null);
        ivWordImage.setContentDescription(null);
        ivWordImage.setVisibility(View.GONE);
    }

    private String summary() {
        String tr = current.get(to);
        return headword(current) + (tr.isEmpty() ? "" : " = " + tr);
    }

    private void copy(String text) {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("LeLa Flash", text));
        Toast.makeText(this, R.string.copied, Toast.LENGTH_SHORT).show();
    }

    private void share(String text) {
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_TEXT, text);
        try {
            startActivity(Intent.createChooser(send, getString(R.string.share)));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, R.string.no_share_app, Toast.LENGTH_LONG).show();
        }
    }

    private void setupResultButtons() {
        // tap the mic: start recording; tap again: stop and save. Long-press: delete the recording.
        ivRecFrom.setOnClickListener(v -> toggleRecord(from, ivRecFrom));
        ivRecTo.setOnClickListener(v -> toggleRecord(to, ivRecTo));
        ivRecFrom.setOnLongClickListener(v -> {
            confirmDelete(from);
            return true;
        });
        ivRecTo.setOnLongClickListener(v -> {
            confirmDelete(to);
            return true;
        });
        findViewById(R.id.ivSpeakFrom).setOnClickListener(v -> {
            if (current != null) speaker.speak(current, from);
        });
        findViewById(R.id.ivSpeakTo).setOnClickListener(v -> {
            if (current != null) speaker.speak(current, to);
        });
        ivFav.setOnClickListener(v -> {
            if (current == null) return;
            current.fav = !current.fav;
            final long id = current.id;
            final boolean fav = current.fav;
            App.runAsync(() -> db.setFavourite(id, fav));
            ivFav.setImageResource(current.fav ? R.drawable.ic_heart : R.drawable.ic_heart_outline);
            Toast.makeText(this, current.fav ? R.string.fav_added : R.string.fav_removed, Toast.LENGTH_SHORT).show();
        });
        findViewById(R.id.ivCopy).setOnClickListener(v -> {
            if (current != null) copy(summary());
        });
        findViewById(R.id.ivShare).setOnClickListener(v -> {
            if (current != null) share(summary());
        });
        findViewById(R.id.ivSpeakEx).setOnClickListener(v -> {
            if (current != null) speaker.speak(current.example(to), to);
        });
        findViewById(R.id.ivCopyEx).setOnClickListener(v -> {
            if (current != null) copy(current.example(to));
        });
        findViewById(R.id.btnEditAwngi).setOnClickListener(v -> editAwngi());

        findViewById(R.id.btnQuickFlash).setOnClickListener(v -> openTopics("flash"));
        findViewById(R.id.btnQuickQuiz).setOnClickListener(v -> openTopics("quiz"));
        findViewById(R.id.btnQuickBook).setOnClickListener(v -> openTopics("words"));
    }

    private void onMicPermissionResult(boolean granted) {
        if (granted) {
            if (current == null) {
                pendingRecord = true;
                return;
            }
            ImageView icon = pendingIcon != null ? pendingIcon
                    : (pendingLang == from ? ivRecFrom : ivRecTo);
            if (icon != null && pendingLang >= 0) toggleRecord(pendingLang, icon);
        } else {
            onMicPermissionDenied();
        }
    }

    private void toggleRecord(int lang, ImageView icon) {
        if (current == null) return;
        if (recorder.isRecording()) {
            finishRecording();
            return;
        }
        if (!hasMicPermission()) {
            pendingLang = lang;
            pendingIcon = icon;
            requestMicPermission(micPermission, R.string.mic_rationale_msg);
            return;
        }
        if (current.get(lang).isEmpty()) {
            Toast.makeText(this, R.string.rec_no_text, Toast.LENGTH_LONG).show();
            return;
        }
        try {
            recorder.start(this, current, lang, () -> runOnUiThread(this::finishRecording));
            recordingIcon = icon;
            icon.setImageResource(R.drawable.ic_stop);
            Toast.makeText(this, R.string.rec_start, Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, R.string.rec_failed, Toast.LENGTH_LONG).show();
        }
    }

    private void finishRecording() {
        if (!recorder.isRecording()) return;
        boolean ok = recorder.stop();
        if (recordingIcon != null) recordingIcon.setImageResource(R.drawable.ic_mic);
        Toast.makeText(this, ok ? R.string.rec_saved : R.string.rec_too_short, Toast.LENGTH_SHORT).show();
    }

    private void confirmDelete(final int lang) {
        if (current == null) return;
        if (!Recorder.exists(this, current, lang)) {
            Toast.makeText(this, R.string.no_rec_to_delete, Toast.LENGTH_SHORT).show();
            return;
        }
        final Word w = current;
        new AlertDialog.Builder(this)
                .setTitle(R.string.rec_delete_title)
                .setPositiveButton(R.string.rec_delete, (d, i) -> {
                    Recorder.delete(this, w, lang);
                    Toast.makeText(this, R.string.rec_deleted, Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void openRecordings() {
        Intent i = new Intent(this, WordListActivity.class);
        i.putExtra("title", getString(R.string.menu_recordings));
        i.putExtra("recordings", true);
        i.putExtra("topicId", -1L);
        startActivity(i);
    }

    private void toggleReminder() {
        if (ReminderReceiver.isEnabled(this)) {
            ReminderReceiver.setEnabled(this, false);
            Toast.makeText(this, R.string.reminder_off, Toast.LENGTH_SHORT).show();
            return;
        }
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            new AlertDialog.Builder(this)
                    .setTitle(R.string.notif_rationale_title)
                    .setMessage(R.string.notif_rationale_msg)
                    .setPositiveButton(R.string.allow, (d, w) -> notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS))
                    .setNegativeButton(R.string.cancel, null)
                    .show();
            return;
        }
        enableDailyReminder();
    }

    private void enableDailyReminder() {
        ReminderReceiver.setEnabled(this, true);
        ReminderReceiver.showEnabledNotification(this);
        Toast.makeText(this, R.string.reminder_on, Toast.LENGTH_LONG).show();
    }

    @Override
    protected void onPause() {
        super.onPause();
        finishRecording();
    }

    private void editAwngi() {
        if (current == null) return;
        final EditText et = new EditText(this);
        et.setText(current.awngi);
        et.setHint(R.string.hint_awngi);
        et.setSingleLine(true);

        int padH = Math.round(20 * getResources().getDisplayMetrics().density);
        int padTop = Math.round(10 * getResources().getDisplayMetrics().density);
        FrameLayout box = new FrameLayout(this);
        box.setPadding(padH, padTop, padH, 0);
        box.addView(et);

        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.edit_awngi_title, current.english))
                .setView(box)
                .setPositiveButton(R.string.save, (d, i) -> {
                    String t = et.getText().toString().trim();
                    final long id = current.id;
                    current.awngi = t;
                    App.runAsync(() -> db.updateAwngi(id, t));
                    showWord(current, false);
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (speaker != null) speaker.shutdown();
    }
}