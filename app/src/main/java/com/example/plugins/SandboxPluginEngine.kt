package com.example.plugins

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.model.AegisLanguage
import com.example.model.PluginType
import com.example.model.SandboxPluginItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.util.Locale
import java.util.concurrent.TimeUnit

sealed interface PluginExecutionResult {
    data class TextResult(val summary: String) : PluginExecutionResult
    data class PromptMacroResult(val expandedPrompt: String) : PluginExecutionResult
}

/**
 * Purely declarative sandboxed plugin engine (zero Dynamic Code Loading).
 * Supports SSRF-protected HTTPS webhooks, user-approved Android Intent URLs, and prompt macros.
 */
class SandboxPluginEngine(
    private val context: Context,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(18, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .build(),
    private val dnsResolver: (String) -> Array<InetAddress> = { host -> InetAddress.getAllByName(host) },
) {

    fun validateHttpsEndpoint(rawUrl: String): Result<String> = runCatching {
        val trimmed = rawUrl.trim()
        require(trimmed.startsWith("https://", ignoreCase = true)) {
            "Only HTTPS endpoints are permitted for webhook plugins."
        }
        val parsed = trimmed.toHttpUrlOrNull() ?: error("Invalid HTTPS URL format.")
        val host = parsed.host.lowercase(Locale.ROOT)
        require(host.isNotBlank()) { "Endpoint host cannot be blank." }
        require(
            host != "localhost" &&
                !host.endsWith(".local") &&
                !host.endsWith(".internal") &&
                !host.endsWith(".localhost"),
        ) { "Loopback or internal hostnames are blocked." }

        val addresses = runCatching { dnsResolver(host) }.getOrNull().orEmpty()
        require(addresses.isNotEmpty()) { "Unable to resolve remote host: $host" }
        addresses.forEach { addr ->
            require(!isRestrictedAddress(addr)) {
                "Blocked private, loopback, or link-local IP destination (${addr.hostAddress})."
            }
        }
        parsed.toString()
    }

    suspend fun executePlugin(
        plugin: SandboxPluginItem,
        userInput: String,
        language: AegisLanguage,
    ): Result<PluginExecutionResult> = runCatching {
        require(plugin.enabled) { "Plugin '${plugin.name}' is disabled." }
        when (plugin.pluginType) {
            PluginType.PROMPT_MACRO -> {
                val template = plugin.templatePayload.ifBlank { plugin.endpointOrAction }
                val expanded = if ("{{input}}" in template) {
                    template.replace("{{input}}", userInput.trim())
                } else if (userInput.isBlank()) {
                    template
                } else {
                    "$template\n\nInput:\n${userInput.trim()}"
                }
                PluginExecutionResult.PromptMacroResult(expanded)
            }

            PluginType.INTENT_SHORTCUT -> {
                val target = plugin.endpointOrAction.trim()
                val encodedInput = Uri.encode(userInput.trim())
                val resolvedUrl = target.replace("{{input}}", encodedInput)
                require(
                    resolvedUrl.startsWith("https://", ignoreCase = true) ||
                        resolvedUrl.startsWith("geo:", ignoreCase = true) ||
                        resolvedUrl.startsWith("mailto:", ignoreCase = true),
                ) { "Only https:, geo:, or mailto: shortcuts are permitted." }
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(resolvedUrl)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                val msg = if (language == AegisLanguage.BN) {
                    "প্লাগইন '${plugin.name}' খোলা হয়েছে।"
                } else {
                    "Opened shortcut plugin '${plugin.name}'."
                }
                PluginExecutionResult.TextResult(msg)
            }

            PluginType.HTTPS_WEBHOOK -> withContext(Dispatchers.IO) {
                val safeUrl = validateHttpsEndpoint(plugin.endpointOrAction).getOrThrow()
                val rawTemplate = plugin.templatePayload.trim()
                val jsonSafeInput = JSONObject.quote(userInput.trim())
                    .removePrefix("\"")
                    .removeSuffix("\"")
                val bodyText = if (rawTemplate.isNotEmpty()) {
                    rawTemplate.replace("{{input}}", jsonSafeInput)
                } else {
                    JSONObject().apply {
                        put("plugin", plugin.name)
                        put("input", userInput.trim())
                    }.toString()
                }
                val request = Request.Builder()
                    .url(safeUrl)
                    .post(bodyText.toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .header("User-Agent", "AegisAI-Android-Plugin/1.0")
                    .build()
                httpClient.newCall(request).execute().use { resp ->
                    val rawBody = resp.body?.string().orEmpty().take(1200)
                    if (!resp.isSuccessful) {
                        error("Webhook HTTP ${resp.code}: ${rawBody.ifBlank { resp.message }}")
                    }
                    PluginExecutionResult.TextResult(
                        rawBody.ifBlank {
                            if (language == AegisLanguage.BN) {
                                "'${plugin.name}' সফলভাবে সম্পন্ন হয়েছে (HTTP ${resp.code})।"
                            } else {
                                "'${plugin.name}' succeeded (HTTP ${resp.code})."
                            }
                        },
                    )
                }
            }
        }
    }

    internal fun isRestrictedAddress(addr: InetAddress): Boolean {
        if (addr.isAnyLocalAddress ||
            addr.isLoopbackAddress ||
            addr.isLinkLocalAddress ||
            addr.isSiteLocalAddress ||
            addr.isMulticastAddress
        ) {
            return true
        }
        val bytes = addr.address
        if (addr is Inet4Address && bytes.size == 4) {
            val b0 = bytes[0].toInt() and 0xFF
            val b1 = bytes[1].toInt() and 0xFF
            // 100.64.0.0/10 carrier-grade NAT & 0.0.0.0/8 & 169.254.0.0/16 & 192.0.0.0/24 & 198.18.0.0/15
            if (b0 == 0 || b0 == 127) return true
            if (b0 == 10) return true
            if (b0 == 100 && b1 in 64..127) return true
            if (b0 == 169 && b1 == 254) return true
            if (b0 == 172 && b1 in 16..31) return true
            if (b0 == 192 && b1 == 168) return true
            if (b0 == 198 && (b1 == 18 || b1 == 19)) return true
            if (b0 >= 224) return true
        } else if (addr is Inet6Address && bytes.size == 16) {
            val b0 = bytes[0].toInt() and 0xFF
            // fc00::/7 Unique Local Addresses, fe80::/10 Link-Local
            if ((b0 and 0xFE) == 0xFC) return true
            if (b0 == 0xFE && (bytes[1].toInt() and 0xC0) == 0x80) return true
        }
        return false
    }
}
