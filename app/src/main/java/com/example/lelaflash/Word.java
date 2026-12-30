package com.example.lelaflash;

import java.util.Locale;

/** One dictionary entry: three translations plus per-language meaning details. */
public class Word {
    public long id;
    public long topicId;
    public String kind = "W";          // W = word, P = phrase, V = verb
    public String english = "";
    public String amharic = "";
    public String awngi = "";
    public String pos = "";            // part of speech
    public String definition = "";
    public String example = "";        // example sentence in English
    public String synonyms = "";
    public String definitionAm = "";
    public String exampleAm = "";
    public String synonymsAm = "";
    public String definitionAwn = "";
    public String exampleAwn = "";
    public String synonymsAwn = "";
    public boolean custom;
    public boolean fav;
    public int correct;
    public int wrong;

    /** Text of this word in the given language (never null). */
    public String get(int lang) {
        String s = lang == Lang.EN ? english : lang == Lang.AM ? amharic : awngi;
        return s == null ? "" : s;
    }

    public String definition(int lang) {
        String s = lang == Lang.EN ? definition : lang == Lang.AM ? definitionAm : definitionAwn;
        return s == null ? "" : s;
    }

    public String example(int lang) {
        String s = lang == Lang.EN ? example : lang == Lang.AM ? exampleAm : exampleAwn;
        return s == null ? "" : s;
    }

    public String synonyms(int lang) {
        String s = lang == Lang.EN ? synonyms : lang == Lang.AM ? synonymsAm : synonymsAwn;
        return s == null ? "" : s;
    }

    /** File name used for recorded audio: "How are you?" -> "how_are_you". */
    public String audioKey() {
        String k = english == null ? "" : english.toLowerCase(Locale.ROOT);
        k = k.replaceAll("[^a-z0-9]+", "_").replaceAll("^_+|_+$", "");
        return k.isEmpty() ? "word_" + id : k;
    }
}