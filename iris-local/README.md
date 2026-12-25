# Iris Local (`au.iris.local`)

**Iris Local** is an offline-first, zero-cost Android companion built with Kotlin and Jetpack Compose (Material 3). It runs **Gemma 4 E2B (QAT 4-bit)** on the device through Google AI Edge **LiteRT-LM** (`0.20.1`), and is sized for the Samsung Galaxy S23 Ultra (8 GB RAM). It lives inside `ebenappel/iris` and does not modify the web apps in the repo root.

## Current version

- `versionName = "1.0.0-beta9"`, `versionCode = 10010`
- `minSdk = 26`, `targetSdk = 35`, `compileSdk = 35`, Kotlin 2.4.0, Compose BOM `2024.12.01`
- Every build shows its version, a 7-character commit and the UTC build time under the Today title, and in Settings under App Health & Storage (Build row). Compare that commit with the latest commit on `main` to know whether the installed APK is the newest.

## What the app does

- **Chat and runtime:** on-device Gemma 4 E2B with a GPU backend and CPU fallback, loaded on demand. Thinking Mode is off by default. Low-Energy Mode keeps replies short and calm.
- **Optional online help:** opt-in escalation to Gemini free tier with a key you supply (stored in `EncryptedSharedPreferences`). The model name is set in `GeminiOnlineClient`.
- **Safety and support:** an instant offline Grounding sheet, a non-clinical boundary, and one-tap dialling for Emergency (`000`), Lifeline (`13 11 14`), Beyond Blue (`1300 22 4636`) and Healthdirect (`1800 022 222`).
- **Memory and backups:** local Personal Memory with per-fact switches, multi-chat history, encrypted `.irisvault` backups, a nightly backup that leaves out secrets, and optional Google Drive Auto-Save through a bridge.
- **Reminders:** reminders from Talk and from photographed letters, exact alarms when Android allows them, re-arming after reboot, app update and clock or time-zone changes, an Edit screen with large preset buttons, and a Reminder reliability card with a Samsung battery guide.
- **Photos, documents and voice:** offline Ask Image, a Studio for photo edits that use built-in processing only, a document reader, offline speech-to-text (Moonshine through Sherpa-ONNX) and Australian English text-to-speech.
- **SMS:** the app declares no SMS permissions. Sending opens the Messages app with the draft ready, and you tap Send there.
- **Optional ML packs:** shown as "Coming later". Nothing is downloaded for them yet.

## Themes and accessibility

- **Calm** is the plain default. Storybook, Comic Pop, Night Sky and Nature are also available.
- **Pixar Pop, Little Viking and Fantasy Creatures** are full skins with three looks each. Each look has a background picture, look-tinted glossy buttons, squishy switches, sliders and radio buttons, card trims and ornaments, a companion ring and themed navigation badges. A Background detail control runs from Off to Full.
- Touch targets are at least 48 dp and body text works up to 22 sp. Text contrast targets 4.5:1 and outlines and buttons 3:1. There is no flashing and there are no sudden sounds.
- Animation is meant to stop under Animation Off, Low-Energy Mode and Android Remove Animations. Safe Mode is not yet wired into the squish effect.
- The press-and-hold squash animation has not yet been confirmed on a phone recording.
- Animated reacting character badges and 3D characters are not built yet.

## Setting up the model

The model weights are not bundled in the APK.

- **Option A (recommended):** open the Model tab, tap Download Gemma 4 E2B (about 2.5 GB) over Wi-Fi, and wait for the SHA-256 check.
- **Option B:** download `gemma-4-E2B-it.litertlm` into Downloads, then use Import .litertlm file from Downloads on the Model tab.

Expected size: `2,481,831,936` bytes. Expected SHA-256: `3bbd6af6e175fec302cf1a0ebbbf13a0dd15a446215e20abec980042d9f27415`.

## Build and release

- GitHub Actions builds and tests everything. Do not build locally.
- Every pull request runs `Unit tests and release build (no publish)` and an identity guard.
- Every merge to `main` that touches `iris-local/**` runs `.github/workflows/release-iris-local.yml`. It tests, builds and signs the APK, then replaces `Iris-Local-1.0.0-beta9.apk` on the pre-release `iris-local-v1.0.0-beta9`. The file name stays the same between builds of one version, so use the in-app commit to tell builds apart.
- Beta9 is published as the pre-release `iris-local-v1.0.0-beta9` (beta9 changes are not yet phone-tested). Beta8, Beta7, Beta6, Beta5, Beta4, Beta3 and Beta2 stay as their own pre-releases. Beta2's APK was replaced on 24 December 2026 by a build from `main` that already included the Little Viking 3D kit, so use the in-app commit to tell it apart. No stable release has been made.
- The Sherpa-ONNX AAR is pinned by SHA-256 in `app/build.gradle.kts`, and the build fails if the download does not match.

## Project rules

- Free tools only. Australian English. No secrets in the repo.
- Maintained planning documents live in Google Drive, not in this repo.
