# AGENTS.md — Iris & FileWorks (`ebenappel/iris`)

## No Local Builds (Quota Shield)
**All AI agents: never build locally.** Agent quotas are limited; GitHub Actions does the heavy lifting.
- NEVER run local Android APK builds, `aapt2`, `zipalign`, `apksigner`, `apt-get`, Mono (`mcs`), or headless Chromium/Playwright in agent sessions.
- Only run fast static checks (e.g. `node --check` on JS, YAML lint).
- Leave all APK/Windows compilation and verification to `.github/workflows/release-wattle.yml` (auto-runs on merge to `main`).
- Never touch or commit to `ebenappel/iris-data`.

## Overview
Public GitHub Pages repository (`https://ebenappel.github.io/iris/`) hosting two zero-build, single-file PWAs in the **Wattle Suite** plus a cross-app embed bridge and native wrapper source snapshots:
- **Iris (`index.html`, v4.0.0)**: Personal AI assistant, natural-language action router, engineer, and wellbeing companion (multi-provider streaming AI chat with HTTP 429 exponential backoff, corner Wattle App Switcher, Open-Meteo weather briefings, Wattle Google Bridge Gmail/Calendar/Drive integration, check-ins, blood pressure log, tasks, reminders + `ntfy.sh` alerts, shopping predictor, Calm toolkit, knowledge/app-repo retrieval, local file converter hub, and embedded WattleWrite + `Plan my day`).
- **FileWorks (`fileworks/index.html`, v3.6.0)**: Offline-capable document, PDF, spreadsheet, Word, image, OCR, archive, and digital signature suite (with embedded WattleWrite + `Batch organiser`).
- **Iris Bridge (`iris-bridge.js`)**: Drop-in Shadow DOM FAB + iframe `postMessage` bridge embedded by sibling `https://ebenappel.github.io` apps (e.g., CineVault).
- **Native wrapper snapshots (`platform/`, `fileworks/platform/`)**: Android WebView Java shells (`au.iris.iris`, `au.iris.fileworks`) and Windows C#/NSIS/PowerShell launchers.

### Related Repositories
- `ebenappel/iris-data` (**private**): Encrypted GitHub sync backend for Iris (`core.enc`, `notes.enc`, `chats.enc`). Hardcoded in `index.html`; Iris aborts sync if repo name differs or `private !== true`.
- `ebenappel/wattlesuite`: Suite download hub (`install/index.html` and `fileworks/install/index.html` redirect there).
- `ebenappel/wattlewrite`: Source repo for the WattleWrite (`IrisWrite`) overlay embedded into both `index.html` and `fileworks/index.html`.
- `ebenappel/cinevault`: Loads `../iris/iris-bridge.js` and is indexed by Iris's `syncApps` knowledge feature.

## Tech Stack & Layout
- **No build system or package manager**: Zero `package.json`, `Makefile`, `build.gradle`, or CI workflows. Served directly by GitHub Pages from `main` `/`.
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
  - `fileworks/FileWorks-logic.txt`: Verbatim extract of `fileworks/index.html` lines `20705–27587` so Iris's `syncApps()` (4 MB file cap) can index FileWorks source.
  - `iris-bridge.js`, `sw.js` (`const C = 'iris-v4.0.0'`), `manifest.json`, `icon-*.png`, `install/`, `licences/`.
  - `platform/` (Iris Android `au.iris.iris`, `versionCode 40000`, full-screen WebView with no native top bar, native app-launch intents, `Listen.java`, `Voice.java`, `Transfer.java`, and Windows launchers `Launch.cs` / `Iris.cs`) & `fileworks/platform/` (FileWorks Android `au.iris.fileworks`, `versionCode 30600`).

## Commands
There is no install, build, lint, format, or automated test runner.

```bash
# Serve locally over HTTP (required for SW, Google OAuth, iris-bridge.js, and Iris <-> FileWorks postMessage)
python3 -m http.server 8000

# Syntax-check standalone JS files with Node
node --check iris-bridge.js
node --check sw.js
node --check platform/device.js
```

- **FileWorks built-in self-check**: Open `fileworks/index.html` in a browser → **App status → Run self-check** (`selfCheck()`).
- **Deployment**: Pushing to `main` deploys directly to GitHub Pages. Binary APKs / Windows installers are attached manually to GitHub Releases (`wattle-*` tags).

## Storage & External APIs
- **No `.env` or server-side secrets**: User enters API keys, Google OAuth client IDs, GitHub PAT, and sync passphrase in Settings (stored client-side).
- **Iris IndexedDB**: DB `'iris'`, store `'kv'` (`settings`, `profile`, `memories`, `notes`, `tasks`, `reminders`, `checkins`, `bp`, `convos`, `c:<id>`, `shop`, `purchases`, `tombs`, `appk`).
- **FileWorks IndexedDB**: DBs `'fileworks'`, `'fileworks-device-test'`, `'fileworks-resume'`, `'fileworks-versions'`; `localStorage` keys `fw-*` / `fw3*` with in-memory fallback.
- **External APIs**: Direct browser calls to user-selected AI providers (Gemini, Anthropic, OpenAI, OpenRouter, Perplexity, Groq, Ollama, custom OpenAI-compatible), Google GSI OAuth (Gmail/Calendar/Drive), GitHub REST API (`ebenappel/iris-data` encrypted sync + public repo indexing), `ntfy.sh`, and optional `cdn.jsdelivr.net` for non-English Tesseract language packs (only with explicit user consent).

## Critical Gotchas & Invariants
1. **Always keep `fileworks/FileWorks-logic.txt` in sync with `fileworks/index.html`**: Whenever editing FileWorks logic (`fileworks/index.html` lines `20705–27587`), mirror the exact changes in `fileworks/FileWorks-logic.txt`.
2. **Do not blindly read full HTML files**: Target only the core line ranges (`index.html` L1–329 & L1393–1965; `fileworks/index.html` L1–225 & L20704–27587) to avoid loading megabytes of vendored libraries and the embedded WattleWrite bundle.
3. **Keep version stamps synchronized on release**:
   - **Iris**: `index.html` (`const VER`), `sw.js` (`const C = 'iris-v...'` — required to bust PWA cache), `platform/Iris.cs`, `platform/AndroidManifest.xml` (`versionCode`/`versionName`), `platform/README.md`.
   - **FileWorks**: `fileworks/index.html` (`<title>`, `const VERSION`, `<template id="license3">`), `fileworks/FileWorks-logic.txt` (`const VERSION`), `fileworks/platform/AndroidManifest.xml`, `fileworks/platform/README.md`.
4. **Shared native shell**: `Main.java`, `Live.java`, `Pulse.java`, `Tile.java`, `device.js`, `Launch.cs`, `package.nsi`, and `Shortcut.ps1` are shared between `platform/` and `fileworks/platform/` (differing mainly in package name `au.iris.listen` vs `au.iris.fileworks`). Keep shared fixes synchronized.
5. **Security & privacy invariants**:
   - Preserve `DOMPurify.sanitize(...)` on HTML conversions and HTML-escaping (`esc()`) in Iris's chat markdown renderer (`md()`).
   - Preserve origin checks in `iris-bridge.js` / `index.html` (`postMessage`) and explicit user `confirm()` gates on `iris.ask` and `<action>` execution.
   - Preserve Iris's sync guard requiring `repo === 'ebenappel/iris-data'` and `private === true`.
   - Preserve Android WebView hardening (`setAllowFileAccess(false)`, `setAllowContentAccess(false)`, `MIXED_CONTENT_NEVER_ALLOW`, `appassets.androidplatform.net` allowlist regex, APK signature check via `checkSignatures == 0` before `Transfer` hand-off).
6. **Style & locale**: Compact vanilla JS, Australian English copy (`licences`, `organiser`, `summarise`, `colour`, `centre`), mobile-first `>= 44px` tap targets, and no emojis or exclamation marks in Iris's default assistant persona.
