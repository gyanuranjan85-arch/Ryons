package com.example.game.world

import com.example.game.LocationCategory
import com.example.game.LocationInfo
import kotlin.math.hypot

/** Fixed database of named destinations; every one sits beside the real road network. */
object WorldLocations {
    val ALL: List<LocationInfo> = listOf(
        LocationInfo("loc_central_square", "Central Square", LocationCategory.CITY, "Commercial heart of Ryons City with open plaza and enterable shops.", 75f, -525f, 125f, isMajor = true),
        LocationInfo("loc_downtown_core", "Ryons Downtown", LocationCategory.CITY, "Glass towers and the financial district.", 75f, -750f, 210f, isMajor = true),
        LocationInfo("loc_north_towers", "Highline Towers", LocationCategory.CITY, "Corporate towers at the north edge of Downtown.", 225f, -930f, 130f, isMajor = false),
        LocationInfo("loc_skyline_hotel", "Grand Aurelia Hotel", LocationCategory.LANDMARK, "Luxury high-rise hotel.", -75f, -825f, 80f, isMajor = false),
        LocationInfo("loc_east_hotel", "Horizon Crown Hotel", LocationCategory.LANDMARK, "Upscale Downtown hotel.", 225f, -825f, 75f, isMajor = false),
        LocationInfo("loc_grand_mall", "Ryons Grand Mall", LocationCategory.SHOP, "Domed shopping complex near the riverfront.", -75f, -225f, 100f, isMajor = true),
        LocationInfo("loc_university", "Ryons University", LocationCategory.LANDMARK, "Domed academic campus near Sapphire Lake.", 375f, -225f, 100f, isMajor = true),
        LocationInfo("loc_stadium", "Ryons Sports Stadium", LocationCategory.LANDMARK, "Soccer stadium and running track.", 225f, -225f, 105f, isMajor = true),
        LocationInfo("loc_roundabout", "Central Roundabout", LocationCategory.LANDMARK, "Landscaped traffic circle where the central highway meets the city.", -150f, -600f, 75f, isMajor = false),
        LocationInfo("loc_city_hall", "Ryons City Hall", LocationCategory.SERVICE, "Gun licences and patrol shifts.", 225f, -516f, 75f, isMajor = false),
        LocationInfo("loc_metro_hospital", "Grand Hospital", LocationCategory.SERVICE, "Main medical centre of Ryons City.", 375f, -525f, 80f, isMajor = true),
        LocationInfo("loc_police_hq", "North Police Headquarters", LocationCategory.SERVICE, "Metropolitan police command.", 375f, -675f, 80f, isMajor = false),
        LocationInfo("loc_fire_station", "Station 1 Fire Dept", LocationCategory.SERVICE, "Fire and rescue engine bays.", 225f, -675f, 70f, isMajor = false),
        LocationInfo("loc_reserve_bank", "Ryons Reserve Bank", LocationCategory.SERVICE, "Colonnaded reserve bank.", 75f, -675f, 80f, isMajor = false),
        LocationInfo("loc_grand_park", "Grand Park", LocationCategory.LANDMARK, "Fountain, gazebo and pond.", -75f, -525f, 85f, isMajor = true),
        LocationInfo("loc_garage_central", "Central Auto Garage", LocationCategory.GARAGE, "Vehicle repairs and your owned cars.", 108f, -345f, 60f, isMajor = false),
        LocationInfo("loc_armory_central", "Central Armory", LocationCategory.SHOP, "Licensed armory.", 38f, -395f, 50f, isMajor = false),
        LocationInfo("loc_transit_hub", "Ryons Transit Hub", LocationCategory.SERVICE, "Bus and taxi terminal.", 225f, -362f, 60f, isMajor = false),
        LocationInfo("loc_logistics_depot", "Logistics Depot", LocationCategory.INDUSTRIAL, "Courier depot.", 375f, -366f, 60f, isMajor = false),
        LocationInfo("loc_old_town", "Old Town", LocationCategory.CITY, "Historic district of warm stucco houses.", -300f, -495f, 160f, isMajor = true),
        LocationInfo("loc_clock_tower", "Old Town Clock Tower", LocationCategory.LANDMARK, "Stone tower anchoring Old Town.", -265f, -495f, 60f, isMajor = false),
        LocationInfo("loc_old_bazaar", "Central Market", LocationCategory.SHOP, "Traditional market with awnings.", -365f, -510f, 65f, isMajor = false),
        LocationInfo("loc_river_promenade", "Riverside District", LocationCategory.CITY, "Riverfront drive along the north bank.", 30f, -20f, 150f, isMajor = true),
        LocationInfo("loc_silver_heights", "Silver Heights", LocationCategory.CITY, "North-east villa suburb among lakes.", 1180f, -800f, 220f, isMajor = true),
        LocationInfo("loc_northcrest_clinic", "Silver Heights Clinic", LocationCategory.SERVICE, "Suburban medical centre.", 1125f, -825f, 75f, isMajor = false),
        LocationInfo("loc_heights_market", "Silver Heights Shops", LocationCategory.SHOP, "Neighbourhood shopping.", 1125f, -975f, 75f, isMajor = false),
        LocationInfo("loc_sapphire_lake", "Sapphire Lake", LocationCategory.FOREST, "Large lake east of the city.", 760f, -430f, 230f, isMajor = true),
        LocationInfo("loc_sapphire_bistro", "Sapphire Lake Bistro", LocationCategory.SHOP, "Waterfront cafe.", 535f, -329f, 70f, isMajor = false),
        LocationInfo("loc_crystal_lake", "Crystal Lake", LocationCategory.FOREST, "The big north-eastern lake.", 1430f, -1150f, 200f, isMajor = true),
        LocationInfo("loc_willow_water", "Willow Water", LocationCategory.FOREST, "Quiet suburban lake.", 1300f, -560f, 110f, isMajor = false),
        LocationInfo("loc_northern_mere", "Northern Mere", LocationCategory.FOREST, "Small lake beside the northern highway.", 700f, -1420f, 90f, isMajor = false),
        LocationInfo("loc_northvale", "Northvale", LocationCategory.VILLAGE, "Hillside neighbourhood north of Downtown.", 150f, -1100f, 180f, isMajor = true),
        LocationInfo("loc_central_bridge", "Grand Central Bridge", LocationCategory.LANDMARK, "Main crossing of the Grand River.", -150f, 130f, 100f, isMajor = true),
        LocationInfo("loc_east_river_bridge", "East Estuary Bridge", LocationCategory.LANDMARK, "Eastern expressway crossing.", 1000f, -60f, 95f, isMajor = false),
        LocationInfo("loc_west_river_bridge", "Westbridge Crossing", LocationCategory.LANDMARK, "Coastal highway bridge at the western river mouth.", -1590f, -460f, 120f, isMajor = false),
        LocationInfo("loc_coastal_highway", "Coastal Highway", LocationCategory.LANDMARK, "Ring road following the whole coastline.", 1560f, 330f, 110f, isMajor = true),
        LocationInfo("loc_mount_valen", "Blackstone Mountains", LocationCategory.MOUNTAIN, "The highest rocky range in RYONS.", -1330f, -1430f, 260f, isMajor = true),
        LocationInfo("loc_eagle_ridge", "Eagle Ridge", LocationCategory.MOUNTAIN, "Viewpoint above the switchback road.", -1180f, -1050f, 150f, isMajor = true),
        LocationInfo("loc_northspire", "Northspire Peak", LocationCategory.MOUNTAIN, "Steep ridge beside the reservoir.", -950f, -1520f, 150f, isMajor = false),
        LocationInfo("loc_westpeak", "Westpeak Bluff", LocationCategory.MOUNTAIN, "Western coastal cliffs.", -1530f, -650f, 150f, isMajor = false),
        LocationInfo("loc_pinecrest_peak", "Pinecrest Ridge", LocationCategory.MOUNTAIN, "Northern massif above the city.", 150f, -1500f, 220f, isMajor = false),
        LocationInfo("loc_highland_valley", "Highland Valley", LocationCategory.MOUNTAIN, "Deep valley road through the highlands.", -1000f, -900f, 170f, isMajor = true),
        LocationInfo("loc_alpine_tarn", "Alpine Tarn", LocationCategory.FOREST, "High mountain lake.", -1420f, -1200f, 110f, isMajor = true),
        LocationInfo("loc_ridgeview_tarn", "Ridgeview Lake", LocationCategory.FOREST, "Highland lake ringed by a scenic road.", -930f, -660f, 110f, isMajor = true),
        LocationInfo("loc_crystal_dam", "Crystal Dam", LocationCategory.DAM, "Hydroelectric dam with spillways.", -600f, -1180f, 140f, isMajor = true),
        LocationInfo("loc_crystal_reservoir", "Grand Reservoir", LocationCategory.DAM, "Mountain water held by Crystal Dam.", -600f, -1360f, 180f, isMajor = true),
        LocationInfo("loc_westbridge", "Westbridge", LocationCategory.CITY, "Separate town south-west of the river.", -1125f, 150f, 260f, isMajor = true),
        LocationInfo("loc_westbridge_hospital", "Westbridge Hospital", LocationCategory.SERVICE, "Town hospital.", -1125f, 75f, 60f, isMajor = false),
        LocationInfo("loc_westbridge_police", "Westbridge Police", LocationCategory.SERVICE, "Town police station.", -1275f, 75f, 60f, isMajor = false),
        LocationInfo("loc_westbridge_school", "Westbridge School", LocationCategory.SERVICE, "Town school.", -1275f, 225f, 60f, isMajor = false),
        LocationInfo("loc_westbridge_armory", "Westbridge Armory", LocationCategory.SHOP, "Town armory.", -975f, 75f, 60f, isMajor = false),
        LocationInfo("loc_westbridge_market", "Westbridge Market", LocationCategory.SHOP, "Shopping street.", -1050f, 150f, 60f, isMajor = false),
        LocationInfo("loc_riverside_garage", "Riverside Garage", LocationCategory.GARAGE, "Repairs and workshop.", -975f, 225f, 60f, isMajor = false),
        LocationInfo("loc_westbridge_fuel", "Westbridge Fuel", LocationCategory.FUEL, "Petrol station.", -1125f, 320f, 50f, isMajor = false),
        LocationInfo("loc_downtown_fuel", "Downtown Fuel", LocationCategory.FUEL, "Petrol station.", -78f, -720f, 40f, isMajor = false),
        LocationInfo("loc_central_fuel", "Plaza Fuel", LocationCategory.FUEL, "Petrol station.", 108f, -338f, 30f, isMajor = false),
        LocationInfo("loc_southport_fuel", "Southport Fuel", LocationCategory.FUEL, "Petrol station.", 1125f, 930f, 50f, isMajor = false),
        LocationInfo("loc_greenfield", "Greenfield", LocationCategory.VILLAGE, "Farming village.", -690f, 1180f, 180f, isMajor = true),
        LocationInfo("loc_millbrook", "Millbrook Village", LocationCategory.VILLAGE, "Village beside Millbrook Lake.", -1170f, 690f, 170f, isMajor = true),
        LocationInfo("loc_oakwood", "Oakwood Village", LocationCategory.VILLAGE, "Cottages among the fields.", -840f, 950f, 160f, isMajor = true),
        LocationInfo("loc_redwood", "Redwood Hamlet", LocationCategory.VILLAGE, "Small southern hamlet.", -520f, 1370f, 120f, isMajor = false),
        LocationInfo("loc_millbrook_lake", "Millbrook Lake", LocationCategory.FOREST, "Round village lake.", -1340f, 640f, 120f, isMajor = false),
        LocationInfo("loc_greenfield_pond", "Greenfield Pond", LocationCategory.FOREST, "Irrigation pond.", -560f, 1150f, 70f, isMajor = false),
        LocationInfo("loc_pinewood", "Pinewood Forest", LocationCategory.FOREST, "Dense pine woodland.", -320f, 900f, 240f, isMajor = true),
        LocationInfo("loc_oakwood_forest", "Larkspur Woods", LocationCategory.FOREST, "Eastern woodland.", 480f, 520f, 170f, isMajor = false),
        LocationInfo("loc_heron_lake", "Heron Lake", LocationCategory.FOREST, "Countryside lake feeding the south creek.", 250f, 880f, 100f, isMajor = true),
        LocationInfo("loc_open_country", "Ryons Countryside", LocationCategory.VILLAGE, "Farmhouses at the rural crossroads.", -120f, 660f, 130f, isMajor = false),
        LocationInfo("loc_fernwood", "Fernwood Pool", LocationCategory.FOREST, "Forest pool.", -420f, 700f, 80f, isMajor = false),
        LocationInfo("loc_harbor_key", "Harbor Key Island", LocationCategory.VILLAGE, "Offshore island linked by bridge.", -1420f, 1570f, 160f, isMajor = true),
        LocationInfo("loc_lighthouse", "Harbor Key Lighthouse", LocationCategory.LANDMARK, "Coastal viewpoint.", -1515f, 1580f, 60f, isMajor = false),
        LocationInfo("loc_southport", "Southport", LocationCategory.CITY, "Second city on its own island.", 1200f, 1200f, 330f, isMajor = true),
        LocationInfo("loc_southport_police", "Southport Police", LocationCategory.SERVICE, "Police station.", 1275f, 1125f, 60f, isMajor = false),
        LocationInfo("loc_southport_hotel", "Southport Harbor Hotel", LocationCategory.LANDMARK, "Harbour hotel.", 1125f, 1275f, 60f, isMajor = false),
        LocationInfo("loc_southport_market", "Southport Market", LocationCategory.SHOP, "Covered market.", 1275f, 1275f, 60f, isMajor = false),
        LocationInfo("loc_southport_works", "East Industrial Zone", LocationCategory.INDUSTRIAL, "Warehouses and factories.", 1425f, 1330f, 130f, isMajor = true),
        LocationInfo("loc_southport_power", "Southport Power Station", LocationCategory.INDUSTRIAL, "Power plant.", 1275f, 975f, 70f, isMajor = false),
        LocationInfo("loc_southport_factory", "Southport Factory", LocationCategory.INDUSTRIAL, "Heavy industry.", 975f, 975f, 70f, isMajor = false),
        LocationInfo("loc_southport_docks", "Southport Docks", LocationCategory.INDUSTRIAL, "Freight docks.", 960f, 1520f, 110f, isMajor = false),
        LocationInfo("loc_south_bridge", "Southport North Bridge", LocationCategory.LANDMARK, "Road bridge onto Southport island.", 1350f, 700f, 100f, isMajor = false),
        LocationInfo("loc_west_channel_bridge", "Southport West Bridge", LocationCategory.LANDMARK, "Road bridge across the channel.", 770f, 1125f, 100f, isMajor = false),
        LocationInfo("loc_sandy_point", "Sandy Point Beach", LocationCategory.LANDMARK, "Southern beach.", 160f, 1590f, 130f, isMajor = false)
    )

    fun locationAt(x: Float, z: Float): LocationInfo {
        var best: LocationInfo? = null
        var bestScore = Float.MAX_VALUE
        for (loc in ALL) {
            val d = hypot(x - loc.x, z - loc.z)
            if (d <= loc.radius) {
                val score = d * 0.6f + loc.radius * 0.4f
                if (score < bestScore) {
                    bestScore = score
                    best = loc
                }
            }
        }
        return best ?: ALL.minByOrNull { hypot(x - it.x, z - it.z) } ?: ALL.first()
    }
}
