package com.example.game.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.game.AudioEngine
import com.example.game.GUN_LICENSE_PRICE
import com.example.game.GameScreenState
import com.example.game.GameSettings
import com.example.game.GraphicsQuality
import com.example.game.HudSnapshot
import com.example.game.JobType
import com.example.game.LocationInfo
import com.example.game.OutfitStyle
import com.example.game.PhoneModel
import com.example.game.STARTING_CASH
import com.example.game.SaveRepository
import com.example.game.ShadowQuality
import com.example.game.ShopCategory
import com.example.game.TimePreset
import com.example.game.WeaponType
import com.example.game.WeatherType
import com.example.game.engine.RyonsRenderer
import com.example.game.entities.VehicleMesh
import com.example.game.network.MultiplayerService
import com.example.game.network.OfflineMultiplayerService
import com.example.game.world.CityLayout
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class EventBanner(
    val title: String,
    val message: String,
    val timestamp: Long
)

class RyonsViewModel(application: Application) : AndroidViewModel(application) {
    private val saveRepo = SaveRepository(application)
    val audio = AudioEngine()
    val multiplayer: MultiplayerService = OfflineMultiplayerService()

    private val initialSave = saveRepo.load()

    private val _screenState = MutableStateFlow(GameScreenState.MAIN_MENU)
    val screenState: StateFlow<GameScreenState> = _screenState.asStateFlow()

    private val _previousScreen = MutableStateFlow(GameScreenState.MAIN_MENU)
    private val _activeShop = MutableStateFlow(ShopCategory.CLOTHES)
    val activeShop: StateFlow<ShopCategory> = _activeShop.asStateFlow()

    private val _settings = MutableStateFlow(initialSave.settings)
    val settings: StateFlow<GameSettings> = _settings.asStateFlow()

    private val _selectedOutfitId = MutableStateFlow(initialSave.outfitId)
    val selectedOutfitId: StateFlow<String> = _selectedOutfitId.asStateFlow()

    private val _ownedOutfits = MutableStateFlow(initialSave.ownedOutfits)
    val ownedOutfits: StateFlow<Set<String>> = _ownedOutfits.asStateFlow()

    private val _selectedPhoneId = MutableStateFlow(initialSave.phoneId)
    val selectedPhoneId: StateFlow<String> = _selectedPhoneId.asStateFlow()

    private val _ownedPhones = MutableStateFlow(initialSave.ownedPhones)
    val ownedPhones: StateFlow<Set<String>> = _ownedPhones.asStateFlow()

    private val _ownedCars = MutableStateFlow(initialSave.ownedCars)
    val ownedCars: StateFlow<Set<String>> = _ownedCars.asStateFlow()

    private val _carColors = MutableStateFlow(initialSave.carColors)
    val carColors: StateFlow<Map<String, Int>> = _carColors.asStateFlow()

    private val _carDamage = MutableStateFlow(initialSave.carDamage)
    val carDamage: StateFlow<Map<String, Int>> = _carDamage.asStateFlow()

    private val _discoveredLocations = MutableStateFlow(initialSave.discoveredLocations)
    val discoveredLocations: StateFlow<Set<String>> = _discoveredLocations.asStateFlow()

    private val _weather = MutableStateFlow(WeatherType.CLEAR)
    val weather: StateFlow<WeatherType> = _weather.asStateFlow()

    private val _ownedWeapons = MutableStateFlow(initialSave.ownedWeapons)
    val ownedWeapons: StateFlow<Set<String>> = _ownedWeapons.asStateFlow()

    private val _equippedWeaponId = MutableStateFlow(initialSave.equippedWeaponId)
    val equippedWeaponId: StateFlow<String> = _equippedWeaponId.asStateFlow()

    private val _hasGunLicense = MutableStateFlow(initialSave.hasGunLicense)
    val hasGunLicense: StateFlow<Boolean> = _hasGunLicense.asStateFlow()

    private val _jobsCompleted = MutableStateFlow(initialSave.jobsCompleted)
    val jobsCompleted: StateFlow<Int> = _jobsCompleted.asStateFlow()

    private val _cash = MutableStateFlow(initialSave.cash)
    val cash: StateFlow<Int> = _cash.asStateFlow()

    private val _xp = MutableStateFlow(initialSave.xp)
    private val _level = MutableStateFlow(initialSave.level)
    val level: StateFlow<Int> = _level.asStateFlow()

    private val _hud = MutableStateFlow(
        HudSnapshot(
            playerX = initialSave.playerX,
            playerZ = initialSave.playerZ,
            playerYaw = initialSave.playerYaw,
            cash = initialSave.cash,
            level = initialSave.level,
            hasGunLicense = initialSave.hasGunLicense,
            jobsCompleted = initialSave.jobsCompleted
        )
    )
    val hud: StateFlow<HudSnapshot> = _hud.asStateFlow()

    private val _banner = MutableStateFlow<EventBanner?>(null)
    val banner: StateFlow<EventBanner?> = _banner.asStateFlow()

    val renderer: RyonsRenderer = RyonsRenderer(
        audio = audio,
        onHudUpdate = { snapshot -> _hud.value = snapshot },
        onShopRequested = { cat -> openShop(cat) },
        onEventMessage = { title, msg -> showBanner(title, msg) },
        onRewardEarned = { cashDelta, xpDelta -> grantReward(cashDelta, xpDelta) }
    )

    init {
        renderer.onJobCompleted = { jobType, cashAmt, xpAmt ->
            _jobsCompleted.value += 1
            syncEconomyToRenderer()
            showBanner("${jobType.title} Done", "+$$cashAmt  +$xpAmt XP")
            saveGame(silent = true)
        }
        renderer.onLocationEntered = { loc ->
            onLocationDiscovered(loc)
        }
        renderer.onCarDamaged = { vehicleId, dmgPct ->
            val updated = _carDamage.value.toMutableMap()
            updated[vehicleId] = dmgPct.coerceIn(0, 85)
            _carDamage.value = updated
        }
        audio.updateVolumes(initialSave.settings.masterVolume, initialSave.settings.sfxVolume, initialSave.settings.ambienceVolume)
        syncEconomyToRenderer()
        renderer.setCarColorsFromSave(initialSave.carColors, initialSave.carDamage)
        renderer.initFromSave(
            x = initialSave.playerX, y = initialSave.playerY, z = initialSave.playerZ, yaw = initialSave.playerYaw,
            outfitId = initialSave.outfitId, weaponId = initialSave.equippedWeaponId,
            manualTime = initialSave.manualTimeOfDay, distance = initialSave.distanceTraveled,
            loadedSettings = initialSave.settings
        )
    }

    private fun onLocationDiscovered(loc: LocationInfo) {
        if (!_discoveredLocations.value.contains(loc.id)) {
            _discoveredLocations.value = _discoveredLocations.value + loc.id
            grantReward(50, 75)
            audio.playDiscovery()
            showBanner("Discovered: ${loc.name}", "+$50  +75 XP")
            saveGame(silent = true)
        }
    }

    private fun xpNeededForLevel(lvl: Int): Int = lvl * 120

    private fun syncEconomyToRenderer() {
        renderer.hudCash = _cash.value
        renderer.hudLevel = _level.value
        renderer.hudXpProgress = (_xp.value.toFloat() / xpNeededForLevel(_level.value)).coerceIn(0f, 1f)
        renderer.hudHasGunLicense = _hasGunLicense.value
        renderer.hudJobsCompleted = _jobsCompleted.value
    }

    private fun grantReward(baseCash: Int, xpGain: Int) {
        val phone = PhoneModel.byId(_selectedPhoneId.value)
        val totalCash = (baseCash * (100 + phone.cashBonusPct)) / 100
        _cash.value += totalCash
        _xp.value += xpGain
        while (_xp.value >= xpNeededForLevel(_level.value)) {
            _xp.value -= xpNeededForLevel(_level.value)
            _level.value += 1
            audio.playDiscovery()
            _cash.value += 250
            showBanner("Level ${_level.value}", "+$250")
        }
        syncEconomyToRenderer()
    }

    fun startAudio() = audio.startAmbience()
    fun stopAudio() = audio.stopAmbience()

    fun openScreen(target: GameScreenState) {
        audio.playUiClick()
        if (_screenState.value != target) _previousScreen.value = _screenState.value
        _screenState.value = target
        renderer.screenState = target
    }

    fun openShop(category: ShopCategory) {
        _activeShop.value = category
        _previousScreen.value = GameScreenState.PLAYING
        _screenState.value = GameScreenState.SHOP
        renderer.screenState = GameScreenState.SHOP
    }

    fun navigateBack() {
        audio.playUiClick()
        val prev = _previousScreen.value
        val next = when (_screenState.value) {
            GameScreenState.MODE_SELECT -> GameScreenState.MAIN_MENU
            GameScreenState.PAUSED, GameScreenState.MAP, GameScreenState.PHONE, GameScreenState.SHOP -> GameScreenState.PLAYING
            GameScreenState.CHARACTER, GameScreenState.SETTINGS -> when (prev) {
                GameScreenState.PAUSED -> GameScreenState.PAUSED
                GameScreenState.PLAYING -> GameScreenState.PLAYING
                GameScreenState.PHONE -> GameScreenState.PHONE
                else -> GameScreenState.MAIN_MENU
            }
            else -> GameScreenState.MAIN_MENU
        }
        _screenState.value = next
        renderer.screenState = next
    }

    fun startSinglePlayer() {
        audio.playUiClick()
        _screenState.value = GameScreenState.PLAYING
        renderer.screenState = GameScreenState.PLAYING
    }

    fun pauseGame() {
        if (_screenState.value == GameScreenState.PLAYING) {
            audio.playUiClick()
            _screenState.value = GameScreenState.PAUSED
            renderer.screenState = GameScreenState.PAUSED
            renderer.joyX = 0f; renderer.joyY = 0f
            renderer.firePressed = false; renderer.aimPressed = false
            renderer.driveGas = 0f; renderer.driveBrake = 0f; renderer.driveSteer = 0f
            renderer.handbrakePressed = false; renderer.sprintPressed = false
        }
    }

    fun startJob(type: JobType) {
        audio.playInteract()
        renderer.startJob(type)
        startSinglePlayer()
    }

    fun cancelJob() {
        audio.playUiClick()
        renderer.cancelJob()
        showBanner("Job Cancelled", "Free roam")
    }

    fun routeToNearest(category: ShopCategory) {
        val pin = CityLayout.SHOP_PINS.firstOrNull { it.category == category } ?: return
        renderer.setWaypoint(pin.x, pin.z)
        audio.playUiClick()
        showBanner("GPS Route", pin.name)
        startSinglePlayer()
    }

    fun buyGunLicense() {
        if (_hasGunLicense.value) {
            showBanner("License", "Already issued")
            return
        }
        if (_cash.value < GUN_LICENSE_PRICE) {
            showBanner("City Hall", "Need $$GUN_LICENSE_PRICE")
            return
        }
        _cash.value -= GUN_LICENSE_PRICE
        _hasGunLicense.value = true
        syncEconomyToRenderer()
        audio.playDiscovery()
        showBanner("Gun License", "Approved! Visit Armory")
        saveGame(silent = true)
    }

    fun cycleWeapon() {
        val ownedList = WeaponType.entries.filter { _ownedWeapons.value.contains(it.id) }
        if (ownedList.size <= 1) {
            showBanner("Unarmed", "Buy license & guns")
            return
        }
        val idx = ownedList.indexOfFirst { it.id == _equippedWeaponId.value }.coerceAtLeast(0)
        val next = ownedList[(idx + 1) % ownedList.size]
        _equippedWeaponId.value = next.id
        renderer.selectWeapon(next.id)
        audio.playUiClick()
    }

    fun buyOrEquipWeapon(weapon: WeaponType) {
        if (_ownedWeapons.value.contains(weapon.id)) {
            _equippedWeaponId.value = weapon.id
            renderer.selectWeapon(weapon.id)
            audio.playUiClick()
            saveGame(silent = true)
            return
        }
        if (!_hasGunLicense.value) {
            showBanner("License Required", "City Hall ($GUN_LICENSE_PRICE)")
            return
        }
        if (_cash.value < weapon.price) {
            showBanner("Armory", "Need $${weapon.price}")
            return
        }
        _cash.value -= weapon.price
        _ownedWeapons.value = _ownedWeapons.value + weapon.id
        _equippedWeaponId.value = weapon.id
        renderer.selectWeapon(weapon.id)
        renderer.queueRefillAmmo()
        syncEconomyToRenderer()
        audio.playCash()
        showBanner("Purchased", weapon.displayName)
        saveGame(silent = true)
    }

    fun buyAmmoRefill(price: Int = 120) {
        if (_ownedWeapons.value.size <= 1) {
            showBanner("Armory", "No firearms owned")
            return
        }
        if (_cash.value < price) {
            showBanner("Armory", "Need $$price")
            return
        }
        _cash.value -= price
        renderer.queueRefillAmmo()
        syncEconomyToRenderer()
        audio.playCash()
        showBanner("Ammo", "Full reserves")
    }

    fun buyOrEquipOutfit(outfit: OutfitStyle) {
        if (_ownedOutfits.value.contains(outfit.id)) {
            _selectedOutfitId.value = outfit.id
            renderer.selectOutfit(outfit.id)
            audio.playUiClick()
            saveGame(silent = true)
            return
        }
        if (_cash.value < outfit.price) {
            showBanner("Cash", "Need $${outfit.price}")
            return
        }
        _cash.value -= outfit.price
        _ownedOutfits.value = _ownedOutfits.value + outfit.id
        _selectedOutfitId.value = outfit.id
        renderer.selectOutfit(outfit.id)
        syncEconomyToRenderer()
        audio.playCash()
        saveGame(silent = true)
    }

    fun buyOrEquipPhone(phone: PhoneModel) {
        if (_ownedPhones.value.contains(phone.id)) {
            _selectedPhoneId.value = phone.id
            audio.playUiClick()
            saveGame(silent = true)
            return
        }
        if (_cash.value < phone.price) {
            showBanner("Cash", "Need $${phone.price}")
            return
        }
        _cash.value -= phone.price
        _ownedPhones.value = _ownedPhones.value + phone.id
        _selectedPhoneId.value = phone.id
        audio.playCash()
        saveGame(silent = true)
    }

    fun buyMarketBoost(name: String, price: Int, isSpeed: Boolean) {
        if (_cash.value < price) {
            showBanner("Cash", "Need $$price")
            return
        }
        _cash.value -= price
        if (isSpeed) renderer.queueSpeedBoost() else renderer.queueFillStamina()
        syncEconomyToRenderer()
        audio.playCash()
        showBanner(name, if (isSpeed) "Speed 30s" else "Stamina Full")
    }

    fun buyOrSpawnVehicle(carId: String, displayName: String, price: Int, meshIdx: Int) {
        if (_ownedCars.value.contains(carId)) {
            renderer.spawnVehicleNearPlayer(meshIdx)
            audio.playInteract()
            showBanner("Garage", "$displayName retrieved")
            startSinglePlayer()
            return
        }
        if (_cash.value < price) {
            showBanner("Cash", "Need $$price")
            return
        }
        _cash.value -= price
        _ownedCars.value = _ownedCars.value + carId
        syncEconomyToRenderer()
        renderer.spawnVehicleNearPlayer(meshIdx)
        audio.playCash()
        showBanner("Purchased", displayName)
        startSinglePlayer()
        saveGame(silent = true)
    }

    fun paintCar(carId: String, colorHex: Int, paintName: String) {
        val paintCost = 100
        if (_cash.value < paintCost) {
            showBanner("Paint Shop", "Need $$paintCost")
            return
        }
        _cash.value -= paintCost
        val updated = _carColors.value.toMutableMap()
        updated[carId] = colorHex
        _carColors.value = updated
        syncEconomyToRenderer()
        renderer.paintVehicle(carId, colorHex)
        audio.playCash()
        showBanner("Painted", paintName)
        saveGame(silent = true)
    }

    fun repairCar(carId: String, cost: Int = 150) {
        val curDmg = _carDamage.value[carId] ?: 0
        if (curDmg <= 0) {
            showBanner("Garage", "Already 100% mint")
            return
        }
        if (_cash.value < cost) {
            showBanner("Garage", "Need $$cost")
            return
        }
        _cash.value -= cost
        val updated = _carDamage.value.toMutableMap()
        updated[carId] = 0
        _carDamage.value = updated
        syncEconomyToRenderer()
        renderer.repairVehicle(carId)
        audio.playInteract()
        showBanner("Repaired", "${VehicleMesh.VehicleType.byId(carId).displayName} 100%")
        saveGame(silent = true)
    }

    fun storeCurrentVehicle() {
        renderer.storeCurrentVehicle()
        audio.playUiClick()
        showBanner("Garage", "Vehicle stored")
    }

    fun toggleFirstPersonCam() {
        renderer.toggleFirstPersonCam()
        audio.playUiClick()
    }

    fun setWeather(next: WeatherType) {
        _weather.value = next
        renderer.setWeather(next)
        audio.playUiClick()
        showBanner("Weather", next.label)
    }

    fun routeToLocation(loc: LocationInfo) {
        renderer.setWaypoint(loc.x, loc.z, loc.name)
        audio.playUiClick()
        showBanner("GPS Set", loc.name)
        startSinglePlayer()
    }

    fun viewLocation(loc: LocationInfo) {
        renderer.teleportTo(loc.x, loc.z, 180f)
        audio.playInteract()
        showBanner(loc.name, loc.category.label)
        startSinglePlayer()
    }

    fun handleDialNumber(number: String) {
        when (number.trim()) {
            "911" -> {
                audio.playHorn()
                renderer.spawnVehicleNearPlayer(9) // Police Interceptor
                startSinglePlayer()
            }
            "5550100", "555-0100" -> {
                renderer.spawnVehicleNearPlayer(11) // City Taxi
                audio.playInteract()
                startSinglePlayer()
            }
            "5550200", "555-0200" -> {
                audio.playUiClick()
                showBanner("Clock", _hud.value.formattedTime)
            }
            else -> {
                audio.playUiClick()
                showBanner("Dialer", "911 · 555-0100")
            }
        }
    }

    fun setGraphicsQuality(q: GraphicsQuality) = updateSettings(_settings.value.copy(graphicsQuality = q))
    fun setShadowQuality(q: ShadowQuality) = updateSettings(_settings.value.copy(shadowQuality = q))
    fun setCameraSensitivity(v: Float) = updateSettings(_settings.value.copy(cameraSensitivity = v.coerceIn(0.4f, 2.0f)))
    fun setInvertY(inv: Boolean) = updateSettings(_settings.value.copy(invertY = inv))
    fun setMasterVolume(v: Float) = updateSettings(_settings.value.copy(masterVolume = v.coerceIn(0f, 1f)))
    fun setSfxVolume(v: Float) = updateSettings(_settings.value.copy(sfxVolume = v.coerceIn(0f, 1f)))
    fun setAmbienceVolume(v: Float) = updateSettings(_settings.value.copy(ambienceVolume = v.coerceIn(0f, 1f)))
    fun setRealTimeClock(enabled: Boolean) = updateSettings(_settings.value.copy(useRealTimeClock = enabled))
    fun setShowFps(show: Boolean) = updateSettings(_settings.value.copy(showFps = show))

    fun applyTimePreset(preset: TimePreset) {
        audio.playUiClick()
        if (preset == TimePreset.REALTIME) {
            updateSettings(_settings.value.copy(useRealTimeClock = true))
        } else {
            updateSettings(_settings.value.copy(useRealTimeClock = false))
            renderer.setManualHour(preset.hour)
        }
    }

    fun setCustomWaypoint(x: Float, z: Float) {
        audio.playUiClick()
        renderer.setWaypoint(x, z)
    }

    fun clearWaypoint() {
        audio.playUiClick()
        renderer.clearWaypoint()
    }

    fun saveGame(silent: Boolean = false) {
        val pos = renderer.getPositionForSave()
        saveRepo.saveGameState(
            x = pos[0], y = pos[1], z = pos[2], yaw = pos[3],
            outfitId = _selectedOutfitId.value, phoneId = _selectedPhoneId.value,
            ownedOutfits = _ownedOutfits.value, ownedPhones = _ownedPhones.value,
            ownedCars = _ownedCars.value,
            carColors = _carColors.value,
            carDamage = _carDamage.value,
            discoveredLocations = _discoveredLocations.value,
            ownedWeapons = _ownedWeapons.value,
            equippedWeaponId = _equippedWeaponId.value,
            hasGunLicense = _hasGunLicense.value,
            jobsCompleted = _jobsCompleted.value,
            cash = _cash.value, xp = _xp.value, level = _level.value, distance = pos[4]
        )
        if (!silent) {
            audio.playInteract()
            showBanner("Saved", "Synced")
        }
    }

    fun resetProgress() {
        saveRepo.resetProgress()
        renderer.resetProgress()
        _cash.value = STARTING_CASH; _xp.value = 0; _level.value = 1
        _selectedOutfitId.value = "urban_noir"; _ownedOutfits.value = setOf("urban_noir")
        _selectedPhoneId.value = "slate_s1"; _ownedPhones.value = setOf("slate_s1")
        _ownedCars.value = setOf("luxury_sedan")
        _carColors.value = emptyMap(); _carDamage.value = emptyMap()
        _discoveredLocations.value = setOf("loc_central_square")
        _ownedWeapons.value = setOf("unarmed"); _equippedWeaponId.value = "unarmed"
        _hasGunLicense.value = false; _jobsCompleted.value = 0
        renderer.selectOutfit("urban_noir")
        renderer.selectWeapon("unarmed")
        syncEconomyToRenderer()
        audio.playUiClick()
    }

    private fun updateSettings(next: GameSettings) {
        _settings.value = next
        renderer.settings = next
        audio.updateVolumes(next.masterVolume, next.sfxVolume, next.ambienceVolume)
        saveRepo.saveSettings(next)
    }

    private fun showBanner(title: String, message: String) {
        val now = System.currentTimeMillis()
        _banner.value = EventBanner(title, message, now)
        viewModelScope.launch {
            delay(2000L)
            if (_banner.value?.timestamp == now) _banner.value = null
        }
    }

    override fun onCleared() {
        saveGame(silent = true)
        audio.stopAmbience()
        super.onCleared()
    }
}
