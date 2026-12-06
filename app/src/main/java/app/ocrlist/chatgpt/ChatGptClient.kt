package app.ocrlist.chatgpt

import android.content.Context
import android.graphics.Bitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.Base64

data class ChatGptModel(val id: String, val name: String)
data class ChatGptState(
    val hasApiKey: Boolean = false, val useCloud: Boolean = false,
    val models: List<ChatGptModel> = emptyList(), val model: String = "", val storageError: Boolean = false,
) {
    val ready get() = useCloud && hasApiKey && model.isNotBlank()
}

class ChatGptClient(context: Context, networkContext: () -> String = { "" }) {
    private val store = CredentialStore(context)
    private val mutex = Mutex()
    private var data: JSONObject? = null
    var state = ChatGptState()
        private set
    private val http = ChatGptHttp(networkContext = networkContext)

    suspend fun initialize() = mutex.withLock {
        try {
            val loaded = withContext(Dispatchers.IO) { store.load() }
            // Old OAuth credentials are not API keys. Remove them without touching lists/photos.
            if (loaded.has("accounts")) {
                val replacement = JSONObject().put("useCloud", false)
                withContext(Dispatchers.IO) { store.save(replacement) }
                data = replacement
            } else data = loaded
            updateState()
        } catch (_: Exception) { state = ChatGptState(storageError = true) }
    }

    private fun document() = data ?: throw ChatGptException("Saved API settings could not be opened. Reset them in recognition settings.")

    private fun updateState() {
        val doc = document()
        val models = doc.optJSONArray("models") ?: JSONArray()
        state = ChatGptState(
            hasApiKey = doc.optString("apiKey").isNotBlank(), useCloud = doc.optBoolean("useCloud"),
            models = (0 until models.length()).map { ChatGptModel(models.getString(it), models.getString(it)) },
            model = doc.optString("model"),
        )
    }

    private suspend fun save(next: JSONObject) {
        withContext(Dispatchers.IO) { store.save(next) }
        data = next
        updateState()
    }

    private fun copy() = JSONObject(document().toString())

    suspend fun setApiKey(value: String) = mutex.withLock {
        val key = OpenAiApi.validateKey(value)
        // Validate before replacing the saved key; failure keeps the previous configuration.
        val models = loadModels(key)
        val next = JSONObject().put("apiKey", key).put("useCloud", true)
        applyModels(next, models)
        save(next)
    }

    suspend fun useOffline() = mutex.withLock { save(copy().put("useCloud", false)) }
    suspend fun useCloud() = mutex.withLock {
        check(state.hasApiKey)
        save(copy().put("useCloud", true))
    }
    suspend fun selectModel(id: String) = mutex.withLock {
        require(state.models.any { it.id == id })
        save(copy().put("model", id))
    }

    private suspend fun loadModels(key: String): List<String> {
        val response = http.json(Request.Builder().url("${OpenAiApi.BASE_URL}/models")
            .header("Authorization", "Bearer $key").build(), OpenAiOperation.MODELS)
        return OpenAiApi.models(response).ifEmpty {
            throw ChatGptException("No supported image models are available for this API key. Check your OpenAI project’s model access.")
        }
    }

    private fun applyModels(doc: JSONObject, models: List<String>) {
        doc.put("models", JSONArray(models))
        if (doc.optString("model") !in models) doc.put("model", models.firstOrNull { it == "gpt-4.1-mini" } ?: models.first())
    }

    suspend fun refreshModels() = mutex.withLock {
        val models = loadModels(document().getString("apiKey"))
        val next = copy()
        applyModels(next, models)
        save(next)
    }

    suspend fun removeApiKey() = mutex.withLock { save(JSONObject().put("useCloud", false)) }

    suspend fun transcribe(bitmap: Bitmap): List<app.ocrlist.ListItem> = mutex.withLock {
        if (!state.ready) throw ChatGptException("Add an OpenAI API key and select a model in recognition settings.")
        val image = withContext(Dispatchers.Default) {
            ByteArrayOutputStream().use { output ->
                check(bitmap.compress(Bitmap.CompressFormat.JPEG, 90, output))
                Base64.getEncoder().encodeToString(output.toByteArray())
            }
        }
        val payload = ChatGptResponses.request(state.model, image).toString()
        val request = Request.Builder().url("${OpenAiApi.BASE_URL}/responses")
            .header("Authorization", "Bearer ${document().getString("apiKey")}").header("Accept", "text/event-stream")
            .post(payload.toRequestBody("application/json".toMediaType())).build()
        val text = http.execute(request, OpenAiOperation.TRANSCRIPTION) { response ->
            ChatGptResponses.readStream(response.body?.charStream()?.buffered()
                ?: throw ChatGptException("OpenAI returned an empty response."))
        }
        ChatGptResponses.parseItems(text)
    }

    suspend fun resetUnreadableStore() = mutex.withLock {
        check(state.storageError)
        withContext(Dispatchers.IO) { store.reset(); data = store.load() }
        updateState()
    }

    fun close() { http.close() }
}
