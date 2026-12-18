# SECURITY.md — MCSafe App

## Threat model

This app is a WebView that logs in to `muse.ai`. The threats we
consider:

1. **Malicious builder / update.** Anyone holding the release
   keystore can rebuild the app with any code. Mitigation: open
   source, reproducible builds, and users are encouraged to build
   it themselves. No technical measure can stop a builder who
   holds the keystore — that is why "100% safe" is never claimed.
2. **Malicious web page.** All https navigation stays inside the
   WebView (an allowlist broke login, because the login flow
   redirects outside it). Non-https navigation only forwards safe
   external schemes (`tel`, `mailto`, `sms`, `smsto`, `geo`) to
   `ACTION_VIEW`; `http://` is blocked with an HTTPS-only toast,
   and `intent://`, `market://`, `file://`, `content://`,
   `javascript:`, `data:`, `blob:`, and `about:` navigations are
   blocked without opening anything. What is still enforced: quota
   JS is injected only on the exact host `muse.ai`, `SafeContainerBridge`
   has no method that returns cookies, tokens, or chat content,
   and download session cookies are read and sent ONLY to exact
   `muse.ai`. Remaining risk / trade-off: links inside chats open
   in the same WebView (do not log in to other services from chat
   links), and since v1.7.1 any https page opened in the WebView
   can trigger a download whose notification is visible in Android
   like a normal browser (there is no automatic opening or
   installation). Since v1.2.1, the address bar shows a red
   warning when the host is not `muse.ai`, and Safe Browsing is
   enabled.
3. **Session theft via JavaScript.** The bridge
   (`SafeContainerBridge`) only returns generic numbers/status.
   No method returns cookies, tokens, or chat content. Since
   v1.2.1, every bridge method first checks that the WebView is
   on `muse.ai` — calls from other pages are ignored.
4. **Download / backup leaks.** Downloads are HTTPS-only (`http://`,
   cleartext traffic, and mixed content remain disabled). Since
   v1.7.1, https downloads triggered from any host in the WebView
   are queued to Android's `DownloadManager` (validated MIME,
   CR/LF-sanitized headers) into the public Downloads folder —
   there is no automatic open or install. Since v1.7.2, if
   `DownloadManager` is unavailable or throws on enqueue, an in-app
   `HttpsURLConnection` fallback streams directly into the same
   Downloads sink (`MediaStore.Downloads` `IS_PENDING` on API 29+,
   2 GB cap, 15 s connect / 60 s read timeout, partial cleanup on
   error) with manual HTTPS-only redirects (max 5 hops, `http://`
   rejected with `REDIRECT-HTTP`, `userInfo`/backslash authority
   rejected). Session cookies are read and attached ONLY when the
   initial download host is exact `muse.ai`; for all other hosts
   `getCookie` is never called, and on any cross-host redirect the
   `Cookie` header is permanently stripped and never re-attached
   even if a later hop returns to `muse.ai`. `blob:` and `data:`
   downloads use a single-use `SecureRandom` nonce-bound JS bridge
   (`MCSafeDownloadBridge`, 32-byte nonce, 5-minute expiry,
   account-bound, sequential chunks <= 512 KB, 200 MB total cap,
   `fetch()` with `XMLHttpRequest` fallback, whitelisted JS error
   codes `[A-Z0-9-]{1,24}`, sanitized unique filenames without
   silent overwrite) — calls without a valid native-issued nonce
   are ignored. Failure toasts carry short diagnostic codes only
   (no URL, host, filename, or cookie). Trade-off: an https page in
   the WebView can trigger a visible download like a regular
   browser, without automatic open/install. The file chooser still
   only works on exact `muse.ai` pages. `allowBackup=false`, so
   WebView data never enters backups.
5. **Third parties.** No Firebase, analytics, ads, crash
   reporting, or network library besides `HttpURLConnection` /
   `HttpsURLConnection` (the HEAD probe and the in-app HTTPS
   download fallback) and the WebView itself. Nothing is sent to
   any host except `muse.ai` and user-triggered HTTPS download
   targets.

## What the app does NOT do

- Read, store, or show chat / assistant message content —
  **except the Room relay** (see below): only inside a room
  session, only the room members' own chats, only while the room
  is running and the "room running" banner is visible.
- Override `window.fetch` or hook the web `Notification`.
- Send data to any third-party server.
- Store tokens, cookies, or chat content in SharedPreferences —
  only labels, status, quota percentages, and generic counts.
- Use a hardcoded fallback action ID for
  `fetchSubscriptionAction`. If dynamic discovery fails, sync
  fails visibly (`onSyncFailed`).
- Hardcode secrets, API keys, URLs, or IPs.
- Use certificate pinning (see below).

## Room relay (v1.5.0) — a deliberate, controlled exception

Rooms let several Muse accounts work as a team. Muse has no
Muse-to-Muse channel, so the app relays the transcript: it types
a prompt into one member's WebView, reads the assistant reply,
and forwards it to the next member. This is the one place where
the app reads reply text, and it is deliberately narrow:

- **Opt-in and visible.** A room only runs when the user starts
  it, and a "room running" banner sits above every screen while
  it runs. The relay never touches chats outside a room session
  and never touches passwords or OTP.
- **Room chats only.** The relay only ever uses the WebViews of
  the room's members, only while the room is running.
- **Host-checked.** Before every turn and before every
  `evaluateJavascript` call, the relay verifies the WebView is
  on the exact host `muse.ai`. This matters because all https
  stays in-WebView: a member's WebView may be on any site the
  user opened from a chat link, and typing the room prompt into
  a foreign page would leak the transcript to that site. A
  WebView off `muse.ai` stops the run with a clear error.
- **No persistent hook.** Each step is a one-shot
  `evaluateJavascript` call: no `window.fetch` override, no
  Notification hook, no injected script that survives
  navigation. Every `evaluateJavascript` call has a 15 s
  timeout, so a destroyed WebView cannot hang a run forever.
- **Best-effort DOM, loud failure.** The muse.ai DOM was never
  verified against the live page; every composer/send-button/
  message selector is a guess from common chat-UI patterns. The
  relay tries several candidates, retries the composer for up
  to 20 s, polls for a reply for up to 180 s, and stops with a
  log entry + toast + notification whenever a guess fails —
  never silently.
- **Bounded.** At most 6 members per room, a per-run message
  cap (default 30, max 200), at most 2 revision rounds by
  default (max 5), and a quota guard that stops the run at
  90% weekly usage. Per-turn warm-up keeps at most 3 WebViews
  warm (the LRU limit) by re-warming each member right before
  its turn.
- **Stored room data stays on device.** Room names, topics,
  member account ids, messages, logs, and artifacts live in a
  separate prefs file (`mcsafe_rooms`), never in the accounts
  file. "Erase all data" clears rooms and roles too.

## Sleep and cache (v1.5.0)

- **Sleep** destroys one account's WebView to free RAM. The
  WebView profile (cookies/session) is untouched, so the login
  survives and the account wakes by rebuilding its WebView on
  next open. A sleeping account shows "Sleep" instead of a
  cookie/RAM status line.
- **Clear cache** clears the warm WebViews' cache plus the app's
  `cacheDir`. Cookies, WebStorage, and login sessions are NOT
  touched — it is not a logout. **Memory boost** clears the
  cache and sleeps all accounts.

## Hardening

**v1.2.1**

- Bridge host check on every method (see above).
- Turning off the app lock requires authentication first. The
  lock is a casual barrier, not encryption — cookies stay
  plaintext in the app data directory.
- Single-account mode: if the device WebView has no Multi-Profile
  support, adding a second account and importing accounts are
  blocked — otherwise all accounts would share one cookie jar.
- Release builds check the signing certificate SHA-256 fingerprint
  on launch and exit on mismatch. This stops casual repackaging
  only — a check in public source can be patched out by a
  serious attacker.
- Account import is limited to 1 MB and 100 accounts; if stored
  account data is corrupt, the app restores the last good backup
  instead of wiping the list.
- Logout waits for cookies to be cleared before reloading;
  file chooser only on `muse.ai` (downloads were broadened in
  v1.7.1 to any HTTPS host while keeping cookies strictly limited
  to `muse.ai`); Safe Browsing on; red address-bar warning off
  `muse.ai`.

**v1.7.2 — In-app HTTPS download fallback & diagnostic hardening**

- When `DownloadManager` fails to enqueue or is unavailable on OEM
  ROMs / Android 15, HTTPS downloads automatically fall back to an
  in-app `HttpsURLConnection` downloader on a daemon thread using
  `applicationContext`, streaming into the same `MediaStore` /
  Downloads sink (64 KB buffer, 2 GB cap, partial file deleted on
  any error).
- `instanceFollowRedirects = false`: 301/302/303/307/308 redirects
  are followed manually (max 5 hops), requiring HTTPS on every hop
  and permanently stripping `Cookie` on any cross-host redirect
  (`nextCookieAttached`). `Referer: https://muse.ai/` is sent only
  to exact `muse.ai`.
- `DownloadManager` path normalizes MIME strictly against RFC
  `token/token` before `setMimeType` and strips CR/LF/control chars
  from `Cookie` and `User-Agent` headers.
- `blob:`/`data:` JS bridge retries with `XMLHttpRequest`
  (`arraybuffer`) when `fetch()` fails and reports whitelisted
  `[A-Z0-9-]{1,24}` error codes; all download failure toasts show
  a leak-free diagnostic code without URL, host, filename, or
  cookie.

**v1.7.1 — HTTPS + blob/data downloads & navigation hardening**

- Any HTTPS download triggered in the WebView is handed to
  `DownloadManager` (visible notification, public Downloads,
  sanitized filename from RFC 5987 `filename*=` / `filename=` /
  MIME); `http://` and cleartext/mixed content stay blocked.
  Session cookies are read and sent ONLY for exact `muse.ai` —
  never fetched or attached for other hosts.
- `blob:` and `data:` downloads use a single-use nonce-bound JS
  bridge (`MCSafeDownloadBridge`): 32-byte `SecureRandom` nonce
  bound to the triggering account, 5-minute expiry, strict chunk
  sequence, 512 KB per-chunk cap, 200 MB total cap, streaming
  writes (`MediaStore.Downloads` `IS_PENDING` on API 29+, fallback
  on API 26–28), and partial cleanup on failure/abort/expiry.
- `shouldOverrideUrlLoading` only forwards safe external schemes
  (`tel`, `mailto`, `sms`, `smsto`, `geo`) to `ACTION_VIEW` and
  blocks `intent://`, `market://`, `file://`, `content://`,
  `javascript:`, `data:`, `blob:`, and `about:` navigations.

**v1.5.0 — audit fixes**

- Relay host check (see above) + 15 s `evaluateJavascript`
  timeout + per-turn WebView warm-up for 4-6 member rooms.
- Automatic quota sync actually fires (once per WebView, on its
  first `muse.ai` page load, silent on failure) — it previously
  only ran at cold start, when no WebView was warm yet.
- Account import reads with a 1 MB cap instead of loading the
  whole file first; roles gain a last-good backup like accounts
  and rooms; "Erase all data" clears rooms and roles; deleting
  an account removes it from its rooms.
- Widget refresh uses an explicit broadcast (the implicit one
  never reached the non-exported receiver); shortcut intents no
  longer open an account twice.
- Room warm-up passes the real file-chooser launcher (the old
  `{ _, _ -> false }` placeholder permanently disabled the file
  chooser of any account warmed for a room).

**v1.4.0 — anti-reversing (deterrents, not guarantees)**

- R8 full obfuscation with narrowed keep rules (only what the app
  needs to keep).
- Anti-debug check in release builds.
- Root / emulator detection, shown as warnings in Monitor.
- None of this stops a determined reverse engineer — it only
  raises the cost.

## Remaining risks

- **A logged-in WebView has full access to the `muse.ai` page.**
  This is inherent to a WebView container. Trust in the builder
  is still required; audit the source before each update.
- **No certificate pinning.** A MITM is possible if the device
  trusts an attacker-controlled root CA (e.g. rooted device, MDM
  profile). Pinning is intentionally not used: `muse.ai`
  certificates can change, and a wrong pin would break the app.
- **Visible sync failure.** If `muse.ai` changes its Next.js chunk
  layout, action-ID discovery fails and quota sync stops until the
  code is updated. This is deliberate: failing visibly is safer
  than silently using a stale ID.

## Keystore

The release keystore is stored in this repo as an AES-256-CBC
encrypted blob (`keystore.jks.enc.b64`). It is useless without
the passphrase, which is kept only in GitHub Secrets
(`KEYSTORE_ENC_PASSWORD`) and never committed. If the keystore
is lost, future releases cannot be signed with the same signature.

## Reporting a vulnerability

Do not open a public issue with exploit details. Report privately
to the repo owner with reproduction steps and the affected
version (`1.5.0-safe`).
