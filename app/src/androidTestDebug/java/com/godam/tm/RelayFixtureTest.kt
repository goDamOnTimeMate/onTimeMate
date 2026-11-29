package com.godam.tm

import androidx.test.platform.app.InstrumentationRegistry
import com.godam.tm.demo.DemoData
import com.godam.tm.demo.FakeTravel
import com.godam.tm.domain.*
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class RelayFixtureTest {
    @Test fun debugSourceMatchesSharedWireExamples(): Unit = runBlocking {
        val assets = InstrumentationRegistry.getInstrumentation().context.assets
        val contract = JSONObject(assets.open("relay-v1.json").bufferedReader().use { it.readText() })
        val estimate = contract.getJSONObject("estimate")
        val request = estimate.getJSONObject("request")
        fun point(json: JSONObject) = GeoPoint(json.getDouble("lat"), json.getDouble("lon"))
        val route = RouteQuery(point(request.getJSONObject("origin")), point(request.getJSONObject("destination")),
            TravelMode.valueOf(request.getString("mode")))
        val source = FakeTravel()
        assertEquals(DemoData.route.resolve(DemoData.clock.instant()), route)
        assertEquals(estimate.getJSONObject("response").getLong("seconds"), source.seconds(route))
        val places = contract.getJSONObject("places")
        val match = source.places(places.getJSONObject("request").getString("query")).single()
        val entry = places.getJSONObject("response").getJSONArray("places").getJSONObject(0)
        assertEquals(PlaceMatch(entry.getString("name"),entry.getString("address"),point(entry.getJSONObject("point"))),match)
    }
}

