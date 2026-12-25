// Ported for Zahid Brave Patches from jkennethcarino/adobo (GPL-3.0). Original authors retain copyright.
package zahid.adobo.patches.all.contentblocker.hosts

import java.io.File
import java.net.IDN
import java.net.Inet6Address
import java.net.InetAddress
import java.net.URI

class HostsBlocker private constructor(
    private val blocklist: HashSet<String>,
) {
    /**
     * Checks if the given [host] is blocked based on the blocklist.
     *
     * When [wildcard] is true (default), subdomain matching is performed. For example, if
     * "example.com" is in the blocklist, then "example.com", "www.example.com", and
     * "sub.www.example.com" would all be considered blocked. When [wildcard] is false,
     * only exact host matches will be considered blocked.
     *
     * @param host The host to check.
     * @param wildcard Whether to enable subdomain (wildcard) matching. Defaults to true.
     * @return true if the host is blocked, false otherwise.
     */
    fun isBlocked(
        host: String,
        wildcard: Boolean = true,
    ): Boolean {
        if (host.isBlank()) return false

        var normalizedHost = normalizeDomain(host)
            .let(::extractHost)
            ?.takeIf(::isHostValid)
            ?: return false

        if (blocklist.contains(normalizedHost)) {
            return true
        }
        if (!wildcard) return false

        while (normalizedHost.contains(DOT_CHAR)) {
            normalizedHost = normalizedHost.substringAfter(DOT_CHAR)
            if (blocklist.contains(normalizedHost)) {
                return true
            }
        }
        return false
    }

    fun close() {
        blocklist.clear()
    }

    /**
     * Normalizes a domain name to its ASCII-compatible form (Punycode) and in lowercase.
     *
     * @param domain The domain name to be normalized.
     * @return The normalized domain name in lowercase (e.g., "example.com" or "xn--48j0a0b.com").
     */
    private fun normalizeDomain(domain: String): String {
        val trimmedDomain = domain.trim().trimEnd('.')
        return runCatching { IDN.toASCII(trimmedDomain) }
            .getOrDefault(domain)
            .lowercase()
    }

    companion object {
        private const val COMMENT_CHAR = '#'
        private const val SPACE_CHAR = ' '
        private const val DOT_CHAR = '.'

        private const val MAX_DOMAIN_LENGTH = 253
        private const val MAX_PARTS = 127
        private const val MIN_PARTS = 2
        private const val MAX_PARTS_LENGTH = 63

        private val RESERVED_HOSTNAMES = setOf(
            "localhost",
            "localhost6",
            "localhost.localdomain",
            "localhost6.localdomain6",
            "local",
            "broadcasthost",

            // IPv4
            "127.0.0.1",
            "0.0.0.0",

            // IPv6
            "::1",
            "ip6-localhost",
            "ip6-loopback",
            "ip6-localnet",
            "ip6-mcastprefix",
            "ip6-allnodes",
            "ip6-allrouters",
            "ip6-allhosts",
        )

        /**
         * Creates an [HostsBlocker] instance by reading a blocklist from the given [file].
         *
         * @param file The file containing the blocklist.
         * @return An instance of [HostsBlocker] initialized with the blocklist from the file.
         */
        fun fromFile(file: File): HostsBlocker {
            val blocklist = hashSetOf<String>()
            file.useLines { lines ->
                parseLines(lines, blocklist)
            }
            return HostsBlocker(blocklist)
        }

        /**
         * Creates an [HostsBlocker] instance by parsing a blocklist from the
         * given multiline [input] string.
         *
         * @param input The multiline string containing the blocklist.
         * @return An instance of [HostsBlocker] initialized with the blocklist from the
         *   input string.
         */
        fun fromString(input: String): HostsBlocker {
            val blocklist = hashSetOf<String>()
            val lines = input.lineSequence()
            parseLines(lines, blocklist)
            return HostsBlocker(blocklist)
        }

        /**
         * Extracts the host from a given [input] string, which may be a URL or a hostname.
         *
         * @param input The input string.
         * @return The extracted host, or `null` if extraction fails.
         */
        fun extractHost(input: String): String? {
            val urlWithScheme = if (input.contains("://")) input else "http://$input"
            return runCatching { URI.create(urlWithScheme).host }.getOrNull()
        }

        /**
         * Parses blocklist lines and adds valid hosts to the output set.
         *
         * @param lines Sequence of lines to parse.
         * @param out Mutable set to store valid hosts.
         */
        private fun parseLines(
            lines: Sequence<String>,
            out: MutableSet<String>,
        ) {
            for (line in lines) {
                // 0.0.0.0 example.com # comment here -> 0.0.0.0 example.com
                // example.com # comment here         -> example.com
                // # comment only                     -> (ignored)
                val trimmed = line.substringBefore(COMMENT_CHAR).trim()
                if (trimmed.isBlank() || trimmed.startsWith("@@")) continue

                // 0.0.0.0 example.com     -> example.com
                // https://example.com/ads -> example.com
                // http://ads.example.com  -> ads.example.com
                // Whitespace-tokenize (space/tab), multiple domains per line:
                // 0.0.0.0 a.com b.com / 127.0.0.1\tc.com / plain d.com
                val tokens = trimmed.split(Regex("\\s+"))
                // In a standard hosts row the first token is the address to
                // which the following hostnames map, not a hostname to block.
                // Skip any valid IPv4/IPv6 mapping address, not just loopback
                // and 0.0.0.0. Plain domain/URL lists remain supported.
                val hostTokens = if (isHostsAddressToken(tokens.first())) {
                    tokens.drop(1)
                } else {
                    tokens
                }
                for (token in hostTokens) {
                    val host = normalizeCandidate(token) ?: continue
                    if (host in RESERVED_HOSTNAMES) continue
                    if (isHostValid(host)) {
                        out.add(host.lowercase())
                    }
                }
            }
        }

        /**
         * Validates a host string based on length and format constraints.
         *
         * @param input The host string to validate.
         * @return true if the host is valid, false otherwise.
         */
        private fun isHostValid(input: String): Boolean {
            if (input.isBlank() || input.length > MAX_DOMAIN_LENGTH) return false
            if (input.startsWith(DOT_CHAR) || input.endsWith(DOT_CHAR)) return false

            val parts = input.split(DOT_CHAR)
            if (parts.size !in MIN_PARTS..MAX_PARTS) return false

            if (parts.any { !isValidDomainLabel(it) }) return false
            // Hosts blocker blocks domain names, not IP addresses
            // (Zahid decision 25 Dec 2026: reject IP-as-domain).
            if (parts.all { part -> part.all { it in '0'..'9' } }) return false
            return true
        }

        /**
         * Normalizes adblock-style candidates and trailing-dot
         * domains to a plain host.
         */
        private fun normalizeCandidate(candidate: String): String? {
            var value = candidate.trim()
            if (value.startsWith("||")) value = value.removePrefix("||")
            if (value.startsWith("*.")) value = value.removePrefix("*.")
            value = value.substringBefore('^').substringBefore('$')
            val host = extractHost(value) ?: return null
            return host.trimEnd('.')
        }

        private fun isValidDomainLabel(label: String): Boolean {
            if (label.isEmpty() || label.length > MAX_PARTS_LENGTH) return false
            if (!isAsciiAlphaNumeric(label.first()) || !isAsciiAlphaNumeric(label.last())) return false
            return label.all { isAsciiAlphaNumeric(it) || it == '-' }
        }

        private fun isAsciiAlphaNumeric(char: Char): Boolean =
            char in 'a'..'z' || char in 'A'..'Z' || char in '0'..'9'

        private fun isHostsAddressToken(token: String): Boolean {
            val ipv4Parts = token.split(DOT_CHAR)
            if (ipv4Parts.size == 4 && ipv4Parts.all { part ->
                    part.isNotEmpty() && part.length <= 3 &&
                        part.all { it in '0'..'9' } &&
                        part.toIntOrNull()?.let { it in 0..255 } == true
                }
            ) return true

            // Only ask InetAddress to parse tokens containing a colon; this
            // avoids DNS lookups and covers IPv6 literals (including :: forms).
            if (!token.contains(':')) return false
            return runCatching { InetAddress.getByName(token) is Inet6Address }
                .getOrDefault(false)
        }
    }
}
