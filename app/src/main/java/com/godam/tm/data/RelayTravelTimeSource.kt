package com.godam.tm.data

import com.godam.tm.domain.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** The APK contains only the public relay address. Provider keys stay on the relay. */
class RelayTravelTimeSource(private val relayUrl: String) : TravelTimeSource {
    override suspend fun seconds(route: RouteQuery): Long = withContext(Dispatchers.IO) {
        if (relayUrl.isBlank()) throw RouteFailure(RouteProblem.NOT_CONFIGURED)
        val connection = (URL("$relayUrl/v1/estimate").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            setRequestProperty("Content-Type", "application/json")
            connectTimeout = 7000
            readTimeout = 7000
            doOutput = true
        }
        try {
            val payload = JSONObject().put("mode", route.mode.name)
                .put("startX", route.origin.longitude).put("startY", route.origin.latitude)
                .put("endX", route.destination.longitude).put("endY", route.destination.latitude)
            connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            if (status !in 200..299) throw RouteFailure(when (status) {
                403 -> RouteProblem.MAP_ACCESS
                429 -> RouteProblem.QUOTA
                404 -> RouteProblem.NOT_CONFIGURED
                else -> RouteProblem.UNAVAILABLE
            })
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            JSONObject(body).getLong("seconds").takeIf { it > 0 }
                ?: throw RouteFailure(RouteProblem.NO_RESULT)
        } finally { connection.disconnect() }
    }
}
