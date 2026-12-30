# WordBook — English, Amharic & Awngi Language App

An offline-first Android language learning app (`com.example.lelaflash`) built with Java and SQLite for learning **English**, **Amharic (አማርኛ)**, and **Awngi** vocabulary.

## Features
- **3-Language Dictionary & Translation:** Translate and search between English, Amharic, and Awngi with per-language definitions, examples, and synonyms.
- **Voice & Audio Playback:** Bundled Amharic (`.aac`) and Awngi (`.m4a`) audio recordings plus `TextToSpeech` and voice search/answers using `RecognizerIntent`.
- **Visual Word Cards:** Word images displayed for key vocabulary items.
- **Flashcards & 2×2 Multiple-Choice Quiz:** Interactive flashcards, quiz with instant right/wrong feedback, and score history.
- **Share Score:** Implicit `ACTION_SEND` intent to share quiz results.
- **Daily Study Reminder:** `BroadcastReceiver` + `AlarmManager` daily notification reminder at **6:00 PM**.
- **Bilingual UI:** English (`values/strings.xml`) and Amharic (`values-am/strings.xml`) with Light/Dark theme toggle.

## Tech Stack
- **Language:** Java (Java 11, Android `minSdk 24`, `targetSdk 37`)
- **Storage:** Local SQLite database (works offline)
- **UI:** `ConstraintLayout`, Material Components, responsive `dp`/`sp` layouts

## Team Members
- **Yigermal Alemu** (`yigermalalemu192@gmail.com`) — Initial project setup and dictionary features
- **Addisu Aynie** (`addisuaynie14@gmail.com`) — Awngi voice audio and microphone permissions
- **Yohhans Melkamu** (`yonembelay@gmail.com`) — Word images and QuizActivity feedback
- **Snewerk Yasab** (`snewerkyasab2121@gmail.com`) — Explicit intents across study screens
- **Yalemtsehay Abebe** (`yalemtsehayabebe648@gmail.com`) — App layouts and button colors
- **Esubalew Agidew** (`esubalewagidew23@gmail.com`) — `ACTION_SEND` score sharing
