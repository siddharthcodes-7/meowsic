package com.surya.meowsic.data.security

import okhttp3.Dns
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.ResponseBody
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.Locale

/**
 * Shared security validators for HTTPS host allowlisting, SSRF blocking, WebSocket validation,
 * bounded HTTP reads, safe redirects, and canonical filesystem path containment.
 */
object SecurityValidators {

    const val MAX_REDIRECTS = 5
    const val DEFAULT_MAX_RESPONSE_BYTES = 5L * 1024L * 1024L

    val MEDIA_ID_REGEX = Regex("^[A-Za-z0-9_-]{6,32}$")

    val YOUTUBE_LOGIN_ALLOWED_HOSTS = setOf(
        "accounts.google.com",
        "accounts.youtube.com",
        "music.youtube.com",
        "www.youtube.com",
        "m.youtube.com",
        "consent.youtube.com",
        "myaccount.google.com",
        "consent.google.com",
        "gds.google.com",
        "www.google.com"
    )

    private val ALLOWED_LOGIN_HOSTS_REGEX = Regex(
        """^(?:[a-z0-9-]+\.)*(?:google|youtube)\.(?:com|net|org|[a-z]{2}|co\.[a-z]{2}|com\.[a-z]{2})$|^g\.co$|^(?:[a-z0-9-]+\.)*(?:gstatic|googleusercontent|googleapis|googlevideo)\.com$""",
        RegexOption.IGNORE_CASE
    )

    val SPOTIFY_ALLOWED_HOSTS = setOf(
        "open.spotify.com",
        "spotify.link",
        "spoti.fi"
    )

    val YOUTUBE_PLAYLIST_ALLOWED_HOSTS = setOf(
        "music.youtube.com",
        "www.youtube.com",
        "youtube.com",
        "m.youtube.com",
        "youtu.be"
    )

    val YOUTUBE_COOKIE_BASE_DOMAINS = setOf(
        "youtube.com",
        "googlevideo.com"
    )

    data class SafeHttpResult(
        val finalUrl: String,
        val body: String
    )

    /**
     * OkHttp Dns implementation that refuses loopback, private, link-local, CGNAT,
     * multicast, and internal hostnames before socket connections are opened.
     */
    val ssrfSafeDns: Dns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            if (isBlockedHostLiteral(hostname)) {
                throw UnknownHostException("Blocked non-public host: $hostname")
            }
            val resolved = Dns.SYSTEM.lookup(hostname)
            if (resolved.isEmpty() || resolved.any { isPrivateOrBlockedInetAddress(it) }) {
                throw UnknownHostException("Blocked private or internal IP resolution for host: $hostname")
            }
            return resolved
        }
    }

    /**
     * Returns trimmed [rawId] if it strictly matches [MEDIA_ID_REGEX], otherwise null.
     */
    fun sanitizeValidatedMediaId(rawId: String?): String? {
        val trimmed = rawId?.trim().orEmpty()
        return if (MEDIA_ID_REGEX.matches(trimmed)) trimmed else null
    }

    /**
     * Verifies that [targetFile] resolves strictly inside [baseDir] via canonical paths.
     */
    fun resolveContainedFile(baseDir: File, targetFile: File): File? {
        return runCatching {
            val baseCanonical = baseDir.canonicalFile
            val targetCanonical = targetFile.canonicalFile
            val prefix = baseCanonical.path.let { path ->
                if (path.endsWith(File.separator)) path else path + File.separator
            }
            if (targetCanonical.path.startsWith(prefix)) targetCanonical else null
        }.getOrNull()
    }

    /**
     * Resolves a single-segment [childName] safely inside [baseDir].
     */
    fun resolveContainedChild(baseDir: File, childName: String): File? {
        if (childName.isBlank() ||
            childName.contains('/') ||
            childName.contains('\\') ||
            childName.contains("..")
        ) {
            return null
        }
        return resolveContainedFile(baseDir, File(baseDir, childName))
    }

    /**
     * Validates an HTTPS URL against an explicit exact-host allowlist.
     */
    fun parseAllowedHttpsUrl(rawUrl: String?, allowedHosts: Set<String>): HttpUrl? {
        val trimmed = rawUrl?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() || it.isISOControl() }) {
            return null
        }
        val parsed = trimmed.toHttpUrlOrNull() ?: return null
        if (!parsed.isHttps) return null
        if (parsed.username.isNotEmpty() || parsed.password.isNotEmpty()) return null
        val host = parsed.host.lowercase(Locale.ROOT)
        if (host.isEmpty() || isBlockedHostLiteral(host)) return null
        return if (host in allowedHosts) parsed else null
    }

    /**
     * Checks whether [rawUrl] is an HTTPS URL permitted for the YouTube in-app WebView login flow.
     */
    fun isAllowedYouTubeLoginUrl(rawUrl: String?): Boolean {
        val trimmed = rawUrl?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() || it.isISOControl() }) {
            return false
        }
        val parsed = trimmed.toHttpUrlOrNull() ?: return false
        if (!parsed.isHttps || parsed.username.isNotEmpty() || parsed.password.isNotEmpty()) {
            return false
        }
        val host = parsed.host.lowercase(Locale.ROOT)
        if (host.isEmpty() || isBlockedHostLiteral(host)) return false
        return host in YOUTUBE_LOGIN_ALLOWED_HOSTS || ALLOWED_LOGIN_HOSTS_REGEX.matches(host)
    }

    /**
     * Checks whether [rawUrl] is specifically on https://music.youtube.com.
     */
    fun isYouTubeMusicMainHttpsUrl(rawUrl: String?): Boolean {
        val parsed = rawUrl?.trim()?.toHttpUrlOrNull() ?: return false
        return parsed.isHttps &&
            parsed.username.isEmpty() &&
            parsed.password.isEmpty() &&
            parsed.host.equals("music.youtube.com", ignoreCase = true)
    }

    /**
     * Verifies [rawUrl] uses HTTPS and its parsed host matches or is a subdomain of [allowedBaseDomains].
     */
    fun isDomainOrSubdomainHttps(rawUrl: String?, allowedBaseDomains: Set<String>): Boolean {
        val parsed = rawUrl?.trim()?.toHttpUrlOrNull() ?: return false
        if (!parsed.isHttps || parsed.username.isNotEmpty() || parsed.password.isNotEmpty()) {
            return false
        }
        val host = parsed.host.lowercase(Locale.ROOT)
        if (host.isEmpty() || isBlockedHostLiteral(host)) return false
        return allowedBaseDomains.any { domain ->
            host == domain || host.endsWith(".$domain")
        }
    }

    /**
     * Validates a custom Play Together WebSocket URL, requiring wss:// and a non-private host.
     * Returns normalized trimmed URL or null if unsafe/malformed.
     */
    fun validatePublicWssUrl(rawUrl: String?): String? {
        val trimmed = rawUrl?.trim().orEmpty()
        if (!trimmed.startsWith("wss://", ignoreCase = true)) return null
        if (trimmed.any { it.isWhitespace() || it.isISOControl() }) return null

        val httpsMirror = "https://" + trimmed.substring(6)
        val parsed = httpsMirror.toHttpUrlOrNull() ?: return null
        if (parsed.username.isNotEmpty() || parsed.password.isNotEmpty()) return null
        val host = parsed.host.lowercase(Locale.ROOT)
        if (host.isEmpty() || isBlockedHostLiteral(host)) return null

        // Preserve user's wss:// path/query cleanly while normalizing scheme casing
        return "wss://" + trimmed.substring(6)
    }

    /**
     * Executes an HTTPS GET request enforcing [allowedHosts], manual redirects capped at [maxRedirects]
     * (re-validating every redirect target against [allowedHosts]), and bounded body reading ([maxBytes]).
     * Note: pass a client with followRedirects(false), followSslRedirects(false), and dns(ssrfSafeDns).
     */
    fun executeSafeHttpsRequest(
        client: OkHttpClient,
        initialUrl: String,
        allowedHosts: Set<String>,
        headers: Map<String, String> = emptyMap(),
        maxRedirects: Int = MAX_REDIRECTS,
        maxBytes: Long = DEFAULT_MAX_RESPONSE_BYTES
    ): SafeHttpResult? {
        var currentUrl = parseAllowedHttpsUrl(initialUrl, allowedHosts) ?: return null
        var hops = 0

        while (true) {
            val reqBuilder = Request.Builder().url(currentUrl)
            headers.forEach { (k, v) -> reqBuilder.header(k, v) }

            client.newCall(reqBuilder.build()).execute().use { resp ->
                if (resp.code in listOf(301, 302, 303, 307, 308)) {
                    if (hops >= maxRedirects) return null
                    val location = resp.header("Location") ?: return null
                    val nextUrl = currentUrl.resolve(location) ?: return null
                    if (!nextUrl.isHttps ||
                        nextUrl.username.isNotEmpty() ||
                        nextUrl.password.isNotEmpty() ||
                        isBlockedHostLiteral(nextUrl.host) ||
                        nextUrl.host.lowercase(Locale.ROOT) !in allowedHosts
                    ) {
                        return null
                    }
                    currentUrl = nextUrl
                    hops++
                    continue
                }

                if (!resp.isSuccessful) return null
                val bodyText = readBoundedUtf8(resp.body, maxBytes) ?: return null
                return SafeHttpResult(
                    finalUrl = resp.request.url.toString(),
                    body = bodyText
                )
            }
        }
    }

    /**
     * Reads UTF-8 response body up to [maxBytes], aborting oversized payloads cleanly.
     */
    fun readBoundedUtf8(body: ResponseBody?, maxBytes: Long = DEFAULT_MAX_RESPONSE_BYTES): String? {
        if (body == null) return ""
        val declaredLength = body.contentLength()
        if (declaredLength > maxBytes) return null

        body.byteStream().use { input ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(8 * 1024)
            var totalRead = 0L
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                totalRead += read
                if (totalRead > maxBytes) return null
                out.write(buffer, 0, read)
            }
            return out.toString(Charsets.UTF_8.name())
        }
    }

    /**
     * Synchronously blocks localhost, internal host suffixes, obfuscated numeric/hex IPs,
     * and literal private/loopback/link-local IPv4 or IPv6 addresses without triggering DNS.
     */
    fun isBlockedHostLiteral(rawHost: String): Boolean {
        val cleaned = rawHost.trim()
            .removePrefix("[")
            .removeSuffix("]")
            .lowercase(Locale.ROOT)
        if (cleaned.isEmpty() || cleaned.any { it.isWhitespace() || it.isISOControl() }) {
            return true
        }
        if (cleaned == "localhost" ||
            cleaned.endsWith(".localhost") ||
            cleaned.endsWith(".local") ||
            cleaned.endsWith(".internal") ||
            cleaned.endsWith(".arpa")
        ) {
            return true
        }

        // Block single-integer or hex-encoded IPv4 obfuscation (e.g. 2130706433 or 0x7f000001)
        if (cleaned.all { it.isDigit() } || cleaned.startsWith("0x")) {
            return true
        }

        // If dotted digits/hex look like IPv4 (including octal forms like 0177.0.0.1), validate bytes directly
        val parts = cleaned.split('.')
        if (parts.size == 4 && parts.all { part ->
                part.isNotEmpty() && (part.all { it.isDigit() } || part.startsWith("0x"))
            }
        ) {
            // Disallow octal/hex multi-digit zero-prefixed IPv4 segments outright
            if (parts.any { (it.length > 1 && it.startsWith("0")) }) {
                return true
            }
            val octets = parts.map { it.toIntOrNull() ?: return true }
            if (octets.any { it !in 0..255 }) return true
            val addr = InetAddress.getByAddress(
                ByteArray(4) { idx -> octets[idx].toByte() }
            )
            return isPrivateOrBlockedInetAddress(addr)
        }

        // IPv6 literals always contain ':'
        if (cleaned.contains(':')) {
            val addr = runCatching { InetAddress.getByName(cleaned) }.getOrNull() ?: return true
            return isPrivateOrBlockedInetAddress(addr)
        }

        return false
    }

    /**
     * Checks whether a resolved [InetAddress] belongs to loopback, private, link-local,
     * CGNAT, documentation, or multicast ranges (including IPv4-mapped IPv6).
     */
    fun isPrivateOrBlockedInetAddress(address: InetAddress): Boolean {
        if (address.isAnyLocalAddress ||
            address.isLoopbackAddress ||
            address.isLinkLocalAddress ||
            address.isSiteLocalAddress ||
            address.isMulticastAddress
        ) {
            return true
        }

        return when (address) {
            is Inet4Address -> isBlockedIpv4Bytes(address.address)
            is Inet6Address -> isBlockedIpv6Bytes(address.address)
            else -> true
        }
    }

    private fun isBlockedIpv4Bytes(bytes: ByteArray): Boolean {
        if (bytes.size != 4) return true
        val b0 = bytes[0].toInt() and 0xFF
        val b1 = bytes[1].toInt() and 0xFF
        val b2 = bytes[2].toInt() and 0xFF

        return when {
            b0 == 0 -> true // 0.0.0.0/8
            b0 == 10 -> true // 10.0.0.0/8 (RFC 1918)
            b0 == 100 && (b1 and 0xC0) == 64 -> true // 100.64.0.0/10 (CGNAT)
            b0 == 127 -> true // 127.0.0.0/8 (loopback)
            b0 == 169 && b1 == 254 -> true // 169.254.0.0/16 (link-local / IMDS)
            b0 == 172 && b1 in 16..31 -> true // 172.16.0.0/12 (RFC 1918)
            b0 == 192 && b1 == 0 && b2 == 0 -> true // 192.0.0.0/24
            b0 == 192 && b1 == 0 && b2 == 2 -> true // 192.0.2.0/24
            b0 == 192 && b1 == 168 -> true // 192.168.0.0/16 (RFC 1918)
            b0 == 198 && (b1 == 18 || b1 == 19) -> true // 198.18.0.0/15
            b0 == 198 && b1 == 51 && b2 == 100 -> true // 198.51.100.0/24
            b0 == 203 && b1 == 0 && b2 == 113 -> true // 203.0.113.0/24
            b0 >= 224 -> true // Multicast + reserved 240.0.0.0/4
            else -> false
        }
    }

    private fun isBlockedIpv6Bytes(bytes: ByteArray): Boolean {
        if (bytes.size != 16) return true
        val b0 = bytes[0].toInt() and 0xFF
        val b1 = bytes[1].toInt() and 0xFF

        // Unique Local Addresses fc00::/7
        if ((b0 and 0xFE) == 0xFC) return true
        // Link-local fe80::/10
        if (b0 == 0xFE && (b1 and 0xC0) == 0x80) return true
        // Multicast ff00::/8
        if (b0 == 0xFF) return true

        // Unspecified (::) and loopback (::1)
        val prefixZeros = (0 until 15).all { bytes[it].toInt() == 0 }
        val last = bytes[15].toInt() and 0xFF
        if (prefixZeros && (last == 0 || last == 1)) return true

        // IPv4-mapped IPv6 ::ffff:x.x.x.x
        val mappedPrefix = (0 until 10).all { bytes[it].toInt() == 0 } &&
            (bytes[10].toInt() and 0xFF) == 0xFF &&
            (bytes[11].toInt() and 0xFF) == 0xFF
        if (mappedPrefix) {
            return isBlockedIpv4Bytes(bytes.copyOfRange(12, 16))
        }

        return false
    }
}
