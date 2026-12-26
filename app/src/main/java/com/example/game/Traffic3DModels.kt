package com.example.game

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import kotlin.math.sin

/**
 * Low-poly 3D traffic vehicles ("একুশে পরিবহন" bus, Bangladeshi cargo truck, private sedan),
 * road hazards (potholes & speed breakers), and the left-lane green/yellow "CNG পাম্প" canopy.
 */
object Traffic3DModels {

    private val ShadowColor = Color(0x55000000)
    private val TireColor = Color(0xFF151918)
    private val GlassDark = Color(0xFF1F3646)
    private val GlassHighlight = Color(0xFF5588A8)
    private val TailRed = Color(0xFFFF2B33)
    private val TurnAmber = Color(0xFFF4B400)
    private val ChromeLight = Color(0xFFDDE3E1)

    // Ekushe Paribahan bus palette
    private val BusRed = Color(0xFFD62027)
    private val BusRedDark = Color(0xFF9E141A)
    private val BusCream = Color(0xFFF6F4EA)
    private val BusGreenStripe = Color(0xFF006A4E)

    // Truck palettes
    private val TruckBeds = listOf(
        Color(0xFF107A8B) to Color(0xFFF4B400),
        Color(0xFFD96B1C) to Color(0xFF0F8B67),
        Color(0xFF9E2B3E) to Color(0xFFFFCF40),
    )

    // Private car palettes
    private val CarBodies = listOf(
        Color(0xFFD8DEE2) to Color(0xFF9AA6AE),
        Color(0xFF234A7C) to Color(0xFF163154),
        Color(0xFFB5262E) to Color(0xFF7D191F),
    )

    // CNG Pump colors
    private val PumpGreen = Color(0xFF006A4E)
    private val PumpGreenBright = Color(0xFF18C94F)
    private val PumpGold = Color(0xFFF4B400)
    private val PumpPadGlow = Color(0x6618C94F)

    fun emitVehicle(
        cmds: MutableList<DrawCmd3D>,
        cam: Camera3D,
        v: TrafficVehicle,
        ekusheBanner: Bitmap,
    ) {
        val x = RoadConfig.laneCenterX(v.lane)
        val z = v.z
        val zRear = z - v.kind.halfLength
        val zFront = z + v.kind.halfLength
        val hw = v.kind.halfWidth
        val h = v.kind.height

        // Contact shadow
        cam.project(x, 0.02f, z)?.let { sc ->
            val s = cam.scaleAtDepth(sc.depth)
            cmds.add(OvalCmd(sc.depth + 0.5f, sc.toOffset(), s * (hw * 1.18f), s * 0.34f, ShadowColor))
        }

        when (v.kind) {
            TrafficKind.EKUSHE_BUS -> emitEkusheBus(cmds, cam, x, zRear, zFront, hw, h, ekusheBanner)
            TrafficKind.TRUCK -> emitTruck(cmds, cam, x, zRear, zFront, hw, h, v.colorVariant)
            TrafficKind.PRIVATE_CAR -> emitCar(cmds, cam, x, zRear, zFront, hw, h, v.colorVariant)
        }
    }

    private fun emitBoxQuad(
        cmds: MutableList<DrawCmd3D>,
        cam: Camera3D,
        p1: Vec3, p2: Vec3, p3: Vec3, p4: Vec3,
        fill: Color,
        stroke: Color? = null,
        strokeW: Float = 1.2f,
        depthBias: Float = 0f,
    ) {
        val a = cam.project(p1) ?: return
        val b = cam.project(p2) ?: return
        val c = cam.project(p3) ?: return
        val d = cam.project(p4) ?: return
        val avgD = (a.depth + b.depth + c.depth + d.depth) * 0.25f + depthBias
        cmds.add(PolyCmd(avgD, listOf(a.toOffset(), b.toOffset(), c.toOffset(), d.toOffset()), fill, stroke, strokeW))
    }

    private fun emitWheelRow(
        cmds: MutableList<DrawCmd3D>,
        cam: Camera3D,
        x: Float,
        hw: Float,
        zRear: Float,
        zFront: Float,
        radius: Float,
    ) {
        val wheelW = 0.24f
        listOf(zRear + 0.7f, zFront - 0.7f).forEach { wz ->
            listOf(-hw + 0.14f, hw - 0.14f).forEach { wx ->
                val a = cam.project(x + wx, 0f, wz) ?: return@forEach
                val b = cam.project(x + wx, radius * 2f, wz) ?: return@forEach
                val w = (cam.scaleAtDepth(a.depth) * wheelW).coerceIn(2f, 22f)
                cmds.add(LineCmd(a.depth + 0.08f, a.toOffset(), b.toOffset(), TireColor, w))
            }
        }
    }

    private fun emitEkusheBus(
        cmds: MutableList<DrawCmd3D>,
        cam: Camera3D,
        x: Float,
        zRear: Float,
        zFront: Float,
        hw: Float,
        h: Float,
        banner: Bitmap,
    ) {
        emitWheelRow(cmds, cam, x, hw, zRear, zFront, 0.36f)

        // Side walls (visible when player is in adjacent lane)
        val camSide = if (cam.posX < x) -1 else 1
        val sx = x + camSide * hw
        emitBoxQuad(
            cmds, cam,
            Vec3(sx, 0.38f, zRear), Vec3(sx, 0.38f, zFront),
            Vec3(sx, h, zFront), Vec3(sx, h, zRear),
            BusRedDark, BusCream, 1.4f, depthBias = 0.04f,
        )
        // Side window band
        emitBoxQuad(
            cmds, cam,
            Vec3(sx, 1.55f, zRear + 0.35f), Vec3(sx, 1.55f, zFront - 0.35f),
            Vec3(sx, 2.38f, zFront - 0.35f), Vec3(sx, 2.38f, zRear + 0.35f),
            GlassDark, ChromeLight, 1.0f, depthBias = 0.02f,
        )
        // Green side accent stripe
        emitBoxQuad(
            cmds, cam,
            Vec3(sx, 1.05f, zRear), Vec3(sx, 1.05f, zFront),
            Vec3(sx, 1.32f, zFront), Vec3(sx, 1.32f, zRear),
            BusGreenStripe, depthBias = 0.01f,
        )

        // Roof
        emitBoxQuad(
            cmds, cam,
            Vec3(x - hw, h, zRear), Vec3(x + hw, h, zRear),
            Vec3(x + hw, h, zFront), Vec3(x - hw, h, zFront),
            BusCream, BusRedDark, 1.2f, depthBias = 0.02f,
        )

        // Rear lower red body + cream mid band + green trim
        emitBoxQuad(
            cmds, cam,
            Vec3(x - hw, 0.38f, zRear), Vec3(x + hw, 0.38f, zRear),
            Vec3(x + hw, 1.50f, zRear), Vec3(x - hw, 1.50f, zRear),
            BusRed, BusRedDark, 1.4f,
        )
        emitBoxQuad(
            cmds, cam,
            Vec3(x - hw, 1.08f, zRear - 0.01f), Vec3(x + hw, 1.08f, zRear - 0.01f),
            Vec3(x + hw, 1.30f, zRear - 0.01f), Vec3(x - hw, 1.30f, zRear - 0.01f),
            BusGreenStripe, depthBias = -0.02f,
        )
        emitBoxQuad(
            cmds, cam,
            Vec3(x - hw, 1.50f, zRear), Vec3(x + hw, 1.50f, zRear),
            Vec3(x + hw, h, zRear), Vec3(x - hw, h, zRear),
            BusCream, BusRedDark, 1.4f,
        )
        // Rear tinted windshield
        emitBoxQuad(
            cmds, cam,
            Vec3(x - hw + 0.16f, 1.58f, zRear - 0.02f), Vec3(x + hw - 0.16f, 1.58f, zRear - 0.02f),
            Vec3(x + hw - 0.18f, 2.34f, zRear - 0.02f), Vec3(x - hw + 0.18f, 2.34f, zRear - 0.02f),
            GlassDark, ChromeLight, 1.2f, depthBias = -0.04f,
        )
        // Crisp "একুশে পরিবহন" top banner texture
        val tl = cam.project(x - hw + 0.06f, h - 0.04f, zRear - 0.03f)
        val tr = cam.project(x + hw - 0.06f, h - 0.04f, zRear - 0.03f)
        val br = cam.project(x + hw - 0.06f, 2.38f, zRear - 0.03f)
        val bl = cam.project(x - hw + 0.06f, 2.38f, zRear - 0.03f)
        if (tl != null && tr != null && br != null && bl != null) {
            cmds.add(BitmapQuadCmd(tl.depth - 0.06f, banner, tl.toOffset(), tr.toOffset(), br.toOffset(), bl.toOffset()))
        }

        // Rear bumper & dual brake lights
        emitBoxQuad(
            cmds, cam,
            Vec3(x - hw - 0.03f, 0.34f, zRear - 0.03f), Vec3(x + hw + 0.03f, 0.34f, zRear - 0.03f),
            Vec3(x + hw + 0.03f, 0.56f, zRear - 0.03f), Vec3(x - hw - 0.03f, 0.56f, zRear - 0.03f),
            Color(0xFF282D2B), BusGoldTrim, 1.2f, depthBias = -0.04f,
        )
        listOf(-hw + 0.24f, hw - 0.24f).forEach { lx ->
            emitBoxQuad(
                cmds, cam,
                Vec3(x + lx - 0.14f, 0.68f, zRear - 0.03f), Vec3(x + lx + 0.14f, 0.68f, zRear - 0.03f),
                Vec3(x + lx + 0.14f, 0.90f, zRear - 0.03f), Vec3(x + lx - 0.14f, 0.90f, zRear - 0.03f),
                TailRed, Color(0xFF55080A), 1.0f, depthBias = -0.05f,
            )
        }
        // Rear golden accent diamond plate
        emitBoxQuad(
            cmds, cam,
            Vec3(x - 0.28f, 0.66f, zRear - 0.03f), Vec3(x + 0.28f, 0.66f, zRear - 0.03f),
            Vec3(x + 0.28f, 0.92f, zRear - 0.03f), Vec3(x - 0.28f, 0.92f, zRear - 0.03f),
            TurnAmber, BusRedDark, 1.0f, depthBias = -0.05f,
        )
    }

    private val BusGoldTrim = Color(0xFFF4B400)

    private fun emitTruck(
        cmds: MutableList<DrawCmd3D>,
        cam: Camera3D,
        x: Float,
        zRear: Float,
        zFront: Float,
        hw: Float,
        h: Float,
        variant: Int,
    ) {
        val (bedColor, trimColor) = TruckBeds[variant.mod(TruckBeds.size)]
        emitWheelRow(cmds, cam, x, hw, zRear, zFront, 0.34f)

        val camSide = if (cam.posX < x) -1 else 1
        val sx = x + camSide * hw
        // Side wooden cargo rails
        emitBoxQuad(
            cmds, cam,
            Vec3(sx, 0.45f, zRear), Vec3(sx, 0.45f, zFront - 0.8f),
            Vec3(sx, h * 0.88f, zFront - 0.8f), Vec3(sx, h * 0.88f, zRear),
            bedColor, trimColor, 1.5f, depthBias = 0.04f,
        )
        // Cargo tarp top
        emitBoxQuad(
            cmds, cam,
            Vec3(x - hw, h * 0.88f, zRear), Vec3(x + hw, h * 0.88f, zRear),
            Vec3(x + hw, h, zFront - 0.9f), Vec3(x - hw, h, zFront - 0.9f),
            Color(0xFF3E6158), Color(0xFF233833), 1.2f, depthBias = 0.02f,
        )
        // Rear cargo gate (decorated Bangladeshi truck art stripes!)
        emitBoxQuad(
            cmds, cam,
            Vec3(x - hw, 0.48f, zRear), Vec3(x + hw, 0.48f, zRear),
            Vec3(x + hw, h * 0.82f, zRear), Vec3(x - hw, h * 0.82f, zRear),
            bedColor, trimColor, 1.6f,
        )
        // Bright decorative bands
        emitBoxQuad(
            cmds, cam,
            Vec3(x - hw + 0.08f, 1.18f, zRear - 0.02f), Vec3(x + hw - 0.08f, 1.18f, zRear - 0.02f),
            Vec3(x + hw - 0.08f, 1.48f, zRear - 0.02f), Vec3(x - hw + 0.08f, 1.48f, zRear - 0.02f),
            trimColor, Color(0xFF552A00), 1.1f, depthBias = -0.03f,
        )
        emitBoxQuad(
            cmds, cam,
            Vec3(x - hw + 0.14f, 1.62f, zRear - 0.02f), Vec3(x + hw - 0.14f, 1.62f, zRear - 0.02f),
            Vec3(x + hw - 0.14f, 1.92f, zRear - 0.02f), Vec3(x - hw + 0.14f, 1.92f, zRear - 0.02f),
            Color(0xFFD92027), trimColor, 1.0f, depthBias = -0.03f,
        )
        // Mudguards & rear lights
        listOf(-hw + 0.25f, hw - 0.25f).forEach { lx ->
            emitBoxQuad(
                cmds, cam,
                Vec3(x + lx - 0.16f, 0.56f, zRear - 0.03f), Vec3(x + lx + 0.16f, 0.56f, zRear - 0.03f),
                Vec3(x + lx + 0.16f, 0.78f, zRear - 0.03f), Vec3(x + lx - 0.16f, 0.78f, zRear - 0.03f),
                TailRed, Color(0xFF40080A), 1.0f, depthBias = -0.05f,
            )
        }
    }

    private fun emitCar(
        cmds: MutableList<DrawCmd3D>,
        cam: Camera3D,
        x: Float,
        zRear: Float,
        zFront: Float,
        hw: Float,
        h: Float,
        variant: Int,
    ) {
        val (bodyCol, shadeCol) = CarBodies[variant.mod(CarBodies.size)]
        emitWheelRow(cmds, cam, x, hw, zRear, zFront, 0.26f)

        val camSide = if (cam.posX < x) -1 else 1
        val sx = x + camSide * hw
        emitBoxQuad(
            cmds, cam,
            Vec3(sx, 0.28f, zRear), Vec3(sx, 0.28f, zFront),
            Vec3(sx, 0.86f, zFront), Vec3(sx, 0.86f, zRear),
            shadeCol, Color(0xFF1D2322), 1.1f, depthBias = 0.04f,
        )
        // Rear bumper & trunk face
        emitBoxQuad(
            cmds, cam,
            Vec3(x - hw, 0.26f, zRear), Vec3(x + hw, 0.26f, zRear),
            Vec3(x + hw, 0.88f, zRear), Vec3(x - hw, 0.88f, zRear),
            bodyCol, shadeCol, 1.3f,
        )
        // Cabin roof & sloped rear windshield
        emitBoxQuad(
            cmds, cam,
            Vec3(x - hw + 0.12f, 0.88f, zRear + 0.35f), Vec3(x + hw - 0.12f, 0.88f, zRear + 0.35f),
            Vec3(x + hw - 0.18f, h, zRear + 0.95f), Vec3(x - hw + 0.18f, h, zRear + 0.95f),
            GlassDark, bodyCol, 1.6f, depthBias = -0.02f,
        )
        // Roof glare
        emitBoxQuad(
            cmds, cam,
            Vec3(x - hw + 0.18f, h, zRear + 0.95f), Vec3(x + hw - 0.18f, h, zRear + 0.95f),
            Vec3(x + hw - 0.20f, h, zFront - 0.85f), Vec3(x - hw + 0.20f, h, zFront - 0.85f),
            bodyCol, shadeCol, 1.1f, depthBias = -0.01f,
        )
        // Rear window highlight streak
        emitBoxQuad(
            cmds, cam,
            Vec3(x - 0.32f, 0.96f, zRear + 0.42f), Vec3(x - 0.12f, 0.96f, zRear + 0.42f),
            Vec3(x + 0.08f, h - 0.08f, zRear + 0.88f), Vec3(x - 0.12f, h - 0.08f, zRear + 0.88f),
            GlassHighlight.copy(alpha = 0.55f), depthBias = -0.04f,
        )
        // Tail lights
        listOf(-hw + 0.22f, hw - 0.22f).forEach { lx ->
            emitBoxQuad(
                cmds, cam,
                Vec3(x + lx - 0.18f, 0.58f, zRear - 0.02f), Vec3(x + lx + 0.18f, 0.58f, zRear - 0.02f),
                Vec3(x + lx + 0.18f, 0.76f, zRear - 0.02f), Vec3(x + lx - 0.18f, 0.76f, zRear - 0.02f),
                TailRed, Color(0xFF420608), 1.0f, depthBias = -0.05f,
            )
        }
        // License plate
        emitBoxQuad(
            cmds, cam,
            Vec3(x - 0.22f, 0.42f, zRear - 0.02f), Vec3(x + 0.22f, 0.42f, zRear - 0.02f),
            Vec3(x + 0.22f, 0.56f, zRear - 0.02f), Vec3(x - 0.22f, 0.56f, zRear - 0.02f),
            Color(0xFFF6FBF8), Color(0xFF333333), 0.9f, depthBias = -0.05f,
        )
    }

    fun emitHazard(
        cmds: MutableList<DrawCmd3D>,
        cam: Camera3D,
        h: RoadHazard,
    ) {
        val x = RoadConfig.laneCenterX(h.lane)
        val center = cam.project(x, 0.03f, h.z) ?: return
        val s = cam.scaleAtDepth(center.depth)
        when (h.kind) {
            HazardKind.POTHOLE -> {
                // Dark jagged pothole crater with cracked rim & muddy puddle reflection
                cmds.add(OvalCmd(center.depth + 0.15f, center.toOffset(), s * 1.08f, s * 0.28f, Color(0xFF5D564E)))
                cmds.add(OvalCmd(center.depth + 0.10f, center.toOffset(), s * 0.90f, s * 0.22f, Color(0xFF141312)))
                cmds.add(OvalCmd(center.depth + 0.07f, Offset(center.x - s * 0.18f, center.y - s * 0.02f), s * 0.36f, s * 0.09f, Color(0xFF3B4F55)))
            }
            HazardKind.SPEED_BREAKER -> {
                // Bold yellow & black alternating rural highway speed breaker bars
                val zNear = h.z - h.kind.halfLength
                val zFar = h.z + h.kind.halfLength
                val stripes = 5
                val laneHalf = RoadConfig.LANE_WIDTH * 0.48f
                val stepW = (laneHalf * 2f) / stripes
                for (i in 0 until stripes) {
                    val sx0 = x - laneHalf + i * stepW
                    val sx1 = sx0 + stepW
                    val col = if ((i and 1) == 0) TurnAmber else Color(0xFF1E2220)
                    emitBoxQuad(
                        cmds, cam,
                        Vec3(sx0, 0.04f, zNear), Vec3(sx1, 0.04f, zNear),
                        Vec3(sx1, 0.14f, h.z), Vec3(sx0, 0.14f, h.z),
                        col, depthBias = 0.05f,
                    )
                    emitBoxQuad(
                        cmds, cam,
                        Vec3(sx0, 0.14f, h.z), Vec3(sx1, 0.14f, h.z),
                        Vec3(sx1, 0.04f, zFar), Vec3(sx0, 0.04f, zFar),
                        col, depthBias = 0.06f,
                    )
                }
            }
        }
    }

    fun emitGasStation(
        cmds: MutableList<DrawCmd3D>,
        cam: Camera3D,
        station: GasStationProp,
        pumpBanner: Bitmap,
        timeSec: Float,
    ) {
        val x = RoadConfig.laneCenterX(station.lane) // Left lane (0)
        val z = station.z
        val halfW = RoadConfig.LANE_WIDTH * 0.56f
        val zNear = z - 3.6f
        val zFar = z + 3.6f
        val canopyY = 4.6f
        val pulse = 0.65f + 0.35f * sin(timeSec * 5f)

        // Glowing green drive-through refill pad on the left lane asphalt
        emitBoxQuad(
            cmds, cam,
            Vec3(x - halfW + 0.15f, 0.03f, zNear), Vec3(x + halfW - 0.15f, 0.03f, zNear),
            Vec3(x + halfW - 0.15f, 0.03f, zFar), Vec3(x - halfW + 0.15f, 0.03f, zFar),
            PumpPadGlow.copy(alpha = if (station.refilled) 0.25f else 0.45f * pulse),
            PumpGold, 2.2f, depthBias = 0.22f,
        )

        // Approach chevron markers leading into the left lane
        for (c in 1..3) {
            val cz = zNear - c * 4.2f
            val tip = cam.project(x, 0.04f, cz + 1.2f)
            val l = cam.project(x - 0.85f, 0.04f, cz)
            val r = cam.project(x + 0.85f, 0.04f, cz)
            if (tip != null && l != null && r != null) {
                val col = PumpGold.copy(alpha = 0.55f + 0.4f * pulse)
                cmds.add(LineCmd(tip.depth + 0.2f, l.toOffset(), tip.toOffset(), col, 5f))
                cmds.add(LineCmd(tip.depth + 0.2f, tip.toOffset(), r.toOffset(), col, 5f))
            }
        }

        // Left & right support columns
        val leftColX = x - halfW - 0.18f
        val rightColX = x + halfW + 0.18f
        listOf(leftColX, rightColX).forEach { cx ->
            listOf(zNear + 0.4f, zFar - 0.4f).forEach { cz ->
                val base = cam.project(cx, 0f, cz)
                val top = cam.project(cx, canopyY, cz)
                if (base != null && top != null) {
                    val pw = (cam.scaleAtDepth(base.depth) * 0.26f).coerceIn(2f, 20f)
                    cmds.add(LineCmd(base.depth + 0.04f, base.toOffset(), top.toOffset(), PumpGold, pw))
                }
            }
        }

        // CNG gas dispenser machine sitting safely on the far-left shoulder
        val dispX = x - halfW - 0.52f
        emitBoxQuad(
            cmds, cam,
            Vec3(dispX - 0.36f, 0f, z - 0.45f), Vec3(dispX + 0.36f, 0f, z - 0.45f),
            Vec3(dispX + 0.36f, 1.95f, z - 0.45f), Vec3(dispX - 0.36f, 1.95f, z - 0.45f),
            PumpGreenBright, PumpGold, 1.8f,
        )
        emitBoxQuad(
            cmds, cam,
            Vec3(dispX - 0.26f, 1.15f, z - 0.47f), Vec3(dispX + 0.26f, 1.15f, z - 0.47f),
            Vec3(dispX + 0.26f, 1.65f, z - 0.47f), Vec3(dispX - 0.26f, 1.65f, z - 0.47f),
            Color(0xFF121A16), PumpGold, 1.2f, depthBias = -0.04f,
        )

        // Overhead canopy roof slab
        emitBoxQuad(
            cmds, cam,
            Vec3(leftColX - 0.35f, canopyY, zNear), Vec3(rightColX + 0.35f, canopyY, zNear),
            Vec3(rightColX + 0.35f, canopyY, zFar), Vec3(leftColX - 0.35f, canopyY, zFar),
            PumpGreen, PumpGold, 2.0f, depthBias = -0.02f,
        )

        // Front-facing crisp "CNG পাম্প" fascia banner
        val tl = cam.project(leftColX - 0.35f, canopyY + 1.18f, zNear - 0.05f)
        val tr = cam.project(rightColX + 0.35f, canopyY + 1.18f, zNear - 0.05f)
        val br = cam.project(rightColX + 0.35f, canopyY - 0.18f, zNear - 0.05f)
        val bl = cam.project(leftColX - 0.35f, canopyY - 0.18f, zNear - 0.05f)
        if (tl != null && tr != null && br != null && bl != null) {
            cmds.add(BitmapQuadCmd(tl.depth - 0.08f, pumpBanner, tl.toOffset(), tr.toOffset(), br.toOffset(), bl.toOffset()))
        }
    }
}
