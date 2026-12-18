# MCSafe App

MCSafe App (`com.mca.app`) is a multi-account WebView container for
[muse.ai](https://muse.ai), written in Kotlin + Jetpack Compose.

> **Version:** `1.7.2-safe` (`versionCode 30`)
>
> **No 100% safety guarantee.** What this repo guarantees is
> **transparency**: the full source is auditable, builds are
> reproducible from this source, there is no third-party server,
> and nothing leaves your phone except to `muse.ai` itself. Read
> the code before you trust any claim — including ours. See
> [SECURITY.md](SECURITY.md).

## Features

- **Isolated multi-profile** — each account has its own cookies,
  localStorage, and WebView storage. Add, rename, reset, or
  delete accounts.
- **Quota sync (opt-in)** — Weekly + Additional Tokens usage syncs
  when you tap "Sync Quota", or automatically on page load when
  enabled in Settings > Data. The injected script runs only
  on the exact host `muse.ai` and reads subscription data only.
- **Rooms** — up to 8 accounts work as a team (roles: Ide/Riset,
  Scripter, Reviewer, Editor, Admin Posting, or the 8-role Content
  Team template), relaying the transcript between them with a live
  timeline, log, results, and summary. Room chats only, with a
  visible "room running" banner; see [SECURITY.md](SECURITY.md).
- **Office (Kantor)** — a 2.5D Compose-native office floor for one
  room: one desk per member with its real relay-derived status
  (working / recently active / not ready / idle), pinch to zoom,
  drag to pan, tap a desk to focus it. No 3D engine, no new assets.
- **Generic notifications only** — "New message in \<label\>".
  Chat content is never read, stored, or shown.
- **Address bar + Logout** — the current host is always visible;
  "Logout" signs out that account only (its profile cookies +
  web data).
- **App lock (opt-in)** — device fingerprint / PIN on open and
  after 30 s idle. Android verifies it; the app never sees
  biometric data.
- **Low-quota warning** — a notification when Weekly / Additional
  usage reaches 80%.
- **Export / import accounts** — JSON with names + accent colors
  only. No login sessions; imported accounts must log in again.
- **Wipe all data** — removes all accounts, WebView profiles, and
  settings after confirmation.
- **Settings** — theme (Dark / Light / Device), 8 languages
  (ID, EN, JP, TH, FIL, ZH, KO, ES), accent color + density,
  mascot animation, micro-interactions, update check, changelog.
- **Minimalist home** — accounts in a 1:1 grid (2 columns on a
  phone, more on wide screens), so many accounts stay visible at
  a glance. Each cell has a Sleep toggle that frees RAM without
  logging the account out.

## Downloads

- **HTTPS downloads with in-app fallback** — links and signed storage
  URLs triggered in the WebView are queued to Android's
  `DownloadManager` first (sanitized headers, validated MIME) into the
  public `Downloads` folder. If `DownloadManager` is unavailable or
  rejects the request (common on Android 15 / OEM ROMs), the app
  automatically streams the file in-app over `HttpsURLConnection` on a
  background daemon thread into the same `Downloads` sink
  (`MediaStore.Downloads` `IS_PENDING` on API 29+, fallback on API
  26–28, 2 GB cap, unique non-overwriting filenames, partial cleanup on
  failure). `http://`, cleartext traffic, and mixed content remain
  blocked, and files are never auto-opened or auto-installed.
- **Manual HTTPS-only redirects & strict cookie isolation** — redirects
  (301/302/303/307/308) in the in-app downloader are followed manually
  up to 5 hops with every hop required to be HTTPS. Session cookies are
  read and attached **only** when the initial host is exact `muse.ai`,
  never fetched for other hosts, and permanently stripped on any
  cross-host redirect (never re-attached even if a later hop returns to
  `muse.ai`).
- **`blob:` and `data:` attachments** — downloaded through a
  single-use, 32-byte `SecureRandom` nonce-bound JS bridge
  (`MCSafeDownloadBridge`) with automatic `XMLHttpRequest` fallback if
  `fetch()` fails, capped at 200 MB with sanitized, unique filenames
  and automatic partial cleanup on failure or expiry.
- **Leak-free diagnostic codes** — failed download toasts include a
  short diagnostic code (such as `HTTP-403`, `REDIRECT-HTTP`,
  `NET:SocketTimeoutException`, `SINK:IOException`, or `BLOB-FETCH`)
  without ever including URLs, hosts, filenames, or cookies.
- **Trade-off** — like a standard browser, any HTTPS site opened
  in the WebView can initiate a download that shows a system
  notification; it cannot open or install the file automatically,
  and the file chooser remains restricted to `muse.ai`.

## Build

Builds run on GitHub Actions — no local Android SDK needed:

- **Debug** — runs automatically on every push to `main`.
  Artifact: `mcsafe-debug`.
- **Release** — run manually: Actions → "Build Release APK" →
  Run workflow. Artifact: `mcsafe-release`.

The release build needs 4 repository secrets:
`KEYSTORE_ENC_PASSWORD`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`,
`KEY_PASSWORD`. See [SECURITY.md](SECURITY.md) for how the
keystore is stored.

To build locally, open the project in Android Studio (JDK 17,
Android SDK 34, Gradle 8.10.2 / AGP 8.7.3) and run
`./gradlew assembleDebug`. The repo ships no `gradlew` wrapper
binary on purpose; Android Studio creates it on sync, or run
`gradle wrapper --gradle-version 8.10.2`.

## Install

- Install the release APK from the
  [Releases](https://github.com/Tiiezhu/mcsafe-app/releases) page.
  It installs over a previous release (same signature).
- Debug and release builds are signed differently — uninstall one
  before installing the other. Uninstalling deletes all accounts
  (`allowBackup=false`).

## Docs

- [SECURITY.md](SECURITY.md) — threat model, hardening, keystore,
  reporting a vulnerability.
- [PRIVACY.md](PRIVACY.md) — what is stored, and what is never
  read or sent.
- [CHANGELOG.md](CHANGELOG.md) — what changed in each version.
- [SECURITY-AUDIT.md](SECURITY-AUDIT.md) — summary of the
  security audit.

## Note

MCSafe App is not affiliated with Muse or Meta. Using a
third-party wrapper for `muse.ai` may break its terms of service
— use it at your own risk, and not for accounts you cannot
afford to lose.
