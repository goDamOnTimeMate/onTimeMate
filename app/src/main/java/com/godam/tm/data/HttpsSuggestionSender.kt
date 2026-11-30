package com.godam.tm.data

import com.godam.tm.domain.SuggestionSender
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.URL
import javax.net.ssl.HttpsURLConnection

internal class HttpsSuggestionSender(private val endpoint: URL) : SuggestionSender {
    override suspend fun submit(requestId: String, content: String) = withContext(Dispatchers.IO) {
        val body = JSONObject().put("id", requestId).put("message", content).toString().toByteArray(Charsets.UTF_8)
        val connection = endpoint.openConnection() as HttpsURLConnection
        try {
            connection.sslSocketFactory = Tls12SocketFactory(connection.sslSocketFactory)
            connection.requestMethod = "POST"
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 5_000
            connection.readTimeout = 5_000
            connection.useCaches = false
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            connection.setFixedLengthStreamingMode(body.size)
            connection.outputStream.use { it.write(body) }

            if (connection.responseCode !in 200..201) throw IOException("Suggestion intake did not accept the request")
            val response = connection.inputStream.use { input ->
                val buffer = ByteArray(1025)
                var size = 0
                while (size < buffer.size) {
                    val count = input.read(buffer, size, buffer.size - size)
                    if (count == -1) break
                    size += count
                }
                if (size > 1024) throw IOException("Suggestion acknowledgement is too large")
                buffer.decodeToString(endIndex = size)
            }
            if (JSONObject(response).optString("id") != requestId) throw IOException("Suggestion acknowledgement did not match")
        } finally {
            connection.disconnect()
        }
    }
}
