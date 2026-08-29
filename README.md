# SalahLearn

An interactive, gamified app for learning **Salah** — the prayer — from
absolute zero: wudu, the positions, the recitations and the rulings, taught
step by step in the learner's own language.

Built with Flutter for **Android** and **Windows** (iOS scaffolding is in the
repo too).

---

## Status

This is the **foundation**: architecture, state management, routing,
localization with full RTL, local persistence, the gamification loop and a
working interactive quiz engine, with Unit 1 (Wudu) authored in Pashto and
English as real content.

What works end to end today:

- A Duolingo-style learning path with linear lesson unlocking
- Four interactive step types: teaching card, multiple choice, sentence /
  du'a reordering, and audio-visual matching
- Hearts, XP, levels and daily streaks, persisted across launches
- Pashto (RTL) and English, switchable at runtime
- Light and dark themes

---

## Architecture

**Clean Architecture, feature-first.** Each feature owns its own
`domain / data / presentation` layers; `core/` holds only what every feature
needs.

```
lib/
├── main.dart                  Bootstrap: open storage, load curriculum, inject
├── app.dart                   MaterialApp.router + theme + locale wiring
├── core/
│   ├── theme/                 Colours, typography, light & dark themes
│   ├── localization/          Supported languages, RTL helpers
│   ├── router/                go_router route table and route names
│   ├── providers/             Cross-feature providers (storage, settings)
│   ├── utils/                 Constants, SoundPlayer interface + audio impl
│   └── database/              Hive setup and the key/value storage layer
└── features/
    ├── curriculum/            Units, Lessons, Steps, Questions + loading
    ├── gamification/          Streaks, hearts, XP, levels
    ├── quiz_engine/           The interactive engine and its widgets
    ├── home/                  Dashboard and the learning path
    └── settings/              Language, theme, sound, reset
```

### Choices, and why

| Concern | Choice | Reasoning |
|---|---|---|
| State | **flutter_riverpod 3** | Compile-safe, no `BuildContext` needed, and trivially testable — the whole quiz engine is driven in tests with no widget tree. Less ceremony than BLoC for a state shape this small. |
| Routing | **go_router** | Declarative, deep-link ready, and its nested routes give a back stack that is always rooted at the learning path. |
| i18n | **easy_localization** | JSON files a translator can edit without touching Dart, plus runtime locale switching. |
| Content | **JSON assets, not Dart** | A curriculum author or translator adds a unit without a rebuild of the app's logic, and the same files can later be served from a backend by swapping one repository class. |
| Storage | **Hive (hive_ce)** | Fast, no native dependency on Windows. Values are stored as JSON strings so the project needs **no `build_runner` code generation** — `flutter pub get` and you're building. |

### Two ideas worth knowing

**Bootstrap injection.** `main()` opens storage and loads the curriculum
*before* `runApp`, then injects them as `ProviderScope` overrides. Every
downstream provider is therefore synchronous, and no screen renders a spinner
for data that was already on disk.

**Sealed questions.** `Question` is a sealed hierarchy, so `QuestionHost`'s
switch is exhaustive: adding a new question type is a compile error until it
has a renderer.

---

## Running it

```bash
flutter pub get
flutter run              # -d windows | -d <android device>
flutter test
flutter analyze
```

---

## Builds (GitHub Actions)

`.github/workflows/build.yml` runs on every branch push and on manual
dispatch. It gates on `dart format`, `flutter analyze --fatal-infos` and
`flutter test`, then builds in parallel:

| Job | Output | Artifact |
|---|---|---|
| Android | Universal APK | `salahlearn-android-apk` |
| Android | App Bundle (Play Store) | `salahlearn-android-aab` |
| Windows | Zipped x64 release build | `salahlearn-windows-x64` |

Download them from the **Artifacts** section of a finished run. The Windows
zip contains the whole runner directory — the `.exe` needs the Flutter DLLs
and `data/` folder beside it, so unzip it all and run the `.exe` from there.

Pushing a tag (`git tag v0.1.0 && git push origin v0.1.0`) additionally
attaches all three to a **draft** GitHub release; a human decides when it
goes public.

The Flutter version is pinned in the workflow's `env` block, so an upstream
SDK release cannot break the build on its own.

### Android signing

Without secrets the release APK is signed with **debug keys** — fine for
sideloading and testing, but Google Play will reject it. To sign properly,
add four repository secrets (*Settings → Secrets and variables → Actions*):

| Secret | Value |
|---|---|
| `ANDROID_KEYSTORE_BASE64` | `base64 -w0 upload-keystore.jks` |
| `ANDROID_KEYSTORE_PASSWORD` | Keystore password |
| `ANDROID_KEY_ALIAS` | Key alias |
| `ANDROID_KEY_PASSWORD` | Key password |

Generate a keystore with:

```bash
keytool -genkey -v -keystore upload-keystore.jks -keyalg RSA \
        -keysize 2048 -validity 10000 -alias upload
```

The workflow writes `android/key.properties` from those secrets and deletes
it (and the keystore) afterwards, whether the build succeeded or not. Both
files are git-ignored; **never commit them**. With no secrets set, the build
still succeeds and logs a warning saying the output is debug-signed.

To sign a local release build, create `android/key.properties` yourself with
the same four keys.

---

## Adding content

Lessons are data. To add a unit:

1. Write `assets/curriculum/unit_02_<name>.json`
2. List it in `assets/curriculum/index.json`

`test/curriculum_content_test.dart` validates every shipped unit — unique ids,
a Pashto *and* an English prompt on every question, and that each question is
actually answerable — so a typo in a `correct` id fails the test run rather
than reaching a learner.

### Question types

```jsonc
// Teaching card — no interaction, cannot be failed
{ "id": "s1", "type": "info",
  "prompt": { "ps": "…", "en": "…" },
  "body":   { "ps": "…", "en": "…" },
  "recitation": { "arabic": "بِسْمِ اللهِ", "transliteration": {…},
                  "translation": {…}, "audio": "assets/audio/x.mp3" } }

// Multiple choice
{ "id": "s2", "type": "mcq",
  "prompt": {…}, "correct": "o2",
  "options": [ { "id": "o1", "label": {…}, "arabic": "…" }, … ] }

// Sentence / du'a reordering
{ "id": "s3", "type": "reorder",
  "prompt": {…}, "correctOrder": ["t1","t2"],
  "tokens": [ { "id": "t1", "label": "أَشْهَدُ" }, … ] }

// Audio / visual matching
{ "id": "s4", "type": "match",
  "prompt": {…},
  "pairs": [ { "id": "p1", "left": {…}, "right": {…},
               "leftAudio": "…", "leftImage": "…" }, … ] }
```

Any text field accepts either a `{"ps": …, "en": …}` map or a bare string
(used for Arabic, which is the same in every language). Missing translations
fall back to English, then to whatever is present.

## Adding a language

1. Copy `assets/translations/en.json` to `<code>.json` and translate it
2. Add an `AppLanguage` entry in `lib/core/localization/supported_locales.dart`
3. Add the language's key to the content maps in the curriculum JSON

RTL is automatic — Flutter derives direction from the locale, so Pashto, Dari,
Urdu and Arabic lay out right-to-left with no per-screen handling.

---

## Not done yet

- **Audio and images.** The curriculum references `assets/audio/*.mp3`; the
  files are not in the repo. `AudioService` fails silently on a missing clip,
  so lessons work without them.
- **A bundled Naskh font.** Arabic currently renders with the platform font.
  Drop a Noto Naskh Arabic into `assets/fonts/`, uncomment the `fonts:` block
  in `pubspec.yaml` and set `AppTypography.arabicFontFamily`.
- Units beyond Wudu; Dari, Urdu and Arabic translations.
- Leaderboards, notifications, and any cloud sync.
