package com.example.game

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CngStickerItem
import com.example.data.CustomizationCatalog
import com.example.data.DriverOutfitItem
import com.example.data.GlobalConfigRepository
import com.example.data.GlobalGameConfig
import com.example.data.UserProfile
import com.example.data.UserProfileRepository
import com.example.data.isSuperAdminAccount
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Live 3D simulation engine for "আঁই কিচ্ছি" (Aai Kicchi).
 * Handles Firebase Google Sign-In cloud sync (`users/{uid}`), Guest demo mode,
 * Garage & Shop outfits/stickers, traffic, collisions, CNG gas refill, and virtual টাকা wallet.
 */
class GameViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val profileRepository = UserProfileRepository(application)
    private val configRepository = GlobalConfigRepository(application)

    private val _adminUsers = MutableStateFlow<List<UserProfile>>(emptyList())
    val adminUsers: StateFlow<List<UserProfile>> = _adminUsers.asStateFlow()
    private val _adminLoadingUsers = MutableStateFlow(false)
    val adminLoadingUsers: StateFlow<Boolean> = _adminLoadingUsers.asStateFlow()
    private val _adminSaving = MutableStateFlow(false)
    val adminSaving: StateFlow<Boolean> = _adminSaving.asStateFlow()
    private val _adminStatus = MutableStateFlow<Pair<String?, Boolean>>(null to false)
    val adminStatus: StateFlow<Pair<String?, Boolean>> = _adminStatus.asStateFlow()
    private val _connTestMessage = MutableStateFlow<String?>(null)
    val connTestMessage: StateFlow<String?> = _connTestMessage.asStateFlow()
    private val _connTestOk = MutableStateFlow<Boolean?>(null)
    val connTestOk: StateFlow<Boolean?> = _connTestOk.asStateFlow()
    private val _isTestingConn = MutableStateFlow(false)
    val isTestingConn: StateFlow<Boolean> = _isTestingConn.asStateFlow()

    private var savedWalletBase: Int = prefs.getInt(KEY_WALLET_TAKA, 0)
    private var unlockedOutfits: Set<String> =
        prefs.getStringSet(KEY_UNLOCKED_OUTFITS, null)?.toSet()
            ?.takeIf { it.isNotEmpty() } ?: setOf(CustomizationCatalog.DEFAULT_OUTFIT_ID)
    private var equippedOutfit: String =
        prefs.getString(KEY_EQUIPPED_OUTFIT, CustomizationCatalog.DEFAULT_OUTFIT_ID)
            ?.takeIf { it in unlockedOutfits } ?: CustomizationCatalog.DEFAULT_OUTFIT_ID
    private var unlockedStickers: Set<String> =
        prefs.getStringSet(KEY_UNLOCKED_STICKERS, null)?.toSet()
            ?.takeIf { it.isNotEmpty() } ?: setOf(CustomizationCatalog.DEFAULT_STICKER_ID)
    private var equippedSticker: String =
        prefs.getString(KEY_EQUIPPED_STICKER, CustomizationCatalog.DEFAULT_STICKER_ID)
            ?.takeIf { it in unlockedStickers } ?: CustomizationCatalog.DEFAULT_STICKER_ID
    private var isGuestMode = false
    private var isCloudSynced = false

    private val _hudState = MutableStateFlow(
        GameHudState(
            totalWalletTaka = savedWalletBase,
            unlockedOutfits = unlockedOutfits,
            equippedOutfit = equippedOutfit,
            unlockedStickers = unlockedStickers,
            equippedSticker = equippedSticker,
        ),
    )
    val hudState: StateFlow<GameHudState> = _hudState.asStateFlow()

    val audio = GameAudio()
    val camera = Camera3D()

    // High-frequency 3D simulation properties read directly in Canvas DrawScope
    var timeSec: Float = 0f
        private set
    var roadZ: Float = 0f
        private set
    var cngX: Float = 0f
        private set
    var cngBounceY: Float = 0f
        private set
    var cngZ: Float = 0f
        private set
    var cngYaw: Float = -2.56f
        private set
    var cngRoll: Float = 0f
        private set
    var cngPitch: Float = 0f
        private set
    var wheelAngle: Float = 0f
        private set
    var speedKmh: Float = 0f
        private set
    var hornWaveProgress: Float = 0f
        private set

    private var garageShowRearView = false
    private var bounceVelY: Float = 0f
    private var screenShakeAmount: Float = 0f
    private var targetLane: Int = 1
    private var isAcceleratingInput = false
    private var isBrakingInput = false
    private var isHonkingInput = false
    private var lastHudSyncSec = 0f
    private var bannerClearAtSec = -1f
    private var dialogueClearAtSec = -1f
    private var dialogueToken = 0
    private var nextSignIndex = 0
    private var nextEntityId = 1
    private var nextTrafficSpawnZ = 42f
    private var nextHazardSpawnZ = 56f
    private var nextPumpMilestoneMeters = RoadConfig.GAS_PUMP_INTERVAL_METERS

    private var gasLevel: Float = 1f
    private var nearMissCount: Int = 0
    private var nearMissBonusTaka: Int = 0
    private var isEndingRun = false
    private var outOfGasTriggered = false
    private var lastRunTakaCommitted = 0

    private val rng = Random(42)

    val trees: MutableList<TreeProp> = mutableListOf()
    val signs: MutableList<SignProp> = mutableListOf()
    val billboards: MutableList<BillboardProp> = mutableListOf()
    val poles: MutableList<PoleProp> = mutableListOf()
    val traffic: MutableList<TrafficVehicle> = mutableListOf()
    val hazards: MutableList<RoadHazard> = mutableListOf()
    val gasStations: MutableList<GasStationProp> = mutableListOf()
    val clouds: List<CloudProp> = listOf(
        CloudProp(x = 0.15f, y = 0.25f, scale = 1.15f, speed = 0.012f),
        CloudProp(x = 0.52f, y = 0.18f, scale = 0.90f, speed = 0.008f),
        CloudProp(x = 0.88f, y = 0.30f, scale = 1.35f, speed = 0.016f),
        CloudProp(x = 1.18f, y = 0.22f, scale = 0.78f, speed = 0.010f),
    )

    init {
        populateInitialWorld()
        observeGlobalConfig()
        startLoadingSequence()
    }

    private fun observeGlobalConfig() {
        viewModelScope.launch {
            configRepository.observeGlobalConfig().collect { cfg ->
                _hudState.update { it.copy(globalConfig = cfg) }
            }
        }
    }

    private fun startLoadingSequence() {
        viewModelScope.launch {
            val steps = 24
            for (i in 1..steps) {
                delay(36L)
                _hudState.update { it.copy(loadingProgress = i.toFloat() / steps) }
            }
            delay(80L)
            val user = try {
                Firebase.auth.currentUser
            } catch (_: Throwable) {
                null
            }
            if (user != null) {
                onGoogleAuthenticated()
            } else {
                _hudState.update { it.copy(phase = ScreenPhase.AUTH, loadingProgress = 1f) }
            }
        }
    }

    fun onGoogleAuthenticated() {
        isGuestMode = false
        val user = try {
            Firebase.auth.currentUser
        } catch (_: Throwable) {
            null
        }
        val name = user?.displayName?.takeIf { it.isNotBlank() } ?: user?.email
        val email = user?.email
        val superAdmin = isSuperAdminAccount(email, user?.isEmailVerified == true)
        _hudState.update {
            it.copy(
                phase = ScreenPhase.START,
                loadingProgress = 1f,
                isGuestMode = false,
                signedInName = name,
                signedInEmail = email,
                isSuperAdmin = superAdmin,
                isBanned = false,
            )
        }
        viewModelScope.launch {
            profileRepository.loadOrCreateProfile(name, email).onSuccess { profile ->
                savedWalletBase = profile.takaBalance.toInt()
                unlockedOutfits = profile.unlockedOutfits.toSet()
                equippedOutfit = profile.equippedOutfit
                unlockedStickers = profile.unlockedStickers.toSet()
                equippedSticker = profile.equippedSticker
                isCloudSynced = true
                persistLocalPrefs()
                _hudState.update {
                    it.copy(
                        totalWalletTaka = savedWalletBase,
                        unlockedOutfits = unlockedOutfits,
                        equippedOutfit = equippedOutfit,
                        unlockedStickers = unlockedStickers,
                        equippedSticker = equippedSticker,
                        isCloudSynced = true,
                        isBanned = !superAdmin && profile.isBanned,
                    )
                }
            }
        }
    }

    fun enterGuestMode() {
        isGuestMode = true
        isCloudSynced = false
        savedWalletBase = prefs.getInt(KEY_WALLET_TAKA, 0)
        _hudState.update {
            it.copy(
                phase = ScreenPhase.START,
                loadingProgress = 1f,
                isGuestMode = true,
                signedInName = null,
                signedInEmail = null,
                isSuperAdmin = false,
                isBanned = false,
                isCloudSynced = false,
                totalWalletTaka = savedWalletBase,
                unlockedOutfits = unlockedOutfits,
                equippedOutfit = equippedOutfit,
                unlockedStickers = unlockedStickers,
                equippedSticker = equippedSticker,
            )
        }
    }

    fun onSignedOut() {
        isGuestMode = false
        isCloudSynced = false
        audio.stopEngine()
        _adminUsers.value = emptyList()
        _hudState.update {
            it.copy(
                phase = ScreenPhase.AUTH,
                isGuestMode = false,
                signedInName = null,
                signedInEmail = null,
                isSuperAdmin = false,
                isBanned = false,
                isCloudSynced = false,
                shopMessage = null,
            )
        }
    }

    fun openAdminPanel() {
        if (!_hudState.value.isSuperAdmin) return
        _adminStatus.value = null to false
        _hudState.update { it.copy(phase = ScreenPhase.ADMIN) }
        refreshAdminUsers()
    }

    fun saveGlobalConfig(next: GlobalGameConfig) {
        if (!_hudState.value.isSuperAdmin) return
        _adminSaving.value = true
        _adminStatus.value = null to false
        viewModelScope.launch {
            val res = configRepository.saveGlobalConfig(next)
            _adminSaving.value = false
            if (res.isSuccess) {
                _hudState.update { it.copy(globalConfig = next) }
                _adminStatus.value = "সব পরিবর্তন লাইভ সেভ হয়েছে!" to false
            } else {
                _adminStatus.value = (res.exceptionOrNull()?.localizedMessage ?: "সেভ করতে সমস্যা হয়েছে") to true
            }
        }
    }

    fun refreshAdminUsers() {
        if (!_hudState.value.isSuperAdmin) return
        _adminLoadingUsers.value = true
        viewModelScope.launch {
            val res = profileRepository.listAllUsersForAdmin()
            _adminLoadingUsers.value = false
            res.onSuccess { list ->
                _adminUsers.value = list
            }.onFailure { err ->
                _adminStatus.value = (err.localizedMessage ?: "প্লেয়ার লিস্ট লোড হয়নি") to true
            }
        }
    }

    fun adminUpdateUser(
        targetUid: String,
        newBalance: Int?,
        unlockOutfits: List<String>?,
        unlockStickers: List<String>?,
        isBanned: Boolean?,
    ) {
        if (!_hudState.value.isSuperAdmin) return
        viewModelScope.launch {
            val res = profileRepository.adminUpdateUser(targetUid, newBalance, unlockOutfits, unlockStickers, isBanned)
            if (res.isSuccess) {
                _adminStatus.value = "প্লেয়ার অ্যাকাউন্ট আপডেট হয়েছে!" to false
                refreshAdminUsers()
            } else {
                _adminStatus.value = (res.exceptionOrNull()?.localizedMessage ?: "আপডেট ব্যর্থ হয়েছে") to true
            }
        }
    }

    fun testFirebaseConnection() {
        if (!_hudState.value.isSuperAdmin) return
        _isTestingConn.value = true
        _connTestMessage.value = null
        _connTestOk.value = null
        viewModelScope.launch {
            val res = configRepository.testConnection()
            _isTestingConn.value = false
            res.onSuccess { ms ->
                _connTestOk.value = true
                _connTestMessage.value = "Firestore সংযোগ সফল! রেসপন্স সময়: ${RoadConfig.toBengaliDigits(ms.toInt())} ms"
            }.onFailure { err ->
                _connTestOk.value = false
                _connTestMessage.value = "সংযোগ ব্যর্থ: ${err.localizedMessage ?: "ইন্টারনেট বা রুলস চেক করুন"}"
            }
        }
    }

    fun openGarage() {
        garageShowRearView = false
        _hudState.update { it.copy(phase = ScreenPhase.GARAGE, shopMessage = null) }
    }

    fun flipGaragePreviewAngle() {
        garageShowRearView = !garageShowRearView
    }

    fun buyOrEquipOutfit(item: DriverOutfitItem) {
        if (item.id in unlockedOutfits) {
            equippedOutfit = item.id
            saveAllProgress()
            _hudState.update {
                it.copy(
                    equippedOutfit = equippedOutfit,
                    shopMessage = "সিলেক্ট হয়েছে: ${item.titleBn}",
                    shopMessageIsError = false,
                )
            }
            audio.playLaneShift()
            return
        }
        if (savedWalletBase < item.priceTaka) {
            _hudState.update {
                it.copy(
                    shopMessage = "পর্যাপ্ত টাকা নেই! আরও ড্রাইভ করে টাকা আয় করুন।",
                    shopMessageIsError = true,
                )
            }
            return
        }
        savedWalletBase -= item.priceTaka
        unlockedOutfits = unlockedOutfits + item.id
        equippedOutfit = item.id
        saveAllProgress()
        audio.playGasRefill()
        garageShowRearView = false
        _hudState.update {
            it.copy(
                totalWalletTaka = savedWalletBase,
                unlockedOutfits = unlockedOutfits,
                equippedOutfit = equippedOutfit,
                shopMessage = "কেনা সম্পন্ন: ${item.titleBn}!",
                shopMessageIsError = false,
            )
        }
    }

    fun buyOrEquipSticker(item: CngStickerItem) {
        if (item.id in unlockedStickers) {
            equippedSticker = item.id
            saveAllProgress()
            garageShowRearView = true
            _hudState.update {
                it.copy(
                    equippedSticker = equippedSticker,
                    shopMessage = "স্টিকার লাগানো হয়েছে: ${item.titleBn}",
                    shopMessageIsError = false,
                )
            }
            audio.playLaneShift()
            return
        }
        if (savedWalletBase < item.priceTaka) {
            _hudState.update {
                it.copy(
                    shopMessage = "পর্যাপ্ত টাকা নেই! আরও ড্রাইভ করে টাকা আয় করুন।",
                    shopMessageIsError = true,
                )
            }
            return
        }
        savedWalletBase -= item.priceTaka
        unlockedStickers = unlockedStickers + item.id
        equippedSticker = item.id
        saveAllProgress()
        audio.playGasRefill()
        garageShowRearView = true
        _hudState.update {
            it.copy(
                totalWalletTaka = savedWalletBase,
                unlockedStickers = unlockedStickers,
                equippedSticker = equippedSticker,
                shopMessage = "কেনা সম্পন্ন: ${item.titleBn}!",
                shopMessageIsError = false,
            )
        }
    }

    private fun persistLocalPrefs() {
        prefs.edit()
            .putInt(KEY_WALLET_TAKA, savedWalletBase)
            .putStringSet(KEY_UNLOCKED_OUTFITS, unlockedOutfits)
            .putString(KEY_EQUIPPED_OUTFIT, equippedOutfit)
            .putStringSet(KEY_UNLOCKED_STICKERS, unlockedStickers)
            .putString(KEY_EQUIPPED_STICKER, equippedSticker)
            .apply()
    }

    private fun saveAllProgress() {
        persistLocalPrefs()
        val hasUser = try {
            Firebase.auth.currentUser != null
        } catch (_: Throwable) {
            false
        }
        if (!isGuestMode && hasUser) {
            val bal = savedWalletBase
            val uOut = unlockedOutfits
            val eqOut = equippedOutfit
            val uStk = unlockedStickers
            val eqStk = equippedSticker
            viewModelScope.launch {
                val res = profileRepository.saveProgress(bal, uOut, eqOut, uStk, eqStk)
                if (res.isSuccess) {
                    isCloudSynced = true
                    _hudState.update { it.copy(isCloudSynced = true) }
                }
            }
        }
    }

    private fun populateInitialWorld() {
        trees.clear()
        signs.clear()
        poles.clear()
        traffic.clear()
        hazards.clear()
        gasStations.clear()

        val roadHalf = RoadConfig.ROAD_HALF_WIDTH + RoadConfig.SHOULDER_WIDTH
        var tz = -6f
        while (tz < RoadConfig.DRAW_DISTANCE + 30f) {
            listOf(-1, 1).forEach { side ->
                val isCoconut = rng.nextFloat() < 0.56f
                val offsetX = roadHalf + 3.2f + rng.nextFloat() * 14f
                trees.add(
                    TreeProp(
                        z = tz + rng.nextFloat() * 5f,
                        x = side * offsetX,
                        kind = if (isCoconut) TreeKind.COCONUT else TreeKind.BETEL_NUT,
                        height = if (isCoconut) 7.5f + rng.nextFloat() * 3.8f else 6.8f + rng.nextFloat() * 3.2f,
                        swayPhase = rng.nextFloat() * 6.28f,
                        leanAngle = (if (side < 0) 1f else -1f) * (0.35f + rng.nextFloat() * 0.55f),
                    ),
                )
            }
            tz += 9.5f
        }

        var pz = 0f
        while (pz < RoadConfig.DRAW_DISTANCE + 36f) {
            poles.add(PoleProp(z = pz, side = -1))
            poles.add(PoleProp(z = pz + 12f, side = 1))
            pz += 24f
        }

        nextSignIndex = 0
        listOf(34f, 92f, 152f, 212f).forEach { sz ->
            signs.add(createNextSign(sz))
        }

        billboards.clear()
        listOf(62f, 128f, 194f).forEachIndexed { i, bz ->
            billboards.add(BillboardProp(z = bz, side = if (i % 2 == 0) 1 else -1, slotIndex = i))
        }
    }

    private fun createNextSign(z: Float): SignProp {
        val kind = SignKind.entries[nextSignIndex % SignKind.entries.size]
        val side = when (kind) {
            SignKind.MAIJDEE_COURT -> 0
            SignKind.SONAPUR_BUS_STAND -> 1
            SignKind.NOAKHALI_DIVISION -> -1
        }
        nextSignIndex++
        return SignProp(z = z, side = side, kind = kind)
    }

    fun startGame() {
        resetRideState()
        // Seed initial visible traffic down the highway immediately so action feels alive
        spawnInitialTraffic()
        _hudState.update {
            it.copy(
                phase = ScreenPhase.PLAYING,
                isPaused = false,
                speedKmh = speedKmh.toInt(),
                distanceMeters = 0,
                currentLane = 1,
                gasLevel = 1f,
                runTaka = 0,
                totalWalletTaka = savedWalletBase,
                nearMissCount = 0,
                nextPumpMeters = nextPumpMilestoneMeters,
                activeSignBanner = null,
                activeDialogue = null,
            )
        }
    }

    fun returnToStart() {
        commitRunEarnings()
        audio.stopEngine()
        isAcceleratingInput = false
        isBrakingInput = false
        isHonkingInput = false
        isEndingRun = false
        outOfGasTriggered = false
        hornWaveProgress = 0f
        traffic.clear()
        hazards.clear()
        gasStations.clear()
        _hudState.update {
            it.copy(
                phase = ScreenPhase.START,
                isPaused = false,
                isAccelerating = false,
                isBraking = false,
                isHonking = false,
                activeSignBanner = null,
                activeSignBannerText = null,
                activeDialogue = null,
                totalWalletTaka = savedWalletBase,
            )
        }
    }

    fun togglePause() {
        if (_hudState.value.phase != ScreenPhase.PLAYING || isEndingRun) return
        val nextPaused = !_hudState.value.isPaused
        if (nextPaused) {
            isAcceleratingInput = false
            isBrakingInput = false
            audio.stopEngine()
        }
        _hudState.update {
            it.copy(
                isPaused = nextPaused,
                isAccelerating = false,
                isBraking = false,
            )
        }
    }

    fun toggleSound() {
        val next = !_hudState.value.isSoundEnabled
        audio.isEnabled = next
        _hudState.update { it.copy(isSoundEnabled = next) }
    }

    fun steerLeft() {
        if (_hudState.value.phase != ScreenPhase.PLAYING || _hudState.value.isPaused || isEndingRun) return
        if (targetLane > 0) {
            targetLane--
            audio.playLaneShift()
            _hudState.update { it.copy(currentLane = targetLane) }
        }
    }

    fun steerRight() {
        if (_hudState.value.phase != ScreenPhase.PLAYING || _hudState.value.isPaused || isEndingRun) return
        if (targetLane < 2) {
            targetLane++
            audio.playLaneShift()
            _hudState.update { it.copy(currentLane = targetLane) }
        }
    }

    fun setAccelerating(active: Boolean) {
        if (outOfGasTriggered || isEndingRun) return
        isAcceleratingInput = active
        _hudState.update { it.copy(isAccelerating = active) }
    }

    fun setBraking(active: Boolean) {
        if (isEndingRun) return
        isBrakingInput = active
        _hudState.update { it.copy(isBraking = active) }
    }

    fun triggerHorn(pressed: Boolean) {
        if (pressed) {
            if (!isHonkingInput) {
                audio.playHorn()
                hornWaveProgress = 0.01f
                _hudState.update {
                    it.copy(isHonking = true, hornRippleToken = it.hornRippleToken + 1)
                }
            }
            isHonkingInput = true
        } else {
            isHonkingInput = false
            _hudState.update { it.copy(isHonking = false) }
        }
    }

    private fun resetRideState() {
        roadZ = 0f
        cngZ = 0f
        cngX = 0f
        cngBounceY = 0f
        bounceVelY = 0f
        screenShakeAmount = 0f
        targetLane = 1
        speedKmh = RoadConfig.CRUISE_SPEED_KMH
        cngRoll = 0f
        cngPitch = 0f
        cngYaw = 0f
        isAcceleratingInput = false
        isBrakingInput = false
        isHonkingInput = false
        hornWaveProgress = 0f
        gasLevel = 1f
        nearMissCount = 0
        nearMissBonusTaka = 0
        lastRunTakaCommitted = 0
        isEndingRun = false
        outOfGasTriggered = false
        bannerClearAtSec = -1f
        dialogueClearAtSec = -1f
        nextTrafficSpawnZ = 52f
        nextHazardSpawnZ = 68f
        nextPumpMilestoneMeters = RoadConfig.GAS_PUMP_INTERVAL_METERS
        populateInitialWorld()
    }

    private fun spawnInitialTraffic() {
        traffic.add(TrafficVehicle(nextEntityId++, TrafficKind.EKUSHE_BUS, lane = 0, z = 54f, speedKmh = 28f, colorVariant = 0))
        traffic.add(TrafficVehicle(nextEntityId++, TrafficKind.PRIVATE_CAR, lane = 2, z = 86f, speedKmh = 35f, colorVariant = 1))
        traffic.add(TrafficVehicle(nextEntityId++, TrafficKind.TRUCK, lane = 1, z = 124f, speedKmh = 25f, colorVariant = 0))
        hazards.add(RoadHazard(nextEntityId++, HazardKind.SPEED_BREAKER, lane = 1, z = 44f))
        hazards.add(RoadHazard(nextEntityId++, HazardKind.POTHOLE, lane = 2, z = 72f))
        nextTrafficSpawnZ = 154f
        nextHazardSpawnZ = 104f
    }

    private fun currentRunTaka(): Int {
        val mult = _hudState.value.globalConfig.takaMultiplier.coerceAtLeast(1)
        val distanceTaka = ((roadZ / RoadConfig.METERS_PER_TAKA) * mult).toInt()
        return distanceTaka + nearMissBonusTaka
    }

    private fun commitRunEarnings() {
        val earned = currentRunTaka()
        if (earned > lastRunTakaCommitted) {
            val delta = earned - lastRunTakaCommitted
            savedWalletBase += delta
            lastRunTakaCommitted = earned
            saveAllProgress()
        }
    }

    private fun showDialogue(message: String, bonusText: String? = null, tone: DialogueTone = DialogueTone.HUMOR, durationSec: Float = 2.2f) {
        dialogueToken++
        dialogueClearAtSec = timeSec + durationSec
        _hudState.update {
            it.copy(
                activeDialogue = DialoguePopup(
                    message = message,
                    bonusText = bonusText,
                    tone = tone,
                    token = dialogueToken,
                ),
            )
        }
    }

    private fun triggerGameOver(reason: GameOverReason, delayMs: Long) {
        if (isEndingRun) return
        isEndingRun = true
        isAcceleratingInput = false
        isBrakingInput = false
        audio.stopEngine()
        commitRunEarnings()

        val finalRunTaka = lastRunTakaCommitted
        val finalDist = roadZ.toInt()
        val finalNearMiss = nearMissCount
        val finalWallet = savedWalletBase

        viewModelScope.launch {
            delay(delayMs)
            _hudState.update {
                it.copy(
                    phase = ScreenPhase.GAME_OVER,
                    gameOverReason = reason,
                    speedKmh = 0,
                    distanceMeters = finalDist,
                    runTaka = finalRunTaka,
                    totalWalletTaka = finalWallet,
                    nearMissCount = finalNearMiss,
                    isAccelerating = false,
                    isBraking = false,
                    isHonking = false,
                )
            }
        }
    }

    /**
     * Advances simulation by dt seconds. Called from Compose withFrameNanos loop.
     */
    fun step(rawDt: Float) {
        val dt = rawDt.coerceIn(0f, 0.05f)
        val state = _hudState.value
        if (state.phase == ScreenPhase.PLAYING && state.isPaused) return

        timeSec += dt

        if (hornWaveProgress > 0f) {
            hornWaveProgress += dt * 1.9f
            if (hornWaveProgress >= 1f) {
                hornWaveProgress = if (isHonkingInput) 0.01f else 0f
            }
        }

        if (screenShakeAmount > 0f) {
            screenShakeAmount = (screenShakeAmount - dt * 1.8f).coerceAtLeast(0f)
        }

        // Vertical suspension bounce physics (speed breakers & potholes)
        if (cngBounceY > 0f || bounceVelY != 0f) {
            cngBounceY += bounceVelY * dt
            bounceVelY -= 16f * dt
            if (cngBounceY <= 0f) {
                cngBounceY = 0f
                bounceVelY = 0f
            }
        }

        if (state.phase == ScreenPhase.LOADING || state.phase == ScreenPhase.AUTH || state.phase == ScreenPhase.START || state.phase == ScreenPhase.GARAGE || state.phase == ScreenPhase.ADMIN) {
            audio.stopEngine()
            cngX = 0f
            cngZ = 0f
            cngBounceY = 0f
            speedKmh = 0f
            val targetShowcaseYaw = if (state.phase == ScreenPhase.GARAGE && garageShowRearView) {
                0.28f + sin(timeSec * 0.55f) * 0.22f
            } else {
                -2.56f + sin(timeSec * 0.55f) * 0.28f
            }
            cngYaw += (targetShowcaseYaw - cngYaw) * (6f * dt).coerceAtMost(1f)
            cngRoll = sin(timeSec * 1.1f) * 0.012f
            cngPitch = 0f
            wheelAngle += dt * 0.8f

            camera.posX = 0.05f
            camera.posY = if (state.phase == ScreenPhase.GARAGE) 1.55f else 1.68f
            camera.posZ = if (state.phase == ScreenPhase.GARAGE) -4.65f else -4.95f
            camera.pitch = if (state.phase == ScreenPhase.GARAGE) -0.14f else -0.07f
            camera.yaw = 0f
            camera.roll = 0f
            camera.fovDeg = 52f
            return
        }

        if (state.phase == ScreenPhase.GAME_OVER) {
            audio.stopEngine()
            return
        }

        // Playing physics tuned live by Super Admin GlobalGameConfig
        val cfg = state.globalConfig
        val effectiveMaxSpeed = RoadConfig.MAX_SPEED_KMH * cfg.speedMultiplier
        val effectiveCruise = RoadConfig.CRUISE_SPEED_KMH * cfg.speedMultiplier
        val targetAccel = when {
            isEndingRun -> -65f
            outOfGasTriggered -> -22f
            isBrakingInput -> -60f
            isAcceleratingInput -> 36f * cfg.speedMultiplier
            speedKmh < effectiveCruise -> 16f * cfg.speedMultiplier
            speedKmh > effectiveCruise -> -10f
            else -> 0f
        }
        speedKmh = (speedKmh + targetAccel * dt).coerceIn(RoadConfig.MIN_SPEED_KMH, effectiveMaxSpeed)

        // Procedural 2-stroke CNG engine rumble pitch-modulated by speed
        audio.updateEngine(
            active = !isEndingRun && !outOfGasTriggered && speedKmh > 1f,
            speedRatio = speedKmh / RoadConfig.MAX_SPEED_KMH,
        )

        val metersPerSec = speedKmh / 3.6f
        val worldDeltaZ = metersPerSec * dt * WORLD_Z_PER_METER
        roadZ += metersPerSec * dt
        cngZ += worldDeltaZ
        wheelAngle += worldDeltaZ * 2.15f

        // CNG Gas consumption tuned by cfg.gasBurnRate
        if (!isEndingRun && !outOfGasTriggered && speedKmh > 1f) {
            val throttleFactor = if (isAcceleratingInput) 1.24f else 0.96f
            val drain = (metersPerSec * dt) * (0.00142f * throttleFactor * cfg.gasBurnRate)
            gasLevel = (gasLevel - drain).coerceIn(0f, 1f)
            if (gasLevel <= 0f) {
                outOfGasTriggered = true
                isAcceleratingInput = false
                audio.stopEngine()
                audio.playOutOfGas()
                showDialogue("গ্যাস শেষ! ঠেল এবার...", tone = DialogueTone.WARNING, durationSec = 3.2f)
                triggerGameOver(GameOverReason.OUT_OF_GAS, delayMs = 1700L)
            }
        }

        // Smooth lane-switch steering spring + lean roll & yaw
        val desiredX = RoadConfig.laneCenterX(targetLane)
        val dx = desiredX - cngX
        cngX += dx * (9.8f * dt).coerceAtMost(1f)

        val targetYaw = (dx * 0.095f).coerceIn(-0.26f, 0.26f)
        val targetRoll = (-dx * 0.068f).coerceIn(-0.18f, 0.18f)
        val targetPitch = when {
            isBrakingInput && speedKmh > 6f -> -0.055f
            isAcceleratingInput && !outOfGasTriggered -> 0.032f
            cngBounceY > 0.05f -> 0.06f
            else -> 0f
        }
        cngYaw += (targetYaw - cngYaw) * (10f * dt).coerceAtMost(1f)
        cngRoll += (targetRoll - cngRoll) * (10f * dt).coerceAtMost(1f)
        cngPitch += (targetPitch - cngPitch) * (8f * dt).coerceAtMost(1f)

        // Advance traffic vehicles forward along the highway
        for (i in traffic.indices) {
            val v = traffic[i]
            val vMps = v.speedKmh / 3.6f
            v.z += vMps * dt * WORLD_Z_PER_METER
        }

        // Spawn & check every-500m left-lane CNG Pump station
        spawnAndCheckGasStations()

        // Spawn traffic & hazards fairly (always leaving a passable lane)
        spawnTrafficAndHazards()

        // Check collisions & near-miss overtakes
        if (!isEndingRun) {
            checkVehicleCollisionsAndNearMiss()
            checkRoadHazards()
        }

        // Subtle engine rumble + impact screen shake
        val rumble = if (speedKmh > 2f && !isEndingRun) {
            sin(timeSec * (18f + speedKmh * 0.25f)) * 0.022f
        } else {
            0f
        }
        val shakeX = if (screenShakeAmount > 0f) sin(timeSec * 65f) * screenShakeAmount * 0.42f else 0f
        val shakeY = if (screenShakeAmount > 0f) sin(timeSec * 52f + 1.1f) * screenShakeAmount * 0.28f else 0f

        camera.posX += (cngX * 0.72f - camera.posX) * (7.5f * dt).coerceAtMost(1f)
        camera.posX += shakeX
        camera.posY = 2.95f + rumble + shakeY - (speedKmh / RoadConfig.MAX_SPEED_KMH) * 0.10f
        camera.posZ = cngZ - 6.65f - (speedKmh / RoadConfig.MAX_SPEED_KMH) * 0.45f
        camera.pitch = -0.105f
        camera.yaw = (cngX - camera.posX) * 0.024f
        camera.roll = cngRoll * 0.22f
        camera.fovDeg = 57f + (speedKmh / RoadConfig.MAX_SPEED_KMH) * 11f

        recycleWorldProps()

        // Roadside signboard toast detection (uses dynamic admin landmark titles)
        val cfgSigns = state.globalConfig
        signs.forEach { sign ->
            if (!sign.announced && sign.z < cngZ + 12f && sign.z > cngZ - 4f) {
                sign.announced = true
                bannerClearAtSec = timeSec + 2.6f
                val customText = when (sign.kind) {
                    SignKind.MAIJDEE_COURT -> cfgSigns.landmarkMaijdee
                    SignKind.SONAPUR_BUS_STAND -> cfgSigns.landmarkSonapur
                    SignKind.NOAKHALI_DIVISION -> cfgSigns.landmarkNoakhali
                }
                _hudState.update {
                    it.copy(
                        activeSignBanner = sign.kind,
                        activeSignBannerText = customText,
                        signBannerToken = it.signBannerToken + 1,
                    )
                }
            }
        }
        if (bannerClearAtSec > 0f && timeSec >= bannerClearAtSec) {
            bannerClearAtSec = -1f
            _hudState.update { it.copy(activeSignBanner = null, activeSignBannerText = null) }
        }
        if (dialogueClearAtSec > 0f && timeSec >= dialogueClearAtSec && !outOfGasTriggered) {
            dialogueClearAtSec = -1f
            _hudState.update { it.copy(activeDialogue = null) }
        }

        // Throttled HUD sync (~12 Hz)
        if (timeSec - lastHudSyncSec >= 0.08f) {
            lastHudSyncSec = timeSec
            val runTakaNow = currentRunTaka()
            val liveWallet = savedWalletBase + (runTakaNow - lastRunTakaCommitted)
            _hudState.update {
                it.copy(
                    speedKmh = speedKmh.toInt(),
                    distanceMeters = roadZ.toInt(),
                    gasLevel = gasLevel,
                    runTaka = runTakaNow,
                    totalWalletTaka = liveWallet,
                    nearMissCount = nearMissCount,
                    nextPumpMeters = (nextPumpMilestoneMeters - roadZ.toInt()).coerceAtLeast(0),
                )
            }
        }
    }

    private fun spawnAndCheckGasStations() {
        // Spawn the upcoming 500m CNG Pump when within visible horizon
        val metersLeft = nextPumpMilestoneMeters - roadZ
        if (metersLeft <= 125f && gasStations.none { it.z > cngZ - 10f && !it.refilled }) {
            val pumpZ = cngZ + metersLeft * WORLD_Z_PER_METER
            gasStations.add(GasStationProp(z = pumpZ, lane = 0))
        }

        for (station in gasStations) {
            val distM = (station.z - cngZ) / WORLD_Z_PER_METER
            if (!station.hinted && distM in 20f..85f && !station.refilled) {
                station.hinted = true
                showDialogue("সামনে বাম লেনে CNG পাম্প!", tone = DialogueTone.PUMP_HINT, durationSec = 2.6f)
            }

            if (!station.refilled && abs(cngZ - station.z) < 4.5f) {
                val laneX = RoadConfig.laneCenterX(station.lane)
                if (abs(cngX - laneX) < 1.55f) {
                    station.refilled = true
                    gasLevel = 1f
                    outOfGasTriggered = false
                    audio.playGasRefill()
                    nextPumpMilestoneMeters += RoadConfig.GAS_PUMP_INTERVAL_METERS
                    showDialogue("গ্যাস ফুল! এবার টান দে!", bonusText = "১০০%", tone = DialogueTone.REFILL, durationSec = 2.2f)
                }
            } else if (!station.refilled && station.z < cngZ - 12f) {
                // Missed this pump -> advance next milestone so player gets another pump at next 500m
                station.refilled = true
                nextPumpMilestoneMeters += RoadConfig.GAS_PUMP_INTERVAL_METERS
            }
        }
        gasStations.removeAll { it.z < camera.posZ - 14f }
    }

    private fun spawnTrafficAndHazards() {
        val cfg = _hudState.value.globalConfig
        val trafficSpacingScale = (1f / cfg.trafficDensity.coerceIn(0.4f, 2.0f))
        val hazardSpacingScale = (1f / cfg.obstacleFrequency.coerceIn(0.3f, 2.0f))

        while (nextTrafficSpawnZ < cngZ + RoadConfig.DRAW_DISTANCE) {
            val nearPump = gasStations.any { abs(nextTrafficSpawnZ - it.z) < 18f }
            val availableLanes = if (nearPump) listOf(1, 2) else listOf(0, 1, 2)
            val count = if (availableLanes.size == 3 && rng.nextFloat() < (0.34f * cfg.trafficDensity).coerceAtMost(0.65f) && roadZ > 40f) 2 else 1
            val chosenLanes = availableLanes.shuffled(rng).take(count)

            chosenLanes.forEach { lane ->
                val kindRoll = rng.nextFloat()
                val kind = when {
                    kindRoll < 0.34f -> TrafficKind.EKUSHE_BUS
                    kindRoll < 0.66f -> TrafficKind.TRUCK
                    else -> TrafficKind.PRIVATE_CAR
                }
                traffic.add(
                    TrafficVehicle(
                        id = nextEntityId++,
                        kind = kind,
                        lane = lane,
                        z = nextTrafficSpawnZ + rng.nextFloat() * 4f,
                        speedKmh = kind.baseSpeedKmh + rng.nextFloat() * 10f,
                        colorVariant = rng.nextInt(3),
                    ),
                )
            }
            nextTrafficSpawnZ += (28f + rng.nextFloat() * 24f) * trafficSpacingScale
        }

        while (nextHazardSpawnZ < cngZ + RoadConfig.DRAW_DISTANCE) {
            val nearPump = gasStations.any { abs(nextHazardSpawnZ - it.z) < 16f }
            val nearTraffic = traffic.any { abs(nextHazardSpawnZ - it.z) < 9f }
            if (!nearPump && !nearTraffic) {
                val kind = if (rng.nextFloat() < 0.58f) HazardKind.POTHOLE else HazardKind.SPEED_BREAKER
                val lane = rng.nextInt(3)
                hazards.add(
                    RoadHazard(
                        id = nextEntityId++,
                        kind = kind,
                        lane = lane,
                        z = nextHazardSpawnZ,
                    ),
                )
            }
            nextHazardSpawnZ += (34f + rng.nextFloat() * 28f) * hazardSpacingScale
        }

        traffic.removeAll { it.z < camera.posZ - 14f }
        hazards.removeAll { it.z < camera.posZ - 12f }
    }

    private fun checkVehicleCollisionsAndNearMiss() {
        for (v in traffic) {
            val vx = RoadConfig.laneCenterX(v.lane)
            val dx = abs(cngX - vx)
            val dz = abs(cngZ - v.z)

            // Accurate 3D lane+Z bounding box collision with fair visual padding
            val hitX = dx < (RoadConfig.CNG_HALF_WIDTH + v.kind.halfWidth - 0.16f)
            val hitZ = dz < (RoadConfig.CNG_HALF_LENGTH + v.kind.halfLength - 0.28f)
            if (hitX && hitZ) {
                screenShakeAmount = 1.0f
                cngBounceY = 0.28f
                bounceVelY = 4.2f
                audio.playCrash()
                showDialogue("ধাক্কা লাগছে রে ভাই!", tone = DialogueTone.WARNING, durationSec = 2.0f)
                triggerGameOver(GameOverReason.CRASH, delayMs = 680L)
                return
            }

            // Near-miss overtake detection: cleanly passing an adjacent vehicle at speed!
            if (!v.nearMissAwarded && v.z < cngZ - 0.6f && v.z > cngZ - 5.5f && speedKmh > 22f) {
                val adjacentPass = dx in 1.55f..3.65f
                if (adjacentPass) {
                    v.nearMissAwarded = true
                    nearMissCount++
                    val bonus = RoadConfig.NEAR_MISS_BONUS_TAKA * _hudState.value.globalConfig.takaMultiplier.coerceAtLeast(1)
                    nearMissBonusTaka += bonus
                    audio.playNearMiss()
                    showDialogue(
                        message = "ওবা! বাপের রাস্তা পাইছস নি?",
                        bonusText = "+৳${RoadConfig.toBengaliDigits(bonus)}",
                        tone = DialogueTone.HUMOR,
                        durationSec = 2.2f,
                    )
                }
            }
        }
    }

    private fun checkRoadHazards() {
        for (h in hazards) {
            if (h.triggered) continue
            val hx = RoadConfig.laneCenterX(h.lane)
            val dx = abs(cngX - hx)
            val dz = abs(cngZ - h.z)
            if (dx < RoadConfig.CNG_HALF_WIDTH + h.kind.halfWidth - 0.12f && dz < h.kind.halfLength + 0.8f) {
                h.triggered = true
                when (h.kind) {
                    HazardKind.POTHOLE -> {
                        speedKmh = (speedKmh * 0.72f).coerceAtLeast(10f)
                        screenShakeAmount = 0.65f
                        bounceVelY = 2.8f
                        audio.playPotholeBump()
                        showDialogue("ওমা! গর্তে চাকা পড়ছে!", tone = DialogueTone.WARNING, durationSec = 1.6f)
                    }
                    HazardKind.SPEED_BREAKER -> {
                        val pop = (speedKmh / RoadConfig.MAX_SPEED_KMH).coerceIn(0.35f, 1f)
                        bounceVelY = 3.2f + pop * 3.8f
                        cngPitch = 0.08f
                        screenShakeAmount = 0.25f * pop
                        audio.playPotholeBump()
                    }
                }
            }
        }
    }

    private fun recycleWorldProps() {
        val cullZ = camera.posZ - 10f
        val maxTreeZ = trees.maxOfOrNull { it.z } ?: (cngZ + RoadConfig.DRAW_DISTANCE)
        val roadHalf = RoadConfig.ROAD_HALF_WIDTH + RoadConfig.SHOULDER_WIDTH

        for (i in trees.indices) {
            val t = trees[i]
            if (t.z < cullZ) {
                val side = if (t.x < 0f) -1 else 1
                val isCoconut = rng.nextFloat() < 0.56f
                trees[i] = t.copy(
                    z = maxOf(maxTreeZ + 4.5f + rng.nextFloat() * 5f, cngZ + RoadConfig.DRAW_DISTANCE),
                    x = side * (roadHalf + 3.2f + rng.nextFloat() * 14f),
                    kind = if (isCoconut) TreeKind.COCONUT else TreeKind.BETEL_NUT,
                    height = if (isCoconut) 7.5f + rng.nextFloat() * 3.8f else 6.8f + rng.nextFloat() * 3.2f,
                    swayPhase = rng.nextFloat() * (2f * PI.toFloat()),
                )
            }
        }

        val maxPoleZ = poles.maxOfOrNull { it.z } ?: (cngZ + RoadConfig.DRAW_DISTANCE)
        for (i in poles.indices) {
            val p = poles[i]
            if (p.z < cullZ) {
                poles[i] = p.copy(z = maxOf(maxPoleZ + 12f, cngZ + RoadConfig.DRAW_DISTANCE))
            }
        }

        val maxSignZ = signs.maxOfOrNull { it.z } ?: (cngZ + RoadConfig.DRAW_DISTANCE)
        for (i in signs.indices) {
            val s = signs[i]
            if (s.z < cullZ) {
                signs[i] = createNextSign(maxOf(maxSignZ + 62f, cngZ + RoadConfig.DRAW_DISTANCE))
            }
        }

        val maxBbZ = billboards.maxOfOrNull { it.z } ?: (cngZ + RoadConfig.DRAW_DISTANCE)
        for (i in billboards.indices) {
            val b = billboards[i]
            if (b.z < cullZ) {
                billboards[i] = b.copy(
                    z = maxOf(maxBbZ + 66f, cngZ + RoadConfig.DRAW_DISTANCE),
                    slotIndex = b.slotIndex + billboards.size,
                )
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        commitRunEarnings()
        audio.release()
    }

    companion object {
        private const val PREFS_NAME = "aai_kicchi_wallet_prefs"
        private const val KEY_WALLET_TAKA = "total_wallet_taka"
        private const val KEY_UNLOCKED_OUTFITS = "unlocked_outfits"
        private const val KEY_EQUIPPED_OUTFIT = "equipped_outfit"
        private const val KEY_UNLOCKED_STICKERS = "unlocked_stickers"
        private const val KEY_EQUIPPED_STICKER = "equipped_sticker"
        private const val WORLD_Z_PER_METER = 1.65f
    }
}
