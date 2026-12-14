package com.example.firebase

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume

private const val TAG = "AppCheckInit"
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"
private const val APP_CHECK_PROBE_TIMEOUT_MS = 12_000L

data class AppCheckDiagnosticInfo(
    val buildType: String,
    val providerSummary: String,
    val signingSha1: String,
    val signingSha256: String,
)

data class AppCheckTokenProbe(
    val success: Boolean,
    val summary: String,
    val errorDetail: String? = null,
)

@Volatile
private var lastProviderSummary: String = if (BuildConfig.DEBUG) {
    "DebugAppCheckProvider (pending)"
} else {
    "RecaptchaEnterprise (pending)"
}

@Volatile
private var firstAppCheckFailureDetail: String? = null

fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }

        if (BuildConfig.DEBUG) {
            val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
            if (!debugToken.isNullOrEmpty()) {
                val persistenceKey = FirebaseApp.getInstance().persistenceKey
                val prefs = context.getSharedPreferences(
                    "$DEBUG_STORE_PREFIX$persistenceKey",
                    Context.MODE_PRIVATE,
                )
                // Synchronous commit guarantees the debug secret is persisted before provider init.
                prefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugToken)
                    .commit()
                Log.d(TAG, "App Check debug secret configured successfully.")
            } else {
                Log.w(TAG, "No debug token found in launch Intent extra.")
            }

            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance(),
            )
            lastProviderSummary = if (!debugToken.isNullOrEmpty()) {
                "DebugAppCheckProvider (intent token)"
            } else {
                "DebugAppCheckProvider (device-local secret)"
            }
            Log.d(TAG, "DebugAppCheckProviderFactory installed.")
        } else {
            val resId = context.resources.getIdentifier(
                RECAPTCHA_SITE_KEY_RES,
                "string",
                context.packageName,
            )
            if (resId != 0) {
                val siteKey = context.getString(resId).trim()
                if (siteKey.isNotBlank()) {
                    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey),
                    )
                    val maskedKey = maskKey(siteKey)
                    lastProviderSummary = "RecaptchaAppCheckProvider ($maskedKey)"
                    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed ($maskedKey).")
                } else {
                    lastProviderSummary = "RecaptchaAppCheckProvider (blank key)"
                    Log.e(TAG, "recaptcha_site_key resource string is blank.")
                }
            } else {
                lastProviderSummary = "RecaptchaAppCheckProvider (missing key)"
                Log.e(TAG, "recaptcha_site_key string resource not found.")
            }
        }
    } catch (e: Exception) {
        lastProviderSummary = "Init failed: ${e.javaClass.simpleName}"
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}

suspend fun probeAppCheckToken(forceRefresh: Boolean = true): AppCheckTokenProbe {
    val result = withTimeoutOrNull(APP_CHECK_PROBE_TIMEOUT_MS) {
        suspendCancellableCoroutine<AppCheckTokenProbe> { cont ->
            runCatching {
                FirebaseAppCheck.getInstance().getAppCheckToken(forceRefresh)
            }.onFailure { err ->
                val detail = normalizeProbeFailure(formatCauseChain(err))
                if (cont.isActive) {
                    cont.resume(
                        AppCheckTokenProbe(
                            success = false,
                            summary = "Failed: $detail",
                            errorDetail = detail,
                        ),
                    )
                }
            }.onSuccess { task ->
                task.addOnSuccessListener { token ->
                    firstAppCheckFailureDetail = null
                    val expiry = SimpleDateFormat("HH:mm:ss", Locale.US)
                        .format(Date(token.expireTimeMillis))
                    if (cont.isActive) {
                        cont.resume(
                            AppCheckTokenProbe(
                                success = true,
                                summary = "Verified (expires $expiry)",
                            ),
                        )
                    }
                }.addOnFailureListener { err ->
                    val detail = normalizeProbeFailure(formatCauseChain(err))
                    Log.w(TAG, "App Check token probe failed: $detail", err)
                    if (cont.isActive) {
                        cont.resume(
                            AppCheckTokenProbe(
                                success = false,
                                summary = "Failed: $detail",
                                errorDetail = detail,
                            ),
                        )
                    }
                }
            }
        }
    }
    return result ?: AppCheckTokenProbe(
        success = false,
        summary = "Timed out after ${APP_CHECK_PROBE_TIMEOUT_MS / 1000}s",
        errorDetail = "App Check token exchange timed out after ${APP_CHECK_PROBE_TIMEOUT_MS / 1000}s",
    )
}

private fun normalizeProbeFailure(rawDetail: String): String {
    val isBackoff = "too many attempts" in rawDetail.lowercase(Locale.ROOT)
    if (!isBackoff) {
        if (firstAppCheckFailureDetail == null) {
            firstAppCheckFailureDetail = rawDetail
        }
        return rawDetail
    }
    val initial = firstAppCheckFailureDetail
    return if (!initial.isNullOrBlank()) {
        "$initial (SDK backoff active — Force Stop & reopen app to retry)"
    } else {
        "$rawDetail (SDK backoff active — Force Stop & reopen app to retry)"
    }
}

fun readAppCheckDiagnosticInfo(context: Context): AppCheckDiagnosticInfo {
    val (sha1, sha256) = readSigningFingerprints(context)
    return AppCheckDiagnosticInfo(
        buildType = BuildConfig.BUILD_TYPE.uppercase(),
        providerSummary = lastProviderSummary,
        signingSha1 = sha1,
        signingSha256 = sha256,
    )
}

private fun maskKey(key: String): String =
    if (key.length > 10) "${key.take(6)}…${key.takeLast(3)}" else key

private fun formatCauseChain(t: Throwable): String {
    val parts = mutableListOf<String>()
    var cur: Throwable? = t
    var depth = 0
    while (cur != null && depth < 4) {
        val name = cur.javaClass.simpleName
        val msg = cur.message?.trim().orEmpty()
        parts += if (msg.isNotEmpty()) "$name: $msg" else name
        cur = cur.cause
        depth++
    }
    return parts.joinToString(" <- ").take(360)
}

@Suppress("DEPRECATION")
private fun readSigningFingerprints(context: Context): Pair<String, String> = runCatching {
    val pm = context.packageManager
    val certs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
        val signingInfo = info.signingInfo
        when {
            signingInfo == null -> emptyArray()
            signingInfo.hasMultipleSigners() -> signingInfo.apkContentsSigners
            else -> signingInfo.signingCertificateHistory
        }
    } else {
        pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES).signatures ?: emptyArray()
    }
    val certBytes = certs.firstOrNull()?.toByteArray() ?: return "unavailable" to "unavailable"
    digestHex(certBytes, "SHA-1") to digestHex(certBytes, "SHA-256")
}.getOrDefault("unavailable" to "unavailable")

private fun digestHex(bytes: ByteArray, algorithm: String): String =
    MessageDigest.getInstance(algorithm)
        .digest(bytes)
        .joinToString(":") { b -> "%02X".format(b) }
