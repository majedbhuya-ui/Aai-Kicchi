package com.example.game

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.example.data.BillboardItem
import com.example.data.WeatherMode
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * Renders the 3D endless Noakhali road environment with live weather control:
 *  - SUNNY: Sunlit tropical sky, drifting clouds
 *  - RAINY: Storm clouds, slanted rain streaks, occasional lightning flash, darker wet asphalt
 *  - NIGHT: Starry dark indigo sky, crescent/full moon, warm CNG headlight cones along the highway
 * Plus live 3D roadside ad billboards managed by the Super Admin.
 */
object Noakhali3DScene {

    private val SkyTopSunny = Color(0xFF1F7EA8)
    private val SkyMidSunny = Color(0xFF5FB8D8)
    private val SkyHorizonSunny = Color(0xFFF4E4B4)

    private val SkyTopRain = Color(0xFF1E2D38)
    private val SkyMidRain = Color(0xFF364956)
    private val SkyHorizonRain = Color(0xFF5F727A)

    private val SkyTopNight = Color(0xFF060B18)
    private val SkyMidNight = Color(0xFF0E1B33)
    private val SkyHorizonNight = Color(0xFF182A3B)

    private val SunCore = Color(0xFFFFF4C4)
    private val SunGlow = Color(0x55F4B400)
    private val MoonCore = Color(0xFFF7F2D0)
    private val MoonGlow = Color(0x44C8DCF8)

    private val TrunkCoconut = Color(0xFF7B573A)
    private val TrunkBetel = Color(0xFF8F7458)
    private val FrondDark = Color(0xFF136B37)
    private val FrondBright = Color(0xFF2A9D48)
    private val CoconutFruit = Color(0xFF6BA630)
    private val PoleColor = Color(0xFF5E6563)
    private val WireColor = Color(0x66222826)

    fun drawScene(
        scope: DrawScope,
        cam: Camera3D,
        roadZ: Float,
        cngX: Float,
        cngBounceY: Float,
        cngZ: Float,
        cngYaw: Float,
        cngRoll: Float,
        cngPitch: Float,
        wheelAngle: Float,
        isBraking: Boolean,
        isHonking: Boolean,
        hornWaveProgress: Float,
        timeSec: Float,
        trees: List<TreeProp>,
        signs: List<SignProp>,
        billboards: List<BillboardProp>,
        activeBillboardItems: List<BillboardItem>,
        poles: List<PoleProp>,
        clouds: List<CloudProp>,
        traffic: List<TrafficVehicle>,
        hazards: List<RoadHazard>,
        gasStations: List<GasStationProp>,
        signTextures: RoadSignTextures,
        equippedOutfitId: String = "default_lungi",
        equippedStickerId: String = "mayer_doa",
        weatherMode: WeatherMode = WeatherMode.SUNNY,
    ) {
        val w = scope.size.width
        val h = scope.size.height
        cam.configure(w, h)
        val horizonY = cam.horizonY().coerceIn(h * 0.15f, h * 0.7f)

        val isNight = weatherMode == WeatherMode.NIGHT
        val isRain = weatherMode == WeatherMode.RAINY

        // Occasional subtle lightning flash during Rainy mode
        val lightningPulse = if (isRain) {
            val cycle = (timeSec % 7.5f)
            if (cycle > 7.12f && cycle < 7.26f) 0.42f else if (cycle > 7.30f && cycle < 7.38f) 0.25f else 0f
        } else {
            0f
        }

        // 1. Sky gradient + Sun/Moon/Stars
        val skyTop = when (weatherMode) {
            WeatherMode.SUNNY -> SkyTopSunny
            WeatherMode.RAINY -> SkyTopRain
            WeatherMode.NIGHT -> SkyTopNight
        }
        val skyMid = when (weatherMode) {
            WeatherMode.SUNNY -> SkyMidSunny
            WeatherMode.RAINY -> SkyMidRain
            WeatherMode.NIGHT -> SkyMidNight
        }
        val skyHorizon = when (weatherMode) {
            WeatherMode.SUNNY -> SkyHorizonSunny
            WeatherMode.RAINY -> SkyHorizonRain
            WeatherMode.NIGHT -> SkyHorizonNight
        }
        scope.drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(skyTop, skyMid, skyHorizon),
                startY = 0f,
                endY = horizonY + 12f,
            ),
            size = Size(w, horizonY + 16f),
        )

        when (weatherMode) {
            WeatherMode.SUNNY -> {
                val sunCenter = Offset(w * 0.74f, horizonY * 0.42f)
                scope.drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(SunCore, SunGlow, Color.Transparent),
                        center = sunCenter,
                        radius = w * 0.34f,
                    ),
                    radius = w * 0.34f,
                    center = sunCenter,
                )
                scope.drawCircle(color = SunCore, radius = w * 0.055f, center = sunCenter)
            }
            WeatherMode.NIGHT -> {
                // Twinkling stars
                for (i in 0 until 42) {
                    val sx = ((i * 197) % 100) / 100f * w
                    val sy = ((i * 89) % 86) / 100f * horizonY
                    val alpha = (0.35f + 0.65f * ((sin(timeSec * 2.1f + i * 1.3f) + 1f) * 0.5f))
                    val r = if (i % 5 == 0) 2.6f else 1.5f
                    scope.drawCircle(Color.White.copy(alpha = alpha), r, Offset(sx, sy))
                }
                // Glowing full moon
                val moonCenter = Offset(w * 0.76f, horizonY * 0.36f)
                scope.drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(MoonGlow, Color.Transparent),
                        center = moonCenter,
                        radius = w * 0.24f,
                    ),
                    radius = w * 0.24f,
                    center = moonCenter,
                )
                scope.drawCircle(color = MoonCore, radius = w * 0.044f, center = moonCenter)
            }
            WeatherMode.RAINY -> {
                // Overcast haze glow
            }
        }

        // 2. Drifting clouds
        val cloudColor = when (weatherMode) {
            WeatherMode.SUNNY -> Color(0xCCFFFFFF)
            WeatherMode.RAINY -> Color(0xCC2C3A42)
            WeatherMode.NIGHT -> Color(0x551E2E42)
        }
        clouds.forEach { cloud ->
            val cx = ((cloud.x + timeSec * cloud.speed) % 1.4f - 0.2f) * w
            val cy = horizonY * cloud.y
            val r = w * 0.042f * cloud.scale
            scope.drawCircle(cloudColor, r * 0.85f, Offset(cx - r * 0.7f, cy + r * 0.12f))
            scope.drawCircle(cloudColor, r * 1.12f, Offset(cx, cy - r * 0.12f))
            scope.drawCircle(cloudColor, r * 0.90f, Offset(cx + r * 0.82f, cy + r * 0.10f))
        }

        // 3. Distant horizon treeline silhouettes
        val farColor = when (weatherMode) {
            WeatherMode.SUNNY -> Color(0xFF2B6F50)
            WeatherMode.RAINY -> Color(0xFF1E4438)
            WeatherMode.NIGHT -> Color(0xFF0A1F1A)
        }
        val nearColor = when (weatherMode) {
            WeatherMode.SUNNY -> Color(0xFF1F5D40)
            WeatherMode.RAINY -> Color(0xFF16352A)
            WeatherMode.NIGHT -> Color(0xFF071612)
        }
        val farPath = Path().apply {
            moveTo(0f, horizonY + 4f)
            val steps = 16
            for (i in 0..steps) {
                val px = (i.toFloat() / steps) * w
                val hillH = 12f + 14f * sin(i * 1.15f + cngX * 0.08f) + 6f * cos(i * 2.4f)
                lineTo(px, horizonY - hillH)
            }
            lineTo(w, horizonY + 4f)
            close()
        }
        scope.drawPath(farPath, farColor)

        val nearPath = Path().apply {
            moveTo(0f, horizonY + 4f)
            val steps = 20
            for (i in 0..steps) {
                val px = (i.toFloat() / steps) * w
                val hillH = 5f + 8f * sin(i * 1.7f + 1.2f)
                lineTo(px, horizonY - hillH)
            }
            lineTo(w, horizonY + 4f)
            close()
        }
        scope.drawPath(nearPath, nearColor)

        // 4. Ground palette per weather
        val grassLight = when (weatherMode) {
            WeatherMode.SUNNY -> Color(0xFF3E8E3E)
            WeatherMode.RAINY -> Color(0xFF255930)
            WeatherMode.NIGHT -> Color(0xFF0D2818)
        }
        val grassDark = when (weatherMode) {
            WeatherMode.SUNNY -> Color(0xFF327935)
            WeatherMode.RAINY -> Color(0xFF1E4927)
            WeatherMode.NIGHT -> Color(0xFF091E12)
        }
        val dirtVerge = when (weatherMode) {
            WeatherMode.SUNNY -> Color(0xFF8B7352)
            WeatherMode.RAINY -> Color(0xFF4F402E)
            WeatherMode.NIGHT -> Color(0xFF231D15)
        }
        val asphaltLight = when (weatherMode) {
            WeatherMode.SUNNY -> Color(0xFF394240)
            WeatherMode.RAINY -> Color(0xFF273133)
            WeatherMode.NIGHT -> Color(0xFF141A1C)
        }
        val asphaltDark = when (weatherMode) {
            WeatherMode.SUNNY -> Color(0xFF2E3634)
            WeatherMode.RAINY -> Color(0xFF1F282A)
            WeatherMode.NIGHT -> Color(0xFF0E1315)
        }
        val curbWhite = if (isNight) Color(0xFF7D8582) else Color(0xFFE8ECEA)
        val curbYellow = if (isNight) Color(0xFF9F7A14) else Color(0xFFF4B400)
        val laneDashColor = if (isNight) Color(0xFFB5BDB9) else Color(0xFFF5F8F6)

        scope.drawRect(
            color = grassDark,
            topLeft = Offset(0f, horizonY),
            size = Size(w, h - horizonY + 4f),
        )

        // 5. 3-lane Noakhali road segments
        val segLen = RoadConfig.SEGMENT_LENGTH
        val firstSegIdx = floor((cam.posZ - 4f) / segLen).toInt()
        val lastSegIdx = firstSegIdx + (RoadConfig.DRAW_DISTANCE / segLen).toInt()
        val roadHalf = RoadConfig.ROAD_HALF_WIDTH
        val shoulderW = RoadConfig.SHOULDER_WIDTH
        val vergeHalf = roadHalf + shoulderW + 1.6f
        val fieldOuter = 95f

        for (i in lastSegIdx downTo firstSegIdx) {
            val z0 = i * segLen
            val z1 = (i + 1) * segLen
            if (z1 <= cam.posZ + 0.3f) continue

            val clampedZ0 = z0.coerceAtLeast(cam.posZ + 0.25f)
            val isAlt = (i and 1) == 0

            val grassCol = if (isAlt) grassLight else grassDark
            val roadCol = if (isAlt) asphaltLight else asphaltDark
            val curbCol = if (isAlt) curbYellow else curbWhite

            drawGroundQuad(scope, cam, -fieldOuter, clampedZ0, fieldOuter, z1, grassCol)
            drawGroundQuad(scope, cam, -vergeHalf, clampedZ0, -roadHalf - shoulderW, z1, dirtVerge)
            drawGroundQuad(scope, cam, roadHalf + shoulderW, clampedZ0, vergeHalf, z1, dirtVerge)
            drawGroundQuad(scope, cam, -roadHalf - shoulderW, clampedZ0, -roadHalf, z1, curbCol)
            drawGroundQuad(scope, cam, roadHalf, clampedZ0, roadHalf + shoulderW, z1, curbCol)
            drawGroundQuad(scope, cam, -roadHalf, clampedZ0, roadHalf, z1, roadCol)

            if (isAlt) {
                val dashStart = (clampedZ0 + segLen * 0.14f).coerceAtMost(z1)
                val dashEnd = (z1 - segLen * 0.16f).coerceAtLeast(dashStart)
                if (dashEnd > dashStart + 0.1f) {
                    val laneDiv1 = -RoadConfig.LANE_WIDTH * 0.5f
                    val laneDiv2 = RoadConfig.LANE_WIDTH * 0.5f
                    drawGroundQuad(scope, cam, laneDiv1 - 0.10f, dashStart, laneDiv1 + 0.10f, dashEnd, laneDashColor)
                    drawGroundQuad(scope, cam, laneDiv2 - 0.10f, dashStart, laneDiv2 + 0.10f, dashEnd, laneDashColor)
                }
            }
        }

        // 5b. Night / Rain warm headlight beams illuminating the road ahead of the CNG!
        if (isNight || isRain) {
            val beamAlpha = if (isNight) 0.34f else 0.16f
            val beamLen = if (isNight) 22f else 13f
            val nearL = cam.project(cngX - 0.52f, 0.04f, cngZ + 1.0f)
            val nearR = cam.project(cngX + 0.52f, 0.04f, cngZ + 1.0f)
            val farL = cam.project(cngX - 3.6f, 0.04f, cngZ + beamLen)
            val farR = cam.project(cngX + 3.6f, 0.04f, cngZ + beamLen)
            if (nearL != null && nearR != null && farL != null && farR != null) {
                val beamPath = Path().apply {
                    moveTo(nearL.x, nearL.y)
                    lineTo(nearR.x, nearR.y)
                    lineTo(farR.x, farR.y)
                    lineTo(farL.x, farL.y)
                    close()
                }
                scope.drawPath(
                    path = beamPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color(0xFFFFEC99).copy(alpha = beamAlpha)),
                        startY = minOf(farL.y, farR.y),
                        endY = maxOf(nearL.y, nearR.y),
                    ),
                )
            }
        }

        // 6. Horizon mist
        scope.drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(skyHorizon.copy(alpha = if (isNight) 0.45f else 0.65f), Color.Transparent),
                startY = horizonY - 2f,
                endY = horizonY + h * 0.08f,
            ),
            topLeft = Offset(0f, horizonY - 2f),
            size = Size(w, h * 0.085f),
        )

        // 7. Depth-sorted 3D world props + CNG
        val cmds = ArrayList<DrawCmd3D>(560)

        poles.forEach { pole ->
            val dz = pole.z - cam.posZ
            if (dz in 1f..RoadConfig.DRAW_DISTANCE) {
                val px = pole.side * (roadHalf + shoulderW + 0.85f)
                emitPole(cmds, cam, px, pole.z, isNight)
            }
        }

        trees.forEach { tree ->
            val dz = tree.z - cam.posZ
            if (dz in 1.2f..RoadConfig.DRAW_DISTANCE) {
                emitTree(cmds, cam, tree, timeSec, isNight)
            }
        }

        signs.forEach { sign ->
            val dz = sign.z - cam.posZ
            if (dz in 1.5f..RoadConfig.DRAW_DISTANCE) {
                emitSignboard(cmds, cam, sign, signTextures)
            }
        }

        // Admin-controlled 3D roadside ad billboards!
        if (activeBillboardItems.isNotEmpty()) {
            billboards.forEach { bb ->
                val dz = bb.z - cam.posZ
                if (dz in 1.5f..RoadConfig.DRAW_DISTANCE) {
                    val item = activeBillboardItems[bb.slotIndex % activeBillboardItems.size]
                    emitAdminBillboard(cmds, cam, bb, item, signTextures, isNight)
                }
            }
        }

        hazards.forEach { hazard ->
            val dz = hazard.z - cam.posZ
            if (dz in 1f..RoadConfig.DRAW_DISTANCE) {
                Traffic3DModels.emitHazard(cmds, cam, hazard)
            }
        }

        gasStations.forEach { station ->
            val dz = station.z - cam.posZ
            if (dz in -4f..RoadConfig.DRAW_DISTANCE) {
                Traffic3DModels.emitGasStation(cmds, cam, station, signTextures.cngPumpBanner, timeSec)
            }
        }

        traffic.forEach { vehicle ->
            val dz = vehicle.z - cam.posZ
            if (dz in 0.8f..RoadConfig.DRAW_DISTANCE) {
                Traffic3DModels.emitVehicle(cmds, cam, vehicle, signTextures.ekusheBusBanner)
            }
        }

        Cng3DModel.emitCng(
            cmds = cmds,
            cam = cam,
            worldX = cngX,
            worldY = cngBounceY,
            worldZ = cngZ,
            yawRad = cngYaw,
            rollRad = cngRoll,
            pitchRad = cngPitch,
            wheelAngle = wheelAngle,
            isBraking = isBraking,
            isHonking = isHonking,
            hornWaveProgress = hornWaveProgress,
            timeSec = timeSec,
            equippedOutfitId = equippedOutfitId,
            stickerBitmap = signTextures.getStickerBitmap(equippedStickerId),
        )

        cmds.sortByDescending { it.depth }
        for (i in cmds.indices) {
            cmds[i].draw(scope)
        }

        // 8. Rainy & Stormy foreground streaks + subtle lightning flash
        if (isRain) {
            val dropColor = Color(0x88D6EAF8)
            for (i in 0 until 75) {
                val baseX = ((i * 137f + timeSec * 190f) % (w + 160f)) - 80f
                val baseY = ((i * 97f + timeSec * 1180f) % (h + 120f)) - 60f
                val len = 26f + (i % 4) * 9f
                scope.drawLine(
                    color = dropColor,
                    start = Offset(baseX, baseY),
                    end = Offset(baseX - len * 0.28f, baseY + len),
                    strokeWidth = if (i % 3 == 0) 2.2f else 1.4f,
                )
            }
            if (lightningPulse > 0f) {
                scope.drawRect(Color.White.copy(alpha = lightningPulse), size = Size(w, h))
            }
        }

        // Slight night ambient vignette for cozy cinematic contrast
        if (isNight) {
            scope.drawRect(Color(0x28050A14), size = Size(w, h))
        }
    }

    private fun drawGroundQuad(
        scope: DrawScope,
        cam: Camera3D,
        xLeft: Float,
        zNear: Float,
        xRight: Float,
        zFar: Float,
        color: Color,
    ) {
        val bl = cam.project(xLeft, 0f, zNear) ?: return
        val br = cam.project(xRight, 0f, zNear) ?: return
        val tr = cam.project(xRight, 0f, zFar) ?: return
        val tl = cam.project(xLeft, 0f, zFar) ?: return
        val path = Path().apply {
            moveTo(bl.x, bl.y)
            lineTo(br.x, br.y)
            lineTo(tr.x, tr.y)
            lineTo(tl.x, tl.y)
            close()
        }
        scope.drawPath(path, color)
    }

    private fun emitPole(cmds: MutableList<DrawCmd3D>, cam: Camera3D, x: Float, z: Float, isNight: Boolean) {
        val base = cam.project(x, 0f, z) ?: return
        val top = cam.project(x, 6.2f, z) ?: return
        val depth = base.depth
        val w = (cam.scaleAtDepth(depth) * 0.16f).coerceIn(1.5f, 10f)
        cmds.add(LineCmd(depth, base.toOffset(), top.toOffset(), if (isNight) Color(0xFF333A38) else PoleColor, w))

        val crossLeft = cam.project(x - 0.65f, 5.75f, z)
        val crossRight = cam.project(x + 0.65f, 5.75f, z)
        if (crossLeft != null && crossRight != null) {
            cmds.add(LineCmd(depth - 0.02f, crossLeft.toOffset(), crossRight.toOffset(), PoleColor, w * 0.72f))
        }
        // Streetlamp glow at night!
        if (isNight) {
            val lampX = if (x < 0f) x + 0.55f else x - 0.55f
            val lamp = cam.project(lampX, 5.7f, z)
            if (lamp != null) {
                val glowR = (cam.scaleAtDepth(depth) * 0.72f).coerceIn(5f, 28f)
                cmds.add(CircleCmd(depth - 0.05f, lamp.toOffset(), glowR, Color(0x55FFCF5A)))
                cmds.add(CircleCmd(depth - 0.06f, lamp.toOffset(), glowR * 0.30f, Color(0xFFFFF4C2)))
            }
        }
        val nextTop = cam.project(x, 5.8f, z + 24f)
        if (nextTop != null && z + 24f < cam.posZ + RoadConfig.DRAW_DISTANCE) {
            cmds.add(LineCmd(depth + 6f, top.toOffset(), nextTop.toOffset(), WireColor, 1.3f))
        }
    }

    private fun emitTree(
        cmds: MutableList<DrawCmd3D>,
        cam: Camera3D,
        tree: TreeProp,
        timeSec: Float,
        isNight: Boolean,
    ) {
        val base = cam.project(tree.x, 0f, tree.z) ?: return
        val sway = sin(timeSec * 1.45f + tree.swayPhase) * 0.35f
        val isCoconut = tree.kind == TreeKind.COCONUT
        val trunkColor = when {
            isNight -> Color(0xFF281F17)
            isCoconut -> TrunkCoconut
            else -> TrunkBetel
        }
        val frondB = if (isNight) Color(0xFF103F24) else FrondBright
        val frondD = if (isNight) Color(0xFF0A2A17) else FrondDark
        val segs = if (isCoconut) 4 else 3
        val h = tree.height

        val s = cam.scaleAtDepth(base.depth)
        cmds.add(OvalCmd(base.depth + 0.3f, base.toOffset(), s * 1.15f, s * 0.25f, Color(0x33000000)))

        var prevX = tree.x
        var prevY = 0f
        var prevPt = base
        for (i in 1..segs) {
            val t = i.toFloat() / segs
            val curve = if (isCoconut) tree.leanAngle * (t * t) * 1.6f else tree.leanAngle * t * 0.55f
            val nx = tree.x + curve + sway * (t * t)
            val ny = h * t
            val pt = cam.project(nx, ny, tree.z) ?: break
            val thickness = cam.scaleAtDepth(pt.depth) * (if (isCoconut) (0.34f - 0.14f * t) else (0.18f - 0.06f * t))
            cmds.add(LineCmd(pt.depth + 0.05f, prevPt.toOffset(), pt.toOffset(), trunkColor, thickness.coerceIn(1.5f, 20f)))
            prevX = nx
            prevY = ny
            prevPt = pt
        }

        if (isCoconut) {
            val fruitPts = listOf(
                Triple(-0.28f, -0.22f, 0.12f),
                Triple(0.26f, -0.26f, -0.08f),
                Triple(0.05f, -0.34f, 0.22f),
            )
            fruitPts.forEach { (fx, fy, fz) ->
                val fp = cam.project(prevX + fx, prevY + fy, tree.z + fz)
                if (fp != null) {
                    cmds.add(CircleCmd(fp.depth - 0.02f, fp.toOffset(), (cam.scaleAtDepth(fp.depth) * 0.22f).coerceAtLeast(1.8f), if (isNight) Color(0xFF284214) else CoconutFruit))
                }
            }
        }

        val frondCount = if (isCoconut) 7 else 6
        val frondLen = if (isCoconut) 3.4f else 2.2f
        val droop = if (isCoconut) 1.45f else 0.55f

        for (f in 0 until frondCount) {
            val ang = (f.toFloat() / frondCount) * (2f * PI.toFloat()) + tree.swayPhase * 0.4f + sway * 0.15f
            val dirX = cos(ang)
            val dirZ = sin(ang)
            val midPt = cam.project(
                prevX + dirX * frondLen * 0.52f,
                prevY + (if (isCoconut) 0.72f else 0.95f),
                tree.z + dirZ * frondLen * 0.52f,
            )
            val tipPt = cam.project(
                prevX + dirX * frondLen,
                prevY + (if (isCoconut) -droop else -droop * 0.4f),
                tree.z + dirZ * frondLen,
            )
            if (midPt != null && tipPt != null) {
                val sideX = -dirZ * (if (isCoconut) 0.52f else 0.36f)
                val sideZ = dirX * (if (isCoconut) 0.52f else 0.36f)
                val midLeft = cam.project(prevX + dirX * frondLen * 0.48f - sideX, prevY + 0.35f, tree.z + dirZ * frondLen * 0.48f - sideZ)
                val midRight = cam.project(prevX + dirX * frondLen * 0.48f + sideX, prevY + 0.35f, tree.z + dirZ * frondLen * 0.48f + sideZ)
                if (midLeft != null && midRight != null) {
                    val col = if ((f and 1) == 0) frondB else frondD
                    val depth = (prevPt.depth + midPt.depth + tipPt.depth) / 3f - 0.04f
                    cmds.add(
                        PolyCmd(
                            depth = depth,
                            points = listOf(prevPt.toOffset(), midLeft.toOffset(), tipPt.toOffset(), midRight.toOffset()),
                            fillColor = col,
                        ),
                    )
                }
            }
        }
    }

    private fun emitAdminBillboard(
        cmds: MutableList<DrawCmd3D>,
        cam: Camera3D,
        bb: BillboardProp,
        item: BillboardItem,
        textures: RoadSignTextures,
        isNight: Boolean,
    ) {
        val bitmap = textures.getBillboardBitmap(item)
        val centerX = bb.side * (RoadConfig.ROAD_HALF_WIDTH + RoadConfig.SHOULDER_WIDTH + 3.8f)
        val halfW = 3.2f
        val baseL = cam.project(centerX - halfW * 0.62f, 0f, bb.z) ?: return
        val topL = cam.project(centerX - halfW * 0.62f, 3.2f, bb.z) ?: return
        val baseR = cam.project(centerX + halfW * 0.62f, 0f, bb.z) ?: return
        val topR = cam.project(centerX + halfW * 0.62f, 3.2f, bb.z) ?: return
        val d = (baseL.depth + baseR.depth) * 0.5f
        val postW = (cam.scaleAtDepth(d) * 0.24f).coerceIn(2f, 16f)
        cmds.add(LineCmd(d + 0.06f, baseL.toOffset(), topL.toOffset(), Color(0xFF475350), postW))
        cmds.add(LineCmd(d + 0.06f, baseR.toOffset(), topR.toOffset(), Color(0xFF475350), postW))

        val tl = cam.project(centerX - halfW, 6.2f, bb.z - 0.1f) ?: return
        val tr = cam.project(centerX + halfW, 6.2f, bb.z - 0.1f) ?: return
        val br = cam.project(centerX + halfW, 3.0f, bb.z - 0.1f) ?: return
        val bl = cam.project(centerX - halfW, 3.0f, bb.z - 0.1f) ?: return
        if (isNight) {
            // Subtle warm backlight glow behind billboard at night
            cmds.add(
                PolyCmd(
                    depth = d - 0.02f,
                    points = listOf(tl.toOffset(), tr.toOffset(), br.toOffset(), bl.toOffset()),
                    fillColor = Color(0x55F4B400),
                ),
            )
        }
        cmds.add(BitmapQuadCmd(d - 0.06f, bitmap, tl.toOffset(), tr.toOffset(), br.toOffset(), bl.toOffset()))
    }

    private fun emitSignboard(
        cmds: MutableList<DrawCmd3D>,
        cam: Camera3D,
        sign: SignProp,
        textures: RoadSignTextures,
    ) {
        val bitmap = textures.getBitmap(sign.kind)
        if (sign.side == 0) {
            val spanHalf = RoadConfig.ROAD_HALF_WIDTH + RoadConfig.SHOULDER_WIDTH + 0.9f
            val baseL = cam.project(-spanHalf, 0f, sign.z) ?: return
            val topL = cam.project(-spanHalf, 6.9f, sign.z) ?: return
            val baseR = cam.project(spanHalf, 0f, sign.z) ?: return
            val topR = cam.project(spanHalf, 6.9f, sign.z) ?: return
            val d = baseL.depth
            val postW = (cam.scaleAtDepth(d) * 0.24f).coerceIn(2f, 16f)
            cmds.add(LineCmd(d + 0.05f, baseL.toOffset(), topL.toOffset(), PoleColor, postW))
            cmds.add(LineCmd(d + 0.05f, baseR.toOffset(), topR.toOffset(), PoleColor, postW))

            val beamL = cam.project(-spanHalf, 5.85f, sign.z) ?: return
            val beamR = cam.project(spanHalf, 5.85f, sign.z) ?: return
            cmds.add(LineCmd(d + 0.04f, beamL.toOffset(), beamR.toOffset(), Color(0xFF475350), postW * 0.85f))

            val tl = cam.project(-3.55f, 6.85f, sign.z - 0.1f) ?: return
            val tr = cam.project(3.55f, 6.85f, sign.z - 0.1f) ?: return
            val br = cam.project(3.55f, 4.35f, sign.z - 0.1f) ?: return
            val bl = cam.project(-3.55f, 4.35f, sign.z - 0.1f) ?: return
            cmds.add(BitmapQuadCmd(d - 0.05f, bitmap, tl.toOffset(), tr.toOffset(), br.toOffset(), bl.toOffset()))
        } else {
            val centerX = sign.side * (RoadConfig.ROAD_HALF_WIDTH + RoadConfig.SHOULDER_WIDTH + 3.05f)
            val boardHalfW = 2.45f
            val baseL = cam.project(centerX - boardHalfW * 0.65f, 0f, sign.z) ?: return
            val topL = cam.project(centerX - boardHalfW * 0.65f, 3.0f, sign.z) ?: return
            val baseR = cam.project(centerX + boardHalfW * 0.65f, 0f, sign.z) ?: return
            val topR = cam.project(centerX + boardHalfW * 0.65f, 3.0f, sign.z) ?: return
            val d = (baseL.depth + baseR.depth) * 0.5f
            val postW = (cam.scaleAtDepth(d) * 0.20f).coerceIn(2f, 14f)
            cmds.add(LineCmd(d + 0.05f, baseL.toOffset(), topL.toOffset(), PoleColor, postW))
            cmds.add(LineCmd(d + 0.05f, baseR.toOffset(), topR.toOffset(), PoleColor, postW))

            val tl = cam.project(centerX - boardHalfW, 4.75f, sign.z - 0.08f) ?: return
            val tr = cam.project(centerX + boardHalfW, 4.75f, sign.z - 0.08f) ?: return
            val br = cam.project(centerX + boardHalfW, 2.95f, sign.z - 0.08f) ?: return
            val bl = cam.project(centerX - boardHalfW, 2.95f, sign.z - 0.08f) ?: return
            cmds.add(BitmapQuadCmd(d - 0.05f, bitmap, tl.toOffset(), tr.toOffset(), br.toOffset(), bl.toOffset()))
        }
    }
}
