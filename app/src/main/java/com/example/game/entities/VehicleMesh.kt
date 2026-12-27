package com.example.game.entities

import com.example.game.engine.GlMesh
import com.example.game.engine.MeshBuilder

/**
 * Multi-part sculpted 3D vehicles facing +Z forward.
 * 12 distinct classes covering luxury sedans, boxy & full-size SUVs, open-top 4x4,
 * hyper/supercars, hot-hatch, pickup truck, police interceptor, ambulance, and taxi.
 * Includes visible interiors, steering/seats, chrome grilles, mirrors, wheel arches,
 * spare wheels, roof racks/rollbars, dual/quad exhausts, LED lighting & 16-segment alloys.
 */
object VehicleMesh {
    enum class VehicleType(
        val vehicleId: String,
        val displayName: String,
        val categoryLabel: String,
        val maxSpeed: Float,
        val accel: Float,
        val halfW: Float,
        val halfL: Float,
        val mass: Float,
        val grip: Float,
        val offroadGrip: Float,
        val suspensionStiff: Float,
        val price: Int,
        val seatX: Float = -0.44f,
        val seatY: Float = 0.72f,
        val seatZ: Float = 0.05f,
        val isEmergency: Boolean = false
    ) {
        LUXURY_SEDAN(
            "luxury_sedan", "Aurelia S8", "Luxury Sedan",
            34f, 15.5f, 0.96f, 2.38f, 1.85f, 1.02f, 0.62f, 1.15f, 0,
            -0.43f, 0.72f, 0.02f
        ),
        SPORT_SEDAN(
            "sport_sedan", "Stratos M4", "Sport Sedan",
            39f, 18.5f, 0.98f, 2.32f, 1.68f, 1.14f, 0.60f, 1.38f, 2400,
            -0.43f, 0.67f, 0.02f
        ),
        LUXURY_SUV(
            "luxury_suv", "Monarch G63", "Luxury SUV",
            33f, 15.0f, 1.05f, 2.42f, 2.55f, 0.96f, 0.92f, 0.95f, 4800,
            -0.46f, 0.98f, 0.10f
        ),
        FULL_SUV(
            "full_suv", "Fortier VX", "Full SUV",
            29f, 12.5f, 1.02f, 2.48f, 2.30f, 0.94f, 0.90f, 0.88f, 2900,
            -0.46f, 0.92f, 0.14f
        ),
        OFFROAD_4X4(
            "offroad_4x4", "Nomad 4x4", "Off-Roader",
            26f, 12.0f, 0.98f, 2.12f, 1.75f, 0.90f, 1.08f, 0.78f, 1800,
            -0.44f, 0.92f, -0.02f
        ),
        HYPERCAR(
            "hypercar", "Apex Hyper", "Hypercar",
            52f, 26.0f, 1.07f, 2.40f, 1.38f, 1.28f, 0.48f, 1.65f, 12000,
            -0.42f, 0.55f, 0.00f
        ),
        SUPERCAR(
            "supercar", "Veloce V10", "Supercar",
            46f, 22.5f, 1.04f, 2.35f, 1.45f, 1.22f, 0.52f, 1.55f, 8500,
            -0.42f, 0.57f, 0.02f
        ),
        HATCHBACK(
            "hatchback", "Kestrel GT", "Hot Hatch",
            31f, 14.5f, 0.92f, 2.04f, 1.32f, 1.06f, 0.68f, 1.18f, 1200,
            -0.41f, 0.70f, 0.04f
        ),
        PICKUP(
            "pickup", "Hauler 4x4", "Pickup Truck",
            28f, 11.8f, 1.04f, 2.62f, 2.45f, 0.92f, 0.98f, 0.85f, 2200,
            -0.46f, 0.92f, 0.34f
        ),
        POLICE(
            "police", "Interceptor", "Police Unit",
            40f, 19.0f, 0.98f, 2.34f, 1.88f, 1.15f, 0.72f, 1.30f, 3600,
            -0.44f, 0.72f, 0.04f, isEmergency = true
        ),
        AMBULANCE(
            "ambulance", "EMS Rescue", "Ambulance",
            26f, 11.0f, 1.12f, 2.74f, 2.95f, 0.88f, 0.70f, 0.82f, 4000,
            -0.48f, 0.98f, 1.05f, isEmergency = true
        ),
        TAXI(
            "taxi", "City Taxi", "Metro Cab",
            29f, 13.0f, 0.95f, 2.26f, 1.65f, 1.00f, 0.65f, 1.05f, 950,
            -0.42f, 0.72f, 0.04f
        );

        fun speedRating(): Float = (maxSpeed / 52f).coerceIn(0.25f, 1f)
        fun accelRating(): Float = (accel / 26f).coerceIn(0.25f, 1f)
        fun gripRating(): Float = (grip / 1.28f).coerceIn(0.3f, 1f)
        fun offroadRating(): Float = (offroadGrip / 1.08f).coerceIn(0.25f, 1f)

        companion object {
            fun byId(id: String): VehicleType = entries.firstOrNull { it.vehicleId == id } ?: LUXURY_SEDAN
        }
    }

    fun build(type: VehicleType, bodyColor: Int): GlMesh {
        val b = MeshBuilder(1400)
        val glass = 0xFF172638.toInt()
        val trim = 0xFF1B2027.toInt()
        val carbon = 0xFF14181E.toInt()
        val interior = 0xFF282320.toInt()
        val chrome = 0xFFDDE3EB.toInt()
        val tire = 0xFF14161A.toInt()
        val emsRed = 0xFFD92B2B.toInt()
        val headLight = 0xFFFFF8E2.toInt()
        val tailLight = 0xFFFF2E22.toInt()
        val amber = 0xFFFFB238.toInt()

        val rim = when (type) {
            VehicleType.HYPERCAR, VehicleType.SUPERCAR -> 0xFFD9B266.toInt()
            VehicleType.LUXURY_SUV, VehicleType.OFFROAD_4X4 -> 0xFF31363E.toInt()
            VehicleType.LUXURY_SEDAN, VehicleType.SPORT_SEDAN -> 0xFFD6DCE5.toInt()
            else -> 0xFFC5CCD6.toInt()
        }

        val w = type.halfW * 2f
        val l = type.halfL * 2f
        val isExotic = type == VehicleType.HYPERCAR || type == VehicleType.SUPERCAR
        val isSuv = type == VehicleType.LUXURY_SUV || type == VehicleType.FULL_SUV || type == VehicleType.OFFROAD_4X4

        val wheelR = when (type) {
            VehicleType.LUXURY_SUV, VehicleType.OFFROAD_4X4, VehicleType.PICKUP -> 0.45f
            VehicleType.FULL_SUV -> 0.43f
            VehicleType.AMBULANCE -> 0.41f
            VehicleType.HYPERCAR, VehicleType.SUPERCAR -> 0.36f
            else -> 0.35f
        }
        val chassisH = when (type) {
            VehicleType.HYPERCAR -> 0.40f
            VehicleType.SUPERCAR -> 0.43f
            VehicleType.SPORT_SEDAN -> 0.48f
            VehicleType.HATCHBACK -> 0.50f
            VehicleType.LUXURY_SUV -> 0.78f
            VehicleType.FULL_SUV -> 0.72f
            VehicleType.OFFROAD_4X4 -> 0.68f
            VehicleType.PICKUP -> 0.70f
            VehicleType.AMBULANCE -> 0.86f
            else -> 0.54f
        }
        val baseClear = when (type) {
            VehicleType.OFFROAD_4X4 -> wheelR * 0.96f
            VehicleType.LUXURY_SUV, VehicleType.FULL_SUV, VehicleType.PICKUP -> wheelR * 0.86f
            VehicleType.AMBULANCE -> wheelR * 0.84f
            else -> wheelR * 0.74f
        }
        val chassisY = baseClear + chassisH * 0.5f

        // Lower body & side skirts
        b.box(0f, chassisY, 0f, w, chassisH, l, bodyColor)
        b.box(0f, baseClear + 0.05f, 0f, w + 0.08f, 0.13f, l * 0.74f, carbon)

        // Front bumper, skid plate & multi-slat grille
        b.box(0f, baseClear + 0.11f, l * 0.5f + 0.04f, w + 0.04f, 0.22f, 0.18f, if (type == VehicleType.LUXURY_SUV) chrome else carbon)
        val grilleW = w * (if (isSuv || type == VehicleType.LUXURY_SEDAN) 0.58f else 0.64f)
        val grilleH = if (isSuv) 0.30f else 0.21f
        val grilleY = baseClear + (if (isSuv) 0.38f else 0.26f)
        b.box(0f, grilleY, l * 0.5f + 0.02f, grilleW, grilleH, 0.07f, 0xFF0E1116.toInt())
        if (type == VehicleType.LUXURY_SEDAN || type == VehicleType.LUXURY_SUV || type == VehicleType.FULL_SUV) {
            val slats = if (type == VehicleType.LUXURY_SUV) 5 else 3
            for (s in 0 until slats) {
                if (type == VehicleType.LUXURY_SUV) {
                    val gx = -grilleW * 0.4f + (grilleW * 0.8f / (slats - 1)) * s
                    b.box(gx, grilleY, l * 0.5f + 0.06f, 0.03f, grilleH * 0.82f, 0.03f, chrome)
                } else {
                    val gy = grilleY - grilleH * 0.3f + (grilleH * 0.6f / (slats - 1)) * s
                    b.box(0f, gy, l * 0.5f + 0.06f, grilleW * 0.92f, 0.028f, 0.03f, chrome)
                }
            }
        }
        // Aluminum off-road skid plate
        if (isSuv || type == VehicleType.PICKUP) {
            b.box(0f, baseClear + 0.03f, l * 0.48f, w * 0.55f, 0.09f, 0.24f, chrome)
            // Side running boards
            b.box(-w * 0.54f, baseClear + 0.04f, 0f, 0.14f, 0.06f, l * 0.50f, trim)
            b.box(w * 0.54f, baseClear + 0.04f, 0f, 0.14f, 0.06f, l * 0.50f, trim)
        }
        // Police push bar
        if (type == VehicleType.POLICE) {
            b.box(-0.34f, baseClear + 0.32f, l * 0.5f + 0.16f, 0.08f, 0.48f, 0.10f, carbon)
            b.box(0.34f, baseClear + 0.32f, l * 0.5f + 0.16f, 0.08f, 0.48f, 0.10f, carbon)
            b.box(0f, baseClear + 0.46f, l * 0.5f + 0.16f, 0.78f, 0.07f, 0.08f, carbon)
            b.box(0f, baseClear + 0.22f, l * 0.5f + 0.16f, 0.78f, 0.07f, 0.08f, carbon)
        }

        // Rear diffuser & exhausts
        b.box(0f, baseClear + 0.14f, -l * 0.5f - 0.04f, w + 0.04f, 0.24f, 0.18f, carbon)
        if (type != VehicleType.LUXURY_SUV && type != VehicleType.OFFROAD_4X4) {
            for (ex in listOf(-w * 0.28f, w * 0.28f)) {
                b.box(ex, baseClear + 0.12f, -l * 0.5f - 0.12f, 0.17f, 0.11f, 0.15f, chrome)
            }
        } else if (type == VehicleType.LUXURY_SUV) {
            // Signature side-exit dual chrome pipes
            for (sx in listOf(-1f, 1f)) {
                b.box(sx * (w * 0.52f), baseClear + 0.08f, -0.78f, 0.12f, 0.09f, 0.32f, chrome)
            }
        }

        // Sculpted hood + aero wings/vents
        b.box(0f, baseClear + chassisH + 0.02f, l * 0.22f, w * 0.88f, 0.06f, l * 0.38f, bodyColor)
        if (isExotic) {
            for (ex in listOf(-0.14f, 0.14f)) {
                b.box(ex, baseClear + 0.12f, -l * 0.5f - 0.14f, 0.13f, 0.10f, 0.16f, chrome)
            }
            b.box(-w * 0.51f, chassisY + 0.04f, -0.35f, 0.07f, 0.26f, 0.94f, carbon)
            b.box(w * 0.51f, chassisY + 0.04f, -0.35f, 0.07f, 0.26f, 0.94f, carbon)
            b.box(-0.62f, baseClear + chassisH + 0.28f, -l * 0.44f, 0.07f, 0.38f, 0.22f, carbon)
            b.box(0.62f, baseClear + chassisH + 0.28f, -l * 0.44f, 0.07f, 0.38f, 0.22f, carbon)
            b.box(0f, baseClear + chassisH + 0.47f, -l * 0.45f, w * 0.98f, 0.07f, 0.38f, if (type == VehicleType.HYPERCAR) bodyColor else carbon)
        } else if (type == VehicleType.SPORT_SEDAN) {
            b.box(0f, baseClear + chassisH + 0.05f, l * 0.22f, 0.66f, 0.07f, 1.05f, carbon)
            b.box(0f, baseClear + chassisH + 0.10f, -l * 0.46f, w * 0.88f, 0.08f, 0.24f, carbon)
        } else if (type == VehicleType.LUXURY_SUV) {
            // Iconic front fender turn indicator pods
            b.box(-w * 0.41f, baseClear + chassisH + 0.07f, l * 0.36f, 0.10f, 0.07f, 0.18f, amber, emissive = 0.8f)
            b.box(w * 0.41f, baseClear + chassisH + 0.07f, l * 0.36f, 0.10f, 0.07f, 0.18f, amber, emissive = 0.8f)
        }

        // Wheel arch flares
        val wheelZ = l * (if (type == VehicleType.OFFROAD_4X4) 0.34f else 0.31f)
        val wheelX = w * 0.50f
        val flareColor = if (type == VehicleType.OFFROAD_4X4 || type == VehicleType.LUXURY_SUV) carbon else bodyColor
        for (sz in listOf(-wheelZ, wheelZ)) {
            for (sx in listOf(-1f, 1f)) {
                b.box(sx * (w * 0.49f), wheelR + 0.20f, sz, 0.11f, 0.24f, wheelR * 2.15f, flareColor)
                b.box(sx * (w * 0.46f), wheelR + 0.06f, sz, 0.12f, 0.26f, wheelR * 1.92f, carbon)
            }
        }

        // Cabin greenhouse + pillars + visible interior
        val cabH = when (type) {
            VehicleType.HYPERCAR -> 0.43f
            VehicleType.SUPERCAR -> 0.46f
            VehicleType.SPORT_SEDAN -> 0.55f
            VehicleType.HATCHBACK -> 0.64f
            VehicleType.LUXURY_SUV -> 0.84f
            VehicleType.FULL_SUV -> 0.78f
            VehicleType.OFFROAD_4X4 -> 0.72f
            VehicleType.PICKUP -> 0.72f
            VehicleType.AMBULANCE -> 1.24f
            else -> 0.62f
        }
        val cabLen = when (type) {
            VehicleType.AMBULANCE -> l * 0.85f
            VehicleType.LUXURY_SUV, VehicleType.FULL_SUV -> l * 0.68f
            VehicleType.HATCHBACK -> l * 0.62f
            VehicleType.OFFROAD_4X4 -> l * 0.56f
            VehicleType.PICKUP -> l * 0.39f
            VehicleType.HYPERCAR, VehicleType.SUPERCAR -> l * 0.44f
            else -> l * 0.52f
        }
        val cabZ = when (type) {
            VehicleType.AMBULANCE -> -0.26f
            VehicleType.LUXURY_SUV, VehicleType.FULL_SUV -> -0.36f
            VehicleType.HATCHBACK -> -0.26f
            VehicleType.OFFROAD_4X4 -> -0.32f
            VehicleType.PICKUP -> 0.44f
            VehicleType.HYPERCAR -> -0.10f
            VehicleType.SUPERCAR -> -0.16f
            else -> -0.16f
        }
        val cabY = baseClear + chassisH + cabH * 0.5f - 0.03f
        val roofY = baseClear + chassisH + cabH - 0.05f
        val cw = w * (if (type == VehicleType.AMBULANCE) 0.96f else if (isSuv) 0.88f else 0.84f)

        // Roof & interior floor/dash/seats
        if (type == VehicleType.OFFROAD_4X4) {
            // Rugged open-top roll cage + removable rear soft-top frame
            b.box(0f, roofY, cabZ - cabLen * 0.05f, cw * 0.92f, 0.08f, cabLen * 0.58f, carbon)
            for (sx in listOf(-cw * 0.44f, cw * 0.44f)) {
                b.box(sx, cabY, cabZ + cabLen * 0.40f, 0.08f, cabH, 0.10f, bodyColor)
                b.box(sx, cabY, cabZ - cabLen * 0.04f, 0.08f, cabH, 0.08f, carbon)
                b.box(sx, cabY, cabZ - cabLen * 0.44f, 0.08f, cabH, 0.08f, carbon)
            }
            // Crossbar on roll cage
            b.box(0f, roofY - 0.04f, cabZ - cabLen * 0.44f, cw * 0.88f, 0.08f, 0.08f, carbon)
        } else {
            val roofColor = when (type) {
                VehicleType.POLICE -> 0xFFF2F4F8.toInt()
                VehicleType.AMBULANCE -> 0xFFF4F6FA.toInt()
                else -> bodyColor
            }
            b.box(0f, roofY, cabZ, cw, 0.10f, cabLen * 0.92f, roofColor)
            // Slim A/B/C pillars
            for (sx in listOf(-cw * 0.46f, cw * 0.46f)) {
                b.box(sx, cabY, cabZ + cabLen * 0.41f, 0.08f, cabH, 0.10f, trim)
                b.box(sx, cabY, cabZ - cabLen * 0.41f, 0.10f, cabH, 0.14f, trim)
                if (isSuv) b.box(sx, cabY, cabZ + 0.02f, 0.08f, cabH, 0.09f, trim)
            }
            // Roof rails on Full SUV
            if (type == VehicleType.FULL_SUV || type == VehicleType.LUXURY_SUV) {
                b.box(-cw * 0.39f, roofY + 0.08f, cabZ - 0.08f, 0.06f, 0.06f, cabLen * 0.72f, chrome)
                b.box(cw * 0.39f, roofY + 0.08f, cabZ - 0.08f, 0.06f, 0.06f, cabLen * 0.72f, chrome)
            }
            // Hatch rear spoiler
            if (type == VehicleType.HATCHBACK) {
                b.box(0f, roofY + 0.07f, cabZ - cabLen * 0.48f, cw * 0.94f, 0.07f, 0.28f, carbon)
            }
        }

        // Ambulance solid rescue box with iconic EMS red cross
        if (type == VehicleType.AMBULANCE) {
            val boxZ = -0.58f
            val boxL = l * 0.62f
            b.box(0f, cabY + 0.02f, boxZ, w * 0.98f, cabH + 0.04f, boxL, 0xFFF2F4F8.toInt())
            // Red stripe band + side cross emblems
            b.box(0f, chassisY + 0.04f, boxZ, w * 1.01f, 0.22f, boxL + 0.02f, emsRed)
            for (sx in listOf(-w * 0.50f, w * 0.50f)) {
                b.box(sx, cabY + 0.12f, boxZ, 0.04f, 0.54f, 0.16f, emsRed)
                b.box(sx, cabY + 0.12f, boxZ, 0.04f, 0.16f, 0.54f, emsRed)
            }
            // Front cab windshield
            b.box(0f, cabY - 0.02f, cabZ + cabLen * 0.34f, cw * 0.88f, cabH * 0.62f, 0.62f, glass)
            // Rear amber/red/blue beacon bar
            b.box(-0.56f, roofY + 0.14f, boxZ + boxL * 0.44f, 0.46f, 0.16f, 0.24f, emsRed, emissive = 1.0f)
            b.box(0.56f, roofY + 0.14f, boxZ + boxL * 0.44f, 0.46f, 0.16f, 0.24f, 0xFF2E7BFF.toInt(), emissive = 1.0f)
            b.box(0f, roofY + 0.14f, boxZ + boxL * 0.44f, 0.24f, 0.16f, 0.24f, amber, emissive = 0.85f)
            // Rear ambulance step bumper
            b.box(0f, baseClear + 0.04f, -l * 0.5f - 0.18f, w * 0.84f, 0.08f, 0.24f, chrome)
        } else {
            // Standard interior dashboard + seats
            b.box(0f, cabY - cabH * 0.25f, cabZ, cw * 0.90f, 0.18f, cabLen * 0.84f, interior)
            b.box(0f, cabY - 0.02f, cabZ + cabLen * 0.30f, cw * 0.82f, 0.24f, 0.34f, interior)
            b.box(-0.38f, cabY - 0.04f, cabZ - 0.12f, 0.44f, 0.42f, 0.18f, interior)
            b.box(0.38f, cabY - 0.04f, cabZ - 0.12f, 0.44f, 0.42f, 0.18f, interior)
            // Tinted glass greenhouse
            val glassH = if (type == VehicleType.OFFROAD_4X4) cabH * 0.62f else cabH * 0.72f
            if (type == VehicleType.OFFROAD_4X4) {
                b.box(0f, cabY, cabZ + cabLen * 0.38f, cw * 0.82f, glassH, 0.08f, glass)
            } else {
                b.box(0f, cabY, cabZ, cw * 0.84f, glassH, cabLen * 0.80f, glass)
                b.box(0f, cabY, cabZ, cw * 0.76f, glassH * 0.94f, cabLen * 0.93f, glass)
            }
        }

        // Rear-mounted spare wheel for Monarch G63 & Nomad 4x4
        if (type == VehicleType.LUXURY_SUV || type == VehicleType.OFFROAD_4X4) {
            val spR = wheelR * 0.88f
            b.box(0f, baseClear + chassisH * 0.86f, -l * 0.5f - 0.14f, spR * 1.9f, spR * 1.9f, 0.24f, tire)
            b.box(0f, baseClear + chassisH * 0.86f, -l * 0.5f - 0.24f, spR * 1.1f, spR * 1.1f, 0.08f, if (type == VehicleType.LUXURY_SUV) chrome else rim)
        }

        // Pickup open cargo bed + roll hoop
        if (type == VehicleType.PICKUP) {
            b.box(0f, baseClear + chassisH + 0.04f, -1.25f, w * 0.86f, 0.10f, 2.02f, carbon)
            b.box(-w * 0.44f, baseClear + chassisH + 0.26f, -1.25f, 0.14f, 0.42f, 2.08f, bodyColor)
            b.box(w * 0.44f, baseClear + chassisH + 0.26f, -1.25f, 0.14f, 0.42f, 2.08f, bodyColor)
            b.box(0f, baseClear + chassisH + 0.26f, -2.26f, w * 0.92f, 0.42f, 0.14f, bodyColor)
            b.box(-w * 0.40f, baseClear + chassisH + 0.62f, -0.32f, 0.08f, 0.62f, 0.08f, chrome)
            b.box(w * 0.40f, baseClear + chassisH + 0.62f, -0.32f, 0.08f, 0.62f, 0.08f, chrome)
            b.box(0f, baseClear + chassisH + 0.90f, -0.32f, w * 0.84f, 0.08f, 0.08f, chrome)
        }

        // Roof lightbars & taxi sign
        if (type == VehicleType.TAXI) {
            b.box(0f, roofY + 0.15f, cabZ + 0.15f, 0.66f, 0.22f, 0.28f, 0xFFFFD864.toInt(), emissive = 1.0f)
        } else if (type == VehicleType.POLICE) {
            b.box(-0.30f, roofY + 0.14f, cabZ + 0.08f, 0.48f, 0.16f, 0.24f, 0xFFFF2E2E.toInt(), emissive = 1.0f)
            b.box(0.30f, roofY + 0.14f, cabZ + 0.08f, 0.48f, 0.16f, 0.24f, 0xFF2E7BFF.toInt(), emissive = 1.0f)
            b.box(0f, roofY + 0.14f, cabZ + 0.08f, 0.12f, 0.16f, 0.24f, 0xFFEBEFF5.toInt())
            // Side police white contrast panels
            b.box(-w * 0.505f, chassisY, 0.08f, 0.03f, chassisH * 0.88f, 1.55f, 0xFFF2F4F8.toInt())
            b.box(w * 0.505f, chassisY, 0.08f, 0.03f, chassisH * 0.88f, 1.55f, 0xFFF2F4F8.toInt())
        }

        // Side mirrors
        b.box(-w * 0.54f, baseClear + chassisH + 0.10f, cabZ + cabLen * 0.35f, 0.18f, 0.10f, 0.14f, carbon)
        b.box(w * 0.54f, baseClear + chassisH + 0.10f, cabZ + cabLen * 0.35f, 0.18f, 0.10f, 0.14f, carbon)

        // Headlights & taillights
        val hlZ = l * 0.5f + 0.05f
        val tlZ = -l * 0.5f - 0.05f
        val hlY = baseClear + (if (isSuv) 0.42f else 0.32f)
        val tlY = baseClear + (if (isSuv) 0.44f else 0.35f)
        for (sx in listOf(-w * 0.34f, w * 0.34f)) {
            if (type == VehicleType.OFFROAD_4X4 || type == VehicleType.LUXURY_SUV) {
                // Iconic round-ish rugged headlights
                b.box(sx, hlY, hlZ, 0.28f, 0.24f, 0.09f, headLight, emissive = 1.0f)
            } else {
                b.box(sx, hlY, hlZ, 0.44f, 0.12f, 0.08f, headLight, emissive = 1.0f)
            }
            b.box(sx, tlY, tlZ, 0.46f, 0.13f, 0.08f, tailLight, emissive = 1.0f)
        }
        if (isExotic || type == VehicleType.LUXURY_SEDAN || type == VehicleType.FULL_SUV) {
            b.box(0f, tlY, tlZ, w * 0.72f, 0.05f, 0.06f, tailLight, emissive = 1.0f)
        }

        // 4 Detailed 16-segment Alloy Wheels
        val tireW = when {
            isExotic -> 0.34f
            isSuv || type == VehicleType.PICKUP -> 0.31f
            else -> 0.26f
        }
        b.wheelX(-wheelX, wheelR, wheelZ, wheelR, tireW, 16, tire, rim)
        b.wheelX(wheelX, wheelR, wheelZ, wheelR, tireW, 16, tire, rim)
        b.wheelX(-wheelX, wheelR, -wheelZ, wheelR, tireW, 16, tire, rim)
        b.wheelX(wheelX, wheelR, -wheelZ, wheelR, tireW, 16, tire, rim)

        return b.build()
    }
}
