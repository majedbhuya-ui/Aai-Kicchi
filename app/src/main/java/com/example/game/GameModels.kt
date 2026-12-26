package com.example.game

import androidx.compose.runtime.Immutable
import com.example.data.GlobalGameConfig

enum class ScreenPhase {
    LOADING,
    AUTH,
    START,
    GARAGE,
    ADMIN,
    PLAYING,
    GAME_OVER,
}

enum class GameOverReason {
    CRASH,
    OUT_OF_GAS,
}

enum class SignKind(
    val titleBn: String,
    val subtitleBn: String,
    val isGoldenBanner: Boolean,
    val arrowDirection: Int,
) {
    MAIJDEE_COURT(
        titleBn = "মাইজদী কোর্ট - জিরো পয়েন্ট",
        subtitleBn = "সোজাসুজি ২.৫ কি.মি.",
        isGoldenBanner = false,
        arrowDirection = 0,
    ),
    SONAPUR_BUS_STAND(
        titleBn = "সোনাপুর বাস স্ট্যান্ড",
        subtitleBn = "সামনে ১.২ কি.মি.",
        isGoldenBanner = false,
        arrowDirection = 1,
    ),
    NOAKHALI_DIVISION(
        titleBn = "নোয়াখালী বিভাগ চাই",
        subtitleBn = "আমাদের প্রাণের দাবি",
        isGoldenBanner = true,
        arrowDirection = 0,
    ),
}

enum class TreeKind {
    COCONUT,
    BETEL_NUT,
}

enum class TrafficKind(
    val halfWidth: Float,
    val halfLength: Float,
    val height: Float,
    val baseSpeedKmh: Float,
) {
    EKUSHE_BUS(halfWidth = 1.12f, halfLength = 3.25f, height = 3.05f, baseSpeedKmh = 30f),
    TRUCK(halfWidth = 1.06f, halfLength = 2.65f, height = 2.65f, baseSpeedKmh = 26f),
    PRIVATE_CAR(halfWidth = 0.88f, halfLength = 1.95f, height = 1.48f, baseSpeedKmh = 36f),
}

enum class HazardKind(
    val halfWidth: Float,
    val halfLength: Float,
) {
    POTHOLE(halfWidth = 0.92f, halfLength = 0.85f),
    SPEED_BREAKER(halfWidth = 1.52f, halfLength = 0.55f),
}

enum class DialogueTone {
    HUMOR,
    WARNING,
    REFILL,
    PUMP_HINT,
}

data class TreeProp(
    val z: Float,
    val x: Float,
    val kind: TreeKind,
    val height: Float,
    val swayPhase: Float,
    val leanAngle: Float,
)

data class SignProp(
    val z: Float,
    val side: Int,
    val kind: SignKind,
    var announced: Boolean = false,
)

data class BillboardProp(
    val z: Float,
    val side: Int,
    val slotIndex: Int,
)

data class CloudProp(
    val x: Float,
    val y: Float,
    val scale: Float,
    val speed: Float,
)

data class PoleProp(
    val z: Float,
    val side: Int,
)

data class TrafficVehicle(
    val id: Int,
    val kind: TrafficKind,
    val lane: Int,
    var z: Float,
    val speedKmh: Float,
    val colorVariant: Int,
    var nearMissAwarded: Boolean = false,
)

data class RoadHazard(
    val id: Int,
    val kind: HazardKind,
    val lane: Int,
    val z: Float,
    var triggered: Boolean = false,
)

data class GasStationProp(
    val z: Float,
    val lane: Int = 0, // Always left lane per Step 2 spec!
    var refilled: Boolean = false,
    var hinted: Boolean = false,
)

@Immutable
data class DialoguePopup(
    val message: String,
    val bonusText: String? = null,
    val tone: DialogueTone = DialogueTone.HUMOR,
    val token: Int = 0,
)

@Immutable
data class GameHudState(
    val phase: ScreenPhase = ScreenPhase.LOADING,
    val loadingProgress: Float = 0f,
    val speedKmh: Int = 0,
    val distanceMeters: Int = 0,
    val currentLane: Int = 1,
    val isAccelerating: Boolean = false,
    val isBraking: Boolean = false,
    val isHonking: Boolean = false,
    val isPaused: Boolean = false,
    val isSoundEnabled: Boolean = true,
    val gasLevel: Float = 1f, // 0f..1f
    val runTaka: Int = 0,
    val totalWalletTaka: Int = 0,
    val nearMissCount: Int = 0,
    val nextPumpMeters: Int = 500,
    val activeSignBanner: SignKind? = null,
    val activeSignBannerText: String? = null,
    val signBannerToken: Int = 0,
    val activeDialogue: DialoguePopup? = null,
    val gameOverReason: GameOverReason = GameOverReason.CRASH,
    val hornRippleToken: Int = 0,
    val isGuestMode: Boolean = false,
    val signedInName: String? = null,
    val signedInEmail: String? = null,
    val isSuperAdmin: Boolean = false,
    val isBanned: Boolean = false,
    val isCloudSynced: Boolean = false,
    val unlockedOutfits: Set<String> = setOf("default_lungi"),
    val equippedOutfit: String = "default_lungi",
    val unlockedStickers: Set<String> = setOf("mayer_doa"),
    val equippedSticker: String = "mayer_doa",
    val shopMessage: String? = null,
    val shopMessageIsError: Boolean = false,
    val globalConfig: GlobalGameConfig = GlobalGameConfig(),
)

object RoadConfig {
    const val LANE_WIDTH = 3.2f
    const val ROAD_HALF_WIDTH = LANE_WIDTH * 1.5f
    const val SHOULDER_WIDTH = 0.65f
    const val DRAW_DISTANCE = 220f
    const val SEGMENT_LENGTH = 6f
    const val MAX_SPEED_KMH = 96f
    const val CRUISE_SPEED_KMH = 44f
    const val MIN_SPEED_KMH = 0f
    const val GAS_PUMP_INTERVAL_METERS = 500
    const val NEAR_MISS_BONUS_TAKA = 50
    const val METERS_PER_TAKA = 10

    // Player CNG bounding dimensions for accurate collision detection
    const val CNG_HALF_WIDTH = 0.72f
    const val CNG_HALF_LENGTH = 1.12f

    fun laneCenterX(laneIndex: Int): Float = (laneIndex - 1) * LANE_WIDTH

    fun toBengaliDigits(value: Int): String {
        val raw = value.toString()
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            sb.append(
                when (ch) {
                    '0' -> '০'
                    '1' -> '১'
                    '2' -> '২'
                    '3' -> '৩'
                    '4' -> '৪'
                    '5' -> '৫'
                    '6' -> '৬'
                    '7' -> '৭'
                    '8' -> '৮'
                    '9' -> '৯'
                    else -> ch
                },
            )
        }
        return sb.toString()
    }
}
