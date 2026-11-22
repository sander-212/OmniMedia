package dev.sander212.omnimedia.core.network

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.okhttp.OkHttp
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

private object Ipv4PreferredDns : Dns {
    override fun lookup(hostname: String): List<InetAddress> {
        val addresses = Dns.SYSTEM.lookup(hostname)
        val ipv4 = addresses.filterIsInstance<Inet4Address>()
        val ipv6 = addresses.filterIsInstance<Inet6Address>()
        return if (ipv4.isNotEmpty()) ipv4 + ipv6 else addresses
    }
}

/**
 * Resolves public hostnames via DNS-over-HTTPS (Cloudflare / Google without ECS)
 * before falling back to system DNS. This avoids ISP/router DNS returning
 * broken or blocked CloudFront edge POPs (e.g. TCP 443 timeouts on specific POPs)
 * while still preserving normal system DNS behavior when DoH is unavailable
 * or on IPv6-only networks.
 */
private object DohResilientDns : Dns {
    private val ipv4Regex = Regex("""^(\d{1,3}\.){3}\d{1,3}$""")

    private data class CacheEntry(
        val addresses: List<InetAddress>,
        val expiresAtMs: Long
    )

    private val cache = ConcurrentHashMap<String, CacheEntry>()
    private val hostLocks = ConcurrentHashMap<String, Any>()

    @Volatile
    private var dohCooldownUntilMs: Long = 0L

    private val dohClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(Ipv4PreferredDns)
            .connectTimeout(3, TimeUnit.SECONDS)
            .readTimeout(3, TimeUnit.SECONDS)
            .callTimeout(4, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    override fun lookup(hostname: String): List<InetAddress> {
        if (shouldUseSystemDnsOnly(hostname)) {
            return Ipv4PreferredDns.lookup(hostname)
        }

        val systemResult = runCatching { Ipv4PreferredDns.lookup(hostname) }
        val systemAddresses = systemResult.getOrNull().orEmpty()

        // On IPv6-only (NAT64) networks, system DNS returns only IPv6 addresses.
        if (systemAddresses.isNotEmpty() && systemAddresses.none { it is Inet4Address }) {
            return systemAddresses
        }

        val dohAddresses = resolveViaDohCached(hostname)
        if (dohAddresses.isEmpty()) {
            return systemResult.getOrThrow()
        }

        val merged = LinkedHashMap<String, InetAddress>()
        for (addr in dohAddresses) {
            val key = addr.hostAddress ?: continue
            merged.putIfAbsent(key, addr)
        }
        for (addr in systemAddresses) {
            val key = addr.hostAddress ?: continue
            merged.putIfAbsent(key, addr)
        }
        return merged.values.toList()
    }

    private fun shouldUseSystemDnsOnly(hostname: String): Boolean {
        return hostname.isBlank() ||
            !hostname.contains('.') ||
            hostname.contains(':') ||
            ipv4Regex.matches(hostname) ||
            hostname.endsWith(".local", ignoreCase = true) ||
            hostname.endsWith(".localdomain", ignoreCase = true)
    }

    private fun resolveViaDohCached(hostname: String): List<InetAddress> {
        val now = System.currentTimeMillis()
        cache[hostname]?.let { entry ->
            if (now < entry.expiresAtMs) return entry.addresses
        }
        if (now < dohCooldownUntilMs) return emptyList()

        val lock = hostLocks.computeIfAbsent(hostname) { Any() }
        synchronized(lock) {
            val recheckNow = System.currentTimeMillis()
            cache[hostname]?.let { entry ->
                if (recheckNow < entry.expiresAtMs) return entry.addresses
            }
            if (recheckNow < dohCooldownUntilMs) return emptyList()

            val resolved = queryDohProviders(hostname)
            if (resolved != null && resolved.first.isNotEmpty()) {
                val ttlMs = resolved.second.coerceIn(60L, 300L) * 1_000L
                cache[hostname] = CacheEntry(
                    addresses = resolved.first,
                    expiresAtMs = System.currentTimeMillis() + ttlMs
                )
                return resolved.first
            }

            dohCooldownUntilMs = System.currentTimeMillis() + 15_000L
            return emptyList()
        }
    }

    private fun queryDohProviders(hostname: String): Pair<List<InetAddress>, Long>? {
        val encoded = URLEncoder.encode(hostname, "UTF-8")
        val endpoints = listOf(
            "https://cloudflare-dns.com/dns-query?name=$encoded&type=A",
            "https://1.0.0.1/dns-query?name=$encoded&type=A",
            "https://dns.google/resolve?name=$encoded&type=A&edns_client_subnet=0.0.0.0/0"
        )

        for (url in endpoints) {
            val result = querySingleEndpoint(url)
            if (result != null && result.first.isNotEmpty()) {
                return result
            }
        }
        return null
    }

    private fun querySingleEndpoint(url: String): Pair<List<InetAddress>, Long>? {
        return try {
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/dns-json")
                .build()
            dohClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body.string()
                val json = JSONObject(body)
                if (json.optInt("Status", -1) != 0) return null
                val answers = json.optJSONArray("Answer") ?: return null
                val ips = mutableListOf<InetAddress>()
                var minTtl = Long.MAX_VALUE
                for (i in 0 until answers.length()) {
                    val item = answers.optJSONObject(i) ?: continue
                    if (item.optInt("type", -1) != 1) continue
                    val data = item.optString("data").trim()
                    if (!isValidIpv4(data)) continue
                    ips.add(InetAddress.getByName(data))
                    val ttl = item.optLong("TTL", 120L)
                    if (ttl in 1L until minTtl) minTtl = ttl
                }
                if (ips.isEmpty()) null else ips to (if (minTtl == Long.MAX_VALUE) 120L else minTtl)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun isValidIpv4(value: String): Boolean {
        if (!ipv4Regex.matches(value)) return false
        return value.split('.').all { part ->
            val n = part.toIntOrNull()
            n != null && n in 0..255
        }
    }
}

actual fun createPlatformHttpClient(block: HttpClientConfig<*>.() -> Unit): HttpClient {
    return HttpClient(OkHttp) {
        engine {
            config {
                connectTimeout(15, TimeUnit.SECONDS)
                readTimeout(20, TimeUnit.SECONDS)
                writeTimeout(20, TimeUnit.SECONDS)
                retryOnConnectionFailure(true)
                dns(DohResilientDns)
            }
        }
        block()
    }
}
