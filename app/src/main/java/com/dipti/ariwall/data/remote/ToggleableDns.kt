package com.dipti.ariwall.data.remote

import okhttp3.Dns
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.dnsoverhttps.DnsOverHttps
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Runtime-switchable OkHttp [Dns] that uses Cloudflare 1.1.1.1 DoH with Google 8.8.8.8
 * as a secondary resolver when enabled, falling back cleanly to system DNS if DoH fails.
 */
class ToggleableDns(
    initiallyEnabled: Boolean = false,
) : Dns {

    private val enabled = AtomicBoolean(initiallyEnabled)

    private val bootstrapClient: OkHttpClient by lazy {
        OkHttpClient.Builder().build()
    }

    private val cloudflareDoh: Dns by lazy {
        DnsOverHttps.Builder()
            .client(bootstrapClient)
            .url("https://cloudflare-dns.com/dns-query".toHttpUrl())
            .bootstrapDnsHosts(
                InetAddress.getByName("1.1.1.1"),
                InetAddress.getByName("1.0.0.1"),
            )
            .build()
    }

    private val googleDoh: Dns by lazy {
        DnsOverHttps.Builder()
            .client(bootstrapClient)
            .url("https://dns.google/dns-query".toHttpUrl())
            .bootstrapDnsHosts(
                InetAddress.getByName("8.8.8.8"),
                InetAddress.getByName("8.8.4.4"),
            )
            .build()
    }

    fun setDohEnabled(isEnabled: Boolean) {
        enabled.set(isEnabled)
    }

    fun isDohEnabled(): Boolean = enabled.get()

    override fun lookup(hostname: String): List<InetAddress> {
        if (!enabled.get()) {
            return Dns.SYSTEM.lookup(hostname)
        }
        return runCatching { cloudflareDoh.lookup(hostname) }
            .recoverCatching { googleDoh.lookup(hostname) }
            .recoverCatching { Dns.SYSTEM.lookup(hostname) }
            .getOrElse { throw (it as? UnknownHostException ?: UnknownHostException(hostname).initCause(it) as UnknownHostException) }
    }
}
