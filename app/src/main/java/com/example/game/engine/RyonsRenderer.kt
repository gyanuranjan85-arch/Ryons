package com.example.game.engine

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.game.ActiveJobState
import com.example.game.AudioEngine
import com.example.game.ColliderBox
import com.example.game.GameScreenState
import com.example.game.GameSettings
import com.example.game.GraphicsQuality
import com.example.game.HudSnapshot
import com.example.game.InteractType
import com.example.game.InteractableItem
import com.example.game.JobType
import com.example.game.LocationInfo
import com.example.game.MapDot
import com.example.game.OutfitStyle
import com.example.game.RoutePoint
import com.example.game.STARTING_CASH
import com.example.game.ShadowQuality
import com.example.game.ShopCategory
import com.example.game.WeaponType
import com.example.game.WeatherType
import com.example.game.entities.ArticulatedCharacterRig
import com.example.game.entities.VehicleMesh
import com.example.game.entities.WeaponMesh
import com.example.game.systems.JobSystem
import com.example.game.systems.NpcSystem
import com.example.game.systems.TrafficCar
import com.example.game.systems.TrafficSystem
import com.example.game.world.CityGeometry
import com.example.game.world.CityLayout
import com.example.game.world.ColliderGrid
import com.example.game.world.CityMeshBuilder
import com.example.game.world.CityRouter
import com.example.game.world.TerrainSystem
import com.example.game.world.WorldLocations
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.Calendar
import java.util.Locale
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

private class BulletTracer(
    var sx: Float, var sy: Float, var sz: Float,
    var ex: Float, var ey: Float, var ez: Float,
    var life: Float
)

private class ImpactSpark(
    var x: Float, var y: Float, var z: Float,
    var life: Float
)

class RyonsRenderer(
    private val audio: AudioEngine,
    private val onHudUpdate: (HudSnapshot) -> Unit,
    private val onShopRequested: (ShopCategory) -> Unit,
    private val onEventMessage: (title: String, message: String) -> Unit,
    private val onRewardEarned: (cash: Int, xp: Int) -> Unit
) : GLSurfaceView.Renderer {

    @Volatile var screenState: GameScreenState = GameScreenState.MAIN_MENU
    @Volatile var settings: GameSettings = GameSettings()
    @Volatile var joyX: Float = 0f
    @Volatile var joyY: Float = 0f
    @Volatile var sprintPressed: Boolean = false
    @Volatile var firePressed: Boolean = false
    @Volatile var aimPressed: Boolean = false
    @Volatile var driveGas: Float = 0f
    @Volatile var driveBrake: Float = 0f
    @Volatile var driveSteer: Float = 0f
    @Volatile var handbrakePressed: Boolean = false
    @Volatile private var jumpQueued: Boolean = false
    @Volatile private var interactQueued: Boolean = false
    @Volatile private var exitVehicleQueued: Boolean = false
    @Volatile private var hornQueued: Boolean = false
    @Volatile private var reloadQueued: Boolean = false
    @Volatile private var singleFireQueued: Boolean = false

    @Volatile private var camYawDelta: Float = 0f
    @Volatile private var camPitchDelta: Float = 0f
    @Volatile private var charPreviewYawDelta: Float = 0f

    @Volatile private var pendingOutfitId: String? = null
    @Volatile private var pendingWeaponId: String? = null
    @Volatile private var pendingTeleport: Triple<Float, Float, Float>? = null
    @Volatile private var pendingManualHour: Float? = null
    @Volatile private var pendingWaypoint: Pair<Float, Float>? = null
    @Volatile private var pendingJobStart: JobType? = null
    @Volatile private var cancelJobQueued: Boolean = false
    @Volatile private var clearWaypointQueued: Boolean = false
    @Volatile private var spawnCarMeshIdx: Int? = null
    @Volatile private var pendingCarPaint: Pair<String, Int>? = null
    @Volatile private var pendingRepairCarId: String? = null
    @Volatile private var storeVehicleQueued: Boolean = false
    @Volatile private var boostRequestQueued: Boolean = false
    @Volatile private var staminaFillQueued: Boolean = false
    @Volatile private var ammoRefillQueued: Boolean = false
    @Volatile private var resetStateQueued: Boolean = false
    @Volatile var firstPersonCam: Boolean = false
    @Volatile var weatherType: WeatherType = WeatherType.CLEAR

    @Volatile var hudCash: Int = STARTING_CASH
    @Volatile var hudLevel: Int = 1
    @Volatile var hudXpProgress: Float = 0f
    @Volatile var hudHasGunLicense: Boolean = false
    @Volatile var hudJobsCompleted: Int = 0
    @Volatile var onJobCompleted: ((JobType, Int, Int) -> Unit)? = null
    @Volatile var onLocationEntered: ((LocationInfo) -> Unit)? = null
    @Volatile var onCarDamaged: ((String, Int) -> Unit)? = null
    private var lastLocationId: String = "loc_central_square"
    private var waypointLabel: String? = null
    private var terrainPitchVisual = 0f
    private var terrainRollVisual = 0f
    private var vehicleBrakeActive = false
    private var autoWeatherAccum = 0f

    // Player & Vehicle State
    private var playerX = CityLayout.PLAYER_SPAWN_X
    private var playerY = CityLayout.Y_WALK_GROUND
    private var playerZ = CityLayout.PLAYER_SPAWN_Z
    private var playerVy = 0f
    private var playerYaw = 180f
    private var playerGrounded = true
    private var playerSpeed = 0f
    private var playerAnimPhase = 0f
    private var footstepAccum = 0f
    private var interactAnim = 0f
    private var landRecover = 0f
    private var stamina = 1f
    private var speedBoostTimer = 0f
    private var currentOutfitId = "urban_noir"
    private var manualTimeOfDay = 16.5f
    private var currentHour = 16.5f
    private var distanceTraveled = 0f
    private var distanceRewardAccum = 0f

    // Vehicle & Animated Carjack Sequence
    private var activeVehicleIndex: Int = -1
    private var carjackCarIndex: Int = -1
    private var carjackTimer: Float = 0f
    private var carjackDuration: Float = 0.85f
    private var carjackStartX: Float = 0f
    private var carjackStartZ: Float = 0f
    private var carjackEjected: Boolean = false
    private var vehicleSpeed = 0f
    private var vehicleLatVel = 0f
    private var vehicleSteerVisual = 0f
    private var vehiclePitchVisual = 0f
    private var vehicleRollVisual = 0f
    private var vehicleGear = 1

    // Job System
    private val jobSystem = JobSystem()
    private var activeJob: ActiveJobState? = null

    // Combat / Weapons State (starts strictly UNARMED!)
    private var currentWeapon: WeaponType = WeaponType.UNARMED
    private val magAmmo = HashMap<WeaponType, Int>().apply {
        WeaponType.SHOP_LIST.forEach { put(it, it.magSize) }
    }
    private val reserveAmmo = HashMap<WeaponType, Int>().apply {
        WeaponType.SHOP_LIST.forEach { put(it, it.magSize * 6) }
    }
    private var fireCooldown = 0f
    private var reloadTimer = 0f
    private var recoilKick = 0f
    private var muzzleFlashAlpha = 0f
    private var hitMarkerAlpha = 0f
    private var aimBlend = 0f
    private val tracers = ArrayList<BulletTracer>(16)
    private val sparks = ArrayList<ImpactSpark>(16)
    private val rng = Random(404)

    // Road-wise GPS Navigation
    private var waypointX: Float? = null
    private var waypointZ: Float? = null
    private var routePoints: List<RoutePoint> = emptyList()
    private var routeDistMeters: Int = 0
    private var routeRefreshAccum = 0f

    private var camYaw = 180f
    private var camPitch = 13f
    private var charPreviewYaw = 200f
    private var menuOrbitAngle = 0f
    private var overlookTimer = 0f
    private var overlookCamX = 0f
    private var overlookCamY = 0f
    private var overlookCamZ = 0f
    private var overlookLookX = 0f
    private var overlookLookY = 0f
    private var overlookLookZ = 0f
    private var worldClock = 0f
    private var lastFrameNanos = 0L
    private var hudEmitAccum = 0f
    private var fpsFrames = 0
    private var fpsAccum = 0f
    private var currentFps = 60

    // GL Resources
    private var worldShader: WorldShader? = null
    private var skyShader: SkyShader? = null
    private var waterShader: WaterShader? = null
    private var overlayShader: OverlayQuadShader? = null
    private var particleShader: ParticleShader? = null
    private var postPipeline: PostProcessPipeline? = null
    private val particleSystem = ParticleSystem(650)
    private var textures: ProceduralTextures? = null
    private var city: CityGeometry? = null
    private var playerRig: ArticulatedCharacterRig? = null
    private val npcRigs = mutableListOf<ArticulatedCharacterRig>()
    private val carMeshes = mutableListOf<GlMesh>()
    private val weaponMeshes = HashMap<WeaponType, GlMesh>()
    private var weaponUploadIdx = 0
    private var muzzleFlashMesh: GlMesh? = null
    private var skyDomeBuf: FloatBuffer? = null
    private var skyDomeVerts = 0
    private var unitQuadBuf: FloatBuffer? = null
    private var signalBulbMesh: GlMesh? = null
    private var sparkMesh: GlMesh? = null

    private val colliders = ColliderGrid(CityLayout.buildColliders())
    private var propSolids = ColliderGrid()
    private var foliageShader: FoliageShader? = null
    private val frustum = Array(6) { FloatArray(4) }
    private val npcSystem = NpcSystem()
    private val trafficSystem = TrafficSystem()

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val skyVpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val lightViewMatrix = FloatArray(16)
    private val lightProjMatrix = FloatArray(16)
    private val lightVpMatrix = FloatArray(16)
    private val sunScreenVec = FloatArray(4)
    private val sunWorldVec = FloatArray(4)
    private var rainWetness = 0f
    private var particleDustAccum = 0f
    private var particleExhaustAccum = 0f
    private var particleSmokeAccum = 0f
    private var builtTexScale = 1
    private var startupFrames = 0
    private var screenW = 1280
    private var screenH = 720
    private var camX = CityLayout.PLAYER_SPAWN_X
    private var camY = 8f
    private var camZ = CityLayout.PLAYER_SPAWN_Z + 12f
    private var camFwdX = 0f
    private var camFwdY = 0f
    private var camFwdZ = -1f
    private var camRightX = 1f
    private var camRightZ = 0f
    private var nearLampX = 10f
    private var nearLampY = 6.4f
    private var nearLampZ = 40f

    fun initFromSave(
        x: Float, y: Float, z: Float, yaw: Float,
        outfitId: String, weaponId: String, manualTime: Float, distance: Float,
        loadedSettings: GameSettings
    ) {
        // Strictly validate safe dry spawn so player NEVER spawns inside water, a car, or a building
        val safeStart = isSafeDrySpot(x, z, 0.8f)
        playerX = if (safeStart) x.coerceIn(-1720f, 1720f) else CityLayout.PLAYER_SPAWN_X
        playerZ = if (safeStart) z.coerceIn(-1720f, 1720f) else CityLayout.PLAYER_SPAWN_Z
        playerY = maxOf(y, TerrainSystem.groundHeight(playerX, playerZ))
        playerYaw = yaw
        camYaw = yaw
        currentOutfitId = outfitId
        pendingOutfitId = outfitId
        currentWeapon = WeaponType.byId(weaponId)
        pendingWeaponId = weaponId
        manualTimeOfDay = manualTime
        distanceTraveled = distance
        settings = loadedSettings
    }

    fun getPositionForSave(): FloatArray = floatArrayOf(playerX, playerY, playerZ, playerYaw, distanceTraveled)

    fun queueJump() { jumpQueued = true }
    fun queueInteract() { interactQueued = true }
    fun queueExitVehicle() { exitVehicleQueued = true }
    fun queueHorn() { hornQueued = true }
    fun queueReload() { reloadQueued = true }
    fun queueFireTap() { singleFireQueued = true }
    fun queueSpeedBoost() { boostRequestQueued = true }
    fun queueFillStamina() { staminaFillQueued = true }
    fun queueRefillAmmo() { ammoRefillQueued = true }

    fun spawnVehicleNearPlayer(meshIdx: Int) {
        spawnCarMeshIdx = meshIdx.coerceIn(0, trafficSystem.carSpecs.lastIndex)
    }

    fun paintVehicle(vehicleId: String, colorHex: Int) {
        pendingCarPaint = vehicleId to colorHex
    }

    fun repairVehicle(vehicleId: String) {
        pendingRepairCarId = vehicleId
    }

    fun storeCurrentVehicle() {
        storeVehicleQueued = true
    }

    fun toggleFirstPersonCam() {
        firstPersonCam = !firstPersonCam
    }

    fun setWeather(weather: WeatherType) {
        weatherType = weather
        autoWeatherAccum = 0f
    }

    fun setCarColorsFromSave(colors: Map<String, Int>, damage: Map<String, Int>) {
        colors.forEach { (id, col) -> trafficSystem.setPaintColor(id, col) }
        damage.forEach { (id, dmg) ->
            val idx = trafficSystem.meshIndexForVehicleId(id)
            trafficSystem.cars.forEach { if (it.meshIndex == idx) it.health = (100 - dmg).coerceIn(10, 100).toFloat() }
        }
    }

    fun addCameraDrag(dx: Float, dy: Float) {
        if (screenState == GameScreenState.CHARACTER) {
            charPreviewYawDelta += dx * 0.42f
            return
        }
        val sens = settings.cameraSensitivity
        camYawDelta -= dx * 0.22f * sens
        camPitchDelta += (if (settings.invertY) -dy else dy) * 0.16f * sens
    }

    fun selectOutfit(outfitId: String) { pendingOutfitId = outfitId }
    fun selectWeapon(weaponId: String) { pendingWeaponId = weaponId }
    fun startJob(type: JobType) { pendingJobStart = type }
    fun cancelJob() { cancelJobQueued = true }
    fun teleportTo(x: Float, z: Float, yaw: Float) {
        pendingTeleport = Triple(x, z, yaw)
        overlookTimer = 0f
    }
    fun setManualHour(hour: Float) { pendingManualHour = hour.coerceIn(0f, 23.99f) }
    fun setWaypoint(x: Float, z: Float, label: String? = null) {
        pendingWaypoint = x to z
        waypointLabel = label
    }
    fun clearWaypoint() { clearWaypointQueued = true }
    fun resetProgress() { resetStateQueued = true }

    fun release() {
        postPipeline?.release()
        particleSystem.release()
        textures?.release()
        city?.release()
        playerRig?.release()
        npcRigs.forEach { it.release() }
        npcRigs.clear()
        carMeshes.forEach { it.release() }
        carMeshes.clear()
        weaponMeshes.values.forEach { it.release() }
        weaponMeshes.clear()
        muzzleFlashMesh?.release()
        signalBulbMesh?.release()
        sparkMesh?.release()
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_BACK)
        GLES20.glClearColor(0.08f, 0.12f, 0.18f, 1f)

        // Instant first-frame setup (< 40 ms) so Android SurfaceSyncGroup never times out at 1000 ms
        worldShader = null
        foliageShader = null
        waterShader = null
        overlayShader = null
        particleShader = null
        postPipeline = null
        city = null
        playerRig = null
        npcRigs.clear()
        carMeshes.clear()
        weaponMeshes.clear()
        weaponUploadIdx = 0
        startupFrames = 0

        skyShader = SkyShader()
        builtTexScale = if (settings.graphicsQuality == GraphicsQuality.HIGH) 2 else 1
        textures = ProceduralTextures(texScale = builtTexScale)
        buildSkyDome()
        buildUnitQuad()

        lastFrameNanos = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        screenW = width.coerceAtLeast(1)
        screenH = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, screenW, screenH)
        updateProjection()
    }

    private fun updateProjection() {
        val aspect = screenW.toFloat() / screenH.toFloat()
        val far = (settings.graphicsQuality.drawDistance + 440f).coerceAtLeast(620f)
        // Higher near plane (0.65f) triples depth-buffer precision across the entire city!
        Matrix.perspectiveM(projMatrix, 0, if (aimBlend > 0.1f) (56f - aimBlend * 11f) else 56f, aspect, 0.65f, far)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val rawDt = (now - lastFrameNanos) / 1_000_000_000f
        lastFrameNanos = now
        val dt = rawDt.coerceIn(0.001f, 0.05f)

        fpsFrames++
        fpsAccum += rawDt
        if (fpsAccum >= 0.5f) {
            currentFps = (fpsFrames / fpsAccum).toInt().coerceIn(1, 144)
            fpsFrames = 0; fpsAccum = 0f
        }

        processPendingCommands()

        // Non-blocking progressive frame-by-frame asset, PBR texture & pipeline streaming
        // Frame 0 skips all heavy work so the very first swap finishes in <40ms (zero SurfaceSyncGroup timeout)
        if (startupFrames >= 1) {
            when {
                worldShader == null -> { worldShader = WorldShader(); foliageShader = FoliageShader() }
                waterShader == null -> {
                    waterShader = WaterShader()
                    overlayShader = OverlayQuadShader()
                    particleShader = ParticleShader()
                    particleSystem.initGl()
                }
                signalBulbMesh == null -> {
                    val sb = MeshBuilder(32)
                    sb.ellipsoid(0f, 0f, 0f, 0.24f, 0.24f, 0.24f, 4, 5, 0xFFFFFFFF.toInt(), emissive = 1.0f)
                    signalBulbMesh = sb.build()
                    val mf = MeshBuilder(32)
                    mf.ellipsoid(0f, 0f, 0f, 0.16f, 0.16f, 0.26f, 4, 5, 0xFFFFD86A.toInt(), emissive = 1.0f)
                    muzzleFlashMesh = mf.build()
                    val sp = MeshBuilder(24)
                    sp.ellipsoid(0f, 0f, 0f, 0.18f, 0.18f, 0.18f, 3, 4, 0xFFFFE08A.toInt(), emissive = 1.0f)
                    sparkMesh = sp.build()
                }
                city == null -> {
                    textures?.let { t -> CityMeshBuilder.build(t).also { city = it; propSolids = ColliderGrid(it.solids) } }
                    playerRig = ArticulatedCharacterRig(OutfitStyle.byId(currentOutfitId), detailed = true)
                }
                textures?.isFullyLoaded == false -> {
                    textures?.stepStreamingUpload()
                }
                postPipeline == null -> {
                    postPipeline = PostProcessPipeline()
                }
                npcRigs.size < npcSystem.npcOutfits.size -> {
                    val i = npcRigs.size
                    npcRigs.add(
                        ArticulatedCharacterRig(npcSystem.npcOutfits[i], female = i % 2 == 1, build = 0.93f + (i % 3) * 0.065f)
                    )
                }
                carMeshes.size < trafficSystem.carSpecs.size -> {
                    val (type, col) = trafficSystem.carSpecs[carMeshes.size]
                    carMeshes.add(VehicleMesh.build(type, col))
                }
                weaponUploadIdx < WeaponType.SHOP_LIST.size -> {
                    val wt = WeaponType.SHOP_LIST[weaponUploadIdx++]
                    WeaponMesh.build(wt)?.let { weaponMeshes[wt] = it }
                }
            }
        }
        startupFrames++

        val activeSim = screenState == GameScreenState.PLAYING ||
            screenState == GameScreenState.MAIN_MENU ||
            screenState == GameScreenState.MODE_SELECT ||
            screenState == GameScreenState.CHARACTER

        // Real-time local clock day/night cycle
        if (settings.useRealTimeClock) {
            val cal = Calendar.getInstance()
            currentHour = cal.get(Calendar.HOUR_OF_DAY) +
                cal.get(Calendar.MINUTE) / 60f +
                cal.get(Calendar.SECOND) / 3600f
        } else {
            currentHour = manualTimeOfDay
        }

        if (activeSim) {
            worldClock += dt
            trafficSystem.update(
                dt, settings.graphicsQuality.maxCars, worldClock,
                playerX, playerZ, npcSystem.agents, settings.graphicsQuality.maxNpcs
            )
            npcSystem.update(
                dt, settings.graphicsQuality.maxNpcs, playerX, playerZ,
                colliders, trafficSystem, settings.graphicsQuality.maxCars
            )
            updateCombatFx(dt)

            if (screenState == GameScreenState.PLAYING) {
                when {
                    carjackCarIndex >= 0 -> updateCarjackSequence(dt)
                    activeVehicleIndex >= 0 -> updateDriving(dt)
                    else -> updateOnFoot(dt)
                }
                updateActiveJob(dt)
                // Refresh road-wise GPS route periodically while moving
                val wx = waypointX; val wz = waypointZ
                if (wx != null && wz != null) {
                    routeRefreshAccum += dt
                    if (routeRefreshAccum >= 0.45f) {
                        routeRefreshAccum = 0f
                        val (pts, distM) = CityRouter.computeRoadRoute(playerX, playerZ, wx, wz)
                        routePoints = pts
                        routeDistMeters = distM
                    }
                }
            } else if (screenState == GameScreenState.CHARACTER) {
                playerAnimPhase += dt * 1.3f
                playerSpeed = 0f
                charPreviewYaw += charPreviewYawDelta
                charPreviewYawDelta = 0f
            } else {
                menuOrbitAngle += dt * 5.2f
                playerAnimPhase += dt * 1.2f
            }
        }

        // Dynamic sky/sun/moon/atmosphere palette
        val sunAngle = ((currentHour - 6f) / 12f) * PI.toFloat()
        val sunElev = sin(sunAngle)
        val sunX = cos(sunAngle) * 0.85f
        val sunY = sunElev.coerceAtLeast(0.08f)
        val sunZ = -0.35f
        val sLen = hypot(sunX, hypot(sunY, sunZ))
        val ldx = sunX / sLen; val ldy = sunY / sLen; val ldz = sunZ / sLen

        val nightFactor = smoothStep(0.18f, -0.18f, sunElev)
        val sunsetFactor = (1f - abs(sunElev - 0.14f) / 0.36f).coerceIn(0f, 1f) * (1f - nightFactor * 0.55f)
        audio.setNightFactor(nightFactor)

        // Smooth dynamic rain wetness transition on roads, concrete & rock
        val targetWet = if (weatherType == WeatherType.RAIN) 1f else 0f
        rainWetness += (targetWet - rainWetness) * (dt * if (targetWet > rainWetness) 0.45f else 0.14f).coerceAtMost(1f)

        val wxFactor = when (weatherType) {
            WeatherType.CLEAR -> 0f
            WeatherType.OVERCAST -> 0.48f
            WeatherType.RAIN -> 0.72f
            WeatherType.FOG -> 0.85f
        }
        val zR = lerp(lerp(lerp(0.14f, 0.24f, sunsetFactor), 0.03f, nightFactor), lerp(0.38f, 0.05f, nightFactor), wxFactor)
        val zG = lerp(lerp(lerp(0.46f, 0.26f, sunsetFactor), 0.06f, nightFactor), lerp(0.44f, 0.07f, nightFactor), wxFactor)
        val zB = lerp(lerp(lerp(0.86f, 0.54f, sunsetFactor), 0.16f, nightFactor), lerp(0.52f, 0.11f, nightFactor), wxFactor)

        val hR = lerp(lerp(lerp(0.66f, 0.98f, sunsetFactor), 0.08f, nightFactor), lerp(0.54f, 0.09f, nightFactor), wxFactor)
        val hG = lerp(lerp(lerp(0.82f, 0.54f, sunsetFactor), 0.12f, nightFactor), lerp(0.59f, 0.12f, nightFactor), wxFactor)
        val hB = lerp(lerp(lerp(0.96f, 0.36f, sunsetFactor), 0.22f, nightFactor), lerp(0.65f, 0.17f, nightFactor), wxFactor)

        val sR = lerp(lerp(1.0f, 1.0f, sunsetFactor), 0.36f, nightFactor) * (1f - wxFactor * 0.45f)
        val sG = lerp(lerp(0.97f, 0.68f, sunsetFactor), 0.44f, nightFactor) * (1f - wxFactor * 0.40f)
        val sB = lerp(lerp(0.89f, 0.40f, sunsetFactor), 0.68f, nightFactor) * (1f - wxFactor * 0.30f)

        val skyAmbR = lerp(lerp(0.48f, 0.54f, sunsetFactor), 0.20f, nightFactor)
        val skyAmbG = lerp(lerp(0.56f, 0.44f, sunsetFactor), 0.24f, nightFactor)
        val skyAmbB = lerp(lerp(0.72f, 0.46f, sunsetFactor), 0.38f, nightFactor)

        val grdAmbR = lerp(lerp(0.32f, 0.36f, sunsetFactor), 0.11f, nightFactor)
        val grdAmbG = lerp(lerp(0.30f, 0.28f, sunsetFactor), 0.12f, nightFactor)
        val grdAmbB = lerp(lerp(0.28f, 0.24f, sunsetFactor), 0.17f, nightFactor)

        val baseFog = when (settings.graphicsQuality) {
            GraphicsQuality.LOW -> 0.0038f
            GraphicsQuality.MEDIUM -> 0.0024f
            GraphicsQuality.HIGH -> 0.00155f
        }
        val fogDensity = when (weatherType) {
            WeatherType.CLEAR -> baseFog
            WeatherType.OVERCAST -> baseFog * 1.45f
            WeatherType.RAIN -> baseFog * 1.95f
            WeatherType.FOG -> baseFog * 3.05f
        }

        updateCamera(dt)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)
        updateFrustum()

        val cityGeo = city
        val ws = worldShader
        val tex = textures
        val pipeline = postPipeline
        if (cityGeo == null || ws == null || tex == null) {
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
            GLES20.glViewport(0, 0, screenW, screenH)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
            drawSky(ldx, ldy, ldz, zR, zG, zB, hR, hG, hB, sR, sG, sB, nightFactor, wxFactor, hdrMode = false)
            return
        }

        // Update 3D GPU environmental + vehicle particles
        if (activeSim) {
            emitVehicleParticles(dt, settings.graphicsQuality.maxParticles)
            particleSystem.update(dt, camX, camY, camZ, weatherType, sunsetFactor, nightFactor, worldClock, settings.graphicsQuality.maxParticles)
        }

        if (nightFactor > 0.08f || rainWetness > 0.3f) {
            var bestD = Float.MAX_VALUE
            for (lp in cityGeo.streetLights) {
                val d = distSq(lp.x, lp.z, playerX, playerZ)
                if (d < bestD) { bestD = d; nearLampX = lp.x; nearLampY = lp.y; nearLampZ = lp.z }
            }
        }

        val qual = settings.graphicsQuality
        val effectiveShadowSize = when (settings.shadowQuality) {
            ShadowQuality.OFF -> 0
            ShadowQuality.STANDARD -> qual.shadowMapSize.coerceAtMost(512)
            ShadowQuality.HIGH -> qual.shadowMapSize
        }
        val usePost = pipeline?.ensureTargets(screenW, screenH, qual.enablePostProcess, effectiveShadowSize) == true
        val shadowReady = effectiveShadowSize > 0 && pipeline?.shadowTarget != null
        val drawLimit = qual.drawDistance
        val carCount = (qual.maxCars + trafficSystem.parkedCount).coerceAtMost(trafficSystem.cars.size)
        val maxNpcs = qual.maxNpcs.coerceAtMost(npcSystem.agents.size)

        // === PASS 1: DIRECTIONAL SOFT SHADOW MAP PASS (texel-snapped ortho around player) ===
        if (shadowReady && pipeline != null) {
            renderShadowMapPass(pipeline, cityGeo, ldx, ldy, ldz, carCount)
        } else {
            Matrix.setIdentityM(lightVpMatrix, 0)
        }

        // === PASS 2: LINEAR SCENE DEPTH PREPASS (SSAO + DoF + Volumetric God-Rays) ===
        val farPlane = (qual.drawDistance + 440f).coerceAtLeast(620f)
        if (usePost && pipeline != null && (qual.enableSsao || qual.enableVolumetrics || qual.enableDof)) {
            renderDepthPrepass(pipeline, cityGeo, farPlane, drawLimit, carCount)
        }

        // === PASS 3: MAIN HDR PBR SCENE PASS ===
        if (usePost && pipeline != null) {
            pipeline.sceneTarget?.bind()
        } else {
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
            GLES20.glViewport(0, 0, screenW, screenH)
        }

        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        drawSky(ldx, ldy, ldz, zR, zG, zB, hR, hG, hB, sR, sG, sB, nightFactor, wxFactor, usePost)

        GLES20.glUseProgram(ws.program)
        GLES20.glEnableVertexAttribArray(ws.aPos)
        GLES20.glEnableVertexAttribArray(ws.aNorm)
        GLES20.glEnableVertexAttribArray(ws.aUv)
        GLES20.glEnableVertexAttribArray(ws.aColor)
        GLES20.glEnableVertexAttribArray(ws.aEmissive)

        GLES20.glUniform3f(ws.uSunDir, ldx, ldy, ldz)
        GLES20.glUniform3f(ws.uSunColor, sR, sG, sB)
        GLES20.glUniform3f(ws.uSkyColor, skyAmbR, skyAmbG, skyAmbB)
        GLES20.glUniform3f(ws.uHorizonColor, hR, hG, hB)
        GLES20.glUniform3f(ws.uGroundColor, grdAmbR, grdAmbG, grdAmbB)
        GLES20.glUniform3f(ws.uFogColor, hR, hG, hB)
        GLES20.glUniform1f(ws.uFogDensity, fogDensity)
        GLES20.glUniform3f(ws.uCameraPos, camX, camY, camZ)
        GLES20.glUniform1f(ws.uNightFactor, nightFactor)
        GLES20.glUniform1f(ws.uRainWetness, rainWetness)
        GLES20.glUniform3f(ws.uStreetLampNear, nearLampX, nearLampY, nearLampZ)
        GLES20.glUniform1f(ws.uCharacterBoost, 0f)
        GLES20.glUniform1f(ws.uHdrMode, if (usePost) 1f else 0f)
        GLES20.glUniform1f(ws.uUseNormalMap, if (qual.enableNormalMaps) 1f else 0f)
        GLES20.glUniformMatrix4fv(ws.uLightVp, 1, false, lightVpMatrix, 0)

        val shadowModeFloat = when {
            !shadowReady -> 0f
            effectiveShadowSize >= 1024 -> 2f
            else -> 1f
        }
        GLES20.glUniform1f(ws.uShadowMode, shadowModeFloat)
        GLES20.glUniform1f(ws.uShadowTexelSize, if (shadowReady) 1f / effectiveShadowSize.toFloat() else 0.001f)

        // Bind sampler slots 0=Albedo, 1=Normal, 2=ORM, 3=ShadowMap
        GLES20.glUniform1i(ws.uTex, 0)
        GLES20.glUniform1i(ws.uNormalTex, 1)
        GLES20.glUniform1i(ws.uOrmTex, 2)
        GLES20.glUniform1i(ws.uShadowMap, 3)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE3)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, pipeline?.shadowTarget?.texId ?: tex.white)

        Matrix.setIdentityM(modelMatrix, 0)
        GLES20.glUniformMatrix4fv(ws.uModel, 1, false, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(ws.uMvp, 1, false, vpMatrix, 0)

        // Spatial chunk culling with full per-material PBR texture sets!
        for (chunk in cityGeo.chunks) {
            if (chunk.cutout || chunk.shadowOnly || !inView(chunk.mesh)) continue
            if (!chunk.alwaysDraw) {
                val d = hypot(chunk.mesh.centerX - camX, chunk.mesh.centerZ - camZ)
                val maxAllowed = minOf(chunk.maxDist, drawLimit + chunk.mesh.radius + 95f)
                if (d > maxAllowed && chunk.mesh.radius < 450f) continue
            }
            val pbr = tex.pbrFor(chunk.textureId)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, pbr.albedoId)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, pbr.normalId)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE2)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, pbr.ormId)

            GLES20.glUniform1f(ws.uRoughness, pbr.defaultRoughness)
            GLES20.glUniform1f(ws.uMetallic, pbr.defaultMetallic)
            GLES20.glUniform1f(ws.uNormalStrength, if (qual.enableNormalMaps) pbr.normalStrength else 0f)
            GLES20.glUniform1f(ws.uRainPorosity, pbr.rainPorosity)
            GLES20.glUniform1f(ws.uClearcoat, if (qual.enableReflections) pbr.clearcoat else 0f)
            GLES20.glUniform1f(ws.uSpecPower, if (qual.enableReflections) chunk.specPower else 0.12f)
            GLES20.glUniform1f(ws.uWindowGlow, chunk.windowGlow)
            chunk.mesh.draw(ws.aPos, ws.aNorm, ws.aUv, ws.aColor, ws.aEmissive)
        }

        // Leaf cards go through their own alpha-tested shader, then the world shader resumes.
        foliageShader?.let { fs ->
            GLES20.glUseProgram(fs.program)
            val attribs = intArrayOf(fs.aPos, fs.aNorm, fs.aUv, fs.aColor, fs.aSway)
            for (a in attribs) if (a >= 0) GLES20.glEnableVertexAttribArray(a)
            GLES20.glUniformMatrix4fv(fs.uMvp, 1, false, vpMatrix, 0)
            GLES20.glUniform1f(fs.uTime, worldClock)
            GLES20.glUniform1i(fs.uTex, 0)
            GLES20.glUniform3f(fs.uSunDir, ldx, ldy, ldz)
            GLES20.glUniform3f(fs.uSunColor, sR, sG, sB)
            GLES20.glUniform3f(fs.uSkyColor, skyAmbR, skyAmbG, skyAmbB)
            GLES20.glUniform3f(fs.uGroundColor, grdAmbR, grdAmbG, grdAmbB)
            GLES20.glUniform3f(fs.uFogColor, hR, hG, hB)
            GLES20.glUniform1f(fs.uFogDensity, fogDensity)
            GLES20.glUniform3f(fs.uCameraPos, camX, camY, camZ)
            GLES20.glUniform1f(fs.uHdrMode, if (usePost) 1f else 0f)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex.foliage)
            GLES20.glDisable(GLES20.GL_CULL_FACE)
            for (chunk in cityGeo.chunks) {
                if (!chunk.cutout || !inView(chunk.mesh)) continue
                val d = hypot(chunk.mesh.centerX - camX, chunk.mesh.centerZ - camZ)
                if (d > minOf(chunk.maxDist, drawLimit + chunk.mesh.radius + 95f)) continue
                chunk.mesh.draw(fs.aPos, fs.aNorm, fs.aUv, fs.aColor, fs.aSway)
            }
            for (a in attribs) if (a >= 0) GLES20.glDisableVertexAttribArray(a)
            GLES20.glEnable(GLES20.GL_CULL_FACE)
            GLES20.glUseProgram(ws.program)
            for (a in intArrayOf(ws.aPos, ws.aNorm, ws.aUv, ws.aColor, ws.aEmissive)) if (a >= 0) GLES20.glEnableVertexAttribArray(a)
        }

        // Bind flat normal/ORM for dynamic characters & vehicles (distinct material constants)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex.flatNormal)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE2)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex.neutralOrm)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glUniform1f(ws.uUseNormalMap, 0f)
        GLES20.glUniform1f(ws.uNormalStrength, 0f)

        // Player Character (matte cloth/skin PBR profile)
        GLES20.glUniform1f(ws.uRoughness, 0.78f)
        GLES20.glUniform1f(ws.uMetallic, 0.04f)
        GLES20.glUniform1f(ws.uClearcoat, 0f)
        GLES20.glUniform1f(ws.uRainPorosity, 0.48f)
        GLES20.glUniform1f(ws.uCharacterBoost, 1.0f)
        if (activeVehicleIndex < 0) {
            val pSpeedRatio = (playerSpeed / 7.2f).coerceIn(0f, 1f)
            val airborne = if (playerGrounded) 0f else 1f
            val rBlend = if (reloadTimer > 0f && currentWeapon.reloadTime > 0f) (1f - reloadTimer / currentWeapon.reloadTime).coerceIn(0f, 1f) else 0f
            playerRig?.draw(
                ws, vpMatrix, tex.white,
                playerX, playerY, playerZ, playerYaw,
                pSpeedRatio, playerAnimPhase, airborne, interactAnim,
                aimBlend = aimBlend, aimPitchDeg = -camPitch, reloadBlend = rBlend, recoilKick = recoilKick,
                heldWeapon = if (carjackCarIndex < 0 && currentWeapon != WeaponType.UNARMED) weaponMeshes[currentWeapon] else null,
                muzzleFlashMesh = muzzleFlashMesh, muzzleFlashAlpha = muzzleFlashAlpha, crouch = landRecover
            )
        }

        // NPC Pedestrians
        GLES20.glUniform1f(ws.uCharacterBoost, 0.88f)
        val npcCullSq = (drawLimit * 0.72f) * (drawLimit * 0.72f)
        for (i in 0 until maxNpcs) {
            val a = npcSystem.agents[i]
            if (distSq(a.x, a.z, camX, camZ) > npcCullSq) continue
            val rig = npcRigs.getOrNull(a.outfitIndex) ?: continue
            val spd = (a.curSpeed / 7.2f).coerceIn(0f, 1f)
            val npcY = TerrainSystem.groundHeight(a.x, a.z)
            rig.draw(ws, vpMatrix, tex.white, a.x, npcY, a.z, a.yaw, spd, a.animPhase, 0f, if (a.ejectedTimer > 0f) 0.9f else 0f, a.scale)
        }

        // Vehicles (metallic clearcoat automotive paint PBR profile!)
        GLES20.glUniform1f(ws.uCharacterBoost, 0.65f)
        GLES20.glUniform1f(ws.uRoughness, 0.22f)
        GLES20.glUniform1f(ws.uMetallic, 0.64f)
        GLES20.glUniform1f(ws.uClearcoat, if (qual.enableReflections) 0.95f else 0.15f)
        GLES20.glUniform1f(ws.uRainPorosity, 0.30f)
        GLES20.glUniform1f(ws.uSpecPower, if (qual.enableReflections) 1.0f else 0.22f)
        GLES20.glUniform1f(ws.uWindowGlow, 0f)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex.white)
        val carCullSq = drawLimit * drawLimit
        for (i in 0 until carCount) {
            val c = trafficSystem.cars[i]
            if (distSq(c.x, c.z, camX, camZ) > carCullSq) continue
            val cMesh = carMeshes.getOrNull(c.meshIndex) ?: continue
            val carY = TerrainSystem.groundHeight(c.x, c.z) + 0.04f
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, c.x, carY, c.z)
            Matrix.rotateM(modelMatrix, 0, c.yaw, 0f, 1f, 0f)
            if (c.isPlayerDriven) {
                Matrix.rotateM(modelMatrix, 0, vehicleRollVisual + terrainRollVisual, 0f, 0f, 1f)
                Matrix.rotateM(modelMatrix, 0, vehiclePitchVisual + terrainPitchVisual, 1f, 0f, 0f)
            }
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(ws.uModel, 1, false, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(ws.uMvp, 1, false, mvpMatrix, 0)
            cMesh.draw(ws.aPos, ws.aNorm, ws.aUv, ws.aColor, ws.aEmissive)

            // Draw seated driver inside cabin with matte cloth material
            if ((c.hasDriver || c.isPlayerDriven) && !(c.isPlayerDriven && firstPersonCam) && distSq(c.x, c.z, camX, camZ) < 95f * 95f) {
                val yr = Math.toRadians(c.yaw.toDouble()).toFloat()
                val sn = sin(yr); val cs = cos(yr)
                val sx = c.x + c.type.seatX * cs + c.type.seatZ * sn
                val sz = c.z - c.type.seatX * sn + c.type.seatZ * cs
                val dRig = if (c.isPlayerDriven) playerRig else npcRigs.getOrNull(c.driverOutfitIndex)
                GLES20.glUniform1f(ws.uRoughness, 0.78f)
                GLES20.glUniform1f(ws.uMetallic, 0.04f)
                GLES20.glUniform1f(ws.uClearcoat, 0f)
                dRig?.draw(ws, vpMatrix, tex.white, sx, carY + c.type.seatY, sz, c.yaw, 0f, 0f, 0f, 0f, scale = 0.88f, seated = true)
                GLES20.glUniform1f(ws.uRoughness, 0.22f)
                GLES20.glUniform1f(ws.uMetallic, 0.64f)
                GLES20.glUniform1f(ws.uClearcoat, if (qual.enableReflections) 0.95f else 0.15f)
            }
        }

        // Crisp Vertical 3D Glowing Traffic Signal Bulbs (HDR bloom emitters!)
        drawTrafficSignalBulbs3D(ws, cityGeo, tex.white)

        // Bullet impact sparks in 3D
        sparkMesh?.let { sm ->
            GLES20.glUniform3f(ws.uSunColor, 1f, 0.9f, 0.55f)
            for (sp in sparks) {
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, sp.x, sp.y, sp.z)
                val s = (sp.life / 0.28f).coerceIn(0.2f, 1.4f)
                Matrix.scaleM(modelMatrix, 0, s, s, s)
                Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
                GLES20.glUniformMatrix4fv(ws.uModel, 1, false, modelMatrix, 0)
                GLES20.glUniformMatrix4fv(ws.uMvp, 1, false, mvpMatrix, 0)
                sm.draw(ws.aPos, ws.aNorm, ws.aUv, ws.aColor, ws.aEmissive)
            }
        }

        GLES20.glDisableVertexAttribArray(ws.aPos)
        GLES20.glDisableVertexAttribArray(ws.aNorm)
        GLES20.glDisableVertexAttribArray(ws.aUv)
        GLES20.glDisableVertexAttribArray(ws.aColor)
        GLES20.glDisableVertexAttribArray(ws.aEmissive)

        drawWater(cityGeo, ldx, ldy, ldz, sR, sG, sB, skyAmbR, skyAmbG, skyAmbB, hR, hG, hB, fogDensity, nightFactor, usePost)
        drawShadowsAndEffects(tex, cityGeo, ldx, ldz, nightFactor, maxNpcs, carCount, usePost)
        particleShader?.let { ps ->
            particleSystem.draw(ps, vpMatrix, tex.softGlow, camRightX, camRightZ, usePost)
        }

        // === PASS 4: FULL POST-PROCESSING PIPELINE (SSAO + Bloom + Volumetric + ACES + Grade) ===
        if (usePost && pipeline != null) {
            if (qual.enableSsao) {
                pipeline.runSsao(strength = if (qual == GraphicsQuality.HIGH) 0.72f else 0.44f, radius = 9.0f)
            }
            if (qual.enableBloom) {
                pipeline.runBloom(threshold = 0.88f)
            }

            var volActive = 0f
            if (qual.enableVolumetrics && nightFactor < 0.72f && weatherType != WeatherType.FOG) {
                sunWorldVec[0] = camX + ldx * 400f
                sunWorldVec[1] = camY + ldy * 400f
                sunWorldVec[2] = camZ + ldz * 400f
                sunWorldVec[3] = 1f
                Matrix.multiplyMV(sunScreenVec, 0, vpMatrix, 0, sunWorldVec, 0)
                if (sunScreenVec[3] > 0.1f) {
                    val su = (sunScreenVec[0] / sunScreenVec[3]) * 0.5f + 0.5f
                    val sv = (sunScreenVec[1] / sunScreenVec[3]) * 0.5f + 0.5f
                    if (su in -0.4f..1.4f && sv in -0.4f..1.4f) {
                        val shaftInt = (0.34f + sunsetFactor * 0.42f) * (1f - wxFactor * 0.65f) * (1f - nightFactor)
                        pipeline.runVolumetrics(su, sv, sR, sG * 0.94f, sB * 0.82f, shaftInt)
                        volActive = shaftInt
                    }
                }
            }

            // Dynamic cinematic color grading matched smoothly to Time-of-Day & Weather
            val exposure = lerp(lerp(0.98f, 1.06f, sunsetFactor), 1.24f, nightFactor) * lerp(1f, 0.92f, wxFactor)
            val contrast = lerp(1.06f, 1.12f, sunsetFactor) * lerp(1f, 0.95f, wxFactor)
            val saturation = lerp(1.04f, 1.10f, sunsetFactor) * lerp(1f, 0.82f, wxFactor)
            val shR = lerp(0.96f, 0.90f, nightFactor)
            val shG = lerp(0.98f, 0.96f, nightFactor)
            val shB = lerp(1.03f, 1.09f, nightFactor)
            val hiR = lerp(1.02f, 1.08f, sunsetFactor)
            val hiG = lerp(1.01f, 0.99f, sunsetFactor)
            val hiB = lerp(0.99f, 0.92f, sunsetFactor)

            pipeline.compositeToScreen(
                viewportW = screenW, viewportH = screenH,
                bloomStrength = if (qual.enableBloom) (if (nightFactor > 0.35f) 0.34f else 0.22f) else 0f,
                ssaoStrength = if (qual.enableSsao) (if (qual == GraphicsQuality.HIGH) 0.80f else 0.48f) else 0f,
                volStrength = if (qual.enableVolumetrics && volActive > 0.01f) 0.68f else 0f,
                dofStrength = if (qual.enableDof) (if (overlookTimer > 0f || aimBlend > 0.25f) 0.42f else 0.16f) else 0f,
                exposure = exposure,
                contrast = contrast,
                saturation = saturation,
                shadowTintR = shR, shadowTintG = shG, shadowTintB = shB,
                hiTintR = hiR, hiTintG = hiG, hiTintB = hiB
            )
        }

        hudEmitAccum += dt
        if (hudEmitAccum >= 0.08f) {
            hudEmitAccum = 0f
            emitHudSnapshot(nightFactor > 0.45f)
        }
    }

    private fun emitVehicleParticles(dt: Float, budget: Int) {
        val driven = trafficSystem.cars.getOrNull(activeVehicleIndex) ?: return
        val spd = abs(vehicleSpeed)
        val yr = Math.toRadians(driven.yaw.toDouble()).toFloat()
        val fx = sin(yr); val fz = cos(yr)
        val rx = -cos(yr); val rz = sin(yr)
        val gy = TerrainSystem.groundHeight(driven.x, driven.z)
        val onRoad = TerrainSystem.isNearCityRoad(driven.x, driven.z)

        // Tailpipe exhaust puffs when idling or accelerating
        particleExhaustAccum += dt * (if (driveGas > 0.2f) 11f else 3.5f)
        if (particleExhaustAccum >= 1f) {
            particleExhaustAccum = 0f
            val ex = driven.x - fx * (driven.type.halfL + 0.15f) + rx * 0.45f
            val ez = driven.z - fz * (driven.type.halfL + 0.15f) + rz * 0.45f
            particleSystem.emitExhaust(ex, gy, ez, -fx, -fz, driveGas, budget)
        }

        // Tire dust (off-road dirt / mountain trails) & white drift smoke (handbrake / hard braking)
        val drifting = (handbrakePressed && spd > 7f) || (vehicleBrakeActive && spd > 18f)
        val kickingDust = !onRoad && spd > 5.5f
        if (drifting || kickingDust) {
            particleDustAccum += dt * (if (drifting) 24f else 14f)
            while (particleDustAccum >= 1f) {
                particleDustAccum -= 1f
                val side = if (rng.nextBoolean()) 1f else -1f
                val wx = driven.x - fx * (driven.type.halfL * 0.65f) + rx * (driven.type.halfW * 0.85f * side)
                val wz = driven.z - fz * (driven.type.halfL * 0.65f) + rz * (driven.type.halfW * 0.85f * side)
                if (weatherType == WeatherType.RAIN) particleSystem.emitSplash(wx, gy, wz, budget)
                else particleSystem.emitTireDust(wx, gy, wz, isOffroad = kickingDust, isDrift = drifting, budget = budget)
            }
        }

        // Damaged engine smoke rising from hood when health drops below 65%
        if (driven.health < 65f) {
            val sev = ((65f - driven.health) / 50f).coerceIn(0f, 1f)
            particleSmokeAccum += dt * (4f + sev * 10f)
            if (particleSmokeAccum >= 1f) {
                particleSmokeAccum = 0f
                val hx = driven.x + fx * (driven.type.halfL * 0.6f)
                val hz = driven.z + fz * (driven.type.halfL * 0.6f)
                particleSystem.emitEngineSmoke(hx, gy, hz, sev, budget)
            }
        }
    }

    private fun renderShadowMapPass(
        pipeline: PostProcessPipeline,
        cityGeo: CityGeometry,
        ldx: Float, ldy: Float, ldz: Float,
        carCount: Int
    ) {
        val target = pipeline.shadowTarget ?: return
        val ss = pipeline.shadowShader
        val extent = if (target.width >= 1024) 98f else 72f
        val texelWorld = (extent * 2f) / target.width.toFloat()
        // Texel-snap shadow center to prevent shadow shimmering when moving!
        val focusX = kotlin.math.floor(playerX / texelWorld) * texelWorld
        val focusZ = kotlin.math.floor(playerZ / texelWorld) * texelWorld
        val focusY = TerrainSystem.groundHeight(focusX, focusZ)

        val lDist = 140f
        Matrix.setLookAtM(
            lightViewMatrix, 0,
            focusX + ldx * lDist, focusY + maxOf(ldy, 0.25f) * lDist, focusZ + ldz * lDist,
            focusX, focusY, focusZ,
            0f, 1f, 0f
        )
        Matrix.orthoM(lightProjMatrix, 0, -extent, extent, -extent, extent, 10f, 320f)
        Matrix.multiplyMM(lightVpMatrix, 0, lightProjMatrix, 0, lightViewMatrix, 0)

        target.bind()
        GLES20.glClearColor(1f, 1f, 1f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glUseProgram(ss.program)
        GLES20.glEnableVertexAttribArray(ss.aPos)

        GLES20.glUniformMatrix4fv(ss.uMvp, 1, false, lightVpMatrix, 0)
        val cullRad = extent + 120f
        for (chunk in cityGeo.chunks) {
            if (!chunk.castsShadow) continue
            if (hypot(chunk.mesh.centerX - focusX, chunk.mesh.centerZ - focusZ) > cullRad + chunk.mesh.radius) continue
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, chunk.mesh.vboId)
            GLES20.glVertexAttribPointer(ss.aPos, 3, GLES20.GL_FLOAT, false, GlMesh.STRIDE_BYTES, 0)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, chunk.mesh.vertexCount)
        }
        // Dynamic vehicles cast real moving directional shadows!
        for (i in 0 until carCount) {
            val c = trafficSystem.cars[i]
            if (distSq(c.x, c.z, focusX, focusZ) > extent * extent) continue
            val cm = carMeshes.getOrNull(c.meshIndex) ?: continue
            val cy = TerrainSystem.groundHeight(c.x, c.z) + 0.04f
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, c.x, cy, c.z)
            Matrix.rotateM(modelMatrix, 0, c.yaw, 0f, 1f, 0f)
            Matrix.multiplyMM(mvpMatrix, 0, lightVpMatrix, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(ss.uMvp, 1, false, mvpMatrix, 0)
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, cm.vboId)
            GLES20.glVertexAttribPointer(ss.aPos, 3, GLES20.GL_FLOAT, false, GlMesh.STRIDE_BYTES, 0)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, cm.vertexCount)
        }

        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        GLES20.glDisableVertexAttribArray(ss.aPos)
        GLES20.glClearColor(0.08f, 0.12f, 0.18f, 1f)
    }

    private fun renderDepthPrepass(
        pipeline: PostProcessPipeline,
        cityGeo: CityGeometry,
        farPlane: Float,
        drawLimit: Float,
        carCount: Int
    ) {
        val dt = pipeline.depthTarget ?: return
        val ds = pipeline.depthShader
        dt.bind()
        GLES20.glClearColor(1f, 1f, 1f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glUseProgram(ds.program)
        GLES20.glEnableVertexAttribArray(ds.aPos)
        GLES20.glUniform1f(ds.uFar, farPlane)
        GLES20.glUniformMatrix4fv(ds.uMvp, 1, false, vpMatrix, 0)

        for (chunk in cityGeo.chunks) {
            if (chunk.cutout || chunk.shadowOnly || !inView(chunk.mesh)) continue
            if (!chunk.alwaysDraw) {
                val d = hypot(chunk.mesh.centerX - camX, chunk.mesh.centerZ - camZ)
                val maxAllowed = minOf(chunk.maxDist, drawLimit + chunk.mesh.radius + 95f)
                if (d > maxAllowed && chunk.mesh.radius < 450f) continue
            }
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, chunk.mesh.vboId)
            GLES20.glVertexAttribPointer(ds.aPos, 3, GLES20.GL_FLOAT, false, GlMesh.STRIDE_BYTES, 0)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, chunk.mesh.vertexCount)
        }
        val carCullSq = (drawLimit * 0.65f) * (drawLimit * 0.65f)
        for (i in 0 until carCount) {
            val c = trafficSystem.cars[i]
            if (distSq(c.x, c.z, camX, camZ) > carCullSq) continue
            val cm = carMeshes.getOrNull(c.meshIndex) ?: continue
            val cy = TerrainSystem.groundHeight(c.x, c.z) + 0.04f
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, c.x, cy, c.z)
            Matrix.rotateM(modelMatrix, 0, c.yaw, 0f, 1f, 0f)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(ds.uMvp, 1, false, mvpMatrix, 0)
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, cm.vboId)
            GLES20.glVertexAttribPointer(ds.aPos, 3, GLES20.GL_FLOAT, false, GlMesh.STRIDE_BYTES, 0)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, cm.vertexCount)
        }
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        GLES20.glDisableVertexAttribArray(ds.aPos)
        GLES20.glClearColor(0.08f, 0.12f, 0.18f, 1f)
    }

    private fun drawTrafficSignalBulbs3D(ws: WorldShader, cityGeo: CityGeometry, whiteTex: Int) {
        val bulb = signalBulbMesh ?: return
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, whiteTex)
        val phase = trafficSystem.signalPhase(worldClock)
        val sigCullSq = 210f * 210f
        for (sig in cityGeo.trafficSignals) {
            if (distSq(sig.x, sig.z, camX, camZ) > sigCullSq) continue
            val colorCode = when {
                sig.axisNS && phase == 0 -> 2 // green
                sig.axisNS && phase == 1 -> 1 // yellow
                !sig.axisNS && phase == 2 -> 2
                !sig.axisNS && phase == 3 -> 1
                else -> 0 // red
            }
            val yOff = when (colorCode) { 2 -> -0.46f; 1 -> 0.0f; else -> 0.46f }
            val ox = if (!sig.axisNS) sig.faceSign * 0.36f else 0f
            val oz = if (sig.axisNS) sig.faceSign * 0.36f else 0f
            when (colorCode) {
                2 -> GLES20.glUniform3f(ws.uSunColor, 0.2f, 1.0f, 0.45f)
                1 -> GLES20.glUniform3f(ws.uSunColor, 1.0f, 0.85f, 0.2f)
                else -> GLES20.glUniform3f(ws.uSunColor, 1.0f, 0.2f, 0.16f)
            }
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, sig.x + ox, sig.y + yOff, sig.z + oz)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(ws.uModel, 1, false, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(ws.uMvp, 1, false, mvpMatrix, 0)
            bulb.draw(ws.aPos, ws.aNorm, ws.aUv, ws.aColor, ws.aEmissive)
            // Opposite side bulb so traffic from both directions sees it cleanly
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, sig.x - ox, sig.y + yOff, sig.z - oz)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(ws.uModel, 1, false, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(ws.uMvp, 1, false, mvpMatrix, 0)
            bulb.draw(ws.aPos, ws.aNorm, ws.aUv, ws.aColor, ws.aEmissive)
        }
    }

    private fun processPendingCommands() {
        pendingOutfitId?.let { id ->
            pendingOutfitId = null
            if (id != currentOutfitId || playerRig == null) {
                currentOutfitId = id
                playerRig?.release()
                playerRig = ArticulatedCharacterRig(OutfitStyle.byId(id), detailed = true)
            }
        }
        pendingWeaponId?.let { wid ->
            pendingWeaponId = null
            currentWeapon = WeaponType.byId(wid)
            reloadTimer = 0f
        }
        pendingTeleport?.let { (tx, tz, tyaw) ->
            pendingTeleport = null
            exitVehicleIfInside()
            val (sx, sz) = findSafeDrySpot(tx, tz)
            playerX = sx; playerZ = sz; playerY = TerrainSystem.groundHeight(sx, sz); playerVy = 0f
            playerGrounded = true
            val finalYaw = if (hypot(sx - tx, sz - tz) > 2f) {
                Math.toDegrees(atan2((tx - sx).toDouble(), (tz - sz).toDouble())).toFloat()
            } else tyaw
            playerYaw = finalYaw; camYaw = finalYaw
        }
        pendingManualHour?.let { h -> pendingManualHour = null; manualTimeOfDay = h }
        pendingWaypoint?.let { (wx, wz) ->
            pendingWaypoint = null
            waypointX = wx; waypointZ = wz
            val (pts, distM) = CityRouter.computeRoadRoute(playerX, playerZ, wx, wz)
            routePoints = pts; routeDistMeters = distM
        }
        if (clearWaypointQueued) {
            clearWaypointQueued = false
            waypointX = null; waypointZ = null; waypointLabel = null; routePoints = emptyList(); routeDistMeters = 0
        }
        pendingJobStart?.let { jt ->
            pendingJobStart = null
            val job = jobSystem.startJob(jt)
            activeJob = job
            waypointX = job.targetX; waypointZ = job.targetZ; waypointLabel = job.targetLabel
            val (pts, distM) = CityRouter.computeRoadRoute(playerX, playerZ, job.targetX, job.targetZ)
            routePoints = pts; routeDistMeters = distM
            onEventMessage(jt.title, job.targetLabel)
        }
        if (cancelJobQueued) {
            cancelJobQueued = false
            activeJob = null
            waypointX = null; waypointZ = null; waypointLabel = null; routePoints = emptyList(); routeDistMeters = 0
        }
        if (boostRequestQueued) { boostRequestQueued = false; speedBoostTimer = 30f; stamina = 1f }
        if (staminaFillQueued) { staminaFillQueued = false; stamina = 1f }
        if (ammoRefillQueued) {
            ammoRefillQueued = false
            WeaponType.SHOP_LIST.forEach {
                magAmmo[it] = it.magSize
                reserveAmmo[it] = it.magSize * 6
            }
        }
        pendingCarPaint?.let { (vid, colorHex) ->
            pendingCarPaint = null
            val idx = trafficSystem.setPaintColor(vid, colorHex)
            val spec = trafficSystem.carSpecs.getOrNull(idx)
            if (spec != null && idx < carMeshes.size) {
                carMeshes[idx].release()
                carMeshes[idx] = VehicleMesh.build(spec.first, colorHex)
            }
        }
        pendingRepairCarId?.let { vid ->
            pendingRepairCarId = null
            val idx = trafficSystem.meshIndexForVehicleId(vid)
            trafficSystem.cars.forEach { if (it.meshIndex == idx) it.health = 100f }
        }
        if (storeVehicleQueued) {
            storeVehicleQueued = false
            if (activeVehicleIndex >= 0) exitVehicleIfInside()
        }
        spawnCarMeshIdx?.let { mIdx ->
            spawnCarMeshIdx = null
            val target = trafficSystem.cars.getOrNull(1)
            if (target != null) {
                val yr = Math.toRadians(playerYaw.toDouble()).toFloat()
                val rawX = (playerX + sin(yr) * 5.2f).coerceIn(-1720f, 1720f)
                val rawZ = (playerZ + cos(yr) * 5.2f).coerceIn(-1720f, 1720f)
                val (sx, sz) = if (isSafeDrySpot(rawX, rawZ, 2.0f)) rawX to rawZ else findSafeDrySpot(rawX, rawZ)
                val spec = trafficSystem.carSpecs[mIdx]
                val existingPaint = trafficSystem.cars.firstOrNull { it.meshIndex == mIdx }?.paintColor ?: spec.second
                trafficSystem.cars[1] = TrafficCar(
                    target.id, mIdx, spec.first, sx, sz, playerYaw + 90f,
                    speed = 0f, hasDriver = false, isHijackedOrParked = true,
                    health = 100f, paintColor = existingPaint
                )
            }
        }
        if (resetStateQueued) {
            resetStateQueued = false
            exitVehicleIfInside()
            playerX = CityLayout.PLAYER_SPAWN_X; playerY = CityLayout.Y_WALK_GROUND; playerZ = CityLayout.PLAYER_SPAWN_Z
            playerVy = 0f; playerYaw = 180f; camYaw = 180f; distanceTraveled = 0f
            activeJob = null; currentWeapon = WeaponType.UNARMED
            waypointX = null; waypointZ = null; waypointLabel = null; routePoints = emptyList(); routeDistMeters = 0
            lastLocationId = "loc_central_square"
        }
    }

    private fun updateCombatFx(dt: Float) {
        if (fireCooldown > 0f) fireCooldown -= dt
        if (recoilKick > 0f) recoilKick = (recoilKick - dt * 5.8f).coerceAtLeast(0f)
        if (muzzleFlashAlpha > 0f) muzzleFlashAlpha = (muzzleFlashAlpha - dt * 14f).coerceAtLeast(0f)
        if (hitMarkerAlpha > 0f) hitMarkerAlpha = (hitMarkerAlpha - dt * 4.5f).coerceAtLeast(0f)
        if (reloadTimer > 0f) {
            reloadTimer -= dt
            if (reloadTimer <= 0f) {
                val need = currentWeapon.magSize - (magAmmo[currentWeapon] ?: 0)
                val avail = reserveAmmo[currentWeapon] ?: 0
                val load = minOf(need, avail)
                magAmmo[currentWeapon] = (magAmmo[currentWeapon] ?: 0) + load
                reserveAmmo[currentWeapon] = avail - load
            }
        }
        val ti = tracers.iterator()
        while (ti.hasNext()) { val t = ti.next(); t.life -= dt; if (t.life <= 0f) ti.remove() }
        val si = sparks.iterator()
        while (si.hasNext()) { val s = si.next(); s.life -= dt; if (s.life <= 0f) si.remove() }
    }

    private fun tryFireWeapon() {
        val w = currentWeapon
        if (w == WeaponType.UNARMED || reloadTimer > 0f || fireCooldown > 0f) return
        val curMag = magAmmo[w] ?: 0
        if (curMag <= 0) { startReload(); return }
        magAmmo[w] = curMag - 1
        fireCooldown = 1f / w.fireRate
        recoilKick = w.recoilKick.coerceIn(0.3f, 1.3f)
        muzzleFlashAlpha = 1.0f
        camPitch = (camPitch - w.recoilKick * 1.4f).coerceIn(-22f, 44f)
        audio.playGunshot(heavy = w == WeaponType.SHOTGUN || w == WeaponType.SNIPER || w == WeaponType.RIFLE)

        // Snap player immediately to camera aim yaw so body & gun always match crosshair!
        playerYaw = camYaw
        val yr = Math.toRadians(camYaw.toDouble()).toFloat()
        val fdx = sin(yr); val fdz = cos(yr)
        val rdx = -cos(yr); val rdz = sin(yr)
        // Right-hand muzzle world origin
        val mx = playerX + fdx * 0.72f + rdx * 0.24f
        val my = playerY + 1.36f
        val mz = playerZ + fdz * 0.72f + rdz * 0.24f

        npcSystem.triggerPanicNear(playerX, playerZ, 28f)

        // 1. Cast true 3D ray directly from CAMERA center crosshair to find exact aim target!
        var aimDist = w.range + 8f
        var aimTx = camX + camFwdX * aimDist
        var aimTy = camY + camFwdY * aimDist
        var aimTz = camZ + camFwdZ * aimDist
        var aimHitWorld = false
        var dProbe = 3.2f
        while (dProbe <= aimDist) {
            val px = camX + camFwdX * dProbe
            val py = camY + camFwdY * dProbe
            val pz = camZ + camFwdZ * dProbe
            val gh = TerrainSystem.groundHeight(px, pz)
            if (py <= gh || hitsWorldOrVehicle(px, pz, 0.25f, -1, py, bodyHeight = 0.2f)) {
                aimTx = px; aimTy = py.coerceAtLeast(gh); aimTz = pz
                aimHitWorld = true; break
            }
            dProbe += 1.4f
        }

        // Base 3D unit vector from MUZZLE straight into exact crosshair target!
        val bvx = aimTx - mx; val bvy = aimTy - my; val bvz = aimTz - mz
        val bLen = kotlin.math.sqrt(bvx * bvx + bvy * bvy + bvz * bvz).coerceAtLeast(0.1f)
        val baseDx = bvx / bLen; val baseDy = bvy / bLen; val baseDz = bvz / bLen

        for (p in 0 until w.pellets) {
            val spX = (rng.nextFloat() * 2f - 1f) * w.spread
            val spY = (rng.nextFloat() * 2f - 1f) * w.spread * 0.7f
            var dx = baseDx + rdx * spX
            var dy = baseDy + spY
            var dz = baseDz + rdz * spX
            val len = kotlin.math.sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.01f)
            dx /= len; dy /= len; dz /= len

            var hitDist = w.range
            var hitSomething = aimHitWorld

            // Check NPC hit along exact 3D aim ray
            val npcHit = npcSystem.checkRayHit(mx, mz, dx, dz, hitDist, settings.graphicsQuality.maxNpcs)
            if (npcHit != null) {
                hitDist = npcHit.second
                hitSomething = true
                hitMarkerAlpha = 1.0f
                val agent = npcHit.first
                agent.fleeDirX = dx; agent.fleeDirZ = dz; agent.fleeTimer = 9f
                agent.hp -= w.damage
                if (agent.hp <= 0f) {
                    onRewardEarned(35, 25)
                    agent.hp = 100f
                }
            } else {
                var probe = 1.0f
                while (probe <= w.range) {
                    val px = mx + dx * probe; val py = my + dy * probe; val pz = mz + dz * probe
                    if (py <= TerrainSystem.groundHeight(px, pz) || hitsWorldOrVehicle(px, pz, 0.22f, -1, py, bodyHeight = 0.2f)) {
                        hitDist = probe; hitSomething = true; break
                    }
                    probe += 1.4f
                }
            }

            val ex = mx + dx * hitDist
            val ey = (my + dy * hitDist).coerceAtLeast(TerrainSystem.groundHeight(ex, mz + dz * hitDist) + 0.05f)
            val ez = mz + dz * hitDist
            if (tracers.size < 16) tracers.add(BulletTracer(mx, my, mz, ex, ey, ez, 0.10f))
            if (hitSomething && sparks.size < 16) sparks.add(ImpactSpark(ex, ey, ez, 0.28f))
        }
        if ((magAmmo[w] ?: 0) == 0 && (reserveAmmo[w] ?: 0) > 0) startReload()
    }

    private fun startReload() {
        val w = currentWeapon
        if (w == WeaponType.UNARMED || reloadTimer > 0f) return
        if ((magAmmo[w] ?: 0) >= w.magSize || (reserveAmmo[w] ?: 0) <= 0) return
        reloadTimer = w.reloadTime
        audio.playReload()
    }

    private fun updateCarjackSequence(dt: Float) {
        val carIdx = carjackCarIndex
        val car = trafficSystem.cars.getOrNull(carIdx) ?: run {
            carjackCarIndex = -1; return
        }
        carjackTimer += dt
        val progress = (carjackTimer / carjackDuration).coerceIn(0f, 1f)
        val yr = Math.toRadians(car.yaw.toDouble()).toFloat()
        val leftX = -cos(yr); val leftZ = sin(yr)
        val doorX = car.x + leftX * (car.type.halfW + 0.72f)
        val doorZ = car.z + leftZ * (car.type.halfW + 0.72f)

        // Smoothly walk/slide player to driver door
        val slide = smoothStep(0f, 0.55f, progress)
        playerX = lerp(carjackStartX, doorX, slide)
        playerZ = lerp(carjackStartZ, doorZ, slide)
        playerYaw = lerpAngle(playerYaw, car.yaw + 90f, (dt * 12f).coerceAtMost(1f))
        interactAnim = sin(progress * PI.toFloat()).coerceIn(0f, 1f)

        // Mid-animation: yank the NPC driver out onto the road/sidewalk!
        if (!carjackEjected && progress >= 0.42f && car.hasDriver) {
            carjackEjected = true
            car.hasDriver = false
            car.isHijackedOrParked = true
            car.speed = 0f
            npcSystem.spawnEjectedDriver(doorX + leftX * 1.1f, doorZ + leftZ * 1.1f, leftX, leftZ, car.driverOutfitIndex)
            audio.playInteract()
            onRewardEarned(30, 25)
        }

        // Complete sequence: slide inside driver seat, permanently disable AI on this car!
        if (progress >= 1f) {
            car.hasDriver = false
            car.isHijackedOrParked = true
            car.isPlayerDriven = true
            car.speed = 0f
            activeVehicleIndex = carIdx
            carjackCarIndex = -1
            vehicleSpeed = 0f
            interactAnim = 0f
            camYaw = car.yaw
        }
    }

    private fun updateOnFoot(dt: Float) {
        camYaw += camYawDelta; camYawDelta = 0f
        camPitch = (camPitch + camPitchDelta).coerceIn(-10f, 52f); camPitchDelta = 0f

        if (interactAnim > 0f) interactAnim = (interactAnim - dt * 2.6f).coerceAtLeast(0f)
        if (landRecover > 0f) landRecover = (landRecover - dt * 4.5f).coerceAtLeast(0f)
        if (speedBoostTimer > 0f) speedBoostTimer = (speedBoostTimer - dt).coerceAtLeast(0f)
        val wantAimTurn = currentWeapon != WeaponType.UNARMED && (aimPressed || firePressed || fireCooldown > 0f || singleFireQueued)
        aimBlend += ((if (wantAimTurn) 1f else 0f) - aimBlend) * (dt * 12f).coerceAtMost(1f)
        if (wantAimTurn) {
            playerYaw = lerpAngle(playerYaw, camYaw, (dt * 18f).coerceAtMost(1f))
        }
        if (overlookTimer > 0f) {
            overlookTimer -= dt
            if (hypot(joyX, joyY) > 0.25f) overlookTimer = 0f
        }

        if (reloadQueued) { reloadQueued = false; startReload() }
        if (singleFireQueued || (firePressed && currentWeapon.isAuto)) {
            singleFireQueued = false
            tryFireWeapon()
        }

        val mag = hypot(joyX, joyY).coerceAtMost(1f)
        val wantSprint = sprintPressed && stamina > 0.08f && mag > 0.2f && !aimPressed
        val boostMult = if (speedBoostTimer > 0f) 1.32f else 1.0f
        val targetSpeed = when {
            mag < 0.08f -> 0f
            wantSprint -> 7.6f * mag * boostMult
            wantAimTurn -> 2.4f * mag * boostMult
            mag < 0.62f -> 1.9f * (mag / 0.62f).coerceAtLeast(0.45f) * boostMult
            else -> (1.9f + (mag - 0.62f) / 0.38f * 2.5f) * boostMult
        }
        stamina = if (wantSprint) (stamina - dt * 0.14f).coerceAtLeast(0f) else (stamina + dt * 0.24f).coerceAtMost(1f)

        val yawRad = Math.toRadians(camYaw.toDouble()).toFloat()
        val fwdX = sin(yawRad); val fwdZ = cos(yawRad)
        val rightX = -cos(yawRad); val rightZ = sin(yawRad)
        val moveX = fwdX * joyY + rightX * joyX
        val moveZ = fwdZ * joyY + rightZ * joyX
        val mLen = hypot(moveX, moveZ)

        val rate = if (targetSpeed > playerSpeed) 5.0f else 8.0f
        playerSpeed += (targetSpeed - playerSpeed) * (dt * rate).coerceAtMost(1f)

        if (mLen > 0.05f && playerSpeed > 0.08f) {
            val nx = moveX / mLen; val nz = moveZ / mLen
            if (!wantAimTurn) {
                val desiredYaw = Math.toDegrees(atan2(nx.toDouble(), nz.toDouble())).toFloat()
                playerYaw = lerpAngle(playerYaw, desiredYaw, (dt * 9f).coerceAtMost(1f))
            }
            val stepX = nx * playerSpeed * dt
            val stepZ = nz * playerSpeed * dt
            if (!hitsWorldOrVehicle(playerX + stepX, playerZ, 0.48f, -1) && !tooSteep(playerX, playerZ, stepX, 0f)) {
                playerX += stepX; distanceTraveled += abs(stepX)
            }
            if (!hitsWorldOrVehicle(playerX, playerZ + stepZ, 0.48f, -1) && !tooSteep(playerX, playerZ, 0f, stepZ)) {
                playerZ += stepZ; distanceTraveled += abs(stepZ)
            }
        }

        playerX = playerX.coerceIn(-1720f, 1720f)
        playerZ = playerZ.coerceIn(-1720f, 1720f)

        if (jumpQueued) {
            jumpQueued = false
            if (playerGrounded) { playerVy = 6.5f; playerGrounded = false; audio.playJump() }
        }
        val groundY = TerrainSystem.groundHeight(playerX, playerZ)
        if (!playerGrounded || abs(playerY - groundY) > 0.04f) {
            if (playerY > groundY + 0.12f || !playerGrounded) {
                playerVy -= 18.0f * dt
                playerY += playerVy * dt
                if (playerY <= groundY) {
                    playerY = groundY
                    if (playerVy < -3.2f) { landRecover = 1.0f; audio.playLand() }
                    playerVy = 0f; playerGrounded = true
                }
            } else {
                // ease up and down kerbs instead of popping
                playerY += (groundY - playerY) * (dt * 18f).coerceAtMost(1f)
                playerVy = 0f
                playerGrounded = true
            }
        }

        if (playerSpeed > 0.25f && playerGrounded) {
            // one gait cycle per stride length, so feet keep pace with the ground
            val run = ((playerSpeed - 2.3f) / 2.3f).coerceIn(0f, 1f)
            val sprint = ((playerSpeed - 4.6f) / 2.6f).coerceIn(0f, 1f)
            val cycle = 1.45f + run * 1.15f + sprint * 0.6f
            playerAnimPhase += dt * playerSpeed / cycle * 6.2831855f
            footstepAccum += dt * playerSpeed
            if (footstepAccum >= (if (wantSprint) 2.3f else 1.85f)) {
                footstepAccum = 0f; audio.playFootstep(wantSprint)
            }
        } else {
            playerAnimPhase += dt * 1.4f
        }

        val wx = waypointX; val wz = waypointZ
        if (wx != null && wz != null && activeJob == null && hypot(playerX - wx, playerZ - wz) < 8f) {
            waypointX = null; waypointZ = null; waypointLabel = null; routePoints = emptyList(); routeDistMeters = 0
            onRewardEarned(60, 40)
        }
        checkLocationDiscovery()

        if (interactQueued) { interactQueued = false; handleInteract() }
    }

    private fun checkLocationDiscovery() {
        val loc = WorldLocations.locationAt(playerX, playerZ)
        if (loc.id != lastLocationId && hypot(playerX - loc.x, playerZ - loc.z) <= loc.radius) {
            lastLocationId = loc.id
            onLocationEntered?.invoke(loc)
        }
    }

    private fun updateActiveJob(dt: Float) {
        val job = activeJob ?: return
        if (job.type == JobType.BARISTA) {
            val d = hypot(playerX - job.targetX, playerZ - job.targetZ)
            if (d < 9.5f) {
                val p = job.workProgress + dt / 5.5f
                if (p >= 1f) {
                    activeJob = null
                    waypointX = null; waypointZ = null; routePoints = emptyList(); routeDistMeters = 0
                    audio.playDiscovery()
                    onRewardEarned(job.rewardCash, job.rewardXp)
                    onJobCompleted?.invoke(job.type, job.rewardCash, job.rewardXp)
                } else {
                    activeJob = job.copy(workProgress = p)
                }
            }
            return
        }
        val radius = if (activeVehicleIndex >= 0) 13.5f else 8.5f
        if (hypot(playerX - job.targetX, playerZ - job.targetZ) < radius) {
            val next = jobSystem.advanceStage(job)
            if (next == null) {
                activeJob = null
                waypointX = null; waypointZ = null; routePoints = emptyList(); routeDistMeters = 0
                audio.playDiscovery()
                onRewardEarned(job.rewardCash, job.rewardXp)
                onJobCompleted?.invoke(job.type, job.rewardCash, job.rewardXp)
            } else {
                activeJob = next
                waypointX = next.targetX; waypointZ = next.targetZ
                val (pts, distM) = CityRouter.computeRoadRoute(playerX, playerZ, next.targetX, next.targetZ)
                routePoints = pts; routeDistMeters = distM
                audio.playInteract()
                onEventMessage(job.type.title, next.targetLabel)
            }
        }
    }

    private fun updateDriving(dt: Float) {
        val carIdx = activeVehicleIndex
        val car = trafficSystem.cars.getOrNull(carIdx) ?: run { activeVehicleIndex = -1; return }

        camYawDelta = 0f
        camPitch = (camPitch + camPitchDelta).coerceIn(6f, 38f); camPitchDelta = 0f

        if (exitVehicleQueued) { exitVehicleQueued = false; exitVehicleIfInside(); return }
        if (hornQueued) { hornQueued = false; audio.playHorn() }

        val onRoad = TerrainSystem.isNearCityRoad(car.x, car.z)
        val surfaceGrip = if (onRoad) car.type.grip else car.type.offroadGrip
        val weatherGrip = if (weatherType == WeatherType.RAIN) 0.80f else 1.0f
        val effectiveGrip = (surfaceGrip * weatherGrip).coerceIn(0.45f, 1.35f)
        val maxSpd = car.type.maxSpeed * (if (onRoad) 1f else (0.72f + car.type.offroadGrip * 0.26f).coerceAtMost(1f))
        val accel = car.type.accel * (0.85f + (1f / car.type.mass) * 0.3f).coerceIn(0.75f, 1.2f)
        val prevSpeed = vehicleSpeed
        vehicleBrakeActive = driveBrake > 0.05f || handbrakePressed

        when {
            handbrakePressed -> {
                val drag = 18.0f * effectiveGrip * dt
                vehicleSpeed = if (abs(vehicleSpeed) <= drag) 0f else vehicleSpeed - kotlin.math.sign(vehicleSpeed) * drag
            }
            driveGas > 0.05f -> vehicleSpeed += accel * driveGas * dt
            driveBrake > 0.05f -> {
                if (vehicleSpeed > 1.2f) vehicleSpeed -= accel * 2.1f * effectiveGrip * driveBrake * dt
                else vehicleSpeed -= accel * 0.62f * driveBrake * dt
            }
            else -> {
                val drag = (if (onRoad) 5.2f else 6.8f) * dt
                vehicleSpeed = if (abs(vehicleSpeed) <= drag) 0f else vehicleSpeed - kotlin.math.sign(vehicleSpeed) * drag
            }
        }
        vehicleSpeed = vehicleSpeed.coerceIn(-14f, maxSpd)
        val longAccel = (vehicleSpeed - prevSpeed) / dt.coerceAtLeast(0.001f)

        // Speed-sensitive steering scaled by class grip & weather
        vehicleSteerVisual += (driveSteer - vehicleSteerVisual) * (dt * 7.8f).coerceAtMost(1f)
        val speedNorm = (abs(vehicleSpeed) / maxSpd).coerceIn(0f, 1f)
        val turnAuthority = lerp(128f, 62f, speedNorm * 0.72f) * (if (handbrakePressed) 1.48f else 1.0f) * (0.82f + effectiveGrip * 0.18f)
        val steerFactor = (abs(vehicleSpeed) / 6.5f).coerceIn(0f, 1f) * (if (vehicleSpeed >= 0f) 1f else -1f)
        val yawRate = -vehicleSteerVisual * turnAuthority * steerFactor
        car.yaw += yawRate * dt

        val latGrip = (if (handbrakePressed) 2.2f else 8.8f) * effectiveGrip
        vehicleLatVel += (vehicleSteerVisual * abs(vehicleSpeed) * (if (handbrakePressed) 0.44f else 0.14f) - vehicleLatVel) * (dt * latGrip).coerceAtMost(1f)

        // Suspension pitch/roll + real terrain slope tilt!
        val stiff = car.type.suspensionStiff
        val targetPitch = (-longAccel * 0.28f / stiff).coerceIn(-4.2f, 4.2f)
        val targetRoll = (vehicleSteerVisual * speedNorm * 5.8f / stiff * (if (handbrakePressed) 1.35f else 1f)).coerceIn(-6.5f, 6.5f)
        vehiclePitchVisual += (targetPitch - vehiclePitchVisual) * (dt * 8.5f).coerceAtMost(1f)
        vehicleRollVisual += (targetRoll - vehicleRollVisual) * (dt * 9.0f).coerceAtMost(1f)
        vehicleGear = if (vehicleSpeed < 0f) 0 else ((abs(vehicleSpeed) / maxSpd) * 5.9f).toInt().coerceIn(0, 5) + 1

        val rad = Math.toRadians(car.yaw.toDouble()).toFloat()
        val fx = sin(rad); val fz = cos(rad)
        val rx = -cos(rad); val rz = sin(rad)
        val stepX = (fx * vehicleSpeed + rx * vehicleLatVel) * dt
        val stepZ = (fz * vehicleSpeed + rz * vehicleLatVel) * dt
        val colR = minOf(car.type.halfW, car.type.halfL) * 1.15f

        var crashed = false
        if (!hitsWorldOrVehicle(car.x + stepX, car.z, colR, carIdx) && !tooSteep(car.x, car.z, stepX, 0f)) {
            car.x += stepX; distanceTraveled += abs(stepX); distanceRewardAccum += abs(stepX)
        } else {
            if (abs(vehicleSpeed) > 6f) {
                if (sparks.size < 16) sparks.add(ImpactSpark(car.x + stepX * 2f, TerrainSystem.groundHeight(car.x, car.z) + 0.9f, car.z, 0.25f))
                crashed = true
            }
            vehicleSpeed *= -0.24f
        }
        if (!hitsWorldOrVehicle(car.x, car.z + stepZ, colR, carIdx) && !tooSteep(car.x, car.z, 0f, stepZ)) {
            car.z += stepZ; distanceTraveled += abs(stepZ); distanceRewardAccum += abs(stepZ)
        } else {
            if (abs(vehicleSpeed) > 6f) {
                if (sparks.size < 16) sparks.add(ImpactSpark(car.x, TerrainSystem.groundHeight(car.x, car.z) + 0.9f, car.z + stepZ * 2f, 0.25f))
                crashed = true
            }
            vehicleSpeed *= -0.24f
        }
        if (crashed) {
            val dmg = (abs(vehicleSpeed) * 0.7f / car.type.mass).coerceIn(2f, 14f)
            car.health = (car.health - dmg).coerceAtLeast(15f)
            onCarDamaged?.invoke(car.type.vehicleId, (100f - car.health).toInt())
        }

        car.x = car.x.coerceIn(-1720f, 1720f)
        car.z = car.z.coerceIn(-1720f, 1720f)
        car.speed = abs(vehicleSpeed)

        // Sample terrain heights under front/rear/left/right wheels for realistic mountain climbing tilt!
        val hF = TerrainSystem.groundHeight(car.x + fx * car.type.halfL, car.z + fz * car.type.halfL)
        val hB = TerrainSystem.groundHeight(car.x - fx * car.type.halfL, car.z - fz * car.type.halfL)
        val hR = TerrainSystem.groundHeight(car.x + rx * car.type.halfW, car.z + rz * car.type.halfW)
        val hL = TerrainSystem.groundHeight(car.x - rx * car.type.halfW, car.z - rz * car.type.halfW)
        val goalTerrainPitch = Math.toDegrees(atan2((hB - hF).toDouble(), (car.type.halfL * 2f).toDouble())).toFloat().coerceIn(-24f, 24f)
        val goalTerrainRoll = Math.toDegrees(atan2((hL - hR).toDouble(), (car.type.halfW * 2f).toDouble())).toFloat().coerceIn(-18f, 18f)
        terrainPitchVisual += (goalTerrainPitch - terrainPitchVisual) * (dt * 10f).coerceAtMost(1f)
        terrainRollVisual += (goalTerrainRoll - terrainRollVisual) * (dt * 10f).coerceAtMost(1f)

        playerX = car.x
        playerY = TerrainSystem.groundHeight(car.x, car.z)
        playerZ = car.z
        playerYaw = car.yaw
        camYaw = lerpAngle(camYaw, car.yaw, (dt * (if (handbrakePressed) 3.4f else 6.2f)).coerceAtMost(1f))

        if (distanceRewardAccum >= 220f) {
            distanceRewardAccum = 0f; onRewardEarned(30, 25)
        }
        val wx = waypointX; val wz = waypointZ
        if (wx != null && wz != null && activeJob == null && hypot(car.x - wx, car.z - wz) < 12f) {
            waypointX = null; waypointZ = null; waypointLabel = null; routePoints = emptyList(); routeDistMeters = 0
            onRewardEarned(90, 60)
        }
        checkLocationDiscovery()
    }

    private fun exitVehicleIfInside() {
        val idx = activeVehicleIndex
        if (idx < 0) return
        val car = trafficSystem.cars.getOrNull(idx)
        if (car != null) {
            car.isPlayerDriven = false
            car.isHijackedOrParked = true
            car.hasDriver = false
            car.speed = 0f
            val yr = Math.toRadians(car.yaw.toDouble()).toFloat()
            val sideD = car.type.halfW + 0.95f
            val candidates = arrayOf(
                (car.x - cos(yr) * sideD) to (car.z + sin(yr) * sideD),
                (car.x + cos(yr) * sideD) to (car.z - sin(yr) * sideD),
                (car.x - sin(yr) * (car.type.halfL + 1.0f)) to (car.z - cos(yr) * (car.type.halfL + 1.0f))
            )
            var placed = false
            for ((ex, ez) in candidates) {
                if (!hitsWorldOrVehicle(ex, ez, 0.45f, idx)) {
                    playerX = ex; playerZ = ez; placed = true; break
                }
            }
            if (!placed) {
                playerX = car.x - cos(yr) * (sideD + 0.5f)
                playerZ = car.z + sin(yr) * (sideD + 0.5f)
            }
            playerY = TerrainSystem.groundHeight(playerX, playerZ); playerGrounded = true
        }
        vehicleSpeed = 0f
        vehicleLatVel = 0f
        vehiclePitchVisual = 0f
        vehicleRollVisual = 0f
        terrainPitchVisual = 0f
        terrainRollVisual = 0f
        vehicleBrakeActive = false
        vehicleGear = 1
        handbrakePressed = false
        activeVehicleIndex = -1
        audio.playUiClick()
    }

    private fun findActivePrompt(): InteractableItem? {
        if (activeVehicleIndex >= 0 || carjackCarIndex >= 0) return null
        val vIdx = trafficSystem.nearestVehicle(playerX, playerZ, settings.graphicsQuality.maxCars, 5.2f)
        if (vIdx >= 0) {
            val car = trafficSystem.cars[vIdx]
            return InteractableItem(
                id = "car_${car.id}",
                type = InteractType.ENTER_VEHICLE,
                label = if (car.hasDriver) "Take ${car.type.displayName}" else "Drive ${car.type.displayName}",
                x = car.x, y = 0f, z = car.z,
                targetVehicleIndex = vIdx
            )
        }
        for (item in CityLayout.INTERACTABLES) {
            if (hypot(playerX - item.x, playerZ - item.z) <= item.radius) return item
        }
        val npc = npcSystem.nearestNpc(playerX, playerZ, settings.graphicsQuality.maxNpcs, 3.2f)
        if (npc != null) {
            return InteractableItem("npc_${npc.id}", InteractType.TALK_NPC, npc.name, npc.x, 0f, npc.z, targetNpcId = npc.id)
        }
        return null
    }

    private fun handleInteract() {
        val prompt = findActivePrompt() ?: return
        when (prompt.type) {
            InteractType.ENTER_VEHICLE -> {
                val car = trafficSystem.cars.getOrNull(prompt.targetVehicleIndex) ?: return
                car.speed = 0f
                car.isHijackedOrParked = true // Freeze immediately so it never drives off mid-jack!
                carjackCarIndex = prompt.targetVehicleIndex
                carjackTimer = 0f
                carjackDuration = if (car.hasDriver) 0.92f else 0.36f
                carjackStartX = playerX
                carjackStartZ = playerZ
                carjackEjected = false
            }
            InteractType.SHOP_CLOTHES -> { audio.playUiClick(); onShopRequested(ShopCategory.CLOTHES) }
            InteractType.SHOP_PHONES -> { audio.playUiClick(); onShopRequested(ShopCategory.PHONES) }
            InteractType.SHOP_MARKET -> { audio.playUiClick(); onShopRequested(ShopCategory.MARKET) }
            InteractType.SHOP_CAFE -> { audio.playUiClick(); onShopRequested(ShopCategory.CAFE) }
            InteractType.SHOP_GARAGE -> { audio.playUiClick(); onShopRequested(ShopCategory.GARAGE) }
            InteractType.SHOP_ARMORY -> { audio.playUiClick(); onShopRequested(ShopCategory.ARMORY) }
            InteractType.SHOP_CITY_HALL -> { audio.playUiClick(); onShopRequested(ShopCategory.CITY_HALL) }
            InteractType.JOB_COURIER -> { audio.playInteract(); pendingJobStart = JobType.COURIER }
            InteractType.JOB_TAXI -> { audio.playInteract(); pendingJobStart = JobType.TAXI }
            InteractType.JOB_BARISTA -> { audio.playInteract(); pendingJobStart = JobType.BARISTA }
            InteractType.JOB_SECURITY -> { audio.playInteract(); pendingJobStart = JobType.SECURITY }
            InteractType.JOB_VALET -> { audio.playInteract(); pendingJobStart = JobType.VALET }
            InteractType.OVERLOOK_VIEW -> {
                overlookTimer = 7.0f
                val baseY = TerrainSystem.groundHeight(prompt.x, prompt.z)
                when (prompt.id) {
                    "overlook_dam" -> {
                        overlookCamX = prompt.x; overlookCamY = baseY + 10f; overlookCamZ = prompt.z + 18f
                        overlookLookX = TerrainSystem.RESERVOIR_CENTER_X; overlookLookY = TerrainSystem.RESERVOIR_WATER_Y; overlookLookZ = TerrainSystem.RESERVOIR_CENTER_Z
                    }
                    "overlook_bay" -> {
                        overlookCamX = prompt.x - 16f; overlookCamY = baseY + 18f; overlookCamZ = prompt.z - 16f
                        overlookLookX = -1140f; overlookLookY = 2f; overlookLookZ = 1420f
                    }
                    "overlook_west" -> {
                        overlookCamX = prompt.x; overlookCamY = baseY + 14f; overlookCamZ = prompt.z - 16f
                        overlookLookX = TerrainSystem.ALPINE_LAKE_X; overlookLookY = TerrainSystem.ALPINE_LAKE_Y; overlookLookZ = TerrainSystem.ALPINE_LAKE_Z
                    }
                    "overlook_east" -> {
                        overlookCamX = prompt.x; overlookCamY = baseY + 16f; overlookCamZ = prompt.z + 18f
                        overlookLookX = 75f; overlookLookY = 28f; overlookLookZ = -750f
                    }
                    else -> {
                        val yr = Math.toRadians(playerYaw.toDouble()).toFloat()
                        overlookCamX = playerX - sin(yr) * 14f; overlookCamY = baseY + 12f; overlookCamZ = playerZ - cos(yr) * 14f
                        overlookLookX = playerX + sin(yr) * 120f; overlookLookY = baseY + 6f; overlookLookZ = playerZ + cos(yr) * 120f
                    }
                }
                audio.playDiscovery()
                onRewardEarned(40, 30)
            }
            InteractType.TALK_NPC -> {
                val npc = npcSystem.nearestNpc(playerX, playerZ, settings.graphicsQuality.maxNpcs, 3.6f)
                npc?.greetingTimer = 4.0f
                audio.playInteract()
                onRewardEarned(15, 15)
                if (npc != null) onEventMessage(npc.name, npc.greeting)
            }
        }
    }

    private fun isWaterAt(x: Float, z: Float): Boolean {
        val gY = TerrainSystem.groundHeight(x, z)
        if (TerrainSystem.isBlockedWater(x, z, gY)) return true
        for (p in CityLayout.PONDS) {
            if (hypot(x - p.cx, z - p.cz) < p.radius + 1.5f) return true
        }
        return false
    }

    private fun isSafeDrySpot(x: Float, z: Float, radius: Float = 0.75f): Boolean {
        if (x < -1740f || x > 1740f || z < -1740f || z > 1740f) return false
        if (isWaterAt(x, z)) return false
        val gy = TerrainSystem.groundHeight(x, z)
        return !hitsWorldOnly(x, z, radius, gy) &&
            !trafficSystem.hitsAnyCarOBB(x, z, radius + 0.15f, settings.graphicsQuality.maxCars, -1)
    }

    private fun findSafeDrySpot(tx: Float, tz: Float): Pair<Float, Float> {
        val cx0 = tx.coerceIn(-1720f, 1720f)
        val cz0 = tz.coerceIn(-1720f, 1720f)
        if (isSafeDrySpot(cx0, cz0)) return cx0 to cz0
        var r = 6f
        while (r <= 420f) {
            val steps = if (r < 45f) 16 else 32
            for (i in 0 until steps) {
                val a = (i.toFloat() / steps) * 2f * PI.toFloat()
                val px = cx0 + cos(a) * r
                val pz = cz0 + sin(a) * r
                if (isSafeDrySpot(px, pz)) return px to pz
            }
            r += if (r < 60f) 6f else if (r < 180f) 14f else 22f
        }
        return CityLayout.PLAYER_SPAWN_X to CityLayout.PLAYER_SPAWN_Z
    }

    private fun hitsWorldOrVehicle(
        x: Float,
        z: Float,
        radius: Float,
        ignoreCarIdx: Int,
        y: Float = TerrainSystem.groundHeight(x, z),
        bodyHeight: Float = 1.6f
    ): Boolean {
        if (hitsWorldOnly(x, z, radius, y, bodyHeight)) return true
        if (bodyHeight > 1f && TerrainSystem.isBlockedWater(x, z, y)) return true // people and cars stay out of water
        return trafficSystem.hitsAnyCarOBB(x, z, radius, settings.graphicsQuality.maxCars, ignoreCarIdx)
    }

    private fun hitsWorldOnly(
        x: Float,
        z: Float,
        radius: Float,
        y: Float = TerrainSystem.groundHeight(x, z),
        bodyHeight: Float = 1.6f
    ): Boolean {
        return colliders.hits(x, z, radius, y, bodyHeight) || propSolids.hits(x, z, radius, y, bodyHeight)
    }

    /** True when the ground just ahead climbs too sharply (about 50 degrees) to walk or drive up. */
    private fun tooSteep(x: Float, z: Float, stepX: Float, stepZ: Float): Boolean {
        val len = hypot(stepX, stepZ)
        if (len < 1e-5f) return false
        val here = TerrainSystem.groundHeight(x, z)
        val ahead = TerrainSystem.groundHeight(x + stepX / len * 1.2f, z + stepZ / len * 1.2f)
        return ahead - here > 1.4f
    }

    /** Planes of the current view, so chunks behind or beside the camera are not drawn. */
    private fun updateFrustum() {
        val m = vpMatrix
        for (p in 0..5) {
            val axis = p / 2
            val s = if (p % 2 == 0) 1f else -1f
            val f = frustum[p]
            for (c in 0..3) f[c] = m[c * 4 + 3] + s * m[c * 4 + axis]
            val l = sqrt(f[0] * f[0] + f[1] * f[1] + f[2] * f[2]).coerceAtLeast(1e-6f)
            for (c in 0..3) f[c] /= l
        }
    }

    private fun inView(mesh: GlMesh): Boolean {
        for (f in frustum) if (f[0] * mesh.centerX + f[1] * mesh.centerY + f[2] * mesh.centerZ + f[3] < -mesh.radius) return false
        return true
    }

    private fun updateCamera(dt: Float) {
        when {
            screenState == GameScreenState.MAIN_MENU || screenState == GameScreenState.MODE_SELECT -> {
                val a = Math.toRadians(menuOrbitAngle.toDouble()).toFloat()
                val tx = 75f; val ty = 22f; val tz = -580f
                camX = tx + sin(a) * 145f
                camY = 44f + sin(a * 1.2f) * 7f
                camZ = tz + cos(a) * 135f
                Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, tx, ty, tz, 0f, 1f, 0f)
            }
            screenState == GameScreenState.CHARACTER -> {
                val a = Math.toRadians(charPreviewYaw.toDouble()).toFloat()
                camX = playerX + sin(a) * 3.3f; camY = playerY + 1.32f; camZ = playerZ + cos(a) * 3.3f
                // aim to the right of the player so they stand clear of the wardrobe panel
                val shiftX = cos(a) * 1.15f; val shiftZ = -sin(a) * 1.15f
                camX += shiftX; camZ += shiftZ
                Matrix.setLookAtM(viewMatrix, 0, camX, camY - 0.2f, camZ, playerX + shiftX, playerY + 0.95f, playerZ + shiftZ, 0f, 1f, 0f)
            }
            overlookTimer > 0f -> {
                val p = 1f - (overlookTimer / 7.0f)
                val sway = sin(p * PI.toFloat())
                val dx = overlookLookX - overlookCamX
                val dz = overlookLookZ - overlookCamZ
                val len = hypot(dx, dz).coerceAtLeast(1f)
                val rightX = -dz / len; val rightZ = dx / len
                val pan = (p - 0.5f) * 34f
                camX = overlookCamX + rightX * pan
                camY = overlookCamY + sway * 7f
                camZ = overlookCamZ + rightZ * pan
                Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, overlookLookX, overlookLookY, overlookLookZ, 0f, 1f, 0f)
                updateProjection()
            }
            else -> {
                val driving = activeVehicleIndex >= 0
                val activeCar = if (driving) trafficSystem.cars.getOrNull(activeVehicleIndex) else null
                if (driving && firstPersonCam && activeCar != null) {
                    // First-person cockpit/hood view looking forward along vehicle heading & slope!
                    val yawR = Math.toRadians(activeCar.yaw.toDouble()).toFloat()
                    val pitchR = Math.toRadians((-terrainPitchVisual * 0.65f).toDouble()).toFloat()
                    val fwdX = sin(yawR) * cos(pitchR)
                    val fwdY = sin(pitchR)
                    val fwdZ = cos(yawR) * cos(pitchR)
                    val rightX = -cos(yawR)
                    val rightZ = sin(yawR)
                    camFwdX = fwdX; camFwdY = fwdY; camFwdZ = fwdZ
                    camRightX = rightX; camRightZ = rightZ
                    val hoodOffset = activeCar.type.halfL * 0.52f
                    camX = activeCar.x + fwdX * hoodOffset
                    camY = playerY + activeCar.type.seatY + 0.62f
                    camZ = activeCar.z + fwdZ * hoodOffset
                    Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, camX + fwdX * 26f, camY + fwdY * 26f - 0.8f, camZ + fwdZ * 26f, 0f, 1f, 0f)
                    updateProjection()
                } else {
                    val yawR = Math.toRadians(camYaw.toDouble()).toFloat()
                    val pitchR = Math.toRadians(camPitch.toDouble()).toFloat()
                    val fwdX = sin(yawR) * cos(pitchR)
                    val fwdY = -sin(pitchR)
                    val fwdZ = cos(yawR) * cos(pitchR)
                    val rightX = -cos(yawR)
                    val rightZ = sin(yawR)
                    camFwdX = fwdX; camFwdY = fwdY; camFwdZ = fwdZ
                    camRightX = rightX; camRightZ = rightZ

                    val shoulderOffset = if (driving) 0f else (0.58f * aimBlend)
                    val targetX = playerX + rightX * shoulderOffset
                    val targetY = playerY + if (driving) 1.85f else (1.50f + aimBlend * 0.08f)
                    val targetZ = playerZ + rightZ * shoulderOffset
                    val maxDist = if (driving) 9.4f + (abs(vehicleSpeed) / 46f) * 2.8f else (5.6f - aimBlend * 2.5f)
                    val bx = -fwdX; val by = -fwdY; val bz = -fwdZ
                    var actualDist = maxDist
                    var probe = 1.4f
                    while (probe <= maxDist) {
                        val px = targetX + bx * probe; val pz = targetZ + bz * probe
                        val py = (targetY + by * probe).coerceAtLeast(TerrainSystem.groundHeight(px, pz) + 0.6f)
                        if (hitsWorldOnly(px, pz, 0.35f, py, bodyHeight = 0.4f)) {
                            actualDist = (probe - 0.45f).coerceAtLeast(1.4f); break
                        }
                        probe += 0.7f
                    }
                    val goalX = targetX + bx * actualDist
                    val goalTerrain = TerrainSystem.groundHeight(goalX, targetZ + bz * actualDist)
                    val goalY = (targetY + by * actualDist).coerceAtLeast(goalTerrain + 1.05f)
                    val goalZ = targetZ + bz * actualDist
                    val blend = (dt * (if (driving) 9f else 14f)).coerceAtMost(1f)
                    camX += (goalX - camX) * blend
                    camY += (goalY - camY) * blend
                    camZ += (goalZ - camZ) * blend
                    Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, targetX + fwdX * 14f, targetY + fwdY * 14f, targetZ + fwdZ * 14f, 0f, 1f, 0f)
                    updateProjection()
                }
            }
        }
    }

    private fun drawSky(
        ldx: Float, ldy: Float, ldz: Float,
        zr: Float, zg: Float, zb: Float,
        hr: Float, hg: Float, hb: Float,
        sr: Float, sg: Float, sb: Float, nightFactor: Float,
        cloudCover: Float, hdrMode: Boolean
    ) {
        val ss = skyShader ?: return
        val buf = skyDomeBuf ?: return
        GLES20.glDepthMask(false)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glUseProgram(ss.program)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, camX, camY, camZ)
        Matrix.multiplyMM(skyVpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(ss.uMvp, 1, false, skyVpMatrix, 0)
        GLES20.glUniform3f(ss.uSunDir, ldx, ldy, ldz)
        GLES20.glUniform3f(ss.uZenithColor, zr, zg, zb)
        GLES20.glUniform3f(ss.uHorizonColor, hr, hg, hb)
        GLES20.glUniform3f(ss.uSunGlowColor, sr, sg, sb)
        GLES20.glUniform1f(ss.uNightFactor, nightFactor)
        GLES20.glUniform1f(ss.uCloudCover, cloudCover)
        GLES20.glUniform1f(ss.uTime, worldClock)
        GLES20.glUniform1f(ss.uHdrMode, if (hdrMode) 1f else 0f)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        buf.position(0)
        GLES20.glEnableVertexAttribArray(ss.aPos)
        GLES20.glVertexAttribPointer(ss.aPos, 3, GLES20.GL_FLOAT, false, 12, buf)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, skyDomeVerts)
        GLES20.glDisableVertexAttribArray(ss.aPos)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glDepthMask(true)
    }

    private fun drawWater(
        cityGeo: CityGeometry,
        ldx: Float, ldy: Float, ldz: Float,
        sr: Float, sg: Float, sb: Float,
        ar: Float, ag: Float, ab: Float,
        hr: Float, hg: Float, hb: Float,
        fogDensity: Float, nightFactor: Float, hdrMode: Boolean
    ) {
        val ws = waterShader ?: return
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glUseProgram(ws.program)
        GLES20.glUniformMatrix4fv(ws.uMvp, 1, false, vpMatrix, 0)
        GLES20.glUniform1f(ws.uTime, worldClock)
        GLES20.glUniform3f(ws.uSunDir, ldx, ldy, ldz)
        GLES20.glUniform3f(ws.uSunColor, sr, sg, sb)
        GLES20.glUniform3f(ws.uSkyColor, ar * 1.4f, ag * 1.5f, ab * 1.6f)
        GLES20.glUniform3f(ws.uHorizonColor, hr, hg, hb)
        GLES20.glUniform3f(ws.uFogColor, hr, hg, hb)
        GLES20.glUniform1f(ws.uFogDensity, fogDensity)
        GLES20.glUniform3f(ws.uCameraPos, camX, camY, camZ)
        GLES20.glUniform3f(ws.uDeepColor, lerp(0.08f, 0.02f, nightFactor), lerp(0.28f, 0.07f, nightFactor), lerp(0.42f, 0.14f, nightFactor))
        GLES20.glUniform1f(ws.uRainWetness, rainWetness)
        GLES20.glUniform1f(ws.uHdrMode, if (hdrMode) 1f else 0f)
        GLES20.glUniform1f(ws.uDetail, if (settings.graphicsQuality == GraphicsQuality.LOW) 0f else 1f)
        GLES20.glEnableVertexAttribArray(ws.aPos)
        GLES20.glEnableVertexAttribArray(ws.aColor)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, cityGeo.waterMesh.vboId)
        GLES20.glVertexAttribPointer(ws.aPos, 3, GLES20.GL_FLOAT, false, GlMesh.STRIDE_BYTES, 0)
        GLES20.glVertexAttribPointer(ws.aColor, 3, GLES20.GL_FLOAT, false, GlMesh.STRIDE_BYTES, 32)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, cityGeo.waterMesh.vertexCount)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, cityGeo.parkPondMesh.vboId)
        GLES20.glVertexAttribPointer(ws.aPos, 3, GLES20.GL_FLOAT, false, GlMesh.STRIDE_BYTES, 0)
        GLES20.glVertexAttribPointer(ws.aColor, 3, GLES20.GL_FLOAT, false, GlMesh.STRIDE_BYTES, 32)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, cityGeo.parkPondMesh.vertexCount)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        GLES20.glDisableVertexAttribArray(ws.aColor)
        GLES20.glDisableVertexAttribArray(ws.aPos)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun drawShadowsAndEffects(
        tex: ProceduralTextures,
        cityGeo: CityGeometry,
        ldx: Float, ldz: Float,
        nightFactor: Float, maxNpcs: Int, carCount: Int, hdrMode: Boolean
    ) {
        val os = overlayShader ?: return
        val qbuf = unitQuadBuf ?: return
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glDepthMask(false)
        GLES20.glUseProgram(os.program)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        GLES20.glEnableVertexAttribArray(os.aPos)
        GLES20.glEnableVertexAttribArray(os.aUv)
        qbuf.position(0); GLES20.glVertexAttribPointer(os.aPos, 3, GLES20.GL_FLOAT, false, 20, qbuf)
        qbuf.position(3); GLES20.glVertexAttribPointer(os.aUv, 2, GLES20.GL_FLOAT, false, 20, qbuf)
        GLES20.glUniform1i(os.uTex, 0)
        GLES20.glUniform1f(os.uHdrMode, if (hdrMode) 1f else 0f)
        GLES20.glUniform1f(os.uEmissiveBoost, 1f)

        if (settings.shadowQuality != ShadowQuality.OFF) {
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex.softShadow)
            val shOff = if (settings.shadowQuality == ShadowQuality.HIGH) 0.42f else 0.18f
            val weatherDim = if (weatherType == WeatherType.CLEAR) 1f else 0.6f
            GLES20.glUniform4f(os.uColor, 0f, 0f, 0f, lerp(0.38f, 0.16f, nightFactor) * weatherDim)
            if (activeVehicleIndex < 0) {
                val gy = TerrainSystem.groundHeight(playerX, playerZ)
                val js = (1f - (playerY - gy) * 0.18f).coerceIn(0.45f, 1f)
                drawGroundQuad(os, playerX - ldx * shOff, gy + 0.08f, playerZ - ldz * shOff, 1.05f * js, 1.05f * js)
            }
            for (i in 0 until maxNpcs) {
                val a = npcSystem.agents[i]
                if (distSq(a.x, a.z, camX, camZ) > 62f * 62f) continue
                val ny = TerrainSystem.groundHeight(a.x, a.z)
                drawGroundQuad(os, a.x - ldx * shOff, ny + 0.08f, a.z - ldz * shOff, 0.90f, 0.90f)
            }
            for (i in 0 until carCount) {
                val c = trafficSystem.cars[i]
                if (distSq(c.x, c.z, camX, camZ) > 95f * 95f) continue
                val cy = TerrainSystem.groundHeight(c.x, c.z)
                drawGroundQuad(os, c.x - ldx * shOff * 0.4f, cy + 0.09f, c.z - ldz * shOff * 0.4f, c.type.halfW * 2.4f, c.type.halfL * 2.2f, c.yaw)
            }
        }

        // Additive glow pools: Streetlights, Headlights, Brake/Reverse Lights, Police/EMS Strobes, GPS Ribbon!
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
        GLES20.glUniform1f(os.uEmissiveBoost, if (hdrMode) 2.2f else 1.0f)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex.softGlow)
        val glowLimSq = settings.graphicsQuality.glowDistance * settings.graphicsQuality.glowDistance

        if (nightFactor > 0.12f || weatherType == WeatherType.FOG || weatherType == WeatherType.RAIN) {
            val lAlpha = maxOf(nightFactor * 0.44f, if (weatherType == WeatherType.FOG) 0.24f else 0.14f)
            GLES20.glUniform4f(os.uColor, 1.0f, 0.80f, 0.46f, lAlpha.coerceIn(0f, 0.46f))
            for (lp in cityGeo.streetLights) {
                if (distSq(lp.x, lp.z, camX, camZ) > glowLimSq) continue
                val ly = (lp.y - 6.06f).coerceAtLeast(TerrainSystem.groundHeight(lp.x, lp.z) + 0.14f)
                drawGroundQuad(os, lp.x, ly, lp.z, 11.5f, 11.5f)
            }
            GLES20.glUniform4f(os.uColor, 1.0f, 0.96f, 0.84f, lAlpha.coerceIn(0f, 0.44f))
            for (i in 0 until carCount) {
                val c = trafficSystem.cars[i]
                if (distSq(c.x, c.z, camX, camZ) > glowLimSq) continue
                val yr = Math.toRadians(c.yaw.toDouble()).toFloat()
                val cy = TerrainSystem.groundHeight(c.x, c.z)
                drawGroundQuad(os, c.x + sin(yr) * 6.5f, cy + 0.14f, c.z + cos(yr) * 6.5f, 4.6f, 9.2f, c.yaw)
            }
        }

        // Driven vehicle brake lights, reverse glow & turn indicators
        val driven = trafficSystem.cars.getOrNull(activeVehicleIndex)
        if (driven != null && !firstPersonCam) {
            val yr = Math.toRadians(driven.yaw.toDouble()).toFloat()
            val cy = TerrainSystem.groundHeight(driven.x, driven.z)
            if (vehicleBrakeActive) {
                GLES20.glUniform4f(os.uColor, 1.0f, 0.14f, 0.10f, 0.65f)
                drawGroundQuad(os, driven.x - sin(yr) * (driven.type.halfL + 1.8f), cy + 0.24f, driven.z - cos(yr) * (driven.type.halfL + 1.8f), 3.6f, 3.8f, driven.yaw)
            }
            if (vehicleSpeed < -0.5f) {
                GLES20.glUniform4f(os.uColor, 0.95f, 0.96f, 1.0f, 0.45f)
                drawGroundQuad(os, driven.x - sin(yr) * (driven.type.halfL + 2.6f), cy + 0.18f, driven.z - cos(yr) * (driven.type.halfL + 2.6f), 3.2f, 4.2f, driven.yaw)
            }
        }

        // Police & Ambulance alternating red/blue strobe light pools!
        val strobeRed = ((worldClock * 6.5f).toInt() % 2 == 0)
        for (i in 0 until carCount) {
            val c = trafficSystem.cars[i]
            if (!c.type.isEmergency || distSq(c.x, c.z, camX, camZ) > 120f * 120f) continue
            if (!c.isPlayerDriven && c.isHijackedOrParked) continue
            val cy = TerrainSystem.groundHeight(c.x, c.z)
            if (strobeRed) GLES20.glUniform4f(os.uColor, 1.0f, 0.15f, 0.15f, 0.42f)
            else GLES20.glUniform4f(os.uColor, 0.18f, 0.50f, 1.0f, 0.42f)
            drawGroundQuad(os, c.x, cy + 0.20f, c.z, 9.5f, 9.5f, c.yaw)
        }

        // Active Job pulsing golden beacon ring in 3D world!
        activeJob?.let { job ->
            val pulse = 0.72f + 0.28f * sin(worldClock * 4.5f)
            val jy = TerrainSystem.groundHeight(job.targetX, job.targetZ)
            GLES20.glUniform4f(os.uColor, 0.98f, 0.78f, 0.34f, 0.65f * pulse)
            drawGroundQuad(os, job.targetX, jy + 0.22f, job.targetZ, 8.2f * pulse, 8.2f * pulse)
            GLES20.glUniform4f(os.uColor, 0.25f, 0.88f, 1.0f, 0.55f)
            drawGroundQuad(os, job.targetX, jy + 0.26f, job.targetZ, 4.2f, 4.2f)
        }

        // True 3D glowing bullet tracer beams (pitched accurately to crosshair target!)
        if (tracers.isNotEmpty()) {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex.white)
            GLES20.glUniform4f(os.uColor, 1.0f, 0.90f, 0.58f, 0.94f)
            for (tr in tracers) {
                val mx = (tr.sx + tr.ex) * 0.5f; val my = (tr.sy + tr.ey) * 0.5f; val mz = (tr.sz + tr.ez) * 0.5f
                val ddx = tr.ex - tr.sx; val ddy = tr.ey - tr.sy; val ddz = tr.ez - tr.sz
                val len = kotlin.math.sqrt(ddx * ddx + ddy * ddy + ddz * ddz).coerceAtLeast(0.4f)
                val horiz = hypot(ddx, ddz).coerceAtLeast(0.01f)
                val yaw = Math.toDegrees(atan2(ddx.toDouble(), ddz.toDouble())).toFloat()
                val pitch = -Math.toDegrees(atan2(ddy.toDouble(), horiz.toDouble())).toFloat()
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, mx, my, mz)
                Matrix.rotateM(modelMatrix, 0, yaw, 0f, 1f, 0f)
                Matrix.rotateM(modelMatrix, 0, pitch, 1f, 0f, 0f)
                Matrix.scaleM(modelMatrix, 0, 0.08f, 1f, len)
                Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
                GLES20.glUniformMatrix4fv(os.uMvp, 1, false, mvpMatrix, 0)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
            }
        }

        // Crisp terrain-following GPS ribbon guides in 3D world!
        if (routePoints.size >= 2) {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex.white)
            GLES20.glUniform4f(os.uColor, 0.25f, 0.86f, 1.0f, 0.44f)
            for (i in 1 until routePoints.size) {
                val p0 = routePoints[i - 1]; val p1 = routePoints[i]
                val totalSeg = hypot(p1.x - p0.x, p1.z - p0.z)
                if (totalSeg < 0.2f) continue
                val mx = (p0.x + p1.x) * 0.5f; val mz = (p0.z + p1.z) * 0.5f
                val cullR = 280f + totalSeg * 0.5f
                if (distSq(mx, mz, camX, camZ) > cullR * cullR) continue
                val steps = ((totalSeg / 14f).toInt()).coerceIn(1, 16)
                val yaw = Math.toDegrees(atan2((p1.x - p0.x).toDouble(), (p1.z - p0.z).toDouble())).toFloat()
                for (s in 0 until steps) {
                    val t0 = s.toFloat() / steps
                    val t1 = (s + 1).toFloat() / steps
                    val ax = lerp(p0.x, p1.x, t0); val az = lerp(p0.z, p1.z, t0)
                    val bx = lerp(p0.x, p1.x, t1); val bz = lerp(p0.z, p1.z, t1)
                    val smx = (ax + bx) * 0.5f; val smz = (az + bz) * 0.5f
                    if (distSq(smx, smz, camX, camZ) > 280f * 280f) continue
                    val y0 = TerrainSystem.groundHeight(ax, az) + 0.20f
                    val y1 = TerrainSystem.groundHeight(bx, bz) + 0.20f
                    val ddx = bx - ax; val ddy = y1 - y0; val ddz = bz - az
                    val horiz = hypot(ddx, ddz).coerceAtLeast(0.1f)
                    val len3d = kotlin.math.sqrt(horiz * horiz + ddy * ddy)
                    val pitch = -Math.toDegrees(atan2(ddy.toDouble(), horiz.toDouble())).toFloat()
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, smx, (y0 + y1) * 0.5f, smz)
                    Matrix.rotateM(modelMatrix, 0, yaw, 0f, 1f, 0f)
                    Matrix.rotateM(modelMatrix, 0, pitch, 1f, 0f, 0f)
                    Matrix.scaleM(modelMatrix, 0, 1.45f, 1f, len3d)
                    Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
                    GLES20.glUniformMatrix4fv(os.uMvp, 1, false, mvpMatrix, 0)
                    GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
                }
            }
        }

        GLES20.glDisableVertexAttribArray(os.aPos)
        GLES20.glDisableVertexAttribArray(os.aUv)
        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun drawGroundQuad(os: OverlayQuadShader, x: Float, y: Float, z: Float, sx: Float, sz: Float, yawDeg: Float = 0f) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        if (yawDeg != 0f) Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, sx, 1f, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(os.uMvp, 1, false, mvpMatrix, 0)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
    }

    private fun buildSkyDome() {
        val lat = 12; val lon = 20; val radius = 620f
        val verts = FloatArray(lat * lon * 6 * 3)
        var p = 0
        for (i in 0 until lat) {
            val phi0 = ((i.toFloat() / lat) - 0.1f) * (PI.toFloat() * 0.6f)
            val phi1 = (((i + 1).toFloat() / lat) - 0.1f) * (PI.toFloat() * 0.6f)
            val cp0 = cos(phi0); val sp0 = sin(phi0); val cp1 = cos(phi1); val sp1 = sin(phi1)
            for (j in 0 until lon) {
                val th0 = (j.toFloat() / lon) * 2f * PI.toFloat()
                val th1 = ((j + 1).toFloat() / lon) * 2f * PI.toFloat()
                val ct0 = cos(th0); val st0 = sin(th0); val ct1 = cos(th1); val st1 = sin(th1)
                verts[p++] = radius * cp0 * ct0; verts[p++] = radius * sp0; verts[p++] = radius * cp0 * st0
                verts[p++] = radius * cp0 * ct1; verts[p++] = radius * sp0; verts[p++] = radius * cp0 * st1
                verts[p++] = radius * cp1 * ct1; verts[p++] = radius * sp1; verts[p++] = radius * cp1 * st1
                verts[p++] = radius * cp0 * ct0; verts[p++] = radius * sp0; verts[p++] = radius * cp0 * st0
                verts[p++] = radius * cp1 * ct1; verts[p++] = radius * sp1; verts[p++] = radius * cp1 * st1
                verts[p++] = radius * cp1 * ct0; verts[p++] = radius * sp1; verts[p++] = radius * cp1 * st0
            }
        }
        skyDomeVerts = p / 3
        skyDomeBuf = ByteBuffer.allocateDirect(verts.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(verts); position(0)
        }
    }

    private fun buildUnitQuad() {
        val verts = floatArrayOf(
            -0.5f, 0f, -0.5f, 0f, 0f, -0.5f, 0f, 0.5f, 0f, 1f, 0.5f, 0f, 0.5f, 1f, 1f,
            -0.5f, 0f, -0.5f, 0f, 0f,  0.5f, 0f, 0.5f, 1f, 1f, 0.5f, 0f, -0.5f, 1f, 0f
        )
        unitQuadBuf = ByteBuffer.allocateDirect(verts.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(verts); position(0)
        }
    }

    private fun emitHudSnapshot(isNight: Boolean) {
        val loc = WorldLocations.locationAt(playerX, playerZ)
        val hh = currentHour.toInt() % 24
        val mm = ((currentHour - hh) * 60f).toInt().coerceIn(0, 59)
        val maxN = settings.graphicsQuality.maxNpcs.coerceAtMost(npcSystem.agents.size)
        val npcs = ArrayList<MapDot>(maxN)
        for (i in 0 until maxN) { val a = npcSystem.agents[i]; npcs.add(MapDot(a.x, a.z)) }
        val carCount = (settings.graphicsQuality.maxCars + trafficSystem.parkedCount).coerceAtMost(trafficSystem.cars.size)
        val cars = ArrayList<MapDot>(carCount)
        for (i in 0 until carCount) { val c = trafficSystem.cars[i]; cars.add(MapDot(c.x, c.z, c.yaw)) }
        val activeCar = trafficSystem.cars.getOrNull(activeVehicleIndex)

        onHudUpdate(
            HudSnapshot(
                playerX = playerX, playerZ = playerZ, playerYaw = playerYaw, cameraYaw = camYaw,
                districtName = loc.name,
                currentLocationId = loc.id,
                timeOfDay = currentHour,
                formattedTime = String.format(Locale.US, "%02d:%02d", hh, mm),
                weather = weatherType,
                stamina = stamina, isSprinting = sprintPressed && playerSpeed > 4.4f && activeVehicleIndex < 0,
                speedBoostActive = speedBoostTimer > 0f,
                inVehicle = activeCar != null, isCarjacking = carjackCarIndex >= 0,
                firstPersonCam = firstPersonCam,
                vehicleSpeedKmh = if (activeCar != null) (abs(vehicleSpeed) * 4.4f).toInt() else 0,
                vehicleGear = vehicleGear,
                vehicleName = activeCar?.type?.displayName ?: "",
                vehicleHealthPct = activeCar?.health?.toInt()?.coerceIn(0, 100) ?: 100,
                activePrompt = if (screenState == GameScreenState.PLAYING) findActivePrompt() else null,
                activeJob = activeJob,
                hasGunLicense = hudHasGunLicense,
                jobsCompleted = hudJobsCompleted,
                weapon = currentWeapon,
                ammoInMag = magAmmo[currentWeapon] ?: 0,
                reserveAmmo = reserveAmmo[currentWeapon] ?: 0,
                isReloading = reloadTimer > 0f,
                aimActive = aimBlend > 0.35f,
                hitMarkerAlpha = hitMarkerAlpha,
                cash = hudCash, level = hudLevel, xpProgress = hudXpProgress,
                distanceKm = distanceTraveled / 1000f,
                waypointX = waypointX, waypointZ = waypointZ,
                waypointLabel = waypointLabel,
                routePoints = routePoints, routeDistMeters = routeDistMeters,
                npcDots = npcs, carDots = cars,
                fps = currentFps, isNight = isNight
            )
        )
    }

    private fun distSq(x1: Float, z1: Float, x2: Float, z2: Float): Float {
        val dx = x1 - x2; val dz = z1 - z2; return dx * dx + dz * dz
    }
    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
    private fun smoothStep(e0: Float, e1: Float, x: Float): Float {
        val t = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f); return t * t * (3f - 2f * t)
    }
    private fun lerpAngle(a: Float, b: Float, t: Float): Float {
        var diff = (b - a) % 360f
        if (diff > 180f) diff -= 360f
        if (diff < -180f) diff += 360f
        return a + diff * t
    }
}
