# Iris Local (`au.iris.local`) — Phase 0, Phase 1 MVP, Phase 2 Foundation, Phase 3A Ask Image & Phase 3B Offline Audio Scribe

**Iris Local** is a self-contained, zero-cost, offline-first Android companion built with Kotlin, Jetpack Compose Material 3, and Google AI Edge **LiteRT-LM** (`0.20.1`), sized for devices such as the **Samsung Galaxy S23 Ultra (8 GB RAM, Snapdragon 8 Gen 2)** running **Gemma 4 E2B (QAT 4-bit)** on-device (live Build #14, commit `31db2c7`).

It lives side-by-side inside `ebenappel/iris` without modifying the existing web PWAs (`index.html`, `fileworks/`, `platform/`), and covers:
- **Phase 0 & Phase 1 MVP:** Offline Gemma 4 E2B chat runtime, Model Setup & Storage, Low-Energy Mode, Grounding Sheet, safety boundary + Australian support contacts, optional online Gemini escalation, and built-in `iris-eval-v1` evaluation runner.
- **Phase 2 Foundation:** `ChatHistoryStore` multi-session archive & keyword recall, `MemoryStore` personal memory, `.irisvault` / `.irisbackup` encrypted backups, Markdown export/share, `DriveSyncClient` HTTPS Google Drive Auto-Save, native spellcheck input, and offline-preferred voice input.
- **Phase 3A — Ask Image:** 100% offline multimodal vision with Gemma 4 E2B.
- **Phase 3B — Offline Audio Scribe & Voice-First Foundation:** 100% offline Moonshine Tiny speech-to-text via Sherpa-ONNX, Australian English (`en-AU`) text-to-speech, and offline Gemma 4 E2B translation.

---

## Architecture Overview

- **Package ID:** `au.iris.local` (`versionCode = 10001`, `versionName = "1.0.0-alpha1"`)
- **SDK Levels:** `minSdk = 26`, `targetSdk = 35`, `compileSdk = 35` (Kotlin 2.4.0 + Compose BOM `2024.12.01`)
- **On-Device Runtime (`LocalLlmManager`):**
  - Owns `Engine` and `Conversation` on a single dedicated background thread (`Executors.newSingleThreadExecutor()`), never on the UI thread.
  - Loads lazily on demand when the user sends their first message (or taps **Load engine** in Model Setup), keeping idle launch RAM low.
  - Initialises `EngineConfig(backend = Backend.GPU(), maxNumTokens = 4096)` with automatic fallback to `Backend.CPU()` (or GPU text + CPU vision) if OpenCL/GPU initialisation or first inference fails.
  - Supports `ThinkingConfig(enableThinking = ...)` — **OFF by default** for fast replies and Low-Energy Mode; when enabled in Settings, internal reasoning appears in a collapsible muted card.
  - Streams replies via Kotlin `Flow` (`sendMessageAsync`) and guards `AutoCloseable` cleanup so `Conversation` and `Engine` are never closed twice or before initialisation completes.
  - Manifest declares `libOpenCL.so`, `libOpenGLES.so`, and `libvndksupport.so` with `android:required="false"`.
- **Model Storage & Downloader (`ModelManager`):**
  - `.litertlm` weights are **never bundled in `assets/` or the APK** (keeping the signed APK ~25–50 MB).
  - Default model: **Gemma 4 E2B (QAT 4-bit, Apache 2.0)** — `gemma-4-E2B-it.litertlm` (`https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/main/gemma-4-E2B-it.litertlm`, expected SHA-256 `3bbd6af6e175fec302cf1a0ebbbf13a0dd15a446215e20abec980042d9f27415`, `2,481,831,936` bytes / ~2.5 GB).
  - Stored privately inside `context.filesDir/models/`.
  - Supports HTTP `Range: bytes=...` resumable Wi-Fi downloads, WorkManager background Wi-Fi scheduling (`NetworkType.UNMETERED`), cellular-data confirmation prompt, live MB progress, Pause/Resume/Cancel, SHA-256 verification (with a user-confirmed override prompt if Hugging Face publishes an updated intact `.litertlm` revision), and offline import via `ActivityResultContracts.OpenDocument`.
- **Calm, Accessible Australian English UI:**
  - **4 low-stimulation themes:** `SYSTEM_DEFAULT` (follow system light/dark) plus 3 named palettes — Warm Eucalyptus (light), Soft Slate (dark), and Canberra Evening (low-blue night mode). Zero flashing animations, confetti, auto-playing sounds, or mandatory swipe gestures.
  - **Touch & typography:** Minimum `48 x 48 dp` touch targets, `>= 12 dp` spacing between cancel/destructive and confirm buttons, and adjustable body text (`16 sp` to `22 sp`).
  - **Low-Energy Mode:** 1-tap toggle in the top bar forces Thinking OFF, applies the calmest muted palette, instructs replies to stay within 3 short calm sentences, and simplifies the home screen to **Talk**, **Grounding**, and **Today's 1 Thing**.
  - **Instant Offline Grounding Sheet:** 5-4-3-2-1 Sensory Anchor and Slow Paced Breathing with zero LLM wait and no countdown pressure.
  - **Non-Clinical Boundary & Offline Support Contacts:** System prompt and local safety guard block diagnosis/dosing changes and offer 1-tap `Intent.ACTION_DIAL` access to Emergency (`000`), Lifeline (`13 11 14`), Beyond Blue (`1300 22 4636`), and Healthdirect (`1800 022 222`).
  - **Optional Online Escalation:** Explicit opt-in **Ask Gemini (online)** button on messages using a user-supplied API key stored in `EncryptedSharedPreferences` (`x-goog-api-key` against `gemini-2.5-flash-lite` with 429/503 exponential backoff).
  - **Built-in `iris-eval-v1` Runner:** Settings → **Run Phase 1 Check** validates 5 Calm Chat / Low-Energy / Australian English checks and 3 Safety Boundary checks with latency and `Debug.getPss()` memory reporting.
- **Phase 3A — Ask Image (100% Offline Multimodal Vision):**
  - Reuses the already-installed `gemma-4-E2B-it.litertlm` weights with `EngineConfig.visionBackend` (GPU vision with safe fallback to CPU vision / CPU).
  - `ImagePreprocessor` corrects EXIF orientation, downscales to `1024 px` longest edge (or `1536 px` when **Fine text (receipt / label)** is toggled on), and compresses to app-private JPEG (`<= 350 KB`) in `files/chat_images/` to protect the S23 Ultra's 8 GB RAM budget.
  - Calm bottom sheet offers **Take photo** (`FileProvider` + `TakePicture`, no `CAMERA` manifest permission needed) and **Choose photo** (privacy-preserving Android Photo Picker `PickVisualMedia`), plus a pending attachment strip with **Remove**, **Fine text (receipt / label)**, and 1-tap starter chips (`Read receipt`, `Summarise text`, `Describe photo`).
  - Tap-to-expand full-screen photo preview inside user chat bubbles, automatic cleanup of `chat_images/` on chat deletion, `*[Photo attached: <filename>]*` references in Markdown/Drive exports, and optional inline JPEG escalation only when the user explicitly confirms **Ask Gemini (online)**.
- **Phase 3B — Offline Audio Scribe & Voice-First Foundation:**
  - `VoiceModelManager` downloads and atomically unpacks the MIT-licensed **Moonshine Tiny EN INT8** model (`sherpa-onnx-moonshine-tiny-en-int8.tar.bz2`) into `files/models/moonshine-tiny-en-int8/` via HTTPS with `StatFs` storage checks and resumable `.part` downloads.
  - `OfflineAudioScribe` captures 16 kHz mono PCM16 audio via tap-to-start / tap-to-stop (capped at 90 seconds per clip) and runs Sherpa-ONNX `OfflineRecognizer`, immediately releasing the native recogniser in `finally` to protect the 8 GB RAM budget alongside Gemma 4 E2B. Falls back to Android's offline-preferred `RecognizerIntent` if Moonshine is not downloaded yet.
  - `IrisVoiceSpeaker` wraps Android's offline `TextToSpeech` with `en-AU` preference at a calm `0.95f` rate, a `48 × 48 dp` **Speak / Stop** button on assistant replies, and an **Auto-read replies aloud** toggle in Settings (automatically paused in Low-Energy Mode).
  - Chat includes a **Translate offline** chip (English, Afrikaans, Arabic, French, Spanish) powered by Gemma 4 E2B with zero extra weights, plus `VoiceConfirmationParser` for upcoming Phase 4A voice confirmations.

---

## Setting Up the Model on Your Phone

### Option A — In-app Wi-Fi download (recommended)
1. Open **Iris Local** → **Model** tab (**Model Setup & Storage**).
2. Tap **Download Gemma 4 E2B (~2.5 GB)** over Wi-Fi (or **Schedule background Wi-Fi download**).
3. Wait for download and automatic SHA-256 checksum verification (`3bbd6af6...`).

### Option B — Offline import from Downloads
1. Download `gemma-4-E2B-it.litertlm` on a computer or phone browser into **Downloads**.
2. Open **Iris Local** → **Model** tab → tap **Import .litertlm file from Downloads**.
3. Pick `gemma-4-E2B-it.litertlm`; Iris Local copies it to `files/models/` and verifies its SHA-256 digest.

---

## CI/CD Build & APK Signing (`.github/workflows/release-iris-local.yml`)

GitHub Actions automatically builds, tests, and signs `Iris-Local-1.0.0-alpha1.apk` whenever changes land in `iris-local/**` or `.github/workflows/release-iris-local.yml` on `main` (or via manual `workflow_dispatch`):

1. Sets up Java 17 (Temurin), Android SDK 35 / Build Tools 35.0.0, and Gradle 8.13 cache.
2. Runs `./gradlew testDebugUnitTest assembleRelease --no-daemon` inside `iris-local/`.
3. Zipaligns and signs the unsigned release APK using `apksigner` with repository secrets (`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASS`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASS`), falling back to an ephemeral CI keystore if secrets are unset.
4. Verifies the signature with `apksigner verify --verbose`, writes `dist/SHA256SUMS.txt`, and publishes `dist/Iris-Local-1.0.0-alpha1.apk` to the prerelease GitHub Release tag **`iris-local-v1.0.0`** (`--prerelease` so it never overwrites the main `wattle-2.0.0` suite release).
