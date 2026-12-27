package com.example.game.entities

import com.example.game.WeaponType
import com.example.game.engine.GlMesh
import com.example.game.engine.MeshBuilder

/**
 * Detailed sculpted 3D weapon meshes oriented forward along +Z (origin at grip).
 * Mounted to player's right hand during on-foot combat & aiming.
 */
object WeaponMesh {
    fun build(type: WeaponType): GlMesh? {
        if (type == WeaponType.UNARMED) return null
        val b = MeshBuilder(192)
        val gunMetal = 0xFF282D36.toInt()
        val steel = 0xFF5A6270.toInt()
        val darkGrip = 0xFF181B20.toInt()
        val wood = 0xFF6B462D.toInt()
        val accent = 0xFFD9B266.toInt()
        val optic = 0xFF141C24.toInt()

        when (type) {
            WeaponType.PISTOL -> {
                b.box(0f, -0.04f, -0.02f, 0.036f, 0.13f, 0.048f, darkGrip) // Grip
                b.box(0f, 0.045f, 0.06f, 0.040f, 0.052f, 0.21f, gunMetal)  // Slide
                b.box(0f, 0.05f, 0.18f, 0.026f, 0.026f, 0.05f, steel)      // Barrel tip
                b.box(0f, 0.01f, 0.06f, 0.032f, 0.028f, 0.17f, darkGrip)   // Frame rail
            }
            WeaponType.SMG -> {
                b.box(0f, -0.05f, -0.02f, 0.040f, 0.14f, 0.052f, darkGrip) // Grip
                b.box(0f, 0.05f, 0.10f, 0.056f, 0.082f, 0.34f, gunMetal)   // Receiver
                b.box(0f, -0.07f, 0.16f, 0.032f, 0.16f, 0.045f, darkGrip)  // Extended mag
                b.box(0f, 0.05f, 0.31f, 0.030f, 0.030f, 0.12f, steel)      // Barrel / comp
                b.box(0f, 0.05f, -0.14f, 0.032f, 0.045f, 0.16f, steel)     // Wire stock
                b.box(0f, 0.105f, 0.08f, 0.038f, 0.032f, 0.07f, optic)     // Red-dot sight
            }
            WeaponType.SHOTGUN -> {
                b.box(0f, -0.04f, -0.04f, 0.044f, 0.12f, 0.06f, wood)      // Grip
                b.box(0f, 0.04f, 0.14f, 0.058f, 0.078f, 0.36f, gunMetal)   // Receiver
                b.box(0f, 0.05f, 0.48f, 0.038f, 0.038f, 0.40f, steel)      // Heavy barrel
                b.box(0f, 0.00f, 0.38f, 0.048f, 0.048f, 0.22f, wood)       // Pump forend
                b.box(0f, 0.01f, -0.22f, 0.046f, 0.11f, 0.32f, wood)       // Buttstock
            }
            WeaponType.RIFLE -> {
                b.box(0f, -0.05f, -0.02f, 0.040f, 0.14f, 0.052f, darkGrip) // Grip
                b.box(0f, 0.05f, 0.14f, 0.056f, 0.085f, 0.42f, gunMetal)   // Upper/lower receiver
                b.box(0f, -0.06f, 0.15f, 0.034f, 0.17f, 0.068f, accent)    // Gold tactical mag
                b.box(0f, 0.05f, 0.50f, 0.030f, 0.030f, 0.34f, steel)      // Barrel
                b.box(0f, 0.04f, 0.36f, 0.052f, 0.062f, 0.22f, darkGrip)   // Handguard rail
                b.box(0f, 0.03f, -0.20f, 0.042f, 0.10f, 0.28f, darkGrip)   // Tactical stock
                b.box(0f, 0.11f, 0.12f, 0.042f, 0.042f, 0.12f, optic)      // Holo optic
            }
            WeaponType.SNIPER -> {
                b.box(0f, -0.05f, -0.02f, 0.042f, 0.14f, 0.055f, darkGrip) // Grip
                b.box(0f, 0.05f, 0.18f, 0.062f, 0.088f, 0.48f, gunMetal)   // Heavy chassis
                b.box(0f, 0.05f, 0.72f, 0.032f, 0.032f, 0.64f, steel)      // Long precision barrel
                b.box(0f, 0.05f, 1.06f, 0.054f, 0.054f, 0.09f, accent)     // Muzzle brake
                b.box(0f, 0.02f, -0.24f, 0.048f, 0.11f, 0.36f, darkGrip)   // Precision stock
                b.cylinder(0f, 0.135f, 0.04f, 0.028f, 0.036f, 0.26f, 8, optic) // Scope
                b.box(0f, 0.135f, 0.17f, 0.06f, 0.06f, 0.24f, optic)       // Scope body
            }
            else -> return null
        }
        return b.build()
    }
}
