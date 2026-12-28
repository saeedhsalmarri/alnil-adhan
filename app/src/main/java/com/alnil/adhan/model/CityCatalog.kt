package com.alnil.adhan.model

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

object CityCatalog {
    const val MAKKAH_LAT = 21.422487
    const val MAKKAH_LON = 39.826206

    val DEFAULT_CITY = CityPreset(
        id = "sharjah_uae",
        nameEn = "Sharjah",
        nameAr = "الشارقة",
        countryEn = "UAE",
        countryAr = "الإمارات",
        latitude = 25.3463,
        longitude = 55.4209
    )

    val presets: List<CityPreset> = listOf(
        DEFAULT_CITY,
        CityPreset("dubai_uae", "Dubai", "دبي", "UAE", "الإمارات", 25.2048, 55.2708),
        CityPreset("abu_dhabi_uae", "Abu Dhabi", "أبوظبي", "UAE", "الإمارات", 24.4539, 54.3773),
        CityPreset("ajman_uae", "Ajman", "عجمان", "UAE", "الإمارات", 25.4052, 55.5136),
        CityPreset("al_ain_uae", "Al Ain", "العين", "UAE", "الإمارات", 24.1302, 55.8023),
        CityPreset("rak_uae", "Ras Al Khaimah", "رأس الخيمة", "UAE", "الإمارات", 25.7895, 55.9432),
        CityPreset("fujairah_uae", "Fujairah", "الفجيرة", "UAE", "الإمارات", 25.1288, 56.3265),
        CityPreset("uaq_uae", "Umm Al Quwain", "أم القيوين", "UAE", "الإمارات", 25.5647, 55.5552),
        CityPreset("makkah_sa", "Makkah", "مكة المكرمة", "Saudi Arabia", "السعودية", MAKKAH_LAT, MAKKAH_LON),
        CityPreset("madinah_sa", "Madinah", "المدينة المنورة", "Saudi Arabia", "السعودية", 24.4672, 39.6112),
        CityPreset("riyadh_sa", "Riyadh", "الرياض", "Saudi Arabia", "السعودية", 24.7136, 46.6753),
        CityPreset("jeddah_sa", "Jeddah", "جدة", "Saudi Arabia", "السعودية", 21.4858, 39.1925),
        CityPreset("doha_qa", "Doha", "الدوحة", "Qatar", "قطر", 25.2854, 51.5310),
        CityPreset("kuwait_kw", "Kuwait City", "الكويت", "Kuwait", "الكويت", 29.3759, 47.9774),
        CityPreset("muscat_om", "Muscat", "مسقط", "Oman", "عُمان", 23.5880, 58.3829),
        CityPreset("manama_bh", "Manama", "المنامة", "Bahrain", "البحرين", 26.2285, 50.5860),
        CityPreset("cairo_eg", "Cairo", "القاهرة", "Egypt", "مصر", 30.0444, 31.2357),
        CityPreset("amman_jo", "Amman", "عمّان", "Jordan", "الأردن", 31.9454, 35.9284),
        CityPreset("istanbul_tr", "Istanbul", "إسطنبول", "Turkey", "تركيا", 41.0082, 28.9784),
        CityPreset("london_uk", "London", "لندن", "UK", "المملكة المتحدة", 51.5072, -0.1276),
        CityPreset("new_york_us", "New York", "نيويورك", "USA", "الولايات المتحدة", 40.7128, -74.0060),
        CityPreset("kuala_lumpur_my", "Kuala Lumpur", "كوالالمبور", "Malaysia", "ماليزيا", 3.1390, 101.6869)
    )

    fun findById(id: String?): CityPreset? = presets.firstOrNull { it.id == id }

    /**
     * Computes great-circle distance (km) from the given coordinates to the Kaaba in Makkah.
     */
    fun distanceToMakkahKm(latitude: Double, longitude: Double): Double {
        val earthRadiusKm = 6371.0
        val dLat = Math.toRadians(MAKKAH_LAT - latitude)
        val dLon = Math.toRadians(MAKKAH_LON - longitude)
        val lat1 = Math.toRadians(latitude)
        val lat2 = Math.toRadians(MAKKAH_LAT)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(lat1) * cos(lat2) * sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return earthRadiusKm * c
    }
}
