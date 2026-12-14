package com.example

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.example.firebase.configureAppCheck
import com.example.firebase.readAppCheckDiagnosticInfo
import com.google.firebase.FirebaseApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppCheckDiagnosticsTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
    }

    @Test
    fun recaptchaSiteKeyResource_isPresentAndNonBlank() {
        val siteKey = context.getString(R.string.recaptcha_site_key)
        assertTrue(siteKey.isNotBlank())
        assertTrue(siteKey.startsWith("6L"))
    }

    @Test
    fun configureAppCheck_reportsProviderAndPersistsIntentTokenInDebug() {
        configureAppCheck(context, Intent())
        val withoutToken = readAppCheckDiagnosticInfo(context)
        assertEquals("DEBUG", withoutToken.buildType)
        assertEquals("DebugAppCheckProvider (device-local secret)", withoutToken.providerSummary)

        val intentWithToken = Intent().putExtra("FIREBASE_APPCHECK_DEBUG_TOKEN", "00000000-0000-4000-8000-000000000000")
        configureAppCheck(context, intentWithToken)
        val withToken = readAppCheckDiagnosticInfo(context)
        assertEquals("DebugAppCheckProvider (intent token)", withToken.providerSummary)

        val persistenceKey = FirebaseApp.getInstance().persistenceKey
        val prefs = context.getSharedPreferences(
            "com.google.firebase.appcheck.debug.store.$persistenceKey",
            Context.MODE_PRIVATE,
        )
        assertEquals(
            "00000000-0000-4000-8000-000000000000",
            prefs.getString("com.google.firebase.appcheck.debug.DEBUG_SECRET", null),
        )
    }
}
