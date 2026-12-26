package com.example.data

import androidx.compose.runtime.Immutable

const val SUPER_ADMIN_EMAIL = "majedbhuya@gmail.com"

enum class WeatherMode(val labelBn: String) {
    SUNNY("রোদেলা দিন"),
    RAINY("বৃষ্টি ও ঝড়"),
    NIGHT("রাতের নোয়াখালী");

    companion object {
        fun fromRaw(raw: String?): WeatherMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SUNNY
    }
}

@Immutable
data class BillboardItem(
    val id: String = "",
    val captionBn: String = "",
    val imageUrl: String = "",
    val base64Image: String = "",
)

@Immutable
data class GlobalGameConfig(
    val billboards: List<BillboardItem> = emptyList(),
    val outfitPrices: Map<String, Int> = emptyMap(),
    val stickerPrices: Map<String, Int> = emptyMap(),
    val customStickers: List<CngStickerItem> = emptyList(),
    val speedMultiplier: Float = 1.0f,
    val trafficDensity: Float = 1.0f,
    val gasBurnRate: Float = 1.0f,
    val takaMultiplier: Int = 1,
    val obstacleFrequency: Float = 1.0f,
    val weatherMode: WeatherMode = WeatherMode.SUNNY,
    val landmarkMaijdee: String = "মাইজদী কোর্ট - জিরো পয়েন্ট",
    val landmarkSonapur: String = "সোনাপুর বাস স্ট্যান্ড",
    val landmarkNoakhali: String = "নোয়াখালী বিভাগ চাই",
    val noticeText: String = "",
    val maintenanceMode: Boolean = false,
    val maintenanceMessage: String = "গেমের আপডেট চলছে! একটু পরে আবার আসুন।",
)

fun isSuperAdminAccount(email: String?, isEmailVerified: Boolean): Boolean =
    !email.isNullOrBlank() &&
        email.trim().equals(SUPER_ADMIN_EMAIL, ignoreCase = true) &&
        isEmailVerified
