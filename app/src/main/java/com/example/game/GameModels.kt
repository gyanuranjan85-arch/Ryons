package com.example.game

import androidx.annotation.Keep

@Keep
enum class GameScreenState {
    MAIN_MENU,
    MODE_SELECT,
    PLAYING,
    PAUSED,
    CHARACTER,
    SETTINGS,
    MAP,
    PHONE,
    SHOP
}

@Keep
enum class GraphicsQuality(
    val label: String,
    val drawDistance: Float,
    val maxNpcs: Int,
    val maxCars: Int,
    val glowDistance: Float,
    val enableReflections: Boolean,
    val rainDrops: Int,
    val shadowMapSize: Int,
    val enableNormalMaps: Boolean,
    val enablePostProcess: Boolean,
    val enableSsao: Boolean,
    val enableBloom: Boolean,
    val enableVolumetrics: Boolean,
    val enableDof: Boolean,
    val maxParticles: Int
) {
    LOW(
        label = "Low", drawDistance = 240f, maxNpcs = 14, maxCars = 10,
        glowDistance = 62f, enableReflections = false, rainDrops = 18,
        shadowMapSize = 0, enableNormalMaps = false, enablePostProcess = false,
        enableSsao = false, enableBloom = false, enableVolumetrics = false,
        enableDof = false, maxParticles = 140
    ),
    MEDIUM(
        label = "Medium", drawDistance = 360f, maxNpcs = 24, maxCars = 16,
        glowDistance = 125f, enableReflections = true, rainDrops = 44,
        shadowMapSize = 512, enableNormalMaps = true, enablePostProcess = true,
        enableSsao = true, enableBloom = true, enableVolumetrics = false,
        enableDof = false, maxParticles = 320
    ),
    HIGH(
        label = "High", drawDistance = 560f, maxNpcs = 36, maxCars = 22,
        glowDistance = 210f, enableReflections = true, rainDrops = 76,
        shadowMapSize = 1024, enableNormalMaps = true, enablePostProcess = true,
        enableSsao = true, enableBloom = true, enableVolumetrics = true,
        enableDof = true, maxParticles = 620
    )
}

@Keep
enum class ShadowQuality(val label: String) {
    OFF("Off"),
    STANDARD("Standard"),
    HIGH("High")
}

@Keep
enum class WeatherType(val label: String) {
    CLEAR("Clear"),
    OVERCAST("Cloudy"),
    RAIN("Rain"),
    FOG("Mist")
}

@Keep
enum class TimePreset(val label: String, val hour: Float) {
    REALTIME("Live", -1f),
    DAWN("Dawn", 6.2f),
    NOON("Noon", 13.0f),
    SUNSET("Dusk", 17.8f),
    NIGHT("Night", 22.5f)
}

@Keep
enum class LocationCategory(val label: String, val colorHex: Long) {
    CITY("City", 0xFFE2B86A),
    VILLAGE("Village", 0xFF7EC96D),
    MOUNTAIN("Mountain Region", 0xFFA5B2C2),
    DAM("Dam & Reservoir", 0xFF42C4E8),
    FOREST("Forest & Lake", 0xFF4DA666),
    INDUSTRIAL("Industrial Zone", 0xFFF0985C),
    SERVICE("Public Service", 0xFF6BA6FF),
    SHOP("Commercial Shop", 0xFFE06D5D),
    GARAGE("Garage", 0xFFF2BE5C),
    FUEL("Fuel Station", 0xFF62D18A),
    LANDMARK("Landmark", 0xFFE8D084)
}

data class LocationInfo(
    val id: String,
    val name: String,
    val category: LocationCategory,
    val description: String,
    val x: Float,
    val z: Float,
    val radius: Float = 90f,
    val isMajor: Boolean = false
)

data class VehiclePaintOption(
    val id: String,
    val name: String,
    val hex: Int
) {
    companion object {
        val ALL = listOf(
            VehiclePaintOption("obsidian", "Obsidian", 0xFF1D2229.toInt()),
            VehiclePaintOption("pearl", "Pearl White", 0xFFEBECE8.toInt()),
            VehiclePaintOption("nardo", "Nardo Grey", 0xFF7A828C.toInt()),
            VehiclePaintOption("midnight", "Midnight Blue", 0xFF1E4478.toInt()),
            VehiclePaintOption("crimson", "Crimson", 0xFFA62426.toInt()),
            VehiclePaintOption("emerald", "British Green", 0xFF21523E.toInt()),
            VehiclePaintOption("gold", "Sunset Gold", 0xFFDDA63A.toInt()),
            VehiclePaintOption("sand", "Matte Sand", 0xFFC5AF88.toInt())
        )
        fun byId(id: String): VehiclePaintOption = ALL.firstOrNull { it.id == id } ?: ALL.first()
    }
}

const val GUN_LICENSE_PRICE = 500
const val STARTING_CASH = 250

@Keep
enum class WeaponType(
    val id: String,
    val displayName: String,
    val shortName: String,
    val price: Int,
    val magSize: Int,
    val fireRate: Float,
    val reloadTime: Float,
    val range: Float,
    val recoilKick: Float,
    val spread: Float,
    val pellets: Int,
    val damage: Float,
    val isAuto: Boolean
) {
    UNARMED("unarmed", "Hands", "FIST", 0, 0, 0f, 0f, 0f, 0f, 0f, 0, 0f, false),
    PISTOL("pistol_9", "VX-9 Pistol", "9MM", 450, 15, 4.4f, 1.05f, 70f, 0.32f, 0.012f, 1, 28f, false),
    SMG("smg_k", "K-Vector SMG", "SMG", 1100, 32, 10.5f, 1.35f, 58f, 0.22f, 0.036f, 1, 18f, true),
    SHOTGUN("shotgun_m", "M8 Trench", "SHG", 1750, 8, 1.35f, 1.75f, 32f, 0.90f, 0.088f, 6, 17f, false),
    RIFLE("rifle_ar", "RX-47 Rifle", "AR", 2600, 30, 8.2f, 1.65f, 125f, 0.40f, 0.022f, 1, 34f, true),
    SNIPER("sniper_50", "A-50 Marksman", "SNP", 3900, 5, 0.85f, 2.0f, 240f, 1.20f, 0.002f, 1, 95f, false);

    companion object {
        val SHOP_LIST = listOf(PISTOL, SMG, SHOTGUN, RIFLE, SNIPER)
        fun byId(id: String): WeaponType = entries.firstOrNull { it.id == id } ?: UNARMED
    }
}

@Keep
enum class JobType(
    val id: String,
    val title: String,
    val buildingName: String,
    val pay: Int,
    val xp: Int,
    val shortHint: String,
    val accentHex: Long
) {
    COURIER("courier", "City Courier", "Logistics Depot", 180, 90, "Deliver express parcel", 0xFFE6A24C),
    TAXI("taxi", "Metro Taxi", "Transit Hub", 220, 110, "Pickup & drop passenger", 0xFFE2B86A),
    BARISTA("barista", "Barista Shift", "Central Café", 110, 60, "Quick counter shift", 0xFF56B881),
    SECURITY("security", "Security Patrol", "City Hall", 260, 125, "Clear 3 patrol points", 0xFF4CA6B8),
    VALET("valet", "Valet Delivery", "Auto Workshop", 310, 140, "Deliver client vehicle", 0xFFD96B59);

    companion object {
        fun byId(id: String): JobType? = entries.firstOrNull { it.id == id }
    }
}

data class ActiveJobState(
    val type: JobType,
    val stage: Int,
    val totalStages: Int,
    val targetX: Float,
    val targetZ: Float,
    val targetLabel: String,
    val rewardCash: Int,
    val rewardXp: Int,
    val workProgress: Float = 0f
)

@Keep
data class OutfitStyle(
    val id: String,
    val name: String,
    val price: Int,
    val jacketColor: Int,
    val shirtColor: Int,
    val pantsColor: Int,
    val shoeColor: Int,
    val accentColor: Int,
    val hairColor: Int,
    val skinColor: Int,
    val hairStyle: Int = 0
) {
    companion object {
        val ALL: List<OutfitStyle> = listOf(
            OutfitStyle("urban_noir", "Noir Bomber", 0, 0xFF1F2630.toInt(), 0xFF566070.toInt(), 0xFF171B22.toInt(), 0xFFE6E3DC.toInt(), 0xFFE2B86A.toInt(), 0xFF1C1714.toInt(), 0xFFCF9E7E.toInt(), 0),
            OutfitStyle("coastal_linen", "Coastal Sand", 250, 0xFFC5B090.toInt(), 0xFFF0EDE6.toInt(), 0xFF1E2D45.toInt(), 0xFF7D5638.toInt(), 0xFF4FB0C6.toInt(), 0xFF3A291F.toInt(), 0xFFD9AE90.toInt(), 1),
            OutfitStyle("olive_field", "Field Olive", 400, 0xFF3D5040.toInt(), 0xFFA6523E.toInt(), 0xFF2B2E33.toInt(), 0xFFE6DCC9.toInt(), 0xFFE6A24C.toInt(), 0xFF1C1714.toInt(), 0xFFBD8868.toInt(), 2),
            OutfitStyle("horizon_tech", "Cobalt Shell", 600, 0xFF214E84.toInt(), 0xFFC2CCD8.toInt(), 0xFF181C24.toInt(), 0xFFD8DFE8.toInt(), 0xFF58C48A.toInt(), 0xFF28201B.toInt(), 0xFFCB9979.toInt(), 0),
            OutfitStyle("crimson_racer", "Crimson GT", 900, 0xFF96282A.toInt(), 0xFF1C2026.toInt(), 0xFF1A1D22.toInt(), 0xFFF0EDE6.toInt(), 0xFFF5D58E.toInt(), 0xFF1A1512.toInt(), 0xFFD2A284.toInt(), 3),
            OutfitStyle("alpine_ivory", "Alpine Cream", 1200, 0xFFE8E2D6.toInt(), 0xFF28303B.toInt(), 0xFF343C48.toInt(), 0xFF1D2228.toInt(), 0xFFE2B86A.toInt(), 0xFF2F231B.toInt(), 0xFFD7A98C.toInt(), 1)
        )
        fun byId(id: String): OutfitStyle = ALL.firstOrNull { it.id == id } ?: ALL.first()
    }
}

@Keep
data class PhoneModel(
    val id: String,
    val name: String,
    val price: Int,
    val accentHex: Long,
    val cashBonusPct: Int
) {
    companion object {
        val ALL = listOf(
            PhoneModel("slate_s1", "Slate S1", 0, 0xFF64B5E6, 0),
            PhoneModel("core_pro", "Core Pro", 450, 0xFF58C48A, 15),
            PhoneModel("ryons_x", "RYONS X", 1100, 0xFFE5BE72, 30)
        )
        fun byId(id: String): PhoneModel = ALL.firstOrNull { it.id == id } ?: ALL.first()
    }
}

@Keep
enum class ShopCategory(val title: String) {
    CLOTHES("Apparel"),
    PHONES("Tech"),
    MARKET("Market"),
    CAFE("Café"),
    GARAGE("Garage"),
    ARMORY("Armory"),
    CITY_HALL("City Hall")
}

data class DistrictInfo(
    val id: String,
    val name: String,
    val shortName: String,
    val centerX: Float,
    val centerZ: Float,
    val minX: Float,
    val maxX: Float,
    val minZ: Float,
    val maxZ: Float,
    val fastTravelYaw: Float,
    val colorHex: Long
)

enum class InteractType {
    ENTER_VEHICLE,
    SHOP_CLOTHES,
    SHOP_PHONES,
    SHOP_MARKET,
    SHOP_CAFE,
    SHOP_GARAGE,
    SHOP_ARMORY,
    SHOP_CITY_HALL,
    JOB_COURIER,
    JOB_TAXI,
    JOB_BARISTA,
    JOB_SECURITY,
    JOB_VALET,
    TALK_NPC,
    OVERLOOK_VIEW
}

data class InteractableItem(
    val id: String,
    val type: InteractType,
    val label: String,
    val x: Float,
    val y: Float,
    val z: Float,
    val radius: Float = 5.2f,
    val targetVehicleIndex: Int = -1,
    val targetNpcId: Int = -1
)

data class ColliderBox(
    val minX: Float,
    val maxX: Float,
    val minZ: Float,
    val maxZ: Float,
    val minY: Float = 0f,
    val maxY: Float = 30f
)

data class GameSettings(
    val graphicsQuality: GraphicsQuality = GraphicsQuality.MEDIUM,
    val shadowQuality: ShadowQuality = ShadowQuality.STANDARD,
    val cameraSensitivity: Float = 1.0f,
    val invertY: Boolean = false,
    val masterVolume: Float = 0.8f,
    val sfxVolume: Float = 0.85f,
    val ambienceVolume: Float = 0.65f,
    val useRealTimeClock: Boolean = true,
    val showFps: Boolean = false
)

data class SaveData(
    val hasSave: Boolean = false,
    val playerX: Float = 75f,
    val playerY: Float = 0.24f,
    val playerZ: Float = -525f,
    val playerYaw: Float = 180f,
    val outfitId: String = "urban_noir",
    val phoneId: String = "slate_s1",
    val ownedOutfits: Set<String> = setOf("urban_noir"),
    val ownedPhones: Set<String> = setOf("slate_s1"),
    val ownedCars: Set<String> = setOf("luxury_sedan"),
    val carColors: Map<String, Int> = emptyMap(),
    val carDamage: Map<String, Int> = emptyMap(),
    val discoveredLocations: Set<String> = setOf("loc_central_square"),
    val ownedWeapons: Set<String> = setOf("unarmed"),
    val equippedWeaponId: String = "unarmed",
    val hasGunLicense: Boolean = false,
    val jobsCompleted: Int = 0,
    val cash: Int = STARTING_CASH,
    val xp: Int = 0,
    val level: Int = 1,
    val manualTimeOfDay: Float = 16.5f,
    val distanceTraveled: Float = 0f,
    val settings: GameSettings = GameSettings()
)

data class MapDot(
    val x: Float,
    val z: Float,
    val yaw: Float = 0f
)

data class RoutePoint(val x: Float, val z: Float)

data class HudSnapshot(
    val playerX: Float = 75f,
    val playerZ: Float = -525f,
    val playerYaw: Float = 180f,
    val cameraYaw: Float = 180f,
    val districtName: String = "Central Square",
    val currentLocationId: String = "loc_central_square",
    val timeOfDay: Float = 16.5f,
    val formattedTime: String = "16:30",
    val weather: WeatherType = WeatherType.CLEAR,
    val stamina: Float = 1f,
    val isSprinting: Boolean = false,
    val speedBoostActive: Boolean = false,
    val inVehicle: Boolean = false,
    val isCarjacking: Boolean = false,
    val firstPersonCam: Boolean = false,
    val vehicleSpeedKmh: Int = 0,
    val vehicleGear: Int = 1,
    val vehicleName: String = "",
    val vehicleHealthPct: Int = 100,
    val activePrompt: InteractableItem? = null,
    val activeJob: ActiveJobState? = null,
    val hasGunLicense: Boolean = false,
    val jobsCompleted: Int = 0,
    val weapon: WeaponType = WeaponType.UNARMED,
    val ammoInMag: Int = 0,
    val reserveAmmo: Int = 0,
    val isReloading: Boolean = false,
    val aimActive: Boolean = false,
    val hitMarkerAlpha: Float = 0f,
    val cash: Int = STARTING_CASH,
    val level: Int = 1,
    val xpProgress: Float = 0f,
    val distanceKm: Float = 0f,
    val waypointX: Float? = null,
    val waypointZ: Float? = null,
    val waypointLabel: String? = null,
    val routePoints: List<RoutePoint> = emptyList(),
    val routeDistMeters: Int = 0,
    val npcDots: List<MapDot> = emptyList(),
    val carDots: List<MapDot> = emptyList(),
    val fps: Int = 60,
    val isNight: Boolean = false
)

data class ShopMapPin(
    val id: String,
    val name: String,
    val category: ShopCategory,
    val x: Float,
    val z: Float,
    val isJob: Boolean = false
)
