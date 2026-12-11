package fr.rifttracker.data

import java.net.InetSocketAddress
import java.net.ProxySelector
import java.net.URI
import java.net.http.HttpClient
import java.time.Duration

/** Java does not automatically use HTTPS_PROXY, unlike many desktop HTTP tools. */
fun riotHttpClient(): HttpClient {
    val builder = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(10))
        .followRedirects(HttpClient.Redirect.NEVER)
    val configuredProxy = System.getenv("HTTPS_PROXY") ?: System.getenv("https_proxy")
        ?: System.getenv("HTTP_PROXY") ?: System.getenv("http_proxy")
    val proxy = configuredProxy?.let { runCatching { URI.create(it) }.getOrNull() }
    if (proxy != null && proxy.scheme == "http" && proxy.host != null) {
        val port = if (proxy.port >= 0) proxy.port else 80
        builder.proxy(ProxySelector.of(InetSocketAddress(proxy.host, port)))
    }
    return builder.build()
}
