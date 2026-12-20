# Iris Local - Session Handover (2026-12-20)

This is a new addendum file. It does not replace IRIS_LOCAL_ROADMAP.md or IRIS_LOCAL_HANDOVER_GEMINI.md; read those first. Where they disagree with this file about build status, trust this file.

## Current state of main
- main is at commit 3d09a2e (squash merge of PR #93).
- Earlier merged PRs this session: #89 (2e15151), #90 (354958a), #91 (0774be0). All three attempted the button squish.
- PR #92 was CLOSED, not merged. Its branch feat/display-app-version-and-companion-reset still exists and holds a truncated, non-compiling TodayHomeSheet.kt. Do not merge it. Safe to delete.

## What was added this session
- BuildInfo.kt (package au.iris.local): BuildInfo.label returns text like 'Iris Local v1.0.0-beta1 (3d09a2e - 2026-12-20 09:xx UTC)'.
- build.gradle.kts defines BuildConfig.GIT_SHA (first 7 chars of GITHUB_SHA, or 'local' for non-CI builds) and BuildConfig.BUILD_TIME (UTC).
- TodayHomeSheet.kt shows BuildInfo.label under the 'Today' header.
- PR #93 CI passed (unit tests and release build, plus added-lines check).

## Standing requirement from the user
Every Iris Local build must show visible version information inside the app. Keep BuildInfo.label visible on Today, and add it to Settings when that screen is next edited.

## NOT verified on a device
- The version label itself. The user must install the latest APK and confirm the Today header ends with the expected commit hash.
- Button squish. PRs #89-#91 added squish code, but earlier device recordings still showed no squish. Do not claim it works.
- Companion card visibility. The user reported the Companion card with its Silence Companion / Hide Companion button appeared only once, even after closing and reopening the app. Cause unknown. A hidden state persisting across restarts is one possibility, but it has not been confirmed. No 'Unhide Companion' control was added (it was dropped with PR #92 because the behaviour of onHideCompanion was not confirmed).
- Passing CI is not device validation.

## Release / APK
- The GitHub release iris-local-v1.0.0 (pre-release) carries Iris-Local-1.0.0-alpha1.apk plus SHA256SUMS.txt. The assets were refreshed at about 8:28 PM AEDT on 2026-12-20, after the PR #93 merge. The release tag still points at the old commit 8a49818, so do not use the tag commit to identify the build.
- The APK file name says alpha1 while versionName is 1.0.0-beta1 (versionCode 10002). The in-app label uses versionName.
- To check a build: install the APK, open Today, read the line under the title, compare its hash with main's HEAD.

## Tooling lesson (important)
The GitHub file-read tool truncates large files (around 28 KB). Pushing a full file after reading it that way writes the truncated text, which caused PR #92's compile failure. Rules:
- Never push a whole file unless the entire content has been seen.
- Prefer new small files, or ask the user to paste the missing tail.
- Check the new file size against the old size after a push.

## Still open (visual goals)
- Match the nine mockups across Pixar Pop, Little Viking and Fantasy Creatures: scenic backgrounds, translucent themed panels, glossy filled buttons with a noticeable squish/spring, and character badges that react to app states.
- Squish must respect Animation Off, Low-Energy, Android Remove Animations and Safe Mode. Calm stays plain.
- Accessibility: touch targets of at least 48dp, 22sp text, good contrast, no flashing or sudden sounds, hide/silence controls, 2D fallback.
- Scenery backgrounds were user-tested earlier (the picker wrapping needed a fix). Remaining themes, panels, badges and Safe Mode integration are incomplete or unverified.

## User working preferences
- Prefers substantial autonomous progress, few decisions, and literal one-step instructions.
- Be patient. Do not claim unverified work or promise autonomous follow-up.
- Always get explicit approval before GitHub writes.
