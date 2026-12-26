package com.example.data

import android.content.Context
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.tasks.await

/**
 * Real-time repository for /settings/globalConfig.
 * Readable by all players (including guests) and writable strictly by majedbhuya@gmail.com.
 */
class GlobalConfigRepository(
    private val db: FirebaseFirestore?,
) {
    constructor(context: Context) : this(safeFirestore(context))

    private val configDoc get() = db?.collection("settings")?.document("globalConfig")

    fun observeGlobalConfig(): Flow<GlobalGameConfig> = callbackFlow {
        val doc = configDoc
        if (doc == null) {
            trySend(GlobalGameConfig())
            close()
            return@callbackFlow
        }
        val listener = doc.addSnapshotListener { snap, error ->
            if (error != null) {
                handleFirestoreError(error, OperationType.GET, "settings/globalConfig")
                trySend(GlobalGameConfig())
                return@addSnapshotListener
            }
            if (snap != null && snap.exists()) {
                trySend(parseConfig(snap.data))
            } else {
                trySend(GlobalGameConfig())
            }
        }
        awaitClose { listener.remove() }
    }.catch { error ->
        if (error is CancellationException) throw error
        val fsErr = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        handleFirestoreError(fsErr ?: error, OperationType.GET, "settings/globalConfig")
        emit(GlobalGameConfig())
    }

    /** Real read-only connection health check measuring round-trip latency to Firestore. */
    suspend fun testConnection(): Result<Long> {
        val doc = configDoc
            ?: return Result.failure(IllegalStateException("Firebase কনফিগার করা হয়নি (অফলাইন/গেস্ট মোড চালু)।"))
        return try {
            val start = System.currentTimeMillis()
            doc.get().await()
            Result.success((System.currentTimeMillis() - start).coerceAtLeast(1L))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "settings/globalConfig")
            Result.failure(e)
        }
    }

    suspend fun saveGlobalConfig(config: GlobalGameConfig): Result<Unit> {
        val doc = configDoc
            ?: return Result.failure(IllegalStateException("Firebase সংযোগ নেই।"))
        val docPath = "settings/globalConfig"
        return try {
            val billboardMaps = config.billboards.take(5).mapIndexed { idx, b ->
                mapOf(
                    "id" to b.id.ifBlank { "bb_${idx + 1}" }.take(48),
                    "captionBn" to b.captionBn.take(80),
                    "imageUrl" to b.imageUrl.trim().take(500),
                    "base64Image" to b.base64Image.take(150_000),
                )
            }
            val customStickerMaps = config.customStickers.take(20).map { s ->
                mapOf(
                    "id" to s.id.take(48),
                    "titleBn" to s.titleBn.take(60),
                    "priceTaka" to s.priceTaka.coerceIn(0, 999_999).toLong(),
                    "bgHex" to s.bgHex.take(12),
                    "textHex" to s.textHex.take(12),
                    "borderHex" to s.borderHex.take(12),
                )
            }
            val safeOutfitPrices = config.outfitPrices.mapValues { (_, v) -> v.coerceIn(0, 999_999).toLong() }
            val safeStickerPrices = config.stickerPrices.mapValues { (_, v) -> v.coerceIn(0, 999_999).toLong() }
            val safeTakaMult = when (config.takaMultiplier) {
                2 -> 2L
                5 -> 5L
                else -> 1L
            }

            val payload = mapOf(
                "billboards" to billboardMaps,
                "outfitPrices" to safeOutfitPrices,
                "stickerPrices" to safeStickerPrices,
                "customStickers" to customStickerMaps,
                "speedMultiplier" to config.speedMultiplier.coerceIn(0.5f, 2.0f).toDouble(),
                "trafficDensity" to config.trafficDensity.coerceIn(0.3f, 2.2f).toDouble(),
                "gasBurnRate" to config.gasBurnRate.coerceIn(0.2f, 2.5f).toDouble(),
                "takaMultiplier" to safeTakaMult,
                "obstacleFrequency" to config.obstacleFrequency.coerceIn(0.2f, 2.2f).toDouble(),
                "weatherMode" to config.weatherMode.name,
                "landmarkMaijdee" to config.landmarkMaijdee.ifBlank { "মাইজদী কোর্ট - জিরো পয়েন্ট" }.take(80),
                "landmarkSonapur" to config.landmarkSonapur.ifBlank { "সোনাপুর বাস স্ট্যান্ড" }.take(80),
                "landmarkNoakhali" to config.landmarkNoakhali.ifBlank { "নোয়াখালী বিভাগ চাই" }.take(80),
                "noticeText" to config.noticeText.take(300),
                "maintenanceMode" to config.maintenanceMode,
                "maintenanceMessage" to config.maintenanceMessage.ifBlank { "গেমের আপডেট চলছে! একটু পরে আবার আসুন।" }.take(300),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            doc.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    private fun parseConfig(data: Map<String, Any>?): GlobalGameConfig {
        if (data == null) return GlobalGameConfig()

        val billboards = (data["billboards"] as? List<*>)
            ?.mapNotNull { raw ->
                val map = raw as? Map<*, *> ?: return@mapNotNull null
                BillboardItem(
                    id = map["id"] as? String ?: "",
                    captionBn = map["captionBn"] as? String ?: "",
                    imageUrl = map["imageUrl"] as? String ?: "",
                    base64Image = map["base64Image"] as? String ?: "",
                )
            }
            ?.take(5)
            ?: emptyList()

        val outfitPrices = (data["outfitPrices"] as? Map<*, *>)
            ?.entries
            ?.mapNotNull { (k, v) ->
                val key = k as? String ?: return@mapNotNull null
                val num = (v as? Number)?.toInt()?.coerceIn(0, 999_999) ?: return@mapNotNull null
                key to num
            }
            ?.toMap()
            ?: emptyMap()

        val stickerPrices = (data["stickerPrices"] as? Map<*, *>)
            ?.entries
            ?.mapNotNull { (k, v) ->
                val key = k as? String ?: return@mapNotNull null
                val num = (v as? Number)?.toInt()?.coerceIn(0, 999_999) ?: return@mapNotNull null
                key to num
            }
            ?.toMap()
            ?: emptyMap()

        val customStickers = (data["customStickers"] as? List<*>)
            ?.mapNotNull { raw ->
                val map = raw as? Map<*, *> ?: return@mapNotNull null
                val id = (map["id"] as? String)?.trim().orEmpty()
                val title = (map["titleBn"] as? String)?.trim().orEmpty()
                if (id.isEmpty() || title.isEmpty()) return@mapNotNull null
                CngStickerItem(
                    id = id,
                    titleBn = title,
                    priceTaka = (map["priceTaka"] as? Number)?.toInt()?.coerceIn(0, 999_999) ?: 0,
                    bgHex = (map["bgHex"] as? String)?.takeIf { it.startsWith("#") } ?: "#006A4E",
                    textHex = (map["textHex"] as? String)?.takeIf { it.startsWith("#") } ?: "#FFEB66",
                    borderHex = (map["borderHex"] as? String)?.takeIf { it.startsWith("#") } ?: "#F4B400",
                )
            }
            ?.take(20)
            ?: emptyList()

        val takaMultRaw = (data["takaMultiplier"] as? Number)?.toInt() ?: 1
        val takaMult = when (takaMultRaw) {
            2 -> 2
            5 -> 5
            else -> 1
        }

        return GlobalGameConfig(
            billboards = billboards,
            outfitPrices = outfitPrices,
            stickerPrices = stickerPrices,
            customStickers = customStickers,
            speedMultiplier = (data["speedMultiplier"] as? Number)?.toFloat()?.coerceIn(0.5f, 2.0f) ?: 1.0f,
            trafficDensity = (data["trafficDensity"] as? Number)?.toFloat()?.coerceIn(0.3f, 2.2f) ?: 1.0f,
            gasBurnRate = (data["gasBurnRate"] as? Number)?.toFloat()?.coerceIn(0.2f, 2.5f) ?: 1.0f,
            takaMultiplier = takaMult,
            obstacleFrequency = (data["obstacleFrequency"] as? Number)?.toFloat()?.coerceIn(0.2f, 2.2f) ?: 1.0f,
            weatherMode = WeatherMode.fromRaw(data["weatherMode"] as? String),
            landmarkMaijdee = (data["landmarkMaijdee"] as? String)?.takeIf { it.isNotBlank() } ?: "মাইজদী কোর্ট - জিরো পয়েন্ট",
            landmarkSonapur = (data["landmarkSonapur"] as? String)?.takeIf { it.isNotBlank() } ?: "সোনাপুর বাস স্ট্যান্ড",
            landmarkNoakhali = (data["landmarkNoakhali"] as? String)?.takeIf { it.isNotBlank() } ?: "নোয়াখালী বিভাগ চাই",
            noticeText = data["noticeText"] as? String ?: "",
            maintenanceMode = data["maintenanceMode"] as? Boolean ?: false,
            maintenanceMessage = (data["maintenanceMessage"] as? String)?.takeIf { it.isNotBlank() }
                ?: "গেমের আপডেট চলছে! একটু পরে আবার আসুন।",
        )
    }
}
