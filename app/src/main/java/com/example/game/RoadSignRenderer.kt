package com.example.game

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.util.Base64
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.BillboardItem
import com.example.data.CngStickerItem
import com.example.data.CustomizationCatalog
import com.example.data.GlobalGameConfig
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Generates crisp highway signboard, dynamic admin landmark signs, bus branding ("একুশে পরিবহন"),
 * "CNG পাম্প", custom CNG stickers (including admin-added text stickers), and large 3D highway
 * ad billboards (supporting compressed base64 uploads and remote image URLs).
 */
class RoadSignTextures(context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val bengaliTypeface: Typeface =
        ResourcesCompat.getFont(context, R.font.noto_sans_bengali) ?: Typeface.DEFAULT_BOLD

    private val signBitmaps: MutableMap<SignKind, Bitmap> = SignKind.entries.associateWith { kind ->
        renderSignBitmap(kind, kind.titleBn)
    }.toMutableMap()

    private val stickerBitmaps: MutableMap<String, Bitmap> = CustomizationCatalog.cngStickers.associate { item ->
        item.id to renderStickerBitmap(item)
    }.toMutableMap()

    private val billboardBitmaps: ConcurrentHashMap<String, Bitmap> = ConcurrentHashMap()
    private val billboardLoading: ConcurrentHashMap<String, Boolean> = ConcurrentHashMap()

    private var lastMaijdeeText: String = SignKind.MAIJDEE_COURT.titleBn
    private var lastSonapurText: String = SignKind.SONAPUR_BUS_STAND.titleBn
    private var lastNoakhaliText: String = SignKind.NOAKHALI_DIVISION.titleBn
    private var lastCustomStickerHash: Int = 0
    private var lastBillboardsHash: Int = 0

    val ekusheBusBanner: Bitmap = renderEkusheBusBanner()
    val cngPumpBanner: Bitmap = renderCngPumpBanner()

    fun syncWithConfig(config: GlobalGameConfig) {
        if (config.landmarkMaijdee != lastMaijdeeText) {
            lastMaijdeeText = config.landmarkMaijdee
            signBitmaps[SignKind.MAIJDEE_COURT] = renderSignBitmap(SignKind.MAIJDEE_COURT, config.landmarkMaijdee)
        }
        if (config.landmarkSonapur != lastSonapurText) {
            lastSonapurText = config.landmarkSonapur
            signBitmaps[SignKind.SONAPUR_BUS_STAND] = renderSignBitmap(SignKind.SONAPUR_BUS_STAND, config.landmarkSonapur)
        }
        if (config.landmarkNoakhali != lastNoakhaliText) {
            lastNoakhaliText = config.landmarkNoakhali
            signBitmaps[SignKind.NOAKHALI_DIVISION] = renderSignBitmap(SignKind.NOAKHALI_DIVISION, config.landmarkNoakhali)
        }

        val stickerHash = config.customStickers.hashCode()
        if (stickerHash != lastCustomStickerHash) {
            lastCustomStickerHash = stickerHash
            config.customStickers.forEach { item ->
                if (item.id.isNotBlank() && item.titleBn.isNotBlank()) {
                    stickerBitmaps[item.id] = renderStickerBitmap(item)
                }
            }
        }

        val bbHash = config.billboards.hashCode()
        if (bbHash != lastBillboardsHash) {
            lastBillboardsHash = bbHash
            config.billboards.forEach { item ->
                val cacheKey = billboardCacheKey(item)
                // Always render caption placeholder synchronously so billboard is crisp immediately
                if (!billboardBitmaps.containsKey(cacheKey)) {
                    billboardBitmaps[cacheKey] = renderBillboardBitmap(item, null)
                }
                if (item.base64Image.isNotBlank() || item.imageUrl.isNotBlank()) {
                    loadBillboardImageAsync(cacheKey, item)
                }
            }
        }
    }

    private fun billboardCacheKey(item: BillboardItem): String =
        "${item.id}_${item.captionBn.hashCode()}_${item.imageUrl.hashCode()}_${item.base64Image.hashCode()}"

    private fun loadBillboardImageAsync(cacheKey: String, item: BillboardItem) {
        if (billboardLoading.putIfAbsent(cacheKey, true) != null) return
        scope.launch {
            val decoded = try {
                when {
                    item.base64Image.isNotBlank() -> decodeBase64Bitmap(item.base64Image)
                    item.imageUrl.startsWith("http://") || item.imageUrl.startsWith("https://") ->
                        downloadUrlBitmap(item.imageUrl)
                    else -> null
                }
            } catch (_: Throwable) {
                null
            }
            if (decoded != null) {
                val composed = renderBillboardBitmap(item, decoded)
                billboardBitmaps[cacheKey] = composed
                if (!decoded.isRecycled) decoded.recycle()
            }
        }
    }

    private fun decodeBase64Bitmap(raw: String): Bitmap? {
        val cleaned = if (raw.contains(",")) raw.substringAfter(",") else raw
        val bytes = Base64.decode(cleaned, Base64.DEFAULT)
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }

    private fun downloadUrlBitmap(urlStr: String): Bitmap? {
        val conn = (URL(urlStr).openConnection() as? HttpURLConnection) ?: return null
        conn.connectTimeout = 5000
        conn.readTimeout = 5000
        conn.instanceFollowRedirects = true
        return try {
            conn.inputStream.use { stream ->
                val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                BitmapFactory.decodeStream(stream, null, opts)
            }
        } finally {
            conn.disconnect()
        }
    }

    fun getBitmap(kind: SignKind): Bitmap = signBitmaps[kind] ?: renderSignBitmap(kind, kind.titleBn)

    fun getStickerBitmap(stickerId: String): Bitmap =
        stickerBitmaps[stickerId] ?: stickerBitmaps.getValue(CustomizationCatalog.DEFAULT_STICKER_ID)

    fun getBillboardBitmap(item: BillboardItem): Bitmap {
        val key = billboardCacheKey(item)
        return billboardBitmaps[key] ?: renderBillboardBitmap(item, null).also {
            billboardBitmaps[key] = it
        }
    }

    fun recycle() {
        scope.cancel()
        signBitmaps.values.forEach { if (!it.isRecycled) it.recycle() }
        stickerBitmaps.values.forEach { if (!it.isRecycled) it.recycle() }
        billboardBitmaps.values.forEach { if (!it.isRecycled) it.recycle() }
        if (!ekusheBusBanner.isRecycled) ekusheBusBanner.recycle()
        if (!cngPumpBanner.isRecycled) cngPumpBanner.recycle()
    }

    private fun renderBillboardBitmap(item: BillboardItem, photo: Bitmap?): Bitmap {
        val w = 640
        val h = 360
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)

        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, h.toFloat(),
                intArrayOf(Color.parseColor("#0D2C22"), Color.parseColor("#121A16")),
                null,
                Shader.TileMode.CLAMP,
            )
        }
        c.drawRoundRect(RectF(6f, 6f, w - 6f, h - 6f), 20f, 20f, bg)

        if (photo != null) {
            val destTop = 18
            val destBottom = if (item.captionBn.isNotBlank()) h - 82 else h - 18
            val destRect = Rect(18, destTop, w - 18, destBottom)
            val srcRatio = photo.width.toFloat() / photo.height.coerceAtLeast(1)
            val dstRatio = destRect.width().toFloat() / destRect.height().coerceAtLeast(1)
            val srcRect = if (srcRatio > dstRatio) {
                val cropW = (photo.height * dstRatio).toInt()
                val left = ((photo.width - cropW) / 2).coerceAtLeast(0)
                Rect(left, 0, left + cropW, photo.height)
            } else {
                val cropH = (photo.width / dstRatio).toInt()
                val top = ((photo.height - cropH) / 2).coerceAtLeast(0)
                Rect(0, top, photo.width, top + cropH)
            }
            c.drawBitmap(photo, srcRect, destRect, Paint(Paint.FILTER_BITMAP_FLAG))
        } else {
            // Attractive branded fallback frame when only caption is configured
            val accent = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, w.toFloat(), h.toFloat(),
                    intArrayOf(Color.parseColor("#006A4E"), Color.parseColor("#004C38")),
                    null,
                    Shader.TileMode.CLAMP,
                )
            }
            c.drawRoundRect(RectF(20f, 20f, w - 20f, h - 20f), 14f, 14f, accent)
            val badge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#F4B400")
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(bengaliTypeface, Typeface.BOLD)
                textSize = 42f
            }
            c.drawText("আঁই কিচ্ছি • বিজ্ঞাপন", w * 0.5f, h * 0.44f, badge)
        }

        if (item.captionBn.isNotBlank()) {
            val stripTop = if (photo != null) h - 78f else h * 0.52f
            val strip = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#E6121A16")
            }
            c.drawRect(RectF(14f, stripTop, w - 14f, h - 14f), strip)
            val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = Typeface.create(bengaliTypeface, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                color = Color.parseColor("#FFEB66")
                textSize = 42f
            }
            while (txt.measureText(item.captionBn) > w - 52f && txt.textSize > 22f) {
                txt.textSize -= 2f
            }
            val fm = txt.fontMetrics
            val cy = (stripTop + h - 14f) * 0.5f - (fm.ascent + fm.descent) * 0.5f
            c.drawText(item.captionBn, w * 0.5f, cy, txt)
        }

        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 10f
            color = Color.parseColor("#F4B400")
        }
        c.drawRoundRect(RectF(8f, 8f, w - 8f, h - 8f), 18f, 18f, border)
        return bmp
    }

    private fun renderStickerBitmap(item: CngStickerItem): Bitmap {
        val w = 480
        val h = 112
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)

        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = runCatching { Color.parseColor(item.bgHex) }.getOrDefault(Color.parseColor("#006A4E"))
        }
        c.drawRoundRect(RectF(4f, 4f, w - 4f, h - 4f), 20f, 20f, bg)

        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 7f
            color = runCatching { Color.parseColor(item.borderHex) }.getOrDefault(Color.parseColor("#F4B400"))
        }
        c.drawRoundRect(RectF(7f, 7f, w - 7f, h - 7f), 18f, 18f, border)

        val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(bengaliTypeface, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            color = runCatching { Color.parseColor(item.textHex) }.getOrDefault(Color.WHITE)
            textSize = 52f
        }
        while (txt.measureText(item.titleBn) > w - 40f && txt.textSize > 24f) {
            txt.textSize -= 2f
        }
        val fm = txt.fontMetrics
        val cy = h * 0.5f - (fm.ascent + fm.descent) * 0.5f
        c.drawText(item.titleBn, w * 0.5f, cy, txt)
        return bmp
    }

    private fun renderEkusheBusBanner(): Bitmap {
        val w = 512
        val h = 128
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)

        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat(), 0f,
                intArrayOf(Color.parseColor("#C61A21"), Color.parseColor("#E6282F"), Color.parseColor("#C61A21")),
                null,
                Shader.TileMode.CLAMP,
            )
        }
        c.drawRoundRect(RectF(4f, 4f, w - 4f, h - 4f), 16f, 16f, bg)

        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 6f
            color = Color.parseColor("#F4B400")
        }
        c.drawRoundRect(RectF(8f, 8f, w - 8f, h - 8f), 14f, 14f, border)

        val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(bengaliTypeface, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            color = Color.WHITE
            textSize = 58f
            setShadowLayer(4f, 0f, 3f, Color.parseColor("#88000000"))
        }
        c.drawText("একুশে পরিবহন", w / 2f, 82f, txt)
        return bmp
    }

    private fun renderCngPumpBanner(): Bitmap {
        val w = 560
        val h = 180
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)

        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, h.toFloat(),
                intArrayOf(Color.parseColor("#007D5A"), Color.parseColor("#00523B")),
                null,
                Shader.TileMode.CLAMP,
            )
        }
        c.drawRoundRect(RectF(6f, 6f, w - 6f, h - 6f), 22f, 22f, bg)

        val yellowBar = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F4B400")
        }
        c.drawRect(RectF(14f, 14f, w - 14f, 34f), yellowBar)
        c.drawRect(RectF(14f, h - 34f, w - 14f, h - 14f), yellowBar)

        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 8f
            color = Color.parseColor("#FFCF40")
        }
        c.drawRoundRect(RectF(8f, 8f, w - 8f, h - 8f), 20f, 20f, border)

        val title = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(bengaliTypeface, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            color = Color.parseColor("#FFEB66")
            textSize = 68f
            setShadowLayer(4f, 0f, 3f, Color.parseColor("#AA000000"))
        }
        c.drawText("CNG পাম্প", w / 2f, 112f, title)

        val sub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(bengaliTypeface, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
            color = Color.WHITE
            textSize = 28f
        }
        c.drawText("ফ্রি গ্যাস রিফিল • বাম লেন", w / 2f, 140f, sub)
        return bmp
    }

    private fun renderSignBitmap(kind: SignKind, customTitle: String): Bitmap {
        val width = 640
        val height = 240
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val outerRect = RectF(6f, 6f, width - 6f, height - 6f)
        val innerRect = RectF(20f, 20f, width - 20f, height - 20f)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = if (kind.isGoldenBanner) {
                LinearGradient(
                    0f, 0f, width.toFloat(), height.toFloat(),
                    intArrayOf(Color.parseColor("#006A4E"), Color.parseColor("#004C38")),
                    null,
                    Shader.TileMode.CLAMP,
                )
            } else {
                LinearGradient(
                    0f, 0f, 0f, height.toFloat(),
                    intArrayOf(Color.parseColor("#007A59"), Color.parseColor("#00523B")),
                    null,
                    Shader.TileMode.CLAMP,
                )
            }
        }
        canvas.drawRoundRect(outerRect, 26f, 26f, bgPaint)

        val outerBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 8f
            color = if (kind.isGoldenBanner) Color.parseColor("#F4B400") else Color.parseColor("#E6F2EC")
        }
        canvas.drawRoundRect(outerRect, 26f, 26f, outerBorder)

        val innerBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            color = if (kind.isGoldenBanner) Color.parseColor("#FFCF40") else Color.parseColor("#F4B400")
        }
        canvas.drawRoundRect(innerRect, 18f, 18f, innerBorder)

        val topRibbon = RectF(40f, 34f, width - 40f, 52f)
        val ribbonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F4B400")
        }
        canvas.drawRoundRect(topRibbon, 9f, 9f, ribbonPaint)

        if (kind.isGoldenBanner) {
            val circlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#D92027")
            }
            canvas.drawCircle(78f, 126f, 26f, circlePaint)
            val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 4f
                color = Color.parseColor("#F4B400")
            }
            canvas.drawCircle(78f, 126f, 26f, ringPaint)
        } else {
            val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#F4B400")
            }
            canvas.drawRoundRect(RectF(44f, 88f, 108f, 162f), 14f, 14f, badgePaint)
            val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#121A16")
                style = Paint.Style.FILL
            }
            val arrow = Path().apply {
                moveTo(76f, 98f)
                lineTo(96f, 122f)
                lineTo(84f, 122f)
                lineTo(84f, 152f)
                lineTo(68f, 152f)
                lineTo(68f, 122f)
                lineTo(56f, 122f)
                close()
            }
            canvas.drawPath(arrow, arrowPaint)
        }

        val textCenterX = if (kind.isGoldenBanner) width / 2f + 22f else width / 2f + 34f
        val maxTextWidth = width - 154f
        val titleText = customTitle.ifBlank { kind.titleBn }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(bengaliTypeface, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            color = if (kind.isGoldenBanner) Color.parseColor("#FFCF40") else Color.WHITE
            textSize = 52f
            setShadowLayer(4f, 0f, 3f, Color.parseColor("#88000000"))
        }
        while (titlePaint.measureText(titleText) > maxTextWidth && titlePaint.textSize > 24f) {
            titlePaint.textSize -= 2f
        }
        canvas.drawText(titleText, textCenterX, 132f, titlePaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(bengaliTypeface, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
            color = if (kind.isGoldenBanner) Color.parseColor("#F6FBF8") else Color.parseColor("#FFCF40")
            textSize = 30f
        }
        canvas.drawText(kind.subtitleBn, textCenterX, 186f, subPaint)

        val bottomStripe = RectF(48f, height - 28f, width - 48f, height - 22f)
        val stripePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#44FFFFFF")
        }
        canvas.drawRoundRect(bottomStripe, 3f, 3f, stripePaint)

        return bitmap
    }
}
