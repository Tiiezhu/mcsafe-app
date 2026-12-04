# Security Audit — MCSafe App

**Date:** 2026-12-04. **Scope:** static review of the full source at v1.2.0, plus an adversarial review by an uncensored model (Inferway `qwen3.8-27b-uncensored`, 1 call). No dynamic testing; no APK was audited at this stage.

## Verdict

No critical remotely-exploitable vulnerability. No malware indicators.

- No secrets in code, no `http://` URLs, only host `https://muse.ai`.
- No dynamic code loading, no reflection-based loading, no web-contents debugging.
- No Firebase, analytics, ads, or third-party network libraries.
- Permissions are minimal: `INTERNET`, `POST_NOTIFICATIONS`, `USE_BIOMETRIC`.
- `allowBackup=false`, cleartext off, mixed content blocked, file/content access off.

## Findings

**3 High** — cookie sharing across accounts when the WebView has no Multi-Profile support; all https staying in the WebView (phishing via in-chat links); the JS bridge callable from any origin.

**3 Medium** — app lock could be disabled without authentication; no self-signature check; unbounded account import, and corrupt account data could wipe the list.

**~10 Low** — logout race, unvalidated stored target URL, downloads from any https host, file chooser from any origin, Safe Browsing not explicit, plain-text address bar, unpinned GitHub Actions, outdated dependencies, and the encrypted keystore blob in the repo.

## Resolution

All High and Medium findings, and the actionable Low findings, were fixed in **v1.2.1**: bridge host check, single-account mode, app-lock authentication, signature check, import limits + backup restore, muse.ai-only downloads and file chooser, Safe Browsing, address-bar warning, and pinned GitHub Actions. The keystore blob stays in the repo deliberately — see [SECURITY.md](SECURITY.md).

**Note:** a static source audit is not a "virus-free" verdict on a binary. The release APK was separately verified: its signing-certificate fingerprint matches the release keystore, and a static APK scan found no secrets, no third-party hosts, and no unexpected code.
