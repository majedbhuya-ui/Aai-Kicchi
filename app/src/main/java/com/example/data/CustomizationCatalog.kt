package com.example.data

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

@Immutable
data class DriverOutfitItem(
    val id: String,
    val titleBn: String,
    val priceTaka: Int,
    val shirtColor: Color,
    val secondaryColor: Color,
    val hasWhiteCap: Boolean = false,
    val hasSunglasses: Boolean = false,
    val badgeText: String? = null,
)

@Immutable
data class CngStickerItem(
    val id: String,
    val titleBn: String,
    val priceTaka: Int,
    val bgHex: String,
    val textHex: String,
    val borderHex: String,
)

object CustomizationCatalog {

    const val DEFAULT_OUTFIT_ID = "default_lungi"
    const val DEFAULT_STICKER_ID = "mayer_doa"

    val driverOutfits: List<DriverOutfitItem> = listOf(
        DriverOutfitItem(
            id = "default_lungi",
            titleBn = "সাদা গেঞ্জি ও লুঙ্গি",
            priceTaka = 0,
            shirtColor = Color(0xFFF3F4EE),
            secondaryColor = Color(0xFF1F5D78), // Classic checkered lungi accent
        ),
        DriverOutfitItem(
            id = "red_panjabi",
            titleBn = "লাল পাঞ্জাবি ও টুপি",
            priceTaka = 500,
            shirtColor = Color(0xFFC81E2B),
            secondaryColor = Color(0xFFF4B400), // Gold embroidered collar
            hasWhiteCap = true,
        ),
        DriverOutfitItem(
            id = "noakhali_tshirt",
            titleBn = "নোয়াখালী স্পেশাল টি-শার্ট",
            priceTaka = 1200,
            shirtColor = Color(0xFF006A4E),
            secondaryColor = Color(0xFFF4B400),
            badgeText = "নোয়াখালী",
        ),
        DriverOutfitItem(
            id = "sunglass_jacket",
            titleBn = "সানগ্লাস ও জ্যাকেট",
            priceTaka = 2500,
            shirtColor = Color(0xFF1E2226),
            secondaryColor = Color(0xFFF4B400),
            hasSunglasses = true,
        ),
    )

    val cngStickers: List<CngStickerItem> = listOf(
        CngStickerItem(
            id = "mayer_doa",
            titleBn = "মায়ের দোয়া",
            priceTaka = 0,
            bgHex = "#006A4E",
            textHex = "#FFEB66",
            borderHex = "#F4B400",
        ),
        CngStickerItem(
            id = "noakhali_express",
            titleBn = "নোয়াখালী এক্সপ্রেস",
            priceTaka = 300,
            bgHex = "#B81D24",
            textHex = "#FFFFFF",
            borderHex = "#F4B400",
        ),
        CngStickerItem(
            id = "oba_ki_hoise",
            titleBn = "ওবা কি হইছে?",
            priceTaka = 800,
            bgHex = "#F4B400",
            textHex = "#121A16",
            borderHex = "#006A4E",
        ),
        CngStickerItem(
            id = "halar_put_side_de",
            titleBn = "হালার পুত সাইড দে",
            priceTaka = 1500,
            bgHex = "#121A16",
            textHex = "#FFCF40",
            borderHex = "#FF3B30",
        ),
    )

    fun outfitById(id: String): DriverOutfitItem =
        driverOutfits.firstOrNull { it.id == id } ?: driverOutfits.first()

    fun stickerById(id: String): CngStickerItem =
        cngStickers.firstOrNull { it.id == id } ?: cngStickers.first()

    fun effectiveOutfits(config: GlobalGameConfig): List<DriverOutfitItem> =
        driverOutfits.map { item ->
            val override = config.outfitPrices[item.id]
            if (override != null) item.copy(priceTaka = override.coerceAtLeast(0)) else item
        }

    fun effectiveStickers(config: GlobalGameConfig): List<CngStickerItem> {
        val base = cngStickers.map { item ->
            val override = config.stickerPrices[item.id]
            if (override != null) item.copy(priceTaka = override.coerceAtLeast(0)) else item
        }
        val baseIds = base.map { it.id }.toSet()
        val extras = config.customStickers.filter { it.id.isNotBlank() && it.id !in baseIds }
        return base + extras
    }
}
