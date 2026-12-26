package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Signpost
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.runtime.rememberCoroutineScope
import androidx.credentials.CredentialManager
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.game.DialogueTone
import com.example.game.GameHudState
import com.example.game.GameViewModel
import com.example.game.Noakhali3DScene
import com.example.game.RoadConfig
import com.example.game.RoadSignTextures
import com.example.game.ScreenPhase
import com.example.game.SignKind
import com.example.ui.theme.BrakeRed
import com.example.ui.theme.BrakeRedDark
import com.example.ui.theme.CngGreenDark
import com.example.ui.theme.CngGreenLight
import com.example.ui.theme.CngGreenPrimary
import com.example.ui.theme.CngGreenVibrant
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.DeepCharcoal
import com.example.ui.theme.GoldenYellow
import com.example.ui.theme.GoldenYellowLight
import com.example.ui.theme.GoldenYellowLogo
import com.example.ui.theme.MutedMint
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceOutline

@Composable
fun AaiKicchiGameRoot(viewModel: GameViewModel) {
    val hud by viewModel.hudState.collectAsStateWithLifecycle()
    val adminUsers by viewModel.adminUsers.collectAsStateWithLifecycle()
    val adminLoadingUsers by viewModel.adminLoadingUsers.collectAsStateWithLifecycle()
    val adminSaving by viewModel.adminSaving.collectAsStateWithLifecycle()
    val adminStatus by viewModel.adminStatus.collectAsStateWithLifecycle()
    val connTestMessage by viewModel.connTestMessage.collectAsStateWithLifecycle()
    val connTestOk by viewModel.connTestOk.collectAsStateWithLifecycle()
    val isTestingConn by viewModel.isTestingConn.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val signTextures = remember(context) { RoadSignTextures(context) }

    LaunchedEffect(hud.globalConfig) {
        signTextures.syncWithConfig(hud.globalConfig)
    }

    DisposableEffect(signTextures) {
        onDispose { signTextures.recycle() }
    }

    var frameTick by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                val dt = if (lastNanos == 0L) 0.016f else (now - lastNanos) / 1_000_000_000f
                lastNanos = now
                viewModel.step(dt)
                frameTick = now
            }
        }
    }

    BackHandler(enabled = hud.phase == ScreenPhase.PLAYING) {
        viewModel.togglePause()
    }
    BackHandler(enabled = hud.phase == ScreenPhase.GAME_OVER || hud.phase == ScreenPhase.GARAGE || hud.phase == ScreenPhase.ADMIN) {
        viewModel.returnToStart()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepCharcoal),
    ) {
        if (hud.phase != ScreenPhase.LOADING) {
            val canvasDesc = stringResource(R.string.cd_game_canvas)
            var dragAccumulator = remember { 0f }
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .semantics { contentDescription = canvasDesc }
                    .testTag("game_3d_canvas")
                    .pointerInput(hud.phase, hud.isPaused) {
                        if (hud.phase != ScreenPhase.PLAYING || hud.isPaused) return@pointerInput
                        detectHorizontalDragGestures(
                            onDragStart = { dragAccumulator = 0f },
                            onHorizontalDrag = { _, dragAmount ->
                                dragAccumulator += dragAmount
                                if (dragAccumulator > 70f) {
                                    viewModel.steerRight()
                                    dragAccumulator = 0f
                                } else if (dragAccumulator < -70f) {
                                    viewModel.steerLeft()
                                    dragAccumulator = 0f
                                }
                            },
                        )
                    },
            ) {
                val ignored = frameTick
                if (ignored >= 0L) {
                    Noakhali3DScene.drawScene(
                        scope = this,
                        cam = viewModel.camera,
                        roadZ = viewModel.roadZ,
                        cngX = viewModel.cngX,
                        cngBounceY = viewModel.cngBounceY,
                        cngZ = viewModel.cngZ,
                        cngYaw = viewModel.cngYaw,
                        cngRoll = viewModel.cngRoll,
                        cngPitch = viewModel.cngPitch,
                        wheelAngle = viewModel.wheelAngle,
                        isBraking = hud.isBraking,
                        isHonking = hud.isHonking,
                        hornWaveProgress = viewModel.hornWaveProgress,
                        timeSec = viewModel.timeSec,
                        trees = viewModel.trees,
                        signs = viewModel.signs,
                        billboards = viewModel.billboards,
                        activeBillboardItems = hud.globalConfig.billboards,
                        poles = viewModel.poles,
                        clouds = viewModel.clouds,
                        traffic = viewModel.traffic,
                        hazards = viewModel.hazards,
                        gasStations = viewModel.gasStations,
                        signTextures = signTextures,
                        equippedOutfitId = hud.equippedOutfit,
                        equippedStickerId = hud.equippedSticker,
                        weatherMode = hud.globalConfig.weatherMode,
                    )
                }
            }
        }

        val scope = rememberCoroutineScope()
        val credentialManager = remember(context) { CredentialManager.create(context) }

        val performSignOut: () -> Unit = {
            if (hud.isGuestMode) {
                viewModel.onSignedOut()
            } else {
                signOutFromFirebase(credentialManager, scope) {
                    viewModel.onSignedOut()
                }
            }
        }

        when {
            hud.phase == ScreenPhase.LOADING -> LoadingOverlay(progress = hud.loadingProgress)
            hud.phase == ScreenPhase.AUTH -> AuthScreenOverlay(
                onGoogleAuthSuccess = viewModel::onGoogleAuthenticated,
                onContinueAsGuest = viewModel::enterGuestMode,
            )
            // Strict Maintenance Gate: only majedbhuya@gmail.com bypasses maintenance mode!
            hud.globalConfig.maintenanceMode && !hud.isSuperAdmin -> SystemGateOverlay(
                isBanned = false,
                message = hud.globalConfig.maintenanceMessage,
                onSignOut = performSignOut,
            )
            // Strict Banned Account Gate
            hud.isBanned && !hud.isSuperAdmin -> SystemGateOverlay(
                isBanned = true,
                message = "আপনার অ্যাকাউন্টটি এডমিন কর্তৃক স্থগিত (Banned) করা হয়েছে।",
                onSignOut = performSignOut,
            )
            hud.phase == ScreenPhase.ADMIN && hud.isSuperAdmin -> SuperAdminPanelOverlay(
                currentConfig = hud.globalConfig,
                adminUsers = adminUsers,
                isLoadingUsers = adminLoadingUsers,
                isSaving = adminSaving,
                statusMessage = adminStatus.first,
                statusIsError = adminStatus.second,
                connectionTestState = connTestMessage,
                connectionTestOk = connTestOk,
                isTestingConnection = isTestingConn,
                onBack = viewModel::returnToStart,
                onSaveConfig = viewModel::saveGlobalConfig,
                onRefreshUsers = viewModel::refreshAdminUsers,
                onTestConnection = viewModel::testFirebaseConnection,
                onAdminUpdateUser = viewModel::adminUpdateUser,
            )
            hud.phase == ScreenPhase.GARAGE -> GarageShopOverlay(
                hud = hud,
                onBack = viewModel::returnToStart,
                onFlipPreviewAngle = viewModel::flipGaragePreviewAngle,
                onBuyOrEquipOutfit = viewModel::buyOrEquipOutfit,
                onBuyOrEquipSticker = viewModel::buyOrEquipSticker,
            )
            hud.phase == ScreenPhase.PLAYING -> PlayingHudOverlay(
                hud = hud,
                onSteerLeft = viewModel::steerLeft,
                onSteerRight = viewModel::steerRight,
                onAccelerateChange = viewModel::setAccelerating,
                onBrakeChange = viewModel::setBraking,
                onHornChange = viewModel::triggerHorn,
                onToggleSound = viewModel::toggleSound,
                onTogglePause = viewModel::togglePause,
                onGoHome = viewModel::returnToStart,
            )
            hud.phase == ScreenPhase.GAME_OVER -> NewspaperGameOverOverlay(
                hud = hud,
                onPlayAgain = viewModel::startGame,
                onGoHome = viewModel::returnToStart,
            )
            else -> StartOverlay(
                hud = hud,
                onToggleSound = viewModel::toggleSound,
                onStartClick = viewModel::startGame,
                onOpenGarage = viewModel::openGarage,
                onOpenAdmin = viewModel::openAdminPanel,
                onSignOut = performSignOut,
            )
        }
    }
}

@Composable
private fun SystemGateOverlay(
    isBanned: Boolean,
    message: String,
    onSignOut: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepCharcoal.copy(alpha = 0.94f))
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 380.dp).fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = SurfaceDark,
            border = BorderStroke(2.dp, if (isBanned) BrakeRed else GoldenYellow),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Icon(
                    imageVector = if (isBanned) Icons.Rounded.Block else Icons.Rounded.Construction,
                    contentDescription = null,
                    tint = if (isBanned) BrakeRed else GoldenYellow,
                    modifier = Modifier.size(56.dp),
                )
                Text(
                    text = if (isBanned) "অ্যাকাউন্ট স্থগিত" else "মেইনটেন্যান্স চলছে",
                    style = MaterialTheme.typography.headlineMedium,
                    color = if (isBanned) BrakeRed else GoldenYellow,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyLarge,
                    color = CrispWhite,
                    textAlign = TextAlign.Center,
                )
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    border = BorderStroke(1.5.dp, GoldenYellow),
                ) {
                    Text("অন্য অ্যাকাউন্টে লগইন করুন", color = GoldenYellowLight)
                }
            }
        }
    }
}

@Composable
private fun LoadingOverlay(progress: Float) {
    val infiniteTransition = rememberInfiniteTransition(label = "logo_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulseScale",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(DeepCharcoal, Color(0xFF0E231B), DeepCharcoal)))
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 420.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Surface(
                modifier = Modifier
                    .size(164.dp)
                    .scale(pulseScale)
                    .shadow(18.dp, RoundedCornerShape(32.dp)),
                shape = RoundedCornerShape(32.dp),
                color = GoldenYellowLogo,
                border = BorderStroke(4.dp, GoldenYellow),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.aai_kicchi_logo),
                    contentDescription = stringResource(R.string.cd_app_logo),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(R.string.game_title_bn),
                    style = MaterialTheme.typography.displayLarge,
                    color = GoldenYellow,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.game_subtitle_bn),
                    style = MaterialTheme.typography.titleMedium,
                    color = CrispWhite,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Column(
                modifier = Modifier.fillMaxWidth(0.78f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(CircleShape)
                        .testTag("loading_progress"),
                    color = GoldenYellow,
                    trackColor = CngGreenDark,
                    strokeCap = StrokeCap.Round,
                )
                Text(
                    text = stringResource(R.string.loading_status_bn),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedMint,
                )
            }
        }
    }
}

@Composable
private fun StartOverlay(
    hud: GameHudState,
    onToggleSound: () -> Unit,
    onStartClick: () -> Unit,
    onOpenGarage: () -> Unit,
    onOpenAdmin: () -> Unit,
    onSignOut: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to DeepCharcoal.copy(alpha = 0.72f),
                        0.32f to Color.Transparent,
                        0.66f to Color.Transparent,
                        1.0f to DeepCharcoal.copy(alpha = 0.92f),
                    ),
                ),
            ),
    ) {
        // Top header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    modifier = Modifier
                        .size(66.dp)
                        .shadow(12.dp, RoundedCornerShape(18.dp)),
                    shape = RoundedCornerShape(18.dp),
                    color = GoldenYellowLogo,
                    border = BorderStroke(2.5.dp, GoldenYellow),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.aai_kicchi_logo),
                        contentDescription = stringResource(R.string.cd_app_logo),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = stringResource(R.string.game_title_bn),
                        style = MaterialTheme.typography.displayMedium.copy(fontSize = 30.sp),
                        color = GoldenYellow,
                    )
                    Surface(
                        color = CngGreenPrimary.copy(alpha = 0.92f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, GoldenYellow.copy(alpha = 0.55f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (hud.isCloudSynced) {
                                Icon(Icons.Rounded.CloudDone, contentDescription = null, tint = GoldenYellow, modifier = Modifier.size(12.dp))
                            }
                            Text(
                                text = when {
                                    hud.isGuestMode -> stringResource(R.string.guest_mode_badge)
                                    hud.isCloudSynced -> stringResource(R.string.cloud_synced_badge)
                                    else -> stringResource(R.string.game_subtitle_bn)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = CrispWhite,
                            )
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(
                    onClick = onToggleSound,
                    modifier = Modifier.testTag("sound_toggle_start"),
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = DeepCharcoal.copy(alpha = 0.78f),
                        contentColor = if (hud.isSoundEnabled) GoldenYellow else MutedMint,
                    ),
                ) {
                    Icon(
                        imageVector = if (hud.isSoundEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                        contentDescription = stringResource(R.string.cd_sound_toggle),
                    )
                }
                IconButton(
                    onClick = onSignOut,
                    modifier = Modifier.testTag("logout_button"),
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = DeepCharcoal.copy(alpha = 0.78f),
                        contentColor = CrispWhite,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = stringResource(R.string.btn_logout),
                    )
                }
            }
        }

        // Bottom Action Card
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = DeepCharcoal.copy(alpha = 0.88f),
                border = BorderStroke(1.5.dp, GoldenYellow.copy(alpha = 0.45f)),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        color = CngGreenDark.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, GoldenYellow.copy(alpha = 0.65f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = GoldenYellow, modifier = Modifier.size(18.dp))
                            Text(
                                text = "${stringResource(R.string.hud_wallet_prefix)} ${RoadConfig.toBengaliDigits(hud.totalWalletTaka)}",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = GoldenYellowLight,
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RouteChip(text = hud.globalConfig.landmarkSonapur)
                        RouteChip(text = hud.globalConfig.landmarkNoakhali, highlight = true)
                    }

                    // Live Admin Scrolling Notice Marquee Banner
                    if (hud.globalConfig.noticeText.isNotBlank()) {
                        Surface(
                            color = GoldenYellow.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, GoldenYellow.copy(alpha = 0.7f)),
                            modifier = Modifier.fillMaxWidth().testTag("scrolling_notice_banner"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Rounded.Campaign, contentDescription = null, tint = GoldenYellow, modifier = Modifier.size(16.dp))
                                Text(
                                    text = hud.globalConfig.noticeText,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = GoldenYellowLight,
                                    maxLines = 1,
                                    modifier = Modifier.weight(1f).basicMarquee(),
                                )
                            }
                        }
                    }

                    Button(
                        onClick = onStartClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("start_game_button"),
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CngGreenPrimary, contentColor = CrispWhite),
                        border = BorderStroke(2.dp, GoldenYellow),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 8.dp),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = GoldenYellow, modifier = Modifier.size(28.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = stringResource(R.string.btn_start_game), style = MaterialTheme.typography.titleLarge, color = CrispWhite)
                    }

                    OutlinedButton(
                        onClick = onOpenGarage,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("garage_shop_button"),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.5.dp, GoldenYellow),
                    ) {
                        Icon(Icons.Rounded.Build, contentDescription = null, tint = GoldenYellow, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = stringResource(R.string.btn_garage_shop), style = MaterialTheme.typography.titleMedium, color = GoldenYellowLight)
                    }

                    // STRICTLY VISIBLE ONLY WHEN user.email === "majedbhuya@gmail.com"
                    if (hud.isSuperAdmin) {
                        Button(
                            onClick = onOpenAdmin,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("super_admin_panel_button"),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = GoldenYellow, contentColor = DeepCharcoal),
                            border = BorderStroke(2.dp, CrispWhite),
                            elevation = ButtonDefaults.buttonElevation(defaultElevation = 10.dp),
                        ) {
                            Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = DeepCharcoal, modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "সুপার এডমিন প্যানেল",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = DeepCharcoal,
                            )
                        }
                    }

                    Text(
                        text = stringResource(R.string.hud_virtual_currency_note),
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedMint,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun RouteChip(text: String, highlight: Boolean = false) {
    Surface(
        color = if (highlight) GoldenYellow.copy(alpha = 0.18f) else CngGreenDark.copy(alpha = 0.72f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, if (highlight) GoldenYellow else CngGreenLight.copy(alpha = 0.65f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Signpost,
                contentDescription = null,
                tint = if (highlight) GoldenYellow else CngGreenVibrant,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = if (highlight) GoldenYellowLight else CrispWhite,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun PlayingHudOverlay(
    hud: GameHudState,
    onSteerLeft: () -> Unit,
    onSteerRight: () -> Unit,
    onAccelerateChange: (Boolean) -> Unit,
    onBrakeChange: (Boolean) -> Unit,
    onHornChange: (Boolean) -> Unit,
    onToggleSound: () -> Unit,
    onTogglePause: () -> Unit,
    onGoHome: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val gasPulse = rememberInfiniteTransition(label = "gas_low")
    val lowAlpha by gasPulse.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(420), RepeatMode.Reverse),
        label = "lowGasAlpha",
    )

    Box(modifier = Modifier.fillMaxSize()) {
        // TOP HUD: Wallet, Virtual note, Speed, Distance, Gas Meter, Sound & Pause
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Live wallet badge: "মোট টাকা: ৳ [amount]"
                Surface(
                    color = DeepCharcoal.copy(alpha = 0.86f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.5.dp, GoldenYellow),
                    modifier = Modifier.testTag("wallet_hud_pill"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccountBalanceWallet,
                            contentDescription = null,
                            tint = GoldenYellow,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "${stringResource(R.string.hud_wallet_prefix)} ${RoadConfig.toBengaliDigits(hud.totalWalletTaka)}",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = GoldenYellowLight,
                        )
                    }
                }

                // Speed & Distance compact pills + controls
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onToggleSound,
                        modifier = Modifier.testTag("sound_toggle_hud"),
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = DeepCharcoal.copy(alpha = 0.80f),
                            contentColor = if (hud.isSoundEnabled) GoldenYellow else MutedMint,
                        ),
                    ) {
                        Icon(
                            imageVector = if (hud.isSoundEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                            contentDescription = stringResource(R.string.cd_sound_toggle),
                        )
                    }
                    IconButton(
                        onClick = onTogglePause,
                        modifier = Modifier.testTag("pause_button"),
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = DeepCharcoal.copy(alpha = 0.80f),
                            contentColor = CrispWhite,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Pause,
                            contentDescription = stringResource(R.string.cd_pause),
                        )
                    }
                }
            }

            // Virtual currency disclaimer micro-note
            Surface(
                color = DeepCharcoal.copy(alpha = 0.68f),
                shape = RoundedCornerShape(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.hud_virtual_currency_note),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MutedMint,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }

            // Second HUD row: Speed | Distance | CNG Gas Meter bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HudMetricPill(
                    icon = Icons.Rounded.Speed,
                    value = RoadConfig.toBengaliDigits(hud.speedKmh),
                    unit = stringResource(R.string.hud_speed_unit),
                    accent = GoldenYellow,
                )
                HudMetricPill(
                    icon = null,
                    value = RoadConfig.toBengaliDigits(hud.distanceMeters),
                    unit = "মি.",
                    accent = CngGreenVibrant,
                )

                // CNG Gas Meter Bar
                val gasColor = when {
                    hud.gasLevel <= 0.25f -> BrakeRed.copy(alpha = lowAlpha)
                    hud.gasLevel <= 0.50f -> GoldenYellow
                    else -> CngGreenVibrant
                }
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("gas_meter_bar"),
                    color = DeepCharcoal.copy(alpha = 0.84f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.5.dp, gasColor.copy(alpha = 0.8f)),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocalGasStation,
                                    contentDescription = null,
                                    tint = gasColor,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = stringResource(R.string.hud_gas_label),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = CrispWhite,
                                )
                            }
                            Text(
                                text = "${RoadConfig.toBengaliDigits((hud.gasLevel * 100).toInt())}%",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 10.sp,
                                ),
                                color = gasColor,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { hud.gasLevel },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(CircleShape),
                            color = gasColor,
                            trackColor = SurfaceOutline,
                            strokeCap = StrokeCap.Round,
                        )
                    }
                }
            }

            // Funny Noakhali Dialogue Popup ("ওবা! বাপের রাস্তা পাইছস নি?" / "গ্যাস শেষ! ঠেল এবার...")
            AnimatedVisibility(
                visible = hud.activeDialogue != null,
                enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
            ) {
                val dlg = hud.activeDialogue
                if (dlg != null) {
                    val bgColor = when (dlg.tone) {
                        DialogueTone.HUMOR -> GoldenYellow
                        DialogueTone.WARNING -> BrakeRed
                        DialogueTone.REFILL -> CngGreenPrimary
                        DialogueTone.PUMP_HINT -> CngGreenDark
                    }
                    val fgColor = when (dlg.tone) {
                        DialogueTone.HUMOR -> DeepCharcoal
                        else -> CrispWhite
                    }
                    Surface(
                        color = bgColor,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(2.dp, if (dlg.tone == DialogueTone.HUMOR) DeepCharcoal else GoldenYellow),
                        shadowElevation = 10.dp,
                        modifier = Modifier.testTag("dialogue_popup"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = dlg.message,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = fgColor,
                            )
                            if (dlg.bonusText != null) {
                                Surface(
                                    color = if (dlg.tone == DialogueTone.HUMOR) CngGreenPrimary else GoldenYellow,
                                    shape = RoundedCornerShape(8.dp),
                                ) {
                                    Text(
                                        text = dlg.bonusText,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                        color = if (dlg.tone == DialogueTone.HUMOR) CrispWhite else DeepCharcoal,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Roadside signboard announcement toast
            AnimatedVisibility(
                visible = hud.activeSignBanner != null && hud.activeDialogue == null,
                enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
            ) {
                val sign = hud.activeSignBanner ?: SignKind.MAIJDEE_COURT
                Surface(
                    color = if (sign.isGoldenBanner) CngGreenPrimary else DeepCharcoal.copy(alpha = 0.90f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(2.dp, GoldenYellow),
                    shadowElevation = 8.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Rounded.Signpost, contentDescription = null, tint = GoldenYellow, modifier = Modifier.size(16.dp))
                        Text(
                            text = hud.activeSignBannerText ?: sign.titleBn,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (sign.isGoldenBanner) GoldenYellowLight else CrispWhite,
                        )
                    }
                }
            }

            // Visual horn popup ("পিঁপ-পিঁপ!")
            AnimatedVisibility(visible = hud.isHonking, enter = fadeIn(tween(80)), exit = fadeOut(tween(200))) {
                Surface(
                    color = GoldenYellow,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(2.dp, DeepCharcoal),
                ) {
                    Text(
                        text = stringResource(R.string.horn_sfx_text),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = DeepCharcoal,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp),
                    )
                }
            }
        }

        // BOTTOM RESPONSIVE TOUCH CONTROLS
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .widthIn(max = 760.dp)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 12.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TapSteerButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    label = stringResource(R.string.btn_left),
                    contentDesc = stringResource(R.string.cd_steer_left),
                    testTag = "btn_steer_left",
                    onTap = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSteerLeft()
                    },
                )
                TapSteerButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowForward,
                    label = stringResource(R.string.btn_right),
                    contentDesc = stringResource(R.string.cd_steer_right),
                    testTag = "btn_steer_right",
                    onTap = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSteerRight()
                    },
                )
            }

            HoldCircleHornButton(
                label = stringResource(R.string.btn_horn),
                contentDesc = stringResource(R.string.cd_horn),
                isPressed = hud.isHonking,
                onPressChange = { pressed ->
                    if (pressed) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onHornChange(pressed)
                },
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
                HoldPedalButton(
                    label = stringResource(R.string.btn_brake),
                    contentDesc = stringResource(R.string.cd_brake),
                    testTag = "btn_brake",
                    activeColor = BrakeRed,
                    idleColor = BrakeRedDark.copy(alpha = 0.88f),
                    borderColor = Color(0xFFFF7A7E),
                    icon = Icons.Rounded.Warning,
                    isActive = hud.isBraking,
                    heightDp = 64,
                    onPressChange = { pressed ->
                        if (pressed) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onBrakeChange(pressed)
                    },
                )
                HoldPedalButton(
                    label = stringResource(R.string.btn_accelerate),
                    contentDesc = stringResource(R.string.cd_accelerate),
                    testTag = "btn_accelerate",
                    activeColor = CngGreenVibrant,
                    idleColor = CngGreenPrimary.copy(alpha = 0.92f),
                    borderColor = GoldenYellow,
                    icon = Icons.Rounded.Speed,
                    isActive = hud.isAccelerating,
                    heightDp = 78,
                    onPressChange = { pressed ->
                        if (pressed) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onAccelerateChange(pressed)
                    },
                )
            }
        }

        // Pause Modal Overlay
        if (hud.isPaused) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(DeepCharcoal.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    modifier = Modifier
                        .widthIn(max = 320.dp)
                        .fillMaxWidth(0.86f),
                    shape = RoundedCornerShape(24.dp),
                    color = SurfaceDark,
                    border = BorderStroke(2.dp, GoldenYellow),
                    shadowElevation = 16.dp,
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.paused_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = GoldenYellow,
                        )
                        Text(
                            text = "${RoadConfig.toBengaliDigits(hud.distanceMeters)} ${stringResource(R.string.hud_distance_unit)}  •  ৳${RoadConfig.toBengaliDigits(hud.runTaka)}",
                            style = MaterialTheme.typography.titleMedium,
                            color = CrispWhite,
                        )
                        Button(
                            onClick = onTogglePause,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("btn_resume"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CngGreenPrimary,
                                contentColor = CrispWhite,
                            ),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = GoldenYellow)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.btn_resume), style = MaterialTheme.typography.labelLarge)
                        }
                        OutlinedButton(
                            onClick = onGoHome,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("btn_home"),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.5.dp, GoldenYellow.copy(alpha = 0.7f)),
                        ) {
                            Icon(Icons.Rounded.Home, contentDescription = null, tint = GoldenYellow)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.btn_home), style = MaterialTheme.typography.labelLarge, color = CrispWhite)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HudMetricPill(
    icon: ImageVector?,
    value: String,
    unit: String,
    accent: Color,
) {
    Surface(
        color = DeepCharcoal.copy(alpha = 0.82f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.65f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (icon != null) {
                Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold, fontSize = 15.sp),
                color = CrispWhite,
            )
            Text(
                text = unit,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = accent,
            )
        }
    }
}

@Composable
private fun TapSteerButton(
    icon: ImageVector,
    label: String,
    contentDesc: String,
    testTag: String,
    onTap: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    Surface(
        onClick = onTap,
        interactionSource = interactionSource,
        modifier = Modifier
            .size(66.dp)
            .scale(if (pressed) 0.92f else 1f)
            .semantics { contentDescription = contentDesc }
            .testTag(testTag),
        shape = RoundedCornerShape(20.dp),
        color = if (pressed) CngGreenLight else DeepCharcoal.copy(alpha = 0.84f),
        border = BorderStroke(2.dp, if (pressed) GoldenYellow else CngGreenVibrant.copy(alpha = 0.8f)),
        shadowElevation = 6.dp,
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = if (pressed) DeepCharcoal else GoldenYellow, modifier = Modifier.size(26.dp))
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = if (pressed) DeepCharcoal else CrispWhite, fontSize = 11.sp)
        }
    }
}

@Composable
private fun HoldCircleHornButton(
    label: String,
    contentDesc: String,
    isPressed: Boolean,
    onPressChange: (Boolean) -> Unit,
) {
    Surface(
        modifier = Modifier
            .size(64.dp)
            .scale(if (isPressed) 0.90f else 1f)
            .border(3.dp, if (isPressed) CrispWhite else DeepCharcoal, CircleShape)
            .semantics { contentDescription = contentDesc }
            .testTag("btn_horn")
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    var wasPressed = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val nowPressed = event.changes.any { it.pressed }
                        if (nowPressed != wasPressed) {
                            wasPressed = nowPressed
                            onPressChange(nowPressed)
                        }
                    }
                }
            },
        shape = CircleShape,
        color = if (isPressed) GoldenYellowLight else GoldenYellow,
        shadowElevation = if (isPressed) 2.dp else 8.dp,
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(imageVector = Icons.Rounded.Campaign, contentDescription = null, tint = DeepCharcoal, modifier = Modifier.size(24.dp))
            Text(text = label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold), color = DeepCharcoal)
        }
    }
}

@Composable
private fun HoldPedalButton(
    label: String,
    contentDesc: String,
    testTag: String,
    activeColor: Color,
    idleColor: Color,
    borderColor: Color,
    icon: ImageVector,
    isActive: Boolean,
    heightDp: Int,
    onPressChange: (Boolean) -> Unit,
) {
    Surface(
        modifier = Modifier
            .size(width = 66.dp, height = heightDp.dp)
            .scale(if (isActive) 0.93f else 1f)
            .semantics { contentDescription = contentDesc }
            .testTag(testTag)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    var wasPressed = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val nowPressed = event.changes.any { it.pressed }
                        if (nowPressed != wasPressed) {
                            wasPressed = nowPressed
                            onPressChange(nowPressed)
                        }
                    }
                }
            },
        shape = RoundedCornerShape(18.dp),
        color = if (isActive) activeColor else idleColor,
        border = BorderStroke(2.dp, borderColor),
        shadowElevation = if (isActive) 2.dp else 6.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = if (isActive && activeColor == CngGreenVibrant) DeepCharcoal else CrispWhite, modifier = Modifier.size(22.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = if (isActive && activeColor == CngGreenVibrant) DeepCharcoal else CrispWhite,
                maxLines = 1,
            )
        }
    }
}
