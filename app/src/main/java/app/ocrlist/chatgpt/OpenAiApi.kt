package app.ocrlist.chatgpt

import org.json.JSONObject

open class ChatGptException(message: String) : Exception(message)

object OpenAiApi {
    const val BASE_URL = "https://api.openai.com/v1"

    fun validateKey(value: String): String {
        val key = value.trim()
        if (!key.startsWith("sk-") || key.length < 16 || key.any { it.isWhitespace() || it.code !in 33..126 }) {
            throw ChatGptException("Enter a valid OpenAI API key (starting with sk-).")
        }
        return key
    }

    // /v1/models has no modality metadata. Only offer known vision-capable text families,
    // excluding audio, realtime, search, and other specialized endpoints.
    fun models(response: JSONObject): List<String> {
        val source = response.getJSONArray("data")
        return (0 until source.length()).map { source.getJSONObject(it).getString("id") }
            .filter { it.matches(Regex("""gpt-(?:4o(?:-mini)?|4\.1(?:-mini|-nano)?|5(?:\.\d+)?(?:-mini|-nano)?)(?:-\d{4}-\d{2}-\d{2})?""")) }
            .distinct().sorted()
    }
}
