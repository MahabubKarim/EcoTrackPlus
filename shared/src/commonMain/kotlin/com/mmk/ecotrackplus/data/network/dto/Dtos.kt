package com.mmk.ecotrackplus.data.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// ─── CarbonInterface ──────────────────────────────────────────────────────────
@Serializable
data class CarbonEstimateDto(val data: CarbonEstimateDataDto)

@Serializable
data class CarbonEstimateDataDto(val id: String, val type: String, val attributes: CarbonAttributesDto)

@Serializable
data class CarbonAttributesDto(
    @SerialName("carbon_kg") val carbonKg: Double,
    @SerialName("carbon_g")  val carbonG: Double,
)

@Serializable
data class FlightLegDto(
    @SerialName("departure_airport")   val departureAirport: String,
    @SerialName("destination_airport") val destinationAirport: String,
)

// ─── OpenWeatherMap ───────────────────────────────────────────────────────────
@Serializable
data class WeatherResponseDto(
    val name: String, val main: WeatherMainDto,
    val weather: List<WeatherConditionDto>, val wind: WeatherWindDto,
)

@Serializable
data class WeatherMainDto(
    val temp: Double, val humidity: Int,
    @SerialName("feels_like") val feelsLike: Double,
)

@Serializable
data class WeatherConditionDto(val id: Int, val main: String, val description: String, val icon: String)

@Serializable
data class WeatherWindDto(val speed: Double)

@Serializable
data class ForecastResponseDto(val list: List<ForecastItemDto>)

@Serializable
data class ForecastItemDto(val dt: Long, val main: WeatherMainDto, val weather: List<WeatherConditionDto>)

// ─── Nominatim ────────────────────────────────────────────────────────────────
@Serializable
data class NominatimResultDto(
    @SerialName("place_id")    val placeId: Long   = 0,
    @SerialName("display_name") val displayName: String = "",
    val lat: String = "0", val lon: String = "0", val type: String = "",
    val address: NominatimAddressDto? = null,
)

@Serializable
data class NominatimAddressDto(
    val road: String? = null, val city: String? = null,
    val country: String? = null,
    @SerialName("postcode") val postCode: String? = null,
)

// ─── Overpass ─────────────────────────────────────────────────────────────────
@Serializable
data class OverpassResponseDto(val elements: List<OverpassElementDto>)

@Serializable
data class OverpassElementDto(
    val id: Long, val type: String,
    val lat: Double = 0.0, val lon: Double = 0.0,
    val tags: Map<String, String> = emptyMap(),
)

// ─── Gemini ───────────────────────────────────────────────────────────────────
@Serializable data class GeminiRequestDto(val contents: List<GeminiContent>)
@Serializable data class GeminiContent(val parts: List<GeminiPart>)
@Serializable data class GeminiPart(val text: String)
@Serializable data class GeminiResponseDto(val candidates: List<GeminiCandidate>)
@Serializable data class GeminiCandidate(val content: GeminiContent)
