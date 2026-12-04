# Changelog

All notable changes to MCSafe App. Format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [1.5.1] - 2026-12-04

### Fixed

- Release crash on launch (`VerifyError: Rejecting invocation, expected
  15 argument registers`): the `AppStrings` data class had 279
  constructor parameters, needing 280 Dalvik registers — over Android's
  255-register limit. It is now split into 9 small data classes per
  feature (at most 67 parameters each) held by a plain `AppStrings`
  container class, with all call sites updated to `s.<group>.<key>`.
  No string text changed in any of the 8 languages, and no other
  constructor or function in the app takes more than 100 parameters.

## [1.5.0] - 2026-12-04

### Added

- Rooms: up to 6 Muse accounts work as a team (roles: Ide/Riset,
  Scripter, Reviewer, Editor, Admin Posting, user-editable), with
  a relay that passes the transcript between them, a live
  timeline, log, results, and summary.
- Minimalist 1:1 account grid with Sleep (frees RAM by destroying
  the account's WebView; login survives), account search, notes,
  "last opened" and "quota exhausted" badges.
- Monitor / Sessions / Activity / Stats as separate screens from
  Settings > Profile; the security list is removed from Settings.
- Account shortcuts (long-press the launcher icon), home-screen
  widget with weekly quota, automatic quota sync (toggle in
  Settings > Data), weekly quota-reset reminder, session-expired
  notification, stale-WebView warning.
- Performance tools in Settings: clear cache, memory boost, sleep
  all accounts; text size, experimental page darkening, data
  saver, battery-saver mascot pause.
- Compatibility: adaptive grid columns on wide screens and
  tablets.

### Fixed

- Room relay now verifies the WebView is on muse.ai before every
  JavaScript call (a member's WebView can sit on any site opened
  from a chat link), and every call has a 15 s timeout.
- Per-turn WebView warm-up for rooms, so rooms with 4-6 members no
  longer lose members to the 3-WebView LRU limit.
- Automatic quota sync actually fires (it only ran at cold start,
  when no WebView was warm yet).
- Room timeline/log compile errors, duplicate log keys, dead press
  animation, widget refresh broadcast, double account-open from
  shortcut intents, unbounded import read, file chooser broken
  after room warm-up.
- "Erase all data" now also clears rooms and roles; deleting an
  account removes it from its rooms; roles gain a backup.

## [1.4.0] - 2026-12-04

### Added

- Rebrand to MCSafe App.
- Minimalist home layout: compact account list, more accounts
  visible at a glance.
- Settings screen: theme (Dark / Light / Device), 8 languages
  (ID, EN, JP, TH, FIL, ZH, KO, ES), accent color and density
  customization, mascot animation settings, micro-interactions.
- Anti-reversing: R8 full obfuscation, anti-debug check in release
  builds, root/emulator warnings in Monitor.
- GitHub Release publishing for release APKs.

## [1.3.0] - 2026-12-04

### Added

- Home redesign: 3D mascot hero, stats row, 7-day activity chart,
  structured account cards.
- Workspace header cleanup: rounded address bar, outlined
  quick-bar buttons.

### Fixed

- Build failure from an unresolvable animation easing symbol.

## [1.2.1] - 2026-12-04

### Fixed

- Security hardening from the audit: JS bridge host check,
  app-lock authentication, single-account mode, release signature
  check, import limits with backup restore, Safe Browsing,
  address-bar warning, muse.ai-only downloads and file chooser.
- GitHub Actions pinned to commit SHAs.

## [1.2.0] - 2026-12-04

### Added

- App rebrand with new mascot logo; package renamed to
  `com.mca.app`.

## [1.0.8] - 2026-12-04

### Added

- App lock (biometric / PIN), low-quota warning at 80% usage,
  account export/import, wipe all data, version shown in Monitor.

## [1.0.7] - 2026-12-04

### Added

- Address bar with host display and per-account Logout button.

## [1.0.6] - 2026-12-04

### Fixed

- Login and multi-account: all https navigation stays in the
  WebView; new WebViews now load their URL on creation.
