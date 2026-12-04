# Changelog

All notable changes to MCSafe App. Format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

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
