package com.mca.app

import java.io.ByteArrayOutputStream
import java.net.URL
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.util.Base64
import java.util.Locale

enum class DownloadRoute {
    HTTPS_MANAGER,
    JS_BLOB_OR_DATA,
    REJECT_HTTPS_ONLY
}

enum class NavigationAction {
    LOAD_IN_WEBVIEW,
    OPEN_EXTERNAL,
    BLOCK_HTTP_TOAST,
    BLOCK_SILENT
}

enum class AbortReason {
    EXPIRED,
    BAD_SEQUENCE,
    INVALID_BASE64,
    CHUNK_TOO_LARGE,
    TOTAL_TOO_LARGE
}

data class BlobDownloadSession<T>(
    val nonce: String,
    val accountId: String,
    val fileName: String,
    val mimeType: String,
    val createdAtMs: Long,
    val expiresAtMs: Long,
    var nextSeq: Int = 0,
    var totalBytes: Long = 0L,
    val handle: T
)

sealed class ChunkDecision<out T> {
    data object Ignore : ChunkDecision<Nothing>()
    data class Accept<T>(val session: BlobDownloadSession<T>, val bytes: ByteArray) : ChunkDecision<T>()
    data class Abort<T>(val session: BlobDownloadSession<T>, val reason: AbortReason) : ChunkDecision<T>()
}

sealed class FinishDecision<out T> {
    data object Ignore : FinishDecision<Nothing>()
    data class Complete<T>(val session: BlobDownloadSession<T>) : FinishDecision<T>()
    data class Abort<T>(val session: BlobDownloadSession<T>, val reason: AbortReason) : FinishDecision<T>()
}

sealed class RedirectDecision {
    data class Follow(
        val targetUrl: String,
        val targetHost: String,
        val nextHopCount: Int,
        val cookieAttached: Boolean
    ) : RedirectDecision()

    data class Fail(val code: String) : RedirectDecision()
}

/**
 * Pure download and navigation security logic (zero Android imports) so it can
 * be unit-tested directly with kotlinc and shared without duplication by
 * SafeWebViewManager.
 */
object DownloadLogic {
    const val MUSE_HOST = "muse.ai"
    const val MAX_BLOB_BYTES = 200L * 1024L * 1024L
    const val MAX_HTTPS_BYTES = 2L * 1024L * 1024L * 1024L
    const val MAX_REDIRECTS = 5
    const val CONNECT_TIMEOUT_MS = 15_000
    const val READ_TIMEOUT_MS = 60_000
    const val STREAM_BUFFER_BYTES = 64 * 1024
    const val MAX_CHUNK_DECODED_BYTES = 512 * 1024
    const val JS_RAW_CHUNK_BYTES = 384 * 1024
    const val SESSION_TTL_MS = 5L * 60L * 1000L
    const val NONCE_BYTE_LENGTH = 32
    const val MAX_FILENAME_LENGTH = 120
    const val DEFAULT_FILENAME_BASE = "unduhan"

    val SAFE_EXTERNAL_SCHEMES: Set<String> = setOf("tel", "mailto", "sms", "smsto", "geo")

    private val ILLEGAL_FILENAME_CHARS: Set<Char> = setOf('<', '>', ':', '"', '|', '?', '*')
    private val EXTENSION_REGEX = Regex("^[a-zA-Z0-9]{1,10}$")
    private val MIME_TYPE_REGEX = Regex("^[a-z0-9][a-z0-9!#\$&^_.+-]*/[a-z0-9][a-z0-9!#\$&^_.+-]*\$")
    private val JS_ERROR_CODE_REGEX = Regex("^[A-Z0-9-]{1,24}$")
    private val STAGE_CLEAN_REGEX = Regex("[^A-Z0-9-]")
    private val CLASS_CLEAN_REGEX = Regex("[^A-Za-z0-9]")
    private val SCHEME_PREFIX_REGEX = Regex("^([a-zA-Z][a-zA-Z0-9+.-]*):")
    private val HEX_CHARS = "0123456789abcdef".toCharArray()
    private val secureRandom = SecureRandom()

    private val MIME_TO_EXTENSION: Map<String, String> = mapOf(
        "application/pdf" to "pdf",
        "image/png" to "png",
        "image/jpeg" to "jpg",
        "image/jpg" to "jpg",
        "image/gif" to "gif",
        "image/webp" to "webp",
        "image/svg+xml" to "svg",
        "text/plain" to "txt",
        "text/markdown" to "md",
        "text/x-markdown" to "md",
        "application/json" to "json",
        "text/json" to "json",
        "application/zip" to "zip",
        "application/x-zip-compressed" to "zip",
        "audio/mpeg" to "mp3",
        "audio/mp3" to "mp3",
        "video/mp4" to "mp4",
        "audio/wav" to "wav",
        "audio/x-wav" to "wav",
        "audio/wave" to "wav",
        "text/csv" to "csv",
        "application/csv" to "csv",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document" to "docx",
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" to "xlsx",
        "application/vnd.openxmlformats-officedocument.presentationml.presentation" to "pptx"
    )

    /** Exact host match only (subdomains like evil.muse.ai are NOT muse.ai). */
    fun isMuseHost(host: String?): Boolean {
        if (host.isNullOrBlank()) return false
        return host.lowercase(Locale.ROOT) == MUSE_HOST
    }

    /** Session cookies may ONLY be read/attached for https downloads on exact muse.ai. */
    fun shouldAttachDownloadCookie(scheme: String?, host: String?): Boolean {
        return scheme?.lowercase(Locale.ROOT) == "https" && isMuseHost(host)
    }

    /** Strips CR/LF, control, and non-ASCII chars to prevent HTTP header injection/rejection. */
    fun sanitizeHeaderValue(value: String?): String? {
        if (value.isNullOrEmpty()) return null
        val sb = StringBuilder(value.length)
        for (c in value) {
            if (c.code < 0x20 || c.code > 0x7E) continue
            sb.append(c)
        }
        return sb.toString().trim().takeIf { it.isNotEmpty() }
    }

    fun isRedirectStatus(statusCode: Int): Boolean =
        statusCode == 301 || statusCode == 302 || statusCode == 303 ||
            statusCode == 307 || statusCode == 308

    /** Once cookies are stripped on a cross-host hop, they stay stripped even if redirected back. */
    fun nextCookieAttached(prevAttached: Boolean, nextHost: String?): Boolean =
        prevAttached && isMuseHost(nextHost)

    fun decideRedirect(
        currentUrl: String,
        statusCode: Int,
        location: String?,
        hopCount: Int,
        cookieAttached: Boolean
    ): RedirectDecision {
        if (!isRedirectStatus(statusCode)) {
            return RedirectDecision.Fail(diagnosticHttpCode(statusCode))
        }
        if (hopCount >= MAX_REDIRECTS) {
            return RedirectDecision.Fail("REDIRECT-LIMIT")
        }
        val rawLoc = location?.trim()
        if (rawLoc.isNullOrEmpty() || rawLoc.any { it.code < 0x20 || it.code == 0x7F || it.isISOControl() }) {
            return RedirectDecision.Fail("REDIRECT-LOCATION")
        }

        // Catch non-http(s) explicit schemes before java.net.URL throws MalformedURLException.
        val explicitScheme = SCHEME_PREFIX_REGEX.find(rawLoc)?.groupValues?.get(1)?.lowercase(Locale.ROOT)
        if (explicitScheme != null) {
            if (explicitScheme == "http") return RedirectDecision.Fail("REDIRECT-HTTP")
            if (explicitScheme != "https") return RedirectDecision.Fail("REDIRECT-SCHEME")
        }

        val resolved = try {
            val base = URL(currentUrl)
            if (base.protocol.lowercase(Locale.ROOT) != "https" || base.host.isNullOrBlank()) {
                return RedirectDecision.Fail("REDIRECT-LOCATION")
            }
            // java.net.URL follows RFC 2396 and drops the last path segment for "?query"; preserve it per RFC 3986.
            if (rawLoc.startsWith("?")) {
                URL(currentUrl.substringBefore('#').substringBefore('?') + rawLoc)
            } else {
                URL(base, rawLoc)
            }
        } catch (_: Exception) {
            return RedirectDecision.Fail("REDIRECT-LOCATION")
        }

        val nextScheme = resolved.protocol.lowercase(Locale.ROOT)
        if (nextScheme == "http") return RedirectDecision.Fail("REDIRECT-HTTP")
        if (nextScheme != "https") return RedirectDecision.Fail("REDIRECT-SCHEME")

        // Reject userInfo and backslash in authority to prevent URL parser confusion across hosts.
        if (resolved.userInfo != null || resolved.authority?.contains('\\') == true) {
            return RedirectDecision.Fail("REDIRECT-LOCATION")
        }
        val nextHost = resolved.host?.takeIf { h -> h.isNotBlank() && h.none { it == '\\' || it.isWhitespace() } }
            ?: return RedirectDecision.Fail("REDIRECT-LOCATION")

        val targetUrl = resolved.toString().substringBefore('#')
        return RedirectDecision.Follow(
            targetUrl = targetUrl,
            targetHost = nextHost,
            nextHopCount = hopCount + 1,
            cookieAttached = nextCookieAttached(cookieAttached, nextHost)
        )
    }

    fun sanitizeJsErrorCode(code: String?, defaultCode: String = "BLOB"): String {
        val trimmed = code?.trim() ?: return defaultCode
        return if (JS_ERROR_CODE_REGEX.matches(trimmed)) trimmed else defaultCode
    }

    /** Formats a leak-free diagnostic code using only stage and sanitized exception simpleName. */
    fun diagnosticCode(stage: String, throwable: Throwable? = null): String {
        val cleanStage = STAGE_CLEAN_REGEX.replace(stage.trim().uppercase(Locale.ROOT), "")
            .ifEmpty { "ERR" }
        val rawName = throwable?.javaClass?.simpleName.orEmpty()
        val cleanName = CLASS_CLEAN_REGEX.replace(rawName, "").take(32)
        return if (cleanName.isNotEmpty()) "$cleanStage:$cleanName" else cleanStage
    }

    fun diagnosticHttpCode(statusCode: Int): String = "HTTP-$statusCode"

    fun diagnosticAbortCode(reason: AbortReason): String = when (reason) {
        AbortReason.EXPIRED -> "EXPIRED"
        AbortReason.BAD_SEQUENCE -> "SEQ"
        AbortReason.INVALID_BASE64 -> "B64"
        AbortReason.CHUNK_TOO_LARGE -> "CHUNK-LARGE"
        AbortReason.TOTAL_TOO_LARGE -> "TOO-LARGE"
    }

    fun decideDownloadRoute(scheme: String?): DownloadRoute {
        return when (scheme?.lowercase(Locale.ROOT)) {
            "https" -> DownloadRoute.HTTPS_MANAGER
            "blob", "data" -> DownloadRoute.JS_BLOB_OR_DATA
            else -> DownloadRoute.REJECT_HTTPS_ONLY
        }
    }

    /**
     * Navigation policy for WebViewClient.shouldOverrideUrlLoading:
     * - https stays in WebView
     * - safe external schemes (tel/mailto/sms/smsto/geo) open via ACTION_VIEW
     * - http is blocked with the HTTPS-only toast
     * - all other schemes (intent, market, file, content, javascript, data, blob, about, etc.)
     *   are silently blocked without launching anything.
     */
    fun decideNavigationAction(scheme: String?): NavigationAction {
        val normalized = scheme?.lowercase(Locale.ROOT) ?: return NavigationAction.BLOCK_SILENT
        return when {
            normalized == "https" -> NavigationAction.LOAD_IN_WEBVIEW
            normalized in SAFE_EXTERNAL_SCHEMES -> NavigationAction.OPEN_EXTERNAL
            normalized == "http" -> NavigationAction.BLOCK_HTTP_TOAST
            else -> NavigationAction.BLOCK_SILENT
        }
    }

    /** Generates a cryptographically random hex nonce (>= 32 random bytes = 64 hex chars). */
    fun generateNonce(
        byteLength: Int = NONCE_BYTE_LENGTH,
        random: SecureRandom = secureRandom
    ): String {
        require(byteLength >= NONCE_BYTE_LENGTH) {
            "Nonce must be at least $NONCE_BYTE_LENGTH bytes"
        }
        val bytes = ByteArray(byteLength)
        random.nextBytes(bytes)
        val out = CharArray(byteLength * 2)
        for (i in bytes.indices) {
            val v = bytes[i].toInt() and 0xFF
            out[i * 2] = HEX_CHARS[v ushr 4]
            out[i * 2 + 1] = HEX_CHARS[v and 0x0F]
        }
        return String(out)
    }

    /**
     * Parses RFC 5987 `filename*=` first (percent-decoded UTF-8), then falls back
     * to `filename=` (quoted or unquoted).
     */
    fun parseContentDispositionFilename(contentDisposition: String?): String? {
        if (contentDisposition.isNullOrBlank()) return null
        var extFilename: String? = null
        var plainFilename: String? = null

        for (rawPart in splitHeaderParameters(contentDisposition)) {
            val eqIdx = rawPart.indexOf('=')
            if (eqIdx <= 0) continue
            val key = rawPart.substring(0, eqIdx).trim().lowercase(Locale.ROOT)
            val rawVal = rawPart.substring(eqIdx + 1).trim()
            if (rawVal.isEmpty()) continue

            when (key) {
                "filename*" -> {
                    val decoded = decodeRfc5987Value(rawVal)
                    if (!decoded.isNullOrBlank() && extFilename == null) {
                        extFilename = decoded
                    }
                }
                "filename" -> {
                    val parsed = parsePlainHeaderValue(rawVal)
                    if (parsed.isNotBlank() && plainFilename == null) {
                        plainFilename = parsed
                    }
                }
            }
        }
        return extFilename ?: plainFilename
    }

    private fun splitHeaderParameters(header: String): List<String> {
        val parts = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var escaped = false
        for (c in header) {
            when {
                escaped -> {
                    current.append(c)
                    escaped = false
                }
                inQuotes && c == '\\' -> {
                    current.append(c)
                    escaped = true
                }
                c == '"' -> {
                    inQuotes = !inQuotes
                    current.append(c)
                }
                c == ';' && !inQuotes -> {
                    parts.add(current.toString())
                    current.setLength(0)
                }
                else -> current.append(c)
            }
        }
        if (current.isNotEmpty()) parts.add(current.toString())
        return parts
    }

    private fun decodeRfc5987Value(rawVal: String): String? {
        val unquoted = if (rawVal.length >= 2 && rawVal.startsWith("\"") && rawVal.endsWith("\"")) {
            rawVal.substring(1, rawVal.length - 1).trim()
        } else {
            rawVal.trim()
        }
        val firstQuote = unquoted.indexOf('\'')
        if (firstQuote < 0) return null
        val secondQuote = unquoted.indexOf('\'', firstQuote + 1)
        if (secondQuote < 0) return null

        val charsetName = unquoted.substring(0, firstQuote).trim()
        val encoded = unquoted.substring(secondQuote + 1)
        if (encoded.isEmpty()) return null

        val charset = when (charsetName.uppercase(Locale.ROOT)) {
            "", "UTF-8", "UTF8" -> StandardCharsets.UTF_8
            "ISO-8859-1", "LATIN1" -> StandardCharsets.ISO_8859_1
            else -> runCatching { Charset.forName(charsetName) }.getOrDefault(StandardCharsets.UTF_8)
        }
        return percentDecode(encoded, charset)
    }

    fun percentDecodeUtf8(encoded: String): String = percentDecode(encoded, StandardCharsets.UTF_8)

    private fun percentDecode(encoded: String, charset: Charset): String {
        val out = ByteArrayOutputStream(encoded.length)
        var i = 0
        while (i < encoded.length) {
            val c = encoded[i]
            if (c == '%' && i + 2 < encoded.length) {
                val hi = hexDigit(encoded[i + 1])
                val lo = hexDigit(encoded[i + 2])
                if (hi >= 0 && lo >= 0) {
                    out.write((hi shl 4) or lo)
                    i += 3
                    continue
                }
            }
            val bytes = c.toString().toByteArray(charset)
            out.write(bytes, 0, bytes.size)
            i++
        }
        return String(out.toByteArray(), charset)
    }

    private fun hexDigit(c: Char): Int = when (c) {
        in '0'..'9' -> c - '0'
        in 'a'..'f' -> c - 'a' + 10
        in 'A'..'F' -> c - 'A' + 10
        else -> -1
    }

    private fun parsePlainHeaderValue(rawVal: String): String {
        if (rawVal.length >= 2 && rawVal.startsWith("\"") && rawVal.endsWith("\"")) {
            val inner = rawVal.substring(1, rawVal.length - 1)
            val sb = StringBuilder(inner.length)
            var i = 0
            while (i < inner.length) {
                val c = inner[i]
                if (c == '\\' && i + 1 < inner.length && (inner[i + 1] == '"' || inner[i + 1] == '\\')) {
                    sb.append(inner[i + 1])
                    i += 2
                } else {
                    sb.append(c)
                    i++
                }
            }
            return sb.toString()
        }
        return rawVal.trim()
    }

    fun extractDataUrlMime(url: String?): String? {
        if (url.isNullOrBlank()) return null
        if (!url.startsWith("data:", ignoreCase = true)) return null
        val commaIdx = url.indexOf(',')
        if (commaIdx <= 5) return null
        val meta = url.substring(5, commaIdx)
        val mime = meta.substringBefore(';')
        return normalizeMimeType(mime)?.takeIf { it.length <= 100 }
    }

    fun normalizeMimeType(mimeType: String?): String? {
        if (mimeType.isNullOrBlank()) return null
        val clean = mimeType.substringBefore(';').trim().lowercase(Locale.ROOT)
        if (clean.length > 255 || !MIME_TYPE_REGEX.matches(clean)) return null
        return clean
    }

    fun extensionFromMime(
        mimeType: String?,
        platformFallback: ((String) -> String?)? = null
    ): String? {
        val clean = normalizeMimeType(mimeType) ?: return null
        MIME_TO_EXTENSION[clean]?.let { return it }
        val fallback = platformFallback?.invoke(clean)?.trim()?.lowercase(Locale.ROOT)
        if (!fallback.isNullOrBlank() && EXTENSION_REGEX.matches(fallback)) {
            return fallback
        }
        return null
    }

    /**
     * Resolves a safe download filename:
     * 1. Content-Disposition `filename*=` (RFC 5987) then `filename=`
     * 2. Fallback (e.g. URLUtil.guessFileName)
     * 3. Appends extension from MIME if missing, then sanitizes and caps at 120 chars.
     */
    fun resolveDownloadFileName(
        url: String?,
        contentDisposition: String?,
        mimeType: String?,
        guessedFallback: String? = null,
        platformMimeExt: ((String) -> String?)? = null
    ): String {
        val normalizedMime = normalizeMimeType(mimeType)
        val effectiveMime = if (normalizedMime == null || normalizedMime == "application/octet-stream") {
            extractDataUrlMime(url) ?: normalizedMime
        } else {
            normalizedMime
        }

        val fromCd = parseContentDispositionFilename(contentDisposition)
        val cleanedCd = fromCd?.let { stripUnsafeAndEdges(it) }
        if (!cleanedCd.isNullOrEmpty()) {
            return sanitizeFileName(cleanedCd, effectiveMime, platformMimeExt)
        }

        val isDataUrl = url?.startsWith("data:", ignoreCase = true) == true
        var fallback = guessedFallback?.trim().orEmpty()
        if (isDataUrl && (fallback.isEmpty() || fallback.equals("downloadfile.bin", ignoreCase = true))) {
            fallback = ""
        } else if (fallback.endsWith(".bin", ignoreCase = true)) {
            val mimeExt = extensionFromMime(effectiveMime, platformMimeExt)
            if (mimeExt != null && mimeExt != "bin" && effectiveMime != "application/octet-stream") {
                fallback = fallback.dropLast(4)
            }
        }

        return sanitizeFileName(fallback, effectiveMime, platformMimeExt)
    }

    /**
     * Sanitizes a filename:
     * - takes last segment after `/` and `\`
     * - strips control characters and `<>:"|?*`
     * - trims leading/trailing dots and whitespace
     * - appends MIME extension if filename has no extension
     * - limits total length to 120 chars while preserving extension
     * - falls back to `"unduhan"` (+ extension) when empty.
     */
    fun sanitizeFileName(
        rawName: String?,
        mimeType: String? = null,
        platformMimeExt: ((String) -> String?)? = null
    ): String {
        val cleaned = stripUnsafeAndEdges(rawName.orEmpty())
        val mimeExt = extensionFromMime(mimeType, platformMimeExt)

        if (cleaned.isEmpty()) {
            return if (!mimeExt.isNullOrEmpty()) {
                "$DEFAULT_FILENAME_BASE.$mimeExt"
            } else {
                DEFAULT_FILENAME_BASE
            }
        }

        var candidate = cleaned
        val (_, existingExt) = splitBaseAndExtension(candidate)
        if (existingExt.isEmpty() && !mimeExt.isNullOrEmpty()) {
            candidate = "$candidate.$mimeExt"
        }

        return truncatePreservingExtension(candidate, MAX_FILENAME_LENGTH)
    }

    /**
     * Ensures a unique filename without silent overwrite by appending `" (1)"`, `" (2)"`, etc.
     * before the extension while keeping the total length within [MAX_FILENAME_LENGTH].
     */
    fun ensureUniqueFileName(
        desiredName: String,
        exists: (String) -> Boolean
    ): String {
        val safeDesired = truncatePreservingExtension(
            stripUnsafeAndEdges(desiredName).ifEmpty { DEFAULT_FILENAME_BASE },
            MAX_FILENAME_LENGTH
        )
        if (!exists(safeDesired)) return safeDesired

        val (base, extWithDot) = splitBaseAndExtension(safeDesired)
        for (i in 1..10_000) {
            val suffix = " ($i)"
            val maxBaseLen = (MAX_FILENAME_LENGTH - suffix.length - extWithDot.length).coerceAtLeast(1)
            val trimmedBase = base.take(maxBaseLen).trimEnd('.', ' ').ifEmpty {
                DEFAULT_FILENAME_BASE.take(maxBaseLen)
            }
            val candidate = "$trimmedBase$suffix$extWithDot"
            if (!exists(candidate)) return candidate
        }
        val fallbackSuffix = " (${System.currentTimeMillis()})"
        val maxBaseLen = (MAX_FILENAME_LENGTH - fallbackSuffix.length - extWithDot.length).coerceAtLeast(1)
        return "${base.take(maxBaseLen).trimEnd('.', ' ')}$fallbackSuffix$extWithDot"
    }

    private fun stripUnsafeAndEdges(raw: String): String {
        val lastSep = raw.lastIndexOfAny(charArrayOf('/', '\\'))
        val segment = if (lastSep >= 0) raw.substring(lastSep + 1) else raw
        val sb = StringBuilder(segment.length)
        for (c in segment) {
            if (c.code < 0x20 || c.code == 0x7F || c.isISOControl()) continue
            if (c in ILLEGAL_FILENAME_CHARS) continue
            sb.append(c)
        }
        return sb.toString().trim { it == '.' || it == ' ' || it.isWhitespace() }
    }

    internal fun splitBaseAndExtension(name: String): Pair<String, String> {
        val dotIdx = name.lastIndexOf('.')
        if (dotIdx <= 0 || dotIdx >= name.length - 1) return name to ""
        val ext = name.substring(dotIdx + 1)
        if (!EXTENSION_REGEX.matches(ext)) return name to ""
        return name.substring(0, dotIdx) to ".$ext"
    }

    private fun truncatePreservingExtension(name: String, maxLen: Int): String {
        if (name.length <= maxLen) return name
        val (base, extWithDot) = splitBaseAndExtension(name)
        if (extWithDot.isNotEmpty() && extWithDot.length < maxLen) {
            val maxBase = maxLen - extWithDot.length
            val trimmedBase = base.take(maxBase).trimEnd('.', ' ')
            val finalBase = trimmedBase.ifEmpty { DEFAULT_FILENAME_BASE.take(maxBase) }
            return "$finalBase$extWithDot"
        }
        return name.take(maxLen).trimEnd('.', ' ').ifEmpty { DEFAULT_FILENAME_BASE }
    }
}

/**
 * Thread-safe state machine for single-use, nonce-bound blob/data download sessions.
 * Enforces: active nonce match, accountId binding, TTL expiry, strict sequence ordering,
 * per-chunk decoded size cap, total byte cap, and single-use consumption on finish/fail/abort.
 */
class BlobSessionStore<T>(
    private val maxChunkDecodedBytes: Int = DownloadLogic.MAX_CHUNK_DECODED_BYTES,
    private val maxTotalBytes: Long = DownloadLogic.MAX_BLOB_BYTES,
    private val ttlMs: Long = DownloadLogic.SESSION_TTL_MS,
    private val nowMs: () -> Long = { System.currentTimeMillis() },
    private val nonceGenerator: () -> String = { DownloadLogic.generateNonce() }
) {
    private val lock = Any()
    private val sessions = HashMap<String, BlobDownloadSession<T>>()
    private val maxBase64Chars = ((maxChunkDecodedBytes + 2) / 3) * 4

    fun createSession(
        accountId: String,
        fileName: String,
        mimeType: String,
        handle: T
    ): BlobDownloadSession<T> = synchronized(lock) {
        var nonce = nonceGenerator()
        while (sessions.containsKey(nonce)) {
            nonce = nonceGenerator()
        }
        val now = nowMs()
        val session = BlobDownloadSession(
            nonce = nonce,
            accountId = accountId,
            fileName = fileName,
            mimeType = mimeType,
            createdAtMs = now,
            expiresAtMs = now + ttlMs,
            nextSeq = 0,
            totalBytes = 0L,
            handle = handle
        )
        sessions[nonce] = session
        session
    }

    fun onChunk(
        accountId: String,
        nonce: String?,
        seq: Int,
        base64: String?
    ): ChunkDecision<T> = synchronized(lock) {
        if (nonce.isNullOrBlank()) return ChunkDecision.Ignore
        val session = sessions[nonce] ?: return ChunkDecision.Ignore
        // Wrong WebView/account: ignore without disrupting the owner's session.
        if (session.accountId != accountId) return ChunkDecision.Ignore

        if (nowMs() > session.expiresAtMs) {
            sessions.remove(nonce)
            return ChunkDecision.Abort(session, AbortReason.EXPIRED)
        }
        if (seq != session.nextSeq) {
            sessions.remove(nonce)
            return ChunkDecision.Abort(session, AbortReason.BAD_SEQUENCE)
        }
        if (base64 == null) {
            sessions.remove(nonce)
            return ChunkDecision.Abort(session, AbortReason.INVALID_BASE64)
        }
        // Guard against oversized base64 strings before allocating a decoded buffer.
        if (base64.length > maxBase64Chars + 1024) {
            sessions.remove(nonce)
            return ChunkDecision.Abort(session, AbortReason.CHUNK_TOO_LARGE)
        }

        val decoded = try {
            val compact = if (base64.indexOf('\n') >= 0 || base64.indexOf('\r') >= 0) {
                base64.replace("\r", "").replace("\n", "")
            } else {
                base64
            }
            if (compact.length > maxBase64Chars) {
                sessions.remove(nonce)
                return ChunkDecision.Abort(session, AbortReason.CHUNK_TOO_LARGE)
            }
            Base64.getDecoder().decode(compact)
        } catch (_: IllegalArgumentException) {
            sessions.remove(nonce)
            return ChunkDecision.Abort(session, AbortReason.INVALID_BASE64)
        }

        if (decoded.size > maxChunkDecodedBytes) {
            sessions.remove(nonce)
            return ChunkDecision.Abort(session, AbortReason.CHUNK_TOO_LARGE)
        }
        val nextTotal = session.totalBytes + decoded.size.toLong()
        if (nextTotal > maxTotalBytes) {
            sessions.remove(nonce)
            return ChunkDecision.Abort(session, AbortReason.TOTAL_TOO_LARGE)
        }

        session.nextSeq = seq + 1
        session.totalBytes = nextTotal
        ChunkDecision.Accept(session, decoded)
    }

    fun onFinish(accountId: String, nonce: String?): FinishDecision<T> = synchronized(lock) {
        if (nonce.isNullOrBlank()) return FinishDecision.Ignore
        val session = sessions[nonce] ?: return FinishDecision.Ignore
        if (session.accountId != accountId) return FinishDecision.Ignore

        sessions.remove(nonce)
        if (nowMs() > session.expiresAtMs) {
            return FinishDecision.Abort(session, AbortReason.EXPIRED)
        }
        FinishDecision.Complete(session)
    }

    fun onFail(accountId: String, nonce: String?): BlobDownloadSession<T>? = synchronized(lock) {
        if (nonce.isNullOrBlank()) return null
        val session = sessions[nonce] ?: return null
        if (session.accountId != accountId) return null
        sessions.remove(nonce)
        session
    }

    fun abortByNonce(nonce: String): BlobDownloadSession<T>? = synchronized(lock) {
        sessions.remove(nonce)
    }

    fun removeExpired(): List<BlobDownloadSession<T>> = synchronized(lock) {
        val now = nowMs()
        val expiredKeys = sessions.values.filter { now > it.expiresAtMs }.map { it.nonce }
        expiredKeys.mapNotNull { sessions.remove(it) }
    }

    fun removeForAccount(accountId: String): List<BlobDownloadSession<T>> = synchronized(lock) {
        val keys = sessions.values.filter { it.accountId == accountId }.map { it.nonce }
        keys.mapNotNull { sessions.remove(it) }
    }

    fun hasActiveFileName(fileName: String): Boolean = synchronized(lock) {
        sessions.values.any { it.fileName.equals(fileName, ignoreCase = true) }
    }

    fun activeSessionCount(): Int = synchronized(lock) { sessions.size }
}
