package com.mmk.ecotrackplus.data.network.service

import com.mmk.ecotrackplus.data.network.dto.*
import com.mmk.ecotrackplus.shared.config.BuildKonfig
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.request.*
import io.ktor.http.*

/**
 * Service for interacting with the Carbon Interface API to get emission estimates.
 * Free tier allows 200 requests per month.
 * Uses [HttpClient] from Ktor for making network requests.
 */
class CarbonApiService(private val client: HttpClient) {
    private val base   = BuildKonfig.CARBON_BASE_URL
    private val apiKey = BuildKonfig.CARBON_API_KEY

    /**
     * Estimates emissions for vehicle travel based on distance and model.
     * Performs an HTTP POST request to the estimates endpoint.
     */
    suspend fun getVehicleEmissions(
        distanceValue: Double, distanceUnit: String = "km", vehicleModelId: String,
    ): CarbonEstimateDto = client.post("$base/estimates") {
        header("Authorization", "Bearer $apiKey")
        contentType(ContentType.Application.Json)
        setBody(mapOf("type" to "vehicle", "distance_unit" to distanceUnit,
            "distance_value" to distanceValue, "vehicle_model_id" to vehicleModelId))
    }.body()

    /**
     * Estimates emissions for electricity usage based on value, unit, and country.
     */
    suspend fun getElectricityEmissions(
        value: Double, unit: String = "kwh", country: String = "us",
    ): CarbonEstimateDto = client.post("$base/estimates") {
        header("Authorization", "Bearer $apiKey")
        contentType(ContentType.Application.Json)
        setBody(mapOf("type" to "electricity", "electricity_unit" to unit,
            "electricity_value" to value, "country" to country))
    }.body()
}

/**
 * Service for fetching weather data from OpenWeatherMap.
 * Free tier allows 60 requests per minute.
 */
class WeatherApiService(private val client: HttpClient) {
    private val base   = BuildKonfig.WEATHER_BASE_URL
    private val apiKey = BuildKonfig.WEATHER_API_KEY

    /**
     * Retrieves the current weather for a specific latitude and longitude.
     * Perfroms an HTTP GET request with query parameters.
     */
    suspend fun getCurrentWeather(lat: Double, lon: Double): WeatherResponseDto =
        client.get("$base/weather") {
            parameter("lat", lat); parameter("lon", lon)
            parameter("appid", apiKey); parameter("units", "metric")
        }.body()

    /**
     * Retrieves the 5-step weather forecast for a specific location.
     */
    suspend fun getForecast(lat: Double, lon: Double): ForecastResponseDto =
        client.get("$base/forecast") {
            parameter("lat", lat); parameter("lon", lon)
            parameter("appid", apiKey); parameter("units", "metric"); parameter("cnt", 5)
        }.body()
}

/**
 * Service for geocoding and reverse geocoding using OpenStreetMap's Nominatim API.
 * This is a free service that does not require an API key.
 */
class NominatimService(private val client: HttpClient) {
    private val base = BuildKonfig.NOMINATIM_BASE_URL

    /**
     * Converts a free-form search query into a list of geographic coordinates and addresses.
     */
    suspend fun geocode(query: String): List<NominatimResultDto> =
        client.get("$base/search") {
            parameter("q", query); parameter("format", "json")
            parameter("limit", 5); parameter("addressdetails", 1)
            header("User-Agent", "EcoTrackPlus/1.0")
        }.body()

    /**
     * Converts geographic coordinates into a human-readable address.
     */
    suspend fun reverseGeocode(lat: Double, lon: Double): NominatimResultDto =
        client.get("$base/reverse") {
            parameter("lat", lat); parameter("lon", lon); parameter("format", "json")
            header("User-Agent", "EcoTrackPlus/1.0")
        }.body()
}

/**
 * Service for querying Point of Interest (POI) data from the Overpass API (OpenStreetMap).
 * Typically used to find recycling centers, parks, or EV charging stations.
 */
class OverpassService(private val client: HttpClient) {
    private val base = BuildKonfig.OVERPASS_BASE_URL

    suspend fun queryEcoPOIs(lat: Double, lon: Double, radiusM: Int = 5_000): OverpassResponseDto {
        val query = """
            [out:json][timeout:25];
            (
              node["amenity"="recycling"](around:$radiusM,$lat,$lon);
              way["amenity"="recycling"](around:$radiusM,$lat,$lon);
              relation["amenity"="recycling"](around:$radiusM,$lat,$lon);
              node["amenity"="charging_station"](around:$radiusM,$lat,$lon);
              way["amenity"="charging_station"](around:$radiusM,$lat,$lon);
              node["leisure"="park"](around:$radiusM,$lat,$lon);
              way["leisure"="park"](around:$radiusM,$lat,$lon);
              node["leisure"="garden"](around:$radiusM,$lat,$lon);
              way["leisure"="garden"](around:$radiusM,$lat,$lon);
              node["shop"="greengrocer"](around:$radiusM,$lat,$lon);
              node["shop"="farm"](around:$radiusM,$lat,$lon);
            );
            out center tags;
        """.trimIndent()
        return client.post(base) {
            contentType(ContentType.Application.FormUrlEncoded)
            setBody("data=$query")
            header("User-Agent", "EcoTrackPlus/1.0")
        }.body()
    }
}

class SdgApiService(private val client: HttpClient) {
    private val base = "https://unstats.un.org/SDGAPI/v1/sdg"

    suspend fun getGoals(): List<SdgGoalDto> =
        client.get("$base/Goal/List").body()

    suspend fun getTargets(goalCode: String): List<SdgTargetDto> =
        client.get("$base/Goal/$goalCode/Target/List").body()

    suspend fun getIndicators(targetCode: String): List<SdgIndicatorDto> =
        client.get("$base/Target/$targetCode/Indicator/List").body()
}

/**
 * Service for generating ecological tips using Google's Gemini AI API.
 * Free tier allows 60 requests per minute.
 */
class GeminiService(private val client: HttpClient) {
    private val base   = BuildKonfig.GEMINI_BASE_URL
    private val apiKey = BuildKonfig.GEMINI_API_KEY

    /**
     * Generates AI-driven sustainability tips based on the provided prompt.
     * Uses the gemini-1.5-flash model for fast response times.
     */
    suspend fun generateEcoTips(prompt: String): GeminiResponseDto =
        client.post("$base/models/gemini-1.5-flash:generateContent") {
            parameter("key", apiKey)
            contentType(ContentType.Application.Json)
            setBody(GeminiRequestDto(listOf(GeminiContent(listOf(GeminiPart(prompt))))))
        }.body()

    suspend fun generatePlainText(prompt: String): String =
        generateEcoTips(prompt).candidates.firstOrNull()
            ?.content?.parts?.firstOrNull()?.text.orEmpty()
}
