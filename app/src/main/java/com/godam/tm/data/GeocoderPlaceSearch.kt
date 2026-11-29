package com.godam.tm.data

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import com.godam.tm.domain.GeoPoint
import com.godam.tm.domain.PlaceMatch
import com.godam.tm.domain.PlaceSearch
import com.godam.tm.domain.RouteFailure
import com.godam.tm.domain.RouteProblem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * 지도 API 키 없이 기기에 들어 있는 Geocoder로 장소를 찾는다.
 * 기기에 따라 결과가 없을 수 있어서, 화면에서는 입력한 글자를 그대로 장소로 쓸 수 있게 해 둔다.
 */
class GeocoderPlaceSearch(context: Context) : PlaceSearch {
    private val geocoder = Geocoder(context.applicationContext, Locale.KOREA)

    override suspend fun places(query: String): List<PlaceMatch> {
        val text = query.trim()
        if (text.isEmpty()) return emptyList()
        if (!Geocoder.isPresent()) throw RouteFailure(RouteProblem.NOT_CONFIGURED)
        val found = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            suspendCancellableCoroutine { cont ->
                geocoder.getFromLocationName(text, MAX, object : Geocoder.GeocodeListener {
                    override fun onGeocode(addresses: MutableList<Address>) { cont.resume(addresses.toList()) }
                    override fun onError(errorMessage: String?) {
                        cont.resumeWithException(RouteFailure(RouteProblem.UNAVAILABLE))
                    }
                })
            }
        } else withContext(Dispatchers.IO) {
            @Suppress("DEPRECATION")
            geocoder.getFromLocationName(text, MAX).orEmpty()
        }
        return found.filter { it.hasLatitude() && it.hasLongitude() }.map { it.toMatch(text) }
    }

    private fun Address.toMatch(query: String): PlaceMatch {
        val line = getAddressLine(0).orEmpty()
        val name = featureName?.takeIf { it.isNotBlank() && !it.all(Char::isDigit) && it != line } ?: query
        return PlaceMatch(name, line, GeoPoint(latitude, longitude))
    }

    private companion object { const val MAX = 8 }
}
