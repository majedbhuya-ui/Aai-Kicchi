package com.example.game

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.example.data.CustomizationCatalog
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Detailed low-poly 3D Bangladeshi CNG auto-rickshaw modeled faithfully after the user's
 * reference artwork, now featuring the live 3D Driver Character (সিএনজি ওয়ালা মামা)
 * wearing the equipped outfit and the dynamically rendered custom CNG sticker!
 */
object Cng3DModel {

    // Exact colors matched to the 2nd uploaded CNG reference image
    private val BodyGreen = Color(0xFF18C94F)
    private val BodyGreenBright = Color(0xFF28DB5F)
    private val BodyGreenSide = Color(0xFF11B243)
    private val BodyGreenShade = Color(0xFF0A7E35)
    private val BodyEmeraldTrim = Color(0xFF006A4E)
    private val CanvasHood = Color(0xFF475350)
    private val CanvasHoodTop = Color(0xFF56635F)
    private val CanvasHoodDark = Color(0xFF333D3A)
    private val InteriorDark = Color(0xFF1F2725)
    private val SeatDark = Color(0xFF182A24)
    private val FrontNavyApron = Color(0xFF1E2B4D)
    private val FrontNavyDark = Color(0xFF15203B)
    private val HeadlightRim = Color(0xFF4A2648)
    private val HeadlightWhite = Color(0xFFF6F9FC)
    private val HeadlightRed = Color(0xFFD92027)
    private val WindshieldBlue = Color(0xFF6CCFF6)
    private val WindshieldGlare = Color(0xAAFFFFFF)
    private val MirrorLilac = Color(0xFF8B80A6)
    private val MirrorRim = Color(0xFF2E2A38)
    private val TireBlack = Color(0xFF181C1B)
    private val TireSide = Color(0xFF282E2C)
    private val HubSilver = Color(0xFFE7ECEA)
    private val WireMeshGreen = Color(0xFF12D14F)
    private val BadgeYellow = Color(0xFFF4D015)
    private val BadgeRed = Color(0xFFD92027)
    private val TailLightOff = Color(0xFF8E1B20)
    private val TailLightOn = Color(0xFFFF2D32)
    private val DecalBlue = Color(0xFF1D4F91)
    private val FlowerLeafDark = Color(0xFF084B24)
    private val GroundShadow = Color(0x55000000)
    private val DriverSkin = Color(0xFFD59B72)
    private val DriverHair = Color(0xFF181615)

    fun emitCng(
        cmds: MutableList<DrawCmd3D>,
        cam: Camera3D,
        worldX: Float,
        worldY: Float,
        worldZ: Float,
        yawRad: Float,
        rollRad: Float,
        pitchRad: Float,
        wheelAngle: Float,
        isBraking: Boolean,
        isHonking: Boolean,
        hornWaveProgress: Float,
        timeSec: Float,
        equippedOutfitId: String = CustomizationCatalog.DEFAULT_OUTFIT_ID,
        stickerBitmap: Bitmap? = null,
    ) {
        val cosY = cos(yawRad)
        val sinY = sin(yawRad)
        val cosR = cos(rollRad)
        val sinR = sin(rollRad)
        val cosP = cos(pitchRad)
        val sinP = sin(pitchRad)

        // Local CNG space: +Z forward, +X right, +Y up (0 = ground)
        fun toWorld(lx: Float, ly: Float, lz: Float): Vec3 {
            // Roll around Z (around center height ~0.7f)
            val pivotY = 0.65f
            val py = ly - pivotY
            val rx = lx * cosR - py * sinR
            val ry = lx * sinR + py * cosR + pivotY

            // Pitch around X
            val py2 = ry - pivotY
            val ry2 = py2 * cosP - lz * sinP + pivotY
            val rz2 = py2 * sinP + lz * cosP

            // Yaw around Y
            val wx = rx * cosY + rz2 * sinY + worldX
            val wz = -rx * sinY + rz2 * cosY + worldZ
            return Vec3(wx, ry2 + worldY, wz)
        }

        fun proj(lx: Float, ly: Float, lz: Float): ProjectedPoint? =
            cam.project(toWorld(lx, ly, lz))

        fun addQuad(
            p1: Vec3, p2: Vec3, p3: Vec3, p4: Vec3,
            color: Color,
            stroke: Color? = null,
            strokeW: Float = 1.0f,
            depthBias: Float = 0f,
        ) {
            val a = cam.project(p1) ?: return
            val b = cam.project(p2) ?: return
            val c = cam.project(p3) ?: return
            val d = cam.project(p4) ?: return
            val avgDepth = (a.depth + b.depth + c.depth + d.depth) * 0.25f + depthBias
            cmds.add(PolyCmd(avgDepth, listOf(a.toOffset(), b.toOffset(), c.toOffset(), d.toOffset()), color, stroke, strokeW))
        }

        fun addLocalQuad(
            a: Triple<Float, Float, Float>,
            b: Triple<Float, Float, Float>,
            c: Triple<Float, Float, Float>,
            d: Triple<Float, Float, Float>,
            color: Color,
            stroke: Color? = null,
            strokeW: Float = 1.0f,
            depthBias: Float = 0f,
        ) {
            addQuad(
                toWorld(a.first, a.second, a.third),
                toWorld(b.first, b.second, b.third),
                toWorld(c.first, c.second, c.third),
                toWorld(d.first, d.second, d.third),
                color, stroke, strokeW, depthBias,
            )
        }

        fun addLine(
            a: Triple<Float, Float, Float>,
            b: Triple<Float, Float, Float>,
            color: Color,
            widthFactor: Float = 0.04f,
            depthBias: Float = 0f,
        ) {
            val pa = proj(a.first, a.second, a.third) ?: return
            val pb = proj(b.first, b.second, b.third) ?: return
            val d = (pa.depth + pb.depth) * 0.5f + depthBias
            val strokePx = (cam.scaleAtDepth(d) * widthFactor).coerceIn(1.0f, 10f)
            cmds.add(LineCmd(d, pa.toOffset(), pb.toOffset(), color, strokePx))
        }

        // Ground contact shadow right under CNG
        val shadowCenter = cam.project(worldX, 0.02f, worldZ)
        if (shadowCenter != null) {
            val s = cam.scaleAtDepth(shadowCenter.depth)
            cmds.add(
                OvalCmd(
                    depth = shadowCenter.depth + 0.6f,
                    center = shadowCenter.toOffset(),
                    rx = s * 1.15f,
                    ry = s * 0.34f,
                    fillColor = GroundShadow,
                ),
            )
        }

        // Helper for 3 wheels (1 front, 2 rear)
        fun emitWheel(wx: Float, wy: Float, wz: Float, radius: Float, halfWidth: Float, isFront: Boolean) {
            val center = proj(wx, wy, wz) ?: return
            val depth = center.depth
            val scale = cam.scaleAtDepth(depth)
            // Outer tire disc faces along local X axis; check projected X axis thickness
            val pOuter = proj(wx + if (wx >= 0) halfWidth else -halfWidth, wy, wz)
            val pInner = proj(wx - if (wx >= 0) halfWidth else -halfWidth, wy, wz)
            val tirePts = mutableListOf<Offset>()
            val rimPts = mutableListOf<Offset>()
            val segs = 12
            val faceOffset = if (isFront) 0f else (if (wx < 0) -halfWidth else halfWidth)
            for (i in 0 until segs) {
                val ang = wheelAngle + (i.toFloat() / segs) * (2f * PI.toFloat())
                val ly = wy + sin(ang) * radius
                val lz = wz + cos(ang) * radius
                val pt = proj(wx + faceOffset, ly, lz) ?: continue
                tirePts.add(pt.toOffset())
                val ptRim = proj(wx + faceOffset, wy + sin(ang) * radius * 0.44f, wz + cos(ang) * radius * 0.44f)
                if (ptRim != null) rimPts.add(ptRim.toOffset())
            }
            if (pOuter != null && pInner != null) {
                // Draw dark tread band connecting outer & inner wheel profiles
                val treadWidth = (scale * radius * 2.0f).coerceAtLeast(3f)
                cmds.add(LineCmd(depth + 0.08f, pInner.toOffset(), pOuter.toOffset(), TireBlack, treadWidth))
            }
            if (tirePts.size >= 4) {
                cmds.add(PolyCmd(depth + 0.02f, tirePts, TireSide, TireBlack, 1.4f))
            }
            if (rimPts.size >= 4) {
                cmds.add(PolyCmd(depth - 0.02f, rimPts, HubSilver, Color(0xFF8C9794), 1.0f))
            }
            // Subtle rotating spoke indicator for speed motion feel
            val spokeAng = wheelAngle
            addLine(
                Triple(wx + faceOffset, wy, wz),
                Triple(wx + faceOffset, wy + sin(spokeAng) * radius * 0.42f, wz + cos(spokeAng) * radius * 0.42f),
                Color(0xFF6B7773),
                0.025f,
                depthBias = -0.04f,
            )
        }

        // 1. Wheels
        emitWheel(wx = 0f, wy = 0.27f, wz = 1.06f, radius = 0.27f, halfWidth = 0.11f, isFront = true)
        emitWheel(wx = -0.68f, wy = 0.27f, wz = -0.78f, radius = 0.27f, halfWidth = 0.12f, isFront = false)
        emitWheel(wx = 0.68f, wy = 0.27f, wz = -0.78f, radius = 0.27f, halfWidth = 0.12f, isFront = false)

        // 2. Chassis floor pan & dark interior cavity
        addLocalQuad(
            Triple(-0.68f, 0.30f, -1.05f), Triple(0.68f, 0.30f, -1.05f),
            Triple(0.68f, 0.30f, 0.85f), Triple(-0.68f, 0.30f, 0.85f),
            InteriorDark,
        )
        // Rear passenger bench
        addLocalQuad(
            Triple(-0.60f, 0.56f, -0.92f), Triple(0.60f, 0.56f, -0.92f),
            Triple(0.60f, 0.56f, -0.38f), Triple(-0.60f, 0.56f, -0.38f),
            SeatDark,
        )
        addLocalQuad(
            Triple(-0.60f, 0.56f, -0.92f), Triple(0.60f, 0.56f, -0.92f),
            Triple(0.60f, 1.08f, -0.96f), Triple(-0.60f, 1.08f, -0.96f),
            SeatDark,
        )
        // Driver seat & column inside
        addLocalQuad(
            Triple(-0.24f, 0.56f, 0.12f), Triple(0.24f, 0.56f, 0.12f),
            Triple(0.24f, 0.56f, 0.48f), Triple(-0.24f, 0.56f, 0.48f),
            InteriorDark,
        )
        // 3D Driver Character ("সিএনজি ওয়ালা মামা") wearing the equipped outfit!
        val outfit = CustomizationCatalog.outfitById(equippedOutfitId)
        val driverLeanX = (-rollRad * 0.45f).coerceIn(-0.14f, 0.14f)
        // Lungi / lower body lap
        addLocalQuad(
            Triple(-0.24f, 0.56f, 0.16f), Triple(0.24f, 0.56f, 0.16f),
            Triple(0.22f, 0.80f, 0.50f), Triple(-0.22f, 0.80f, 0.50f),
            if (outfit.id == "default_lungi") outfit.secondaryColor else Color(0xFF1F2725),
            Color(0xFF111615), 1.0f, depthBias = -0.02f,
        )
        // Driver torso (leaning slightly into turns)
        val torsoZFront = 0.44f
        val torsoZBack = 0.24f
        addLocalQuad(
            Triple(-0.25f + driverLeanX, 0.78f, torsoZBack), Triple(0.25f + driverLeanX, 0.78f, torsoZBack),
            Triple(0.26f + driverLeanX, 1.24f, torsoZBack + 0.02f), Triple(-0.26f + driverLeanX, 1.24f, torsoZBack + 0.02f),
            outfit.shirtColor, Color(0xFF1A1E1D), 1.1f, depthBias = -0.03f,
        )
        addLocalQuad(
            Triple(-0.25f + driverLeanX, 0.78f, torsoZFront), Triple(0.25f + driverLeanX, 0.78f, torsoZFront),
            Triple(0.26f + driverLeanX, 1.24f, torsoZFront), Triple(-0.26f + driverLeanX, 1.24f, torsoZFront),
            outfit.shirtColor, Color(0xFF1A1E1D), 1.1f, depthBias = -0.03f,
        )
        // Outfit chest/collar accent (gold embroidery / yellow zipper / jersey stripe)
        if (outfit.id != "default_lungi") {
            addLine(
                Triple(driverLeanX, 0.86f, torsoZFront + 0.02f),
                Triple(driverLeanX, 1.22f, torsoZFront + 0.02f),
                outfit.secondaryColor,
                0.045f,
                depthBias = -0.05f,
            )
            addLine(
                Triple(-0.24f + driverLeanX, 1.20f, torsoZFront + 0.02f),
                Triple(0.24f + driverLeanX, 1.20f, torsoZFront + 0.02f),
                outfit.secondaryColor,
                0.038f,
                depthBias = -0.05f,
            )
        }
        // Arms leaning out toward steering handlebars (visible in side showcase!)
        addLine(
            Triple(-0.24f + driverLeanX, 1.16f, 0.36f),
            Triple(-0.32f, 0.98f, 0.72f),
            outfit.shirtColor, 0.085f, depthBias = -0.03f,
        )
        addLine(
            Triple(0.24f + driverLeanX, 1.16f, 0.36f),
            Triple(0.32f, 0.98f, 0.72f),
            outfit.shirtColor, 0.085f, depthBias = -0.03f,
        )
        // Hands
        proj(-0.32f, 0.98f, 0.72f)?.let { hp ->
            cmds.add(CircleCmd(hp.depth - 0.04f, hp.toOffset(), (cam.scaleAtDepth(hp.depth) * 0.055f).coerceAtLeast(1.8f), DriverSkin))
        }
        proj(0.32f, 0.98f, 0.72f)?.let { hp ->
            cmds.add(CircleCmd(hp.depth - 0.04f, hp.toOffset(), (cam.scaleAtDepth(hp.depth) * 0.055f).coerceAtLeast(1.8f), DriverSkin))
        }
        // Driver Head (visible through windshield in front 3/4 AND through rear peek window while driving!)
        proj(driverLeanX, 1.41f, 0.35f)?.let { headPt ->
            val hr = (cam.scaleAtDepth(headPt.depth) * 0.145f).coerceAtLeast(3.0f)
            cmds.add(CircleCmd(headPt.depth - 0.05f, headPt.toOffset(), hr, DriverSkin, Color(0xFF8E5C3A), 1.0f))
            // Hair cap on top
            cmds.add(CircleCmd(headPt.depth - 0.06f, Offset(headPt.x, headPt.y - hr * 0.36f), hr * 0.85f, DriverHair))
            // White prayer cap (টুপি) for লাল পাঞ্জাবি ও টুপি!
            if (outfit.hasWhiteCap) {
                cmds.add(
                    CircleCmd(
                        headPt.depth - 0.08f,
                        Offset(headPt.x, headPt.y - hr * 0.58f),
                        hr * 0.88f,
                        Color(0xFFFBFBF7),
                        Color(0xFFD0D5CF),
                        1.4f,
                    ),
                )
            }
            // Cool dark aviator sunglasses for সানগ্লাস ও জ্যাকেট!
            if (outfit.hasSunglasses && cosY < 0.35f) {
                cmds.add(
                    LineCmd(
                        headPt.depth - 0.09f,
                        Offset(headPt.x - hr * 0.62f, headPt.y - hr * 0.05f),
                        Offset(headPt.x + hr * 0.62f, headPt.y - hr * 0.05f),
                        Color(0xFF0E1216),
                        (hr * 0.42f).coerceAtLeast(2.2f),
                    ),
                )
                cmds.add(
                    LineCmd(
                        headPt.depth - 0.10f,
                        Offset(headPt.x - hr * 0.62f, headPt.y - hr * 0.12f),
                        Offset(headPt.x + hr * 0.62f, headPt.y - hr * 0.12f),
                        outfit.secondaryColor,
                        1.3f,
                    ),
                )
            }
        }
        // Back wall interior
        addLocalQuad(
            Triple(-0.68f, 0.30f, -1.04f), Triple(0.68f, 0.30f, -1.04f),
            Triple(0.68f, 1.62f, -0.96f), Triple(-0.68f, 1.62f, -0.96f),
            InteriorDark,
        )

        // 3. Lower green rear & side body panels (matches #18C94F vibrant CNG green)
        // Rear lower panel (visible right in front of chase camera!)
        addLocalQuad(
            Triple(-0.74f, 0.30f, -1.10f), Triple(0.74f, 0.30f, -1.10f),
            Triple(0.74f, 0.96f, -1.10f), Triple(-0.74f, 0.96f, -1.10f),
            BodyGreen, BodyEmeraldTrim, 1.6f,
        )
        // Rear bumper strip
        addLocalQuad(
            Triple(-0.76f, 0.28f, -1.14f), Triple(0.76f, 0.28f, -1.14f),
            Triple(0.76f, 0.39f, -1.14f), Triple(-0.76f, 0.39f, -1.14f),
            BodyEmeraldTrim, Color(0xFF003D2C), 1.2f,
        )
        // Left rear side green panel + wheel fender arch
        addLocalQuad(
            Triple(-0.74f, 0.30f, -1.10f), Triple(-0.74f, 0.30f, -0.18f),
            Triple(-0.74f, 0.96f, -0.18f), Triple(-0.74f, 0.96f, -1.10f),
            BodyGreenSide, BodyEmeraldTrim, 1.2f,
        )
        // Right rear side green panel
        addLocalQuad(
            Triple(0.74f, 0.30f, -1.10f), Triple(0.74f, 0.30f, -0.18f),
            Triple(0.74f, 0.96f, -0.18f), Triple(0.74f, 0.96f, -1.10f),
            BodyGreenSide, BodyEmeraldTrim, 1.2f,
        )
        // Curved rear fender accents
        addLocalQuad(
            Triple(-0.80f, 0.36f, -1.04f), Triple(-0.80f, 0.36f, -0.52f),
            Triple(-0.78f, 0.68f, -0.58f), Triple(-0.78f, 0.68f, -0.98f),
            BodyGreenBright, BodyEmeraldTrim, 1.0f,
        )
        addLocalQuad(
            Triple(0.80f, 0.36f, -1.04f), Triple(0.80f, 0.36f, -0.52f),
            Triple(0.78f, 0.68f, -0.58f), Triple(0.78f, 0.68f, -0.98f),
            BodyGreenBright, BodyEmeraldTrim, 1.0f,
        )

        // 4. Front side green panels (carrying the white "CNG" label & shapla decal)
        addLocalQuad(
            Triple(-0.70f, 0.32f, 0.44f), Triple(-0.62f, 0.32f, 1.05f),
            Triple(-0.60f, 1.18f, 0.96f), Triple(-0.68f, 1.18f, 0.44f),
            BodyGreen, BodyEmeraldTrim, 1.2f,
        )
        addLocalQuad(
            Triple(0.70f, 0.32f, 0.44f), Triple(0.62f, 0.32f, 1.05f),
            Triple(0.60f, 1.18f, 0.96f), Triple(0.68f, 1.18f, 0.44f),
            BodyGreen, BodyEmeraldTrim, 1.2f,
        )
        // Front green cowling face wrapping windshield base
        addLocalQuad(
            Triple(-0.64f, 0.78f, 1.06f), Triple(0.64f, 0.78f, 1.06f),
            Triple(0.60f, 1.22f, 0.96f), Triple(-0.60f, 1.22f, 0.96f),
            BodyGreenBright, BodyEmeraldTrim, 1.2f,
        )
        // Dark navy-slate front apron/headlight mask (#1E2B4D from 2nd image!)
        addLocalQuad(
            Triple(-0.56f, 0.62f, 1.13f), Triple(0.56f, 0.62f, 1.13f),
            Triple(0.58f, 0.92f, 1.11f), Triple(-0.58f, 0.92f, 1.11f),
            FrontNavyApron, FrontNavyDark, 1.2f,
        )
        addLocalQuad(
            Triple(-0.34f, 0.36f, 1.15f), Triple(0.34f, 0.36f, 1.15f),
            Triple(0.46f, 0.66f, 1.13f), Triple(-0.46f, 0.66f, 1.13f),
            FrontNavyApron, FrontNavyDark, 1.0f,
        )
        // 3 silver horizontal grille slits on lower navy apron
        for (i in 0..2) {
            val gy = 0.56f + i * 0.055f
            addLine(Triple(-0.11f, gy, 1.155f), Triple(0.11f, gy, 1.155f), Color(0xFF9EA8BC), 0.016f, depthBias = -0.05f)
        }
        // Horizontal black trim bar + center bracket above headlights
        addLine(Triple(-0.56f, 1.01f, 1.045f), Triple(0.56f, 1.01f, 1.045f), Color(0xFF1A2020), 0.025f, depthBias = -0.04f)
        addLocalQuad(
            Triple(-0.12f, 0.97f, 1.055f), Triple(0.12f, 0.97f, 1.055f),
            Triple(0.12f, 1.06f, 1.055f), Triple(-0.12f, 1.06f, 1.055f),
            Color(0xFF181C1B), depthBias = -0.05f,
        )
        // Red & yellow rectangular reflector badge below right side of windshield
        addLocalQuad(
            Triple(-0.42f, 1.08f, 1.015f), Triple(-0.26f, 1.08f, 1.015f),
            Triple(-0.26f, 1.16f, 1.005f), Triple(-0.42f, 1.16f, 1.005f),
            BadgeYellow, depthBias = -0.05f,
        )
        addLocalQuad(
            Triple(-0.26f, 1.08f, 1.015f), Triple(-0.10f, 1.08f, 1.015f),
            Triple(-0.10f, 1.16f, 1.005f), Triple(-0.26f, 1.16f, 1.005f),
            BadgeRed, depthBias = -0.05f,
        )

        // Front curved green mudguard + floral Bengali rickshaw art
        addLocalQuad(
            Triple(-0.22f, 0.44f, 0.92f), Triple(0.22f, 0.44f, 0.92f),
            Triple(0.22f, 0.56f, 1.24f), Triple(-0.22f, 0.56f, 1.24f),
            BodyGreenBright, BodyEmeraldTrim, 1.0f,
        )
        addLocalQuad(
            Triple(-0.22f, 0.56f, 1.24f), Triple(0.22f, 0.56f, 1.24f),
            Triple(0.18f, 0.42f, 1.40f), Triple(-0.18f, 0.42f, 1.40f),
            BodyGreen, BodyEmeraldTrim, 1.0f,
        )
        // Small painted rickshaw-art red blossoms & leaves on mudguard
        proj(-0.11f, 0.53f, 1.25f)?.let { pt ->
            val r = (cam.scaleAtDepth(pt.depth) * 0.045f).coerceAtLeast(1.5f)
            cmds.add(CircleCmd(pt.depth - 0.04f, pt.toOffset(), r * 1.3f, FlowerLeafDark))
            cmds.add(CircleCmd(pt.depth - 0.05f, pt.toOffset(), r, BadgeRed, BadgeYellow, 0.8f))
        }
        proj(0.09f, 0.52f, 1.28f)?.let { pt ->
            val r = (cam.scaleAtDepth(pt.depth) * 0.042f).coerceAtLeast(1.5f)
            cmds.add(CircleCmd(pt.depth - 0.04f, pt.toOffset(), r * 1.25f, FlowerLeafDark))
            cmds.add(CircleCmd(pt.depth - 0.05f, pt.toOffset(), r, BadgeRed, HubSilver, 0.7f))
        }

        // Protruding round headlights (maroon/plum rim + white lens + red center!)
        listOf(-0.39f, 0.39f).forEach { hx ->
            proj(hx, 0.79f, 1.15f)?.let { pt ->
                val r = (cam.scaleAtDepth(pt.depth) * 0.145f).coerceAtLeast(2.5f)
                cmds.add(CircleCmd(pt.depth - 0.06f, pt.toOffset(), r, HeadlightRim, Color(0xFF231122), 1.4f))
                cmds.add(CircleCmd(pt.depth - 0.08f, pt.toOffset(), r * 0.74f, HeadlightWhite))
                cmds.add(CircleCmd(pt.depth - 0.09f, pt.toOffset(), r * 0.36f, HeadlightRed))
            }
        }

        // White "CNG" decal & stylized Shapla lotus on front-left & front-right lower panels
        listOf(-0.68f, 0.68f).forEach { sx ->
            proj(sx, 0.67f, 0.76f)?.let { pt ->
                val frontLeftFacing = (sx < 0 && sinY > 0.05f) || (sx > 0 && sinY < -0.05f)
                if (frontLeftFacing || cosY < -0.35f) {
                    val txtSize = (cam.scaleAtDepth(pt.depth) * 0.22f).coerceIn(6f, 44f)
                    cmds.add(
                        TextCmd(
                            depth = pt.depth - 0.08f,
                            text = "CNG",
                            center = pt.toOffset(),
                            textSizePx = txtSize,
                            color = AndroidColor.WHITE,
                            rotationDeg = -rollRad * 57.3f,
                        ),
                    )
                    // Shapla lotus emblem below CNG
                    proj(sx, 0.45f, 0.78f)?.let { em ->
                        val er = (cam.scaleAtDepth(em.depth) * 0.085f).coerceAtLeast(2f)
                        cmds.add(CircleCmd(em.depth - 0.06f, Offset(em.x - er * 0.55f, em.y + er * 0.15f), er * 0.65f, DecalBlue))
                        cmds.add(CircleCmd(em.depth - 0.06f, Offset(em.x + er * 0.55f, em.y + er * 0.15f), er * 0.65f, DecalBlue))
                        cmds.add(CircleCmd(em.depth - 0.08f, em.toOffset(), er * 0.72f, HeadlightWhite))
                        cmds.add(CircleCmd(em.depth - 0.09f, em.toOffset(), er * 0.46f, BadgeRed))
                    }
                }
            }
        }

        // 5. Green wire-mesh safety cage doors (iconic Bangladesh CNG feature!)
        listOf(-0.74f, 0.74f).forEach { sx ->
            // Door frame lower green solid section
            addLocalQuad(
                Triple(sx, 0.34f, -0.18f), Triple(sx, 0.34f, 0.32f),
                Triple(sx, 0.88f, 0.32f), Triple(sx, 0.88f, -0.18f),
                BodyGreenBright, BodyEmeraldTrim, 1.3f,
            )
            // Outer mesh door frame posts
            addLine(Triple(sx, 0.88f, -0.18f), Triple(sx, 1.54f, -0.18f), WireMeshGreen, 0.036f)
            addLine(Triple(sx, 0.88f, 0.32f), Triple(sx, 1.54f, 0.32f), WireMeshGreen, 0.036f)
            addLine(Triple(sx, 1.54f, -0.18f), Triple(sx, 1.54f, 0.32f), WireMeshGreen, 0.036f)
            // Diagonal lattice wire grid
            val steps = 4
            for (i in 0..steps) {
                val z = -0.18f + (i.toFloat() / steps) * 0.50f
                addLine(Triple(sx, 0.88f, z), Triple(sx, 1.54f, z), WireMeshGreen, 0.015f)
            }
            for (j in 0..4) {
                val y = 0.88f + (j.toFloat() / 4) * 0.66f
                addLine(Triple(sx, y, -0.18f), Triple(sx, y, 0.32f), WireMeshGreen, 0.015f)
            }
        }

        // 6. Windshield frame & sky-blue tinted glass (#6CCFF6) + animated wiper
        addLocalQuad(
            Triple(-0.62f, 1.18f, 0.96f), Triple(0.62f, 1.18f, 0.96f),
            Triple(0.56f, 1.78f, 0.72f), Triple(-0.56f, 1.78f, 0.72f),
            BodyGreen, BodyEmeraldTrim, 1.4f,
        )
        addLocalQuad(
            Triple(-0.52f, 1.24f, 0.965f), Triple(0.52f, 1.24f, 0.965f),
            Triple(0.47f, 1.71f, 0.76f), Triple(-0.47f, 1.71f, 0.76f),
            WindshieldBlue, Color(0xFF1A2020), 1.3f,
            depthBias = -0.05f,
        )
        // Diagonal glossy sheen on windshield
        addLocalQuad(
            Triple(-0.34f, 1.25f, 0.97f), Triple(-0.14f, 1.25f, 0.97f),
            Triple(0.16f, 1.70f, 0.765f), Triple(-0.04f, 1.70f, 0.765f),
            WindshieldGlare, depthBias = -0.07f,
        )
        // Animated black windshield wiper
        val wiperSwing = sin(timeSec * 2.2f) * 0.32f
        addLine(
            Triple(0f, 1.25f, 0.975f),
            Triple(wiperSwing, 1.49f, 0.875f),
            Color(0xFF151817),
            0.024f,
            depthBias = -0.09f,
        )

        // 7. Lilac-grey round side mirrors (#8B80A6)
        listOf(-0.84f, 0.84f).forEach { mx ->
            addLine(Triple(if (mx < 0) -0.58f else 0.58f, 1.56f, 0.76f), Triple(mx, 1.58f, 0.82f), MirrorRim, 0.022f)
            proj(mx, 1.58f, 0.82f)?.let { pt ->
                val mr = (cam.scaleAtDepth(pt.depth) * 0.11f).coerceAtLeast(2.4f)
                cmds.add(CircleCmd(pt.depth - 0.08f, pt.toOffset(), mr, MirrorLilac, MirrorRim, 1.8f))
            }
        }

        // 8. Curved dark charcoal-grey soft canvas roof/hood (#475350 / #56635F / #333D3A)
        // Front top ridge -> mid peak -> curved rear canopy -> back canvas wall
        addLocalQuad(
            Triple(-0.56f, 1.78f, 0.72f), Triple(0.56f, 1.78f, 0.72f),
            Triple(0.68f, 1.86f, 0.36f), Triple(-0.68f, 1.86f, 0.36f),
            BodyGreenBright, BodyEmeraldTrim, 1.1f,
        )
        addLocalQuad(
            Triple(-0.68f, 1.86f, 0.36f), Triple(0.68f, 1.86f, 0.36f),
            Triple(0.72f, 1.80f, -0.52f), Triple(-0.72f, 1.80f, -0.52f),
            CanvasHoodTop, CanvasHoodDark, 1.3f,
        )
        addLocalQuad(
            Triple(-0.72f, 1.80f, -0.52f), Triple(0.72f, 1.80f, -0.52f),
            Triple(0.74f, 1.54f, -0.96f), Triple(-0.74f, 1.54f, -0.96f),
            CanvasHood, CanvasHoodDark, 1.3f,
        )
        // Rear curved upper canvas panel (primary surface facing chase camera!)
        addLocalQuad(
            Triple(-0.74f, 1.54f, -0.96f), Triple(0.74f, 1.54f, -0.96f),
            Triple(0.74f, 0.96f, -1.10f), Triple(-0.74f, 0.96f, -1.10f),
            CanvasHood, CanvasHoodDark, 1.5f,
        )
        // Small transparent/blue rear peek window on canvas back
        addLocalQuad(
            Triple(-0.34f, 1.18f, -1.06f), Triple(0.34f, 1.18f, -1.06f),
            Triple(0.30f, 1.44f, -0.995f), Triple(-0.30f, 1.44f, -0.995f),
            Color(0xFF4F92B2), CanvasHoodDark, 1.4f, depthBias = -0.05f,
        )
        // Left & right canvas side skirts curving over passenger cabin
        addLocalQuad(
            Triple(-0.72f, 1.80f, -0.52f), Triple(-0.68f, 1.86f, 0.36f),
            Triple(-0.68f, 1.54f, 0.36f), Triple(-0.74f, 0.96f, -1.10f),
            CanvasHoodDark, CanvasHoodDark, 0.8f,
        )
        addLocalQuad(
            Triple(-0.74f, 1.54f, -0.96f), Triple(-0.72f, 1.80f, -0.52f),
            Triple(-0.74f, 0.96f, -0.18f), Triple(-0.74f, 0.96f, -1.10f),
            CanvasHood, CanvasHoodDark, 1.0f,
        )
        addLocalQuad(
            Triple(0.72f, 1.80f, -0.52f), Triple(0.68f, 1.86f, 0.36f),
            Triple(0.68f, 1.54f, 0.36f), Triple(0.74f, 0.96f, -1.10f),
            CanvasHoodDark, CanvasHoodDark, 0.8f,
        )
        addLocalQuad(
            Triple(0.74f, 1.54f, -0.96f), Triple(0.72f, 1.80f, -0.52f),
            Triple(0.74f, 0.96f, -0.18f), Triple(0.74f, 0.96f, -1.10f),
            CanvasHood, CanvasHoodDark, 1.0f,
        )
        // Roof seam ribs
        addLine(Triple(-0.69f, 1.84f, -0.06f), Triple(0.69f, 1.84f, -0.06f), CanvasHoodDark, 0.024f, depthBias = -0.03f)
        addLine(Triple(-0.71f, 1.79f, -0.52f), Triple(0.71f, 1.79f, -0.52f), CanvasHoodDark, 0.024f, depthBias = -0.03f)

        // 9. Rear details seen from chase camera: Dual brake/tail lights, yellow plate & "CNG" label
        val tailColor = if (isBraking) TailLightOn else TailLightOff
        listOf(-0.56f, 0.56f).forEach { tx ->
            if (isBraking) {
                proj(tx, 0.62f, -1.12f)?.let { pt ->
                    val gr = (cam.scaleAtDepth(pt.depth) * 0.24f).coerceAtLeast(4f)
                    cmds.add(CircleCmd(pt.depth - 0.06f, pt.toOffset(), gr, Color(0x66FF2D32)))
                }
            }
            addLocalQuad(
                Triple(tx - 0.10f, 0.55f, -1.115f), Triple(tx + 0.10f, 0.55f, -1.115f),
                Triple(tx + 0.10f, 0.69f, -1.115f), Triple(tx - 0.10f, 0.69f, -1.115f),
                tailColor, Color(0xFF3C0C0E), 1.2f, depthBias = -0.05f,
            )
            // Small amber turn signal inset beside tail light
            val amberX = if (tx < 0) tx + 0.15f else tx - 0.15f
            addLocalQuad(
                Triple(amberX - 0.04f, 0.57f, -1.115f), Triple(amberX + 0.04f, 0.57f, -1.115f),
                Triple(amberX + 0.04f, 0.67f, -1.115f), Triple(amberX - 0.04f, 0.67f, -1.115f),
                BadgeYellow, Color(0xFF423500), 1.0f, depthBias = -0.05f,
            )
        }
        // Dynamic Custom CNG Sticker on front green header/roof lip (visible in 3/4 Start & Garage view!)
        if (stickerBitmap != null && cosY < 0.25f) {
            val ftl = proj(-0.50f, 1.88f, 0.72f)
            val ftr = proj(0.50f, 1.88f, 0.72f)
            val fbr = proj(0.52f, 1.72f, 0.75f)
            val fbl = proj(-0.52f, 1.72f, 0.75f)
            if (ftl != null && ftr != null && fbr != null && fbl != null) {
                cmds.add(BitmapQuadCmd(ftl.depth - 0.12f, stickerBitmap, ftl.toOffset(), ftr.toOffset(), fbr.toOffset(), fbl.toOffset()))
            }
        }

        // Rear number plate & Dynamic Custom CNG Sticker (crystal clear while driving!)
        if (cosY > -0.25f) {
            addLocalQuad(
                Triple(-0.24f, 0.42f, -1.12f), Triple(0.24f, 0.42f, -1.12f),
                Triple(0.24f, 0.56f, -1.12f), Triple(-0.24f, 0.56f, -1.12f),
                Color(0xFF14724E), Color(0xFFF4B400), 1.8f, depthBias = -0.05f,
            )
            proj(0f, 0.49f, -1.13f)?.let { pt ->
                val sz = (cam.scaleAtDepth(pt.depth) * 0.098f).coerceIn(6f, 22f)
                cmds.add(TextCmd(pt.depth - 0.08f, "নোয়াখালী", pt.toOffset(), sz, AndroidColor.rgb(255, 212, 64)))
            }
            if (stickerBitmap != null) {
                val rtl = proj(-0.56f, 0.89f, -1.125f)
                val rtr = proj(0.56f, 0.89f, -1.125f)
                val rbr = proj(0.56f, 0.62f, -1.125f)
                val rbl = proj(-0.56f, 0.62f, -1.125f)
                if (rtl != null && rtr != null && rbr != null && rbl != null) {
                    cmds.add(BitmapQuadCmd(rtl.depth - 0.08f, stickerBitmap, rtl.toOffset(), rtr.toOffset(), rbr.toOffset(), rbl.toOffset()))
                }
            } else {
                proj(0f, 0.78f, -1.12f)?.let { pt ->
                    val sz = (cam.scaleAtDepth(pt.depth) * 0.18f).coerceIn(7f, 36f)
                    cmds.add(TextCmd(pt.depth - 0.08f, "আঁই কিচ্ছি", pt.toOffset(), sz, AndroidColor.WHITE))
                }
            }
            // Golden decorative racing stripe on rear body panel
            addLine(Triple(-0.68f, 0.93f, -1.11f), Triple(0.68f, 0.93f, -1.11f), Color(0xFFF4B400), 0.025f, depthBias = -0.04f)
        }

        // 10. Visual horn soundwave pulse rings ahead when pressing Horn button
        if (isHonking || hornWaveProgress > 0f) {
            val wave = if (hornWaveProgress > 0f) hornWaveProgress else ((timeSec * 3.5f) % 1f)
            val hp = proj(0f, 0.85f, 1.35f + wave * 2.2f)
            if (hp != null) {
                val r = (cam.scaleAtDepth(hp.depth) * (0.45f + wave * 1.4f)).coerceAtLeast(8f)
                val alpha = (1f - wave).coerceIn(0f, 1f) * 0.85f
                cmds.add(
                    CircleCmd(
                        depth = hp.depth - 0.25f,
                        center = hp.toOffset(),
                        radius = r,
                        fillColor = Color.Transparent,
                        strokeColor = Color(0xFFF4B400).copy(alpha = alpha),
                        strokeWidth = 5f,
                    ),
                )
            }
        }
    }
}
