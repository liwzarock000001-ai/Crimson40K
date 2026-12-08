package com.example.ui.battle

import com.example.model.ChaosLordWeaponChoice
import com.example.model.UnitArchetype

/**
 * High-detail procedural 3D miniature sculptor for Warhammer 40K units.
 * Coordinate convention: +X = Forward, +Y = Up, +Z = Right, -Z = Left.
 * Uploaded once per archetype to static GPU VBOs for locked 60 FPS rendering.
 */
object UnitMeshSculptor3D {

    private const val E = MeshCatalog3D.EMISSIVE_ALPHA

    // Primaris Ultramarine Reference Palette (Macragge Blue, Imperial Gold, Black Iron, Crimson Wax, Parchment)
    private const val BLUE_R = 0.11f; private const val BLUE_G = 0.28f; private const val BLUE_B = 0.67f
    private const val BLUE_HI_R = 0.15f; private const val BLUE_HI_G = 0.36f; private const val BLUE_HI_B = 0.78f
    private const val BLUE_DK_R = 0.07f; private const val BLUE_DK_G = 0.18f; private const val BLUE_DK_B = 0.45f

    private const val GOLD_R = 0.85f; private const val GOLD_G = 0.65f; private const val GOLD_B = 0.25f
    private const val GOLD_DK_R = 0.64f; private const val GOLD_DK_G = 0.46f; private const val GOLD_DK_B = 0.16f

    private const val IRON_R = 0.09f; private const val IRON_G = 0.10f; private const val IRON_B = 0.13f
    private const val STEEL_R = 0.52f; private const val STEEL_G = 0.56f; private const val STEEL_B = 0.62f

    private const val WHITE_R = 0.92f; private const val WHITE_G = 0.93f; private const val WHITE_B = 0.96f
    private const val WAX_R = 0.72f; private const val WAX_G = 0.09f; private const val WAX_B = 0.11f
    private const val PARCH_R = 0.84f; private const val PARCH_G = 0.75f; private const val PARCH_B = 0.56f
    private const val CAPE_R = 0.56f; private const val CAPE_G = 0.09f; private const val CAPE_B = 0.12f

    fun build(archetype: UnitArchetype, variant: String = ""): MeshGeometry {
        val m = MeshAccumulator()
        when (archetype) {
            UnitArchetype.DREADNOUGHT,
            UnitArchetype.BRUTALIS_DREADNOUGHT -> buildUltramarineDreadnought(m)
            UnitArchetype.TERMINATOR -> buildAssaultTerminator(m, useLightningClaws = variant == "CLAWS")
            UnitArchetype.DEVASTATOR_CENTURION -> buildDevastatorCenturion(m)
            UnitArchetype.CHAOS_TERMINATOR -> buildChaosTerminator(m)
            UnitArchetype.INCURSOR -> buildUltramarineIncursor(m)
            UnitArchetype.BLADEGUARD,
            UnitArchetype.INNER_CIRCLE_COMPANION -> buildBladeguardVeteran(m)
            UnitArchetype.INTERCESSOR,
            UnitArchetype.HELLBLASTER,
            UnitArchetype.ASSAULT_MARINE,
            UnitArchetype.ASSAULT_INTERCESSOR,
            UnitArchetype.CAPTAIN,
            UnitArchetype.CAPTAIN_TITUS,
            UnitArchetype.TITUS_BLACKSHIELD,
            UnitArchetype.MALUM_CAEDO -> buildPrimarisUltramarine(m, archetype)
            UnitArchetype.DEATHWATCH_BLACKSHIELD -> buildDeathwatchBlackshield(m)
            UnitArchetype.DEATH_COMPANY_ASSAULT_INTERCESSOR -> buildDeathCompanyAssaultIntercessor(m)
            UnitArchetype.LEGIONARY -> buildBlackLegionLegionary(m, useChainsword = variant == "CHAINSWORD")
            UnitArchetype.CHAOS_LORD -> buildChaosLord(m, variant)
            UnitArchetype.CHAOS_SPAWN -> buildChaosSpawn(m)
            UnitArchetype.POSSESSED,
            UnitArchetype.POSSESSED_CHAMPION -> buildPossessedDaemonkin(m, isChampion = archetype == UnitArchetype.POSSESSED_CHAMPION)
            UnitArchetype.TRAITOR_GUARDSMAN -> buildTraitorGuardsman(m, isSergeant = variant == "SERGEANT")
            UnitArchetype.PLAGUEBEARER -> buildPlaguebearer(m)
            UnitArchetype.CHAOS_BIKER -> buildChaosBiker(m)

            UnitArchetype.TERMAGANT -> buildTermagant(m)
            UnitArchetype.HORMAGAUNT -> buildHormagaunt(m)
            UnitArchetype.WARRIOR -> buildTyranidWarrior(m)
            UnitArchetype.VON_RYANS_LEAPER -> buildVonRyansLeaper(m)
            UnitArchetype.GENESTEALER -> buildGenestealer(m)
            UnitArchetype.CARNIFEX,
            UnitArchetype.PSYCHOPHAGE -> buildCarnifex(m)
            UnitArchetype.HIVE_TYRANT -> buildHiveTyrant(m)
            UnitArchetype.BIOVORE -> buildBiovore(m)
            UnitArchetype.SPORE_MINE -> buildSporeMine(m)
            UnitArchetype.INVADER_ATV -> buildInvaderAtv(m)
        }
        return m.build(measureBaseFootprint = true)
    }

    private fun buildBlackLegionLegionary(m: MeshAccumulator, useChainsword: Boolean = false) {
        val s = 1.0f
        // Abaddon Black armor with subtle slate specular highlight, Retributor Gold trim, Balthasar Brass, Rakarth Flesh bone horns
        val blBlackR = 0.08f; val blBlackG = 0.09f; val blBlackB = 0.11f
        val blBlackHiR = 0.14f; val blBlackHiG = 0.15f; val blBlackHiB = 0.18f
        val blGoldR = 0.86f; val blGoldG = 0.66f; val blGoldB = 0.25f
        val blBrassR = 0.74f; val blBrassG = 0.54f; val blBrassB = 0.24f
        val boneR = 0.84f; val boneG = 0.78f; val boneB = 0.60f
        val leatherR = 0.40f; val leatherG = 0.25f; val leatherB = 0.15f

        // 1. Tabletop Miniature Base (Steel Legion Drab rim, gravel top, pale grass tufts)
        m.addCylinder(0f, 0.002f, 0f, 0.180f, 0.172f, 0.026f, 16, 0.47f, 0.39f, 0.27f)
        m.addCylinder(0f, 0.026f, 0f, 0.172f, 0.168f, 0.006f, 16, 0.33f, 0.28f, 0.20f)
        // Dry Grass Tufts around feet
        m.addOrientedEllipsoid(-0.04f * s, 0.034f, 0.095f * s, 0.042f, 0.013f, 0.032f, latSegs = 3, lonSegs = 6, r = 0.52f, g = 0.56f, b = 0.26f)
        m.addOrientedEllipsoid(0.085f * s, 0.034f, -0.055f * s, 0.040f, 0.013f, 0.030f, latSegs = 3, lonSegs = 6, r = 0.54f, g = 0.58f, b = 0.28f)
        m.addOrientedEllipsoid(0.095f * s, 0.034f, 0.035f * s, 0.032f, 0.011f, 0.028f, latSegs = 3, lonSegs = 6, r = 0.48f, g = 0.52f, b = 0.24f)
        val by = 0.032f

        // 2. Planted Chaos Power Armor Legs (Right leg = +Z / Left leg = -Z)
        for (side in floatArrayOf(-1f, 1f)) {
            val isLeft = side < 0f
            val footX = if (isLeft) 0.020f * s else 0.032f * s
            val footZ = side * 0.096f * s
            val yawDeg = if (isLeft) -16f else 18f

            // Heavy Sabaton Boots with gold ankle/toe trim
            m.addOrientedBox(footX + 0.018f * s, by + 0.015f * s, footZ, 0.122f * s, 0.030f * s, 0.076f * s, rotYDeg = yawDeg, r = blBlackR, g = blBlackG, b = blBlackB)
            m.addOrientedBox(footX + 0.046f * s, by + 0.022f * s, footZ, 0.048f * s, 0.018f * s, 0.068f * s, rotYDeg = yawDeg, r = blGoldR, g = blGoldG, b = blGoldB)

            // Flared Lower Greaves
            val kneeX = footX + 0.008f * s
            val kneeY = by + 0.195f * s
            val kneeZ = side * 0.090f * s
            m.addOrientedCylinder(footX, by + 0.038f * s, footZ, kneeX, kneeY, kneeZ, 0.056f * s, 0.048f * s, 10, r = blBlackR, g = blBlackG, b = blBlackB)
            // Gold Chaos Trim framing the greave & knee
            m.addArcTube(kneeX + 0.012f * s, kneeY - 0.008f * s, kneeZ, 0.046f * s, 0.044f * s, 0.010f * s, rotYDeg = yawDeg, startDeg = -70f, endDeg = 70f, arcSegs = 8, tubeSegs = 4, r = blGoldR, g = blGoldG, b = blGoldB)
            m.addOrientedBox(footX + 0.044f * s, by + 0.055f * s, footZ, 0.014f * s, 0.024f * s, 0.056f * s, rotYDeg = yawDeg, r = blGoldR, g = blGoldG, b = blGoldB)

            if (isLeft) {
                // Left Leg (-Z, viewer's right in front view): Sculpted Gold Chaos Arrow Pointing Up Shin
                m.addOrientedBox(footX + 0.046f * s, by + 0.115f * s, footZ, 0.014f * s, 0.082f * s, 0.014f * s, rotYDeg = yawDeg, r = blGoldR, g = blGoldG, b = blGoldB)
                m.addOrientedBox(footX + 0.046f * s, by + 0.145f * s, footZ - 0.012f * s, 0.014f * s, 0.034f * s, 0.012f * s, rotXDeg = 35f, rotYDeg = yawDeg, r = blGoldR, g = blGoldG, b = blGoldB)
                m.addOrientedBox(footX + 0.046f * s, by + 0.145f * s, footZ + 0.012f * s, 0.014f * s, 0.034f * s, 0.012f * s, rotXDeg = -35f, rotYDeg = yawDeg, r = blGoldR, g = blGoldG, b = blGoldB)
                m.addOrientedEllipsoid(kneeX + 0.042f * s, kneeY, kneeZ, 0.024f * s, 0.032f * s, 0.032f * s, rotYDeg = yawDeg, latSegs = 4, lonSegs = 8, r = blBlackHiR, g = blBlackHiG, b = blBlackHiB)
            } else {
                // Right Leg (+Z, viewer's left in front view): Ornate Gold Horned Daemon Skull Knee Guard
                m.addOrientedEllipsoid(kneeX + 0.044f * s, kneeY, kneeZ, 0.026f * s, 0.030f * s, 0.030f * s, rotYDeg = yawDeg, latSegs = 4, lonSegs = 8, r = blGoldR, g = blGoldG, b = blGoldB)
                m.addOrientedCylinder(kneeX + 0.046f * s, kneeY + 0.012f * s, kneeZ - 0.016f * s, kneeX + 0.056f * s, kneeY + 0.040f * s, kneeZ - 0.026f * s, 0.007f * s, 0.002f * s, 6, r = boneR, g = boneG, b = boneB)
                m.addOrientedCylinder(kneeX + 0.046f * s, kneeY + 0.012f * s, kneeZ + 0.016f * s, kneeX + 0.056f * s, kneeY + 0.040f * s, kneeZ + 0.026f * s, 0.007f * s, 0.002f * s, 6, r = boneR, g = boneG, b = boneB)
            }

            // Thighs with gold outer trim
            val hipY = by + 0.315f * s
            val hipZ = side * 0.068f * s
            m.addOrientedCylinder(kneeX, kneeY, kneeZ, 0f, hipY, hipZ, 0.046f * s, 0.054f * s, 10, r = blBlackR, g = blBlackG, b = blBlackB)
            m.addOrientedBox(0.024f * s, by + 0.255f * s, side * 0.080f * s, 0.014f * s, 0.056f * s, 0.024f * s, r = blGoldR, g = blGoldG, b = blGoldB)
        }
        // Right Thigh (+Z, viewer's left): Brown Leather Holster & Pouch
        m.addOrientedBox(-0.005f * s, by + 0.255f * s, 0.120f * s, 0.052f * s, 0.090f * s, 0.028f * s, rotZDeg = 8f, r = leatherR, g = leatherG, b = leatherB)
        m.addOrientedBox(-0.005f * s, by + 0.285f * s, 0.125f * s, 0.056f * s, 0.024f * s, 0.026f * s, rotZDeg = 8f, r = blGoldR, g = blGoldG, b = blGoldB)

        // 3. Front Segmented Black/Gold Chaos Tabard & Flanking Chainmail Curtains (Hanging down center +X!)
        // Steel chainmail curtains flanking left/right
        m.addOrientedBox(0.066f * s, by + 0.200f * s, -0.036f * s, 0.014f * s, 0.165f * s, 0.030f * s, rotZDeg = 6f, r = STEEL_R * 0.72f, g = STEEL_G * 0.72f, b = STEEL_B * 0.72f)
        m.addOrientedBox(0.066f * s, by + 0.200f * s, 0.036f * s, 0.014f * s, 0.165f * s, 0.030f * s, rotZDeg = 6f, r = STEEL_R * 0.72f, g = STEEL_G * 0.72f, b = STEEL_B * 0.72f)
        // Center black armor-plate tabard strap with gold jagged Chaos chevron borders
        m.addOrientedBox(0.078f * s, by + 0.215f * s, 0f, 0.018f * s, 0.175f * s, 0.048f * s, rotZDeg = 8f, r = blBlackR, g = blBlackG, b = blBlackB)
        for (i in 0..3) {
            val ty = by + 0.275f * s - i * 0.038f * s
            val tx = 0.088f * s - i * 0.004f * s
            m.addOrientedBox(tx, ty, 0f, 0.012f * s, 0.016f * s, 0.052f * s, rotZDeg = 8f, r = blGoldR, g = blGoldG, b = blGoldB)
            m.addOrientedBox(tx + 0.004f * s, ty - 0.014f * s, 0f, 0.012f * s, 0.014f * s, 0.022f * s, rotXDeg = 45f, r = blGoldR, g = blGoldG, b = blGoldB)
        }
        // Waist Belt & Ornate Gold Chaos Belt Buckle
        m.addCylinder(0f, by + 0.305f * s, 0f, 0.098f * s, 0.094f * s, 0.048f * s, 12, blBlackR, blBlackG, blBlackB)
        m.addOrientedEllipsoid(0.096f * s, by + 0.330f * s, 0f, 0.020f * s, 0.024f * s, 0.028f * s, latSegs = 4, lonSegs = 8, r = blGoldR, g = blGoldG, b = blGoldB)

        // 4. Torso Cuirass with Ornate Gold Chaos Trim & Spiked Gorget Collar
        m.addOrientedEllipsoid(0.010f * s, by + 0.455f * s, 0f, 0.106f * s, 0.110f * s, 0.132f * s, latSegs = 6, lonSegs = 10, r = blBlackR, g = blBlackG, b = blBlackB)
        // Gold Pectoral Trim & Collar Rim
        m.addArcTube(0.012f * s, by + 0.535f * s, 0f, 0.082f * s, 0.090f * s, 0.020f * s, startDeg = -85f, endDeg = 85f, arcSegs = 10, tubeSegs = 5, r = blGoldR, g = blGoldG, b = blGoldB)
        m.addArcTube(-0.018f * s, by + 0.556f * s, 0f, 0.084f * s, 0.094f * s, 0.018f * s, startDeg = 85f, endDeg = 275f, arcSegs = 8, tubeSegs = 5, r = blGoldR, g = blGoldG, b = blGoldB)
        // Gold Ribbed Abdomen / Chest Trim
        m.addOrientedBox(0.102f * s, by + 0.470f * s, 0f, 0.016f * s, 0.085f * s, 0.085f * s, rotXDeg = 45f, r = blGoldR, g = blGoldG, b = blGoldB)

        // 5. Chaos Power Backpack with Wide Splayed Stabilizer Arms & Brass Multi-Hole Vent Spheres
        m.addOrientedBox(-0.108f * s, by + 0.485f * s, 0f, 0.096f * s, 0.165f * s, 0.142f * s, r = blBlackR, g = blBlackG, b = blBlackB)
        // Central raised power core dome + brass grille
        m.addOrientedEllipsoid(-0.145f * s, by + 0.520f * s, 0f, 0.048f * s, 0.048f * s, 0.048f * s, latSegs = 4, lonSegs = 8, r = blBlackHiR, g = blBlackHiG, b = blBlackHiB)
        m.addOrientedCylinder(-0.115f * s, by + 0.565f * s, 0f, -0.125f * s, by + 0.640f * s, 0f, 0.026f * s, 0.022f * s, 8, r = blBrassR, g = blBrassG, b = blBrassB)
        // Small center chaos spikes on backpack top
        m.addOrientedCylinder(-0.112f * s, by + 0.625f * s, -0.018f * s, -0.118f * s, by + 0.675f * s, -0.026f * s, 0.008f * s, 0.002f * s, 6, r = blGoldR, g = blGoldG, b = blGoldB)
        m.addOrientedCylinder(-0.112f * s, by + 0.625f * s, 0.018f * s, -0.118f * s, by + 0.675f * s, 0.026f * s, 0.008f * s, 0.002f * s, 6, r = blGoldR, g = blGoldG, b = blGoldB)
        // Wide Splayed Exhaust Arms (-Z and +Z) ending in Brass Spherical Vent Balls (just like photo!)
        for (side in floatArrayOf(-1f, 1f)) {
            val armStartZ = side * 0.060f * s
            val armMidZ = side * 0.155f * s
            val armEndZ = side * 0.228f * s
            val armY0 = by + 0.545f * s
            val armY1 = by + 0.618f * s
            val armX0 = -0.122f * s
            val armX1 = -0.135f * s
            m.addOrientedCylinder(armX0, armY0, armStartZ, armX1, armY1 - 0.015f * s, armMidZ, 0.028f * s, 0.024f * s, 8, r = blBlackR, g = blBlackG, b = blBlackB)
            m.addOrientedCylinder(armX1, armY1 - 0.015f * s, armMidZ, armX1 + 0.010f * s, armY1, armEndZ, 0.024f * s, 0.026f * s, 8, r = blBlackHiR, g = blBlackHiG, b = blBlackHiB)
            // Gold band & sharp Chaos fin on exhaust arm
            m.addOrientedCylinder(armX1, armY1, armMidZ, armX1, armY1 + 0.050f * s, armMidZ - side * 0.012f * s, 0.010f * s, 0.002f * s, 6, r = blGoldR, g = blGoldG, b = blGoldB)
            // Antique Brass Spherical Multi-Hole Exhaust Vent at tip
            val vx = armX1 + 0.014f * s
            val vy = armY1
            val vz = armEndZ
            m.addOrientedEllipsoid(vx, vy, vz, 0.038f * s, 0.038f * s, 0.038f * s, latSegs = 5, lonSegs = 10, r = blBrassR, g = blBrassG, b = blBrassB)
            // Dark recessed thruster vent ports on the brass ball (matching the dotted nozzle look in photo!)
            m.addOrientedEllipsoid(vx + 0.026f * s, vy + 0.012f * s, vz + side * 0.012f * s, 0.010f * s, 0.010f * s, 0.010f * s, latSegs = 3, lonSegs = 6, r = 0.04f, g = 0.04f, b = 0.05f)
            m.addOrientedEllipsoid(vx + 0.026f * s, vy - 0.012f * s, vz + side * 0.012f * s, 0.010f * s, 0.010f * s, 0.010f * s, latSegs = 3, lonSegs = 6, r = 0.04f, g = 0.04f, b = 0.05f)
            m.addOrientedEllipsoid(vx, vy, vz + side * 0.032f * s, 0.012f * s, 0.012f * s, 0.010f * s, latSegs = 3, lonSegs = 6, r = 0.04f, g = 0.04f, b = 0.05f)
        }

        // 6. Iconic Black Legion Horned Chaos Helmet (Matches photo silhouette!)
        val helmY = by + 0.608f * s
        val helmX = 0.014f * s
        // Main Coal-Black Cranium
        m.addOrientedEllipsoid(helmX, helmY, 0f, 0.076f * s, 0.078f * s, 0.068f * s, latSegs = 6, lonSegs = 10, r = blBlackR, g = blBlackG, b = blBlackB)
        // Gold Chaos Brow & Cheek Trim Ridge
        m.addOrientedBox(helmX + 0.056f * s, helmY + 0.026f * s, 0f, 0.024f * s, 0.014f * s, 0.072f * s, r = blGoldR, g = blGoldG, b = blGoldB)
        m.addOrientedBox(helmX + 0.058f * s, helmY + 0.024f * s, 0f, 0.026f * s, 0.028f * s, 0.014f * s, r = blGoldR, g = blGoldG, b = blGoldB)
        // Steel Snarling Vox-Grill Mouthpiece (distinctive vertical metal bars on front of mask in photo!)
        m.addOrientedBox(helmX + 0.064f * s, helmY - 0.026f * s, 0f, 0.036f * s, 0.038f * s, 0.048f * s, rotZDeg = -14f, r = blBlackHiR, g = blBlackHiG, b = blBlackHiB)
        for (gz in floatArrayOf(-0.016f, -0.008f, 0f, 0.008f, 0.016f)) {
            m.addOrientedBox(helmX + 0.082f * s, helmY - 0.026f * s, gz * s, 0.008f * s, 0.028f * s, 0.005f * s, rotZDeg = -14f, r = STEEL_R, g = STEEL_G, b = STEEL_B)
        }
        // Gold Trim border around bottom jaw
        m.addOrientedBox(helmX + 0.054f * s, helmY - 0.044f * s, 0f, 0.042f * s, 0.012f * s, 0.056f * s, rotZDeg = -12f, r = blGoldR, g = blGoldG, b = blGoldB)
        // Menacing Glowing Red Eye Lenses
        m.addOrientedBox(helmX + 0.068f * s, helmY + 0.008f * s, -0.021f * s, 0.018f * s, 0.012f * s, 0.022f * s, rotXDeg = -14f, rotYDeg = 18f, r = 0.98f, g = 0.14f, b = 0.12f, a = E)
        m.addOrientedBox(helmX + 0.068f * s, helmY + 0.008f * s, 0.021f * s, 0.018f * s, 0.012f * s, 0.022f * s, rotXDeg = 14f, rotYDeg = -18f, r = 0.98f, g = 0.14f, b = 0.12f, a = E)

        // Two Large Curved Ribbed Horns + Center Forehead Crest Horn (exact silhouette from photo!)
        for (side in floatArrayOf(-1f, 1f)) {
            val hbZ = side * 0.052f * s
            val hmZ = side * 0.106f * s
            val htZ = side * 0.088f * s
            // Gold horn collar socket at temple
            m.addOrientedCylinder(helmX + 0.008f * s, helmY + 0.028f * s, hbZ * 0.85f, helmX + 0.018f * s, helmY + 0.048f * s, hbZ * 1.10f, 0.022f * s, 0.020f * s, 8, r = blGoldR, g = blGoldG, b = blGoldB)
            // Lower horn curve sweeping out & up
            m.addOrientedCylinder(helmX + 0.018f * s, helmY + 0.048f * s, hbZ * 1.05f, helmX + 0.036f * s, helmY + 0.112f * s, hmZ, 0.019f * s, 0.014f * s, 8, r = boneR, g = boneG, b = boneB)
            // Upper horn tip curving sharply inward & up
            m.addOrientedCylinder(helmX + 0.036f * s, helmY + 0.112f * s, hmZ, helmX + 0.052f * s, helmY + 0.188f * s, htZ, 0.014f * s, 0.002f * s, 8, r = boneR * 0.92f, g = boneG * 0.90f, b = boneB * 0.85f)
        }
        // Center Forehead Gold-Trimmed Horn Crest curving up-forward
        m.addOrientedCylinder(helmX + 0.058f * s, helmY + 0.042f * s, 0f, helmX + 0.078f * s, helmY + 0.105f * s, 0f, 0.014f * s, 0.008f * s, 6, r = blGoldR, g = blGoldG, b = blGoldB)
        m.addOrientedCylinder(helmX + 0.078f * s, helmY + 0.105f * s, 0f, helmX + 0.068f * s, helmY + 0.165f * s, 0f, 0.008f * s, 0.002f * s, 6, r = boneR, g = boneG, b = boneB)

        // 7. Baroque Gold-Trimmed Black Pauldrons (with Gold 8-Pointed Chaos Star on Left Pauldron -Z!)
        for (side in floatArrayOf(-1f, 1f)) {
            val pz = side * 0.156f * s
            val py = by + 0.502f * s
            // Coal-black dome shell
            m.addOrientedEllipsoid(0f, py, pz, 0.102f * s, 0.094f * s, 0.090f * s, rotXDeg = side * 14f, phiEndDeg = 108f, latSegs = 5, lonSegs = 12, r = blBlackR, g = blBlackG, b = blBlackB)
            // Heavy Gold Chaos Rim framing the pauldron
            m.addArcTube(0f, py - 0.022f * s, pz, 0.098f * s, 0.088f * s, 0.016f * s, rotXDeg = side * 14f, startDeg = 0f, endDeg = 360f, arcSegs = 12, tubeSegs = 4, r = blGoldR, g = blGoldG, b = blGoldB)
            // Pointed Chaos Trim Spokes at corners of rim
            m.addOrientedBox(0f, py + 0.058f * s, pz + side * 0.056f * s, 0.024f * s, 0.024f * s, 0.014f * s, rotYDeg = 45f, r = blGoldR, g = blGoldG, b = blGoldB)

            if (side < 0f) {
                // Left Pauldron (-Z, clearly visible in photo!): Raised Gold 8-Pointed Chaos Star
                val sz = pz - 0.086f * s
                m.addOrientedEllipsoid(0f, py + 0.005f * s, sz, 0.018f * s, 0.018f * s, 0.008f * s, latSegs = 3, lonSegs = 6, r = blGoldR, g = blGoldG, b = blGoldB)
                m.addOrientedBox(0f, py + 0.005f * s, sz, 0.008f * s, 0.068f * s, 0.008f * s, r = blGoldR, g = blGoldG, b = blGoldB)
                m.addOrientedBox(0f, py + 0.005f * s, sz, 0.068f * s, 0.008f * s, 0.008f * s, r = blGoldR, g = blGoldG, b = blGoldB)
                m.addOrientedBox(0f, py + 0.005f * s, sz, 0.008f * s, 0.056f * s, 0.008f * s, rotZDeg = 45f, r = blGoldR, g = blGoldG, b = blGoldB)
                m.addOrientedBox(0f, py + 0.005f * s, sz, 0.056f * s, 0.008f * s, 0.008f * s, rotZDeg = 45f, r = blGoldR, g = blGoldG, b = blGoldB)
            } else {
                // Right Pauldron (+Z): Jagged Gold Chaos Trim Arrow
                m.addOrientedBox(0f, py + 0.010f * s, pz + 0.086f * s, 0.044f * s, 0.044f * s, 0.010f * s, rotZDeg = 45f, r = blGoldR, g = blGoldG, b = blGoldB)
            }
        }

        // 8. Coal-Black Chaos Arms with Gold Wrist Cuffs holding Boltgun Across Chest
        fun buildChaosArm(
            shX: Float, shY: Float, shZ: Float,
            elX: Float, elY: Float, elZ: Float,
            hdX: Float, hdY: Float, hdZ: Float
        ) {
            m.addOrientedEllipsoid(elX, elY, elZ, 0.036f * s, 0.036f * s, 0.036f * s, latSegs = 3, lonSegs = 6, r = IRON_R, g = IRON_G, b = IRON_B)
            m.addOrientedCylinder(shX, shY, shZ, elX, elY, elZ, 0.044f * s, 0.038f * s, 8, r = blBlackR, g = blBlackG, b = blBlackB)
            m.addOrientedCylinder(elX, elY, elZ, hdX, hdY, hdZ, 0.036f * s, 0.044f * s, 8, r = blBlackHiR, g = blBlackHiG, b = blBlackHiB)
            // Gold Chaos Gauntlet Trim Cuff
            val cuffX = elX + (hdX - elX) * 0.78f
            val cuffY = elY + (hdY - elY) * 0.78f
            val cuffZ = elZ + (hdZ - elZ) * 0.78f
            m.addOrientedCylinder(cuffX, cuffY, cuffZ, hdX, hdY, hdZ, 0.046f * s, 0.045f * s, 8, r = blGoldR, g = blGoldG, b = blGoldB)
            m.addOrientedEllipsoid(hdX, hdY, hdZ, 0.034f * s, 0.034f * s, 0.032f * s, latSegs = 3, lonSegs = 6, r = blBlackR, g = blBlackG, b = blBlackB)
        }

        if (useChainsword) {
            // Left arm (-Z) aims a Chaos Bolt Pistol forward
            val lHdX = 0.145f * s
            val lHdY = by + 0.435f * s
            val lHdZ = -0.155f * s
            buildChaosArm(
                shX = 0f, shY = by + 0.485f * s, shZ = -0.156f * s,
                elX = 0.035f * s, elY = by + 0.395f * s, elZ = -0.180f * s,
                hdX = lHdX, hdY = lHdY, hdZ = lHdZ
            )
            // Chaos Bolt Pistol
            m.addOrientedBox(lHdX + 0.055f * s, lHdY + 0.018f * s, lHdZ, 0.115f * s, 0.048f * s, 0.034f * s, r = 0.14f, g = 0.15f, b = 0.18f)
            m.addOrientedBox(lHdX + 0.055f * s, lHdY + 0.046f * s, lHdZ, 0.098f * s, 0.014f * s, 0.026f * s, r = blGoldR, g = blGoldG, b = blGoldB)
            m.addOrientedCylinder(lHdX + 0.112f * s, lHdY + 0.018f * s, lHdZ, lHdX + 0.145f * s, lHdY + 0.018f * s, lHdZ, 0.016f * s, 0.014f * s, 8, r = STEEL_R, g = STEEL_G, b = STEEL_B)
            m.addOrientedBox(lHdX + 0.068f * s, lHdY - 0.024f * s, lHdZ, 0.032f * s, 0.036f * s, 0.022f * s, rotZDeg = 12f, r = IRON_R, g = IRON_G, b = IRON_B)

            // Right arm (+Z) wields a raised Astartes Chainsword forward
            val rHdX = 0.120f * s
            val rHdY = by + 0.435f * s
            val rHdZ = 0.180f * s
            buildChaosArm(
                shX = 0f, shY = by + 0.485f * s, shZ = 0.156f * s,
                elX = -0.020f * s, elY = by + 0.380f * s, elZ = 0.190f * s,
                hdX = rHdX, hdY = rHdY, hdZ = rHdZ
            )
            // Astartes Chainsword angled dynamically forward & upward (+X/+Y)
            val csPitch = 42f
            val radPitch = Math.toRadians(csPitch.toDouble())
            val csDirX = kotlin.math.cos(radPitch).toFloat()
            val csDirY = kotlin.math.sin(radPitch).toFloat()
            // Pommel & Gold Crossguard
            m.addOrientedCylinder(
                rHdX - csDirX * 0.055f * s, rHdY - csDirY * 0.055f * s, rHdZ,
                rHdX + csDirX * 0.045f * s, rHdY + csDirY * 0.045f * s, rHdZ,
                0.015f * s, 0.015f * s, 8, r = IRON_R, g = IRON_G, b = IRON_B
            )
            m.addOrientedBox(rHdX + csDirX * 0.048f * s, rHdY + csDirY * 0.048f * s, rHdZ, 0.026f * s, 0.068f * s, 0.040f * s, rotZDeg = csPitch, r = blGoldR, g = blGoldG, b = blGoldB)
            // Chainsword Motor Housing & Black/Gold Casing
            val csMidX = rHdX + csDirX * 0.210f * s
            val csMidY = rHdY + csDirY * 0.210f * s
            m.addOrientedBox(csMidX, csMidY, rHdZ, 0.320f * s, 0.048f * s, 0.028f * s, rotZDeg = csPitch, r = blBlackHiR, g = blBlackHiG, b = blBlackHiB)
            m.addOrientedBox(csMidX - csDirY * 0.016f * s, csMidY + csDirX * 0.016f * s, rHdZ, 0.300f * s, 0.014f * s, 0.032f * s, rotZDeg = csPitch, r = blGoldR, g = blGoldG, b = blGoldB)
            // Steel Saw-Teeth Spine running along cutting edge
            for (tIdx in 0..6) {
                val dist = 0.085f * s + tIdx * 0.042f * s
                val tx = rHdX + csDirX * dist + csDirY * 0.028f * s
                val ty = rHdY + csDirY * dist - csDirX * 0.028f * s
                m.addOrientedBox(tx, ty, rHdZ, 0.020f * s, 0.024f * s, 0.014f * s, rotZDeg = csPitch + 24f, r = STEEL_R, g = STEEL_G, b = STEEL_B)
            }
        } else {
            // Left arm (-Z) reaches across front to cradle boltgun barrel/handguard
            buildChaosArm(
                shX = 0f, shY = by + 0.485f * s, shZ = -0.156f * s,
                elX = 0.055f * s, elY = by + 0.370f * s, elZ = -0.140f * s,
                hdX = 0.148f * s, hdY = by + 0.378f * s, hdZ = -0.025f * s
            )
            // Right arm (+Z) holds rear grip & trigger
            buildChaosArm(
                shX = 0f, shY = by + 0.485f * s, shZ = 0.156f * s,
                elX = 0.035f * s, elY = by + 0.370f * s, elZ = 0.150f * s,
                hdX = 0.125f * s, hdY = by + 0.375f * s, hdZ = 0.095f * s
            )

            // 9. Chaos Boltgun held horizontally across chest (pointing front-left +X/-Z, matching photo!)
            val bgX = 0.158f * s
            val bgY = by + 0.392f * s
            val bgZ = 0.020f * s
            val gunYaw = 58f // Angled across chest toward viewer's right / front-left
            val radYaw = Math.toRadians(gunYaw.toDouble())
            val dirX = kotlin.math.cos(radYaw).toFloat()
            val dirZ = -kotlin.math.sin(radYaw).toFloat()

            // Main Boltgun Receiver Casing (dark gunmetal/black)
            m.addOrientedBox(bgX, bgY, bgZ, 0.190f * s, 0.068f * s, 0.044f * s, rotYDeg = gunYaw, r = 0.14f, g = 0.15f, b = 0.18f)
            // Metallic Steel Upper Shroud & Sight Rail
            m.addOrientedBox(bgX, bgY + 0.038f * s, bgZ, 0.165f * s, 0.018f * s, 0.034f * s, rotYDeg = gunYaw, r = STEEL_R * 0.85f, g = STEEL_G * 0.85f, b = STEEL_B * 0.85f)
            // Gold Chaos Skull Icon mounted near front side of receiver (matching photo!)
            m.addOrientedEllipsoid(bgX + dirX * 0.035f * s + 0.020f * s, bgY + 0.008f * s, bgZ + dirZ * 0.035f * s, 0.016f * s, 0.018f * s, 0.016f * s, latSegs = 3, lonSegs = 6, r = blGoldR, g = blGoldG, b = blGoldB)
            // Curved Sickle Box Magazine below receiver
            m.addOrientedBox(bgX + dirX * 0.010f * s, bgY - 0.052f * s, bgZ + dirZ * 0.010f * s, 0.046f * s, 0.064f * s, 0.028f * s, rotYDeg = gunYaw, rotZDeg = 14f, r = IRON_R * 1.15f, g = IRON_G * 1.15f, b = IRON_B * 1.15f)
            // Heavy Steel Barrel & Muzzle Bore extending forward
            val mStartX = bgX + dirX * 0.088f * s
            val mStartZ = bgZ + dirZ * 0.088f * s
            val mEndX = bgX + dirX * 0.155f * s
            val mEndZ = bgZ + dirZ * 0.155f * s
            m.addOrientedCylinder(mStartX, bgY + 0.006f * s, mStartZ, mEndX, bgY + 0.006f * s, mEndZ, 0.022f * s, 0.020f * s, 8, r = STEEL_R, g = STEEL_G, b = STEEL_B)
            // Drilled dark barrel muzzle bore
            m.addOrientedCylinder(mEndX - dirX * 0.006f * s, bgY + 0.006f * s, mEndZ - dirZ * 0.006f * s, mEndX + dirX * 0.004f * s, bgY + 0.006f * s, mEndZ + dirZ * 0.004f * s, 0.011f * s, 0.011f * s, 6, r = 0.03f, g = 0.03f, b = 0.04f)
        }
    }

    private fun buildPossessedDaemonkin(m: MeshAccumulator, isChampion: Boolean = false) {
        val s = if (isChampion) 1.05f else 0.96f
        val blBlackR = 0.08f; val blBlackG = 0.09f; val blBlackB = 0.11f
        val blBlackHiR = 0.14f; val blBlackHiG = 0.16f; val blBlackHiB = 0.19f
        val blGoldR = 0.86f; val blGoldG = 0.66f; val blGoldB = 0.25f
        val fleshR = 0.72f; val fleshG = 0.18f; val fleshB = 0.24f
        val fleshHiR = 0.85f; val fleshHiG = 0.28f; val fleshHiB = 0.36f
        val warpVioletR = 0.62f; val warpVioletG = 0.16f; val warpVioletB = 0.78f
        val boneR = 0.86f; val boneG = 0.82f; val boneB = 0.68f

        val by = 0.032f
        // Miniature Base
        m.addCylinder(0f, 0.002f, 0f, 0.185f, 0.178f, 0.026f, 16, 0.47f, 0.39f, 0.27f)
        m.addCylinder(0f, 0.026f, 0f, 0.178f, 0.172f, 0.006f, 16, 0.33f, 0.28f, 0.20f)

        // Mutated Digigrade Legs with Taloned Sabatons
        for (side in floatArrayOf(-1f, 1f)) {
            val footX = 0.025f * s
            val footZ = side * 0.092f * s
            val yawDeg = if (side < 0) -14f else 16f
            m.addOrientedBox(footX, by + 0.015f * s, footZ, 0.125f * s, 0.028f * s, 0.075f * s, rotYDeg = yawDeg, r = blBlackR, g = blBlackG, b = blBlackB)
            m.addOrientedCylinder(footX + 0.06f * s, by + 0.012f * s, footZ - 0.02f * s, footX + 0.095f * s, by + 0.006f * s, footZ - 0.02f * s, 0.009f * s, 0.002f * s, 6, r = boneR, g = boneG, b = boneB)
            m.addOrientedCylinder(footX + 0.06f * s, by + 0.012f * s, footZ + 0.02f * s, footX + 0.095f * s, by + 0.006f * s, footZ + 0.02f * s, 0.009f * s, 0.002f * s, 6, r = boneR, g = boneG, b = boneB)

            val kneeX = footX + 0.015f * s
            val kneeY = by + 0.205f * s
            val kneeZ = side * 0.090f * s
            m.addOrientedCylinder(footX, by + 0.035f * s, footZ, kneeX, kneeY, kneeZ, 0.054f * s, 0.046f * s, 10, r = blBlackR, g = blBlackG, b = blBlackB)
            m.addOrientedEllipsoid(kneeX + 0.025f * s, by + 0.12f * s, kneeZ, 0.025f * s, 0.045f * s, 0.025f * s, r = fleshR, g = fleshG, b = fleshB)
            m.addOrientedCylinder(kneeX + 0.04f * s, kneeY, kneeZ, kneeX + 0.075f * s, kneeY + 0.025f * s, kneeZ + side * 0.015f * s, 0.012f * s, 0.003f * s, 6, r = boneR, g = boneG, b = boneB)

            val hipY = by + 0.325f * s
            val hipZ = side * 0.068f * s
            m.addOrientedCylinder(kneeX, kneeY, kneeZ, 0f, hipY, hipZ, 0.046f * s, 0.054f * s, 10, r = blBlackR, g = blBlackG, b = blBlackB)
        }

        // Warped Chaos Torso with pulsating daemonflesh & gold trim
        m.addOrientedEllipsoid(0.015f * s, by + 0.465f * s, 0f, 0.115f * s, 0.118f * s, 0.138f * s, latSegs = 6, lonSegs = 10, r = blBlackR, g = blBlackG, b = blBlackB)
        m.addOrientedEllipsoid(0.095f * s, by + 0.465f * s, 0f, 0.035f * s, 0.085f * s, 0.075f * s, latSegs = 4, lonSegs = 8, r = fleshHiR, g = fleshHiG, b = fleshHiB)
        m.addOrientedBox(0.092f * s, by + 0.465f * s, 0f, 0.015f * s, 0.075f * s, 0.012f * s, r = warpVioletR, g = warpVioletG, b = warpVioletB, a = E)
        m.addArcTube(0.018f * s, by + 0.545f * s, 0f, 0.086f * s, 0.095f * s, 0.020f * s, startDeg = -85f, endDeg = 85f, arcSegs = 10, tubeSegs = 5, r = blGoldR, g = blGoldG, b = blGoldB)

        // Mutated Chaotic Power Backpack with curved bone exhaust horns
        m.addOrientedBox(-0.110f * s, by + 0.495f * s, 0f, 0.098f * s, 0.168f * s, 0.145f * s, r = blBlackR, g = blBlackG, b = blBlackB)
        for (side in floatArrayOf(-1f, 1f)) {
            val armZ = side * 0.185f * s
            val armY = by + 0.635f * s
            m.addOrientedCylinder(-0.115f * s, by + 0.535f * s, side * 0.065f * s, -0.135f * s, armY, armZ, 0.028f * s, 0.022f * s, 8, r = blBlackR, g = blBlackG, b = blBlackB)
            m.addOrientedCylinder(-0.135f * s, armY, armZ, -0.125f * s, armY + 0.145f * s, armZ + side * 0.045f * s, 0.020f * s, 0.003f * s, 6, r = boneR, g = boneG, b = boneB)
        }

        // Demonic Horned Helmet / Daemon Head
        val helmY = by + 0.615f * s
        val helmX = 0.020f * s
        m.addOrientedEllipsoid(helmX, helmY, 0f, 0.080f * s, 0.082f * s, 0.072f * s, latSegs = 6, lonSegs = 10, r = blBlackR, g = blBlackG, b = blBlackB)
        m.addOrientedBox(helmX + 0.068f * s, helmY - 0.025f * s, 0f, 0.038f * s, 0.035f * s, 0.048f * s, rotZDeg = -14f, r = fleshR, g = fleshG, b = fleshB)
        m.addOrientedBox(helmX + 0.085f * s, helmY - 0.015f * s, 0f, 0.012f * s, 0.015f * s, 0.035f * s, r = boneR, g = boneG, b = boneB)
        m.addOrientedBox(helmX + 0.072f * s, helmY + 0.012f * s, -0.024f * s, 0.018f * s, 0.012f * s, 0.022f * s, rotXDeg = -14f, rotYDeg = 18f, r = 0.98f, g = 0.22f, b = 0.88f, a = E)
        m.addOrientedBox(helmX + 0.072f * s, helmY + 0.012f * s, 0.024f * s, 0.018f * s, 0.012f * s, 0.022f * s, rotXDeg = 14f, rotYDeg = -18f, r = 0.98f, g = 0.22f, b = 0.88f, a = E)
        for (side in floatArrayOf(-1f, 1f)) {
            val hStartZ = side * 0.045f * s
            val hTipZ = side * (if (isChampion) 0.165f else 0.125f) * s
            val hTipY = helmY + (if (isChampion) 0.245f else 0.185f) * s
            m.addOrientedCylinder(helmX, helmY + 0.045f * s, hStartZ, helmX + 0.045f * s, hTipY, hTipZ, 0.022f * s, 0.003f * s, 8, r = boneR, g = boneG, b = boneB)
            if (isChampion) {
                m.addOrientedCylinder(helmX + 0.055f * s, helmY + 0.035f * s, side * 0.025f * s, helmX + 0.085f * s, helmY + 0.095f * s, side * 0.055f * s, 0.014f * s, 0.002f * s, 6, r = boneR, g = boneG, b = boneB)
            }
        }

        // Pauldrons
        for (side in floatArrayOf(-1f, 1f)) {
            val pz = side * 0.162f * s
            val py = by + 0.510f * s
            val pauldronColR = if (side < 0) fleshR else blBlackR
            val pauldronColG = if (side < 0) fleshG else blBlackG
            val pauldronColB = if (side < 0) fleshB else blBlackB
            m.addOrientedEllipsoid(0f, py, pz, 0.108f * s, 0.098f * s, 0.095f * s, rotXDeg = side * 15f, phiEndDeg = 110f, latSegs = 5, lonSegs = 10, r = pauldronColR, g = pauldronColG, b = pauldronColB)
            m.addArcTube(0f, py - 0.022f * s, pz, 0.102f * s, 0.092f * s, 0.016f * s, rotXDeg = side * 15f, startDeg = 0f, endDeg = 360f, arcSegs = 10, tubeSegs = 4, r = blGoldR, g = blGoldG, b = blGoldB)
            m.addOrientedCylinder(0f, py + 0.065f * s, pz, 0f, py + 0.125f * s, pz + side * 0.025f * s, 0.012f * s, 0.002f * s, 6, r = boneR, g = boneG, b = boneB)
        }

        // Left Arm: Mutated Warp Claws / Daemon Talons
        val lShX = 0f; val lShY = by + 0.490f * s; val lShZ = -0.162f * s
        val lElX = 0.045f * s; val lElY = by + 0.380f * s; val lElZ = -0.215f * s
        val lHdX = 0.175f * s; val lHdY = by + 0.385f * s; val lHdZ = -0.175f * s
        m.addOrientedCylinder(lShX, lShY, lShZ, lElX, lElY, lElZ, 0.048f * s, 0.044f * s, 8, r = fleshR, g = fleshG, b = fleshB)
        m.addOrientedCylinder(lElX, lElY, lElZ, lHdX, lHdY, lHdZ, 0.044f * s, 0.052f * s, 8, r = fleshHiR, g = fleshHiG, b = fleshHiB)
        for (cIdx in 0..2) {
            val offZ = -0.025f * s + cIdx * 0.025f * s
            m.addOrientedCylinder(lHdX, lHdY, lHdZ + offZ, lHdX + 0.125f * s, lHdY - 0.025f * s, lHdZ + offZ - 0.015f * s, 0.016f * s, 0.002f * s, 6, r = boneR, g = boneG, b = boneB)
        }

        // Right Arm: Mutated Chainblade
        val rShX = 0f; val rShY = by + 0.490f * s; val rShZ = 0.162f * s
        val rElX = -0.015f * s; val rElY = by + 0.385f * s; val rElZ = 0.205f * s
        val rHdX = 0.145f * s; val rHdY = by + 0.445f * s; val rHdZ = 0.185f * s
        m.addOrientedCylinder(rShX, rShY, rShZ, rElX, rElY, rElZ, 0.048f * s, 0.042f * s, 8, r = blBlackR, g = blBlackG, b = blBlackB)
        m.addOrientedCylinder(rElX, rElY, rElZ, rHdX, rHdY, rHdZ, 0.042f * s, 0.046f * s, 8, r = fleshR, g = fleshG, b = fleshB)
        val csPitch = 38f
        val radPitch = Math.toRadians(csPitch.toDouble())
        val csDirX = kotlin.math.cos(radPitch).toFloat()
        val csDirY = kotlin.math.sin(radPitch).toFloat()
        val bladeLen = if (isChampion) 0.36f else 0.30f
        m.addOrientedBox(rHdX + csDirX * 0.18f * s, rHdY + csDirY * 0.18f * s, rHdZ, bladeLen * s, 0.052f * s, 0.028f * s, rotZDeg = csPitch, r = blBlackHiR, g = blBlackHiG, b = blBlackHiB)
        m.addOrientedBox(rHdX + csDirX * 0.18f * s - csDirY * 0.018f * s, rHdY + csDirY * 0.18f * s + csDirX * 0.018f * s, rHdZ, bladeLen * s, 0.014f * s, 0.032f * s, rotZDeg = csPitch, r = fleshR, g = fleshG, b = fleshB)
        for (t in 0..5) {
            val dist = 0.07f * s + t * 0.045f * s
            val tx = rHdX + csDirX * dist + csDirY * 0.028f * s
            val ty = rHdY + csDirY * dist - csDirX * 0.028f * s
            m.addOrientedBox(tx, ty, rHdZ, 0.022f * s, 0.025f * s, 0.014f * s, rotZDeg = csPitch + 25f, r = STEEL_R, g = STEEL_G, b = STEEL_B)
        }
    }

    private fun buildChaosLord(m: MeshAccumulator, variant: String = "") {
        val s = 1.08f
        val choice = ChaosLordWeaponChoice.entries.firstOrNull { it.name == variant }
            ?: ChaosLordWeaponChoice.HAMMER_PISTOL
        val blBlackR = 0.08f; val blBlackG = 0.09f; val blBlackB = 0.11f
        val blBlackHiR = 0.14f; val blBlackHiG = 0.16f; val blBlackHiB = 0.19f
        val blGoldR = 0.86f; val blGoldG = 0.66f; val blGoldB = 0.26f
        val blBrassR = 0.72f; val blBrassG = 0.50f; val blBrassB = 0.22f
        val boneR = 0.87f; val boneG = 0.82f; val boneB = 0.68f
        val furR = 0.42f; val furG = 0.39f; val furB = 0.35f
        val furDkR = 0.24f; val furDkG = 0.22f; val furDkB = 0.20f
        val capeDarkR = 0.36f; val capeDarkG = 0.07f; val capeDarkB = 0.09f
        val capeEdgeR = 0.50f; val capeEdgeG = 0.11f; val capeEdgeB = 0.12f
        val leatherR = 0.42f; val leatherG = 0.26f; val leatherB = 0.15f

        // 1. 40mm Tabletop Base (Steel Legion Drab rim, gravel top, grass tufts & sculpted tactical rock)
        m.addCylinder(0f, 0.002f, 0f, 0.210f, 0.200f, 0.028f, 18, 0.47f, 0.39f, 0.27f)
        m.addCylinder(0f, 0.028f, 0f, 0.200f, 0.195f, 0.006f, 18, 0.34f, 0.29f, 0.21f)
        val by = 0.034f
        // Dry grass tufts around base
        m.addOrientedEllipsoid(0.08f * s, by + 0.005f, 0.09f * s, 0.040f, 0.014f, 0.032f, latSegs = 3, lonSegs = 6, r = 0.50f, g = 0.55f, b = 0.24f)
        m.addOrientedEllipsoid(-0.06f * s, by + 0.005f, 0.11f * s, 0.038f, 0.013f, 0.030f, latSegs = 3, lonSegs = 6, r = 0.54f, g = 0.58f, b = 0.28f)
        m.addOrientedEllipsoid(-0.08f * s, by + 0.005f, -0.10f * s, 0.035f, 0.012f, 0.028f, latSegs = 3, lonSegs = 6, r = 0.46f, g = 0.50f, b = 0.23f)
        // Tactical slate grey rock slab under left foot (-Z front)
        m.addOrientedBox(0.060f * s, by + 0.036f * s, -0.072f * s, 0.115f * s, 0.074f * s, 0.110f * s, rotYDeg = 14f, rotZDeg = -6f, r = 0.34f, g = 0.36f, b = 0.38f)
        m.addOrientedBox(0.082f * s, by + 0.056f * s, -0.068f * s, 0.082f * s, 0.044f * s, 0.088f * s, rotYDeg = -10f, r = 0.42f, g = 0.44f, b = 0.46f)

        // 2. Heroic Striding Legs: Right leg (+Z) planted back/down, Left leg (-Z) perched elevated on rock
        // Right Leg (+Z)
        val rFootX = 0.005f * s
        val rFootZ = 0.098f * s
        val rKneeX = 0.020f * s
        val rKneeY = by + 0.195f * s
        val rKneeZ = 0.092f * s
        m.addOrientedBox(rFootX + 0.020f * s, by + 0.016f * s, rFootZ, 0.122f * s, 0.032f * s, 0.076f * s, rotYDeg = 20f, r = blBlackR, g = blBlackG, b = blBlackB)
        m.addOrientedBox(rFootX + 0.048f * s, by + 0.022f * s, rFootZ, 0.048f * s, 0.018f * s, 0.068f * s, rotYDeg = 20f, r = blGoldR, g = blGoldG, b = blGoldB)
        m.addOrientedCylinder(rFootX, by + 0.038f * s, rFootZ, rKneeX, rKneeY, rKneeZ, 0.058f * s, 0.048f * s, 10, r = blBlackR, g = blBlackG, b = blBlackB)
        m.addArcTube(rKneeX + 0.014f * s, rKneeY - 0.006f * s, rKneeZ, 0.048f * s, 0.046f * s, 0.011f * s, rotYDeg = 20f, startDeg = -75f, endDeg = 75f, arcSegs = 8, tubeSegs = 4, r = blGoldR, g = blGoldG, b = blGoldB)
        m.addOrientedCylinder(rKneeX, rKneeY, rKneeZ, 0f, by + 0.320f * s, 0.068f * s, 0.048f * s, 0.056f * s, 10, r = blBlackR, g = blBlackG, b = blBlackB)
        // Right thigh brown leather holster + gold clasp
        m.addOrientedBox(0.002f * s, by + 0.262f * s, 0.124f * s, 0.056f * s, 0.092f * s, 0.030f * s, rotZDeg = 8f, r = leatherR, g = leatherG, b = leatherB)
        m.addOrientedBox(0.002f * s, by + 0.292f * s, 0.128f * s, 0.058f * s, 0.024f * s, 0.026f * s, rotZDeg = 8f, r = blGoldR, g = blGoldG, b = blGoldB)

        // Left Leg (-Z, stepped up on tactical rock!)
        val lFootX = 0.062f * s
        val lFootY = by + 0.078f * s
        val lFootZ = -0.068f * s
        val lKneeX = 0.088f * s
        val lKneeY = by + 0.252f * s
        val lKneeZ = -0.072f * s
        m.addOrientedBox(lFootX + 0.018f * s, lFootY + 0.015f * s, lFootZ, 0.118f * s, 0.030f * s, 0.074f * s, rotYDeg = -16f, r = blBlackR, g = blBlackG, b = blBlackB)
        m.addOrientedBox(lFootX + 0.044f * s, lFootY + 0.020f * s, lFootZ, 0.046f * s, 0.018f * s, 0.066f * s, rotYDeg = -16f, r = blGoldR, g = blGoldG, b = blGoldB)
        m.addOrientedCylinder(lFootX, lFootY + 0.032f * s, lFootZ, lKneeX, lKneeY, lKneeZ, 0.056f * s, 0.050f * s, 10, r = blBlackR, g = blBlackG, b = blBlackB)
        // Gold greave trim + arrow + sculpted skull kneecap on left knee
        m.addArcTube(lKneeX + 0.010f * s, lKneeY - 0.008f * s, lKneeZ, 0.050f * s, 0.048f * s, 0.012f * s, rotYDeg = -16f, startDeg = -75f, endDeg = 75f, arcSegs = 8, tubeSegs = 4, r = blGoldR, g = blGoldG, b = blGoldB)
        m.addOrientedBox(lKneeX + 0.038f * s, lKneeY - 0.062f * s, lFootZ, 0.014f * s, 0.070f * s, 0.014f * s, rotYDeg = -16f, rotZDeg = -10f, r = blGoldR, g = blGoldG, b = blGoldB)
        m.addOrientedEllipsoid(lKneeX + 0.044f * s, lKneeY + 0.005f * s, lKneeZ, 0.024f * s, 0.030f * s, 0.028f * s, rotYDeg = -16f, latSegs = 4, lonSegs = 8, r = boneR, g = boneG, b = boneB)
        m.addOrientedCylinder(lKneeX, lKneeY, lKneeZ, 0.010f * s, by + 0.326f * s, -0.062f * s, 0.050f * s, 0.058f * s, 10, r = blBlackR, g = blBlackG, b = blBlackB)

        // 3. Daemon Skull Belt Buckle, Steel Hanging Chains, Chaos Medallion & Tabard
        m.addCylinder(0f, by + 0.312f * s, 0f, 0.102f * s, 0.098f * s, 0.050f * s, 12, blBlackR, blBlackG, blBlackB)
        // Crimson & Gold Horned Daemon Skull Belt Buckle
        m.addOrientedEllipsoid(0.102f * s, by + 0.338f * s, 0f, 0.026f * s, 0.036f * s, 0.034f * s, latSegs = 4, lonSegs = 8, r = 0.68f, g = 0.14f, b = 0.10f)
        m.addArcTube(0.092f * s, by + 0.338f * s, 0f, 0.026f * s, 0.038f * s, 0.009f * s, startDeg = -90f, endDeg = 90f, arcSegs = 8, tubeSegs = 4, r = blGoldR, g = blGoldG, b = blGoldB)
        m.addOrientedEllipsoid(0.122f * s, by + 0.344f * s, -0.012f * s, 0.007f * s, 0.006f * s, 0.007f * s, latSegs = 3, lonSegs = 5, r = 1.0f, g = 0.85f, b = 0.15f, a = E)
        m.addOrientedEllipsoid(0.122f * s, by + 0.344f * s, 0.012f * s, 0.007f * s, 0.006f * s, 0.007f * s, latSegs = 3, lonSegs = 5, r = 1.0f, g = 0.85f, b = 0.15f, a = E)
        // Two Hanging Steel Chains + 8-Point Gold Chaos Star
        for (cz in floatArrayOf(-0.042f, 0.042f)) {
            for (link in 0..4) {
                m.addOrientedEllipsoid(0.096f * s, by + 0.295f * s - link * 0.028f * s, cz * s, 0.009f * s, 0.014f * s, 0.009f * s, latSegs = 3, lonSegs = 5, r = STEEL_R, g = STEEL_G, b = STEEL_B)
            }
        }
        m.addOrientedEllipsoid(0.098f * s, by + 0.165f * s, 0.038f * s, 0.010f * s, 0.022f * s, 0.022f * s, latSegs = 3, lonSegs = 6, r = blGoldR, g = blGoldG, b = blGoldB)
        m.addOrientedBox(0.086f * s, by + 0.220f * s, 0f, 0.014f * s, 0.155f * s, 0.044f * s, rotZDeg = 6f, r = blBlackR, g = blBlackG, b = blBlackB)

        // 4. Torso Cuirass, Circular Chest Grille, Beast Fur Shoulder Mantle & Tattered Crimson Cape
        m.addOrientedEllipsoid(0.010f * s, by + 0.458f * s, 0f, 0.112f * s, 0.115f * s, 0.138f * s, latSegs = 6, lonSegs = 10, r = blBlackR, g = blBlackG, b = blBlackB)
        m.addArcTube(0.014f * s, by + 0.542f * s, 0f, 0.086f * s, 0.096f * s, 0.020f * s, startDeg = -85f, endDeg = 85f, arcSegs = 10, tubeSegs = 5, r = blGoldR, g = blGoldG, b = blGoldB)
        // Central Circular Iron Chest Vent Grille
        m.addOrientedEllipsoid(0.112f * s, by + 0.468f * s, 0.005f * s, 0.018f * s, 0.032f * s, 0.032f * s, latSegs = 4, lonSegs = 8, r = STEEL_R * 0.85f, g = STEEL_G * 0.85f, b = STEEL_B * 0.85f)
        for (vz in floatArrayOf(-0.011f, 0f, 0.011f)) {
            m.addOrientedBox(0.126f * s, by + 0.468f * s, (0.005f + vz) * s, 0.006f * s, 0.024f * s, 0.004f * s, r = 0.05f, g = 0.05f, b = 0.06f)
        }
        // Beast Fur Pelt Mantle draped over Right Shoulder (+Z) and back collar
        for (fIdx in 0..8) {
            val t = fIdx / 8f
            val fz = 0.175f * s - t * 0.165f * s
            val fy = by + 0.520f * s + kotlin.math.sin(t * Math.PI).toFloat() * 0.068f * s
            val fx = 0.015f * s - kotlin.math.sin(t * Math.PI).toFloat() * 0.045f * s
            m.addOrientedEllipsoid(fx, fy, fz, 0.072f * s, 0.054f * s, 0.056f * s, rotZDeg = 12f, latSegs = 4, lonSegs = 6, r = furR, g = furG, b = furB)
            m.addOrientedCylinder(fx + 0.024f * s, fy + 0.020f * s, fz + 0.020f * s, fx + 0.045f * s, fy - 0.032f * s, fz + 0.038f * s, 0.014f * s, 0.003f * s, 5, r = furDkR, g = furDkG, b = furDkB)
        }
        // Dark Charcoal Cloak Collar Fold over Left Chest (-Z) + Gold 8-Point Star Clasp
        m.addOrientedBox(0.070f * s, by + 0.525f * s, -0.088f * s, 0.060f * s, 0.078f * s, 0.110f * s, rotXDeg = -28f, rotYDeg = 18f, r = 0.22f, g = 0.23f, b = 0.25f)
        m.addOrientedEllipsoid(0.095f * s, by + 0.506f * s, -0.044f * s, 0.014f * s, 0.022f * s, 0.022f * s, latSegs = 3, lonSegs = 6, r = blGoldR, g = blGoldG, b = blGoldB)
        // Flowing Tattered Crimson-Maroon Cape behind (-X) and flaring out Left (-Z)
        m.addOrientedBox(-0.115f * s, by + 0.340f * s, -0.040f * s, 0.024f * s, 0.370f * s, 0.240f * s, rotYDeg = -18f, rotZDeg = 14f, r = capeDarkR, g = capeDarkG, b = capeDarkB)
        m.addOrientedBox(-0.145f * s, by + 0.265f * s, -0.175f * s, 0.022f * s, 0.280f * s, 0.175f * s, rotYDeg = -34f, rotZDeg = 22f, r = capeEdgeR, g = capeEdgeG, b = capeEdgeB)
        // Jagged Tattered Cape Points at bottom hem
        for (tIdx in 0..4) {
            val tz = 0.060f * s - tIdx * 0.078f * s
            val tx = -0.155f * s - tIdx * 0.018f * s
            m.addOrientedCylinder(tx, by + 0.155f * s, tz, tx - 0.022f * s, by + 0.045f * s, tz - 0.018f * s, 0.022f * s, 0.002f * s, 5, r = capeEdgeR, g = capeEdgeG, b = capeEdgeB)
        }

        // 5. Chaos Power Backpack & Twin Tall Trophy Racks with 3 Skulls & Crimson Tassels
        m.addOrientedBox(-0.116f * s, by + 0.495f * s, 0f, 0.098f * s, 0.170f * s, 0.146f * s, r = blBlackR, g = blBlackG, b = blBlackB)
        m.addOrientedEllipsoid(-0.156f * s, by + 0.525f * s, 0f, 0.050f * s, 0.050f * s, 0.050f * s, latSegs = 4, lonSegs = 8, r = blBlackHiR, g = blBlackHiG, b = blBlackHiB)
        // Splayed Backpack Arms ending in Brass/Gold Skull Vents
        for (side in floatArrayOf(-1f, 1f)) {
            m.addOrientedCylinder(-0.125f * s, by + 0.555f * s, side * 0.060f * s, -0.145f * s, by + 0.625f * s, side * 0.195f * s, 0.026f * s, 0.022f * s, 8, r = blBlackR, g = blBlackG, b = blBlackB)
            m.addOrientedEllipsoid(-0.140f * s, by + 0.625f * s, side * 0.215f * s, 0.036f * s, 0.040f * s, 0.036f * s, latSegs = 4, lonSegs = 8, r = blBrassR, g = blBrassG, b = blBrassB)
            // Twin Tall Trophy Rack Poles + Spearheads + Crimson Tassels
            val poleBaseX = -0.112f * s
            val poleTopX = -0.105f * s
            val poleBaseZ = side * 0.068f * s
            val poleTopZ = side * 0.142f * s
            m.addOrientedCylinder(poleBaseX, by + 0.580f * s, poleBaseZ, poleTopX, by + 0.905f * s, poleTopZ, 0.012f * s, 0.009f * s, 6, r = STEEL_R * 0.78f, g = STEEL_G * 0.78f, b = STEEL_B * 0.78f)
            // Spearhead spike tip
            m.addOrientedCylinder(poleTopX, by + 0.905f * s, poleTopZ, poleTopX + 0.005f * s, by + 0.995f * s, poleTopZ + side * 0.014f * s, 0.017f * s, 0.001f * s, 6, r = STEEL_R, g = STEEL_G, b = STEEL_B)
            // Flowing Crimson Tassel beneath spearhead
            m.addOrientedCylinder(poleTopX, by + 0.895f * s, poleTopZ, poleTopX - 0.015f * s, by + 0.820f * s, poleTopZ + side * 0.052f * s, 0.012f * s, 0.022f * s, 6, r = 0.68f, g = 0.16f, b = 0.15f)
        }
        // Arched Trophy Rack Crossbar & 3 Impaled Pale Skulls
        m.addArcTube(-0.108f * s, by + 0.720f * s, 0f, 0.012f * s, 0.130f * s, 0.008f * s, rotYDeg = 90f, rotXDeg = 90f, startDeg = 20f, endDeg = 160f, arcSegs = 10, tubeSegs = 4, r = STEEL_R * 0.8f, g = STEEL_G * 0.8f, b = STEEL_B * 0.8f)
        val trophySkullPositions = arrayOf(
            floatArrayOf(-0.105f, 0.805f, -0.072f),
            floatArrayOf(-0.102f, 0.835f, 0.000f),
            floatArrayOf(-0.105f, 0.790f, 0.088f)
        )
        for (sp in trophySkullPositions) {
            m.addOrientedEllipsoid(sp[0] * s, by + sp[1] * s, sp[2] * s, 0.024f * s, 0.028f * s, 0.024f * s, latSegs = 4, lonSegs = 6, r = boneR, g = boneG, b = boneB)
            m.addOrientedCylinder(sp[0] * s, by + (sp[1] + 0.022f) * s, sp[2] * s, sp[0] * s, by + (sp[1] + 0.058f) * s, sp[2] * s, 0.007f * s, 0.001f * s, 5, r = STEEL_R, g = STEEL_G, b = STEEL_B)
        }

        // 6. Iconic Horned Chaos Lord Helmet (Gold brow/rim, pale bone skull mask, red eyes, tall ribbed horns)
        val helmY = by + 0.618f * s
        val helmX = 0.018f * s
        m.addOrientedEllipsoid(helmX, helmY, 0f, 0.076f * s, 0.080f * s, 0.070f * s, latSegs = 6, lonSegs = 10, r = blBlackR, g = blBlackG, b = blBlackB)
        // Pale Bone Skull Mask Faceplate
        m.addOrientedEllipsoid(helmX + 0.052f * s, helmY - 0.008f * s, 0f, 0.036f * s, 0.054f * s, 0.050f * s, latSegs = 5, lonSegs = 8, r = boneR, g = boneG, b = boneB)
        // Gold Chaos Brow & Cheek Crest
        m.addOrientedBox(helmX + 0.056f * s, helmY + 0.032f * s, 0f, 0.026f * s, 0.014f * s, 0.074f * s, r = blGoldR, g = blGoldG, b = blGoldB)
        m.addOrientedBox(helmX + 0.060f * s, helmY + 0.024f * s, 0f, 0.028f * s, 0.036f * s, 0.014f * s, r = blBlackR, g = blBlackG, b = blBlackB)
        // Glowing Crimson Eye Lenses
        m.addOrientedBox(helmX + 0.074f * s, helmY + 0.006f * s, -0.020f * s, 0.016f * s, 0.011f * s, 0.020f * s, rotXDeg = -14f, rotYDeg = 18f, r = 0.98f, g = 0.14f, b = 0.12f, a = E)
        m.addOrientedBox(helmX + 0.074f * s, helmY + 0.006f * s, 0.020f * s, 0.016f * s, 0.011f * s, 0.020f * s, rotXDeg = 14f, rotYDeg = -18f, r = 0.98f, g = 0.14f, b = 0.12f, a = E)
        // Tall Curved Ribbed Horns from Gold Temple Sockets
        for (side in floatArrayOf(-1f, 1f)) {
            val hbZ = side * 0.054f * s
            val hmZ = side * 0.114f * s
            val htZ = side * 0.088f * s
            m.addOrientedCylinder(helmX + 0.010f * s, helmY + 0.030f * s, hbZ * 0.85f, helmX + 0.020f * s, helmY + 0.054f * s, hbZ * 1.12f, 0.024f * s, 0.022f * s, 8, r = blGoldR, g = blGoldG, b = blGoldB)
            m.addOrientedCylinder(helmX + 0.020f * s, helmY + 0.054f * s, hbZ * 1.08f, helmX + 0.034f * s, helmY + 0.135f * s, hmZ, 0.021f * s, 0.015f * s, 8, r = boneR, g = boneG, b = boneB)
            m.addOrientedCylinder(helmX + 0.034f * s, helmY + 0.135f * s, hmZ, helmX + 0.052f * s, helmY + 0.228f * s, htZ, 0.015f * s, 0.002f * s, 8, r = boneR * 0.90f, g = boneG * 0.88f, b = boneB * 0.84f)
        }

        // 7. Baroque Gold-Trimmed Pauldrons (Right +Z partly beneath fur pelt; Left -Z full gold-trimmed Chaos dome)
        for (side in floatArrayOf(-1f, 1f)) {
            val pz = side * 0.162f * s
            val py = by + 0.506f * s
            m.addOrientedEllipsoid(0f, py, pz, 0.106f * s, 0.098f * s, 0.092f * s, rotXDeg = side * 16f, phiEndDeg = 108f, latSegs = 5, lonSegs = 12, r = blBlackR, g = blBlackG, b = blBlackB)
            m.addArcTube(0f, py - 0.022f * s, pz, 0.100f * s, 0.090f * s, 0.018f * s, rotXDeg = side * 16f, startDeg = 0f, endDeg = 360f, arcSegs = 12, tubeSegs = 4, r = blGoldR, g = blGoldG, b = blGoldB)
        }

        fun buildLordArm(
            shX: Float, shY: Float, shZ: Float,
            elX: Float, elY: Float, elZ: Float,
            hdX: Float, hdY: Float, hdZ: Float
        ) {
            m.addOrientedEllipsoid(elX, elY, elZ, 0.038f * s, 0.038f * s, 0.038f * s, latSegs = 3, lonSegs = 6, r = IRON_R, g = IRON_G, b = IRON_B)
            m.addOrientedCylinder(shX, shY, shZ, elX, elY, elZ, 0.046f * s, 0.040f * s, 8, r = blBlackR, g = blBlackG, b = blBlackB)
            m.addOrientedCylinder(elX, elY, elZ, hdX, hdY, hdZ, 0.038f * s, 0.046f * s, 8, r = blBlackHiR, g = blBlackHiG, b = blBlackHiB)
            val cuffX = elX + (hdX - elX) * 0.78f
            val cuffY = elY + (hdY - elY) * 0.78f
            val cuffZ = elZ + (hdZ - elZ) * 0.78f
            m.addOrientedCylinder(cuffX, cuffY, cuffZ, hdX, hdY, hdZ, 0.048f * s, 0.047f * s, 8, r = blGoldR, g = blGoldG, b = blGoldB)
            m.addOrientedEllipsoid(hdX, hdY, hdZ, 0.036f * s, 0.036f * s, 0.034f * s, latSegs = 3, lonSegs = 6, r = blBlackR, g = blBlackG, b = blBlackB)
        }

        // 8. Right Arm (+Z) — Slot 1 Primary Melee Weapon (Accursed Axe / Daemon Hammer / Chainblade)
        val rHdX = 0.095f * s
        val rHdY = by + 0.345f * s
        val rHdZ = 0.215f * s
        buildLordArm(
            shX = 0f, shY = by + 0.490f * s, shZ = 0.162f * s,
            elX = -0.025f * s, elY = by + 0.395f * s, elZ = 0.200f * s,
            hdX = rHdX, hdY = rHdY, hdZ = rHdZ
        )

        when (choice.slot1) {
            "daemon_hammer" -> {
                // Heavy Black Legion Daemon Hammer swept diagonally forward & slightly upward
                val dirX = 0.74f; val dirY = 0.48f; val dirZ = 0.22f
                val hStartX = rHdX - dirX * 0.12f * s
                val hStartY = rHdY - dirY * 0.12f * s
                val hStartZ = rHdZ - dirZ * 0.12f * s
                val hEndX = rHdX + dirX * 0.36f * s
                val hEndY = rHdY + dirY * 0.36f * s
                val hEndZ = rHdZ + dirZ * 0.36f * s
                m.addOrientedCylinder(hStartX, hStartY, hStartZ, hEndX, hEndY, hEndZ, 0.017f * s, 0.018f * s, 8, r = 0.52f, g = 0.14f, b = 0.14f)
                m.addOrientedEllipsoid(hStartX, hStartY, hStartZ, 0.024f * s, 0.024f * s, 0.024f * s, latSegs = 3, lonSegs = 6, r = blGoldR, g = blGoldG, b = blGoldB)
                // Ornate Hammer Head
                m.addOrientedBox(hEndX, hEndY, hEndZ, 0.092f * s, 0.158f * s, 0.088f * s, rotZDeg = -32f, rotYDeg = -16f, r = blBlackHiR, g = blBlackHiG, b = blBlackHiB)
                m.addOrientedBox(hEndX, hEndY, hEndZ, 0.100f * s, 0.056f * s, 0.094f * s, rotZDeg = -32f, rotYDeg = -16f, r = blGoldR, g = blGoldG, b = blGoldB)
                // Glowing Daemon Core on Hammer Faces
                m.addOrientedBox(hEndX + 0.026f * s, hEndY + 0.044f * s, hEndZ, 0.052f * s, 0.022f * s, 0.096f * s, rotZDeg = -32f, rotYDeg = -16f, r = 0.98f, g = 0.32f, b = 0.12f, a = E)
                m.addOrientedCylinder(hEndX, hEndY, hEndZ, hEndX + dirX * 0.095f * s, hEndY + dirY * 0.095f * s, hEndZ + dirZ * 0.095f * s, 0.018f * s, 0.002f * s, 6, r = STEEL_R, g = STEEL_G, b = STEEL_B)
            }
            "astartes_chainblade" -> {
                val csPitch = 36f
                val radP = Math.toRadians(csPitch.toDouble())
                val csDirX = kotlin.math.cos(radP).toFloat()
                val csDirY = kotlin.math.sin(radP).toFloat()
                m.addOrientedCylinder(rHdX - csDirX * 0.06f * s, rHdY - csDirY * 0.06f * s, rHdZ, rHdX + csDirX * 0.05f * s, rHdY + csDirY * 0.05f * s, rHdZ, 0.016f * s, 0.016f * s, 8, r = IRON_R, g = IRON_G, b = IRON_B)
                m.addOrientedBox(rHdX + csDirX * 0.052f * s, rHdY + csDirY * 0.052f * s, rHdZ, 0.028f * s, 0.072f * s, 0.042f * s, rotZDeg = csPitch, r = blGoldR, g = blGoldG, b = blGoldB)
                val midX = rHdX + csDirX * 0.225f * s
                val midY = rHdY + csDirY * 0.225f * s
                m.addOrientedBox(midX, midY, rHdZ, 0.340f * s, 0.050f * s, 0.030f * s, rotZDeg = csPitch, r = blBlackHiR, g = blBlackHiG, b = blBlackHiB)
                m.addOrientedBox(midX - csDirY * 0.016f * s, midY + csDirX * 0.016f * s, rHdZ, 0.315f * s, 0.016f * s, 0.034f * s, rotZDeg = csPitch, r = blGoldR, g = blGoldG, b = blGoldB)
                for (tIdx in 0..6) {
                    val dist = 0.090f * s + tIdx * 0.044f * s
                    m.addOrientedBox(rHdX + csDirX * dist + csDirY * 0.030f * s, rHdY + csDirY * dist - csDirX * 0.030f * s, rHdZ, 0.022f * s, 0.026f * s, 0.014f * s, rotZDeg = csPitch + 24f, r = STEEL_R, g = STEEL_G, b = STEEL_B)
                }
            }
            else -> {
                // Accursed Weapon: Serrated Double-Notched Chaos Chain-Axe (Exact match to photo!)
                val dirX = 0.68f; val dirY = -0.52f; val dirZ = 0.42f
                val hStartX = rHdX - dirX * 0.14f * s
                val hStartY = rHdY - dirY * 0.14f * s
                val hStartZ = rHdZ - dirZ * 0.14f * s
                val hEndX = rHdX + dirX * 0.30f * s
                val hEndY = rHdY + dirY * 0.30f * s
                val hEndZ = rHdZ + dirZ * 0.30f * s
                // Crimson-wrapped haft
                m.addOrientedCylinder(hStartX, hStartY, hStartZ, hEndX, hEndY, hEndZ, 0.015f * s, 0.016f * s, 8, r = 0.54f, g = 0.16f, b = 0.16f)
                // Steel motor housing & top spike
                m.addOrientedBox(hEndX, hEndY, hEndZ, 0.095f * s, 0.068f * s, 0.048f * s, rotZDeg = -34f, rotYDeg = -28f, r = STEEL_R * 0.85f, g = STEEL_G * 0.85f, b = STEEL_B * 0.85f)
                m.addOrientedCylinder(hEndX, hEndY, hEndZ, hEndX + dirX * 0.12f * s, hEndY + dirY * 0.12f * s, hEndZ + dirZ * 0.12f * s, 0.016f * s, 0.002f * s, 6, r = STEEL_R, g = STEEL_G, b = STEEL_B)
                // Double-notched Chaos Axe Blade with Gold Trim & Steel Sawteeth
                val bladeX = hEndX + 0.045f * s
                val bladeY = hEndY - 0.025f * s
                val bladeZ = hEndZ + 0.020f * s
                m.addOrientedBox(bladeX, bladeY, bladeZ, 0.115f * s, 0.148f * s, 0.026f * s, rotZDeg = -34f, rotYDeg = -28f, r = blBlackHiR, g = blBlackHiG, b = blBlackHiB)
                m.addOrientedBox(bladeX, bladeY, bladeZ, 0.088f * s, 0.126f * s, 0.032f * s, rotZDeg = -34f, rotYDeg = -28f, r = blGoldR, g = blGoldG, b = blGoldB)
                // Steel chain-teeth along axe edge
                for (tIdx in 0..4) {
                    val off = (-0.056f + tIdx * 0.028f) * s
                    m.addOrientedBox(bladeX + 0.052f * s, bladeY + off, bladeZ + 0.018f * s, 0.022f * s, 0.018f * s, 0.014f * s, rotZDeg = -18f, r = STEEL_R, g = STEEL_G, b = STEEL_B)
                }
            }
        }

        // 9. Left Arm (-Z) — Slot 2 Weapon (Oversized Power Fist matching photo OR Plasma Pistol)
        val lElX = 0.025f * s
        val lElY = by + 0.420f * s
        val lElZ = -0.220f * s
        val lHdX = 0.145f * s
        val lHdY = by + 0.395f * s
        val lHdZ = -0.215f * s
        if (choice.slot2 == "power_fist") {
            // Upper arm
            m.addOrientedCylinder(0f, by + 0.490f * s, -0.162f * s, lElX, lElY, lElZ, 0.048f * s, 0.042f * s, 8, r = blBlackR, g = blBlackG, b = blBlackB)
            // Oversized Chaos Power Fist Gauntlet with Gold Trim Plates
            m.addOrientedBox(lHdX - 0.020f * s, lHdY, lHdZ, 0.145f * s, 0.095f * s, 0.088f * s, rotYDeg = 18f, rotZDeg = -12f, r = blBlackR, g = blBlackG, b = blBlackB)
            m.addOrientedBox(lHdX - 0.022f * s, lHdY + 0.008f * s, lHdZ - 0.010f * s, 0.125f * s, 0.082f * s, 0.094f * s, rotYDeg = 18f, rotZDeg = -12f, r = blGoldR, g = blGoldG, b = blGoldB)
            m.addOrientedBox(lHdX - 0.022f * s, lHdY + 0.008f * s, lHdZ - 0.010f * s, 0.095f * s, 0.060f * s, 0.098f * s, rotYDeg = 18f, rotZDeg = -12f, r = blBlackHiR, g = blBlackHiG, b = blBlackHiB)
            // 4 Splayed Steel Clawed Power Fist Fingers + Thumb
            for (fIdx in 0..3) {
                val fy = lHdY - 0.026f * s + fIdx * 0.020f * s
                val fz = lHdZ - 0.024f * s + fIdx * 0.012f * s
                m.addOrientedCylinder(lHdX + 0.042f * s, fy, fz, lHdX + 0.105f * s, fy - 0.036f * s, fz - 0.012f * s, 0.013f * s, 0.006f * s, 6, r = STEEL_R * 0.72f, g = STEEL_G * 0.78f, b = STEEL_B * 0.88f)
            }
            m.addOrientedCylinder(lHdX + 0.030f * s, lHdY - 0.035f * s, lHdZ + 0.030f * s, lHdX + 0.072f * s, lHdY - 0.075f * s, lHdZ + 0.025f * s, 0.015f * s, 0.007f * s, 6, r = STEEL_R * 0.72f, g = STEEL_G * 0.78f, b = STEEL_B * 0.88f)
        } else {
            // Plasma Pistol aimed forward
            buildLordArm(
                shX = 0f, shY = by + 0.490f * s, shZ = -0.162f * s,
                elX = lElX, elY = lElY, elZ = lElZ,
                hdX = lHdX, hdY = lHdY + 0.035f * s, hdZ = lHdZ + 0.035f * s
            )
            val pX = lHdX + 0.068f * s
            val pY = lHdY + 0.052f * s
            val pZ = lHdZ + 0.035f * s
            m.addOrientedBox(pX, pY, pZ, 0.135f * s, 0.052f * s, 0.038f * s, r = blBlackHiR, g = blBlackHiG, b = blBlackHiB)
            m.addOrientedBox(pX, pY + 0.032f * s, pZ, 0.088f * s, 0.018f * s, 0.028f * s, r = 0.14f, g = 0.86f, b = 0.98f, a = E)
            m.addOrientedBox(pX - 0.012f * s, pY - 0.022f * s, pZ, 0.095f * s, 0.016f * s, 0.042f * s, r = blGoldR, g = blGoldG, b = blGoldB)
            m.addOrientedCylinder(pX + 0.068f * s, pY + 0.004f * s, pZ, pX + 0.105f * s, pY + 0.004f * s, pZ, 0.017f * s, 0.015f * s, 8, r = STEEL_R, g = STEEL_G, b = STEEL_B)
        }
    }

    private fun buildAssaultTerminator(m: MeshAccumulator, useLightningClaws: Boolean = false) {
        val s = 1.18f
        val helmW_R = 0.90f; val helmW_G = 0.91f; val helmW_B = 0.94f
        val shieldFieldR = 0.88f; val shieldFieldG = 0.85f; val shieldFieldB = 0.78f
        val hammerGrnR = 0.16f; val hammerGrnG = 0.43f; val hammerGrnB = 0.29f
        val hammerGrnDkR = 0.10f; val hammerGrnDkG = 0.28f; val hammerGrnDkB = 0.19f

        // 1. Dark Ash-Grey Rocky Tabletop Base Plinth + Skull/Rock Detail (as in photo)
        m.addCylinder(0f, 0.002f, 0f, 0.22f, 0.205f, 0.024f, 14, 0.11f, 0.11f, 0.12f)
        m.addCylinder(0f, 0.024f, 0f, 0.195f, 0.190f, 0.010f, 14, 0.27f, 0.28f, 0.30f)
        m.addOrientedEllipsoid(0.09f, 0.036f, 0.07f, 0.026f, 0.022f, 0.024f, latSegs = 3, lonSegs = 6, r = 0.72f, g = 0.68f, b = 0.60f)
        m.addOrientedBox(-0.08f, 0.035f, -0.06f, 0.055f, 0.022f, 0.050f, rotYDeg = 25f, r = 0.21f, g = 0.23f, b = 0.20f)
        val by = 0.034f

        // 2. Heroic Wide Indomitus Legs (Cylindrical Blue Greaves, Steel Ankle Struts, White Ω, Crux Kneepads)
        for (side in floatArrayOf(-1f, 1f)) {
            val isLeft = side < 0f
            val footX = if (isLeft) 0.042f * s else -0.025f * s
            val footZ = side * 0.106f * s
            val yawDeg = if (isLeft) -12f else 12f

            // Wide Sabaton Boot
            m.addOrientedBox(footX, by + 0.018f * s, footZ, 0.140f * s, 0.036f * s, 0.096f * s, rotYDeg = yawDeg, r = IRON_R, g = IRON_G, b = IRON_B)
            m.addOrientedEllipsoid(footX + 0.018f * s, by + 0.030f * s, footZ, 0.078f * s, 0.046f * s, 0.056f * s, rotYDeg = yawDeg, phiEndDeg = 90f, latSegs = 4, lonSegs = 8, r = BLUE_R, g = BLUE_G, b = BLUE_B)

            // Thick Flared Indomitus Greave
            val kneeX = footX * 0.55f + 0.012f * s
            val kneeY = by + 0.205f * s
            val kneeZ = footZ * 0.90f
            m.addOrientedCylinder(footX, by + 0.044f * s, footZ, kneeX, kneeY, kneeZ, 0.072f * s, 0.058f * s, 10, r = BLUE_R, g = BLUE_G, b = BLUE_B)
            // Outer Steel Hydraulic Piston Strut
            m.addOrientedCylinder(footX - 0.01f * s, by + 0.05f * s, footZ + side * 0.064f * s, kneeX - 0.01f * s, kneeY - 0.02f * s, kneeZ + side * 0.056f * s, 0.012f * s, 0.010f * s, 6, r = STEEL_R, g = STEEL_G, b = STEEL_B)
            // White Omega (Ω) on lower shin front (matching photo!)
            m.addArcTube(footX + 0.056f * s, by + 0.115f * s, footZ, 0.018f * s, 0.018f * s, 0.0045f * s, rotXDeg = 90f, rotYDeg = 90f + yawDeg, startDeg = 145f, endDeg = 395f, arcSegs = 8, tubeSegs = 4, r = WHITE_R, g = WHITE_G, b = WHITE_B)

            // Heavy Dark-Trimmed Kneecap + White/Silver Skull-Cross Crux Badge
            m.addOrientedEllipsoid(kneeX + 0.040f * s, kneeY, kneeZ, 0.038f * s, 0.046f * s, 0.046f * s, rotYDeg = yawDeg, latSegs = 4, lonSegs = 8, r = IRON_R, g = IRON_G, b = IRON_B)
            m.addOrientedEllipsoid(kneeX + 0.046f * s, kneeY, kneeZ, 0.032f * s, 0.038f * s, 0.038f * s, rotYDeg = yawDeg, latSegs = 4, lonSegs = 8, r = BLUE_HI_R, g = BLUE_HI_G, b = BLUE_HI_B)
            m.addOrientedBox(kneeX + 0.072f * s, kneeY, kneeZ, 0.014f * s, 0.034f * s, 0.012f * s, rotYDeg = yawDeg, r = STEEL_R * 1.35f, g = STEEL_G * 1.35f, b = STEEL_B * 1.35f)
            m.addOrientedBox(kneeX + 0.072f * s, kneeY, kneeZ, 0.014f * s, 0.012f * s, 0.034f * s, rotYDeg = yawDeg, r = STEEL_R * 1.35f, g = STEEL_G * 1.35f, b = STEEL_B * 1.35f)
            m.addOrientedEllipsoid(kneeX + 0.078f * s, kneeY, kneeZ, 0.012f * s, 0.014f * s, 0.012f * s, latSegs = 3, lonSegs = 6, r = helmW_R, g = helmW_G, b = helmW_B)

            // Thigh Armor
            m.addOrientedCylinder(kneeX, kneeY + 0.01f * s, kneeZ, 0f, by + 0.32f * s, side * 0.076f * s, 0.056f * s, 0.064f * s, 10, r = BLUE_R, g = BLUE_G, b = BLUE_B)
        }

        // 3. Pelvis, Groin Plate, Ribbed Waist & Blue Hip Tassets
        m.addOrientedEllipsoid(0f, by + 0.315f * s, 0f, 0.088f * s, 0.062f * s, 0.112f * s, latSegs = 4, lonSegs = 8, r = IRON_R, g = IRON_G, b = IRON_B)
        m.addOrientedBox(0.082f * s, by + 0.295f * s, 0f, 0.036f * s, 0.092f * s, 0.072f * s, r = BLUE_R, g = BLUE_G, b = BLUE_B)
        m.addOrientedEllipsoid(0.102f * s, by + 0.305f * s, 0f, 0.014f * s, 0.016f * s, 0.014f * s, latSegs = 3, lonSegs = 6, r = helmW_R, g = helmW_G, b = helmW_B)
        m.addOrientedCylinder(0f, by + 0.325f * s, 0f, 0f, by + 0.42f * s, 0f, 0.084f * s, 0.098f * s, 10, r = IRON_R, g = IRON_G, b = IRON_B)
        // Angled Blue Hip Tassets
        m.addOrientedBox(0.02f * s, by + 0.335f * s, -0.108f * s, 0.095f * s, 0.095f * s, 0.030f * s, rotXDeg = -14f, r = BLUE_R, g = BLUE_G, b = BLUE_B)
        m.addOrientedBox(0.02f * s, by + 0.335f * s, 0.108f * s, 0.095f * s, 0.095f * s, 0.030f * s, rotXDeg = 14f, r = BLUE_R, g = BLUE_G, b = BLUE_B)

        // 4. Heavy Indomitus Chest Cuirass + Gold Winged Aquila + Heraldic Tilting Shield
        m.addOrientedEllipsoid(0.012f * s, by + 0.480f * s, 0f, 0.132f * s, 0.118f * s, 0.162f * s, latSegs = 6, lonSegs = 12, r = BLUE_R, g = BLUE_G, b = BLUE_B)
        // Gold Winged Chest Aquila
        m.addOrientedEllipsoid(0.142f * s, by + 0.495f * s, 0f, 0.022f * s, 0.024f * s, 0.020f * s, latSegs = 3, lonSegs = 6, r = GOLD_R, g = GOLD_G, b = GOLD_B)
        m.addOrientedBox(0.128f * s, by + 0.506f * s, -0.058f * s, 0.024f * s, 0.034f * s, 0.088f * s, rotXDeg = 20f, rotYDeg = 18f, r = GOLD_R, g = GOLD_G, b = GOLD_B)
        m.addOrientedBox(0.128f * s, by + 0.506f * s, 0.058f * s, 0.024f * s, 0.034f * s, 0.088f * s, rotXDeg = -20f, rotYDeg = -18f, r = GOLD_R, g = GOLD_G, b = GOLD_B)
        // Small Heraldic Tilting Shield on upper-left chest corner (matching photo!)
        m.addOrientedBox(0.122f * s, by + 0.548f * s, -0.105f * s, 0.018f * s, 0.062f * s, 0.050f * s, rotYDeg = 24f, r = GOLD_R, g = GOLD_G, b = GOLD_B)
        m.addOrientedBox(0.129f * s, by + 0.556f * s, -0.108f * s, 0.012f * s, 0.024f * s, 0.020f * s, rotYDeg = 24f, r = WAX_R, g = WAX_G, b = WAX_B)
        m.addOrientedBox(0.129f * s, by + 0.540f * s, -0.098f * s, 0.012f * s, 0.024f * s, 0.020f * s, rotYDeg = 24f, r = helmW_R, g = helmW_G, b = helmW_B)

        // 5. Towering Indomitus Cowl & Back Exhaust Block (placed cleanly behind & framing the head)
        m.addOrientedEllipsoid(-0.065f * s, by + 0.560f * s, 0f, 0.095f * s, 0.125f * s, 0.148f * s, phiEndDeg = 92f, latSegs = 5, lonSegs = 10, r = BLUE_HI_R, g = BLUE_HI_G, b = BLUE_HI_B)
        // Raised Blue Cowl Collar Arch framing behind the White Helmet
        m.addArcTube(0.010f * s, by + 0.635f * s, 0f, 0.088f * s, 0.098f * s, 0.022f * s, rotZDeg = 82f, startDeg = -95f, endDeg = 95f, arcSegs = 12, tubeSegs = 6, r = BLUE_HI_R, g = BLUE_HI_G, b = BLUE_HI_B)
        // Rear Terminator Power Block & Twin Exhaust Vents
        m.addOrientedBox(-0.115f * s, by + 0.525f * s, 0f, 0.115f * s, 0.215f * s, 0.185f * s, r = BLUE_DK_R, g = BLUE_DK_G, b = BLUE_DK_B)
        m.addOrientedBox(-0.165f * s, by + 0.600f * s, -0.056f * s, 0.045f * s, 0.062f * s, 0.052f * s, r = IRON_R, g = IRON_G, b = IRON_B)
        m.addOrientedBox(-0.165f * s, by + 0.600f * s, 0.056f * s, 0.045f * s, 0.062f * s, 0.052f * s, r = IRON_R, g = IRON_G, b = IRON_B)

        // 6. Authentic Pure WHITE Indomitus Terminator Helmet (prominent, iconic wedge snout, dark rebreather grille)
        val hx = 0.055f * s
        val hy = by + 0.585f * s
        val whiteHelmetR = 0.96f; val whiteHelmetG = 0.97f; val whiteHelmetB = 0.99f
        val whiteShadeR = 0.82f; val whiteShadeG = 0.84f; val whiteShadeB = 0.88f

        // White Cranium / Top Rounded Helmet Dome
        m.addOrientedEllipsoid(hx, hy + 0.022f * s, 0f, 0.076f * s, 0.068f * s, 0.066f * s, latSegs = 6, lonSegs = 12, r = whiteHelmetR, g = whiteHelmetG, b = whiteHelmetB)
        // Center Forehead Ridge running over top of cranium
        m.addOrientedBox(hx + 0.015f * s, hy + 0.086f * s, 0f, 0.072f * s, 0.016f * s, 0.016f * s, rotZDeg = -6f, r = whiteHelmetR, g = whiteHelmetG, b = whiteHelmetB)
        // Reinforced Brow Visor Rim overhang
        m.addOrientedBox(hx + 0.054f * s, hy + 0.038f * s, 0f, 0.034f * s, 0.018f * s, 0.088f * s, rotZDeg = -14f, r = whiteHelmetR, g = whiteHelmetG, b = whiteHelmetB)

        // Iconic Sloped White "Bulldog / Tusk" Snout Faceplate
        m.addOrientedBox(hx + 0.056f * s, hy - 0.008f * s, 0f, 0.050f * s, 0.052f * s, 0.076f * s, rotZDeg = -18f, r = whiteHelmetR, g = whiteHelmetG, b = whiteHelmetB)
        // Flaring White Cheek Plates
        m.addOrientedBox(hx + 0.038f * s, hy - 0.012f * s, -0.040f * s, 0.046f * s, 0.044f * s, 0.022f * s, rotZDeg = -14f, rotYDeg = -14f, r = whiteHelmetR, g = whiteHelmetG, b = whiteHelmetB)
        m.addOrientedBox(hx + 0.038f * s, hy - 0.012f * s, 0.040f * s, 0.046f * s, 0.044f * s, 0.022f * s, rotZDeg = -14f, rotYDeg = 14f, r = whiteHelmetR, g = whiteHelmetG, b = whiteHelmetB)

        // Gunmetal Iron Rebreather Grille & Steel Slits at front of snout
        m.addOrientedBox(hx + 0.080f * s, hy - 0.014f * s, 0f, 0.014f * s, 0.034f * s, 0.032f * s, rotZDeg = -18f, r = IRON_R, g = IRON_G, b = IRON_B)
        m.addOrientedBox(hx + 0.086f * s, hy - 0.014f * s, 0f, 0.008f * s, 0.026f * s, 0.020f * s, rotZDeg = -18f, r = STEEL_R, g = STEEL_G, b = STEEL_B)

        // Twin Cylindrical Cheek Filter Canisters / Vents
        m.addOrientedCylinder(hx + 0.044f * s, hy - 0.028f * s, -0.042f * s, hx + 0.044f * s, hy - 0.028f * s, -0.056f * s, 0.016f * s, 0.014f * s, 8, r = STEEL_R, g = STEEL_G, b = STEEL_B)
        m.addOrientedCylinder(hx + 0.044f * s, hy - 0.028f * s, 0.042f * s, hx + 0.044f * s, hy - 0.028f * s, 0.056f * s, 0.016f * s, 0.014f * s, 8, r = STEEL_R, g = STEEL_G, b = STEEL_B)

        // Sleek Miniature-Accurate Recessed Eye Sockets & Dark Visor Slits (matching photo, no glowing red distortion)
        m.addOrientedBox(hx + 0.058f * s, hy + 0.022f * s, -0.022f * s, 0.014f * s, 0.014f * s, 0.022f * s, rotXDeg = -10f, rotYDeg = 15f, r = 0.08f, g = 0.08f, b = 0.10f)
        m.addOrientedBox(hx + 0.058f * s, hy + 0.022f * s, 0.022f * s, 0.014f * s, 0.014f * s, 0.022f * s, rotXDeg = 10f, rotYDeg = -15f, r = 0.08f, g = 0.08f, b = 0.10f)
        m.addOrientedBox(hx + 0.063f * s, hy + 0.022f * s, -0.022f * s, 0.007f * s, 0.008f * s, 0.018f * s, rotXDeg = -10f, rotYDeg = 15f, r = 0.58f, g = 0.10f, b = 0.12f)
        m.addOrientedBox(hx + 0.063f * s, hy + 0.022f * s, 0.022f * s, 0.007f * s, 0.008f * s, 0.018f * s, rotXDeg = 10f, rotYDeg = -15f, r = 0.58f, g = 0.10f, b = 0.12f)

        // White Chin Collar & Neck Seal
        m.addOrientedBox(hx + 0.046f * s, hy - 0.040f * s, 0f, 0.034f * s, 0.020f * s, 0.046f * s, rotZDeg = -14f, r = whiteShadeR, g = whiteShadeG, b = whiteShadeB)
        m.addCylinder(hx - 0.01f * s, hy - 0.060f * s, 0f, 0.040f * s, 0.040f * s, 0.026f * s, 8, IRON_R, IRON_G, IRON_B)

        // 7. Massive Chunky Indomitus Shoulder Pauldrons (+Crux Terminatus on Right, White Ω + Purity Seal on Left)
        for (side in floatArrayOf(-1f, 1f)) {
            val pz = side * 0.188f * s
            val py = by + 0.555f * s
            m.addOrientedEllipsoid(0f, py, pz, 0.125f * s, 0.118f * s, 0.106f * s, rotXDeg = side * 12f, phiEndDeg = 112f, latSegs = 5, lonSegs = 12, r = BLUE_HI_R, g = BLUE_HI_G, b = BLUE_HI_B)
            // Heavy Raised Steel/Gold Border Trim
            m.addArcTube(0f, py - 0.032f * s, pz, 0.122f * s, 0.104f * s, 0.016f * s, rotXDeg = side * 12f, startDeg = 0f, endDeg = 360f, arcSegs = 14, tubeSegs = 5, r = BLUE_DK_R, g = BLUE_DK_G, b = BLUE_DK_B)
        }
        // Left Pauldron (-Z): White Omega (Ω) + Purity Seal
        val lpz = -0.280f * s
        val lpy = by + 0.562f * s
        m.addArcTube(0f, lpy + 0.004f * s, lpz, 0.034f * s, 0.034f * s, 0.0085f * s, rotXDeg = 90f, startDeg = 145f, endDeg = 395f, arcSegs = 10, tubeSegs = 4, r = WHITE_R, g = WHITE_G, b = WHITE_B)
        m.addOrientedBox(-0.030f * s, lpy - 0.018f * s, lpz, 0.022f * s, 0.010f * s, 0.014f * s, r = WHITE_R, g = WHITE_G, b = WHITE_B)
        m.addOrientedBox(0.030f * s, lpy - 0.018f * s, lpz, 0.022f * s, 0.010f * s, 0.014f * s, r = WHITE_R, g = WHITE_G, b = WHITE_B)
        m.addOrientedCylinder(0.098f * s, by + 0.515f * s, -0.215f * s, 0.116f * s, by + 0.515f * s, -0.222f * s, 0.018f * s, 0.016f * s, 8, r = WAX_R, g = WAX_G, b = WAX_B)
        m.addOrientedBox(0.106f * s, by + 0.460f * s, -0.220f * s, 0.008f * s, 0.075f * s, 0.022f * s, rotZDeg = -8f, r = PARCH_R, g = PARCH_G, b = PARCH_B)

        // Right Pauldron (+Z): Sculpted Silver-Bone Crux Terminatus (Cross + Skull Emblem, matching photo!)
        val rpz = 0.286f * s
        val rpy = by + 0.562f * s
        m.addOrientedBox(0f, rpy, rpz, 0.024f * s, 0.088f * s, 0.018f * s, r = helmW_R * 0.85f, g = helmW_G * 0.85f, b = helmW_B * 0.85f)
        m.addOrientedBox(0f, rpy + 0.008f * s, rpz, 0.086f * s, 0.024f * s, 0.018f * s, r = helmW_R * 0.85f, g = helmW_G * 0.85f, b = helmW_B * 0.85f)
        m.addOrientedEllipsoid(0f, rpy + 0.008f * s, rpz + 0.010f * s, 0.020f * s, 0.022f * s, 0.018f * s, latSegs = 3, lonSegs = 6, r = helmW_R, g = helmW_G, b = helmW_B)

        if (useLightningClaws) {
            // 8 & 9 (ALT): TWIN LIGHTNING CLAWS (Left & Right Armored Power Claw Gauntlets + Quad Razor Talons)
            val clawEnergyR = 0.34f; val clawEnergyG = 0.90f; val clawEnergyB = 1.00f
            for (side in floatArrayOf(-1f, 1f)) {
                val isLeft = side < 0f
                val elX = if (isLeft) 0.045f * s else 0.055f * s
                val elY = by + (if (isLeft) 0.420f else 0.435f) * s
                val elZ = side * 0.225f * s
                val hdX = if (isLeft) 0.165f * s else 0.185f * s
                val hdY = by + (if (isLeft) 0.460f else 0.480f) * s
                val hdZ = side * 0.212f * s

                buildMarineArm(
                    m, s,
                    shX = 0f, shY = by + 0.525f * s, shZ = side * 0.195f * s,
                    elX = elX, elY = elY, elZ = elZ,
                    hdX = hdX, hdY = hdY, hdZ = hdZ
                )

                val yawSplay = side * -12f
                val pitchUp = if (isLeft) 14f else 18f

                // Heavy Indomitus Power-Claw Forearm Casing + Knuckle Guard Collar
                m.addOrientedBox(
                    hdX - 0.015f * s, hdY, hdZ,
                    0.115f * s, 0.072f * s, 0.088f * s,
                    rotYDeg = yawSplay, rotZDeg = pitchUp,
                    r = BLUE_HI_R, g = BLUE_HI_G, b = BLUE_HI_B
                )
                m.addOrientedBox(
                    hdX + 0.036f * s, hdY + 0.008f * s, hdZ,
                    0.042f * s, 0.068f * s, 0.094f * s,
                    rotYDeg = yawSplay, rotZDeg = pitchUp,
                    r = IRON_R, g = IRON_G, b = IRON_B
                )
                m.addOrientedBox(
                    hdX - 0.042f * s, hdY + 0.004f * s, hdZ,
                    0.022f * s, 0.076f * s, 0.092f * s,
                    rotYDeg = yawSplay, rotZDeg = pitchUp,
                    r = GOLD_R, g = GOLD_G, b = GOLD_B
                )
                // Dorsal Glowing Plasma-Arc Power Cell Conduit on top of Gauntlet
                m.addOrientedBox(
                    hdX + 0.004f * s, hdY + 0.040f * s, hdZ,
                    0.068f * s, 0.022f * s, 0.058f * s,
                    rotYDeg = yawSplay, rotZDeg = pitchUp,
                    r = clawEnergyR, g = clawEnergyG, b = clawEnergyB, a = E
                )

                // 4 Parallel Curved Terminator Lightning Claw Blades extending forward
                val bladeZOffsets = floatArrayOf(-0.032f, -0.011f, 0.011f, 0.032f)
                val bladeLengths = floatArrayOf(0.185f, 0.215f, 0.215f, 0.185f)
                for (bIdx in bladeZOffsets.indices) {
                    val bz = hdZ + bladeZOffsets[bIdx] * s
                    val bLen = bladeLengths[bIdx] * s
                    val rootX = hdX + 0.048f * s
                    val rootY = hdY + 0.012f * s
                    val midX = rootX + bLen * 0.56f
                    val midY = rootY + 0.020f * s
                    val tipX = rootX + bLen
                    val tipY = rootY - 0.024f * s

                    // Steel metallic blade spine
                    m.addOrientedCylinder(
                        rootX, rootY, bz,
                        midX, midY, bz + side * 0.006f * s,
                        0.011f * s, 0.0085f * s, 6,
                        r = STEEL_R * 1.2f, g = STEEL_G * 1.2f, b = STEEL_B * 1.25f
                    )
                    // Razor tapered glowing electric-cyan talon tip
                    m.addOrientedCylinder(
                        midX, midY, bz + side * 0.006f * s,
                        tipX, tipY, bz + side * 0.014f * s,
                        0.0085f * s, 0.0018f * s, 6,
                        r = clawEnergyR, g = clawEnergyG, b = clawEnergyB, a = E
                    )
                    // Under-edge energy corona fin
                    m.addOrientedBox(
                        rootX + bLen * 0.44f, rootY + 0.004f * s, bz + side * 0.004f * s,
                        bLen * 0.72f, 0.014f * s, 0.005f * s,
                        rotYDeg = yawSplay, rotZDeg = 6f,
                        r = clawEnergyR, g = clawEnergyG, b = clawEnergyB, a = E
                    )
                }
            }
        } else {
            // 8. Left Arm (-Z) + Authentic Faceted Hexagonal STORM SHIELD (Gold Frame + White Field + Steel Cross & Skull)
            buildMarineArm(
                m, s,
                shX = 0f, shY = by + 0.525f * s, shZ = -0.195f * s,
                elX = 0.025f * s, elY = by + 0.415f * s, elZ = -0.225f * s,
                hdX = 0.115f * s, hdY = by + 0.405f * s, hdZ = -0.230f * s
            )
            val scx = 0.135f * s
            val scy = by + 0.415f * s
            val scz = -0.268f * s
            val shRotY = 38f // +38° around Y rotates shield face (+X) toward forward-left (+X, -Z)
            val shRad = Math.toRadians(shRotY.toDouble())
            val shCos = kotlin.math.cos(shRad).toFloat()
            val shSin = kotlin.math.sin(shRad).toFloat()
            fun shieldBox(lx: Float, ly: Float, lz: Float, sx: Float, sy: Float, sz: Float, rotXDeg: Float = 0f, r: Float, g: Float, b: Float) {
                val wx = scx + lx * shCos + lz * shSin
                val wy = scy + ly
                val wz = scz - lx * shSin + lz * shCos
                m.addOrientedBox(wx, wy, wz, sx, sy, sz, rotXDeg = rotXDeg, rotYDeg = shRotY, r = r, g = g, b = b)
            }
            // Hexagonal / Kite Shield White Field
            shieldBox(0f, 0f, 0f, 0.042f * s, 0.230f * s, 0.210f * s, r = shieldFieldR, g = shieldFieldG, b = shieldFieldB)
            shieldBox(0f, 0.112f * s, 0f, 0.042f * s, 0.145f * s, 0.145f * s, rotXDeg = 45f, r = shieldFieldR, g = shieldFieldG, b = shieldFieldB)
            shieldBox(0f, -0.112f * s, 0f, 0.042f * s, 0.145f * s, 0.145f * s, rotXDeg = 45f, r = shieldFieldR, g = shieldFieldG, b = shieldFieldB)
            // Thick Gold 6-Sided Kite Outer Perimeter Frame
            shieldBox(0.004f * s, 0f, -0.102f * s, 0.050f * s, 0.238f * s, 0.026f * s, r = GOLD_R, g = GOLD_G, b = GOLD_B)
            shieldBox(0.004f * s, 0f, 0.102f * s, 0.050f * s, 0.238f * s, 0.026f * s, r = GOLD_R, g = GOLD_G, b = GOLD_B)
            shieldBox(0.004f * s, 0.162f * s, -0.052f * s, 0.050f * s, 0.026f * s, 0.140f * s, rotXDeg = -45f, r = GOLD_R, g = GOLD_G, b = GOLD_B)
            shieldBox(0.004f * s, 0.162f * s, 0.052f * s, 0.050f * s, 0.026f * s, 0.140f * s, rotXDeg = 45f, r = GOLD_R, g = GOLD_G, b = GOLD_B)
            shieldBox(0.004f * s, -0.162f * s, -0.052f * s, 0.050f * s, 0.026f * s, 0.140f * s, rotXDeg = 45f, r = GOLD_R, g = GOLD_G, b = GOLD_B)
            shieldBox(0.004f * s, -0.162f * s, 0.052f * s, 0.050f * s, 0.026f * s, 0.140f * s, rotXDeg = -45f, r = GOLD_R, g = GOLD_G, b = GOLD_B)
            // Dark Steel/Silver Imperial Cross + Center Skull Boss flush on White Shield Face
            shieldBox(0.024f * s, 0f, 0f, 0.022f * s, 0.295f * s, 0.036f * s, r = STEEL_R * 0.72f, g = STEEL_G * 0.72f, b = STEEL_B * 0.72f)
            shieldBox(0.024f * s, 0.024f * s, 0f, 0.022f * s, 0.036f * s, 0.180f * s, r = STEEL_R * 0.72f, g = STEEL_G * 0.72f, b = STEEL_B * 0.72f)
            m.addOrientedEllipsoid(
                scx + 0.034f * s * shCos,
                scy + 0.024f * s,
                scz - 0.034f * s * shSin,
                0.024f * s, 0.028f * s, 0.024f * s,
                rotYDeg = shRotY, latSegs = 3, lonSegs = 6,
                r = STEEL_R * 1.25f, g = STEEL_G * 1.25f, b = STEEL_B * 1.25f
            )

            // 9. Right Arm (+Z) + Heavy FOREST-GREEN THUNDER HAMMER (matching photo!)
            buildMarineArm(
                m, s,
                shX = 0f, shY = by + 0.525f * s, shZ = 0.195f * s,
                elX = 0.035f * s, elY = by + 0.425f * s, elZ = 0.235f * s,
                hdX = 0.150f * s, hdY = by + 0.435f * s, hdZ = 0.220f * s
            )
            // Hammer Haft angled heroically upward-forward (+32° pitch)
            val hBaseX = 0.105f * s; val hBaseY = by + 0.340f * s; val hBaseZ = 0.225f * s
            val hTopX = 0.255f * s; val hTopY = by + 0.625f * s; val hTopZ = 0.215f * s
            m.addOrientedCylinder(hBaseX, hBaseY, hBaseZ, hTopX, hTopY, hTopZ, 0.017f * s, 0.018f * s, 8, r = IRON_R, g = IRON_G, b = IRON_B)
            // Gold pommel cap at bottom of haft
            m.addOrientedEllipsoid(hBaseX, hBaseY, hBaseZ, 0.024f * s, 0.024f * s, 0.024f * s, latSegs = 3, lonSegs = 6, r = GOLD_R, g = GOLD_G, b = GOLD_B)
            // Forest-Green Double-Faced Thunder Hammer Head + Dark Iron Collar + Steel Striking Faces
            val hHeadX = 0.240f * s; val hHeadY = by + 0.595f * s; val hHeadZ = 0.215f * s
            val hHeadRotZ = -28f
            val hRad = Math.toRadians(hHeadRotZ.toDouble())
            val hCos = kotlin.math.cos(hRad).toFloat()
            val hSin = kotlin.math.sin(hRad).toFloat()
            m.addOrientedBox(hHeadX, hHeadY, hHeadZ, 0.175f * s, 0.098f * s, 0.098f * s, rotZDeg = hHeadRotZ, r = hammerGrnR, g = hammerGrnG, b = hammerGrnB)
            m.addOrientedBox(hHeadX, hHeadY, hHeadZ, 0.068f * s, 0.108f * s, 0.106f * s, rotZDeg = hHeadRotZ, r = hammerGrnDkR, g = hammerGrnDkG, b = hammerGrnDkB)
            m.addOrientedBox(hHeadX + 0.092f * s * hCos, hHeadY + 0.092f * s * hSin, hHeadZ, 0.026f * s, 0.090f * s, 0.090f * s, rotZDeg = hHeadRotZ, r = STEEL_R, g = STEEL_G, b = STEEL_B)
            m.addOrientedBox(hHeadX - 0.092f * s * hCos, hHeadY - 0.092f * s * hSin, hHeadZ, 0.026f * s, 0.090f * s, 0.090f * s, rotZDeg = hHeadRotZ, r = STEEL_R, g = STEEL_G, b = STEEL_B)
            // Crimson Purity Seal + Parchment ribbon fluttering off hammer collar
            m.addOrientedCylinder(hHeadX - 0.01f * s, hHeadY - 0.055f * s, hHeadZ + 0.045f * s, hHeadX - 0.01f * s, hHeadY - 0.055f * s, hHeadZ + 0.058f * s, 0.015f * s, 0.013f * s, 8, r = WAX_R, g = WAX_G, b = WAX_B)
            m.addOrientedBox(hHeadX - 0.015f * s, hHeadY - 0.105f * s, hHeadZ + 0.054f * s, 0.018f * s, 0.068f * s, 0.006f * s, rotZDeg = -10f, r = PARCH_R, g = PARCH_G, b = PARCH_B)
        }
    }

    private fun buildChaosTerminator(m: MeshAccumulator) {
        val s = 1.18f
        val blBlackR = 0.08f; val blBlackG = 0.09f; val blBlackB = 0.11f
        val blBlackHiR = 0.14f; val blBlackHiG = 0.15f; val blBlackHiB = 0.18f
        val blGoldR = 0.86f; val blGoldG = 0.66f; val blGoldB = 0.25f
        val blBrassR = 0.74f; val blBrassG = 0.54f; val blBrassB = 0.24f
        val boneR = 0.84f; val boneG = 0.78f; val boneB = 0.60f
        val eyeR = 0.95f; val eyeG = 0.12f; val eyeB = 0.12f

        // 1. Dark Ash-Grey Rocky Tabletop Base Plinth (40mm)
        m.addCylinder(0f, 0.002f, 0f, 0.22f, 0.205f, 0.024f, 14, 0.11f, 0.11f, 0.12f)
        m.addCylinder(0f, 0.024f, 0f, 0.195f, 0.190f, 0.010f, 14, 0.27f, 0.28f, 0.30f)
        m.addOrientedEllipsoid(0.09f, 0.036f, 0.07f, 0.026f, 0.022f, 0.024f, latSegs = 3, lonSegs = 6, r = boneR, g = boneG, b = boneB)
        val by = 0.034f

        // 2. Heavy Chaos Terminator Greaves & Boots (Black with Retributor Gold trim)
        for (side in floatArrayOf(-1f, 1f)) {
            val isLeft = side < 0f
            val footX = if (isLeft) 0.038f * s else -0.022f * s
            val footZ = side * 0.106f * s
            val yawDeg = if (isLeft) -12f else 14f

            // Sabaton Boot with gold toe rim
            m.addOrientedBox(footX, by + 0.018f * s, footZ, 0.140f * s, 0.036f * s, 0.096f * s, rotYDeg = yawDeg, r = IRON_R, g = IRON_G, b = IRON_B)
            m.addOrientedBox(footX + 0.052f * s, by + 0.024f * s, footZ, 0.042f * s, 0.024f * s, 0.082f * s, rotYDeg = yawDeg, r = blGoldR, g = blGoldG, b = blGoldB)

            // Heavy Indomitus/Chaos Greaves
            val kneeX = footX * 0.55f + 0.012f * s
            val kneeY = by + 0.205f * s
            val kneeZ = footZ * 0.90f
            m.addOrientedCylinder(footX, by + 0.044f * s, footZ, kneeX, kneeY, kneeZ, 0.072f * s, 0.058f * s, 10, r = blBlackR, g = blBlackG, b = blBlackB)
            // Gold Chevron / Arrow Shin Trim
            m.addOrientedBox(footX + 0.048f * s, by + 0.115f * s, footZ, 0.014f * s, 0.080f * s, 0.016f * s, rotYDeg = yawDeg, r = blGoldR, g = blGoldG, b = blGoldB)

            // Spiked Chaos Kneepad with Horned Daemon Skull motif
            m.addOrientedEllipsoid(kneeX + 0.042f * s, kneeY, kneeZ, 0.038f * s, 0.042f * s, 0.042f * s, rotYDeg = yawDeg, latSegs = 4, lonSegs = 8, r = blGoldR, g = blGoldG, b = blGoldB)
            m.addOrientedCylinder(kneeX + 0.045f * s, kneeY + 0.012f * s, kneeZ - 0.016f * s, kneeX + 0.058f * s, kneeY + 0.042f * s, kneeZ - 0.028f * s, 0.008f * s, 0.002f * s, 6, r = boneR, g = boneG, b = boneB)
            m.addOrientedCylinder(kneeX + 0.045f * s, kneeY + 0.012f * s, kneeZ + 0.016f * s, kneeX + 0.058f * s, kneeY + 0.042f * s, kneeZ + 0.028f * s, 0.008f * s, 0.002f * s, 6, r = boneR, g = boneG, b = boneB)

            // Thigh Armor
            m.addOrientedCylinder(kneeX, kneeY + 0.01f * s, kneeZ, 0f, by + 0.32f * s, side * 0.076f * s, 0.056f * s, 0.064f * s, 10, r = blBlackR, g = blBlackG, b = blBlackB)
        }

        // 3. Pelvis, Groin Plate & Hanging Chaos Chainmail / Spiked Tassets
        m.addOrientedEllipsoid(0f, by + 0.315f * s, 0f, 0.088f * s, 0.062f * s, 0.112f * s, latSegs = 4, lonSegs = 8, r = IRON_R, g = IRON_G, b = IRON_B)
        m.addOrientedBox(0.082f * s, by + 0.285f * s, 0f, 0.024f * s, 0.125f * s, 0.065f * s, r = blBlackR, g = blBlackG, b = blBlackB)
        m.addOrientedBox(0.088f * s, by + 0.285f * s, 0f, 0.016f * s, 0.110f * s, 0.016f * s, r = blGoldR, g = blGoldG, b = blGoldB)
        m.addOrientedCylinder(0f, by + 0.325f * s, 0f, 0f, by + 0.42f * s, 0f, 0.084f * s, 0.098f * s, 10, r = IRON_R, g = IRON_G, b = IRON_B)

        // 4. Massive Terminator Carapace & Arched Cowl (Black with Gold trim)
        m.addOrientedEllipsoid(0.012f * s, by + 0.485f * s, 0f, 0.138f * s, 0.124f * s, 0.168f * s, latSegs = 6, lonSegs = 12, r = blBlackR, g = blBlackG, b = blBlackB)
        // High Arched Cowl hood framing head
        m.addOrientedBox(0.02f * s, by + 0.635f * s, 0f, 0.145f * s, 0.060f * s, 0.165f * s, r = blBlackR, g = blBlackG, b = blBlackB)
        m.addOrientedBox(0.095f * s, by + 0.640f * s, 0f, 0.015f * s, 0.055f * s, 0.155f * s, r = blGoldR, g = blGoldG, b = blGoldB)
        // Gold 8-Pointed Chaos Star / Eye of Horus motif on chest
        m.addOrientedEllipsoid(0.142f * s, by + 0.495f * s, 0f, 0.022f * s, 0.024f * s, 0.020f * s, latSegs = 3, lonSegs = 6, r = blGoldR, g = blGoldG, b = blGoldB)
        m.addOrientedBox(0.138f * s, by + 0.495f * s, 0f, 0.012f * s, 0.070f * s, 0.014f * s, r = blGoldR, g = blGoldG, b = blGoldB)
        m.addOrientedBox(0.138f * s, by + 0.495f * s, 0f, 0.012f * s, 0.014f * s, 0.070f * s, r = blGoldR, g = blGoldG, b = blGoldB)

        // 5. Back Exhaust Vents & Trophy Spikes
        for (side in floatArrayOf(-1f, 1f)) {
            val exZ = side * 0.115f * s
            m.addOrientedCylinder(-0.06f * s, by + 0.52f * s, exZ, -0.11f * s, by + 0.66f * s, exZ, 0.034f * s, 0.030f * s, 8, r = blBrassR, g = blBrassG, b = blBrassB)
            m.addOrientedCylinder(-0.11f * s, by + 0.65f * s, exZ, -0.12f * s, by + 0.68f * s, exZ, 0.036f * s, 0.034f * s, 8, r = blGoldR, g = blGoldG, b = blGoldB)
            // Trophy Spike with Skull on top of Carapace
            val spkZ = side * 0.065f * s
            m.addOrientedCylinder(-0.02f * s, by + 0.64f * s, spkZ, -0.02f * s, by + 0.82f * s, spkZ, 0.009f * s, 0.003f * s, 6, r = STEEL_R, g = STEEL_G, b = STEEL_B)
            m.addOrientedEllipsoid(-0.02f * s, by + 0.77f * s, spkZ, 0.018f * s, 0.022f * s, 0.018f * s, latSegs = 3, lonSegs = 6, r = boneR, g = boneG, b = boneB)
        }

        // 6. Chaos Tusker Helmet inside Cowl with Curved Ivory Tusks & Glowing Crimson Eye Lenses
        val hX = 0.065f * s
        val hY = by + 0.575f * s
        m.addOrientedEllipsoid(hX, hY, 0f, 0.068f * s, 0.065f * s, 0.064f * s, latSegs = 5, lonSegs = 10, r = blBlackHiR, g = blBlackHiG, b = blBlackHiB)
        m.addOrientedBox(hX + 0.038f * s, hY - 0.012f * s, 0f, 0.040f * s, 0.038f * s, 0.045f * s, r = blGoldR, g = blGoldG, b = blGoldB)
        // Red glowing visor slit
        m.addOrientedBox(hX + 0.058f * s, hY + 0.008f * s, 0f, 0.012f * s, 0.012f * s, 0.042f * s, r = eyeR, g = eyeG, b = eyeB, a = E)
        // Twin Curving Ivory Tusks projecting forward and curving down
        for (side in floatArrayOf(-1f, 1f)) {
            val tZ = side * 0.030f * s
            m.addOrientedCylinder(hX + 0.035f * s, hY - 0.015f * s, tZ, hX + 0.085f * s, hY - 0.048f * s, side * 0.042f * s, 0.011f * s, 0.007f * s, 6, r = boneR, g = boneG, b = boneB)
            m.addOrientedCylinder(hX + 0.085f * s, hY - 0.048f * s, side * 0.042f * s, hX + 0.105f * s, hY - 0.082f * s, side * 0.045f * s, 0.007f * s, 0.002f * s, 6, r = boneR, g = boneG, b = boneB)
        }

        // 7. Giant Two-Tiered Chaos Pauldrons
        for (side in floatArrayOf(-1f, 1f)) {
            val pZ = side * 0.195f * s
            val pY = by + 0.585f * s
            m.addOrientedEllipsoid(0.015f * s, pY, pZ, 0.115f * s, 0.085f * s, 0.078f * s, latSegs = 5, lonSegs = 10, r = blBlackR, g = blBlackG, b = blBlackB)
            // Gold Spiked Flange Rim
            m.addArcTube(0.015f * s, pY, pZ, 0.088f * s, 0.088f * s, 0.018f * s, rotYDeg = 90f, startDeg = -70f, endDeg = 70f, arcSegs = 8, tubeSegs = 4, r = blGoldR, g = blGoldG, b = blGoldB)
            // Gold Chaos Spikes on pauldron trim
            m.addOrientedCylinder(0.015f * s, pY + 0.080f * s, pZ + side * 0.035f * s, 0.015f * s, pY + 0.125f * s, pZ + side * 0.055f * s, 0.010f * s, 0.002f * s, 6, r = blGoldR, g = blGoldG, b = blGoldB)
        }

        // 8. LEFT ARM (-Z): COMBI-BOLTER (Ranged Weapon: 24" A2 BS3+ S5 AP-1 D1 Rapid Fire 2)
        val lElX = 0.075f * s; val lElY = by + 0.450f * s; val lElZ = -0.190f * s
        val lHdX = 0.185f * s; val lHdY = by + 0.420f * s; val lHdZ = -0.125f * s
        m.addOrientedCylinder(0f, by + 0.560f * s, -0.165f * s, lElX, lElY, lElZ, 0.052f * s, 0.046f * s, 8, r = blBlackR, g = blBlackG, b = blBlackB)
        m.addOrientedCylinder(lElX, lElY, lElZ, lHdX, lHdY, lHdZ, 0.046f * s, 0.054f * s, 8, r = blBlackHiR, g = blBlackHiG, b = blBlackHiB)
        m.addOrientedEllipsoid(lHdX, lHdY, lHdZ, 0.042f * s, 0.042f * s, 0.040f * s, latSegs = 3, lonSegs = 6, r = blGoldR, g = blGoldG, b = blGoldB)

        // Combi-bolter Body & Twin Barrels (held aiming forward +X)
        val cbX = lHdX + 0.075f * s
        val cbY = lHdY + 0.010f * s
        val cbZ = lHdZ
        // Heavy Receiver (Abaddon Black / Gunmetal)
        m.addOrientedBox(cbX, cbY, cbZ, 0.195f * s, 0.085f * s, 0.072f * s, r = 0.14f, g = 0.15f, b = 0.18f)
        // Gold Chaos Trim on casing top
        m.addOrientedBox(cbX, cbY + 0.046f * s, cbZ, 0.170f * s, 0.018f * s, 0.065f * s, r = blGoldR, g = blGoldG, b = blGoldB)
        // Dual Box Magazines underneath
        m.addOrientedBox(cbX - 0.010f * s, cbY - 0.065f * s, cbZ - 0.018f * s, 0.062f * s, 0.075f * s, 0.024f * s, r = IRON_R * 1.2f, g = IRON_G * 1.2f, b = IRON_B * 1.2f)
        m.addOrientedBox(cbX - 0.010f * s, cbY - 0.065f * s, cbZ + 0.018f * s, 0.062f * s, 0.075f * s, 0.024f * s, r = IRON_R * 1.2f, g = IRON_G * 1.2f, b = IRON_B * 1.2f)
        // Twin Heavy Bolter Barrels (Side-by-side, Combi-bolter!)
        for (bSide in floatArrayOf(-1f, 1f)) {
            val bZ = cbZ + bSide * 0.018f * s
            m.addOrientedCylinder(cbX + 0.090f * s, cbY + 0.008f * s, bZ, cbX + 0.185f * s, cbY + 0.008f * s, bZ, 0.018f * s, 0.016f * s, 8, r = STEEL_R, g = STEEL_G, b = STEEL_B)
            // Drilled dark muzzle opening
            m.addOrientedCylinder(cbX + 0.180f * s, cbY + 0.008f * s, bZ, cbX + 0.192f * s, cbY + 0.008f * s, bZ, 0.009f * s, 0.009f * s, 6, r = 0.03f, g = 0.03f, b = 0.04f)
        }

        // 9. RIGHT ARM (+Z): ACCURSED WEAPON (Melee Weapon: Melee A4 WS3+ S5 AP-2 D1 Power Daemon Axe)
        val rElX = 0.085f * s; val rElY = by + 0.520f * s; val rElZ = 0.205f * s
        val rHdX = 0.165f * s; val rHdY = by + 0.640f * s; val rHdZ = 0.185f * s
        m.addOrientedCylinder(0f, by + 0.560f * s, 0.165f * s, rElX, rElY, rElZ, 0.052f * s, 0.046f * s, 8, r = blBlackR, g = blBlackG, b = blBlackB)
        m.addOrientedCylinder(rElX, rElY, rElZ, rHdX, rHdY, rHdZ, 0.046f * s, 0.054f * s, 8, r = blBlackHiR, g = blBlackHiG, b = blBlackHiB)
        m.addOrientedEllipsoid(rHdX, rHdY, rHdZ, 0.042f * s, 0.042f * s, 0.040f * s, latSegs = 3, lonSegs = 6, r = blGoldR, g = blGoldG, b = blGoldB)

        // Accursed Weapon: Spiked Daemon Axe Shaft & Blade held ready
        val axeHaftBottomX = rHdX - 0.080f * s
        val axeHaftBottomY = rHdY - 0.220f * s
        val axeHaftBottomZ = rHdZ + 0.030f * s
        val axeHaftTopX = rHdX + 0.100f * s
        val axeHaftTopY = rHdY + 0.320f * s
        val axeHaftTopZ = rHdZ - 0.035f * s
        // Metal/Leather wrapped shaft
        m.addOrientedCylinder(axeHaftBottomX, axeHaftBottomY, axeHaftBottomZ, axeHaftTopX, axeHaftTopY, axeHaftTopZ, 0.016f * s, 0.014f * s, 8, r = IRON_R * 1.5f, g = IRON_G * 1.5f, b = IRON_B * 1.5f)
        // Spiked brass pommel at bottom
        m.addOrientedCylinder(axeHaftBottomX, axeHaftBottomY, axeHaftBottomZ, axeHaftBottomX - 0.020f * s, axeHaftBottomY - 0.045f * s, axeHaftBottomZ, 0.018f * s, 0.003f * s, 6, r = blBrassR, g = blBrassG, b = blBrassB)
        // Ornate Daemon Axe Socket Head at top
        val aHeadX = axeHaftTopX - 0.020f * s
        val aHeadY = axeHaftTopY - 0.050f * s
        val aHeadZ = axeHaftTopZ
        m.addOrientedEllipsoid(aHeadX, aHeadY, aHeadZ, 0.032f * s, 0.045f * s, 0.028f * s, latSegs = 3, lonSegs = 6, r = blGoldR, g = blGoldG, b = blGoldB)
        // Jagged Accursed Axe Blade facing forward/outward (+X)
        val bladeX = aHeadX + 0.082f * s
        val bladeY = aHeadY + 0.015f * s
        val bladeZ = aHeadZ
        // Core steel blade wedge
        m.addOrientedBox(bladeX, bladeY, bladeZ, 0.145f * s, 0.170f * s, 0.018f * s, rotZDeg = 15f, r = STEEL_R, g = STEEL_G, b = STEEL_B)
        // Crimson glowing power edge (a = E emissive)
        m.addOrientedBox(bladeX + 0.055f * s, bladeY, bladeZ, 0.035f * s, 0.185f * s, 0.014f * s, rotZDeg = 15f, r = 0.92f, g = 0.22f, b = 0.15f, a = E)
        // Rear barbed spike hook on reverse side of axe
        m.addOrientedCylinder(aHeadX - 0.025f * s, aHeadY, aHeadZ, aHeadX - 0.085f * s, aHeadY + 0.025f * s, aHeadZ, 0.015f * s, 0.003f * s, 6, r = STEEL_R, g = STEEL_G, b = STEEL_B)
    }

    private fun buildPrimarisUltramarine(m: MeshAccumulator, archetype: UnitArchetype) {
        val s = if (archetype == UnitArchetype.CAPTAIN) 1.15f else 1.0f
        val isTerm = false
        val isCap = archetype == UnitArchetype.CAPTAIN

        // 1. Compact Scenic Battle Plinth under the miniature's boots
        val plinthR = if (isCap) 0.24f else 0.17f * s
        m.addCylinder(0f, 0.002f, 0f, plinthR, plinthR * 0.94f, 0.028f, 12, 0.14f, 0.11f, 0.10f)
        m.addOrientedEllipsoid(0.04f * s, 0.025f, -0.04f * s, 0.08f * s, 0.024f, 0.07f * s, latSegs = 3, lonSegs = 6, phiEndDeg = 90f, r = 0.22f, g = 0.16f, b = 0.14f)
        m.addOrientedBox(-0.07f * s, 0.032f, 0.06f * s, 0.05f * s, 0.030f, 0.06f * s, rotYDeg = 28f, r = 0.26f, g = 0.20f, b = 0.17f)

        val baseY = 0.030f

        // 2. Heroic Wide Stance Legs: Flared MK X Greaves, Sabatons, Gold Knee Poleyns & Thighs
        // Left Leg (-Z, stepped slightly forward +X)
        buildMarineLeg(m, s, baseY, footX = 0.042f * s, footZ = -0.088f * s, yawDeg = -10f, isLeft = true, isTerm = isTerm)
        // Right Leg (+Z, braced back)
        buildMarineLeg(m, s, baseY, footX = -0.025f * s, footZ = 0.090f * s, yawDeg = 12f, isLeft = false, isTerm = isTerm)

        // 3. Ribbed Dark Undersuit Pelvis / Waist + Armored Belt + Gold Buckle + Hanging Reliquary
        m.addOrientedEllipsoid(0f, baseY + 0.305f * s, 0f, 0.076f * s, 0.058f * s, 0.098f * s, latSegs = 4, lonSegs = 8, r = IRON_R, g = IRON_G, b = IRON_B)
        // Waist abdomen
        m.addOrientedCylinder(0f, baseY + 0.31f * s, 0f, 0f, baseY + 0.40f * s, 0f, 0.072f * s, 0.084f * s, 10, r = IRON_R, g = IRON_G, b = IRON_B)
        // Segmented Belt + side pouches
        m.addCylinder(0f, baseY + 0.335f * s, 0f, 0.082f * s, 0.084f * s, 0.034f * s, 10, 0.18f, 0.14f, 0.12f)
        m.addOrientedBox(0.084f * s, baseY + 0.352f * s, 0f, 0.026f * s, 0.036f * s, 0.046f * s, r = GOLD_R, g = GOLD_G, b = GOLD_B)
        m.addOrientedBox(0.01f * s, baseY + 0.350f * s, 0.092f * s, 0.050f * s, 0.046f * s, 0.032f * s, r = 0.16f, g = 0.12f, b = 0.10f)
        // Hanging Reliquary Shrine on front-left hip (as in photo)
        m.addOrientedBox(0.080f * s, baseY + 0.278f * s, -0.042f * s, 0.026f * s, 0.072f * s, 0.044f * s, rotZDeg = -8f, r = IRON_R, g = IRON_G, b = IRON_B)
        m.addOrientedBox(0.092f * s, baseY + 0.285f * s, -0.042f * s, 0.012f * s, 0.045f * s, 0.030f * s, rotZDeg = -8f, r = GOLD_R, g = GOLD_G, b = GOLD_B)
        m.addOrientedBox(0.074f * s, baseY + 0.222f * s, -0.044f * s, 0.008f * s, 0.048f * s, 0.024f * s, rotZDeg = -10f, r = PARCH_R, g = PARCH_G, b = PARCH_B)

        // 4. Sculpted Chest Cuirass + Raised Gorget Collar + Imperial Gold Winged Aquila
        val chestR = if (isTerm) 0.122f * s else 0.104f * s
        val chestW = if (isTerm) 0.152f * s else 0.132f * s
        m.addOrientedEllipsoid(
            0.012f * s, baseY + 0.455f * s, 0f,
            chestR, 0.105f * s, chestW,
            latSegs = 6, lonSegs = 10,
            r = BLUE_R, g = BLUE_G, b = BLUE_B
        )
        // Upper chest armor shelf + raised collar gorget
        m.addArcTube(
            0.012f * s, baseY + 0.542f * s, 0f,
            0.078f * s, 0.088f * s, 0.020f * s,
            startDeg = -75f, endDeg = 75f, arcSegs = 8, tubeSegs = 5,
            r = BLUE_HI_R, g = BLUE_HI_G, b = BLUE_HI_B
        )
        if (isTerm) {
            // Heavy Terminator Hooded Top Carapace
            m.addOrientedEllipsoid(
                -0.01f * s, baseY + 0.56f * s, 0f,
                0.125f * s, 0.115f * s, 0.145f * s,
                phiEndDeg = 80f, latSegs = 4, lonSegs = 10,
                r = BLUE_HI_R, g = BLUE_HI_G, b = BLUE_HI_B
            )
        }
        // Gold Winged Chest Aquila + Center Skull (wings sweep upward and wrap back around cuirass)
        m.addOrientedEllipsoid(0.115f * s, baseY + 0.472f * s, 0f, 0.020f * s, 0.022f * s, 0.018f * s, latSegs = 3, lonSegs = 6, r = GOLD_R, g = GOLD_G, b = GOLD_B)
        m.addOrientedBox(0.105f * s, baseY + 0.484f * s, -0.048f * s, 0.022f * s, 0.032f * s, 0.072f * s, rotXDeg = 20f, rotYDeg = 18f, r = GOLD_R, g = GOLD_G, b = GOLD_B)
        m.addOrientedBox(0.105f * s, baseY + 0.484f * s, 0.048f * s, 0.022f * s, 0.032f * s, 0.072f * s, rotXDeg = -20f, rotYDeg = -18f, r = GOLD_R, g = GOLD_G, b = GOLD_B)
        m.addOrientedBox(0.095f * s, baseY + 0.466f * s, -0.044f * s, 0.018f * s, 0.018f * s, 0.056f * s, rotXDeg = 14f, rotYDeg = 18f, r = GOLD_DK_R, g = GOLD_DK_G, b = GOLD_DK_B)
        m.addOrientedBox(0.095f * s, baseY + 0.466f * s, 0.044f * s, 0.018f * s, 0.018f * s, 0.056f * s, rotXDeg = -14f, rotYDeg = -18f, r = GOLD_DK_R, g = GOLD_DK_G, b = GOLD_DK_B)

        // 5. Massive Domed Shoulder Pauldrons + Gold Trim + White Omega (Left) + Purity Seal
        buildPauldron(m, s, cy = baseY + 0.500f * s, cz = -0.150f * s, isLeft = true, hasOmega = true)
        buildPauldron(m, s, cy = baseY + 0.500f * s, cz = 0.150f * s, isLeft = false, hasOmega = false)

        // 6. Mk X Primaris Helmet (Blue Dome, Forehead Skull Stud, Crimson Eyes, Gunmetal Breather Grille)
        val helmY = if (isTerm) baseY + 0.585f * s else baseY + 0.602f * s
        val helmX = if (isTerm) 0.028f * s else 0.012f * s
        m.addCylinder(helmX, helmY - 0.052f * s, 0f, 0.042f * s, 0.040f * s, 0.045f * s, 8, IRON_R, IRON_G, IRON_B)
        m.addOrientedEllipsoid(helmX, helmY, 0f, 0.076f * s, 0.078f * s, 0.068f * s, latSegs = 5, lonSegs = 10, r = BLUE_HI_R, g = BLUE_HI_G, b = BLUE_HI_B)
        // Top helmet crest ridge
        m.addOrientedBox(helmX - 0.005f * s, helmY + 0.072f * s, 0f, 0.096f * s, 0.022f * s, 0.024f * s, r = BLUE_R, g = BLUE_G, b = BLUE_B)
        // Silver forehead skull stud (exact match to photo!)
        m.addOrientedEllipsoid(helmX + 0.070f * s, helmY + 0.036f * s, 0f, 0.014f * s, 0.016f * s, 0.014f * s, latSegs = 3, lonSegs = 6, r = STEEL_R * 1.3f, g = STEEL_G * 1.3f, b = STEEL_B * 1.3f)
        // Glowing Crimson-Red Eye Lenses
        m.addOrientedBox(helmX + 0.066f * s, helmY + 0.008f * s, -0.024f * s, 0.022f * s, 0.016f * s, 0.026f * s, rotXDeg = -14f, rotYDeg = 18f, r = 0.98f, g = 0.22f, b = 0.16f, a = E)
        m.addOrientedBox(helmX + 0.066f * s, helmY + 0.008f * s, 0.024f * s, 0.022f * s, 0.016f * s, 0.026f * s, rotXDeg = 14f, rotYDeg = -18f, r = 0.98f, g = 0.22f, b = 0.16f, a = E)
        // Angled Gunmetal Respirator Faceplate + Vertical Slits + Ear Pods
        m.addOrientedBox(helmX + 0.056f * s, helmY - 0.026f * s, 0f, 0.048f * s, 0.044f * s, 0.056f * s, rotZDeg = -14f, r = IRON_R, g = IRON_G, b = IRON_B)
        m.addOrientedBox(helmX + 0.078f * s, helmY - 0.026f * s, -0.012f * s, 0.010f * s, 0.032f * s, 0.008f * s, rotZDeg = -14f, r = STEEL_R, g = STEEL_G, b = STEEL_B)
        m.addOrientedBox(helmX + 0.078f * s, helmY - 0.026f * s, 0.012f * s, 0.010f * s, 0.032f * s, 0.008f * s, rotZDeg = -14f, r = STEEL_R, g = STEEL_G, b = STEEL_B)
        m.addOrientedCylinder(helmX, helmY - 0.012f * s, -0.068f * s, helmX, helmY - 0.012f * s, -0.078f * s, 0.024f * s, 0.020f * s, 8, r = BLUE_DK_R, g = BLUE_DK_G, b = BLUE_DK_B)
        m.addOrientedCylinder(helmX, helmY - 0.012f * s, 0.068f * s, helmX, helmY - 0.012f * s, 0.078f * s, 0.024f * s, 0.020f * s, 8, r = BLUE_DK_R, g = BLUE_DK_G, b = BLUE_DK_B)

        // 7. Mk X Power Backpack (or Assault Jump Pack)
        if (archetype == UnitArchetype.ASSAULT_MARINE) {
            // Jump Pack with Twin Winged Turbines & Glowing Amber Exhausts
            m.addOrientedBox(-0.115f * s, baseY + 0.48f * s, 0f, 0.11f * s, 0.19f * s, 0.17f * s, r = BLUE_DK_R, g = BLUE_DK_G, b = BLUE_DK_B)
            for (side in floatArrayOf(-1f, 1f)) {
                m.addOrientedCylinder(-0.135f * s, baseY + 0.39f * s, side * 0.088f * s, -0.155f * s, baseY + 0.59f * s, side * 0.105f * s, 0.048f * s, 0.056f * s, 8, r = BLUE_R, g = BLUE_G, b = BLUE_B)
                m.addOrientedBox(-0.155f * s, baseY + 0.58f * s, side * 0.125f * s, 0.08f * s, 0.09f * s, 0.016f * s, rotXDeg = side * 22f, r = GOLD_R, g = GOLD_G, b = GOLD_B)
                m.addOrientedEllipsoid(-0.135f * s, baseY + 0.37f * s, side * 0.088f * s, 0.038f * s, 0.042f * s, 0.038f * s, latSegs = 3, lonSegs = 6, r = 1.0f, g = 0.50f, b = 0.12f, a = E)
            }
        } else {
            // Standard Mk X Reactor Pack with Twin Angled V-Thruster Spheres
            m.addOrientedBox(-0.105f * s, baseY + 0.46f * s, 0f, 0.095f * s, 0.165f * s, 0.145f * s, r = BLUE_DK_R, g = BLUE_DK_G, b = BLUE_DK_B)
            m.addOrientedEllipsoid(-0.115f * s, baseY + 0.555f * s, 0f, 0.045f * s, 0.045f * s, 0.045f * s, latSegs = 4, lonSegs = 8, r = BLUE_R, g = BLUE_G, b = BLUE_B)
            m.addOrientedCylinder(-0.150f * s, baseY + 0.44f * s, 0f, -0.170f * s, baseY + 0.44f * s, 0f, 0.032f * s, 0.028f * s, 8, r = IRON_R, g = IRON_G, b = IRON_B)
            for (side in floatArrayOf(-1f, 1f)) {
                m.addOrientedCylinder(
                    -0.112f * s, baseY + 0.51f * s, side * 0.048f * s,
                    -0.124f * s, baseY + 0.585f * s, side * 0.118f * s,
                    0.026f * s, 0.032f * s, 8, r = BLUE_R, g = BLUE_G, b = BLUE_B
                )
                m.addOrientedEllipsoid(
                    -0.126f * s, baseY + 0.595f * s, side * 0.126f * s,
                    0.044f * s, 0.044f * s, 0.044f * s,
                    latSegs = 4, lonSegs = 8, r = BLUE_HI_R, g = BLUE_HI_G, b = BLUE_HI_B
                )
                m.addOrientedCylinder(
                    -0.126f * s, baseY + 0.595f * s, side * 0.126f * s,
                    -0.142f * s, baseY + 0.625f * s, side * 0.156f * s,
                    0.024f * s, 0.028f * s, 8, r = IRON_R, g = IRON_G, b = IRON_B
                )
            }
        }

        // 8. Arms & Iconic Weapons per Archetype
        when (archetype) {
            UnitArchetype.INTERCESSOR -> {
                // Left Arm: relaxed guard pose at hip with clenched blue gauntlet (matching photo)
                buildMarineArm(
                    m, s,
                    shX = 0f, shY = baseY + 0.485f * s, shZ = -0.152f * s,
                    elX = -0.015f * s, elY = baseY + 0.375f * s, elZ = -0.172f * s,
                    hdX = 0.055f * s, hdY = baseY + 0.295f * s, hdZ = -0.155f * s
                )
                // Right Arm: holding Primaris Bolt Rifle angled down-forward (exact match to photo!)
                buildMarineArm(
                    m, s,
                    shX = 0f, shY = baseY + 0.485f * s, shZ = 0.152f * s,
                    elX = -0.01f * s, elY = baseY + 0.375f * s, elZ = 0.168f * s,
                    hdX = 0.055f * s, hdY = baseY + 0.295f * s, hdZ = 0.165f * s
                )
                buildBoltRifle(m, s, rx = 0.115f * s, ry = baseY + 0.255f * s, rz = 0.175f * s, pitchDeg = -58f, isPlasma = false)
            }
            UnitArchetype.HELLBLASTER -> {
                // Left supporting arm reaching toward forward barrel
                buildMarineArm(
                    m, s,
                    shX = 0f, shY = baseY + 0.485f * s, shZ = -0.152f * s,
                    elX = 0.05f * s, elY = baseY + 0.380f * s, elZ = -0.130f * s,
                    hdX = 0.175f * s, hdY = baseY + 0.355f * s, hdZ = 0.025f * s
                )
                // Right trigger arm holding Heavy Plasma Incinerator level-forward
                buildMarineArm(
                    m, s,
                    shX = 0f, shY = baseY + 0.485f * s, shZ = 0.152f * s,
                    elX = -0.01f * s, elY = baseY + 0.385f * s, elZ = 0.165f * s,
                    hdX = 0.095f * s, hdY = baseY + 0.345f * s, hdZ = 0.115f * s
                )
                buildBoltRifle(m, s, rx = 0.195f * s, ry = baseY + 0.365f * s, rz = 0.095f * s, pitchDeg = -6f, isPlasma = true)
            }
            UnitArchetype.ASSAULT_MARINE -> {
                // Left Arm: Heavy Bolt Pistol aimed forward
                buildMarineArm(
                    m, s,
                    shX = 0f, shY = baseY + 0.485f * s, shZ = -0.152f * s,
                    elX = 0.03f * s, elY = baseY + 0.40f * s, elZ = -0.165f * s,
                    hdX = 0.145f * s, hdY = baseY + 0.39f * s, hdZ = -0.145f * s
                )
                m.addOrientedBox(0.215f * s, baseY + 0.40f * s, -0.145f * s, 0.14f * s, 0.055f * s, 0.036f * s, r = IRON_R, g = IRON_G, b = IRON_B)
                m.addOrientedCylinder(0.27f * s, baseY + 0.415f * s, -0.145f * s, 0.31f * s, baseY + 0.415f * s, -0.145f * s, 0.014f * s, 0.014f * s, 6, r = STEEL_R, g = STEEL_G, b = STEEL_B)

                // Right Arm: Chainsword raised to strike
                buildMarineArm(
                    m, s,
                    shX = 0f, shY = baseY + 0.485f * s, shZ = 0.152f * s,
                    elX = 0.04f * s, elY = baseY + 0.41f * s, elZ = 0.185f * s,
                    hdX = 0.145f * s, hdY = baseY + 0.43f * s, hdZ = 0.175f * s
                )
                m.addOrientedBox(0.235f * s, baseY + 0.525f * s, 0.175f * s, 0.055f * s, 0.28f * s, 0.028f * s, rotZDeg = -34f, r = CAPE_R, g = CAPE_G, b = CAPE_B)
                m.addOrientedBox(0.258f * s, baseY + 0.515f * s, 0.175f * s, 0.022f * s, 0.26f * s, 0.018f * s, rotZDeg = -34f, r = STEEL_R, g = STEEL_G, b = STEEL_B)
            }
            UnitArchetype.TERMINATOR -> {
                // Left Arm + Heavy Gold-Trimmed Storm Shield
                buildMarineArm(
                    m, s,
                    shX = 0f, shY = baseY + 0.485f * s, shZ = -0.165f * s,
                    elX = 0.04f * s, elY = baseY + 0.39f * s, elZ = -0.195f * s,
                    hdX = 0.135f * s, hdY = baseY + 0.38f * s, hdZ = -0.195f * s
                )
                buildRelicShield(m, s, cx = 0.165f * s, cy = baseY + 0.36f * s, cz = -0.225f * s)

                // Right Arm + Glowing Thunder Hammer
                buildMarineArm(
                    m, s,
                    shX = 0f, shY = baseY + 0.485f * s, shZ = 0.165f * s,
                    elX = 0.05f * s, elY = baseY + 0.40f * s, elZ = 0.195f * s,
                    hdX = 0.155f * s, hdY = baseY + 0.41f * s, hdZ = 0.185f * s
                )
                m.addOrientedCylinder(0.155f * s, baseY + 0.27f * s, 0.185f * s, 0.185f * s, baseY + 0.62f * s, 0.185f * s, 0.018f * s, 0.018f * s, 8, r = IRON_R, g = IRON_G, b = IRON_B)
                m.addOrientedBox(0.190f * s, baseY + 0.60f * s, 0.185f * s, 0.17f * s, 0.105f * s, 0.105f * s, rotZDeg = -8f, r = STEEL_R * 0.72f, g = STEEL_G * 0.72f, b = STEEL_B * 0.72f)
                m.addOrientedBox(0.190f * s, baseY + 0.60f * s, 0.185f * s, 0.185f * s, 0.042f * s, 0.115f * s, rotZDeg = -8f, r = 0.25f, g = 0.88f, b = 1.0f, a = E)
            }
            UnitArchetype.CAPTAIN -> {
                // Flowing Crimson Relic Cloak
                m.addOrientedBox(-0.145f * s, baseY + 0.28f * s, 0f, 0.032f * s, 0.45f * s, 0.24f * s, rotZDeg = 10f, r = CAPE_R, g = CAPE_G, b = CAPE_B)
                // Gold Iron Halo with crown rays behind helmet
                m.addArcTube(-0.02f * s, baseY + 0.665f * s, 0f, 0.095f * s, 0.095f * s, 0.013f * s, rotZDeg = 90f, startDeg = -135f, endDeg = 135f, arcSegs = 12, tubeSegs = 5, r = GOLD_R, g = GOLD_G, b = GOLD_B)
                // Left Arm + Relic Storm Shield
                buildMarineArm(
                    m, s,
                    shX = 0f, shY = baseY + 0.485f * s, shZ = -0.158f * s,
                    elX = 0.04f * s, elY = baseY + 0.39f * s, elZ = -0.185f * s,
                    hdX = 0.135f * s, hdY = baseY + 0.38f * s, hdZ = -0.185f * s
                )
                buildRelicShield(m, s, cx = 0.165f * s, cy = baseY + 0.36f * s, cz = -0.215f * s)

                // Right Arm + Master-Crafted Glowing Power Sword
                buildMarineArm(
                    m, s,
                    shX = 0f, shY = baseY + 0.485f * s, shZ = 0.158f * s,
                    elX = 0.05f * s, elY = baseY + 0.40f * s, elZ = 0.185f * s,
                    hdX = 0.160f * s, hdY = baseY + 0.40f * s, hdZ = 0.175f * s
                )
                m.addOrientedBox(0.165f * s, baseY + 0.42f * s, 0.175f * s, 0.026f * s, 0.088f * s, 0.042f * s, rotZDeg = -25f, r = GOLD_R, g = GOLD_G, b = GOLD_B)
                m.addOrientedBox(0.285f * s, baseY + 0.51f * s, 0.175f * s, 0.34f * s, 0.038f * s, 0.018f * s, rotZDeg = 28f, r = 0.32f, g = 0.92f, b = 1.0f, a = E)
            }
            else -> Unit
        }
    }

    private fun buildDeathCompanyAssaultIntercessor(m: MeshAccumulator) {
        val s = 1.0f
        val dcBlackR = 0.08f; val dcBlackG = 0.08f; val dcBlackB = 0.10f
        val dcHiR = 0.14f; val dcHiG = 0.14f; val dcHiB = 0.17f
        val dcRedR = 0.78f; val dcRedG = 0.11f; val dcRedB = 0.14f

        // 1. 32mm Tactical Plinth Base
        m.addCylinder(0f, 0.002f, 0f, 0.172f, 0.162f, 0.028f, 14, 0.13f, 0.11f, 0.11f)
        m.addOrientedEllipsoid(0.04f, 0.025f, -0.04f, 0.075f, 0.022f, 0.065f, latSegs = 3, lonSegs = 6, phiEndDeg = 90f, r = 0.22f, g = 0.16f, b = 0.15f)
        val by = 0.030f

        // 2. Charging Black Mk X Power Armor Legs with Crimson Saltire Knees
        for (side in floatArrayOf(-1f, 1f)) {
            val isLeft = side < 0f
            val footX = if (isLeft) 0.052f * s else -0.035f * s
            val footZ = side * 0.090f * s
            val yawDeg = if (isLeft) -12f else 15f

            m.addOrientedBox(footX, by + 0.015f, footZ, 0.125f, 0.030f, 0.080f, rotYDeg = yawDeg, r = IRON_R, g = IRON_G, b = IRON_B)
            m.addOrientedEllipsoid(footX + 0.018f, by + 0.027f, footZ, 0.066f, 0.040f, 0.045f, rotYDeg = yawDeg, phiEndDeg = 90f, latSegs = 4, lonSegs = 8, r = dcBlackR, g = dcBlackG, b = dcBlackB)

            val kneeX = footX * 0.55f + 0.012f
            val kneeY = by + 0.195f
            val kneeZ = footZ * 0.92f
            m.addOrientedCylinder(footX, by + 0.040f, footZ, kneeX, kneeY, kneeZ, 0.058f, 0.045f, 10, r = dcBlackR, g = dcBlackG, b = dcBlackB)
            m.addOrientedEllipsoid(kneeX + 0.034f, kneeY, kneeZ, 0.030f, 0.038f, 0.036f, rotYDeg = yawDeg, latSegs = 4, lonSegs = 8, r = dcHiR, g = dcHiG, b = dcHiB)
            // Crimson Saltire X on Kneepad
            m.addOrientedBox(kneeX + 0.056f, kneeY, kneeZ, 0.010f, 0.042f, 0.010f, rotXDeg = 42f, rotYDeg = yawDeg, r = dcRedR, g = dcRedG, b = dcRedB)
            m.addOrientedBox(kneeX + 0.056f, kneeY, kneeZ, 0.010f, 0.042f, 0.010f, rotXDeg = -42f, rotYDeg = yawDeg, r = dcRedR, g = dcRedG, b = dcRedB)

            val hipY = by + 0.305f
            val hipZ = side * 0.068f
            m.addOrientedCylinder(kneeX, kneeY + 0.01f, kneeZ, 0f, hipY, hipZ, 0.044f, 0.050f, 10, r = dcBlackR, g = dcBlackG, b = dcBlackB)
        }

        // 3. Waist, Belt, Gold Buckle, Purity Seal & Blood Drop Reliquary
        m.addOrientedEllipsoid(0f, by + 0.305f, 0f, 0.075f, 0.056f, 0.096f, latSegs = 4, lonSegs = 8, r = IRON_R, g = IRON_G, b = IRON_B)
        m.addOrientedCylinder(0f, by + 0.310f, 0f, 0f, by + 0.400f, 0f, 0.072f, 0.084f, 10, r = IRON_R, g = IRON_G, b = IRON_B)
        m.addCylinder(0f, by + 0.335f, 0f, 0.081f, 0.083f, 0.032f, 10, 0.16f, 0.12f, 0.11f)
        m.addOrientedBox(0.083f, by + 0.351f, 0f, 0.024f, 0.034f, 0.042f, r = GOLD_R, g = GOLD_G, b = GOLD_B)
        // Crimson Loincloth Tabard / Purity Seal
        m.addOrientedBox(0.080f, by + 0.258f, 0f, 0.012f, 0.120f, 0.054f, rotZDeg = -6f, r = dcRedR, g = dcRedG, b = dcRedB)

        // 4. Black Mk X Cuirass + Bone/Gold Winged Blood-Drop Aquila
        m.addOrientedEllipsoid(0.012f, by + 0.455f, 0f, 0.102f, 0.104f, 0.130f, latSegs = 6, lonSegs = 10, r = dcBlackR, g = dcBlackG, b = dcBlackB)
        m.addArcTube(0.012f, by + 0.542f, 0f, 0.078f, 0.088f, 0.020f, startDeg = -75f, endDeg = 75f, arcSegs = 8, tubeSegs = 5, r = dcHiR, g = dcHiG, b = dcHiB)
        m.addOrientedEllipsoid(0.114f, by + 0.472f, 0f, 0.020f, 0.022f, 0.018f, latSegs = 3, lonSegs = 6, r = dcRedR, g = dcRedG, b = dcRedB)
        m.addOrientedBox(0.104f, by + 0.484f, -0.048f, 0.022f, 0.030f, 0.070f, rotXDeg = 20f, rotYDeg = 18f, r = GOLD_R, g = GOLD_G, b = GOLD_B)
        m.addOrientedBox(0.104f, by + 0.484f, 0.048f, 0.022f, 0.030f, 0.070f, rotXDeg = -20f, rotYDeg = -18f, r = GOLD_R, g = GOLD_G, b = GOLD_B)

        // 5. Black Pauldrons with Bold Crimson Saltire (X) Markings
        for (side in floatArrayOf(-1f, 1f)) {
            val cz = side * 0.150f
            val cy = by + 0.500f
            m.addOrientedEllipsoid(0f, cy, cz, 0.106f, 0.096f, 0.094f, rotXDeg = side * 14f, phiEndDeg = 108f, latSegs = 5, lonSegs = 12, r = dcHiR, g = dcHiG, b = dcHiB)
            m.addArcTube(0f, cy - 0.028f, cz, 0.104f, 0.092f, 0.014f, rotXDeg = side * 14f, startDeg = 0f, endDeg = 360f, arcSegs = 14, tubeSegs = 5, r = dcRedR, g = dcRedG, b = dcRedB)
            val oz = cz + side * 0.084f
            m.addOrientedBox(0f, cy + 0.012f, oz, 0.016f, 0.088f, 0.014f, rotZDeg = 42f, r = dcRedR, g = dcRedG, b = dcRedB)
            m.addOrientedBox(0f, cy + 0.012f, oz, 0.016f, 0.088f, 0.014f, rotZDeg = -42f, r = dcRedR, g = dcRedG, b = dcRedB)
        }

        // 6. Black Mk X Helmet with Glowing Crimson Eye Lenses & Gold Skull Stud
        val helmY = by + 0.602f
        val helmX = 0.012f
        m.addCylinder(helmX, helmY - 0.052f, 0f, 0.042f, 0.040f, 0.045f, 8, IRON_R, IRON_G, IRON_B)
        m.addOrientedEllipsoid(helmX, helmY, 0f, 0.076f, 0.078f, 0.068f, latSegs = 5, lonSegs = 10, r = dcHiR, g = dcHiG, b = dcHiB)
        m.addOrientedBox(helmX - 0.005f, helmY + 0.072f, 0f, 0.096f, 0.022f, 0.024f, r = dcBlackR, g = dcBlackG, b = dcBlackB)
        m.addOrientedEllipsoid(helmX + 0.070f, helmY + 0.036f, 0f, 0.014f, 0.016f, 0.014f, latSegs = 3, lonSegs = 6, r = GOLD_R, g = GOLD_G, b = GOLD_B)
        m.addOrientedBox(helmX + 0.066f, helmY + 0.008f, -0.024f, 0.022f, 0.016f, 0.026f, rotXDeg = -14f, rotYDeg = 18f, r = 0.98f, g = 0.18f, b = 0.14f, a = E)
        m.addOrientedBox(helmX + 0.066f, helmY + 0.008f, 0.024f, 0.022f, 0.016f, 0.026f, rotXDeg = 14f, rotYDeg = -18f, r = 0.98f, g = 0.18f, b = 0.14f, a = E)
        m.addOrientedBox(helmX + 0.056f, helmY - 0.026f, 0f, 0.048f, 0.044f, 0.056f, rotZDeg = -14f, r = IRON_R, g = IRON_G, b = IRON_B)

        // 7. Black Mk X Reactor Backpack
        m.addOrientedBox(-0.105f, by + 0.46f, 0f, 0.095f, 0.165f, 0.145f, r = dcBlackR, g = dcBlackG, b = dcBlackB)
        m.addOrientedEllipsoid(-0.115f, by + 0.555f, 0f, 0.045f, 0.045f, 0.045f, latSegs = 4, lonSegs = 8, r = dcHiR, g = dcHiG, b = dcHiB)
        for (side in floatArrayOf(-1f, 1f)) {
            m.addOrientedCylinder(-0.112f, by + 0.51f, side * 0.048f, -0.124f, by + 0.585f, side * 0.118f, 0.026f, 0.032f, 8, r = dcBlackR, g = dcBlackG, b = dcBlackB)
            m.addOrientedEllipsoid(-0.126f, by + 0.595f, side * 0.126f, 0.044f, 0.044f, 0.044f, latSegs = 4, lonSegs = 8, r = dcHiR, g = dcHiG, b = dcHiB)
            m.addOrientedCylinder(-0.126f, by + 0.595f, side * 0.126f, -0.142f, by + 0.625f, side * 0.156f, 0.024f, 0.028f, 8, r = IRON_R, g = IRON_G, b = IRON_B)
        }

        // 8. Left Arm (-Z): Bolt Pistol aimed forward (Black Vambraces + Gauntlet)
        m.addOrientedEllipsoid(0.035f, by + 0.405f, -0.165f, 0.035f, 0.035f, 0.035f, latSegs = 3, lonSegs = 6, r = IRON_R, g = IRON_G, b = IRON_B)
        m.addOrientedCylinder(0f, by + 0.485f, -0.152f, 0.035f, by + 0.405f, -0.165f, 0.044f, 0.038f, 8, r = dcBlackR, g = dcBlackG, b = dcBlackB)
        m.addOrientedCylinder(0.035f, by + 0.405f, -0.165f, 0.145f, by + 0.395f, -0.145f, 0.036f, 0.044f, 8, r = dcHiR, g = dcHiG, b = dcHiB)
        m.addOrientedEllipsoid(0.145f, by + 0.395f, -0.145f, 0.034f, 0.034f, 0.032f, latSegs = 3, lonSegs = 6, r = dcBlackR, g = dcBlackG, b = dcBlackB)
        m.addOrientedBox(0.215f, by + 0.405f, -0.145f, 0.14f, 0.056f, 0.036f, r = dcRedR, g = dcRedG, b = dcRedB)
        m.addOrientedCylinder(0.27f, by + 0.420f, -0.145f, 0.31f, by + 0.420f, -0.145f, 0.014f, 0.014f, 6, r = STEEL_R, g = STEEL_G, b = STEEL_B)

        // 9. Right Arm (+Z): Crimson-Cased Astartes Chainsword raised to cleave
        m.addOrientedEllipsoid(0.04f, by + 0.410f, 0.185f, 0.035f, 0.035f, 0.035f, latSegs = 3, lonSegs = 6, r = IRON_R, g = IRON_G, b = IRON_B)
        m.addOrientedCylinder(0f, by + 0.485f, 0.152f, 0.04f, by + 0.410f, 0.185f, 0.044f, 0.038f, 8, r = dcBlackR, g = dcBlackG, b = dcBlackB)
        m.addOrientedCylinder(0.04f, by + 0.410f, 0.185f, 0.145f, by + 0.430f, 0.175f, 0.036f, 0.044f, 8, r = dcHiR, g = dcHiG, b = dcHiB)
        m.addOrientedEllipsoid(0.145f, by + 0.430f, 0.175f, 0.034f, 0.034f, 0.032f, latSegs = 3, lonSegs = 6, r = dcBlackR, g = dcBlackG, b = dcBlackB)
        m.addOrientedBox(0.238f, by + 0.530f, 0.175f, 0.058f, 0.30f, 0.028f, rotZDeg = -34f, r = dcRedR, g = dcRedG, b = dcRedB)
        m.addOrientedBox(0.262f, by + 0.520f, 0.175f, 0.024f, 0.28f, 0.018f, rotZDeg = -34f, r = STEEL_R, g = STEEL_G, b = STEEL_B)
    }

    private fun buildDeathwatchBlackshield(m: MeshAccumulator) {
        val s = 1.0f
        val dwBlackR = 0.08f; val dwBlackG = 0.09f; val dwBlackB = 0.11f
        val dwHiR = 0.16f; val dwHiG = 0.17f; val dwHiB = 0.20f
        val silverR = 0.78f; val silverG = 0.81f; val silverB = 0.85f
        val goldR = 0.88f; val goldG = 0.72f; val goldB = 0.24f

        // 1. 32mm Tactical Plinth Base
        m.addCylinder(0f, 0.002f, 0f, 0.172f, 0.162f, 0.028f, 14, 0.15f, 0.15f, 0.16f)
        m.addOrientedEllipsoid(0.04f, 0.025f, -0.04f, 0.075f, 0.022f, 0.065f, latSegs = 3, lonSegs = 6, phiEndDeg = 90f, r = 0.24f, g = 0.24f, b = 0.26f)
        val by = 0.030f

        // 2. Jet Black Mk X Power Armor Legs
        for (side in floatArrayOf(-1f, 1f)) {
            val isLeft = side < 0f
            val footX = if (isLeft) 0.048f * s else -0.028f * s
            val footZ = side * 0.090f * s
            val yawDeg = if (isLeft) -14f else 16f

            m.addOrientedBox(footX, by + 0.015f, footZ, 0.125f, 0.030f, 0.080f, rotYDeg = yawDeg, r = IRON_R, g = IRON_G, b = IRON_B)
            m.addOrientedEllipsoid(footX + 0.018f, by + 0.027f, footZ, 0.066f, 0.040f, 0.045f, rotYDeg = yawDeg, phiEndDeg = 90f, latSegs = 4, lonSegs = 8, r = dwBlackR, g = dwBlackG, b = dwBlackB)

            val kneeX = footX * 0.55f + 0.012f
            val kneeY = by + 0.195f
            val kneeZ = footZ * 0.92f
            m.addOrientedCylinder(footX, by + 0.040f, footZ, kneeX, kneeY, kneeZ, 0.058f, 0.045f, 10, r = dwBlackR, g = dwBlackG, b = dwBlackB)
            // Silver Kneepad Trim
            m.addOrientedEllipsoid(kneeX + 0.034f, kneeY, kneeZ, 0.030f, 0.038f, 0.036f, rotYDeg = yawDeg, latSegs = 4, lonSegs = 8, r = silverR, g = silverG, b = silverB)
            m.addOrientedEllipsoid(kneeX + 0.042f, kneeY, kneeZ, 0.014f, 0.018f, 0.016f, latSegs = 3, lonSegs = 6, r = goldR, g = goldG, b = goldB)

            val hipY = by + 0.305f
            val hipZ = side * 0.068f
            m.addOrientedCylinder(kneeX, kneeY + 0.01f, kneeZ, 0f, hipY, hipZ, 0.044f, 0.050f, 10, r = dwBlackR, g = dwBlackG, b = dwBlackB)
        }

        // 3. Waist, Belt, Gold Buckle, Purity Seal / Reliquary
        m.addOrientedEllipsoid(0f, by + 0.305f, 0f, 0.075f, 0.056f, 0.096f, latSegs = 4, lonSegs = 8, r = IRON_R, g = IRON_G, b = IRON_B)
        m.addOrientedCylinder(0f, by + 0.310f, 0f, 0f, by + 0.400f, 0f, 0.072f, 0.084f, 10, r = IRON_R, g = IRON_G, b = IRON_B)
        m.addCylinder(0f, by + 0.335f, 0f, 0.081f, 0.083f, 0.032f, 10, 0.16f, 0.12f, 0.11f)
        m.addOrientedBox(0.083f, by + 0.351f, 0f, 0.024f, 0.034f, 0.042f, r = goldR, g = goldG, b = goldB)
        // Parchment purity seal hanging on hip
        m.addOrientedBox(0.080f, by + 0.258f, -0.042f, 0.012f, 0.088f, 0.034f, rotZDeg = -6f, r = PARCH_R, g = PARCH_G, b = PARCH_B)

        // 4. Jet Black Cuirass + Silver/Gold Aquila
        m.addOrientedEllipsoid(0.012f, by + 0.455f, 0f, 0.102f, 0.104f, 0.130f, latSegs = 6, lonSegs = 10, r = dwBlackR, g = dwBlackG, b = dwBlackB)
        m.addArcTube(0.012f, by + 0.542f, 0f, 0.078f, 0.088f, 0.020f, startDeg = -75f, endDeg = 75f, arcSegs = 8, tubeSegs = 5, r = dwHiR, g = dwHiG, b = dwHiB)
        m.addOrientedEllipsoid(0.114f, by + 0.472f, 0f, 0.020f, 0.022f, 0.018f, latSegs = 3, lonSegs = 6, r = silverR, g = silverG, b = silverB)
        m.addOrientedBox(0.104f, by + 0.484f, -0.048f, 0.022f, 0.030f, 0.070f, rotXDeg = 20f, rotYDeg = 18f, r = silverR, g = silverG, b = silverB)
        m.addOrientedBox(0.104f, by + 0.484f, 0.048f, 0.022f, 0.030f, 0.070f, rotXDeg = -20f, rotYDeg = -18f, r = silverR, g = silverG, b = silverB)

        // 5. Iconic Deathwatch Shoulder Pauldrons: LEFT = Pure Silver with Inquisitorial Rosette; RIGHT = Jet Black with Silver Trim
        // Left Pauldron (-Z): Deathwatch Silver with Inquisitorial Rosette ("I" symbol)
        m.addOrientedEllipsoid(0f, by + 0.500f, -0.150f, 0.112f, 0.102f, 0.100f, rotXDeg = -14f, phiEndDeg = 108f, latSegs = 5, lonSegs = 12, r = silverR, g = silverG, b = silverB)
        m.addArcTube(0f, by + 0.472f, -0.150f, 0.110f, 0.098f, 0.015f, rotXDeg = -14f, startDeg = 0f, endDeg = 360f, arcSegs = 14, tubeSegs = 5, r = goldR, g = goldG, b = goldB)
        // Inquisition "I" Badge on Left Pauldron center
        m.addOrientedBox(0f, by + 0.510f, -0.235f, 0.016f, 0.045f, 0.014f, r = goldR, g = goldG, b = goldB)
        m.addOrientedBox(0f, by + 0.535f, -0.235f, 0.018f, 0.016f, 0.032f, r = goldR, g = goldG, b = goldB)
        m.addOrientedBox(0f, by + 0.485f, -0.235f, 0.018f, 0.016f, 0.032f, r = goldR, g = goldG, b = goldB)

        // Right Pauldron (+Z): Jet Black with Silver Trim
        m.addOrientedEllipsoid(0f, by + 0.500f, 0.150f, 0.106f, 0.096f, 0.094f, rotXDeg = 14f, phiEndDeg = 108f, latSegs = 5, lonSegs = 12, r = dwBlackR, g = dwBlackG, b = dwBlackB)
        m.addArcTube(0f, by + 0.472f, 0.150f, 0.104f, 0.092f, 0.014f, rotXDeg = 14f, startDeg = 0f, endDeg = 360f, arcSegs = 14, tubeSegs = 5, r = silverR, g = silverG, b = silverB)

        // 6. Jet Black Mk X Helmet with Silver Skull & Glowing Cyan/Blue Optic Lenses (Deathwatch style)
        val helmY = by + 0.602f
        val helmX = 0.012f
        m.addCylinder(helmX, helmY - 0.052f, 0f, 0.042f, 0.040f, 0.045f, 8, IRON_R, IRON_G, IRON_B)
        m.addOrientedEllipsoid(helmX, helmY, 0f, 0.076f, 0.078f, 0.068f, latSegs = 5, lonSegs = 10, r = dwBlackR, g = dwBlackG, b = dwBlackB)
        m.addOrientedBox(helmX - 0.005f, helmY + 0.072f, 0f, 0.096f, 0.022f, 0.024f, r = dwBlackR, g = dwBlackG, b = dwBlackB)
        // Silver Forehead Skull
        m.addOrientedEllipsoid(helmX + 0.070f, helmY + 0.036f, 0f, 0.014f, 0.016f, 0.014f, latSegs = 3, lonSegs = 6, r = silverR, g = silverG, b = silverB)
        // Glowing Cyan-Blue Optic Lenses
        m.addOrientedBox(helmX + 0.066f, helmY + 0.008f, -0.024f, 0.022f, 0.016f, 0.026f, rotXDeg = -14f, rotYDeg = 18f, r = 0.32f, g = 0.85f, b = 1.0f, a = E)
        m.addOrientedBox(helmX + 0.066f, helmY + 0.008f, 0.024f, 0.022f, 0.016f, 0.026f, rotXDeg = 14f, rotYDeg = -18f, r = 0.32f, g = 0.85f, b = 1.0f, a = E)
        m.addOrientedBox(helmX + 0.056f, helmY - 0.026f, 0f, 0.048f, 0.044f, 0.056f, rotZDeg = -14f, r = IRON_R, g = IRON_G, b = IRON_B)

        // 7. Jet Black Mk X Reactor Backpack
        m.addOrientedBox(-0.105f, by + 0.46f, 0f, 0.095f, 0.165f, 0.145f, r = dwBlackR, g = dwBlackG, b = dwBlackB)
        m.addOrientedEllipsoid(-0.115f, by + 0.555f, 0f, 0.045f, 0.045f, 0.045f, latSegs = 4, lonSegs = 8, r = dwHiR, g = dwHiG, b = dwHiB)
        for (side in floatArrayOf(-1f, 1f)) {
            m.addOrientedCylinder(-0.112f, by + 0.51f, side * 0.048f, -0.124f, by + 0.585f, side * 0.118f, 0.026f, 0.032f, 8, r = dwBlackR, g = dwBlackG, b = dwBlackB)
            m.addOrientedEllipsoid(-0.126f, by + 0.595f, side * 0.126f, 0.044f, 0.044f, 0.044f, latSegs = 4, lonSegs = 8, r = dwHiR, g = dwHiG, b = dwHiB)
            m.addOrientedCylinder(-0.126f, by + 0.595f, side * 0.126f, -0.142f, by + 0.625f, side * 0.156f, 0.024f, 0.028f, 8, r = IRON_R, g = IRON_G, b = IRON_B)
        }

        // 8. Left Arm (-Z): Bolt Pistol / Vambrace
        m.addOrientedEllipsoid(0.035f, by + 0.405f, -0.165f, 0.035f, 0.035f, 0.035f, latSegs = 3, lonSegs = 6, r = IRON_R, g = IRON_G, b = IRON_B)
        m.addOrientedCylinder(0f, by + 0.485f, -0.152f, 0.035f, by + 0.405f, -0.165f, 0.044f, 0.038f, 8, r = dwBlackR, g = dwBlackG, b = dwBlackB)
        m.addOrientedCylinder(0.035f, by + 0.405f, -0.165f, 0.145f, by + 0.395f, -0.145f, 0.036f, 0.044f, 8, r = silverR, g = silverG, b = silverB)

        // 9. Right Arm (+Z): Power Sword with Glowing Energy Blade
        m.addOrientedEllipsoid(0.04f, by + 0.410f, 0.185f, 0.035f, 0.035f, 0.035f, latSegs = 3, lonSegs = 6, r = IRON_R, g = IRON_G, b = IRON_B)
        m.addOrientedCylinder(0f, by + 0.485f, 0.152f, 0.04f, by + 0.410f, 0.185f, 0.044f, 0.038f, 8, r = dwBlackR, g = dwBlackG, b = dwBlackB)
        m.addOrientedCylinder(0.04f, by + 0.410f, 0.185f, 0.145f, by + 0.430f, 0.175f, 0.036f, 0.044f, 8, r = silverR, g = silverG, b = silverB)
        m.addOrientedBox(0.200f, by + 0.440f, 0.175f, 0.048f, 0.036f, 0.056f, r = goldR, g = goldG, b = goldB)
        m.addOrientedBox(0.275f, by + 0.530f, 0.175f, 0.042f, 0.28f, 0.016f, rotZDeg = -28f, r = 0.35f, g = 0.88f, b = 1.0f, a = E)
        m.addOrientedBox(0.285f, by + 0.51f, 0.175f, 0.034f, 0.26f, 0.012f, rotZDeg = -28f, r = 0.92f, g = 0.98f, b = 1.0f, a = E)
    }

    private fun buildUltramarineIncursor(m: MeshAccumulator) {
        val s = 1.0f
        val skinR = 0.78f; val skinG = 0.56f; val skinB = 0.45f
        val skinShR = 0.64f; val skinShG = 0.44f; val skinShB = 0.36f
        val gunmetalR = 0.42f; val gunmetalG = 0.45f; val gunmetalB = 0.50f

        // 1. Dark Ash-Grey Tactical Base Plinth
        m.addCylinder(0f, 0.002f, 0f, 0.175f, 0.165f, 0.028f, 12, 0.13f, 0.13f, 0.14f)
        m.addOrientedEllipsoid(0.04f, 0.025f, -0.04f, 0.075f, 0.022f, 0.065f, latSegs = 3, lonSegs = 6, phiEndDeg = 90f, r = 0.22f, g = 0.22f, b = 0.24f)
        val by = 0.030f

        // 2. Sleek Phobos Mk X Stance Legs + Right Thigh Combat Knife Scabbard + Left Thigh Holster
        for (side in floatArrayOf(-1f, 1f)) {
            val isLeft = side < 0f
            val footX = if (isLeft) 0.045f * s else -0.025f * s
            val footZ = side * 0.092f * s
            val yawDeg = if (isLeft) -10f else 14f

            // Sabaton Boot
            m.addOrientedBox(footX, by + 0.015f * s, footZ, 0.122f * s, 0.030f * s, 0.078f * s, rotYDeg = yawDeg, r = IRON_R, g = IRON_G, b = IRON_B)
            m.addOrientedEllipsoid(footX + 0.016f * s, by + 0.026f * s, footZ, 0.064f * s, 0.038f * s, 0.044f * s, rotYDeg = yawDeg, phiEndDeg = 90f, latSegs = 4, lonSegs = 8, r = BLUE_R, g = BLUE_G, b = BLUE_B)

            // Slimmer Phobos Greave
            val kneeX = footX * 0.55f + 0.01f * s
            val kneeY = by + 0.195f * s
            val kneeZ = footZ * 0.92f
            m.addOrientedCylinder(footX, by + 0.040f * s, footZ, kneeX, kneeY, kneeZ, 0.052f * s, 0.043f * s, 10, r = BLUE_R, g = BLUE_G, b = BLUE_B)
            // Sleek Trimless Blue Phobos Kneepad (matching photo)
            m.addOrientedEllipsoid(kneeX + 0.032f * s, kneeY, kneeZ, 0.028f * s, 0.036f * s, 0.035f * s, rotYDeg = yawDeg, latSegs = 4, lonSegs = 8, r = BLUE_HI_R, g = BLUE_HI_G, b = BLUE_HI_B)
            // Thigh Plate + Dark Undersuit Strap Bands
            val hipY = by + 0.305f * s
            val hipZ = side * 0.068f * s
            m.addOrientedCylinder(kneeX, kneeY + 0.01f * s, kneeZ, 0f, hipY, hipZ, 0.042f * s, 0.048f * s, 10, r = BLUE_R, g = BLUE_G, b = BLUE_B)
            m.addOrientedCylinder(kneeX * 0.45f, kneeY + 0.065f * s, (kneeZ + hipZ) * 0.5f, kneeX * 0.45f, kneeY + 0.082f * s, (kneeZ + hipZ) * 0.5f, 0.047f * s, 0.048f * s, 10, r = IRON_R, g = IRON_G, b = IRON_B)
        }
        // Right Hip/Thigh (+Z): Vertical Combat Knife in Scabbard (brass hilt/guard + dark sheath, matching photo!)
        m.addOrientedBox(-0.005f, by + 0.255f, 0.118f, 0.034f, 0.125f, 0.022f, rotZDeg = 6f, r = IRON_R, g = IRON_G, b = IRON_B)
        m.addOrientedBox(-0.005f, by + 0.210f, 0.122f, 0.028f, 0.045f, 0.016f, rotZDeg = 6f, r = GOLD_R, g = GOLD_G, b = GOLD_B)
        m.addOrientedBox(-0.005f, by + 0.322f, 0.122f, 0.046f, 0.016f, 0.024f, rotZDeg = 6f, r = GOLD_R, g = GOLD_G, b = GOLD_B)
        m.addOrientedCylinder(-0.005f, by + 0.330f, 0.122f, -0.012f, by + 0.382f, 0.122f, 0.012f, 0.011f, 6, r = IRON_R, g = IRON_G, b = IRON_B)
        m.addOrientedEllipsoid(-0.013f, by + 0.386f, 0.122f, 0.015f, 0.014f, 0.015f, latSegs = 3, lonSegs = 6, r = GOLD_R, g = GOLD_G, b = GOLD_B)
        // Left Thigh (-Z): Dark Tactical Holster/Pouch
        m.addOrientedBox(0.012f, by + 0.270f, -0.116f, 0.056f, 0.110f, 0.030f, rotZDeg = -6f, r = IRON_R, g = IRON_G, b = IRON_B)

        // 3. Ribbed Waist, Tactical Belt & Sleek Phobos Cuirass (clean blue armor, no chest aquila)
        m.addOrientedEllipsoid(0f, by + 0.305f, 0f, 0.072f, 0.056f, 0.094f, latSegs = 4, lonSegs = 8, r = IRON_R, g = IRON_G, b = IRON_B)
        m.addOrientedCylinder(0f, by + 0.310f, 0f, 0f, by + 0.400f, 0f, 0.068f, 0.080f, 10, r = IRON_R, g = IRON_G, b = IRON_B)
        m.addCylinder(0f, by + 0.335f, 0f, 0.078f, 0.080f, 0.032f, 10, IRON_R, IRON_G, IRON_B)
        m.addOrientedBox(0.078f, by + 0.351f, 0f, 0.020f, 0.028f, 0.036f, r = STEEL_R, g = STEEL_G, b = STEEL_B)
        // Phobos Cuirass
        m.addOrientedEllipsoid(0.010f, by + 0.455f, 0f, 0.096f, 0.102f, 0.124f, latSegs = 6, lonSegs = 10, r = BLUE_R, g = BLUE_G, b = BLUE_B)
        // Raised Phobos Collar Gorget + Left Collar Targeting Optic Pod (-Z beside head!)
        m.addArcTube(0.012f, by + 0.542f, 0f, 0.074f, 0.084f, 0.018f, startDeg = -85f, endDeg = 85f, arcSegs = 8, tubeSegs = 5, r = BLUE_HI_R, g = BLUE_HI_G, b = BLUE_HI_B)
        m.addOrientedCylinder(0.018f, by + 0.562f, -0.090f, 0.062f, by + 0.568f, -0.096f, 0.022f, 0.020f, 8, r = IRON_R, g = IRON_G, b = IRON_B)
        m.addOrientedEllipsoid(0.064f, by + 0.568f, -0.096f, 0.010f, 0.014f, 0.014f, latSegs = 3, lonSegs = 6, r = STEEL_R, g = STEEL_G, b = STEEL_B)

        // 4. Bare Bald Head + Service Studs + Crimson Visor Goggles + Dark Half-Face Respirator Mask
        val hx = 0.015f
        val hy = by + 0.602f
        m.addCylinder(hx, hy - 0.050f, 0f, 0.040f, 0.038f, 0.042f, 8, IRON_R, IRON_G, IRON_B)
        // Exposed Weathered Bald Cranium
        m.addOrientedEllipsoid(hx, hy + 0.008f, 0f, 0.066f, 0.068f, 0.058f, latSegs = 5, lonSegs = 10, r = skinR, g = skinG, b = skinB)
        // Slight brow ridge shading + 2 Silver Forehead Service Studs
        m.addOrientedBox(hx + 0.050f, hy + 0.022f, 0f, 0.022f, 0.012f, 0.058f, r = skinShR, g = skinShG, b = skinShB)
        m.addOrientedEllipsoid(hx + 0.055f, hy + 0.042f, 0.018f, 0.006f, 0.006f, 0.006f, latSegs = 2, lonSegs = 5, r = WHITE_R, g = WHITE_G, b = WHITE_B)
        m.addOrientedEllipsoid(hx + 0.051f, hy + 0.043f, 0.030f, 0.006f, 0.006f, 0.006f, latSegs = 2, lonSegs = 5, r = WHITE_R, g = WHITE_G, b = WHITE_B)
        // Dark Goggle Frame Band + Continuous Glowing Crimson Visor Slit
        m.addOrientedBox(hx + 0.042f, hy + 0.008f, 0f, 0.038f, 0.022f, 0.072f, r = IRON_R, g = IRON_G, b = IRON_B)
        m.addOrientedBox(hx + 0.058f, hy + 0.008f, 0f, 0.014f, 0.010f, 0.058f, r = 0.96f, g = 0.16f, b = 0.14f, a = E)
        // Dark Iron Half-Face Respirator Mask + Twin Cheek Filter Canisters
        m.addOrientedBox(hx + 0.046f, hy - 0.026f, 0f, 0.048f, 0.042f, 0.056f, rotZDeg = -14f, r = IRON_R, g = IRON_G, b = IRON_B)
        m.addOrientedBox(hx + 0.068f, hy - 0.026f, 0f, 0.012f, 0.028f, 0.018f, rotZDeg = -14f, r = STEEL_R, g = STEEL_G, b = STEEL_B)
        m.addOrientedCylinder(hx + 0.034f, hy - 0.028f, -0.028f, hx + 0.034f, hy - 0.028f, -0.046f, 0.016f, 0.014f, 8, r = STEEL_R * 0.85f, g = STEEL_G * 0.85f, b = STEEL_B * 0.85f)
        m.addOrientedCylinder(hx + 0.034f, hy - 0.028f, 0.028f, hx + 0.034f, hy - 0.028f, 0.046f, 0.016f, 0.014f, 8, r = STEEL_R * 0.85f, g = STEEL_G * 0.85f, b = STEEL_B * 0.85f)

        // 5. Asymmetrical Incursor Pauldrons:
        // Left Pauldron (-Z): Full Rounded Blue Shell + Gold Bottom Rim + White Omega (Ω)
        buildPauldron(m, s, cy = by + 0.500f, cz = -0.146f, isLeft = true, hasOmega = true)
        // Right Pauldron (+Z): Trimless Blue Phobos Shell + White Tactical Squad Chevron Arrow
        val rcy = by + 0.500f
        val rcz = 0.146f
        m.addOrientedEllipsoid(0f, rcy, rcz, 0.104f, 0.094f, 0.092f, rotXDeg = 14f, phiEndDeg = 104f, latSegs = 5, lonSegs = 12, r = BLUE_HI_R, g = BLUE_HI_G, b = BLUE_HI_B)
        val racZ = rcz + 0.082f
        val racY = rcy + 0.012f
        m.addOrientedBox(-0.014f, racY + 0.008f, racZ, 0.012f, 0.038f, 0.012f, rotZDeg = -32f, r = WHITE_R, g = WHITE_G, b = WHITE_B)
        m.addOrientedBox(0.014f, racY + 0.008f, racZ, 0.012f, 0.038f, 0.012f, rotZDeg = 32f, r = WHITE_R, g = WHITE_G, b = WHITE_B)
        m.addOrientedBox(0f, racY - 0.018f, racZ, 0.038f, 0.010f, 0.012f, r = WHITE_R, g = WHITE_G, b = WHITE_B)

        // 6. Phobos Power Pack + Towering Right-Shoulder MULTI-SPECTRUM ARRAY (Green Circle + Red Slit!)
        m.addOrientedBox(-0.102f, by + 0.460f, 0f, 0.090f, 0.158f, 0.138f, r = BLUE_DK_R, g = BLUE_DK_G, b = BLUE_DK_B)
        m.addOrientedEllipsoid(-0.112f, by + 0.550f, 0f, 0.042f, 0.042f, 0.042f, latSegs = 4, lonSegs = 8, r = BLUE_R, g = BLUE_G, b = BLUE_B)
        for (side in floatArrayOf(-1f, 1f)) {
            m.addOrientedCylinder(-0.110f, by + 0.505f, side * 0.045f, -0.122f, by + 0.578f, side * 0.114f, 0.024f, 0.030f, 8, r = BLUE_R, g = BLUE_G, b = BLUE_B)
            m.addOrientedEllipsoid(-0.124f, by + 0.588f, side * 0.122f, 0.042f, 0.042f, 0.042f, latSegs = 4, lonSegs = 8, r = BLUE_HI_R, g = BLUE_HI_G, b = BLUE_HI_B)
            m.addOrientedCylinder(-0.124f, by + 0.588f, side * 0.122f, -0.140f, by + 0.618f, side * 0.150f, 0.022f, 0.026f, 8, r = IRON_R, g = IRON_G, b = IRON_B)
        }
        // Multi-Spectrum Array Articulated Stalk & Sensor Box over Right Shoulder (+Z)
        m.addOrientedCylinder(-0.085f, by + 0.565f, 0.056f, -0.052f, by + 0.720f, 0.072f, 0.014f, 0.012f, 6, r = IRON_R, g = IRON_G, b = IRON_B)
        val arrX = -0.032f; val arrY = by + 0.755f; val arrZ = 0.078f
        m.addOrientedBox(arrX, arrY, arrZ, 0.086f, 0.062f, 0.104f, rotZDeg = 6f, r = BLUE_HI_R, g = BLUE_HI_G, b = BLUE_HI_B)
        // Bright Emerald-Green Circular Optic Lens on Right-Front outer corner (+Z, +X)
        m.addOrientedCylinder(arrX + 0.015f, arrY - 0.008f, arrZ + 0.042f, arrX + 0.056f, arrY - 0.008f, arrZ + 0.042f, 0.026f, 0.024f, 10, r = IRON_R, g = IRON_G, b = IRON_B)
        m.addOrientedEllipsoid(arrX + 0.058f, arrY - 0.008f, arrZ + 0.042f, 0.010f, 0.021f, 0.021f, latSegs = 4, lonSegs = 8, r = 0.12f, g = 0.94f, b = 0.36f, a = E)
        // Glowing Crimson-Red Rectangular Scanner Window beside the green lens
        m.addOrientedBox(arrX + 0.046f, arrY - 0.004f, arrZ - 0.018f, 0.012f, 0.026f, 0.046f, r = IRON_R, g = IRON_G, b = IRON_B)
        m.addOrientedBox(arrX + 0.051f, arrY - 0.004f, arrZ - 0.018f, 0.008f, 0.018f, 0.038f, r = 0.98f, g = 0.16f, b = 0.14f, a = E)

        // 7. Two-Handed Arms Holding Occulus Bolt Carbine Horizontally Across Chest (exact Brother Remus pose!)
        // Right Arm (+Z): holding grip
        buildMarineArm(
            m, s,
            shX = 0f, shY = by + 0.485f, shZ = 0.148f,
            elX = 0.010f, elY = by + 0.370f, elZ = 0.178f,
            hdX = 0.145f, hdY = by + 0.352f, hdZ = 0.088f
        )
        // Left Arm (-Z): supporting forward under-barrel
        buildMarineArm(
            m, s,
            shX = 0f, shY = by + 0.485f, shZ = -0.148f,
            elX = 0.035f, elY = by + 0.365f, elZ = -0.162f,
            hdX = 0.172f, hdY = by + 0.342f, hdZ = -0.068f
        )

        // 8. Occulus Bolt Carbine (pointing left -Z and slightly forward +X, rotYDeg = 72°)
        val gx = 0.180f; val gy = by + 0.392f; val gz = 0.004f
        val gunYaw = 72f
        val gRad = Math.toRadians(gunYaw.toDouble())
        val gCos = kotlin.math.cos(gRad).toFloat()
        val gSin = kotlin.math.sin(gRad).toFloat()
        fun gunBox(lx: Float, ly: Float, lz: Float, sx: Float, sy: Float, sz: Float, rotZDeg: Float = 0f, r: Float, g: Float, b: Float, a: Float = 1f) {
            val wx = gx + lx * gCos + lz * gSin
            val wy = gy + ly
            val wz = gz - lx * gSin + lz * gCos
            m.addOrientedBox(wx, wy, wz, sx, sy, sz, rotYDeg = gunYaw, rotZDeg = rotZDeg, r = r, g = g, b = b, a = a)
        }
        // Heavy Weathered Gunmetal-Silver Carbine Receiver Body
        gunBox(0f, 0f, 0f, 0.235f, 0.072f, 0.044f, r = gunmetalR, g = gunmetalG, b = gunmetalB)
        // Dark ribbed forend + pistol grip
        gunBox(0.065f, -0.028f, 0f, 0.085f, 0.026f, 0.042f, r = IRON_R, g = IRON_G, b = IRON_B)
        gunBox(-0.085f, -0.048f, 0f, 0.038f, 0.056f, 0.032f, rotZDeg = 18f, r = IRON_R, g = IRON_G, b = IRON_B)
        // Curved Sickle Box Magazine underneath
        gunBox(-0.005f, -0.062f, 0f, 0.044f, 0.076f, 0.032f, rotZDeg = -14f, r = gunmetalR * 0.85f, g = gunmetalG * 0.85f, b = gunmetalB * 0.85f)
        // Large Boxy Occulus Targeter Optic Housing mounted on top of receiver (iconic Incursor silhouette!)
        gunBox(-0.012f, 0.064f, 0f, 0.115f, 0.056f, 0.052f, r = gunmetalR * 0.92f, g = gunmetalG * 0.92f, b = gunmetalB * 0.92f)
        gunBox(-0.012f, 0.036f, 0f, 0.135f, 0.018f, 0.038f, r = IRON_R, g = IRON_G, b = IRON_B)
        gunBox(0.046f, 0.066f, 0f, 0.012f, 0.034f, 0.034f, r = 0.95f, g = 0.18f, b = 0.16f, a = E)
        // Heavy Cylindrical Muzzle Brake extending along carbine forward (+lx -> -Z/+X in world)
        val mStartX = gx + 0.115f * gCos
        val mStartZ = gz - 0.115f * gSin
        val mEndX = gx + 0.185f * gCos
        val mEndZ = gz - 0.185f * gSin
        m.addOrientedCylinder(mStartX, gy + 0.006f, mStartZ, mEndX, gy + 0.006f, mEndZ, 0.022f, 0.020f, 8, r = STEEL_R, g = STEEL_G, b = STEEL_B)
    }

    private fun buildMarineLeg(
        m: MeshAccumulator,
        s: Float,
        baseY: Float,
        footX: Float,
        footZ: Float,
        yawDeg: Float,
        isLeft: Boolean,
        isTerm: Boolean
    ) {
        val sideSign = if (isLeft) -1f else 1f
        val greaveBotR = if (isTerm) 0.072f * s else 0.060f * s
        val greaveTopR = if (isTerm) 0.056f * s else 0.045f * s
        val thighR = if (isTerm) 0.062f * s else 0.049f * s

        // Armored Sabaton Boot + Rounded Toe Dome
        m.addOrientedBox(footX, baseY + 0.016f * s, footZ, 0.125f * s, 0.032f * s, 0.082f * s, rotYDeg = yawDeg, r = IRON_R, g = IRON_G, b = IRON_B)
        m.addOrientedEllipsoid(
            footX + 0.018f * s, baseY + 0.028f * s, footZ,
            0.068f * s, 0.042f * s, 0.046f * s,
            rotYDeg = yawDeg, phiEndDeg = 90f, latSegs = 4, lonSegs = 8,
            r = BLUE_R, g = BLUE_G, b = BLUE_B
        )

        // Flared MK X Greave (Shin Armor flaring wider toward ankle!)
        val kneeX = footX * 0.55f + 0.01f * s
        val kneeY = baseY + 0.195f * s
        val kneeZ = footZ * 0.92f
        m.addOrientedCylinder(
            footX, baseY + 0.042f * s, footZ,
            kneeX, kneeY, kneeZ,
            greaveBotR, greaveTopR, segments = 10,
            r = BLUE_R, g = BLUE_G, b = BLUE_B
        )

        // Rounded Knee Cap (Poleyn) + Gold Arch Trim Rim
        m.addOrientedEllipsoid(
            kneeX + 0.034f * s, kneeY, kneeZ,
            0.032f * s, 0.040f * s, 0.038f * s,
            rotYDeg = yawDeg, latSegs = 4, lonSegs = 8,
            r = BLUE_HI_R, g = BLUE_HI_G, b = BLUE_HI_B
        )
        m.addArcTube(
            kneeX + 0.034f * s, kneeY + 0.012f * s, kneeZ,
            0.034f * s, 0.038f * s, 0.008f * s,
            rotYDeg = yawDeg, rotZDeg = 68f,
            startDeg = -90f, endDeg = 90f, arcSegs = 8, tubeSegs = 4,
            r = GOLD_R, g = GOLD_G, b = GOLD_B
        )

        // Right Knee Gold Badge / Left Shin Purity Seal (matching photo!)
        if (!isLeft) {
            m.addOrientedEllipsoid(kneeX + 0.062f * s, kneeY - 0.004f * s, kneeZ, 0.012f * s, 0.016f * s, 0.016f * s, latSegs = 3, lonSegs = 6, r = GOLD_R, g = GOLD_G, b = GOLD_B)
        } else {
            // Crimson Purity Seal + Parchment on outer left greave
            m.addOrientedCylinder(footX + 0.02f * s, baseY + 0.125f * s, footZ - 0.048f * s, footX + 0.02f * s, baseY + 0.125f * s, footZ - 0.062f * s, 0.016f * s, 0.014f * s, 8, r = WAX_R, g = WAX_G, b = WAX_B)
            m.addOrientedBox(footX + 0.008f * s, baseY + 0.088f * s, footZ - 0.056f * s, 0.018f * s, 0.058f * s, 0.006f * s, rotXDeg = -8f, r = PARCH_R, g = PARCH_G, b = PARCH_B)
        }

        // Thigh Plate connecting knee to hip
        val hipX = 0f
        val hipY = baseY + 0.305f * s
        val hipZ = sideSign * 0.068f * s
        m.addOrientedCylinder(kneeX, kneeY + 0.01f * s, kneeZ, hipX, hipY, hipZ, thighR * 0.88f, thighR, 10, r = BLUE_R, g = BLUE_G, b = BLUE_B)
    }

    private fun buildPauldron(
        m: MeshAccumulator,
        s: Float,
        cy: Float,
        cz: Float,
        isLeft: Boolean,
        hasOmega: Boolean
    ) {
        val side = if (isLeft) -1f else 1f
        val tiltX = side * 14f
        // Massive curved blue dome shell
        m.addOrientedEllipsoid(
            0f, cy, cz,
            0.108f * s, 0.098f * s, 0.096f * s,
            rotXDeg = tiltX, phiEndDeg = 108f, latSegs = 5, lonSegs = 12,
            r = BLUE_HI_R, g = BLUE_HI_G, b = BLUE_HI_B
        )
        // Thick Warm Gold Trim Rim around outer/bottom pauldron edge
        m.addArcTube(
            0f, cy - 0.028f * s, cz,
            0.106f * s, 0.094f * s, 0.015f * s,
            rotXDeg = tiltX,
            startDeg = 0f, endDeg = 360f, arcSegs = 14, tubeSegs = 5,
            r = GOLD_R, g = GOLD_G, b = GOLD_B
        )

        if (hasOmega) {
            // Crisp White Ultramarines Omega (Ω) on outer Left Pauldron (-Z)
            val oz = cz - 0.084f * s
            val oy = cy + 0.014f * s
            // U-arch rotated onto XY plane facing -Z, right-side-up Ω (145°..395°)
            m.addArcTube(
                0f, oy + 0.004f * s, oz,
                0.032f * s, 0.032f * s, 0.0085f * s,
                rotXDeg = 90f,
                startDeg = 145f, endDeg = 395f, arcSegs = 10, tubeSegs = 4,
                r = WHITE_R, g = WHITE_G, b = WHITE_B
            )
            // Flared Omega base feet
            m.addOrientedBox(-0.028f * s, oy - 0.016f * s, oz, 0.022f * s, 0.010f * s, 0.014f * s, r = WHITE_R, g = WHITE_G, b = WHITE_B)
            m.addOrientedBox(0.028f * s, oy - 0.016f * s, oz, 0.022f * s, 0.010f * s, 0.014f * s, r = WHITE_R, g = WHITE_G, b = WHITE_B)

            // Crimson Wax Purity Seal & Twin Cream Parchment Strips on front-left pauldron rim (matching photo!)
            m.addOrientedCylinder(
                0.088f * s, cy - 0.035f * s, cz - 0.032f * s,
                0.104f * s, cy - 0.035f * s, cz - 0.038f * s,
                0.018f * s, 0.016f * s, 8, r = WAX_R, g = WAX_G, b = WAX_B
            )
            m.addOrientedBox(0.095f * s, cy - 0.086f * s, cz - 0.034f * s, 0.008f * s, 0.072f * s, 0.022f * s, rotZDeg = -10f, r = PARCH_R, g = PARCH_G, b = PARCH_B)
        }
    }

    private fun buildMarineArm(
        m: MeshAccumulator,
        s: Float,
        shX: Float, shY: Float, shZ: Float,
        elX: Float, elY: Float, elZ: Float,
        hdX: Float, hdY: Float, hdZ: Float
    ) {
        // Dark elbow joint sphere
        m.addOrientedEllipsoid(elX, elY, elZ, 0.036f * s, 0.036f * s, 0.036f * s, latSegs = 3, lonSegs = 6, r = IRON_R, g = IRON_G, b = IRON_B)
        // Upper arm
        m.addOrientedCylinder(shX, shY, shZ, elX, elY, elZ, 0.044f * s, 0.038f * s, 8, r = BLUE_R, g = BLUE_G, b = BLUE_B)
        // Flared forearm vambrace
        m.addOrientedCylinder(elX, elY, elZ, hdX, hdY, hdZ, 0.036f * s, 0.044f * s, 8, r = BLUE_HI_R, g = BLUE_HI_G, b = BLUE_HI_B)
        // Armored gauntlet fist
        m.addOrientedEllipsoid(hdX, hdY, hdZ, 0.034f * s, 0.034f * s, 0.032f * s, latSegs = 3, lonSegs = 6, r = BLUE_R, g = BLUE_G, b = BLUE_B)
    }

    private fun buildBoltRifle(
        m: MeshAccumulator,
        s: Float,
        rx: Float,
        ry: Float,
        rz: Float,
        pitchDeg: Float,
        isPlasma: Boolean
    ) {
        // Casing length along local X rotated by pitchDeg around Z
        val rad = Math.toRadians(pitchDeg.toDouble())
        val cx = kotlin.math.cos(rad).toFloat()
        val cy = kotlin.math.sin(rad).toFloat()
        // Main dark steel receiver body
        m.addOrientedBox(rx, ry, rz, 0.28f * s, 0.068f * s, 0.044f * s, rotZDeg = pitchDeg, r = IRON_R, g = IRON_G, b = IRON_B)
        // Gunmetal upper rail & scope
        m.addOrientedBox(rx - cy * 0.036f * s, ry + cx * 0.036f * s, rz, 0.22f * s, 0.022f * s, 0.036f * s, rotZDeg = pitchDeg, r = STEEL_R * 0.7f, g = STEEL_G * 0.7f, b = STEEL_B * 0.7f)
        m.addOrientedBox(rx - cy * 0.056f * s - cx * 0.02f * s, ry + cx * 0.056f * s - cy * 0.02f * s, rz, 0.09f * s, 0.024f * s, 0.024f * s, rotZDeg = pitchDeg, r = STEEL_R * 0.85f, g = STEEL_G * 0.85f, b = STEEL_B * 0.85f)
        // Vertical magazine
        m.addOrientedBox(rx + cy * 0.046f * s + cx * 0.04f * s, ry - cx * 0.046f * s + cy * 0.04f * s, rz, 0.042f * s, 0.075f * s, 0.032f * s, rotZDeg = pitchDeg + 12f, r = IRON_R * 1.2f, g = IRON_G * 1.2f, b = IRON_B * 1.2f)
        // Barrel shroud & muzzle
        val bStartX = rx + cx * 0.13f * s
        val bStartY = ry + cy * 0.13f * s
        val bEndX = rx + cx * 0.24f * s
        val bEndY = ry + cy * 0.24f * s
        m.addOrientedCylinder(bStartX, bStartY, rz, bEndX, bEndY, rz, 0.017f * s, 0.015f * s, 8, r = STEEL_R, g = STEEL_G, b = STEEL_B)

        if (isPlasma) {
            // Glowing cyan plasma containment coils along top of rifle
            m.addOrientedBox(rx - cy * 0.038f * s + cx * 0.03f * s, ry + cx * 0.038f * s + cy * 0.03f * s, rz, 0.15f * s, 0.036f * s, 0.040f * s, rotZDeg = pitchDeg, r = 0.20f, g = 0.88f, b = 1.0f, a = E)
        } else {
            // Crimson Wax Purity Seal + parchment strip on rifle casing (matching photo!)
            m.addOrientedCylinder(rx + cx * 0.06f * s, ry + cy * 0.06f * s, rz + 0.022f * s, rx + cx * 0.06f * s, ry + cy * 0.06f * s, rz + 0.032f * s, 0.014f * s, 0.012f * s, 8, r = WAX_R, g = WAX_G, b = WAX_B)
            m.addOrientedBox(rx + cx * 0.055f * s, ry + cy * 0.055f * s - 0.032f * s, rz + 0.028f * s, 0.016f * s, 0.052f * s, 0.006f * s, rotZDeg = -6f, r = PARCH_R, g = PARCH_G, b = PARCH_B)
        }
    }

    private fun buildRelicShield(m: MeshAccumulator, s: Float, cx: Float, cy: Float, cz: Float) {
        // Heavy curved Ultramarine Shield + Thick Gold Border + Gold Cross Boss
        m.addOrientedBox(cx, cy, cz, 0.044f * s, 0.34f * s, 0.22f * s, r = BLUE_R, g = BLUE_G, b = BLUE_B)
        m.addOrientedBox(cx + 0.008f * s, cy + 0.165f * s, cz, 0.052f * s, 0.032f * s, 0.235f * s, r = GOLD_R, g = GOLD_G, b = GOLD_B)
        m.addOrientedBox(cx + 0.008f * s, cy - 0.165f * s, cz, 0.052f * s, 0.032f * s, 0.235f * s, r = GOLD_R, g = GOLD_G, b = GOLD_B)
        m.addOrientedBox(cx + 0.008f * s, cy, cz - 0.108f * s, 0.052f * s, 0.345f * s, 0.030f * s, r = GOLD_R, g = GOLD_G, b = GOLD_B)
        m.addOrientedBox(cx + 0.008f * s, cy, cz + 0.108f * s, 0.052f * s, 0.345f * s, 0.030f * s, r = GOLD_R, g = GOLD_G, b = GOLD_B)
        m.addOrientedBox(cx + 0.024f * s, cy, cz, 0.026f * s, 0.26f * s, 0.038f * s, r = GOLD_R, g = GOLD_G, b = GOLD_B)
        m.addOrientedBox(cx + 0.024f * s, cy + 0.03f * s, cz, 0.026f * s, 0.038f * s, 0.16f * s, r = GOLD_R, g = GOLD_G, b = GOLD_B)
        m.addOrientedEllipsoid(cx + 0.038f * s, cy + 0.03f * s, cz, 0.026f * s, 0.028f * s, 0.026f * s, latSegs = 3, lonSegs = 6, r = GOLD_R, g = GOLD_G, b = GOLD_B)
    }

    private fun buildUltramarineDreadnought(m: MeshAccumulator) {
        // 1. Detailed Textured Warzone Base Plinth + Rusted Metal Plates & Crushed Enemy Debris
        m.addCylinder(0f, 0.002f, 0f, 0.38f, 0.36f, 0.04f, 16, 0.12f, 0.11f, 0.10f)
        m.addOrientedBox(0.04f, 0.018f, -0.05f, 0.24f, 0.016f, 0.18f, rotYDeg = 18f, r = 0.42f, g = 0.22f, b = 0.14f)
        m.addOrientedBox(-0.08f, 0.024f, 0.08f, 0.20f, 0.018f, 0.16f, rotYDeg = -24f, r = 0.36f, g = 0.18f, b = 0.11f)
        m.addOrientedEllipsoid(0.02f, 0.022f, 0.12f, 0.08f, 0.035f, 0.055f, latSegs = 3, lonSegs = 6, r = 0.65f, g = 0.12f, b = 0.12f)

        val by = 0.04f

        // 2. Heavy Mechanical Walker Legs (True Mecha Design - No Humanoid Shape)
        for (side in floatArrayOf(-1f, 1f)) {
            val lz = side * 0.175f
            // Wide Industrial Foot Sabaton (Heavy armored treads/toes)
            m.addOrientedBox(0.04f, by + 0.035f, lz, 0.28f, 0.07f, 0.18f, r = IRON_R, g = IRON_G, b = IRON_B)
            m.addOrientedBox(0.14f, by + 0.05f, lz, 0.09f, 0.07f, 0.14f, r = STEEL_R, g = STEEL_G, b = STEEL_B)
            // Heavy Lower Greave Hydraulic Armor Block
            m.addOrientedBox(0f, by + 0.18f, lz, 0.18f, 0.22f, 0.14f, r = BLUE_R, g = BLUE_G, b = BLUE_B)
            // External Hydraulic Piston Struts
            m.addOrientedCylinder(0.05f, by + 0.07f, lz + side * 0.06f, -0.05f, by + 0.28f, lz + side * 0.06f, 0.022f, 0.018f, 6, r = STEEL_R, g = STEEL_G, b = STEEL_B)
            // Heavy Knee Joint Housing & Armor Plate
            m.addOrientedBox(0.02f, by + 0.32f, lz, 0.14f, 0.12f, 0.16f, r = IRON_R, g = IRON_G, b = IRON_B)
            m.addOrientedEllipsoid(0.06f, by + 0.32f, lz, 0.065f, 0.072f, 0.072f, latSegs = 4, lonSegs = 8, r = GOLD_R, g = GOLD_G, b = GOLD_B)
            // Upper Thigh Mecha Casing
            m.addOrientedCylinder(0.02f, by + 0.38f, lz, 0f, by + 0.52f, lz * 0.85f, 0.095f, 0.11f, 10, r = BLUE_R, g = BLUE_G, b = BLUE_B)
        }

        // 3. Heavy Armored Waist / Hip Chassis Block
        m.addOrientedBox(0f, by + 0.53f, 0f, 0.34f, 0.14f, 0.32f, r = IRON_R, g = IRON_G, b = IRON_B)

        // 4. Massive Boxy Sarcophagus Torso (True Dreadnought Mecha Body)
        m.addOrientedBox(0f, by + 0.74f, 0f, 0.52f, 0.42f, 0.56f, r = BLUE_R, g = BLUE_G, b = BLUE_B)
        // Upper Cowling Slope & Gold Trim
        m.addOrientedBox(0f, by + 0.97f, 0f, 0.48f, 0.05f, 0.52f, r = GOLD_R, g = GOLD_G, b = GOLD_B)

        // Central Gold Sarcophagus Door + Imperial Aquila + Glowing Cyan Optic Visor
        m.addOrientedBox(0.25f, by + 0.74f, 0f, 0.07f, 0.30f, 0.26f, r = BLUE_DK_R, g = BLUE_DK_G, b = BLUE_DK_B)
        m.addOrientedEllipsoid(0.27f, by + 0.78f, 0f, 0.038f, 0.042f, 0.038f, latSegs = 3, lonSegs = 6, r = GOLD_R, g = GOLD_G, b = GOLD_B)
        m.addOrientedBox(0.27f, by + 0.80f, -0.09f, 0.032f, 0.036f, 0.14f, rotXDeg = 18f, rotYDeg = 16f, r = GOLD_R, g = GOLD_G, b = GOLD_B)
        m.addOrientedBox(0.27f, by + 0.80f, 0.09f, 0.032f, 0.036f, 0.14f, rotXDeg = -18f, rotYDeg = -16f, r = GOLD_R, g = GOLD_G, b = GOLD_B)
        // Glowing Cyan Optic Visor Slot
        m.addOrientedBox(0.288f, by + 0.79f, 0f, 0.036f, 0.052f, 0.16f, r = 0.24f, g = 0.90f, b = 1.0f, a = E)

        // 5. Twin Heavy Exhaust Stacks on Rear Cowling
        for (side in floatArrayOf(-1f, 1f)) {
            val sz = side * 0.16f
            m.addOrientedCylinder(-0.18f, by + 0.96f, sz, -0.24f, by + 1.24f, sz * 1.2f, 0.072f, 0.062f, 8, r = IRON_R, g = IRON_G, b = IRON_B)
            m.addOrientedCylinder(-0.24f, by + 1.24f, sz * 1.2f, -0.26f, by + 1.30f, sz * 1.2f, 0.065f, 0.065f, 8, r = GOLD_R, g = GOLD_G, b = GOLD_B)
        }

        // 6. Massive Left Shoulder Pauldron (+ Gold Trim + White Laurel Wreath Ω + Purity Seal)
        val lpsz = -0.38f
        val lpsy = by + 0.86f
        m.addOrientedBox(0.02f, lpsy, lpsz, 0.20f, 0.18f, 0.18f, rotXDeg = 16f, r = BLUE_HI_R, g = BLUE_HI_G, b = BLUE_HI_B)
        m.addArcTube(0.02f, lpsy - 0.042f, lpsz, 0.18f, 0.16f, 0.024f, rotXDeg = 16f, startDeg = 0f, endDeg = 360f, arcSegs = 14, tubeSegs = 5, r = GOLD_R, g = GOLD_G, b = GOLD_B)
        // White Laurel Wreath + Omega (Ω) on Pauldron Face
        m.addArcTube(0.09f, lpsy + 0.02f, lpsz, 0.06f, 0.06f, 0.014f, rotXDeg = 90f, rotYDeg = 90f, startDeg = 140f, endDeg = 400f, arcSegs = 12, tubeSegs = 5, r = WHITE_R, g = WHITE_G, b = WHITE_B)
        m.addOrientedBox(0.09f, lpsy - 0.03f, lpsz - 0.05f, 0.036f, 0.016f, 0.024f, r = WHITE_R, g = WHITE_G, b = WHITE_B)
        m.addOrientedBox(0.09f, lpsy - 0.03f, lpsz + 0.05f, 0.036f, 0.016f, 0.024f, r = WHITE_R, g = WHITE_G, b = WHITE_B)
        // Purity Seal
        m.addOrientedCylinder(0.14f, lpsy - 0.04f, lpsz - 0.08f, 0.16f, lpsy - 0.04f, lpsz - 0.09f, 0.026f, 0.024f, 8, r = WAX_R, g = WAX_G, b = WAX_B)
        m.addOrientedBox(0.15f, lpsy - 0.13f, lpsz - 0.085f, 0.012f, 0.11f, 0.032f, rotZDeg = -8f, r = PARCH_R, g = PARCH_G, b = PARCH_B)

        // 7. Left Arm: Massive Articulated Siege Power Fist
        m.addOrientedBox(0.20f, by + 0.68f, -0.38f, 0.40f, 0.26f, 0.22f, r = BLUE_R, g = BLUE_G, b = BLUE_B)
        m.addOrientedBox(0.32f, by + 0.68f, -0.46f, 0.32f, 0.38f, 0.06f, r = GOLD_R, g = GOLD_G, b = GOLD_B)
        m.addOrientedBox(0.44f, by + 0.58f, -0.38f, 0.24f, 0.28f, 0.26f, r = BLUE_HI_R, g = BLUE_HI_G, b = BLUE_HI_B)
        for (fingerIdx in 0 until 4) {
            val fz = -0.48f + fingerIdx * 0.075f
            m.addOrientedBox(0.58f, by + 0.58f + (fingerIdx - 1.5f) * 0.03f, fz, 0.16f, 0.06f, 0.06f, r = IRON_R, g = IRON_G, b = IRON_B)
            m.addOrientedBox(0.67f, by + 0.58f + (fingerIdx - 1.5f) * 0.03f, fz, 0.07f, 0.05f, 0.05f, r = 0.22f, g = 0.88f, b = 1.0f, a = E)
        }

        // 8. Right Arm: Heavy Rotary Gatling Cannon + Ammunition Feed Box
        val rpsz = 0.38f
        val rpsy = by + 0.86f
        m.addOrientedBox(0.02f, rpsy, rpsz, 0.20f, 0.18f, 0.18f, rotXDeg = -16f, r = BLUE_HI_R, g = BLUE_HI_G, b = BLUE_HI_B)
        m.addArcTube(0.02f, rpsy - 0.042f, rpsz, 0.18f, 0.16f, 0.024f, rotXDeg = -16f, startDeg = 0f, endDeg = 360f, arcSegs = 14, tubeSegs = 5, r = GOLD_R, g = GOLD_G, b = GOLD_B)

        m.addOrientedBox(0.22f, by + 0.68f, 0.38f, 0.42f, 0.22f, 0.22f, r = IRON_R, g = IRON_G, b = IRON_B)
        m.addOrientedBox(0.25f, by + 0.85f, 0.38f, 0.20f, 0.16f, 0.18f, r = BLUE_DK_R, g = BLUE_DK_G, b = BLUE_DK_B)
        m.addOrientedCylinder(0.42f, by + 0.68f, 0.38f, 0.70f, by + 0.68f, 0.38f, 0.064f, 0.058f, 12, r = STEEL_R, g = STEEL_G, b = STEEL_B)
        for (b in 0 until 4) {
            val ba = (b * 90.0 * Math.PI / 180.0).toFloat()
            val bx = 0.42f
            val byOff = by + 0.68f + kotlin.math.sin(ba.toDouble()).toFloat() * 0.026f
            val bzOff = 0.38f + kotlin.math.cos(ba.toDouble()).toFloat() * 0.026f
            m.addOrientedCylinder(bx, byOff, bzOff, bx + 0.32f, byOff, bzOff, 0.016f, 0.016f, 6, r = IRON_R, g = IRON_G, b = IRON_B)
        }
    }

    // Hive Fleet Leviathan Tyranids Authentic Palette
    private val FLESH_R = 0.84f; private val FLESH_G = 0.72f; private val FLESH_B = 0.72f
    private val FLESH_SHADE_R = 0.68f; private val FLESH_SHADE_G = 0.50f; private val FLESH_SHADE_B = 0.54f
    private val CHITIN_R = 0.26f; private val CHITIN_G = 0.11f; private val CHITIN_B = 0.34f
    private val CHITIN_HI_R = 0.50f; private val CHITIN_HI_G = 0.20f; private val CHITIN_HI_B = 0.42f
    private val TALON_DK_R = 0.15f; private val TALON_DK_G = 0.08f; private val TALON_DK_B = 0.11f
    private val TALON_TIP_R = 0.64f; private val TALON_TIP_G = 0.14f; private val TALON_TIP_B = 0.18f
    private val TENDRIL_R = 0.92f; private val TENDRIL_G = 0.42f; private val TENDRIL_B = 0.18f

    private fun buildTermagant(m: MeshAccumulator) {
        val s = 0.92f
        // Compact desert/ash tactical base
        m.addCylinder(0f, 0.002f, 0f, 0.16f * s, 0.145f * s, 0.022f, 10, 0.13f, 0.10f, 0.12f)
        val by = 0.022f

        // Agile Sprinting Digitigrade Hind Legs (staggered stride)
        for (side in floatArrayOf(-1f, 1f)) {
            val z = side * 0.082f * s
            val fOff = if (side < 0f) 0.035f * s else -0.045f * s
            m.addOrientedCylinder(fOff - 0.02f * s, by + 0.018f * s, z, fOff - 0.07f * s, by + 0.115f * s, z, 0.022f * s, 0.028f * s, 8, r = FLESH_SHADE_R, g = FLESH_SHADE_G, b = FLESH_SHADE_B)
            m.addOrientedCylinder(fOff - 0.07f * s, by + 0.115f * s, z, -0.02f * s, by + 0.21f * s, z * 0.78f, 0.030f * s, 0.042f * s, 8, r = FLESH_R, g = FLESH_G, b = FLESH_B)
            m.addOrientedEllipsoid(fOff, by + 0.014f * s, z, 0.046f * s, 0.018f * s, 0.030f * s, phiEndDeg = 90f, latSegs = 3, lonSegs = 6, r = TALON_DK_R, g = TALON_DK_G, b = TALON_DK_B)
        }

        // Low-slung Horizontal Ribbed Torso + Segmented Purple Chitin Dorsal Plates
        m.addOrientedEllipsoid(0.03f * s, by + 0.215f * s, 0f, 0.145f * s, 0.076f * s, 0.078f * s, rotZDeg = -14f, latSegs = 5, lonSegs = 10, r = FLESH_R, g = FLESH_G, b = FLESH_B)
        m.addOrientedEllipsoid(0.02f * s, by + 0.258f * s, 0f, 0.155f * s, 0.068f * s, 0.088f * s, rotZDeg = -14f, phiEndDeg = 95f, latSegs = 4, lonSegs = 10, r = CHITIN_R, g = CHITIN_G, b = CHITIN_B)
        // Edge-highlighted chitin ridge plates along spine
        for (i in 0 until 3) {
            val px = (-0.06f + i * 0.065f) * s
            m.addOrientedBox(px, by + 0.302f * s - i * 0.008f * s, 0f, 0.052f * s, 0.018f * s, 0.076f * s, rotZDeg = -16f, r = CHITIN_HI_R, g = CHITIN_HI_G, b = CHITIN_HI_B)
        }

        // Long Counter-Balancing Tail
        m.addOrientedCylinder(-0.09f * s, by + 0.19f * s, 0f, -0.23f * s, by + 0.16f * s, 0f, 0.034f * s, 0.022f * s, 8, r = FLESH_SHADE_R, g = FLESH_SHADE_G, b = FLESH_SHADE_B)
        m.addOrientedCylinder(-0.23f * s, by + 0.16f * s, 0f, -0.34f * s, by + 0.21f * s, 0f, 0.022f * s, 0.008f * s, 6, r = CHITIN_R, g = CHITIN_G, b = CHITIN_B)

        // Swept Gaunt Head + Extended Chitin Head Crest + Bright Amber Eyes
        m.addOrientedEllipsoid(0.17f * s, by + 0.255f * s, 0f, 0.095f * s, 0.048f * s, 0.048f * s, rotZDeg = -8f, latSegs = 4, lonSegs = 8, r = FLESH_R, g = FLESH_G, b = FLESH_B)
        m.addOrientedBox(0.125f * s, by + 0.295f * s, 0f, 0.11f * s, 0.024f * s, 0.068f * s, rotZDeg = 14f, r = CHITIN_R, g = CHITIN_G, b = CHITIN_B)
        m.addOrientedEllipsoid(0.22f * s, by + 0.262f * s, -0.028f * s, 0.014f * s, 0.011f * s, 0.011f * s, latSegs = 3, lonSegs = 6, r = 1.0f, g = 0.62f, b = 0.12f, a = E)
        m.addOrientedEllipsoid(0.22f * s, by + 0.262f * s, 0.028f * s, 0.014f * s, 0.011f * s, 0.011f * s, latSegs = 3, lonSegs = 6, r = 1.0f, g = 0.62f, b = 0.12f, a = E)

        // Symbiote Bio-Fleshborer gripped under thorax with both fore-arms + ammo-sac + dark organic barrel
        for (side in floatArrayOf(-1f, 1f)) {
            m.addOrientedCylinder(0.06f * s, by + 0.20f * s, side * 0.065f * s, 0.14f * s, by + 0.155f * s, side * 0.036f * s, 0.020f * s, 0.016f * s, 6, r = FLESH_R, g = FLESH_G, b = FLESH_B)
        }
        m.addOrientedEllipsoid(0.16f * s, by + 0.155f * s, 0f, 0.115f * s, 0.042f * s, 0.044f * s, latSegs = 4, lonSegs = 8, r = CHITIN_HI_R, g = CHITIN_HI_G, b = CHITIN_HI_B)
        m.addOrientedEllipsoid(0.14f * s, by + 0.115f * s, 0f, 0.048f * s, 0.032f * s, 0.034f * s, latSegs = 3, lonSegs = 6, r = TENDRIL_R * 0.78f, g = TENDRIL_G * 0.78f, b = TENDRIL_B * 0.78f)
        m.addOrientedCylinder(0.24f * s, by + 0.162f * s, 0f, 0.37f * s, by + 0.168f * s, 0f, 0.022f * s, 0.016f * s, 8, r = TALON_DK_R, g = TALON_DK_G, b = TALON_DK_B)
    }

    private fun buildHormagaunt(m: MeshAccumulator) {
        val s = 0.98f
        m.addCylinder(0f, 0.002f, 0f, 0.165f * s, 0.15f * s, 0.022f, 10, 0.13f, 0.09f, 0.13f)
        val by = 0.022f

        // Bounding Sprint Legs (Left foot pushing off turf, Right leg tucked high in mid-stride!)
        // Left leg grounded push-off
        m.addOrientedCylinder(-0.07f * s, by + 0.015f * s, -0.085f * s, -0.14f * s, by + 0.13f * s, -0.085f * s, 0.024f * s, 0.030f * s, 8, r = FLESH_SHADE_R, g = FLESH_SHADE_G, b = FLESH_SHADE_B)
        m.addOrientedCylinder(-0.14f * s, by + 0.13f * s, -0.085f * s, -0.02f * s, by + 0.24f * s, -0.068f * s, 0.032f * s, 0.046f * s, 8, r = FLESH_R, g = FLESH_G, b = FLESH_B)
        m.addOrientedEllipsoid(-0.05f * s, by + 0.015f * s, -0.085f * s, 0.052f * s, 0.020f * s, 0.032f * s, phiEndDeg = 90f, latSegs = 3, lonSegs = 6, r = TALON_DK_R, g = TALON_DK_G, b = TALON_DK_B)
        // Right leg tucked mid-leap forward
        m.addOrientedCylinder(0.05f * s, by + 0.095f * s, 0.085f * s, -0.04f * s, by + 0.175f * s, 0.085f * s, 0.024f * s, 0.032f * s, 8, r = FLESH_SHADE_R, g = FLESH_SHADE_G, b = FLESH_SHADE_B)
        m.addOrientedCylinder(-0.04f * s, by + 0.175f * s, 0.085f * s, 0.02f * s, by + 0.25f * s, 0.068f * s, 0.032f * s, 0.046f * s, 8, r = FLESH_R, g = FLESH_G, b = FLESH_B)

        // Forward-Lunging Sleek Torso + Sharp Swept Carapace
        m.addOrientedEllipsoid(0.045f * s, by + 0.26f * s, 0f, 0.15f * s, 0.072f * s, 0.076f * s, rotZDeg = 18f, latSegs = 5, lonSegs = 10, r = FLESH_R, g = FLESH_G, b = FLESH_B)
        m.addOrientedEllipsoid(0.035f * s, by + 0.295f * s, 0f, 0.16f * s, 0.062f * s, 0.084f * s, rotZDeg = 18f, phiEndDeg = 95f, latSegs = 4, lonSegs = 10, r = CHITIN_R, g = CHITIN_G, b = CHITIN_B)

        // Long Whip Tail arching behind
        m.addOrientedCylinder(-0.08f * s, by + 0.22f * s, 0f, -0.25f * s, by + 0.20f * s, 0f, 0.034f * s, 0.020f * s, 8, r = FLESH_SHADE_R, g = FLESH_SHADE_G, b = FLESH_SHADE_B)
        m.addOrientedCylinder(-0.25f * s, by + 0.20f * s, 0f, -0.40f * s, by + 0.28f * s, 0f, 0.020f * s, 0.006f * s, 6, r = CHITIN_HI_R, g = CHITIN_HI_G, b = CHITIN_HI_B)

        // Snarling Swept Predator Skull
        m.addOrientedEllipsoid(0.20f * s, by + 0.305f * s, 0f, 0.105f * s, 0.048f * s, 0.048f * s, rotZDeg = -6f, latSegs = 4, lonSegs = 8, r = FLESH_R, g = FLESH_G, b = FLESH_B)
        m.addOrientedBox(0.155f * s, by + 0.345f * s, 0f, 0.12f * s, 0.024f * s, 0.064f * s, rotZDeg = 16f, r = CHITIN_HI_R, g = CHITIN_HI_G, b = CHITIN_HI_B)
        m.addOrientedEllipsoid(0.26f * s, by + 0.312f * s, -0.026f * s, 0.015f * s, 0.011f * s, 0.011f * s, latSegs = 3, lonSegs = 6, r = 1.0f, g = 0.50f, b = 0.08f, a = E)
        m.addOrientedEllipsoid(0.26f * s, by + 0.312f * s, 0.026f * s, 0.015f * s, 0.011f * s, 0.011f * s, latSegs = 3, lonSegs = 6, r = 1.0f, g = 0.50f, b = 0.08f, a = E)

        // Paired Long Razor Scything Talons Reaching Far Ahead to Slash!
        for (side in floatArrayOf(-1f, 1f)) {
            val sz = side * 0.088f * s
            m.addOrientedCylinder(0.10f * s, by + 0.27f * s, sz, 0.21f * s, by + 0.22f * s, sz * 1.32f, 0.026f * s, 0.020f * s, 6, r = FLESH_R, g = FLESH_G, b = FLESH_B)
            m.addOrientedCylinder(0.21f * s, by + 0.22f * s, sz * 1.32f, 0.42f * s, by + 0.32f * s, sz * 0.92f, 0.022f * s, 0.004f * s, 6, r = TALON_TIP_R, g = TALON_TIP_G, b = TALON_TIP_B)
            // Secondary lower grasping talons
            m.addOrientedCylinder(0.08f * s, by + 0.21f * s, side * 0.068f * s, 0.19f * s, by + 0.16f * s, side * 0.09f * s, 0.018f * s, 0.005f * s, 6, r = TALON_DK_R, g = TALON_DK_G, b = TALON_DK_B)
        }
    }

    private fun buildTyranidWarrior(m: MeshAccumulator) {
        val s = 1.28f
        m.addCylinder(0f, 0.002f, 0f, 0.20f * s, 0.185f * s, 0.026f, 12, 0.13f, 0.10f, 0.14f)
        val by = 0.026f

        // Heavy Synapse Stalker Legs with Chitin Thigh & Shin Armor
        for (side in floatArrayOf(-1f, 1f)) {
            val z = side * 0.105f * s
            m.addOrientedCylinder(-0.02f * s, by + 0.02f * s, z, -0.075f * s, by + 0.16f * s, z, 0.034f * s, 0.042f * s, 8, r = FLESH_SHADE_R, g = FLESH_SHADE_G, b = FLESH_SHADE_B)
            m.addOrientedCylinder(-0.075f * s, by + 0.16f * s, z, -0.01f * s, by + 0.29f * s, z * 0.85f, 0.045f * s, 0.056f * s, 8, r = FLESH_R, g = FLESH_G, b = FLESH_B)
            m.addOrientedBox(-0.03f * s, by + 0.20f * s, z + side * 0.03f * s, 0.062f * s, 0.11f * s, 0.036f * s, rotZDeg = 18f, r = CHITIN_R, g = CHITIN_G, b = CHITIN_B)
            m.addOrientedEllipsoid(0.01f * s, by + 0.018f * s, z, 0.064f * s, 0.024f * s, 0.044f * s, phiEndDeg = 90f, latSegs = 3, lonSegs = 6, r = TALON_DK_R, g = TALON_DK_G, b = TALON_DK_B)
        }

        // Tall Upright Armored Torso & Ribbed Exoskeleton
        m.addOrientedEllipsoid(0f, by + 0.36f * s, 0f, 0.115f * s, 0.145f * s, 0.115f * s, rotZDeg = -8f, latSegs = 5, lonSegs = 10, r = FLESH_R, g = FLESH_G, b = FLESH_B)
        m.addOrientedBox(-0.025f * s, by + 0.38f * s, 0f, 0.135f * s, 0.24f * s, 0.20f * s, rotZDeg = -8f, r = CHITIN_R, g = CHITIN_G, b = CHITIN_B)
        // Broad Armored Shoulder Carapace Plates + 3 Dorsal Spore Chimneys
        for (side in floatArrayOf(-1f, 1f)) {
            m.addOrientedBox(-0.01f * s, by + 0.46f * s, side * 0.14f * s, 0.13f * s, 0.065f * s, 0.11f * s, rotXDeg = side * 22f, r = CHITIN_HI_R, g = CHITIN_HI_G, b = CHITIN_HI_B)
            m.addOrientedCylinder(-0.06f * s, by + 0.44f * s, side * 0.065f * s, -0.14f * s, by + 0.56f * s, side * 0.088f * s, 0.028f * s, 0.014f * s, 6, r = CHITIN_R, g = CHITIN_G, b = CHITIN_B)
        }
        m.addOrientedCylinder(-0.05f * s, by + 0.46f * s, 0f, -0.13f * s, by + 0.61f * s, 0f, 0.032f * s, 0.014f * s, 6, r = CHITIN_HI_R, g = CHITIN_HI_G, b = CHITIN_HI_B)

        // Heavy Armored Tail
        m.addOrientedCylinder(-0.08f * s, by + 0.24f * s, 0f, -0.22f * s, by + 0.18f * s, 0f, 0.048f * s, 0.028f * s, 8, r = CHITIN_R, g = CHITIN_G, b = CHITIN_B)
        m.addOrientedCylinder(-0.22f * s, by + 0.18f * s, 0f, -0.32f * s, by + 0.22f * s, 0f, 0.028f * s, 0.010f * s, 6, r = TALON_DK_R, g = TALON_DK_G, b = TALON_DK_B)

        // Horned Warrior Crest Head + Mandibles + Glowing Violet Synapse Eyes
        m.addOrientedEllipsoid(0.085f * s, by + 0.495f * s, 0f, 0.088f * s, 0.062f * s, 0.066f * s, latSegs = 4, lonSegs = 8, r = FLESH_R, g = FLESH_G, b = FLESH_B)
        m.addOrientedBox(0.055f * s, by + 0.545f * s, 0f, 0.145f * s, 0.038f * s, 0.140f * s, rotZDeg = 18f, r = CHITIN_HI_R, g = CHITIN_HI_G, b = CHITIN_HI_B)
        m.addOrientedCylinder(0.14f * s, by + 0.545f * s, 0f, 0.21f * s, by + 0.625f * s, 0f, 0.018f * s, 0.005f * s, 6, r = TALON_TIP_R, g = TALON_TIP_G, b = TALON_TIP_B)
        m.addOrientedEllipsoid(0.145f * s, by + 0.505f * s, -0.032f * s, 0.016f * s, 0.012f * s, 0.012f * s, latSegs = 3, lonSegs = 6, r = 0.85f, g = 0.35f, b = 1.0f, a = E)
        m.addOrientedEllipsoid(0.145f * s, by + 0.505f * s, 0.032f * s, 0.016f * s, 0.012f * s, 0.012f * s, latSegs = 3, lonSegs = 6, r = 0.85f, g = 0.35f, b = 1.0f, a = E)

        // Upper Arm Pair: Twin Massive Crimson-Hilt Tyranid BONESWORDS
        for (side in floatArrayOf(-1f, 1f)) {
            val sz = side * 0.145f * s
            m.addOrientedCylinder(0.03f * s, by + 0.44f * s, sz, 0.14f * s, by + 0.38f * s, sz * 1.2f, 0.032f * s, 0.026f * s, 8, r = FLESH_R, g = FLESH_G, b = FLESH_B)
            // Serrated Chitin Bonesword Blade
            m.addOrientedBox(0.28f * s, by + 0.46f * s, sz * 1.15f, 0.34f * s, 0.052f * s, 0.020f * s, rotZDeg = 28f, rotYDeg = -side * 12f, r = TALON_DK_R, g = TALON_DK_G, b = TALON_DK_B)
            m.addOrientedBox(0.30f * s, by + 0.47f * s, sz * 1.15f, 0.32f * s, 0.018f * s, 0.022f * s, rotZDeg = 28f, rotYDeg = -side * 12f, r = TALON_TIP_R, g = TALON_TIP_G, b = TALON_TIP_B)
        }
        // Lower Arm Pair: Rendering Claws
        for (side in floatArrayOf(-1f, 1f)) {
            val sz = side * 0.115f * s
            m.addOrientedCylinder(0.04f * s, by + 0.31f * s, sz, 0.16f * s, by + 0.28f * s, sz * 1.25f, 0.024f * s, 0.016f * s, 6, r = FLESH_SHADE_R, g = FLESH_SHADE_G, b = FLESH_SHADE_B)
            m.addOrientedCylinder(0.16f * s, by + 0.28f * s, sz * 1.25f, 0.26f * s, by + 0.32f * s, sz * 1.05f, 0.018f * s, 0.004f * s, 6, r = TALON_DK_R, g = TALON_DK_G, b = TALON_DK_B)
        }
    }

    private fun buildVonRyansLeaper(m: MeshAccumulator) {
        val s = 1.15f
        // 1. Scenic Tactical Rubble Base (matching Leviathan Leaper photo!)
        m.addCylinder(0f, 0.002f, 0f, 0.195f * s, 0.180f * s, 0.024f, 12, 0.13f, 0.10f, 0.09f)
        m.addOrientedBox(0.05f * s, 0.030f, -0.04f * s, 0.12f * s, 0.032f, 0.10f * s, rotYDeg = 18f, r = 0.28f, g = 0.26f, b = 0.24f)
        m.addOrientedEllipsoid(-0.07f * s, 0.028f, 0.06f * s, 0.06f * s, 0.022f, 0.05f * s, latSegs = 3, lonSegs = 6, r = 0.24f, g = 0.22f, b = 0.20f)
        val by = 0.036f

        // 2. Dynamic Coiled Digitigrade Hunter Legs + Segmented Carapace Shin Plates (left planted, right coiled in ambush stride)
        // Left Leg (-Z, forward planted on rock)
        m.addOrientedCylinder(0.05f * s, by + 0.015f * s, -0.090f * s, -0.035f * s, by + 0.145f * s, -0.102f * s, 0.026f * s, 0.034f * s, 8, r = FLESH_SHADE_R, g = FLESH_SHADE_G, b = FLESH_SHADE_B)
        m.addOrientedCylinder(-0.035f * s, by + 0.145f * s, -0.102f * s, 0.015f * s, by + 0.260f * s, -0.075f * s, 0.036f * s, 0.048f * s, 8, r = FLESH_R, g = FLESH_G, b = FLESH_B)
        m.addOrientedBox(-0.015f * s, by + 0.185f * s, -0.115f * s, 0.054f * s, 0.11f * s, 0.032f * s, rotZDeg = -22f, r = CHITIN_R, g = CHITIN_G, b = CHITIN_B)
        m.addOrientedEllipsoid(0.075f * s, by + 0.012f * s, -0.090f * s, 0.054f * s, 0.020f * s, 0.036f * s, phiEndDeg = 90f, latSegs = 3, lonSegs = 6, r = TALON_DK_R, g = TALON_DK_G, b = TALON_DK_B)

        // Right Leg (+Z, coiled rear-up)
        m.addOrientedCylinder(-0.045f * s, by + 0.025f * s, 0.095f * s, -0.125f * s, by + 0.145f * s, 0.105f * s, 0.026f * s, 0.034f * s, 8, r = FLESH_SHADE_R, g = FLESH_SHADE_G, b = FLESH_SHADE_B)
        m.addOrientedCylinder(-0.125f * s, by + 0.145f * s, 0.105f * s, -0.02f * s, by + 0.255f * s, 0.075f * s, 0.036f * s, 0.048f * s, 8, r = FLESH_R, g = FLESH_G, b = FLESH_B)
        m.addOrientedBox(-0.07f * s, by + 0.19f * s, 0.118f * s, 0.056f * s, 0.11f * s, 0.032f * s, rotZDeg = 20f, r = CHITIN_R, g = CHITIN_G, b = CHITIN_B)
        m.addOrientedEllipsoid(-0.025f * s, by + 0.020f * s, 0.095f * s, 0.052f * s, 0.020f * s, 0.034f * s, phiEndDeg = 90f, latSegs = 3, lonSegs = 6, r = TALON_DK_R, g = TALON_DK_G, b = TALON_DK_B)

        // 3. Crouched Agile Flesh Torso & Overlapping Layered Chitin Carapace + Magenta Ridges
        m.addOrientedEllipsoid(0.035f * s, by + 0.285f * s, 0f, 0.135f * s, 0.088f * s, 0.086f * s, rotZDeg = 16f, latSegs = 5, lonSegs = 10, r = FLESH_R, g = FLESH_G, b = FLESH_B)
        m.addOrientedEllipsoid(0.022f * s, by + 0.325f * s, 0f, 0.145f * s, 0.076f * s, 0.096f * s, rotZDeg = 16f, phiEndDeg = 102f, latSegs = 5, lonSegs = 10, r = CHITIN_R, g = CHITIN_G, b = CHITIN_B)
        // Stepped Leviathan Magenta Carapace Ridges
        for (i in 0 until 4) {
            val rx = (-0.06f + i * 0.055f) * s
            val ry = by + (0.365f + i * 0.012f) * s
            m.addOrientedBox(rx, ry, 0f, 0.048f * s, 0.020f * s, 0.112f * s - i * 0.008f * s, rotZDeg = 20f, r = CHITIN_HI_R, g = CHITIN_HI_G, b = CHITIN_HI_B)
        }

        // 4. Sweeping Curved Armored Bladed Tail (matching photo!)
        m.addOrientedCylinder(-0.08f * s, by + 0.255f * s, 0f, -0.22f * s, by + 0.195f * s, -0.02f * s, 0.040f * s, 0.026f * s, 8, r = FLESH_R, g = FLESH_G, b = FLESH_B)
        m.addOrientedCylinder(-0.22f * s, by + 0.195f * s, -0.02f * s, -0.34f * s, by + 0.145f * s, -0.04f * s, 0.026f * s, 0.016f * s, 8, r = CHITIN_R, g = CHITIN_G, b = CHITIN_B)
        m.addOrientedCylinder(-0.34f * s, by + 0.145f * s, -0.04f * s, -0.43f * s, by + 0.215f * s, -0.02f * s, 0.016f * s, 0.004f * s, 6, r = TALON_TIP_R, g = TALON_TIP_G, b = TALON_TIP_B)

        // 5. Iconic Von Ryan's Leaper Stalker Skull: Swept Back Crest + ORANGE-CORAL Feeder Tendrils!
        val hx = 0.175f * s
        val hy = by + 0.345f * s
        m.addOrientedEllipsoid(hx, hy, 0f, 0.095f * s, 0.050f * s, 0.052f * s, rotZDeg = -14f, latSegs = 4, lonSegs = 8, r = FLESH_R, g = FLESH_G, b = FLESH_B)
        // High Swept-Back Lictor/Leaper Chitin Cranial Crest
        m.addOrientedBox(hx - 0.028f * s, hy + 0.044f * s, 0f, 0.140f * s, 0.028f * s, 0.072f * s, rotZDeg = 22f, r = CHITIN_HI_R, g = CHITIN_HI_G, b = CHITIN_HI_B)
        m.addOrientedCylinder(hx - 0.01f * s, hy + 0.052f * s, 0f, hx - 0.09f * s, hy + 0.105f * s, 0f, 0.020f * s, 0.005f * s, 6, r = CHITIN_R, g = CHITIN_G, b = CHITIN_B)
        // Fierce Glowing Eyes
        m.addOrientedEllipsoid(hx + 0.055f * s, hy + 0.010f * s, -0.028f * s, 0.015f * s, 0.010f * s, 0.010f * s, latSegs = 3, lonSegs = 6, r = 1.0f, g = 0.65f, b = 0.15f, a = E)
        m.addOrientedEllipsoid(hx + 0.055f * s, hy + 0.010f * s, 0.028f * s, 0.015f * s, 0.010f * s, 0.010f * s, latSegs = 3, lonSegs = 6, r = 1.0f, g = 0.65f, b = 0.15f, a = E)

        // Signature Bright Orange-Coral Facial Feeder Tendrils (4-tendril undulating cluster hanging forward-down!)
        for (tIdx in 0 until 4) {
            val tz = (tIdx - 1.5f) * 0.022f * s
            val lenScale = if (tIdx == 1 || tIdx == 2) 1.0f else 0.78f
            val mx = hx + 0.078f * s
            val my = hy - 0.025f * s
            val midX = mx + 0.036f * s * lenScale
            val midY = my - 0.048f * s * lenScale
            val tipX = midX + 0.012f * s * lenScale
            val tipY = midY - 0.052f * s * lenScale
            m.addOrientedCylinder(mx, my, tz, midX, midY, tz * 1.2f, 0.014f * s, 0.010f * s, 6, r = TENDRIL_R, g = TENDRIL_G, b = TENDRIL_B)
            m.addOrientedCylinder(midX, midY, tz * 1.2f, tipX, tipY, tz * 0.85f, 0.010f * s, 0.004f * s, 6, r = TENDRIL_R * 1.05f, g = TENDRIL_G * 0.80f, b = TENDRIL_B * 0.75f)
        }

        // 6. Signature Giant Towering Upper Mantis Scything Talons (arching high above shoulders & sweeping down-forward!)
        for (side in floatArrayOf(-1f, 1f)) {
            val shZ = side * 0.088f * s
            val shY = by + 0.355f * s
            val elX = -0.02f * s
            val elY = by + 0.545f * s
            val elZ = side * 0.145f * s
            val wrX = 0.14f * s
            val wrY = by + 0.615f * s
            val wrZ = side * 0.135f * s
            val bladeTipX = 0.33f * s
            val bladeTipY = by + 0.455f * s
            val bladeTipZ = side * 0.095f * s

            // Muscular bone-pink upper mantis limb arching upward-back
            m.addOrientedCylinder(0.05f * s, shY, shZ, elX, elY, elZ, 0.026f * s, 0.022f * s, 6, r = FLESH_R, g = FLESH_G, b = FLESH_B)
            // Raised chitin forearm segment
            m.addOrientedCylinder(elX, elY, elZ, wrX, wrY, wrZ, 0.024f * s, 0.026f * s, 6, r = FLESH_R, g = FLESH_G, b = FLESH_B)
            m.addOrientedEllipsoid(wrX, wrY, wrZ, 0.028f * s, 0.024f * s, 0.024f * s, latSegs = 3, lonSegs = 6, r = CHITIN_HI_R, g = CHITIN_HI_G, b = CHITIN_HI_B)
            // Towering Segmented Mantis Scythe Blade (obsidian base -> crimson tip)
            val midBladeX = (wrX + bladeTipX) * 0.5f + 0.04f * s
            val midBladeY = (wrY + bladeTipY) * 0.5f + 0.04f * s
            val midBladeZ = side * 0.118f * s
            m.addOrientedCylinder(wrX, wrY, wrZ, midBladeX, midBladeY, midBladeZ, 0.028f * s, 0.020f * s, 6, r = TALON_DK_R, g = TALON_DK_G, b = TALON_DK_B)
            m.addOrientedCylinder(midBladeX, midBladeY, midBladeZ, bladeTipX, bladeTipY, bladeTipZ, 0.020f * s, 0.004f * s, 6, r = TALON_TIP_R, g = TALON_TIP_G, b = TALON_TIP_B)
        }

        // 7. Lower Curved Razor Mantis Arms ready to strike
        for (side in floatArrayOf(-1f, 1f)) {
            val lshZ = side * 0.082f * s
            val lelX = 0.14f * s
            val lelY = by + 0.245f * s
            val lelZ = side * 0.132f * s
            val lTipX = 0.30f * s
            val lTipY = by + 0.195f * s
            val lTipZ = side * 0.085f * s
            m.addOrientedCylinder(0.08f * s, by + 0.285f * s, lshZ, lelX, lelY, lelZ, 0.022f * s, 0.018f * s, 6, r = FLESH_R, g = FLESH_G, b = FLESH_B)
            m.addOrientedCylinder(lelX, lelY, lelZ, lTipX, lTipY, lTipZ, 0.020f * s, 0.004f * s, 6, r = TALON_TIP_R, g = TALON_TIP_G, b = TALON_TIP_B)
        }
    }

    private fun buildGenestealer(m: MeshAccumulator) {
        val s = 1.05f
        // 1. Dark Sector Base Plinth
        m.addCylinder(0f, 0.002f, 0f, 0.175f * s, 0.16f * s, 0.024f, 10, 0.12f, 0.12f, 0.14f)
        val by = 0.024f

        val skinR = 0.88f; val skinG = 0.84f; val skinB = 0.82f
        val skinShR = 0.72f; val skinShG = 0.65f; val skinShB = 0.75f
        val purpleR = 0.42f; val purpleG = 0.18f; val purpleB = 0.58f
        val purpleHiR = 0.58f; val purpleHiG = 0.28f; val purpleHiB = 0.74f
        val tongueR = 0.92f; val tongueG = 0.26f; val tongueB = 0.38f
        val talonDkR = 0.22f; val talonDkG = 0.18f; val talonDkB = 0.22f
        val talonTipR = 0.12f; val talonTipG = 0.08f; val talonTipB = 0.10f

        // 2. Crouched Muscular Pale-Flesh Legs & Clawed Feet
        for (side in floatArrayOf(-1f, 1f)) {
            val z = side * 0.092f * s
            m.addOrientedCylinder(-0.02f * s, by + 0.018f * s, z, -0.085f * s, by + 0.135f * s, z, 0.028f * s, 0.036f * s, 8, r = skinShR, g = skinShG, b = skinShB)
            m.addOrientedCylinder(-0.085f * s, by + 0.135f * s, z, -0.01f * s, by + 0.25f * s, z * 0.82f, 0.036f * s, 0.046f * s, 8, r = skinR, g = skinG, b = skinB)
            m.addOrientedEllipsoid(0.01f * s, by + 0.016f * s, z, 0.054f * s, 0.020f * s, 0.038f * s, phiEndDeg = 90f, latSegs = 3, lonSegs = 6, r = talonDkR, g = talonDkG, b = talonDkB)
        }

        // 3. Hunched Prowling Torso & Layered Deep Purple Carapace Shell Plates
        m.addOrientedEllipsoid(0.035f * s, by + 0.265f * s, 0f, 0.130f * s, 0.085f * s, 0.088f * s, rotZDeg = 14f, latSegs = 5, lonSegs = 10, r = skinR, g = skinG, b = skinB)
        m.addOrientedEllipsoid(0.018f * s, by + 0.305f * s, 0f, 0.140f * s, 0.075f * s, 0.098f * s, rotZDeg = 14f, phiEndDeg = 100f, latSegs = 5, lonSegs = 10, r = purpleR, g = purpleG, b = purpleB)
        // Stepped Purple Dorsal Carapace Flared Shell Segments (matching photo!)
        for (i in 0 until 4) {
            val rx = (-0.055f + i * 0.050f) * s
            val ry = by + (0.355f + i * 0.012f) * s
            m.addOrientedBox(rx, ry, 0f, 0.052f * s, 0.022f * s, 0.125f * s - i * 0.008f * s, rotZDeg = 16f, r = purpleHiR, g = purpleHiG, b = purpleHiB)
        }

        // 4. Iconic Genestealer Skull: Sloped Head, Purple Ridges, Gaping Jaw + Long Hanging Pink Tongue & Glowing Eyes
        val hx = 0.165f * s
        val hy = by + 0.325f * s
        m.addOrientedEllipsoid(hx, hy, 0f, 0.092f * s, 0.052f * s, 0.054f * s, rotZDeg = -10f, latSegs = 4, lonSegs = 8, r = skinR, g = skinG, b = skinB)
        // Purple Head Crest Ridges
        m.addOrientedBox(hx - 0.02f * s, hy + 0.042f * s, 0f, 0.075f * s, 0.022f * s, 0.048f * s, rotZDeg = 18f, r = purpleR, g = purpleG, b = purpleB)
        m.addOrientedBox(hx + 0.015f * s, hy + 0.048f * s, 0f, 0.055f * s, 0.020f * s, 0.038f * s, rotZDeg = 12f, r = purpleHiR, g = purpleHiG, b = purpleHiB)
        // Glowing Eyes
        m.addOrientedEllipsoid(hx + 0.048f * s, hy + 0.012f * s, -0.026f * s, 0.014f * s, 0.010f * s, 0.010f * s, latSegs = 3, lonSegs = 6, r = 1.0f, g = 0.55f, b = 0.15f, a = E)
        m.addOrientedEllipsoid(hx + 0.048f * s, hy + 0.012f * s, 0.026f * s, 0.014f * s, 0.010f * s, 0.010f * s, latSegs = 3, lonSegs = 6, r = 1.0f, g = 0.55f, b = 0.15f, a = E)
        // Signature Long Hanging Pink/Purple Tongue
        m.addOrientedCylinder(hx + 0.06f * s, hy - 0.012f * s, 0f, hx + 0.115f * s, hy - 0.068f * s, 0f, 0.018f * s, 0.010f * s, 6, r = tongueR, g = tongueG, b = tongueB)
        m.addOrientedCylinder(hx + 0.115f * s, hy - 0.068f * s, 0f, hx + 0.145f * s, hy - 0.105f * s, 0f, 0.010f * s, 0.004f * s, 6, r = tongueR * 0.9f, g = tongueG * 0.8f, b = tongueB * 0.9f)

        // 5. 4 Wide-Spread Rending Claw Arms (Upper Mantis Sweep + Lower Reaching Claws)
        for (side in floatArrayOf(-1f, 1f)) {
            val sz = side * 0.115f * s
            // Upper Scything Rending Arms
            m.addOrientedCylinder(0.06f * s, by + 0.285f * s, sz, 0.17f * s, by + 0.355f * s, sz * 1.55f, 0.026f * s, 0.022f * s, 6, r = skinR, g = skinG, b = skinB)
            m.addOrientedCylinder(0.17f * s, by + 0.355f * s, sz * 1.55f, 0.31f * s, by + 0.315f * s, sz * 1.25f, 0.022f * s, 0.005f * s, 6, r = talonTipR, g = talonTipG, b = talonTipB)
            // Lower Reaching Rending Arms
            m.addOrientedCylinder(0.07f * s, by + 0.215f * s, sz * 0.88f, 0.19f * s, by + 0.185f * s, sz * 1.35f, 0.024f * s, 0.018f * s, 6, r = skinShR, g = skinShG, b = skinShB)
            m.addOrientedCylinder(0.19f * s, by + 0.185f * s, sz * 1.35f, 0.32f * s, by + 0.22f * s, sz * 1.05f, 0.018f * s, 0.005f * s, 6, r = talonDkR, g = talonDkG, b = talonDkB)
        }
    }

    private fun buildCarnifex(m: MeshAccumulator) {
        val s = 1.50f
        // Wide Heavy Monster Base
        m.addCylinder(0f, 0.002f, 0f, 0.26f * s, 0.245f * s, 0.028f, 14, 0.13f, 0.09f, 0.13f)
        val by = 0.028f

        // Squat Heavy Siege Pillars (thick legs)
        for (side in floatArrayOf(-1f, 1f)) {
            val z = side * 0.155f * s
            m.addOrientedCylinder(-0.02f * s, by + 0.02f * s, z, -0.07f * s, by + 0.145f * s, z, 0.048f * s, 0.056f * s, 10, r = FLESH_SHADE_R, g = FLESH_SHADE_G, b = FLESH_SHADE_B)
            m.addOrientedCylinder(-0.07f * s, by + 0.145f * s, z, 0.01f * s, by + 0.26f * s, z * 0.85f, 0.060f * s, 0.074f * s, 10, r = FLESH_R, g = FLESH_G, b = FLESH_B)
            m.addOrientedBox(0.01f * s, by + 0.024f * s, z, 0.095f * s, 0.036f * s, 0.072f * s, r = TALON_DK_R, g = TALON_DK_G, b = TALON_DK_B)
        }

        // Massive Domed Armored Carapace & Broad Siege Thorax
        m.addOrientedEllipsoid(0.02f * s, by + 0.275f * s, 0f, 0.195f * s, 0.125f * s, 0.165f * s, rotZDeg = -10f, latSegs = 6, lonSegs = 12, r = FLESH_R, g = FLESH_G, b = FLESH_B)
        m.addOrientedEllipsoid(0f, by + 0.340f * s, 0f, 0.220f * s, 0.115f * s, 0.195f * s, rotZDeg = -12f, phiEndDeg = 104f, latSegs = 6, lonSegs = 12, r = CHITIN_R, g = CHITIN_G, b = CHITIN_B)
        // Stepped Magenta Dorsal Armor Ridges
        for (i in 0 until 3) {
            m.addOrientedBox((-0.09f + i * 0.07f) * s, by + (0.39f + i * 0.02f) * s, 0f, 0.085f * s, 0.028f * s, 0.22f * s - i * 0.03f * s, rotZDeg = -12f, r = CHITIN_HI_R, g = CHITIN_HI_G, b = CHITIN_HI_B)
        }

        // Dorsal Spine Banks Cluster (Bio-Weapon Pods)
        for (side in floatArrayOf(-1f, 1f)) {
            for (row in 0 until 2) {
                m.addOrientedCylinder(-0.06f * s + row * 0.06f * s, by + 0.40f * s, side * 0.08f * s, -0.10f * s + row * 0.05f * s, by + 0.54f * s, side * 0.125f * s, 0.024f * s, 0.007f * s, 6, r = TALON_TIP_R, g = TALON_TIP_G, b = TALON_TIP_B)
            }
        }

        // Heavy Clubbed Ram Tail
        m.addOrientedCylinder(-0.14f * s, by + 0.22f * s, 0f, -0.32f * s, by + 0.16f * s, 0f, 0.062f * s, 0.036f * s, 8, r = CHITIN_R, g = CHITIN_G, b = CHITIN_B)
        m.addOrientedEllipsoid(-0.34f * s, by + 0.17f * s, 0f, 0.068f * s, 0.048f * s, 0.062f * s, latSegs = 4, lonSegs = 8, r = TALON_DK_R, g = TALON_DK_G, b = TALON_DK_B)

        // Armored Battering Ram Head + Twin Curved Lower Tusks
        m.addOrientedEllipsoid(0.205f * s, by + 0.29f * s, 0f, 0.108f * s, 0.074f * s, 0.092f * s, latSegs = 4, lonSegs = 8, r = CHITIN_HI_R, g = CHITIN_HI_G, b = CHITIN_HI_B)
        m.addOrientedEllipsoid(0.27f * s, by + 0.305f * s, -0.042f * s, 0.018f * s, 0.014f * s, 0.014f * s, latSegs = 3, lonSegs = 6, r = 1.0f, g = 0.50f, b = 0.08f, a = E)
        m.addOrientedEllipsoid(0.27f * s, by + 0.305f * s, 0.042f * s, 0.018f * s, 0.014f * s, 0.014f * s, latSegs = 3, lonSegs = 6, r = 1.0f, g = 0.50f, b = 0.08f, a = E)
        for (side in floatArrayOf(-1f, 1f)) {
            m.addOrientedCylinder(0.23f * s, by + 0.24f * s, side * 0.056f * s, 0.35f * s, by + 0.32f * s, side * 0.078f * s, 0.022f * s, 0.005f * s, 6, r = TALON_TIP_R, g = TALON_TIP_G, b = TALON_TIP_B)
        }

        // Bulky Siege CRUSHING CLAWS
        for (side in floatArrayOf(-1f, 1f)) {
            val sz = side * 0.175f * s
            m.addOrientedCylinder(0.08f * s, by + 0.28f * s, sz, 0.21f * s, by + 0.23f * s, sz * 1.18f, 0.046f * s, 0.052f * s, 8, r = FLESH_R, g = FLESH_G, b = FLESH_B)
            m.addOrientedBox(0.28f * s, by + 0.22f * s, sz * 1.08f, 0.16f * s, 0.095f * s, 0.082f * s, rotYDeg = -side * 12f, r = CHITIN_HI_R, g = CHITIN_HI_G, b = CHITIN_HI_B)
            // Twin Pincer Mandibles of Crushing Claw
            m.addOrientedCylinder(0.34f * s, by + 0.25f * s, sz * 1.08f, 0.45f * s, by + 0.26f * s, sz * 0.92f, 0.024f * s, 0.005f * s, 6, r = TALON_DK_R, g = TALON_DK_G, b = TALON_DK_B)
            m.addOrientedCylinder(0.34f * s, by + 0.19f * s, sz * 1.08f, 0.44f * s, by + 0.21f * s, sz * 0.96f, 0.020f * s, 0.005f * s, 6, r = TALON_TIP_R, g = TALON_TIP_G, b = TALON_TIP_B)
        }
    }

    private fun buildHiveTyrant(m: MeshAccumulator) {
        val s = 1.62f
        m.addCylinder(0f, 0.002f, 0f, 0.25f * s, 0.23f * s, 0.028f, 14, 0.14f, 0.08f, 0.16f)
        val by = 0.028f

        // Towering Sovereign Legs
        for (side in floatArrayOf(-1f, 1f)) {
            val z = side * 0.125f * s
            m.addOrientedCylinder(-0.02f * s, by + 0.02f * s, z, -0.075f * s, by + 0.17f * s, z, 0.036f * s, 0.046f * s, 8, r = FLESH_SHADE_R, g = FLESH_SHADE_G, b = FLESH_SHADE_B)
            m.addOrientedCylinder(-0.075f * s, by + 0.17f * s, z, 0f, by + 0.31f * s, z * 0.82f, 0.048f * s, 0.060f * s, 8, r = FLESH_R, g = FLESH_G, b = FLESH_B)
            m.addOrientedEllipsoid(0.015f * s, by + 0.018f * s, z, 0.070f * s, 0.024f * s, 0.045f * s, phiEndDeg = 90f, latSegs = 3, lonSegs = 6, r = TALON_DK_R, g = TALON_DK_G, b = TALON_DK_B)
        }

        // Upright Regnal Thorax & Chitin Ribcage
        m.addOrientedEllipsoid(0f, by + 0.40f * s, 0f, 0.120f * s, 0.165f * s, 0.125f * s, rotZDeg = -6f, latSegs = 5, lonSegs = 10, r = FLESH_R, g = FLESH_G, b = FLESH_B)
        m.addOrientedBox(-0.02f * s, by + 0.42f * s, 0f, 0.14f * s, 0.26f * s, 0.21f * s, rotZDeg = -8f, r = CHITIN_R, g = CHITIN_G, b = CHITIN_B)

        // Towering Hive Tyrant Crown Crest + Psychic Glowing Horn Tips!
        val hx = 0.08f * s
        val hy = by + 0.56f * s
        m.addOrientedEllipsoid(hx, hy, 0f, 0.088f * s, 0.064f * s, 0.068f * s, latSegs = 4, lonSegs = 8, r = FLESH_R, g = FLESH_G, b = FLESH_B)
        m.addOrientedBox(hx - 0.01f * s, hy + 0.055f * s, 0f, 0.16f * s, 0.045f * s, 0.15f * s, rotZDeg = 20f, r = CHITIN_HI_R, g = CHITIN_HI_G, b = CHITIN_HI_B)
        // Crown Horns with glowing psychic violet energy
        m.addOrientedCylinder(hx + 0.08f * s, hy + 0.05f * s, 0f, hx + 0.18f * s, hy + 0.18f * s, 0f, 0.022f * s, 0.006f * s, 6, r = 0.85f, g = 0.35f, b = 1.0f, a = E)
        m.addOrientedCylinder(hx + 0.04f * s, hy + 0.05f * s, -0.05f * s, hx + 0.08f * s, hy + 0.16f * s, -0.09f * s, 0.016f * s, 0.005f * s, 6, r = TALON_TIP_R, g = TALON_TIP_G, b = TALON_TIP_B)
        m.addOrientedCylinder(hx + 0.04f * s, hy + 0.05f * s, 0.05f * s, hx + 0.08f * s, hy + 0.16f * s, 0.09f * s, 0.016f * s, 0.005f * s, 6, r = TALON_TIP_R, g = TALON_TIP_G, b = TALON_TIP_B)
        m.addOrientedEllipsoid(hx + 0.068f * s, hy + 0.01f * s, -0.032f * s, 0.016f * s, 0.012f * s, 0.012f * s, latSegs = 3, lonSegs = 6, r = 0.85f, g = 0.35f, b = 1.0f, a = E)
        m.addOrientedEllipsoid(hx + 0.068f * s, hy + 0.01f * s, 0.032f * s, 0.016f * s, 0.012f * s, 0.012f * s, latSegs = 3, lonSegs = 6, r = 0.85f, g = 0.35f, b = 1.0f, a = E)

        // Sweeping Giant Winged Tyrant Bio-Wings
        for (side in floatArrayOf(-1f, 1f)) {
            m.addOrientedCylinder(-0.04f * s, by + 0.46f * s, side * 0.09f * s, -0.18f * s, by + 0.72f * s, side * 0.36f * s, 0.032f * s, 0.016f * s, 6, r = CHITIN_HI_R, g = CHITIN_HI_G, b = CHITIN_HI_B)
            m.addOrientedBox(-0.14f * s, by + 0.56f * s, side * 0.28f * s, 0.22f * s, 0.34f * s, 0.018f * s, rotXDeg = side * 26f, rotYDeg = side * 18f, r = 0.32f, g = 0.12f, b = 0.38f)
        }

        // Right Arm (+Z): Monstrous Bonesword; Left Arm (-Z): Coiled Lash Whip
        m.addOrientedCylinder(0.03f * s, by + 0.45f * s, 0.15f * s, 0.16f * s, by + 0.40f * s, 0.19f * s, 0.034f * s, 0.026f * s, 8, r = FLESH_R, g = FLESH_G, b = FLESH_B)
        m.addOrientedBox(0.31f * s, by + 0.50f * s, 0.18f * s, 0.38f * s, 0.060f * s, 0.022f * s, rotZDeg = 32f, r = TALON_TIP_R, g = TALON_TIP_G, b = TALON_TIP_B)

        m.addOrientedCylinder(0.03f * s, by + 0.45f * s, -0.15f * s, 0.15f * s, by + 0.38f * s, -0.19f * s, 0.032f * s, 0.024f * s, 8, r = FLESH_R, g = FLESH_G, b = FLESH_B)
        m.addArcTube(0.24f * s, by + 0.35f * s, -0.22f * s, 0.11f * s, 0.09f * s, 0.014f * s, rotXDeg = 22f, startDeg = -130f, endDeg = 130f, arcSegs = 10, tubeSegs = 5, r = TENDRIL_R, g = TENDRIL_G, b = TENDRIL_B)
    }

    private fun buildBiovore(m: MeshAccumulator) {
        val s = 1.30f
        // 1. Broad Textured Rocky Plinth Base
        m.addCylinder(0f, 0.002f, 0f, 0.26f * s, 0.245f * s, 0.026f, 14, 0.12f, 0.10f, 0.12f)
        m.addOrientedEllipsoid(0.08f * s, 0.022f, -0.06f * s, 0.07f * s, 0.018f, 0.06f * s, latSegs = 3, lonSegs = 6, phiEndDeg = 90f, r = 0.19f, g = 0.17f, b = 0.16f)
        val by = 0.026f

        // 2. Six Chitinous Artillery Bracing Legs (Arachnid / Crustacean Low Stance)
        // 2a. Heavy Front Anchor Pincers (curves downward into ground for recoil stability)
        for (side in floatArrayOf(-1f, 1f)) {
            val z = side * 0.12f * s
            // Upper limb (thigh)
            m.addOrientedCylinder(0.04f * s, by + 0.15f * s, z, 0.14f * s, by + 0.19f * s, side * 0.18f * s, 0.038f * s, 0.032f * s, 8, r = FLESH_R, g = FLESH_G, b = FLESH_B)
            // Carapace plate over thigh
            m.addOrientedBox(0.09f * s, by + 0.18f * s, side * 0.15f * s, 0.11f * s, 0.022f * s, 0.036f * s, rotZDeg = -18f, rotYDeg = -side * 25f, r = CHITIN_R, g = CHITIN_G, b = CHITIN_B)
            // Lower limb (heavy curved talon curving down to ground)
            m.addOrientedCylinder(0.14f * s, by + 0.19f * s, side * 0.18f * s, 0.21f * s, by + 0.015f * s, side * 0.16f * s, 0.032f * s, 0.012f * s, 8, r = TALON_DK_R, g = TALON_DK_G, b = TALON_DK_B)
            // Sharp scything talon tip
            m.addOrientedCylinder(0.20f * s, by + 0.020f * s, side * 0.16f * s, 0.26f * s, by + 0.008f * s, side * 0.15f * s, 0.014f * s, 0.004f * s, 6, r = TALON_TIP_R, g = TALON_TIP_G, b = TALON_TIP_B)
        }

        // 2b. Middle Outward-Splayed Stabilizer Legs
        for (side in floatArrayOf(-1f, 1f)) {
            val z = side * 0.10f * s
            m.addOrientedCylinder(-0.02f * s, by + 0.14f * s, z, -0.01f * s, by + 0.17f * s, side * 0.21f * s, 0.032f * s, 0.026f * s, 8, r = FLESH_R, g = FLESH_G, b = FLESH_B)
            m.addOrientedCylinder(-0.01f * s, by + 0.17f * s, side * 0.21f * s, 0.02f * s, by + 0.012f * s, side * 0.23f * s, 0.026f * s, 0.010f * s, 8, r = TALON_DK_R, g = TALON_DK_G, b = TALON_DK_B)
        }

        // 2c. Rear Heavy Recoil Brakes (backwards-angled thighs)
        for (side in floatArrayOf(-1f, 1f)) {
            val z = side * 0.09f * s
            m.addOrientedCylinder(-0.10f * s, by + 0.13f * s, z, -0.19f * s, by + 0.16f * s, side * 0.18f * s, 0.038f * s, 0.030f * s, 8, r = FLESH_SHADE_R, g = FLESH_SHADE_G, b = FLESH_SHADE_B)
            m.addOrientedBox(-0.15f * s, by + 0.16f * s, side * 0.14f * s, 0.10f * s, 0.024f * s, 0.038f * s, rotZDeg = 16f, rotYDeg = side * 28f, r = CHITIN_R, g = CHITIN_G, b = CHITIN_B)
            m.addOrientedCylinder(-0.19f * s, by + 0.16f * s, side * 0.18f * s, -0.25f * s, by + 0.012f * s, side * 0.19f * s, 0.030f * s, 0.012f * s, 8, r = TALON_DK_R, g = TALON_DK_G, b = TALON_DK_B)
        }

        // 3. Low-Slung Squat Thorax & Underbelly (fleshy pink/peach body)
        m.addOrientedEllipsoid(0.01f * s, by + 0.18f * s, 0f, 0.17f * s, 0.09f * s, 0.13f * s, rotZDeg = -6f, latSegs = 5, lonSegs = 10, r = FLESH_R, g = FLESH_G, b = FLESH_B)
        // Ventral organic ribs
        for (rib in -1..2) {
            val rx = rib * 0.05f * s
            m.addOrientedCylinder(rx, by + 0.13f * s, -0.09f * s, rx, by + 0.13f * s, 0.09f * s, 0.012f * s, 0.012f * s, 6, r = FLESH_SHADE_R, g = FLESH_SHADE_G, b = FLESH_SHADE_B)
        }

        // 4. Low Armored Head (slung forward between front shoulders)
        val hx = 0.18f * s
        val hy = by + 0.145f * s
        m.addOrientedEllipsoid(hx, hy, 0f, 0.085f * s, 0.052f * s, 0.065f * s, rotZDeg = -12f, latSegs = 4, lonSegs = 8, r = FLESH_R, g = FLESH_G, b = FLESH_B)
        // Dorsal Cranial Crest Armor Plate (purple chitin)
        m.addOrientedEllipsoid(hx + 0.01f * s, hy + 0.022f * s, 0f, 0.092f * s, 0.035f * s, 0.068f * s, phiEndDeg = 95f, rotZDeg = -14f, latSegs = 4, lonSegs = 8, r = CHITIN_R, g = CHITIN_G, b = CHITIN_B)
        // Magenta Crest Edge Trim
        m.addOrientedBox(hx + 0.02f * s, hy + 0.035f * s, 0f, 0.085f * s, 0.012f * s, 0.066f * s, rotZDeg = -14f, r = CHITIN_HI_R, g = CHITIN_HI_G, b = CHITIN_HI_B)
        // Glowing Amber Sensory Eyes
        m.addOrientedEllipsoid(hx + 0.045f * s, hy + 0.012f * s, -0.036f * s, 0.012f * s, 0.010f * s, 0.010f * s, latSegs = 3, lonSegs = 6, r = 1.0f, g = 0.55f, b = 0.08f, a = E)
        m.addOrientedEllipsoid(hx + 0.045f * s, hy + 0.012f * s, 0.036f * s, 0.012f * s, 0.010f * s, 0.010f * s, latSegs = 3, lonSegs = 6, r = 1.0f, g = 0.55f, b = 0.08f, a = E)
        // Downward Curved Feeding Mandibles / Jaws
        for (side in floatArrayOf(-1f, 1f)) {
            m.addOrientedCylinder(hx + 0.06f * s, hy - 0.01f * s, side * 0.028f * s, hx + 0.08f * s, hy - 0.045f * s, side * 0.018f * s, 0.014f * s, 0.005f * s, 6, r = TALON_DK_R, g = TALON_DK_G, b = TALON_DK_B)
        }

        // 5. Massive Dorsal Symbiote Spore Cannon (Launcher Barrel angled forward-upward ~18 degrees)
        val cannonStartX = -0.15f * s
        val cannonStartY = by + 0.22f * s
        val cannonEndX = 0.16f * s
        val cannonEndY = by + 0.32f * s

        // Heavy Main Barrel Tube
        m.addOrientedCylinder(cannonStartX, cannonStartY, 0f, cannonEndX, cannonEndY, 0f, 0.075f * s, 0.068f * s, 10, r = CHITIN_R, g = CHITIN_G, b = CHITIN_B)
        // Stepped Purple Carapace Ribs along Cannon Top
        for (i in 0 until 4) {
            val t = i / 3.0f
            val cx = cannonStartX + (cannonEndX - cannonStartX) * t
            val cy = cannonStartY + (cannonEndY - cannonStartY) * t
            m.addOrientedBox(cx, cy + 0.035f * s, 0f, 0.065f * s, 0.022f * s, 0.13f * s - i * 0.015f * s, rotZDeg = 18f, r = CHITIN_HI_R, g = CHITIN_HI_G, b = CHITIN_HI_B)
            // Glowing Bio-Magma Fissure / Vent Dots along the Cannon Spine
            m.addOrientedEllipsoid(cx, cy + 0.048f * s, 0f, 0.014f * s, 0.008f * s, 0.014f * s, latSegs = 3, lonSegs = 6, r = 1.0f, g = 0.40f, b = 0.05f, a = E)
        }

        // Organic Spore Cannon Muzzle (Circular fleshy lip + glowing orange spore launch aperture)
        m.addOrientedCylinder(cannonEndX, cannonEndY, 0f, cannonEndX + 0.035f * s, cannonEndY + 0.012f * s, 0f, 0.068f * s, 0.072f * s, 10, r = TALON_TIP_R, g = TALON_TIP_G, b = TALON_TIP_B)
        // Glowing Interior Spore Launch Orifice
        m.addOrientedEllipsoid(cannonEndX + 0.036f * s, cannonEndY + 0.012f * s, 0f, 0.022f * s, 0.045f * s, 0.045f * s, rotZDeg = 18f, latSegs = 4, lonSegs = 8, r = 1.0f, g = 0.45f, b = 0.06f, a = E)

        // 6. Bulging Veined Spore Sacs (Egg / Spore Incubators on Cannon Flanks)
        for (side in floatArrayOf(-1f, 1f)) {
            val sz = side * 0.095f * s
            // Bulbous spore sac
            m.addOrientedEllipsoid(0.01f * s, by + 0.25f * s, sz, 0.095f * s, 0.068f * s, 0.055f * s, rotZDeg = 14f, rotYDeg = -side * 10f, latSegs = 5, lonSegs = 10, r = 0.90f, g = 0.65f, b = 0.62f)
            // Translucent organic veins running across the sac
            m.addOrientedCylinder(-0.04f * s, by + 0.27f * s, sz * 1.15f, 0.05f * s, by + 0.23f * s, sz * 1.15f, 0.008f * s, 0.008f * s, 6, r = FLESH_SHADE_R, g = FLESH_SHADE_G, b = FLESH_SHADE_B)
            m.addOrientedCylinder(-0.02f * s, by + 0.22f * s, sz * 1.12f, 0.04f * s, by + 0.28f * s, sz * 1.12f, 0.007f * s, 0.007f * s, 6, r = 0.72f, g = 0.25f, b = 0.35f)
        }

        // 7. Short Armor Anchor Pod at Tail
        m.addOrientedCylinder(-0.15f * s, by + 0.18f * s, 0f, -0.24f * s, by + 0.13f * s, 0f, 0.055f * s, 0.032f * s, 8, r = CHITIN_R, g = CHITIN_G, b = CHITIN_B)
        m.addOrientedEllipsoid(-0.25f * s, by + 0.13f * s, 0f, 0.045f * s, 0.030f * s, 0.042f * s, latSegs = 3, lonSegs = 6, r = TALON_DK_R, g = TALON_DK_G, b = TALON_DK_B)
    }

    private fun buildSporeMine(m: MeshAccumulator) {
        val s = 0.88f
        // 1. Small Ash Tactical Base Plinth + Flight Stalk
        m.addCylinder(0f, 0.002f, 0f, 0.13f * s, 0.115f * s, 0.018f, 10, 0.12f, 0.10f, 0.12f)
        m.addCylinder(0f, 0.018f, 0f, 0.007f * s, 0.007f * s, 0.14f * s, 6, 0.25f, 0.25f, 0.28f)
        val cy = 0.018f + 0.14f * s + 0.075f * s

        // 2. Central Pulsating Bio-Gasbag Bulb (peach/pink flesh)
        m.addOrientedEllipsoid(0f, cy, 0f, 0.098f * s, 0.112f * s, 0.098f * s, latSegs = 6, lonSegs = 12, r = 0.88f, g = 0.68f, b = 0.65f)
        // Darker fleshy underside
        m.addOrientedEllipsoid(0f, cy - 0.045f * s, 0f, 0.075f * s, 0.045f * s, 0.075f * s, latSegs = 4, lonSegs = 8, r = FLESH_SHADE_R, g = FLESH_SHADE_G, b = FLESH_SHADE_B)

        // 3. Domed Top Purple Carapace Cap (chitin armor)
        m.addOrientedEllipsoid(0f, cy + 0.038f * s, 0f, 0.102f * s, 0.082f * s, 0.102f * s, phiEndDeg = 85f, latSegs = 5, lonSegs = 10, r = CHITIN_R, g = CHITIN_G, b = CHITIN_B)
        // Magenta Highlight Ring on Cap Rim
        m.addOrientedEllipsoid(0f, cy + 0.035f * s, 0f, 0.105f * s, 0.015f * s, 0.105f * s, latSegs = 3, lonSegs = 10, r = CHITIN_HI_R, g = CHITIN_HI_G, b = CHITIN_HI_B)
        // Dorsal Bio-Vents / Exhaust Chimneys on Top Cap
        m.addOrientedCylinder(0f, cy + 0.10f * s, 0f, 0f, cy + 0.145f * s, 0f, 0.024f * s, 0.018f * s, 6, r = TALON_DK_R, g = TALON_DK_G, b = TALON_DK_B)
        m.addOrientedEllipsoid(0f, cy + 0.145f * s, 0f, 0.012f * s, 0.006f * s, 0.012f * s, latSegs = 3, lonSegs = 6, r = 1.0f, g = 0.45f, b = 0.08f, a = E)
        for (i in 0 until 3) {
            val ang = i * 120.0
            val rad = Math.toRadians(ang)
            val vx = (kotlin.math.cos(rad) * 0.042f * s).toFloat()
            val vz = (kotlin.math.sin(rad) * 0.042f * s).toFloat()
            m.addOrientedCylinder(vx * 0.7f, cy + 0.09f * s, vz * 0.7f, vx, cy + 0.125f * s, vz, 0.014f * s, 0.009f * s, 6, r = TALON_DK_R, g = TALON_DK_G, b = TALON_DK_B)
        }

        // 4. Glowing Amber Sensory Eyes around Midriff
        for (i in 0 until 4) {
            val ang = i * 90.0 + 45.0
            val rad = Math.toRadians(ang)
            val ex = (kotlin.math.cos(rad) * 0.092f * s).toFloat()
            val ez = (kotlin.math.sin(rad) * 0.092f * s).toFloat()
            m.addOrientedEllipsoid(ex, cy + 0.005f * s, ez, 0.014f * s, 0.012f * s, 0.014f * s, latSegs = 3, lonSegs = 6, r = 1.0f, g = 0.60f, b = 0.10f, a = E)
        }

        // 5. Trailing Drooping Organic Tendrils / Tentacles Hanging Below Gasbag
        val tentacleConfigs = arrayOf(
            floatArrayOf(0.04f, 0.03f, 0.07f, -0.06f),
            floatArrayOf(-0.04f, 0.04f, -0.08f, 0.05f),
            floatArrayOf(0.03f, -0.04f, 0.05f, -0.07f),
            floatArrayOf(-0.03f, -0.03f, -0.06f, -0.05f)
        )
        for (cfg in tentacleConfigs) {
            val x0 = cfg[0] * s
            val z0 = cfg[1] * s
            val x1 = (cfg[0] + cfg[2] * 0.5f) * s
            val z1 = (cfg[1] + cfg[3] * 0.5f) * s
            val x2 = (cfg[0] + cfg[2]) * s
            val z2 = (cfg[1] + cfg[3]) * s
            m.addOrientedCylinder(x0, cy - 0.07f * s, z0, x1, cy - 0.13f * s, z1, 0.014f * s, 0.010f * s, 6, r = FLESH_SHADE_R, g = FLESH_SHADE_G, b = FLESH_SHADE_B)
            m.addOrientedCylinder(x1, cy - 0.13f * s, z1, x2, cy - 0.19f * s, z2, 0.010f * s, 0.004f * s, 6, r = TENDRIL_R, g = TENDRIL_G, b = TENDRIL_B)
        }
    }

    private fun buildBladeguardVeteran(m: MeshAccumulator) {
        val s = 1.05f
        val ivoryR = 0.91f; val ivoryG = 0.88f; val ivoryB = 0.80f
        val tabardR = 0.82f; val tabardG = 0.74f; val tabardB = 0.59f
        val tabardHemR = 0.65f; val tabardHemG = 0.53f; val tabardHemB = 0.39f
        val leatherR = 0.25f; val leatherG = 0.15f; val leatherB = 0.10f

        fun rotateLocal(lx: Float, ly: Float, lz: Float, rxDeg: Float, ryDeg: Float, rzDeg: Float): FloatArray {
            var x = lx; var y = ly; var z = lz
            if (rzDeg != 0f) {
                val rad = Math.toRadians(rzDeg.toDouble())
                val c = kotlin.math.cos(rad).toFloat(); val sn = kotlin.math.sin(rad).toFloat()
                val nx = x * c - y * sn; val ny = x * sn + y * c
                x = nx; y = ny
            }
            if (rxDeg != 0f) {
                val rad = Math.toRadians(rxDeg.toDouble())
                val c = kotlin.math.cos(rad).toFloat(); val sn = kotlin.math.sin(rad).toFloat()
                val ny = y * c - z * sn; val nz = y * sn + z * c
                y = ny; z = nz
            }
            if (ryDeg != 0f) {
                val rad = Math.toRadians(ryDeg.toDouble())
                val c = kotlin.math.cos(rad).toFloat(); val sn = kotlin.math.sin(rad).toFloat()
                val nx = x * c + z * sn; val nz = -x * sn + z * c
                x = nx; z = nz
            }
            return floatArrayOf(x, y, z)
        }

        // 1. Tactical Dark Ash Base Plinth
        m.addCylinder(0f, 0.002f, 0f, 0.195f * s, 0.185f * s, 0.028f, 14, 0.13f, 0.12f, 0.13f)
        m.addOrientedEllipsoid(0.05f * s, 0.024f, -0.05f * s, 0.08f * s, 0.022f, 0.07f * s, latSegs = 3, lonSegs = 6, phiEndDeg = 90f, r = 0.21f, g = 0.19f, b = 0.18f)
        m.addOrientedBox(-0.07f * s, 0.030f, 0.07f * s, 0.05f * s, 0.024f, 0.05f * s, rotYDeg = 25f, r = 0.24f, g = 0.21f, b = 0.19f)
        val by = 0.030f

        // 2. Wide Braced Heroic Stance Legs (matching Bladeguard Veteran 03 photo)
        // Right Leg (+Z): stepped wide outward-forward with Golden Skull on right kneecap
        // Left Leg (-Z): braced wide outward with gold knee trim & crimson shin purity seal
        for (isLeft in booleanArrayOf(false, true)) {
            val side = if (isLeft) -1f else 1f
            val footX = if (isLeft) -0.020f * s else 0.036f * s
            val footZ = side * (if (isLeft) 0.128f else 0.124f) * s
            val yawDeg = if (isLeft) 22f else -20f

            // Sabaton Boot
            m.addOrientedBox(footX, by + 0.016f * s, footZ, 0.128f * s, 0.032f * s, 0.084f * s, rotYDeg = yawDeg, r = IRON_R, g = IRON_G, b = IRON_B)
            m.addOrientedEllipsoid(footX + 0.018f * s, by + 0.028f * s, footZ, 0.068f * s, 0.042f * s, 0.048f * s, rotYDeg = yawDeg, phiEndDeg = 90f, latSegs = 4, lonSegs = 8, r = BLUE_R, g = BLUE_G, b = BLUE_B)

            // Flared Mk X Greave angled outward into braced combat stance
            val kneeX = footX * 0.55f + 0.016f * s
            val kneeY = by + 0.196f * s
            val kneeZ = side * 0.102f * s
            m.addOrientedCylinder(footX, by + 0.042f * s, footZ, kneeX, kneeY, kneeZ, 0.062f * s, 0.047f * s, 10, r = BLUE_R, g = BLUE_G, b = BLUE_B)

            // Poleyn Kneecap + Gold Arch Trim
            m.addOrientedEllipsoid(kneeX + 0.034f * s, kneeY, kneeZ, 0.032f * s, 0.040f * s, 0.038f * s, rotYDeg = yawDeg, latSegs = 4, lonSegs = 8, r = BLUE_HI_R, g = BLUE_HI_G, b = BLUE_HI_B)
            m.addArcTube(kneeX + 0.034f * s, kneeY + 0.012f * s, kneeZ, 0.034f * s, 0.038f * s, 0.008f * s, rotYDeg = yawDeg, rotZDeg = 68f, startDeg = -90f, endDeg = 90f, arcSegs = 8, tubeSegs = 4, r = GOLD_R, g = GOLD_G, b = GOLD_B)

            if (!isLeft) {
                // Prominent 3D Golden Skull Badge on Right Kneecap (exact match to photo!)
                m.addOrientedEllipsoid(kneeX + 0.062f * s, kneeY + 0.002f * s, kneeZ + 0.004f * s, 0.015f * s, 0.018f * s, 0.015f * s, rotYDeg = yawDeg, latSegs = 3, lonSegs = 6, r = GOLD_R, g = GOLD_G, b = GOLD_B)
                m.addOrientedBox(kneeX + 0.062f * s, kneeY - 0.014f * s, kneeZ + 0.004f * s, 0.012f * s, 0.012f * s, 0.014f * s, rotYDeg = yawDeg, r = GOLD_DK_R, g = GOLD_DK_G, b = GOLD_DK_B)
            } else {
                // Crimson Purity Seal + Parchment Strip on outer Left Shin
                m.addOrientedCylinder(footX + 0.02f * s, by + 0.125f * s, footZ - 0.048f * s, footX + 0.02f * s, by + 0.125f * s, footZ - 0.062f * s, 0.016f * s, 0.014f * s, 8, r = WAX_R, g = WAX_G, b = WAX_B)
                m.addOrientedBox(footX + 0.008f * s, by + 0.088f * s, footZ - 0.056f * s, 0.018f * s, 0.058f * s, 0.006f * s, rotXDeg = -8f, r = PARCH_R, g = PARCH_G, b = PARCH_B)
            }

            // Thigh Plate + Dark Undersuit Joint + Hip Tasset
            val hipY = by + 0.305f * s
            val hipZ = side * 0.070f * s
            m.addOrientedCylinder(kneeX, kneeY + 0.01f * s, kneeZ, 0f, hipY, hipZ, 0.044f * s, 0.052f * s, 10, r = BLUE_R, g = BLUE_G, b = BLUE_B)
            m.addOrientedBox(0.018f * s, by + 0.315f * s, side * 0.098f * s, 0.084f * s, 0.082f * s, 0.024f * s, rotXDeg = side * 14f, r = BLUE_DK_R, g = BLUE_DK_G, b = BLUE_DK_B)
        }

        // 3. Pelvis, Flowing Cream/Bone Tabard Cloth, Leather Belt, Pouches & Golden Cross Reliquary
        m.addOrientedEllipsoid(0f, by + 0.305f * s, 0f, 0.076f * s, 0.058f * s, 0.098f * s, latSegs = 4, lonSegs = 8, r = IRON_R, g = IRON_G, b = IRON_B)
        m.addOrientedCylinder(0f, by + 0.31f * s, 0f, 0f, by + 0.40f * s, 0f, 0.074f * s, 0.086f * s, 10, r = tabardR, g = tabardG, b = tabardB)

        // Front Cream-Bone Tabard Cloth Draping Between Legs Past Knees (folded layers + weathered tan hem)
        m.addOrientedBox(0.076f * s, by + 0.255f * s, 0f, 0.026f * s, 0.165f * s, 0.128f * s, rotZDeg = 4f, r = tabardR, g = tabardG, b = tabardB)
        m.addOrientedBox(0.068f * s, by + 0.135f * s, 0f, 0.022f * s, 0.105f * s, 0.146f * s, rotZDeg = 6f, r = tabardHemR, g = tabardHemG, b = tabardHemB)
        // Rear Tabard Skirt
        m.addOrientedBox(-0.078f * s, by + 0.215f * s, 0f, 0.022f * s, 0.220f * s, 0.136f * s, rotZDeg = -6f, r = tabardHemR, g = tabardHemG, b = tabardHemB)

        // Dark Brown Leather Waist Belt + Gunmetal Buckle + Hip Pouches
        m.addCylinder(0f, by + 0.332f * s, 0f, 0.086f * s, 0.088f * s, 0.036f * s, 12, leatherR, leatherG, leatherB)
        m.addOrientedBox(0.090f * s, by + 0.350f * s, 0f, 0.020f * s, 0.038f * s, 0.044f * s, r = STEEL_R * 0.9f, g = STEEL_G * 0.9f, b = STEEL_B * 0.9f)
        m.addOrientedBox(0.094f * s, by + 0.350f * s, 0f, 0.014f * s, 0.022f * s, 0.024f * s, r = IRON_R, g = IRON_G, b = IRON_B)
        // Twin Leather Belt Pouches on Right Hip (+Z)
        m.addOrientedBox(0.030f * s, by + 0.348f * s, 0.095f * s, 0.056f * s, 0.050f * s, 0.036f * s, rotYDeg = -18f, r = leatherR * 1.15f, g = leatherG * 1.15f, b = leatherB * 1.15f)
        m.addOrientedBox(-0.032f * s, by + 0.348f * s, 0.092f * s, 0.048f * s, 0.046f * s, 0.034f * s, rotYDeg = 10f, r = leatherR, g = leatherG, b = leatherB)

        // Hanging Golden Cross Reliquary on Silver Ring at Belt Front
        m.addOrientedEllipsoid(0.095f * s, by + 0.326f * s, 0f, 0.010f * s, 0.014f * s, 0.010f * s, latSegs = 3, lonSegs = 6, r = STEEL_R * 1.2f, g = STEEL_G * 1.2f, b = STEEL_B * 1.2f)
        m.addOrientedBox(0.092f * s, by + 0.270f * s, 0f, 0.016f * s, 0.088f * s, 0.018f * s, rotZDeg = 4f, r = GOLD_R, g = GOLD_G, b = GOLD_B)
        m.addOrientedBox(0.094f * s, by + 0.292f * s, 0f, 0.016f * s, 0.018f * s, 0.052f * s, rotZDeg = 4f, r = GOLD_R, g = GOLD_G, b = GOLD_B)
        m.addOrientedEllipsoid(0.100f * s, by + 0.292f * s, 0f, 0.010f * s, 0.011f * s, 0.010f * s, latSegs = 3, lonSegs = 6, r = GOLD_DK_R, g = GOLD_DK_G, b = GOLD_DK_B)

        // 4. Macragge Blue Chest Cuirass + Raised Gorget Collar + Golden Winged Aquila
        m.addOrientedEllipsoid(0.012f * s, by + 0.458f * s, 0f, 0.104f * s, 0.105f * s, 0.132f * s, latSegs = 6, lonSegs = 10, r = BLUE_R, g = BLUE_G, b = BLUE_B)
        m.addArcTube(0.012f * s, by + 0.544f * s, 0f, 0.078f * s, 0.088f * s, 0.020f * s, startDeg = -75f, endDeg = 75f, arcSegs = 8, tubeSegs = 5, r = BLUE_HI_R, g = BLUE_HI_G, b = BLUE_HI_B)
        // Golden Winged Chest Aquila
        m.addOrientedEllipsoid(0.115f * s, by + 0.474f * s, 0f, 0.020f * s, 0.022f * s, 0.018f * s, latSegs = 3, lonSegs = 6, r = GOLD_R, g = GOLD_G, b = GOLD_B)
        m.addOrientedBox(0.105f * s, by + 0.486f * s, -0.048f * s, 0.022f * s, 0.032f * s, 0.072f * s, rotXDeg = 20f, rotYDeg = 18f, r = GOLD_R, g = GOLD_G, b = GOLD_B)
        m.addOrientedBox(0.105f * s, by + 0.486f * s, 0.048f * s, 0.022f * s, 0.032f * s, 0.072f * s, rotXDeg = -20f, rotYDeg = -18f, r = GOLD_R, g = GOLD_G, b = GOLD_B)
        m.addOrientedBox(0.095f * s, by + 0.468f * s, -0.044f * s, 0.018f * s, 0.018f * s, 0.056f * s, rotXDeg = 14f, rotYDeg = 18f, r = GOLD_DK_R, g = GOLD_DK_G, b = GOLD_DK_B)
        m.addOrientedBox(0.095f * s, by + 0.468f * s, 0.044f * s, 0.018f * s, 0.018f * s, 0.056f * s, rotXDeg = -14f, rotYDeg = -18f, r = GOLD_DK_R, g = GOLD_DK_G, b = GOLD_DK_B)

        // Checkered Yellow/Black & Omega Heraldic Tilting Shield on Upper-Right Chest (+Z, exact match to photo!)
        val tsCx = 0.114f * s; val tsCy = by + 0.514f * s; val tsCz = 0.086f * s
        val tsRx = 10f; val tsRy = -24f; val tsRz = -8f
        fun tiltBox(lx: Float, ly: Float, lz: Float, sx: Float, sy: Float, sz: Float, r: Float, g: Float, b: Float) {
            val p = rotateLocal(lx, ly, lz, tsRx, tsRy, tsRz)
            m.addOrientedBox(tsCx + p[0], tsCy + p[1], tsCz + p[2], sx, sy, sz, rotXDeg = tsRx, rotYDeg = tsRy, rotZDeg = tsRz, r = r, g = g, b = b)
        }
        tiltBox(0f, 0f, 0f, 0.016f * s, 0.070f * s, 0.056f * s, BLUE_DK_R, BLUE_DK_G, BLUE_DK_B)
        // Yellow & Black top checker bar (2 rows x 4 columns)
        for (row in 0..1) {
            for (col in 0..3) {
                val isYellow = (row + col) % 2 == 0
                val cyOff = (0.025f - row * 0.010f) * s
                val czOff = (-0.018f + col * 0.012f) * s
                tiltBox(
                    0.008f * s, cyOff, czOff,
                    0.006f * s, 0.010f * s, 0.012f * s,
                    if (isYellow) 0.94f else 0.08f,
                    if (isYellow) 0.78f else 0.08f,
                    if (isYellow) 0.14f else 0.10f
                )
            }
        }
        // Red center badge + white dot on lower shield field
        tiltBox(0.008f * s, -0.012f * s, 0f, 0.006f * s, 0.030f * s, 0.030f * s, WAX_R, WAX_G, WAX_B)
        tiltBox(0.011f * s, -0.012f * s, 0f, 0.005f * s, 0.016f * s, 0.016f * s, WHITE_R, WHITE_G, WHITE_B)

        // 5. Massive Gold-Trimmed Pauldrons (Left & Right)
        buildPauldron(m, s, cy = baseYOr(by) + 0.502f * s, cz = -0.150f * s, isLeft = true, hasOmega = true)
        buildPauldron(m, s, cy = baseYOr(by) + 0.502f * s, cz = 0.150f * s, isLeft = false, hasOmega = false)

        // 6. Pure White Mk X Bladeguard Veteran Helmet (White Dome, Silver Skull Stud, Crimson Eyes, Dark Vertical Slits)
        val helmY = by + 0.602f * s
        val helmX = 0.014f * s
        m.addCylinder(helmX, helmY - 0.052f * s, 0f, 0.042f * s, 0.040f * s, 0.045f * s, 8, IRON_R, IRON_G, IRON_B)
        m.addOrientedEllipsoid(helmX, helmY, 0f, 0.076f * s, 0.078f * s, 0.068f * s, latSegs = 5, lonSegs = 10, r = WHITE_R, g = WHITE_G, b = WHITE_B)
        m.addOrientedBox(helmX - 0.005f * s, helmY + 0.072f * s, 0f, 0.096f * s, 0.022f * s, 0.024f * s, r = WHITE_R * 0.94f, g = WHITE_G * 0.94f, b = WHITE_B * 0.94f)
        // Silver forehead skull stud
        m.addOrientedEllipsoid(helmX + 0.070f * s, helmY + 0.036f * s, 0f, 0.014f * s, 0.016f * s, 0.014f * s, latSegs = 3, lonSegs = 6, r = STEEL_R * 1.35f, g = STEEL_G * 1.35f, b = STEEL_B * 1.35f)
        // Glowing Crimson Eye Lenses
        m.addOrientedBox(helmX + 0.066f * s, helmY + 0.008f * s, -0.024f * s, 0.022f * s, 0.016f * s, 0.026f * s, rotXDeg = -14f, rotYDeg = 18f, r = 0.98f, g = 0.16f, b = 0.14f, a = E)
        m.addOrientedBox(helmX + 0.066f * s, helmY + 0.008f * s, 0.024f * s, 0.022f * s, 0.016f * s, 0.026f * s, rotXDeg = 14f, rotYDeg = -18f, r = 0.98f, g = 0.16f, b = 0.14f, a = E)
        // White Mk X Respirator Faceplate with Dark Vertical Vent Slits + White Ear Pods
        m.addOrientedBox(helmX + 0.056f * s, helmY - 0.026f * s, 0f, 0.048f * s, 0.044f * s, 0.056f * s, rotZDeg = -14f, r = WHITE_R * 0.92f, g = WHITE_G * 0.92f, b = WHITE_B * 0.92f)
        for (slitZ in floatArrayOf(-0.018f, -0.006f, 0.006f, 0.018f)) {
            m.addOrientedBox(helmX + 0.079f * s, helmY - 0.026f * s, slitZ * s, 0.010f * s, 0.030f * s, 0.005f * s, rotZDeg = -14f, r = IRON_R, g = IRON_G, b = IRON_B)
        }
        m.addOrientedCylinder(helmX, helmY - 0.012f * s, -0.068f * s, helmX, helmY - 0.012f * s, -0.078f * s, 0.024f * s, 0.020f * s, 8, r = WHITE_R * 0.88f, g = WHITE_G * 0.88f, b = WHITE_B * 0.88f)
        m.addOrientedCylinder(helmX, helmY - 0.012f * s, 0.068f * s, helmX, helmY - 0.012f * s, 0.078f * s, 0.024f * s, 0.020f * s, 8, r = WHITE_R * 0.88f, g = WHITE_G * 0.88f, b = WHITE_B * 0.88f)

        // 7. Mk X Power Backpack + Towering Golden Iron Halo with 7 Radiating Spikes
        m.addOrientedBox(-0.105f * s, by + 0.46f * s, 0f, 0.095f * s, 0.165f * s, 0.145f * s, r = BLUE_DK_R, g = BLUE_DK_G, b = BLUE_DK_B)
        m.addOrientedEllipsoid(-0.115f * s, by + 0.555f * s, 0f, 0.045f * s, 0.045f * s, 0.045f * s, latSegs = 4, lonSegs = 8, r = BLUE_R, g = BLUE_G, b = BLUE_B)
        for (side in floatArrayOf(-1f, 1f)) {
            m.addOrientedCylinder(-0.112f * s, by + 0.51f * s, side * 0.048f * s, -0.124f * s, by + 0.585f * s, side * 0.118f * s, 0.026f * s, 0.032f * s, 8, r = BLUE_R, g = BLUE_G, b = BLUE_B)
            m.addOrientedEllipsoid(-0.126f * s, by + 0.595f * s, side * 0.126f * s, 0.044f * s, 0.044f * s, 0.044f * s, latSegs = 4, lonSegs = 8, r = BLUE_HI_R, g = BLUE_HI_G, b = BLUE_HI_B)
            m.addOrientedCylinder(-0.126f * s, by + 0.595f * s, side * 0.126f * s, -0.142f * s, by + 0.625f * s, side * 0.156f * s, 0.024f * s, 0.028f * s, 8, r = IRON_R, g = IRON_G, b = IRON_B)
        }
        // Blue Halo Mounting Pedestal + Golden Iron Halo Ring + 7 Pointed Rays
        val haloX = -0.090f * s
        val haloY = by + 0.778f * s
        val haloR = 0.090f * s
        m.addOrientedBox(haloX, by + 0.635f * s, 0f, 0.036f * s, 0.095f * s, 0.036f * s, r = BLUE_R, g = BLUE_G, b = BLUE_B)
        m.addArcTube(haloX, haloY, 0f, haloR, haloR, 0.014f * s, rotZDeg = 90f, startDeg = 0f, endDeg = 360f, arcSegs = 16, tubeSegs = 5, r = GOLD_R, g = GOLD_G, b = GOLD_B)
        val spikeAngles = floatArrayOf(-105f, -70f, -35f, 0f, 35f, 70f, 105f)
        for (deg in spikeAngles) {
            val rad = Math.toRadians(deg.toDouble())
            val dy = kotlin.math.cos(rad).toFloat()
            val dz = kotlin.math.sin(rad).toFloat()
            val len = when {
                kotlin.math.abs(deg) < 5f -> 0.072f * s
                kotlin.math.abs(deg) < 40f -> 0.048f * s
                else -> 0.040f * s
            }
            m.addOrientedCylinder(
                haloX, haloY + dy * (haloR - 0.004f * s), dz * (haloR - 0.004f * s),
                haloX, haloY + dy * (haloR + len), dz * (haloR + len),
                0.013f * s, 0.002f * s, 6, r = GOLD_R, g = GOLD_G, b = GOLD_B
            )
        }

        // 8. Right Arm (+Z): Extended Outward Gripping Master-Crafted Power Sword Diagonally Across Above Shoulder
        val rHandX = 0.095f * s
        val rHandY = by + 0.482f * s
        val rHandZ = 0.295f * s
        buildMarineArm(
            m, s,
            shX = 0f, shY = by + 0.495f * s, shZ = 0.152f * s,
            elX = 0.024f * s, elY = by + 0.462f * s, elZ = 0.242f * s,
            hdX = rHandX, hdY = rHandY, hdZ = rHandZ
        )
        // Sword local axis +Y rotated inward (-Z) & slightly back (-X) toward the Iron Halo
        val swRx = -64f; val swRy = 14f; val swRz = 0f
        fun swordBox(lx: Float, ly: Float, lz: Float, sx: Float, sy: Float, sz: Float, r: Float, g: Float, b: Float, a: Float = 1f) {
            val p = rotateLocal(lx, ly, lz, swRx, swRy, swRz)
            m.addOrientedBox(rHandX + p[0], rHandY + p[1], rHandZ + p[2], sx, sy, sz, rotXDeg = swRx, rotYDeg = swRy, rotZDeg = swRz, r = r, g = g, b = b, a = a)
        }
        fun swordPt(lx: Float, ly: Float, lz: Float): FloatArray {
            val p = rotateLocal(lx, ly, lz, swRx, swRy, swRz)
            return floatArrayOf(rHandX + p[0], rHandY + p[1], rHandZ + p[2])
        }
        // Pommel + Crimson Leather Hilt
        val pPom = swordPt(0f, -0.056f * s, 0f)
        m.addOrientedEllipsoid(pPom[0], pPom[1], pPom[2], 0.018f * s, 0.018f * s, 0.018f * s, latSegs = 3, lonSegs = 6, r = GOLD_R, g = GOLD_G, b = GOLD_B)
        val pGrip0 = swordPt(0f, -0.044f * s, 0f)
        val pGrip1 = swordPt(0f, 0.042f * s, 0f)
        m.addOrientedCylinder(pGrip0[0], pGrip0[1], pGrip0[2], pGrip1[0], pGrip1[1], pGrip1[2], 0.014f * s, 0.015f * s, 8, r = CAPE_R, g = CAPE_G, b = CAPE_B)
        // Winged Golden Crossguard
        swordBox(0f, 0.052f * s, 0f, 0.032f * s, 0.022f * s, 0.118f * s, GOLD_R, GOLD_G, GOLD_B)
        swordBox(0f, 0.064f * s, -0.052f * s, 0.024f * s, 0.026f * s, 0.022f * s, GOLD_R, GOLD_G, GOLD_B)
        swordBox(0f, 0.064f * s, 0.052f * s, 0.024f * s, 0.026f * s, 0.022f * s, GOLD_R, GOLD_G, GOLD_B)
        // Silver-Steel Broadsword Blade + Tapered Tip + Dark Fuller
        swordBox(0f, 0.215f * s, 0f, 0.013f * s, 0.305f * s, 0.042f * s, STEEL_R * 1.30f, STEEL_G * 1.30f, STEEL_B * 1.30f)
        swordBox(0f, 0.388f * s, 0f, 0.009f * s, 0.065f * s, 0.022f * s, STEEL_R * 1.40f, STEEL_G * 1.40f, STEEL_B * 1.40f)
        swordBox(0f, 0.195f * s, 0f, 0.015f * s, 0.220f * s, 0.010f * s, IRON_R * 1.4f, IRON_G * 1.4f, IRON_B * 1.4f)
        // Glowing Cyan Power-Field Lightning Arcs Along Blade Edge (as in photo!)
        swordBox(0.010f * s, 0.155f * s, -0.020f * s, 0.010f * s, 0.072f * s, 0.012f * s, 0.32f, 0.92f, 1.0f, a = E)
        swordBox(-0.008f * s, 0.245f * s, 0.022f * s, 0.010f * s, 0.080f * s, 0.012f * s, 0.32f, 0.92f, 1.0f, a = E)
        swordBox(0.008f * s, 0.315f * s, -0.018f * s, 0.010f * s, 0.058f * s, 0.010f * s, 0.32f, 0.92f, 1.0f, a = E)

        // 9. Left Arm (-Z): Bent Forward Bracing Massive Bone-Ivory & Gold Bladeguard Storm Shield
        buildMarineArm(
            m, s,
            shX = 0f, shY = by + 0.495f * s, shZ = -0.152f * s,
            elX = 0.042f * s, elY = by + 0.382f * s, elZ = -0.205f * s,
            hdX = 0.145f * s, hdY = by + 0.358f * s, hdZ = -0.165f * s
        )
        val shCx = 0.178f * s; val shCy = by + 0.335f * s; val shCz = -0.158f * s
        val shRx = -6f; val shRy = 30f; val shRz = 8f
        fun shieldBox(lx: Float, ly: Float, lz: Float, sx: Float, sy: Float, sz: Float, r: Float, g: Float, b: Float) {
            val p = rotateLocal(lx, ly, lz, shRx, shRy, shRz)
            m.addOrientedBox(shCx + p[0], shCy + p[1], shCz + p[2], sx, sy, sz, rotXDeg = shRx, rotYDeg = shRy, rotZDeg = shRz, r = r, g = g, b = b)
        }
        fun shieldSphere(lx: Float, ly: Float, lz: Float, rx: Float, ry: Float, rz: Float, r: Float, g: Float, b: Float) {
            val p = rotateLocal(lx, ly, lz, shRx, shRy, shRz)
            m.addOrientedEllipsoid(shCx + p[0], shCy + p[1], shCz + p[2], rx, ry, rz, rotXDeg = shRx, rotYDeg = shRy, rotZDeg = shRz, latSegs = 4, lonSegs = 8, r = r, g = g, b = b)
        }

        // Stepped/Notched Bone-Ivory Shield Backing Plate + Thick Imperial Gold Border
        shieldBox(0f, 0.095f * s, 0f, 0.026f * s, 0.180f * s, 0.235f * s, ivoryR, ivoryG, ivoryB)
        shieldBox(0f, -0.010f * s, 0f, 0.026f * s, 0.095f * s, 0.175f * s, ivoryR, ivoryG, ivoryB)
        shieldBox(0f, -0.115f * s, 0f, 0.026f * s, 0.165f * s, 0.220f * s, ivoryR, ivoryG, ivoryB)
        shieldBox(0f, -0.210f * s, 0f, 0.026f * s, 0.065f * s, 0.120f * s, ivoryR, ivoryG, ivoryB)
        // Gold Outer Frame Trim
        shieldBox(0.004f * s, 0.190f * s, 0f, 0.032f * s, 0.026f * s, 0.245f * s, GOLD_R, GOLD_G, GOLD_B)
        shieldBox(0.004f * s, -0.240f * s, 0f, 0.032f * s, 0.028f * s, 0.115f * s, GOLD_R, GOLD_G, GOLD_B)
        for (sSide in floatArrayOf(-1f, 1f)) {
            shieldBox(0.004f * s, 0.095f * s, sSide * 0.116f * s, 0.032f * s, 0.195f * s, 0.024f * s, GOLD_R, GOLD_G, GOLD_B)
            shieldBox(0.004f * s, -0.010f * s, sSide * 0.088f * s, 0.032f * s, 0.095f * s, 0.024f * s, GOLD_R, GOLD_G, GOLD_B)
            shieldBox(0.004f * s, -0.115f * s, sSide * 0.110f * s, 0.032f * s, 0.175f * s, 0.024f * s, GOLD_R, GOLD_G, GOLD_B)
        }
        // Large Golden Relic Cross + Spear Tip Finial
        shieldBox(0.018f * s, -0.015f * s, 0f, 0.022f * s, 0.355f * s, 0.044f * s, GOLD_R, GOLD_G, GOLD_B)
        shieldBox(0.018f * s, 0.065f * s, 0f, 0.022f * s, 0.046f * s, 0.190f * s, GOLD_R, GOLD_G, GOLD_B)
        shieldBox(0.018f * s, 0.160f * s, 0f, 0.022f * s, 0.024f * s, 0.072f * s, GOLD_DK_R, GOLD_DK_G, GOLD_DK_B)
        shieldBox(0.018f * s, -0.195f * s, 0f, 0.022f * s, 0.038f * s, 0.074f * s, GOLD_R, GOLD_G, GOLD_B)
        // Golden Sunburst Halo Ring behind Cross Center
        shieldSphere(0.016f * s, 0.065f * s, 0f, 0.014f * s, 0.056f * s, 0.056f * s, GOLD_DK_R, GOLD_DK_G, GOLD_DK_B)
        // Central Large Golden Skull Boss
        shieldSphere(0.034f * s, 0.068f * s, 0f, 0.026f * s, 0.030f * s, 0.025f * s, GOLD_R * 1.08f, GOLD_G * 1.08f, GOLD_B * 1.08f)
        shieldBox(0.030f * s, 0.044f * s, 0f, 0.018f * s, 0.016f * s, 0.020f * s, GOLD_DK_R, GOLD_DK_G, GOLD_DK_B)
        // 3 Smaller Stacked Skulls Descending the Vertical Cross Arm (matching photo!)
        for (skIdx in 0..2) {
            val sky = (-0.018f - skIdx * 0.048f) * s
            shieldSphere(0.030f * s, sky, 0f, 0.016f * s, 0.018f * s, 0.016f * s, GOLD_R * 1.05f, GOLD_G * 1.05f, GOLD_B * 1.05f)
        }
        // Crimson Wax Purity Seal & Twin Fluttering Cream Parchment Ribbons on Shield Front-Left
        shieldSphere(0.028f * s, 0.008f * s, -0.052f * s, 0.014f * s, 0.020f * s, 0.020f * s, WAX_R, WAX_G, WAX_B)
        shieldBox(0.026f * s, -0.056f * s, -0.058f * s, 0.008f * s, 0.095f * s, 0.020f * s, PARCH_R, PARCH_G, PARCH_B)
        shieldBox(0.024f * s, -0.050f * s, -0.038f * s, 0.008f * s, 0.082f * s, 0.018f * s, PARCH_R * 0.92f, PARCH_G * 0.92f, PARCH_B * 0.92f)
    }

    private fun buildChaosSpawn(m: MeshAccumulator) {
        val s = 1.15f
        // Palette matched closely to the Chaos Spawn miniature photo
        val darkR = 0.12f; val darkG = 0.14f; val darkB = 0.16f
        val midDarkR = 0.22f; val midDarkG = 0.24f; val midDarkB = 0.27f
        val paleR = 0.66f; val paleG = 0.63f; val paleB = 0.58f
        val paleShadeR = 0.46f; val paleShadeG = 0.44f; val paleShadeB = 0.42f
        val hornR = 0.78f; val hornG = 0.11f; val hornB = 0.10f
        val hornHiR = 0.90f; val hornHiG = 0.19f; val hornHiB = 0.15f
        val hornDkR = 0.46f; val hornDkG = 0.06f; val hornDkB = 0.06f
        val fleshPinkR = 0.78f; val fleshPinkG = 0.42f; val fleshPinkB = 0.40f
        val fleshTipR = 0.89f; val fleshTipG = 0.64f; val fleshTipB = 0.59f
        val fleshDkR = 0.56f; val fleshDkG = 0.23f; val fleshDkB = 0.24f

        fun addTubeChain(
            pts: Array<FloatArray>,
            radii: FloatArray,
            segs: Int,
            r0: Float, g0: Float, b0: Float,
            r1: Float, g1: Float, b1: Float
        ) {
            val n = pts.size - 1
            for (i in 0 until n) {
                val t = (i + 0.5f) / n
                val rr = r0 + (r1 - r0) * t
                val gg = g0 + (g1 - g0) * t
                val bb = b0 + (b1 - b0) * t
                m.addOrientedCylinder(
                    pts[i][0], pts[i][1], pts[i][2],
                    pts[i + 1][0], pts[i + 1][1], pts[i + 1][2],
                    radii[i], radii[i + 1],
                    segments = segs,
                    r = rr, g = gg, b = bb
                )
            }
        }

        // 1. Round Dark Textured Base + Gravel + Pale Dry Grass Tuft (50mm tabletop plinth)
        m.addCylinder(0f, 0.002f, 0f, 0.215f * s, 0.200f * s, 0.026f, 16, 0.15f, 0.15f, 0.16f)
        m.addCylinder(0f, 0.026f, 0f, 0.198f * s, 0.194f * s, 0.006f, 16, 0.23f, 0.23f, 0.23f)
        // Small rocks & grit
        m.addOrientedEllipsoid(0.08f * s, 0.032f, 0.06f * s, 0.028f * s, 0.011f, 0.024f * s, latSegs = 3, lonSegs = 6, r = 0.30f, g = 0.30f, b = 0.30f)
        m.addOrientedEllipsoid(-0.07f * s, 0.032f, -0.08f * s, 0.030f * s, 0.012f, 0.026f * s, latSegs = 3, lonSegs = 6, r = 0.26f, g = 0.26f, b = 0.26f)
        // Pale dry grass tuft in front-right (-Z) just inside left foot (as in photo)
        for (blade in -2..2) {
            val ang = blade * 0.25f
            m.addOrientedCylinder(
                0.085f * s, 0.030f, -0.055f * s,
                (0.085f + blade * 0.008f) * s, 0.076f, (-0.055f + ang * 0.045f) * s,
                0.008f * s, 0.002f * s, 5,
                r = 0.74f, g = 0.70f, b = 0.46f
            )
        }
        val by = 0.032f

        // 2. Wide Braced Muscular Legs + Crimson Spikes + Crimson-Clawed Feet
        // Right leg (+Z, viewer's left in front view)
        val rFootX = 0.030f * s; val rFootZ = 0.155f * s
        val rKneeX = -0.025f * s; val rKneeY = by + 0.145f * s; val rKneeZ = 0.125f * s
        val rHipX = -0.015f * s; val rHipY = by + 0.215f * s; val rHipZ = 0.068f * s
        m.addOrientedCylinder(rFootX, by + 0.025f * s, rFootZ, rKneeX, rKneeY, rKneeZ, 0.036f * s, 0.044f * s, 9, r = darkR, g = darkG, b = darkB)
        m.addOrientedCylinder(rKneeX, rKneeY, rKneeZ, rHipX, rHipY, rHipZ, 0.048f * s, 0.058f * s, 9, r = midDarkR, g = midDarkG, b = midDarkB)
        // Right splayed foot + 3 crimson claws
        m.addOrientedEllipsoid(rFootX + 0.01f * s, by + 0.018f * s, rFootZ, 0.052f * s, 0.022f * s, 0.045f * s, phiEndDeg = 90f, latSegs = 3, lonSegs = 6, r = darkR, g = darkG, b = darkB)
        val rToes = arrayOf(
            floatArrayOf(0.055f, 0.020f, 0.095f, 0.030f),
            floatArrayOf(0.045f, -0.015f, 0.088f, -0.025f),
            floatArrayOf(0.025f, 0.042f, 0.062f, 0.072f)
        )
        for (toe in rToes) {
            m.addOrientedCylinder(
                rFootX + toe[0] * 0.45f * s, by + 0.016f * s, rFootZ + toe[1] * 0.45f * s,
                rFootX + toe[0] * s, by + 0.012f * s, rFootZ + toe[1] * s,
                0.012f * s, 0.008f * s, 6, r = darkR, g = darkG, b = darkB
            )
            m.addOrientedCylinder(
                rFootX + toe[0] * s, by + 0.012f * s, rFootZ + toe[1] * s,
                rFootX + toe[2] * s, by + 0.006f * s, rFootZ + toe[3] * s,
                0.008f * s, 0.0015f * s, 5, r = hornR, g = hornG, b = hornB
            )
        }

        // Left leg (-Z, viewer's right in front view — spiked thigh & wide clawed foot)
        val lFootX = 0.010f * s; val lFootZ = -0.175f * s
        val lKneeX = -0.015f * s; val lKneeY = by + 0.145f * s; val lKneeZ = -0.130f * s
        val lHipX = -0.015f * s; val lHipY = by + 0.215f * s; val lHipZ = -0.068f * s
        m.addOrientedCylinder(lFootX, by + 0.025f * s, lFootZ, lKneeX, lKneeY, lKneeZ, 0.038f * s, 0.046f * s, 9, r = darkR, g = darkG, b = darkB)
        m.addOrientedCylinder(lKneeX, lKneeY, lKneeZ, lHipX, lHipY, lHipZ, 0.050f * s, 0.060f * s, 9, r = midDarkR, g = midDarkG, b = midDarkB)
        // Row of crimson dorsal spikes along left thigh/calf (clearly visible in photo!)
        for (spIdx in 0..3) {
            val t = spIdx / 3f
            val sx = lKneeX + (lHipX - lKneeX) * t + 0.032f * s
            val sy = lKneeY + (lHipY - lKneeY) * t + 0.012f * s
            val sz = lKneeZ + (lHipZ - lKneeZ) * t - 0.018f * s
            m.addOrientedCylinder(
                sx, sy, sz,
                sx + 0.026f * s, sy + 0.022f * s, sz - 0.028f * s,
                0.012f * s, 0.002f * s, 6, r = hornHiR, g = hornHiG, b = hornHiB
            )
        }
        // Left splayed foot + 4 crimson claws
        m.addOrientedEllipsoid(lFootX + 0.008f * s, by + 0.018f * s, lFootZ, 0.056f * s, 0.024f * s, 0.050f * s, phiEndDeg = 90f, latSegs = 3, lonSegs = 6, r = darkR, g = darkG, b = darkB)
        val lToes = arrayOf(
            floatArrayOf(0.058f, 0.018f, 0.105f, 0.032f),
            floatArrayOf(0.050f, -0.016f, 0.095f, -0.030f),
            floatArrayOf(0.020f, -0.045f, 0.055f, -0.085f),
            floatArrayOf(0.025f, 0.040f, 0.062f, 0.065f)
        )
        for (toe in lToes) {
            m.addOrientedCylinder(
                lFootX + toe[0] * 0.45f * s, by + 0.016f * s, lFootZ + toe[1] * 0.45f * s,
                lFootX + toe[0] * s, by + 0.012f * s, lFootZ + toe[1] * s,
                0.013f * s, 0.008f * s, 6, r = darkR, g = darkG, b = darkB
            )
            m.addOrientedCylinder(
                lFootX + toe[0] * s, by + 0.012f * s, lFootZ + toe[1] * s,
                lFootX + toe[2] * s, by + 0.006f * s, lFootZ + toe[3] * s,
                0.008f * s, 0.0015f * s, 5, r = hornHiR, g = hornHiG, b = hornHiB
            )
        }

        // 3. Hunched Muscular Beast Torso (Dark Back + Pale Grey-Flesh Chest & Rib Ridges)
        // Pelvis & Lower Abdomen
        m.addOrientedEllipsoid(-0.020f * s, by + 0.215f * s, 0f, 0.082f * s, 0.068f * s, 0.088f * s, latSegs = 4, lonSegs = 8, r = darkR, g = darkG, b = darkB)
        // Broad Hunched Upper Back & Shoulder Hump (dark charcoal)
        m.addOrientedEllipsoid(-0.025f * s, by + 0.315f * s, 0f, 0.128f * s, 0.118f * s, 0.132f * s, rotZDeg = -22f, latSegs = 5, lonSegs = 10, r = midDarkR, g = midDarkG, b = midDarkB)
        m.addOrientedEllipsoid(-0.065f * s, by + 0.355f * s, 0f, 0.095f * s, 0.085f * s, 0.105f * s, latSegs = 4, lonSegs = 8, r = darkR, g = darkG, b = darkB)
        // Pale Ash-Grey Chest, Collar Muscle Folds, and Ribcage Ridges
        m.addOrientedEllipsoid(0.052f * s, by + 0.285f * s, 0f, 0.088f * s, 0.092f * s, 0.102f * s, rotZDeg = -15f, latSegs = 5, lonSegs = 10, r = paleR, g = paleG, b = paleB)
        m.addOrientedEllipsoid(0.040f * s, by + 0.365f * s, 0f, 0.072f * s, 0.048f * s, 0.086f * s, rotZDeg = 12f, latSegs = 4, lonSegs = 8, r = paleR, g = paleG, b = paleB)
        for (rib in -1..2) {
            val ry = by + (0.245f + rib * 0.026f) * s
            m.addOrientedCylinder(
                0.040f * s, ry, -0.072f * s,
                0.102f * s, ry + 0.012f * s, 0f,
                0.014f * s, 0.016f * s, 6, r = paleShadeR, g = paleShadeG, b = paleShadeB
            )
            m.addOrientedCylinder(
                0.040f * s, ry, 0.072f * s,
                0.102f * s, ry + 0.012f * s, 0f,
                0.014f * s, 0.016f * s, 6, r = paleShadeR, g = paleShadeG, b = paleShadeB
            )
        }

        // 4. Low Forward-Hunched Skull Head & Giant Curved Segmented Crimson Horns
        val hx = 0.125f * s
        val hy = by + 0.248f * s
        val hz = 0.025f * s
        // Thick muscular neck hunched forward
        m.addOrientedCylinder(0.045f * s, by + 0.305f * s, 0.010f * s, hx - 0.015f * s, hy + 0.015f * s, hz, 0.056f * s, 0.046f * s, 8, r = paleShadeR, g = paleShadeG, b = paleShadeB)
        // Pale Skull Cranium & Cheekbones
        m.addOrientedEllipsoid(hx, hy + 0.010f * s, hz, 0.056f * s, 0.054f * s, 0.048f * s, rotYDeg = -14f, rotZDeg = -18f, latSegs = 5, lonSegs = 8, r = paleR, g = paleG, b = paleB)
        // Dark Sunken Eye Sockets
        m.addOrientedEllipsoid(hx + 0.042f * s, hy + 0.018f * s, hz - 0.020f * s, 0.014f * s, 0.013f * s, 0.013f * s, latSegs = 3, lonSegs = 6, r = darkR, g = darkG, b = darkB)
        m.addOrientedEllipsoid(hx + 0.042f * s, hy + 0.018f * s, hz + 0.020f * s, 0.014f * s, 0.013f * s, 0.013f * s, latSegs = 3, lonSegs = 6, r = darkR, g = darkG, b = darkB)
        // Snarling Jaw & Teeth
        m.addOrientedBox(hx + 0.036f * s, hy - 0.026f * s, hz, 0.038f * s, 0.026f * s, 0.036f * s, rotYDeg = -14f, rotZDeg = -22f, r = paleShadeR, g = paleShadeG, b = paleShadeB)
        for (toothZ in floatArrayOf(-0.012f, 0f, 0.012f)) {
            m.addOrientedBox(hx + 0.054f * s, hy - 0.022f * s, hz + toothZ * s, 0.008f * s, 0.016f * s, 0.007f * s, r = 0.88f, g = 0.85f, b = 0.78f)
        }

        // Giant Sweeping Twin Crimson Horns (arching UP from temples, WIDE outward, then FORWARD & DOWN curving inward under the jaw!)
        for (side in floatArrayOf(-1f, 1f)) {
            val hornPts = arrayOf(
                floatArrayOf(hx + 0.005f * s, hy + 0.042f * s, hz + side * 0.028f * s),
                floatArrayOf(hx + 0.015f * s, hy + 0.095f * s, hz + side * 0.068f * s),
                floatArrayOf(hx + 0.038f * s, hy + 0.118f * s, hz + side * 0.118f * s),
                floatArrayOf(hx + 0.065f * s, hy + 0.095f * s, hz + side * 0.155f * s),
                floatArrayOf(hx + 0.078f * s, hy + 0.040f * s, hz + side * 0.165f * s),
                floatArrayOf(hx + 0.074f * s, hy - 0.022f * s, hz + side * 0.145f * s),
                floatArrayOf(hx + 0.062f * s, hy - 0.070f * s, hz + side * 0.105f * s),
                floatArrayOf(hx + 0.048f * s, hy - 0.095f * s, hz + side * 0.052f * s),
                floatArrayOf(hx + 0.035f * s, hy - 0.092f * s, hz + side * 0.012f * s)
            )
            val hornRadii = floatArrayOf(
                0.028f * s, 0.026f * s, 0.024f * s, 0.022f * s, 0.019f * s, 0.016f * s, 0.012f * s, 0.007f * s, 0.002f * s
            )
            addTubeChain(hornPts, hornRadii, 8, hornDkR, hornDkG, hornDkB, hornHiR, hornHiG, hornHiB)
            // Segmented dark ridge rings near horn base (visible on upper brow in photo)
            for (rIdx in 1..3) {
                val p = hornPts[rIdx]
                m.addOrientedEllipsoid(p[0], p[1], p[2], 0.028f * s, 0.028f * s, 0.028f * s, latSegs = 3, lonSegs = 6, r = hornDkR, g = hornDkG, b = hornDkB)
            }
        }
        // Lower Curved Crimson Fang-Horns below jaw (prominent left fang curving down-inward + smaller right fang)
        addTubeChain(
            arrayOf(
                floatArrayOf(hx + 0.022f * s, hy - 0.028f * s, hz + 0.032f * s),
                floatArrayOf(hx + 0.042f * s, hy - 0.068f * s, hz + 0.055f * s),
                floatArrayOf(hx + 0.048f * s, hy - 0.108f * s, hz + 0.048f * s),
                floatArrayOf(hx + 0.040f * s, hy - 0.132f * s, hz + 0.025f * s)
            ),
            floatArrayOf(0.016f * s, 0.013f * s, 0.008f * s, 0.002f * s),
            7, hornDkR, hornDkG, hornDkB, hornHiR, hornHiG, hornHiB
        )
        addTubeChain(
            arrayOf(
                floatArrayOf(hx + 0.020f * s, hy - 0.026f * s, hz - 0.028f * s),
                floatArrayOf(hx + 0.038f * s, hy - 0.062f * s, hz - 0.045f * s),
                floatArrayOf(hx + 0.042f * s, hy - 0.092f * s, hz - 0.034f * s)
            ),
            floatArrayOf(0.013f * s, 0.009f * s, 0.002f * s),
            6, hornDkR, hornDkG, hornDkB, hornHiR, hornHiG, hornHiB
        )

        // 5. Asymmetrical Long Clawed Arms
        // Left Arm (-Z, viewer's right — massive arched upper arm + long outstretched forearm + 4 splayed crimson claws)
        val lShX = 0.005f * s; val lShY = by + 0.345f * s; val lShZ = -0.105f * s
        val lElX = -0.025f * s; val lElY = by + 0.375f * s; val lElZ = -0.225f * s
        val lHdX = 0.035f * s; val lHdY = by + 0.195f * s; val lHdZ = -0.335f * s
        m.addOrientedEllipsoid(lShX, lShY, lShZ - 0.015f * s, 0.060f * s, 0.056f * s, 0.056f * s, latSegs = 4, lonSegs = 8, r = paleShadeR, g = paleShadeG, b = paleShadeB)
        m.addOrientedCylinder(lShX, lShY, lShZ, lElX, lElY, lElZ, 0.044f * s, 0.034f * s, 8, r = midDarkR, g = midDarkG, b = midDarkB)
        m.addOrientedCylinder(lElX, lElY, lElZ, lHdX, lHdY, lHdZ, 0.032f * s, 0.026f * s, 8, r = darkR, g = darkG, b = darkB)
        // Left monstrous palm + 4 splayed clawed fingers
        m.addOrientedEllipsoid(lHdX + 0.01f * s, lHdY - 0.008f * s, lHdZ - 0.01f * s, 0.028f * s, 0.022f * s, 0.030f * s, latSegs = 3, lonSegs = 6, r = darkR, g = darkG, b = darkB)
        val lClaws = arrayOf(
            floatArrayOf(0.032f, 0.015f, -0.012f, 0.062f, 0.022f, -0.030f),
            floatArrayOf(0.025f, -0.005f, -0.038f, 0.052f, -0.014f, -0.085f),
            floatArrayOf(0.005f, -0.024f, -0.040f, 0.022f, -0.048f, -0.086f),
            floatArrayOf(-0.014f, -0.036f, -0.022f, -0.012f, -0.068f, -0.055f)
        )
        for (cl in lClaws) {
            m.addOrientedCylinder(
                lHdX, lHdY, lHdZ,
                lHdX + cl[0] * s, lHdY + cl[1] * s, lHdZ + cl[2] * s,
                0.011f * s, 0.007f * s, 5, r = midDarkR, g = midDarkG, b = midDarkB
            )
            m.addOrientedCylinder(
                lHdX + cl[0] * s, lHdY + cl[1] * s, lHdZ + cl[2] * s,
                lHdX + cl[3] * s, lHdY + cl[4] * s, lHdZ + cl[5] * s,
                0.007f * s, 0.0015f * s, 5, r = hornHiR, g = hornHiG, b = hornHiB
            )
        }

        // Right Arm (+Z, viewer's left — hunched forward reaching down with splayed crimson claws)
        val rShX = 0.010f * s; val rShY = by + 0.320f * s; val rShZ = 0.105f * s
        val rElX = -0.030f * s; val rElY = by + 0.255f * s; val rElZ = 0.195f * s
        val rHdX = 0.095f * s; val rHdY = by + 0.115f * s; val rHdZ = 0.235f * s
        m.addOrientedEllipsoid(rShX, rShY, rShZ + 0.010f * s, 0.056f * s, 0.052f * s, 0.052f * s, latSegs = 4, lonSegs = 8, r = midDarkR, g = midDarkG, b = midDarkB)
        m.addOrientedCylinder(rShX, rShY, rShZ, rElX, rElY, rElZ, 0.042f * s, 0.032f * s, 8, r = darkR, g = darkG, b = darkB)
        m.addOrientedCylinder(rElX, rElY, rElZ, rHdX, rHdY, rHdZ, 0.030f * s, 0.024f * s, 8, r = darkR, g = darkG, b = darkB)
        m.addOrientedEllipsoid(rHdX + 0.01f * s, rHdY - 0.008f * s, rHdZ, 0.025f * s, 0.020f * s, 0.026f * s, latSegs = 3, lonSegs = 6, r = darkR, g = darkG, b = darkB)
        val rClaws = arrayOf(
            floatArrayOf(0.032f, -0.012f, -0.015f, 0.060f, -0.034f, -0.024f),
            floatArrayOf(0.028f, -0.022f, 0.008f, 0.052f, -0.052f, 0.016f),
            floatArrayOf(0.012f, -0.026f, 0.026f, 0.025f, -0.056f, 0.048f),
            floatArrayOf(-0.008f, -0.016f, 0.030f, -0.016f, -0.042f, 0.055f)
        )
        for (cl in rClaws) {
            m.addOrientedCylinder(
                rHdX, rHdY, rHdZ,
                rHdX + cl[0] * s, rHdY + cl[1] * s, rHdZ + cl[2] * s,
                0.010f * s, 0.007f * s, 5, r = midDarkR, g = midDarkG, b = midDarkB
            )
            m.addOrientedCylinder(
                rHdX + cl[0] * s, rHdY + cl[1] * s, rHdZ + cl[2] * s,
                rHdX + cl[3] * s, rHdY + cl[4] * s, rHdZ + cl[5] * s,
                0.007f * s, 0.0015f * s, 5, r = hornHiR, g = hornHiG, b = hornHiB
            )
        }

        // 6. Mutated Fleshy Salmon-Pink Tentacles with Spikes (Dorsal Back Crown + Curling Chest/Belly Tentacle)
        // Dorsal Tentacle 1 (tallest left-upward writhing feeler, viewer's left-center)
        val t1 = arrayOf(
            floatArrayOf(-0.020f * s, by + 0.365f * s, 0.035f * s),
            floatArrayOf(-0.045f * s, by + 0.435f * s, 0.095f * s),
            floatArrayOf(-0.015f * s, by + 0.495f * s, 0.115f * s),
            floatArrayOf(0.015f * s, by + 0.555f * s, 0.065f * s),
            floatArrayOf(0.035f * s, by + 0.605f * s, 0.075f * s)
        )
        addTubeChain(t1, floatArrayOf(0.024f * s, 0.019f * s, 0.015f * s, 0.012f * s, 0.008f * s), 7, fleshDkR, fleshDkG, fleshDkB, fleshTipR, fleshTipG, fleshTipB)
        // Tiny spikes on dorsal tentacle 1 tip
        m.addOrientedCylinder(0.035f * s, by + 0.600f * s, 0.075f * s, 0.045f * s, by + 0.625f * s, 0.095f * s, 0.006f * s, 0.001f * s, 5, r = fleshTipR, g = fleshTipG, b = fleshTipB)

        // Dorsal Tentacle 2 (central tall spiky spire)
        val t2 = arrayOf(
            floatArrayOf(-0.040f * s, by + 0.365f * s, -0.010f * s),
            floatArrayOf(-0.065f * s, by + 0.445f * s, -0.035f * s),
            floatArrayOf(-0.045f * s, by + 0.525f * s, -0.015f * s),
            floatArrayOf(-0.025f * s, by + 0.595f * s, -0.040f * s)
        )
        addTubeChain(t2, floatArrayOf(0.022f * s, 0.018f * s, 0.014f * s, 0.009f * s), 7, fleshDkR, fleshDkG, fleshDkB, fleshTipR, fleshTipG, fleshTipB)
        m.addOrientedCylinder(-0.025f * s, by + 0.590f * s, -0.040f * s, -0.015f * s, by + 0.620f * s, -0.060f * s, 0.006f * s, 0.001f * s, 5, r = fleshTipR, g = fleshTipG, b = fleshTipB)

        // Dorsal Tentacle 3 (arching outward-right toward -Z shoulder)
        val t3 = arrayOf(
            floatArrayOf(-0.035f * s, by + 0.345f * s, -0.045f * s),
            floatArrayOf(-0.065f * s, by + 0.415f * s, -0.105f * s),
            floatArrayOf(-0.045f * s, by + 0.485f * s, -0.145f * s),
            floatArrayOf(-0.015f * s, by + 0.525f * s, -0.125f * s)
        )
        addTubeChain(t3, floatArrayOf(0.022f * s, 0.018f * s, 0.015f * s, 0.010f * s), 7, fleshPinkR, fleshPinkG, fleshPinkB, fleshTipR, fleshTipG, fleshTipB)
        m.addOrientedCylinder(-0.015f * s, by + 0.520f * s, -0.125f * s, 0.005f * s, by + 0.545f * s, -0.142f * s, 0.007f * s, 0.0015f * s, 5, r = fleshTipR, g = fleshTipG, b = fleshTipB)

        // Secondary dark-flesh coiled tendril curling around -Z upper arm/back (seen behind chest in photo)
        val tBack = arrayOf(
            floatArrayOf(-0.045f * s, by + 0.295f * s, -0.060f * s),
            floatArrayOf(-0.010f * s, by + 0.285f * s, -0.145f * s),
            floatArrayOf(0.035f * s, by + 0.315f * s, -0.125f * s),
            floatArrayOf(0.025f * s, by + 0.365f * s, -0.085f * s)
        )
        addTubeChain(tBack, floatArrayOf(0.024f * s, 0.020f * s, 0.016f * s, 0.012f * s), 7, darkR, darkG, darkB, fleshDkR, fleshDkG, fleshDkB)

        // Prominent Thick Curling Belly/Chest Tentacle with Spikes (sweeping low in front & curling right toward -Z!)
        val bellyTentacle = arrayOf(
            floatArrayOf(0.045f * s, by + 0.215f * s, 0.030f * s),
            floatArrayOf(0.075f * s, by + 0.145f * s, 0.070f * s),
            floatArrayOf(0.095f * s, by + 0.098f * s, 0.030f * s),
            floatArrayOf(0.105f * s, by + 0.108f * s, -0.035f * s),
            floatArrayOf(0.098f * s, by + 0.155f * s, -0.095f * s),
            floatArrayOf(0.072f * s, by + 0.195f * s, -0.115f * s)
        )
        addTubeChain(
            bellyTentacle,
            floatArrayOf(0.028f * s, 0.025f * s, 0.023f * s, 0.024f * s, 0.026f * s, 0.016f * s),
            8,
            fleshPinkR, fleshPinkG, fleshPinkB,
            fleshTipR, fleshTipG, fleshTipB
        )
        // Spikes bursting from the bulbous curling end of the chest tentacle (exact match to photo!)
        val spikeOrigins = arrayOf(
            floatArrayOf(0.098f * s, by + 0.165f * s, -0.098f * s, 0.130f * s, by + 0.195f * s, -0.135f * s),
            floatArrayOf(0.088f * s, by + 0.185f * s, -0.105f * s, 0.095f * s, by + 0.232f * s, -0.118f * s),
            floatArrayOf(0.075f * s, by + 0.192f * s, -0.112f * s, 0.062f * s, by + 0.212f * s, -0.160f * s),
            floatArrayOf(0.105f * s, by + 0.125f * s, -0.055f * s, 0.142f * s, by + 0.110f * s, -0.075f * s)
        )
        for (sp in spikeOrigins) {
            m.addOrientedCylinder(sp[0], sp[1], sp[2], sp[3], sp[4], sp[5], 0.011f * s, 0.002f * s, 6, r = fleshTipR, g = fleshTipG, b = fleshTipB)
        }
    }

    private fun buildTraitorGuardsman(m: MeshAccumulator, isSergeant: Boolean) {
        val s = 1.0f
        val coatR = 0.72f; val coatG = 0.66f; val coatB = 0.52f
        val pantR = 0.44f; val pantG = 0.46f; val pantB = 0.48f
        val armorR = 0.32f; val armorG = 0.36f; val armorB = 0.30f
        val helmR = 0.35f; val helmG = 0.40f; val helmB = 0.32f
        val leatherR = 0.42f; val leatherG = 0.26f; val leatherB = 0.16f
        val boneR = 0.88f; val boneG = 0.84f; val boneB = 0.72f

        m.addCylinder(0f, 0.002f, 0f, 0.160f, 0.152f, 0.024f, 16, 0.44f, 0.38f, 0.26f)
        m.addCylinder(0f, 0.024f, 0f, 0.152f, 0.148f, 0.005f, 16, 0.30f, 0.26f, 0.18f)
        val by = 0.029f

        for (side in floatArrayOf(-1f, 1f)) {
            val footX = if (side < 0f) 0.015f * s else 0.025f * s
            val footZ = side * 0.075f * s
            m.addOrientedBox(footX + 0.012f * s, by + 0.012f * s, footZ, 0.090f * s, 0.024f * s, 0.055f * s, r = 0.18f, g = 0.18f, b = 0.20f)
            m.addOrientedCylinder(footX, by + 0.030f * s, footZ, footX, by + 0.160f * s, footZ, 0.038f * s, 0.032f * s, 8, r = pantR, g = pantG, b = pantB)
        }

        m.addOrientedBox(0f, by + 0.280f * s, 0f, 0.080f * s, 0.120f * s, 0.095f * s, r = coatR, g = coatG, b = coatB)
        m.addOrientedBox(0.005f * s, by + 0.290f * s, 0f, 0.086f * s, 0.090f * s, 0.102f * s, r = armorR, g = armorG, b = armorB)

        val helmY = by + 0.460f * s
        m.addOrientedEllipsoid(0.010f * s, helmY, 0f, 0.055f * s, 0.058f * s, 0.050f * s, latSegs = 5, lonSegs = 8, r = helmR, g = helmG, b = helmB)

        if (isSergeant) {
            m.addOrientedEllipsoid(0.015f * s, helmY + 0.065f * s, -0.025f * s, 0.018f * s, 0.022f * s, 0.016f * s, latSegs = 4, lonSegs = 8, r = boneR, g = boneG, b = boneB)
            m.addOrientedCylinder(0.015f * s, helmY + 0.058f * s, -0.025f * s, 0.015f * s, helmY + 0.105f * s, -0.025f * s, 0.005f * s, 0.002f * s, 6, r = 0.7f, g = 0.7f, b = 0.7f)
            m.addOrientedEllipsoid(0.015f * s, helmY + 0.075f * s, 0.025f * s, 0.016f * s, 0.020f * s, 0.015f * s, latSegs = 4, lonSegs = 8, r = boneR, g = boneG, b = boneB)
            m.addOrientedBox(0.040f * s, by + 0.280f * s, 0.110f * s, 0.022f * s, 0.220f * s, 0.018f * s, rotZDeg = -15f, r = 0.75f, g = 0.78f, b = 0.82f)
            m.addOrientedBox(0.042f * s, by + 0.170f * s, 0.100f * s, 0.014f * s, 0.180f * s, 0.008f * s, rotZDeg = -15f, r = 0.85f, g = 0.12f, b = 0.12f)
        } else {
            m.addOrientedBox(0.035f * s, by + 0.300f * s, 0.065f * s, 0.028f * s, 0.160f * s, 0.025f * s, rotXDeg = 45f, r = leatherR, g = leatherG, b = leatherB)
        }
    }

    private fun buildDevastatorCenturion(m: MeshAccumulator) {
        val s = 1.08f
        m.addCylinder(0f, 0.002f, 0f, 0.235f, 0.225f, 0.030f, 18, 0.22f, 0.24f, 0.28f)
        m.addCylinder(0f, 0.030f, 0f, 0.225f, 0.218f, 0.006f, 18, 0.28f, 0.26f, 0.22f)
        val by = 0.036f
        // Heavy hydraulic Centurion legs
        for (side in floatArrayOf(-1f, 1f)) {
            val fz = side * 0.125f * s
            m.addOrientedBox(0.035f * s, by + 0.025f * s, fz, 0.160f * s, 0.050f * s, 0.110f * s, r = BLUE_DK_R, g = BLUE_DK_G, b = BLUE_DK_B)
            m.addOrientedCylinder(0.015f * s, by + 0.055f * s, fz, 0.015f * s, by + 0.285f * s, fz, 0.088f * s, 0.078f * s, 10, r = BLUE_R, g = BLUE_G, b = BLUE_B)
            m.addOrientedBox(0.092f * s, by + 0.185f * s, fz, 0.035f * s, 0.095f * s, 0.076f * s, r = GOLD_R, g = GOLD_G, b = GOLD_B)
        }
        // Broad Centurion siege torso + chest bolters
        m.addOrientedBox(0f, by + 0.445f * s, 0f, 0.260f * s, 0.280f * s, 0.300f * s, r = BLUE_R, g = BLUE_G, b = BLUE_B)
        m.addOrientedBox(0.138f * s, by + 0.460f * s, 0f, 0.040f * s, 0.120f * s, 0.160f * s, r = GOLD_R, g = GOLD_G, b = GOLD_B)
        for (bz in floatArrayOf(-0.045f, 0.045f)) {
            m.addOrientedCylinder(0.145f * s, by + 0.455f * s, bz * s, 0.225f * s, by + 0.455f * s, bz * s, 0.018f * s, 0.016f * s, 8, r = STEEL_R, g = STEEL_G, b = STEEL_B)
        }
        // Embedded Centurion helmet
        m.addOrientedBox(0.020f * s, by + 0.615f * s, 0f, 0.120f * s, 0.105f * s, 0.115f * s, r = BLUE_HI_R, g = BLUE_HI_G, b = BLUE_HI_B)
        m.addOrientedBox(0.082f * s, by + 0.625f * s, -0.024f * s, 0.015f * s, 0.014f * s, 0.022f * s, r = 0.95f, g = 0.25f, b = 0.20f, a = E)
        m.addOrientedBox(0.082f * s, by + 0.625f * s, 0.024f * s, 0.015f * s, 0.014f * s, 0.022f * s, r = 0.95f, g = 0.25f, b = 0.20f, a = E)
        // Massive Centurion pauldrons & twin-linked Heavy Bolter / Siege Drill arms
        for (side in floatArrayOf(-1f, 1f)) {
            val pz = side * 0.215f * s
            m.addOrientedBox(0f, by + 0.540f * s, pz, 0.210f * s, 0.150f * s, 0.140f * s, r = BLUE_R, g = BLUE_G, b = BLUE_B)
            m.addOrientedBox(0f, by + 0.610f * s, pz, 0.218f * s, 0.026f * s, 0.148f * s, r = GOLD_R, g = GOLD_G, b = GOLD_B)
            m.addOrientedBox(0.110f * s, by + 0.390f * s, pz, 0.240f * s, 0.110f * s, 0.105f * s, r = IRON_R, g = IRON_G, b = IRON_B)
            m.addOrientedCylinder(0.220f * s, by + 0.395f * s, pz - 0.020f * s, 0.380f * s, by + 0.395f * s, pz - 0.020f * s, 0.018f * s, 0.016f * s, 8, r = STEEL_R, g = STEEL_G, b = STEEL_B)
            m.addOrientedCylinder(0.220f * s, by + 0.395f * s, pz + 0.020f * s, 0.380f * s, by + 0.395f * s, pz + 0.020f * s, 0.018f * s, 0.016f * s, 8, r = STEEL_R, g = STEEL_G, b = STEEL_B)
        }
        // Heavy ammunition backpack
        m.addOrientedBox(-0.175f * s, by + 0.495f * s, 0f, 0.145f * s, 0.245f * s, 0.230f * s, r = IRON_R, g = IRON_G, b = IRON_B)
    }

    private fun buildInvaderAtv(m: MeshAccumulator) {
        val s = 1.12f
        m.addCylinder(0f, 0.002f, 0f, 0.38f * s, 0.36f * s, 0.032f, 18, 0.18f, 0.18f, 0.19f)
        val by = 0.034f
        for (wx in floatArrayOf(-0.22f, 0.22f)) {
            for (wz in floatArrayOf(-0.24f, 0.24f)) {
                m.addCylinder(wx * s, by + 0.08f * s, wz * s, 0.11f * s, 0.11f * s, 0.16f, 10, 0.15f, 0.15f, 0.16f)
            }
        }
        m.addOrientedBox(0f, by + 0.24f * s, 0f, 0.44f * s, 0.26f * s, 0.52f * s, r = BLUE_R, g = BLUE_G, b = BLUE_B)
        m.addOrientedBox(0.02f * s, by + 0.44f * s, -0.05f * s, 0.28f * s, 0.18f * s, 0.32f * s, r = BLUE_HI_R, g = BLUE_HI_G, b = BLUE_HI_B)
        m.addOrientedCylinder(0.05f * s, by + 0.56f * s, -0.15f * s, 0.05f * s, by + 0.56f * s, 0.35f * s, 0.045f * s, 0.042f * s, 10, r = STEEL_R, g = STEEL_G, b = STEEL_B)
        m.addOrientedBox(0.05f * s, by + 0.58f * s, 0.10f * s, 0.07f * s, 0.07f * s, 0.22f * s, r = GOLD_R, g = GOLD_G, b = GOLD_B)
    }

    private fun buildPlaguebearer(m: MeshAccumulator) {
        val s = 1.0f
        val skinR = 0.44f; val skinG = 0.56f; val skinB = 0.28f
        val skinDkR = 0.30f; val skinDkG = 0.39f; val skinDkB = 0.18f
        val hornR = 0.22f; val hornG = 0.20f; val hornB = 0.16f
        val rustR = 0.46f; val rustG = 0.24f; val rustB = 0.12f

        // 32mm Tabletop Base
        m.addCylinder(0f, 0.002f, 0f, 0.175f, 0.168f, 0.026f, 16, 0.25f, 0.27f, 0.18f)
        m.addCylinder(0f, 0.026f, 0f, 0.168f, 0.164f, 0.005f, 16, 0.28f, 0.33f, 0.17f)
        val by = 0.031f

        // Gaunt Nurgle legs
        for (side in floatArrayOf(-1f, 1f)) {
            val fz = side * 0.078f * s
            m.addOrientedBox(0.018f * s, by + 0.014f * s, fz, 0.095f * s, 0.028f * s, 0.052f * s, r = skinDkR, g = skinDkG, b = skinDkB)
            m.addOrientedCylinder(0.005f * s, by + 0.032f * s, fz, 0f, by + 0.230f * s, side * 0.062f * s, 0.036f * s, 0.044f * s, 8, r = skinR, g = skinG, b = skinB)
        }

        // Bloated Plaguebearer torso
        m.addOrientedEllipsoid(0.018f * s, by + 0.340f * s, 0f, 0.118f * s, 0.138f * s, 0.112f * s, latSegs = 6, lonSegs = 10, r = skinR, g = skinG, b = skinB)
        m.addOrientedEllipsoid(0.068f * s, by + 0.320f * s, 0f, 0.065f * s, 0.082f * s, 0.075f * s, latSegs = 4, lonSegs = 8, r = skinDkR, g = skinDkG, b = skinDkB)

        // Cyclopean head + single sweeping Nurgle horn + glowing yellow eye
        val headY = by + 0.515f * s
        m.addOrientedEllipsoid(0.022f * s, headY, 0f, 0.068f * s, 0.078f * s, 0.064f * s, latSegs = 5, lonSegs = 8, r = skinR, g = skinG, b = skinB)
        m.addOrientedEllipsoid(0.084f * s, headY + 0.012f * s, 0f, 0.018f * s, 0.022f * s, 0.022f * s, latSegs = 4, lonSegs = 6, r = 0.96f, g = 0.85f, b = 0.18f, a = E)
        m.addOrientedCylinder(0.024f * s, headY + 0.068f * s, 0f, -0.028f * s, headY + 0.195f * s, 0f, 0.022f * s, 0.005f * s, 8, r = hornR, g = hornG, b = hornB)

        // Arms & Rusted Plaguesword
        m.addOrientedCylinder(0.012f * s, by + 0.420f * s, -0.105f * s, 0.080f * s, by + 0.280f * s, -0.135f * s, 0.028f * s, 0.022f * s, 8, r = skinR, g = skinG, b = skinB)
        m.addOrientedCylinder(0.012f * s, by + 0.420f * s, 0.105f * s, 0.110f * s, by + 0.320f * s, 0.145f * s, 0.028f * s, 0.024f * s, 8, r = skinR, g = skinG, b = skinB)
        m.addOrientedBox(0.165f * s, by + 0.425f * s, 0.150f * s, 0.024f * s, 0.280f * s, 0.044f * s, rotZDeg = -28f, r = rustR, g = rustG, b = rustB)
    }

    private fun buildChaosBiker(m: MeshAccumulator) {
        val s = 1.0f
        val blackR = 0.09f; val blackG = 0.10f; val blackB = 0.12f
        val goldR = 0.86f; val goldG = 0.66f; val goldB = 0.25f
        val tireR = 0.14f; val tireG = 0.14f; val tireB = 0.15f
        val boneR = 0.82f; val boneG = 0.76f; val boneB = 0.58f

        // 75mm oval/round tabletop bike base
        m.addCylinder(0f, 0.002f, 0f, 0.280f * s, 0.268f * s, 0.028f, 18, 0.20f, 0.19f, 0.18f)
        val by = 0.030f

        // Front & rear armored bike wheels + twin exhausts
        for (wx in floatArrayOf(-0.185f, 0.195f)) {
            m.addOrientedCylinder(wx * s, by + 0.095f * s, -0.048f * s, wx * s, by + 0.095f * s, 0.048f * s, 0.095f * s, 0.095f * s, 12, r = tireR, g = tireG, b = tireB)
        }
        m.addOrientedBox(0.01f * s, by + 0.185f * s, 0f, 0.440f * s, 0.130f * s, 0.155f * s, r = blackR, g = blackG, b = blackB)
        m.addOrientedBox(0.205f * s, by + 0.215f * s, 0f, 0.120f * s, 0.090f * s, 0.170f * s, r = goldR, g = goldG, b = goldB)
        // Twin front Combi-bolter barrels
        for (bz in floatArrayOf(-0.042f, 0.042f)) {
            m.addOrientedCylinder(0.245f * s, by + 0.215f * s, bz * s, 0.345f * s, by + 0.215f * s, bz * s, 0.016f * s, 0.014f * s, 8, r = STEEL_R, g = STEEL_G, b = STEEL_B)
        }

        // Chaos Marine rider torso, pauldrons, spiked helmet & backpack
        m.addOrientedBox(-0.035f * s, by + 0.365f * s, 0f, 0.130f * s, 0.175f * s, 0.155f * s, rotZDeg = -14f, r = blackR, g = blackG, b = blackB)
        for (side in floatArrayOf(-1f, 1f)) {
            val pz = side * 0.115f * s
            m.addOrientedEllipsoid(-0.025f * s, by + 0.425f * s, pz, 0.072f * s, 0.068f * s, 0.062f * s, latSegs = 4, lonSegs = 8, r = blackR, g = blackG, b = blackB)
            m.addOrientedEllipsoid(-0.025f * s, by + 0.435f * s, pz, 0.076f * s, 0.018f * s, 0.066f * s, latSegs = 3, lonSegs = 8, r = goldR, g = goldG, b = goldB)
            m.addOrientedCylinder(-0.015f * s, by + 0.390f * s, pz, 0.130f * s, by + 0.310f * s, side * 0.090f * s, 0.028f * s, 0.024f * s, 8, r = blackR, g = blackG, b = blackB)
        }
        val helmY = by + 0.510f * s
        m.addOrientedEllipsoid(-0.010f * s, helmY, 0f, 0.062f * s, 0.066f * s, 0.056f * s, latSegs = 5, lonSegs = 8, r = blackR, g = blackG, b = blackB)
        for (side in floatArrayOf(-1f, 1f)) {
            m.addOrientedCylinder(-0.012f * s, helmY + 0.035f * s, side * 0.038f * s, -0.028f * s, helmY + 0.115f * s, side * 0.072f * s, 0.012f * s, 0.003f * s, 6, r = boneR, g = boneG, b = boneB)
        }
        m.addOrientedBox(-0.115f * s, by + 0.415f * s, 0f, 0.085f * s, 0.155f * s, 0.135f * s, rotZDeg = -12f, r = IRON_R, g = IRON_G, b = IRON_B)
    }

    private fun baseYOr(v: Float): Float = v
}
