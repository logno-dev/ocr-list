package app.ocrlist

import app.ocrlist.chatgpt.ChatGptException
import app.ocrlist.chatgpt.OpenAiApi
import app.ocrlist.chatgpt.ChatGptResponses
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class OpenAiApiTest {
    @Test fun trimsKeysAndRejectsInvalidInputWithoutEchoingIt() {
        assertEquals("sk-project-test-key", OpenAiApi.validateKey("  sk-project-test-key\n"))
        for (key in listOf("", "oauth-secret-value", "sk-secret\nheader-injection", "sk-short")) {
            val error = assertThrows(ChatGptException::class.java) { OpenAiApi.validateKey(key) }
            assertFalse(error.message!!.contains("secret"))
        }
    }

    @Test fun parsesApiCatalogAndExcludesNonVisionAndSpecializedModels() {
        val response = JSONObject("""{"data":[
            {"id":"gpt-4.1-mini"},{"id":"gpt-4o"},{"id":"gpt-4o"},
            {"id":"gpt-5.2"},{"id":"gpt-4o-mini-2024-07-18"},
            {"id":"gpt-4o-audio-preview"},{"id":"gpt-4o-mini-tts"},
            {"id":"gpt-5-codex"},{"id":"gpt-3.5-turbo"},{"id":"text-embedding-3-small"}
        ]}""")
        assertEquals(listOf("gpt-4.1-mini", "gpt-4o", "gpt-4o-mini-2024-07-18", "gpt-5.2"), OpenAiApi.models(response))
        assertTrue(OpenAiApi.models(JSONObject("""{"data":[]}""")).isEmpty())
    }

    @Test fun errorsExplainApiKeyBillingAndRateLimits() {
        assertTrue(ChatGptResponses.errorMessage("invalid_api_key", 401).contains("Replace"))
        assertTrue(ChatGptResponses.errorMessage("insufficient_quota", 429).contains("billing"))
        assertTrue(ChatGptResponses.errorMessage("rate_limit_exceeded", 429).contains("Wait"))
        assertTrue(ChatGptResponses.errorMessage("", 403).contains("permissions"))
    }
}
