# AGENTS.md — Iris & FileWorks (`ebenappel/iris`)

## No Local Builds (Quota Shield)
**All AI agents: never build locally.** Agent quotas are limited; GitHub Actions does the heavy lifting.
- NEVER run local Android APK builds, `aapt2`, `zipalign`, `apksigner`, `apt-get`, Mono (`mcs`), or headless Chromium/Playwright in agent sessions.
- Only run fast static checks (e.g. `node --check` on JS, YAML lint).
- Leave all APK/Windows compilation and verification to `.github/workflows/release-wattle.yml` and `.github/workflows/release-iris-local.yml` (auto-run on merge to `main`).
- Never touch or commit to `ebenappel/iris-data`.

## Overview
Public GitHub Pages repository (`https://ebenappel.github.io/iris/`) hosting two zero-build, single-file PWAs in the **Wattle Suite** plus a cross-app embed bridge and native wrapper source snapshots:
- **Iris (`index.html`, v4.0.0)**: Personal AI assistant, natural-language action router, engineer, and wellbeing companion (multi-provider streaming AI chat with HTTP 429 exponential backoff, corner Wattle App Switcher, Open-Meteo weather briefings, Wattle Google Bridge Gmail/Calendar/Drive integration, check-ins, blood pressure log, tasks, reminders + `ntfy.sh` alerts, shopping predictor, Calm toolkit, knowledge/app-repo retrieval, local file converter hub, and embedded WattleWrite + `Plan my day`).
- **FileWorks (`fileworks/index.html`, v4.0.0)**: Offline-capable document, PDF, spreadsheet, Word, image, OCR, archive, and digital signature suite (with v4 mobile UI, 200 Australian English templates, My Details auto-fill, local JSON backup/restore, and embedded WattleWrite + `Batch organiser`).
- **Wattle Google Bridge (`bridge/`)**: Source of truth for the Wattle Google Bridge Apps Script (`bridge/Code.js` v1.1.0, `bridge/appsscript.json`, `bridge/README.md`) covering Gmail, Calendar, Drive, and Contacts/People API, deployed automatically via `clasp` on push to `main`.
- **Iris Bridge (`iris-bridge.js`)**: Drop-in Shadow DOM FAB + iframe `postMessage` bridge embedded by sibling `https://ebenappel.github.io` apps (e.g., CineVault).
- **Native wrapper snapshots (`platform/`, `fileworks/platform/`)**: Android WebView Java shells (`au.iris.iris`, `au.iris.fileworks`) and Windows C#/NSIS/PowerShell launchers.
- **Iris Local (`iris-local/`, `au.iris.local`)**: Side-by-side offline-first Kotlin + Jetpack Compose Material 3 Android companion powered by Google AI Edge LiteRT-LM (`0.20.1`) and Gemma 4 E2B (QAT 4-bit), with `ChatHistoryStore`, `MemoryStore`, `.irisvault` / `.irisbackup` encrypted backups, `DriveSyncClient` HTTPS Google Drive Auto-Save, and Phase 3A **Ask Image** offline vision.

### Related Repositories
- `ebenappel/iris-data` (**private**): Encrypted GitHub sync backend for Iris (`core.enc`, `notes.enc`, `chats.enc`). Hardcoded in `index.html`; Iris aborts sync if repo name differs or `private !== true`.
- `ebenappel/wattlesuite`: Suite download hub (`install/index.html` and `fileworks/install/index.html` redirect there).
- `ebenappel/wattlewrite`: Source repo for the WattleWrite (`IrisWrite`) overlay embedded into both `index.html` and `fileworks/index.html`.
- `ebenappel/cinevault`: Loads `../iris/iris-bridge.js` and is indexed by Iris's `syncApps` knowledge feature.

## Tech Stack & Layout
- **No build system or package manager (root web apps)**: Zero `package.json`, `Makefile`, or root `build.gradle` for the GitHub Pages web apps (`index.html`, `fileworks/`). Served directly by GitHub Pages from `main` `/`, with GitHub Actions workflows in `.github/workflows/` for releases, Apps Script deployment, and the standalone Gradle project inside `iris-local/`.
- **Web apps**: Vanilla HTML5, CSS3, ES2020+ JS (`'use strict'`), IndexedDB, `localStorage`, Web Crypto API (PBKDF2-SHA256 250k iters + AES-256-GCM + gzip `CompressionStream`), Web Speech & Web Audio APIs, Service Worker (`sw.js`).
- **Key files and line boundaries** *(avoid reading entire single-file HTMLs blindly!)*:
  - `index.html` (~1.8 MB, ~51.7k lines):
    - Core Iris HTML/CSS: lines `1–460`
    - Vendored libs (PapaParse, marked, Turndown, DOMPurify): lines `461–1537`
    - Core Iris JS: lines `1538–2280`
    - Embedded WattleWrite (`IrisWrite`) bundle: lines `2282–51729`
  - `fileworks/index.html` (~15.4 MB, 78,390 lines):
    - Core FileWorks HTML/CSS: lines `1–225`
    - Vendored libs (marked, DOMPurify, PapaParse, SheetJS, mammoth, PDF.js, pdf-lib, docx, JSZip, CodeMirror, Tesseract.js + ~8 MB English traineddata, exifr, GIF3, node-forge): lines `226–20703`
    - Core FileWorks app logic: lines `20704–27587`
    - Licences: lines `27588–28203`
    - Embedded WattleWrite bundle: lines `28204–78389`
  - `fileworks/v4/`: FileWorks v4 mobile UI (`fileworks/v4/fileworks-v4.js`, `fileworks-v4.css`, `wattle-templates.js` v3.0.0 with 200 Australian English templates, My Details auto-fill, and `FW4-JSON-1` / `WW1` local JSON backup/restore).
  - `fileworks/FileWorks-logic.txt`: Verbatim extract of `fileworks/index.html` lines `20705–27587` so Iris's `syncApps()` (4 MB file cap) can index FileWorks source.
  - `bridge/`: Wattle Google Bridge Apps Script source (`bridge/Code.js` v1.1.0, `bridge/appsscript.json`, `bridge/README.md`) for Gmail, Calendar, Drive, and Contacts/People API; deployed automatically via `clasp` on push to `main`.
  - `iris-bridge.js`, `sw.js` (`const C='iris-v4.0.1'`), `manifest.json`, `icon-*.png`, `install/`, `licences/`.
  - `platform/` (Iris Android `au.iris.iris`, `versionCode 40000`, full-screen WebView with no native top bar, native app-launch intents, `Listen.java`, `Voice.java`, `Transfer.java`, and Windows launchers `Launch.cs` / `Iris.cs`) & `fileworks/platform/` (FileWorks Android `au.iris.fileworks`, `versionCode 40000`, `versionName 4.0.0`).
  - `iris-local/` (Iris Local Android `au.iris.local`, `versionCode 10007`, `versionName 1.0.0-beta6`, standalone Gradle + Kotlin 2.4.0 / Compose / LiteRT-LM `0.20.1` project; see `iris-local/README.md`).

## Commands
The root web apps have no install, build, lint, format, or automated test runner. `iris-local/` has JVM unit tests (`testDebugUnitTest`) that GitHub Actions runs on every pull request and merge; never run builds locally.

```bash
# Serve locally over HTTP (required for SW, Google OAuth, iris-bridge.js, and Iris <-> FileWorks postMessage)
python3 -m http.server 8000

# Syntax-check standalone JS files with Node
node --check iris-bridge.js
node --check sw.js
node --check platform/device.js
node --check fileworks/platform/device.js
node --check fileworks/v4/wattle-templates.js
node --check fileworks/v4/fileworks-v4.js
```

- **FileWorks built-in self-check**: Open `fileworks/index.html` in a browser → **App status → Run self-check** (`selfCheck()`).
- **Deployment & CI/CD**: Pushing to `main` deploys directly to GitHub Pages, and three GitHub Actions workflows automate releases and Apps Script deployment:
  - `.github/workflows/release-wattle.yml`: Runs lightweight JS syntax checks, verifies `RECORD_AUDIO` / `MODIFY_AUDIO_SETTINGS` permissions, builds and permanently signs `Iris-4.0.0.apk` and `FileWorks-4.0.0.apk` (recomputing FileWorks SHA-256 CSP hashes), builds Android/Windows ZIPs, publishes to GitHub Releases (default `wattle-2.0.0`), and optionally notifies via `ntfy.sh`.
  - `.github/workflows/release-iris-local.yml`: Builds, unit-tests (`testDebugUnitTest assembleRelease`), zipaligns, signs, and verifies `Iris-Local-1.0.0-beta6.apk` whenever `iris-local/**` or the workflow changes on `main`, publishing to the prerelease tag `iris-local-v1.0.0-beta6`.
  - `.github/workflows/deploy-bridge.yml`: Deploys `bridge/` changes automatically via `@google/clasp` using repository secrets (`CLASPRC_JSON`, `BRIDGE_SCRIPT_ID`, `BRIDGE_DEPLOYMENT_ID`), skipping cleanly if secrets are unset.

## Storage & External APIs
- **No `.env` or server-side secrets**: User enters API keys, Google OAuth client IDs, GitHub PAT, and sync passphrase in Settings (stored client-side).
- **Iris IndexedDB**: DB `'iris'`, store `'kv'` (`settings`, `profile`, `memories`, `notes`, `tasks`, `reminders`, `checkins`, `bp`, `convos`, `c:<id>`, `shop`, `purchases`, `tombs`, `appk`).
- **FileWorks IndexedDB**: DBs `'fileworks'`, `'fileworks-device-test'`, `'fileworks-resume'`, `'fileworks-versions'`; `localStorage` keys `fw-*` / `fw3*` with in-memory fallback.
- **External APIs**: Direct browser calls to user-selected AI providers (Gemini, Anthropic, OpenAI, OpenRouter, Perplexity, Groq, Ollama, custom OpenAI-compatible), Google GSI OAuth (Gmail/Calendar/Drive), GitHub REST API (`ebenappel/iris-data` encrypted sync + public repo indexing), `ntfy.sh`, and optional `cdn.jsdelivr.net` for non-English Tesseract language packs (only with explicit user consent).

## Critical Gotchas & Invariants
1. **Always keep `fileworks/FileWorks-logic.txt` in sync with `fileworks/index.html`**: Whenever editing FileWorks logic (`fileworks/index.html` lines `20705–27587`), mirror the exact changes in `fileworks/FileWorks-logic.txt`.
2. **Do not blindly read full HTML files**: Target only the core line ranges (`index.html` L1–329 & L1393–1965; `fileworks/index.html` L1–225 & L20704–27587) to avoid loading megabytes of vendored libraries and the embedded WattleWrite bundle.
3. **Keep version stamps synchronised on release**:
   - **Iris**: `index.html` (`const VER`), `sw.js` (`const C = 'iris-v...'` — required to bust PWA cache), `platform/Iris.cs`, `platform/AndroidManifest.xml` (`versionCode`/`versionName`), `platform/README.md`.
   - **FileWorks**: `fileworks/index.html` (`<title>`, `const VERSION`, `<template id="license3">`), `fileworks/FileWorks-logic.txt` (`const VERSION`), `fileworks/platform/AndroidManifest.xml`, `fileworks/platform/README.md`.
4. **Shared native shell**: `Main.java`, `Live.java`, `Pulse.java`, `Tile.java`, `device.js`, `Launch.cs`, `package.nsi`, and `Shortcut.ps1` are shared between `platform/` and `fileworks/platform/` (differing mainly in package name `au.iris.listen` vs `au.iris.fileworks`). Keep shared fixes synchronised.
5. **Security & privacy invariants**:
   - Preserve `DOMPurify.sanitize(...)` on HTML conversions and HTML-escaping (`esc()`) in Iris's chat markdown renderer (`md()`).
   - Preserve origin checks in `iris-bridge.js` / `index.html` (`postMessage`) and explicit user `confirm()` gates on `iris.ask` and `<action>` execution.
   - Preserve Iris's sync guard requiring `repo === 'ebenappel/iris-data'` and `private === true`.
   - Preserve Android WebView hardening (`setAllowFileAccess(false)`, `setAllowContentAccess(false)`, `MIXED_CONTENT_NEVER_ALLOW`, `appassets.androidplatform.net` allowlist regex, APK signature check via `checkSignatures == 0` before `Transfer` hand-off).
6. **Style & locale**: Compact vanilla JS, Australian English copy (`licences`, `organiser`, `summarise`, `colour`, `centre`), mobile-first `>= 44px` tap targets, and no emojis or exclamation marks in Iris's default assistant persona.
