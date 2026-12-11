package dev.sander212.omnimedia.core.network

import coil3.ImageLoader
import coil3.request.allowHardware
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.okhttp.OkHttp
import okhttp3.Call
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.Dns
import okhttp3.EventListener
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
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
 * Resolves public hostnames using both DNS-over-HTTPS and system DNS, interleaving them
 * and automatically demoting IPs that recently failed TCP/TLS connection handshakes.
 *
 * This handles both:
 * - ISP/router DNS returning broken/blocked CloudFront edge POPs
 * - Mobile carrier / Xiaomi MIUI & HyperOS Private DNS routes where a DoH edge IP stalls
 *   while the carrier's local CDN IP works reliably.
 */
private object DohResilientDns : Dns {
    private val ipv4Regex = Regex("""^(\d{1,3}\.){3}\d{1,3}$""")
    private const val FAILED_IP_COOLDOWN_MS = 120_000L

    private data class CacheEntry(
        val addresses: List<InetAddress>,
        val expiresAtMs: Long
    )

    private val cache = ConcurrentHashMap<String, CacheEntry>()
    private val hostLocks = ConcurrentHashMap<String, Any>()
    private val failedIpUntilMs = ConcurrentHashMap<String, Long>()

    @Volatile
    private var dohCooldownUntilMs: Long = 0L

    private val dohClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(Ipv4PreferredDns)
            .connectTimeout(2500, TimeUnit.MILLISECONDS)
            .readTimeout(2500, TimeUnit.MILLISECONDS)
            .callTimeout(3500, TimeUnit.MILLISECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    fun recordConnectFailed(address: InetAddress?) {
        val key = address?.hostAddress ?: return
        failedIpUntilMs[key] = System.currentTimeMillis() + FAILED_IP_COOLDOWN_MS
    }

    fun recordConnectSucceeded(address: InetAddress?) {
        val key = address?.hostAddress ?: return
        failedIpUntilMs.remove(key)
    }

    override fun lookup(hostname: String): List<InetAddress> {
        if (shouldUseSystemDnsOnly(hostname)) {
            return sortByHealth(Ipv4PreferredDns.lookup(hostname))
        }

        val systemResult = runCatching { Ipv4PreferredDns.lookup(hostname) }
        val systemAddresses = systemResult.getOrNull().orEmpty()

        // On IPv6-only (NAT64) networks, system DNS returns only IPv6 addresses.
        if (systemAddresses.isNotEmpty() && systemAddresses.none { it is Inet4Address }) {
            return sortByHealth(systemAddresses)
        }

        val dohAddresses = resolveViaDohCached(hostname)
        if (dohAddresses.isEmpty()) {
            return sortByHealth(systemResult.getOrThrow())
        }

        // Interleave DoH and system DNS addresses so if one CDN edge route is slow/blocked,
        // the alternate route is attempted immediately next.
        val merged = LinkedHashMap<String, InetAddress>()
        val maxSize = maxOf(dohAddresses.size, systemAddresses.size)
        for (i in 0 until maxSize) {
            if (i < dohAddresses.size) {
                val addr = dohAddresses[i]
                addr.hostAddress?.let { merged.putIfAbsent(it, addr) }
            }
            if (i < systemAddresses.size) {
                val addr = systemAddresses[i]
                addr.hostAddress?.let { merged.putIfAbsent(it, addr) }
            }
        }
        return sortByHealth(merged.values.toList())
    }

    private fun sortByHealth(addresses: List<InetAddress>): List<InetAddress> {
        if (addresses.size <= 1 || failedIpUntilMs.isEmpty()) return addresses
        val now = System.currentTimeMillis()
        val healthy = ArrayList<InetAddress>(addresses.size)
        val unhealthy = ArrayList<InetAddress>()
        for (addr in addresses) {
            val key = addr.hostAddress
            val blockedUntil = if (key != null) failedIpUntilMs[key] else null
            if (blockedUntil != null && blockedUntil > now) {
                unhealthy.add(addr)
            } else {
                if (blockedUntil != null && key != null) {
                    failedIpUntilMs.remove(key)
                }
                healthy.add(addr)
            }
        }
        return if (unhealthy.isEmpty()) addresses else healthy + unhealthy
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

            dohCooldownUntilMs = System.currentTimeMillis() + 20_000L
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

private val ipHealthEventListenerFactory = EventListener.Factory {
    object : EventListener() {
        override fun connectFailed(
            call: Call,
            inetSocketAddress: InetSocketAddress,
            proxy: Proxy,
            protocol: Protocol?,
            ioe: IOException
        ) {
            DohResilientDns.recordConnectFailed(inetSocketAddress.address)
        }

        override fun connectEnd(
            call: Call,
            inetSocketAddress: InetSocketAddress,
            proxy: Proxy,
            protocol: Protocol?
        ) {
            DohResilientDns.recordConnectSucceeded(inetSocketAddress.address)
        }
    }
}

actual fun createPlatformHttpClient(block: HttpClientConfig<*>.() -> Unit): HttpClient {
    return HttpClient(OkHttp) {
        engine {
            config {
                dispatcher(Dispatcher().apply {
                    maxRequests = 64
                    maxRequestsPerHost = 16
                })
                connectionPool(ConnectionPool(16, 5, TimeUnit.MINUTES))
                connectTimeout(8, TimeUnit.SECONDS)
                readTimeout(20, TimeUnit.SECONDS)
                writeTimeout(20, TimeUnit.SECONDS)
                retryOnConnectionFailure(true)
                dns(DohResilientDns)
                eventListenerFactory(ipHealthEventListenerFactory)
            }
        }
        block()
    }
}

/**
 * Dedicated image HTTP client for Android (especially resilient on Xiaomi MIUI/HyperOS devices):
 * - Uses pooled HTTP/1.1 keep-alive connections to prevent HTTP/2 multiplexing stream resets
 *   on mobile carriers / MIUI network acceleration middleboxes.
 * - High per-host concurrency (16) so grids of 30+ TMDb posters never starve in OkHttp's queue.
 * - Fast IP failover via [DohResilientDns] + [ipHealthEventListenerFactory].
 */
actual fun createPlatformImageHttpClient(block: HttpClientConfig<*>.() -> Unit): HttpClient {
    return HttpClient(OkHttp) {
        engine {
            config {
                dispatcher(Dispatcher().apply {
                    maxRequests = 64
                    maxRequestsPerHost = 16
                })
                connectionPool(ConnectionPool(16, 5, TimeUnit.MINUTES))
                protocols(listOf(Protocol.HTTP_1_1))
                connectTimeout(8, TimeUnit.SECONDS)
                readTimeout(15, TimeUnit.SECONDS)
                writeTimeout(15, TimeUnit.SECONDS)
                followRedirects(true)
                followSslRedirects(true)
                retryOnConnectionFailure(true)
                dns(DohResilientDns)
                eventListenerFactory(ipHealthEventListenerFactory)
            }
        }
        block()
    }
}

actual fun ImageLoader.Builder.configurePlatformImageLoader(): ImageLoader.Builder {
    // Disabling hardware bitmaps avoids GPU / MIUI Force-Dark decoding blanks on Xiaomi/MediaTek ROMs.
    return allowHardware(false)
}
