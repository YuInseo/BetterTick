package com.bettertick.ui.screens.calendar.photos

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.Locale
import kotlin.math.cos

private val exifTime = DateTimeFormatter.ofPattern("uuuu:MM:dd HH:mm:ss", Locale.ROOT)
    .withResolverStyle(ResolverStyle.STRICT)
private val displayTime = DateTimeFormatter.ofPattern("yyyy. M. d. a h:mm", Locale.KOREAN)

/** A camera's local wall time and an approximate area. Never retain the GPS pair. */
internal data class PhotoCapture(val takenAt: LocalDateTime?, val area: String?) {
    init { require(takenAt != null || !area.isNullOrBlank()) }
    val label: String get() = listOfNotNull(area, takenAt?.format(displayTime)).joinToString(" · ")
}

internal fun photoCapture(
    rawTime: String?, latitude: Double?, longitude: Double?, fallbackMillis: Long? = null
): PhotoCapture? {
    // Keep the original wall clock for photos from another time zone. Android's
    // DATE_TAKEN is an instant and is used only when the camera time isn't present.
    val camera = rawTime?.trim()?.takeIf { it.length in 16..40 }?.let {
        runCatching {
            if (it[4] == ':') LocalDateTime.parse(it, exifTime)
            else LocalDateTime.parse(it, DateTimeFormatter.ISO_DATE_TIME)
        }.getOrNull()?.takeIf { time -> time.year in 1..9999 }
    }
    val local = camera ?: fallbackMillis?.takeIf { it > 0 }?.let {
        Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDateTime().takeIf { time -> time.year in 1..9999 }
    }
    val area = if (latitude == null || longitude == null) null else nearbyArea(latitude, longitude)
    return if (local == null && area == null) null else PhotoCapture(local?.withSecond(0)?.withNano(0), area)
}

private data class City(val name: String, val lat: Double, val lon: Double)

// Approximate city reference points (WGS84, rounded). These are not municipal
// boundaries. Reference: https://www.findlatlng.org/place
private val cities = listOf(
    City("서울", 37.56, 126.99), City("서울", 37.50, 127.04), City("서울", 37.53, 126.91),
    City("서울", 37.64, 127.05), City("인천", 37.46, 126.65), City("인천", 37.45, 126.46),
    City("고양", 37.66, 126.84), City("의정부", 37.75, 127.04), City("부천", 37.50, 126.77),
    City("성남", 37.42, 127.13), City("수원", 37.26, 127.03), City("용인", 37.24, 127.18),
    City("남양주", 37.64, 127.21), City("안양", 37.39, 126.96), City("안산", 37.32, 126.82),
    City("김포", 37.62, 126.71), City("파주", 37.76, 126.78), City("이천", 37.28, 127.44),
    City("평택", 36.99, 127.11), City("화성", 37.20, 126.83), City("하남", 37.54, 127.21),
    City("춘천", 37.87, 127.73), City("원주", 37.34, 127.92), City("강릉", 37.75, 128.88),
    City("속초", 38.21, 128.59), City("동해", 37.52, 129.11), City("태백", 37.17, 128.99),
    City("세종", 36.49, 127.28), City("대전", 36.35, 127.39), City("청주", 36.64, 127.49),
    City("천안", 36.82, 127.11), City("충주", 36.99, 127.93), City("아산", 36.79, 127.00),
    City("보령", 36.33, 126.62), City("서산", 36.78, 126.45), City("제천", 37.13, 128.19),
    City("전주", 35.82, 127.15), City("군산", 35.97, 126.74), City("익산", 35.94, 126.95),
    City("광주", 35.17, 126.92), City("목포", 34.81, 126.39), City("순천", 34.95, 127.49),
    City("여수", 34.76, 127.66), City("대구", 35.87, 128.60), City("구미", 36.12, 128.34),
    City("안동", 36.57, 128.73), City("포항", 36.02, 129.34), City("경주", 35.85, 129.22),
    City("부산", 35.18, 129.08), City("울산", 35.55, 129.32), City("창원", 35.23, 128.68),
    City("진주", 35.18, 128.11), City("김해", 35.23, 128.88), City("통영", 34.85, 128.42),
    City("거제", 34.88, 128.62), City("제주", 33.51, 126.52), City("서귀포", 33.25, 126.56)
)

private fun nearbyArea(lat: Double, lon: Double): String? {
    if (lat !in 33.0..38.6 || lon !in 124.5..130.0) return null
    val lonScale = 111.32 * cos(Math.toRadians(lat))
    var best = 18.0 * 18.0
    var name: String? = null
    for (city in cities) {
        val north = (lat - city.lat) * 111.2
        val east = (lon - city.lon) * lonScale
        val squareKm = north * north + east * east
        if (squareKm < best) {
            best = squareKm
            name = city.name
        }
    }
    return name?.let { "$it 부근" }
}
