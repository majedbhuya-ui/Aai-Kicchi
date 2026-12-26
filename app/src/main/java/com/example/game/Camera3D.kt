package com.example.game

import android.graphics.Matrix
import android.graphics.Paint
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

data class Vec3(val x: Float, val y: Float, val z: Float)

data class ProjectedPoint(
    val x: Float,
    val y: Float,
    val depth: Float, // positive distance in front of camera
) {
    fun toOffset(): Offset = Offset(x, y)
}

/**
 * Lightweight 3D perspective camera for the Noakhali endless driving world.
 * World convention: +X right, +Y up, +Z forward toward the horizon.
 */
class Camera3D {
    var posX: Float = 0f
    var posY: Float = 3.1f
    var posZ: Float = -6.8f

    var pitch: Float = -0.10f // negative looks slightly down
    var yaw: Float = 0f       // positive looks right
    var roll: Float = 0f      // subtle chase-camera banking
    var fovDeg: Float = 58f

    private var width: Float = 1080f
    private var height: Float = 1920f
    private var focalLen: Float = 900f

    private var cosPitch = 1f
    private var sinPitch = 0f
    private var cosYaw = 1f
    private var sinYaw = 0f
    private var cosRoll = 1f
    private var sinRoll = 0f

    fun configure(viewWidth: Float, viewHeight: Float) {
        width = viewWidth.coerceAtLeast(1f)
        height = viewHeight.coerceAtLeast(1f)
        val fovRad = Math.toRadians(fovDeg.toDouble()).toFloat()
        // Anchor FOV vertically with gentle scaling so portrait & landscape both feel natural
        val refSpan = (height * 0.56f + width * 0.44f)
        focalLen = (refSpan * 0.5f) / tan(fovRad * 0.5f)
        cosPitch = cos(pitch)
        sinPitch = sin(pitch)
        cosYaw = cos(yaw)
        sinYaw = sin(yaw)
        cosRoll = cos(roll)
        sinRoll = sin(roll)
    }

    fun project(worldX: Float, worldY: Float, worldZ: Float): ProjectedPoint? {
        val dx = worldX - posX
        val dy = worldY - posY
        val dz = worldZ - posZ

        // Rotate by -yaw around Y
        val rx = dx * cosYaw - dz * sinYaw
        val rzYaw = dx * sinYaw + dz * cosYaw

        // Rotate by -pitch around X (positive pitch looks up, so subtract pitch from Y->Z)
        val ry = dy * cosPitch - rzYaw * sinPitch
        val rz = dy * sinPitch + rzYaw * cosPitch

        if (rz <= 0.18f) return null

        // Rotate by roll around Z (screen space tilt)
        val fx = rx * cosRoll - ry * sinRoll
        val fy = rx * sinRoll + ry * cosRoll

        val scale = focalLen / rz
        val sx = width * 0.5f + fx * scale
        val sy = height * 0.43f - fy * scale
        return ProjectedPoint(sx, sy, rz)
    }

    fun project(v: Vec3): ProjectedPoint? = project(v.x, v.y, v.z)

    /**
     * Horizon Y coordinate on screen matching the camera pitch.
     */
    fun horizonY(): Float {
        val farY = -sinPitch
        val farZ = cosPitch.coerceAtLeast(0.05f)
        val scale = focalLen / farZ
        return height * 0.43f - farY * scale
    }

    fun scaleAtDepth(depth: Float): Float = focalLen / depth.coerceAtLeast(0.5f)
}

/**
 * Reusable 3D painter-sorted render command list.
 */
interface DrawCmd3D {
    val depth: Float
    fun draw(scope: DrawScope)
}

class PolyCmd(
    override val depth: Float,
    private val points: List<Offset>,
    private val fillColor: Color,
    private val strokeColor: Color? = null,
    private val strokeWidth: Float = 1.2f,
) : DrawCmd3D {
    override fun draw(scope: DrawScope) {
        if (points.size < 3) return
        val path = Path().apply {
            moveTo(points[0].x, points[0].y)
            for (i in 1 until points.size) {
                lineTo(points[i].x, points[i].y)
            }
            close()
        }
        scope.drawPath(path = path, color = fillColor)
        if (strokeColor != null && strokeWidth > 0f) {
            scope.drawPath(
                path = path,
                color = strokeColor,
                style = Stroke(width = strokeWidth),
            )
        }
    }
}

class LineCmd(
    override val depth: Float,
    private val start: Offset,
    private val end: Offset,
    private val color: Color,
    private val strokeWidth: Float,
) : DrawCmd3D {
    override fun draw(scope: DrawScope) {
        scope.drawLine(
            color = color,
            start = start,
            end = end,
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round,
        )
    }
}

class CircleCmd(
    override val depth: Float,
    private val center: Offset,
    private val radius: Float,
    private val fillColor: Color,
    private val strokeColor: Color? = null,
    private val strokeWidth: Float = 0f,
) : DrawCmd3D {
    override fun draw(scope: DrawScope) {
        if (radius <= 0.3f) return
        scope.drawCircle(color = fillColor, radius = radius, center = center)
        if (strokeColor != null && strokeWidth > 0f) {
            scope.drawCircle(
                color = strokeColor,
                radius = radius,
                center = center,
                style = Stroke(width = strokeWidth),
            )
        }
    }
}

class OvalCmd(
    override val depth: Float,
    private val center: Offset,
    private val rx: Float,
    private val ry: Float,
    private val fillColor: Color,
) : DrawCmd3D {
    override fun draw(scope: DrawScope) {
        if (rx <= 0.5f || ry <= 0.5f) return
        scope.drawOval(
            color = fillColor,
            topLeft = Offset(center.x - rx, center.y - ry),
            size = androidx.compose.ui.geometry.Size(rx * 2f, ry * 2f),
        )
    }
}

class BitmapQuadCmd(
    override val depth: Float,
    private val bitmap: android.graphics.Bitmap,
    private val topLeft: Offset,
    private val topRight: Offset,
    private val bottomRight: Offset,
    private val bottomLeft: Offset,
    private val paint: Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG),
) : DrawCmd3D {
    override fun draw(scope: DrawScope) {
        if (bitmap.isRecycled) return
        scope.drawIntoCanvas { canvas ->
            val src = floatArrayOf(
                0f, 0f,
                bitmap.width.toFloat(), 0f,
                bitmap.width.toFloat(), bitmap.height.toFloat(),
                0f, bitmap.height.toFloat(),
            )
            val dst = floatArrayOf(
                topLeft.x, topLeft.y,
                topRight.x, topRight.y,
                bottomRight.x, bottomRight.y,
                bottomLeft.x, bottomLeft.y,
            )
            val matrix = Matrix()
            if (matrix.setPolyToPoly(src, 0, dst, 0, 4)) {
                canvas.nativeCanvas.drawBitmap(bitmap, matrix, paint)
            }
        }
    }
}

class TextCmd(
    override val depth: Float,
    private val text: String,
    private val center: Offset,
    private val textSizePx: Float,
    private val color: Int,
    private val rotationDeg: Float = 0f,
    private val skewX: Float = 0f,
) : DrawCmd3D {
    override fun draw(scope: DrawScope) {
        if (textSizePx < 4f) return
        scope.drawIntoCanvas { canvas ->
            val nc = canvas.nativeCanvas
            nc.save()
            nc.translate(center.x, center.y)
            if (rotationDeg != 0f) nc.rotate(rotationDeg)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color
                this.textSize = textSizePx
                textAlign = Paint.Align.CENTER
                isFakeBoldText = true
                textSkewX = skewX
            }
            val fm = paint.fontMetrics
            val baselineY = -(fm.ascent + fm.descent) * 0.5f
            nc.drawText(text, 0f, baselineY, paint)
            nc.restore()
        }
    }
}
