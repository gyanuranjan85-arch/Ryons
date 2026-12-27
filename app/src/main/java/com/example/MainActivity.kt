package com.example

import android.graphics.PixelFormat
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.game.GameScreenState
import com.example.game.ShopCategory
import com.example.game.ui.RyonsViewModel
import com.example.game.ui.components.FullCityMapOverlay
import com.example.game.ui.components.TouchControlsLayer
import com.example.game.ui.screens.CharacterOverlay
import com.example.game.ui.screens.EventToastBanner
import com.example.game.ui.screens.InGameHudOverlay
import com.example.game.ui.screens.InGamePhoneOverlay
import com.example.game.ui.screens.MainMenuOverlay
import com.example.game.ui.screens.ModeSelectOverlay
import com.example.game.ui.screens.PauseOverlay
import com.example.game.ui.screens.SettingsOverlay
import com.example.game.ui.screens.ShopOverlay
import com.example.ui.theme.MyApplicationTheme
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLDisplay

class MainActivity : ComponentActivity() {
    private val viewModel: RyonsViewModel by viewModels()
    private var glView: GLSurfaceView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()
        if (BuildConfig.DEBUG) applyShotIntent()

        setContent {
            MyApplicationTheme {
                RyonsAppRoot(
                    viewModel = viewModel,
                    onGlViewCreated = { glView = it },
                    onExit = {
                        viewModel.saveGame(silent = true)
                        finish()
                    }
                )
            }
        }
    }

    /** Debug builds only: open a given screen or spot, used by the CI screenshots. */
    private fun applyShotIntent() {
        val shot = intent?.getStringExtra("shot") ?: return
        viewModel.setRealTimeClock(false) // screenshots in daylight
        viewModel.startSinglePlayer()
        viewModel.renderer.setManualHour(intent.getFloatExtra("hour", 14f))
        when (shot) {
            "play" -> {
                viewModel.renderer.teleportTo(
                    intent.getFloatExtra("x", 0f), intent.getFloatExtra("z", 0f), intent.getFloatExtra("yaw", 180f)
                )
                viewModel.renderer.joyY = intent.getFloatExtra("walk", 0f)
            }
            "character" -> viewModel.openScreen(GameScreenState.CHARACTER)
            "map" -> viewModel.openScreen(GameScreenState.MAP)
            "pause" -> viewModel.pauseGame()
            "settings" -> viewModel.openScreen(GameScreenState.SETTINGS)
        }
    }

    override fun onResume() {
        super.onResume()
        hideSystemBars()
        glView?.onResume()
        viewModel.startAudio()
    }

    override fun onPause() {
        viewModel.saveGame(silent = true)
        viewModel.stopAudio()
        glView?.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        glView?.queueEvent { viewModel.renderer.release() }
        super.onDestroy()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    private fun hideSystemBars() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}

/**
 * Prefers a 24-bit depth buffer to completely eliminate road/building Z-fighting across long open-world vistas,
 * cleanly falling back to 16-bit depth on budget GPUs that lack 24-bit EGL configs.
 */
private class RyonsDepthConfigChooser : GLSurfaceView.EGLConfigChooser {
    override fun chooseConfig(egl: EGL10, display: EGLDisplay): EGLConfig {
        val tryDepths = intArrayOf(24, 16)
        val numConfig = IntArray(1)
        for (depth in tryDepths) {
            val attribs = intArrayOf(
                EGL10.EGL_RED_SIZE, 8,
                EGL10.EGL_GREEN_SIZE, 8,
                EGL10.EGL_BLUE_SIZE, 8,
                EGL10.EGL_ALPHA_SIZE, 0,
                EGL10.EGL_DEPTH_SIZE, depth,
                EGL10.EGL_STENCIL_SIZE, 0,
                EGL10.EGL_RENDERABLE_TYPE, 4,
                EGL10.EGL_NONE
            )
            if (egl.eglChooseConfig(display, attribs, null, 0, numConfig) && numConfig[0] > 0) {
                val configs = arrayOfNulls<EGLConfig>(numConfig[0])
                egl.eglChooseConfig(display, attribs, configs, numConfig[0], numConfig)
                val picked = configs.firstOrNull()
                if (picked != null) return picked
            }
        }
        val fallback = intArrayOf(EGL10.EGL_RENDERABLE_TYPE, 4, EGL10.EGL_NONE)
        val configs = arrayOfNulls<EGLConfig>(1)
        egl.eglChooseConfig(display, fallback, configs, 1, numConfig)
        return configs[0] ?: throw IllegalStateException("No compatible EGLConfig found")
    }
}

@Composable
private fun RyonsAppRoot(
    viewModel: RyonsViewModel,
    onGlViewCreated: (GLSurfaceView) -> Unit,
    onExit: () -> Unit
) {
    val screenState by viewModel.screenState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val hud by viewModel.hud.collectAsStateWithLifecycle()
    val selectedOutfitId by viewModel.selectedOutfitId.collectAsStateWithLifecycle()
    val ownedOutfits by viewModel.ownedOutfits.collectAsStateWithLifecycle()
    val selectedPhoneId by viewModel.selectedPhoneId.collectAsStateWithLifecycle()
    val ownedPhones by viewModel.ownedPhones.collectAsStateWithLifecycle()
    val ownedCars by viewModel.ownedCars.collectAsStateWithLifecycle()
    val carColors by viewModel.carColors.collectAsStateWithLifecycle()
    val carDamage by viewModel.carDamage.collectAsStateWithLifecycle()
    val discoveredLocations by viewModel.discoveredLocations.collectAsStateWithLifecycle()
    val weather by viewModel.weather.collectAsStateWithLifecycle()
    val ownedWeapons by viewModel.ownedWeapons.collectAsStateWithLifecycle()
    val equippedWeaponId by viewModel.equippedWeaponId.collectAsStateWithLifecycle()
    val hasGunLicense by viewModel.hasGunLicense.collectAsStateWithLifecycle()
    val jobsCompleted by viewModel.jobsCompleted.collectAsStateWithLifecycle()
    val cash by viewModel.cash.collectAsStateWithLifecycle()
    val activeShop by viewModel.activeShop.collectAsStateWithLifecycle()
    val banner by viewModel.banner.collectAsStateWithLifecycle()
    var sprintActive by remember { mutableStateOf(false) }

    BackHandler(enabled = screenState != GameScreenState.MAIN_MENU) {
        if (screenState == GameScreenState.PLAYING) viewModel.pauseGame()
        else viewModel.navigateBack()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { context ->
                GLSurfaceView(context).apply {
                    holder.setFormat(PixelFormat.OPAQUE)
                    setEGLContextClientVersion(2)
                    setEGLConfigChooser(RyonsDepthConfigChooser())
                    preserveEGLContextOnPause = true
                    setRenderer(viewModel.renderer)
                    renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                    onGlViewCreated(this)
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        DisposableEffect(Unit) {
            onDispose {
                viewModel.renderer.joyX = 0f; viewModel.renderer.joyY = 0f
                viewModel.renderer.firePressed = false; viewModel.renderer.aimPressed = false
                viewModel.renderer.driveGas = 0f; viewModel.renderer.driveBrake = 0f; viewModel.renderer.driveSteer = 0f
                viewModel.renderer.handbrakePressed = false; viewModel.renderer.sprintPressed = false
            }
        }

        Box(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            when (screenState) {
                GameScreenState.MAIN_MENU -> MainMenuOverlay(
                    onPlay = { viewModel.openScreen(GameScreenState.MODE_SELECT) },
                    onCharacter = { viewModel.openScreen(GameScreenState.CHARACTER) },
                    onSettings = { viewModel.openScreen(GameScreenState.SETTINGS) },
                    onExit = onExit
                )

                GameScreenState.MODE_SELECT -> ModeSelectOverlay(
                    onSinglePlayer = { viewModel.startSinglePlayer() },
                    onBack = { viewModel.navigateBack() }
                )

                GameScreenState.PLAYING -> {
                    TouchControlsLayer(
                        inVehicle = hud.inVehicle,
                        isCarjacking = hud.isCarjacking,
                        vehicleSpeedKmh = hud.vehicleSpeedKmh,
                        vehicleGear = hud.vehicleGear,
                        vehicleName = hud.vehicleName,
                        vehicleHealthPct = hud.vehicleHealthPct,
                        firstPersonCam = hud.firstPersonCam,
                        weather = weather,
                        stamina = hud.stamina,
                        isSprinting = sprintActive,
                        weapon = hud.weapon,
                        isReloading = hud.isReloading,
                        hitMarkerAlpha = hud.hitMarkerAlpha,
                        activePrompt = hud.activePrompt,
                        onJoystickChange = { x, y -> viewModel.renderer.joyX = x; viewModel.renderer.joyY = y },
                        onCameraDrag = { dx, dy -> viewModel.renderer.addCameraDrag(dx, dy) },
                        onJump = { viewModel.renderer.queueJump() },
                        onToggleSprint = {
                            sprintActive = !sprintActive
                            viewModel.renderer.sprintPressed = sprintActive
                        },
                        onInteract = { viewModel.renderer.queueInteract() },
                        onFireState = { viewModel.renderer.firePressed = it },
                        onFireTap = { viewModel.renderer.queueFireTap() },
                        onAimState = { viewModel.renderer.aimPressed = it },
                        onReload = { viewModel.renderer.queueReload() },
                        onDriveGas = { viewModel.renderer.driveGas = it },
                        onDriveBrake = { viewModel.renderer.driveBrake = it },
                        onDriveSteer = { viewModel.renderer.driveSteer = it },
                        onHandbrakeState = { viewModel.renderer.handbrakePressed = it },
                        onHorn = { viewModel.renderer.queueHorn() },
                        onToggleCam = { viewModel.toggleFirstPersonCam() },
                        onExitVehicle = { viewModel.renderer.queueExitVehicle() }
                    )
                    InGameHudOverlay(
                        hud = hud,
                        showFps = settings.showFps,
                        onOpenMap = { viewModel.openScreen(GameScreenState.MAP) },
                        onOpenPhone = { viewModel.openScreen(GameScreenState.PHONE) },
                        onCycleWeapon = { viewModel.cycleWeapon() },
                        onCancelJob = { viewModel.cancelJob() },
                        onPause = { viewModel.pauseGame() }
                    )
                }

                GameScreenState.PAUSED -> PauseOverlay(
                    hud = hud,
                    currentWeather = weather,
                    onResume = { viewModel.startSinglePlayer() },
                    onOpenMap = { viewModel.openScreen(GameScreenState.MAP) },
                    onOpenCharacter = { viewModel.openScreen(GameScreenState.CHARACTER) },
                    onOpenSettings = { viewModel.openScreen(GameScreenState.SETTINGS) },
                    onTimePreset = { viewModel.applyTimePreset(it) },
                    onWeatherPreset = { viewModel.setWeather(it) },
                    onSave = { viewModel.saveGame() },
                    onMainMenu = { viewModel.openScreen(GameScreenState.MAIN_MENU) }
                )

                GameScreenState.CHARACTER -> CharacterOverlay(
                    cash = cash,
                    selectedOutfitId = selectedOutfitId,
                    ownedOutfits = ownedOutfits,
                    onSelectOutfit = { viewModel.buyOrEquipOutfit(it) },
                    onDragRotate = { dx, dy -> viewModel.renderer.addCameraDrag(dx, dy) },
                    onDone = { viewModel.navigateBack() }
                )

                GameScreenState.SETTINGS -> SettingsOverlay(
                    settings = settings,
                    onGraphicsQuality = { viewModel.setGraphicsQuality(it) },
                    onShadowQuality = { viewModel.setShadowQuality(it) },
                    onCameraSensitivity = { viewModel.setCameraSensitivity(it) },
                    onInvertY = { viewModel.setInvertY(it) },
                    onMasterVolume = { viewModel.setMasterVolume(it) },
                    onSfxVolume = { viewModel.setSfxVolume(it) },
                    onAmbienceVolume = { viewModel.setAmbienceVolume(it) },
                    onRealTimeClock = { viewModel.setRealTimeClock(it) },
                    onShowFps = { viewModel.setShowFps(it) },
                    onResetProgress = { viewModel.resetProgress() },
                    onClose = { viewModel.navigateBack() }
                )

                GameScreenState.MAP -> FullCityMapOverlay(
                    hud = hud,
                    discoveredLocations = discoveredLocations,
                    onSetCustomWaypoint = { x, z -> viewModel.setCustomWaypoint(x, z) },
                    onRouteToLocation = { viewModel.routeToLocation(it) },
                    onViewLocation = { viewModel.viewLocation(it) },
                    onClearWaypoint = { viewModel.clearWaypoint() },
                    onClose = { viewModel.navigateBack() }
                )

                GameScreenState.PHONE -> InGamePhoneOverlay(
                    hud = hud,
                    selectedPhoneId = selectedPhoneId,
                    ownedCars = ownedCars,
                    carColors = carColors,
                    carDamage = carDamage,
                    discoveredLocationsCount = discoveredLocations.size,
                    ownedWeapons = ownedWeapons,
                    equippedWeaponId = equippedWeaponId,
                    hasGunLicense = hasGunLicense,
                    jobsCompleted = jobsCompleted,
                    ownedOutfitsCount = ownedOutfits.size,
                    onStartJob = { viewModel.startJob(it) },
                    onCancelJob = { viewModel.cancelJob() },
                    onRouteToCityHall = { viewModel.routeToNearest(ShopCategory.CITY_HALL) },
                    onDial = { viewModel.handleDialNumber(it) },
                    onBuyBoost = { n, p, s -> viewModel.buyMarketBoost(n, p, s) },
                    onCarAction = { id, n, p, m -> viewModel.buyOrSpawnVehicle(id, n, p, m) },
                    onPaintCar = { id, col, name -> viewModel.paintCar(id, col, name) },
                    onRepairCar = { id -> viewModel.repairCar(id) },
                    onStoreVehicle = { viewModel.storeCurrentVehicle() },
                    onWeaponAction = { viewModel.buyOrEquipWeapon(it) },
                    onBuyAmmo = { viewModel.buyAmmoRefill() },
                    onOpenMap = { viewModel.openScreen(GameScreenState.MAP) },
                    onOpenWardrobe = { viewModel.openScreen(GameScreenState.CHARACTER) },
                    onClose = { viewModel.navigateBack() }
                )

                GameScreenState.SHOP -> ShopOverlay(
                    category = activeShop,
                    cash = cash,
                    selectedOutfitId = selectedOutfitId,
                    ownedOutfits = ownedOutfits,
                    selectedPhoneId = selectedPhoneId,
                    ownedPhones = ownedPhones,
                    ownedCars = ownedCars,
                    carColors = carColors,
                    carDamage = carDamage,
                    inVehicle = hud.inVehicle,
                    ownedWeapons = ownedWeapons,
                    equippedWeaponId = equippedWeaponId,
                    hasGunLicense = hasGunLicense,
                    jobsCompleted = jobsCompleted,
                    onBuyLicense = { viewModel.buyGunLicense() },
                    onStartJob = { viewModel.startJob(it) },
                    onRouteToCityHall = { viewModel.routeToNearest(ShopCategory.CITY_HALL) },
                    onBuyOutfit = { viewModel.buyOrEquipOutfit(it) },
                    onBuyPhone = { viewModel.buyOrEquipPhone(it) },
                    onBuyBoost = { n, p, s -> viewModel.buyMarketBoost(n, p, s) },
                    onCarAction = { id, n, p, m -> viewModel.buyOrSpawnVehicle(id, n, p, m) },
                    onPaintCar = { id, col, name -> viewModel.paintCar(id, col, name) },
                    onRepairCar = { id -> viewModel.repairCar(id) },
                    onStoreVehicle = { viewModel.storeCurrentVehicle() },
                    onWeaponAction = { viewModel.buyOrEquipWeapon(it) },
                    onBuyAmmo = { viewModel.buyAmmoRefill() },
                    onClose = { viewModel.navigateBack() }
                )
            }

            EventToastBanner(banner = banner)
        }
    }
}
