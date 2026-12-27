package com.example.game

import android.content.Context
import android.content.SharedPreferences
import com.example.game.world.CityLayout

class SaveRepository(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("ryons_save_v5", Context.MODE_PRIVATE)

    fun load(): SaveData {
        val hasSave = prefs.getBoolean("has_save", false)
        val graphics = runCatching {
            GraphicsQuality.valueOf(prefs.getString("set_graphics", GraphicsQuality.MEDIUM.name)!!)
        }.getOrDefault(GraphicsQuality.MEDIUM)
        val shadows = runCatching {
            ShadowQuality.valueOf(prefs.getString("set_shadows", ShadowQuality.STANDARD.name)!!)
        }.getOrDefault(ShadowQuality.STANDARD)

        val settings = GameSettings(
            graphicsQuality = graphics,
            shadowQuality = shadows,
            cameraSensitivity = prefs.getFloat("set_sens", 1.0f),
            invertY = prefs.getBoolean("set_invert_y", false),
            masterVolume = prefs.getFloat("set_vol_master", 0.8f),
            sfxVolume = prefs.getFloat("set_vol_sfx", 0.85f),
            ambienceVolume = prefs.getFloat("set_vol_amb", 0.65f),
            useRealTimeClock = prefs.getBoolean("set_realtime", true),
            showFps = prefs.getBoolean("set_show_fps", false)
        )

        val ownedOutfits = prefs.getStringSet("owned_outfits", setOf("urban_noir"))?.toSet() ?: setOf("urban_noir")
        val ownedPhones = prefs.getStringSet("owned_phones", setOf("slate_s1"))?.toSet() ?: setOf("slate_s1")
        val ownedCars = prefs.getStringSet("owned_cars", setOf("luxury_sedan"))?.toSet() ?: setOf("luxury_sedan")
        val ownedWeapons = prefs.getStringSet("owned_weapons", setOf("unarmed"))?.toSet() ?: setOf("unarmed")
        val discovered = prefs.getStringSet("discovered_locs", setOf("loc_central_square"))?.toSet() ?: setOf("loc_central_square")
        val eqWeapon = prefs.getString("equipped_weapon", "unarmed") ?: "unarmed"

        val carColors = decodeIntMap(prefs.getString("car_colors", "") ?: "")
        val carDamage = decodeIntMap(prefs.getString("car_damage", "") ?: "")

        return SaveData(
            hasSave = hasSave,
            playerX = prefs.getFloat("player_x", CityLayout.PLAYER_SPAWN_X),
            playerY = prefs.getFloat("player_y", 0.24f),
            playerZ = prefs.getFloat("player_z", CityLayout.PLAYER_SPAWN_Z),
            playerYaw = prefs.getFloat("player_yaw", 180f),
            outfitId = prefs.getString("outfit_id", "urban_noir") ?: "urban_noir",
            phoneId = prefs.getString("phone_id", "slate_s1") ?: "slate_s1",
            ownedOutfits = ownedOutfits + "urban_noir",
            ownedPhones = ownedPhones + "slate_s1",
            ownedCars = ownedCars + "luxury_sedan",
            carColors = carColors,
            carDamage = carDamage,
            discoveredLocations = discovered + "loc_central_square",
            ownedWeapons = ownedWeapons + "unarmed",
            equippedWeaponId = if (ownedWeapons.contains(eqWeapon)) eqWeapon else "unarmed",
            hasGunLicense = prefs.getBoolean("has_gun_license", false),
            jobsCompleted = prefs.getInt("jobs_completed", 0),
            cash = prefs.getInt("cash", STARTING_CASH),
            xp = prefs.getInt("xp", 0),
            level = prefs.getInt("level", 1),
            manualTimeOfDay = prefs.getFloat("manual_time", 16.5f),
            distanceTraveled = prefs.getFloat("distance_m", 0f),
            settings = settings
        )
    }

    fun saveGameState(
        x: Float, y: Float, z: Float, yaw: Float,
        outfitId: String, phoneId: String,
        ownedOutfits: Set<String>, ownedPhones: Set<String>,
        ownedCars: Set<String>,
        carColors: Map<String, Int>,
        carDamage: Map<String, Int>,
        discoveredLocations: Set<String>,
        ownedWeapons: Set<String>,
        equippedWeaponId: String,
        hasGunLicense: Boolean,
        jobsCompleted: Int,
        cash: Int, xp: Int, level: Int, distance: Float
    ) {
        prefs.edit()
            .putBoolean("has_save", true)
            .putFloat("player_x", x)
            .putFloat("player_y", y)
            .putFloat("player_z", z)
            .putFloat("player_yaw", yaw)
            .putString("outfit_id", outfitId)
            .putString("phone_id", phoneId)
            .putStringSet("owned_outfits", ownedOutfits)
            .putStringSet("owned_phones", ownedPhones)
            .putStringSet("owned_cars", ownedCars)
            .putString("car_colors", encodeIntMap(carColors))
            .putString("car_damage", encodeIntMap(carDamage))
            .putStringSet("discovered_locs", discoveredLocations)
            .putStringSet("owned_weapons", ownedWeapons)
            .putString("equipped_weapon", equippedWeaponId)
            .putBoolean("has_gun_license", hasGunLicense)
            .putInt("jobs_completed", jobsCompleted)
            .putInt("cash", cash)
            .putInt("xp", xp)
            .putInt("level", level)
            .putFloat("distance_m", distance)
            .apply()
    }

    fun saveSettings(s: GameSettings) {
        prefs.edit()
            .putString("set_graphics", s.graphicsQuality.name)
            .putString("set_shadows", s.shadowQuality.name)
            .putFloat("set_sens", s.cameraSensitivity)
            .putBoolean("set_invert_y", s.invertY)
            .putFloat("set_vol_master", s.masterVolume)
            .putFloat("set_vol_sfx", s.sfxVolume)
            .putFloat("set_vol_amb", s.ambienceVolume)
            .putBoolean("set_realtime", s.useRealTimeClock)
            .putBoolean("set_show_fps", s.showFps)
            .apply()
    }

    fun resetProgress() {
        prefs.edit()
            .putBoolean("has_save", false)
            .putFloat("player_x", CityLayout.PLAYER_SPAWN_X)
            .putFloat("player_y", 0.24f)
            .putFloat("player_z", CityLayout.PLAYER_SPAWN_Z)
            .putFloat("player_yaw", 180f)
            .putString("outfit_id", "urban_noir")
            .putString("phone_id", "slate_s1")
            .putStringSet("owned_outfits", setOf("urban_noir"))
            .putStringSet("owned_phones", setOf("slate_s1"))
            .putStringSet("owned_cars", setOf("luxury_sedan"))
            .putString("car_colors", "")
            .putString("car_damage", "")
            .putStringSet("discovered_locs", setOf("loc_central_square"))
            .putStringSet("owned_weapons", setOf("unarmed"))
            .putString("equipped_weapon", "unarmed")
            .putBoolean("has_gun_license", false)
            .putInt("jobs_completed", 0)
            .putInt("cash", STARTING_CASH)
            .putInt("xp", 0)
            .putInt("level", 1)
            .putFloat("distance_m", 0f)
            .apply()
    }

    private fun encodeIntMap(map: Map<String, Int>): String =
        map.entries.joinToString(";") { "${it.key}=${it.value}" }

    private fun decodeIntMap(raw: String): Map<String, Int> {
        if (raw.isBlank()) return emptyMap()
        val out = HashMap<String, Int>()
        for (part in raw.split(";")) {
            val eq = part.indexOf('=')
            if (eq > 0) {
                val k = part.substring(0, eq)
                val v = part.substring(eq + 1).toIntOrNull()
                if (v != null) out[k] = v
            }
        }
        return out
    }
}
