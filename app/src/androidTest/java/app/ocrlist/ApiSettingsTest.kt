package app.ocrlist

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.ocrlist.chatgpt.ChatGptClient
import app.ocrlist.chatgpt.CredentialStore
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ApiSettingsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test fun migratesOAuthStoreWithoutTreatingTokensAsApiKeys() = runBlocking {
        val store = CredentialStore(context)
        store.save(JSONObject().put("accounts", JSONArray().put(JSONObject()
            .put("clientId", "old-client").put("accessToken", "old-token")))
            .put("active", "old-client").put("useCloud", true))
        val client = ChatGptClient(context)
        try {
            client.initialize()
            assertFalse(client.state.storageError)
            assertFalse(client.state.hasApiKey)
            assertFalse(client.state.useCloud)
            assertFalse(store.load().has("accounts"))
            assertFalse(store.load().toString().contains("old-token"))
        } finally { client.close(); store.reset() }
    }

    @Test fun restoresKeySwitchesOfflineAndRemovesKeyLocally() = runBlocking {
        val store = CredentialStore(context)
        store.save(JSONObject().put("apiKey", "sk-test-not-a-live-key").put("useCloud", true)
            .put("models", JSONArray().put("gpt-4.1-mini")).put("model", "gpt-4.1-mini"))
        val client = ChatGptClient(context)
        try {
            client.initialize()
            assertTrue(client.state.ready)
            client.useOffline()
            assertFalse(client.state.ready)
            assertTrue(client.state.hasApiKey)
            client.useCloud()
            assertTrue(client.state.ready)
            client.removeApiKey()
            assertFalse(client.state.hasApiKey)
            assertFalse(client.state.useCloud)
            assertFalse(store.load().has("apiKey"))
        } finally { client.close(); store.reset() }
    }
}
