package com.example.model

import androidx.compose.runtime.Immutable

enum class Faction(val displayName: String, val badgeTag: String) {
    MARINES("Ultramarines", "XIII: ULTRAMARINES"),
    BLACK_LEGION("Black Legion", "LEGION: BLACK LEGION"),
    XENOS("Tyranids", "HIVE FLEET: TYRANIDS")
}

enum class Facing(val dx: Int, val dy: Int, val label: String) {
    NORTH(0, -1, "N"),
    EAST(1, 0, "E"),
    SOUTH(0, 1, "S"),
    WEST(-1, 0, "W");

    fun turnLeft(): Facing = when (this) {
        NORTH -> WEST
        WEST -> SOUTH
        SOUTH -> EAST
        EAST -> NORTH
    }

    fun turnRight(): Facing = when (this) {
        NORTH -> EAST
        EAST -> SOUTH
        SOUTH -> WEST
        WEST -> NORTH
    }

    fun yawDegrees(): Float = when (this) {
        NORTH -> 90f
        EAST -> 0f
        SOUTH -> -90f
        WEST -> 180f
    }
}

enum class WarriorWeaponChoice(val label: String, val shortLabel: String) {
    BONESWORDS("Claws & Talons (Melee 2cm)", "Claws & Talons"),
    FLESHBORER("Deathspitter (Ranged Rng 5)", "Deathspitter")
}

enum class TerminatorWeaponChoice(val label: String, val shortLabel: String) {
    THUNDER_HAMMER_SHIELD("Thunder Hammer & Storm Shield (Melee 2cm)", "Hammer & Shield"),
    LIGHTNING_CLAWS("Twin Lightning Claws (Melee 2cm)", "Lightning Claws")
}

enum class LegionaryWeaponChoice(val label: String, val shortLabel: String) {
    BOLTGUN("Boltgun (24\" A2 BS3+ S5 AP-1 D1 Assault)", "Boltgun"),
    CHAINSWORD("Astartes Chainsword (Melee A4 WS3+ S5 AP-1 D1)", "Chainsword")
}

enum class ChaosLordWeaponChoice(
    val label: String,
    val shortLabel: String,
    val slot1: String,
    val slot2: String,
    val isDualMelee: Boolean
) {
    HAMMER_PISTOL("Daemon hammer & Plasma pistol", "Hammer + Pistol", "daemon_hammer", "plasma_pistol", false),
    HAMMER_FIST("Daemon hammer & Power fist (Dual Melee)", "Hammer + Fist", "daemon_hammer", "power_fist", true),
    ACCURSED_PISTOL("Accursed weapon & Plasma pistol", "Accursed + Pistol", "accursed_weapon", "plasma_pistol", false),
    ACCURSED_FIST("Accursed weapon & Power fist (Dual Melee)", "Accursed + Fist", "accursed_weapon", "power_fist", true),
    CHAINBLADE_PISTOL("Astartes chainblade & Plasma pistol", "Chainblade + Pistol", "astartes_chainblade", "plasma_pistol", false),
    CHAINBLADE_FIST("Astartes chainblade & Power fist (Dual Melee)", "Chainblade + Fist", "astartes_chainblade", "power_fist", true)
}

enum class ChaosBikerWeaponChoice(val label: String, val shortLabel: String) {
    PLASMA_GUN("Combi-bolter + Plasma gun & Bolt pistol (CCW)", "Plasma + Pistol"),
    CHAINSWORD("Combi-bolter + Astartes chainsword (4A S5 AP-1 D1)", "Chainsword")
}

@Immutable
data class UnitWeaponOptionInfo(
    val key: String,
    val shortLabel: String,
    val fullLabel: String
)

enum class UnitRoleCategory(
    val id: String,
    val title: String,
    val shortLabel: String,
    val badgeLabel: String,
    val emoji: String,
    val sortOrder: Int
) {
    ALL("all", "All Units", "ALL", "ALL", "✦", 0),
    CHARACTER("character", "Characters", "CHAR", "⭐ CHARACTER", "⭐", 1),
    HERO("hero", "Heroes", "HERO", "👑 HERO", "👑", 2),
    BATTLELINE("battleline", "Battleline", "BATTLELINE", "⚔️ BATTLELINE", "⚔️", 3),
    INFANTRY("infantry", "Infantry", "INFANTRY", "🛡️ INFANTRY", "🛡️", 4),
    MOUNTED("mounted", "Mounted", "MOUNTED", "🏍️ MOUNTED", "🏍️", 5),
    VEHICLE_MONSTER("vehicle_monster", "Vehicles & Monsters", "VEHICLE/MONST", "⚡ VEHICLE / MONST", "⚡", 6),
    ALLIANCE_IMPERIUM("alliance_imperium", "Alliance Imperium", "IMPERIUM", "🛡️ ALLIANCE IMPERIUM", "🛡️", 7),
    ALLIES_CHAOS("allies_chaos", "Allies Chaos", "ALLIES CHAOS", "☣️ ALLIES CHAOS", "☣️", 8)
}

enum class UnitArchetype {
    INTERCESSOR,
    INCURSOR,
    HELLBLASTER,
    ASSAULT_MARINE,
    BLADEGUARD,
    DEVASTATOR_CENTURION,
    TERMINATOR,
    CHAOS_TERMINATOR,
    CHAOS_LORD,
    CHAOS_SPAWN,
    POSSESSED,
    POSSESSED_CHAMPION,
    TRAITOR_GUARDSMAN,
    DREADNOUGHT,
    BRUTALIS_DREADNOUGHT,
    CAPTAIN,
    CAPTAIN_TITUS,
    TITUS_BLACKSHIELD,
    MALUM_CAEDO,
    DEATH_COMPANY_ASSAULT_INTERCESSOR,
    DEATHWATCH_BLACKSHIELD,
    INNER_CIRCLE_COMPANION,
    ASSAULT_INTERCESSOR,
    LEGIONARY,
    TERMAGANT,
    HORMAGAUNT,
    WARRIOR,
    GENESTEALER,
    VON_RYANS_LEAPER,
    CARNIFEX,
    HIVE_TYRANT,
    BIOVORE,
    SPORE_MINE,
    INVADER_ATV,
    CHAOS_BIKER,
    PLAGUEBEARER,
    PSYCHOPHAGE
}

enum class TraitorSquadWeaponChoice(val label: String, val shortLabel: String) {
    LASGUN("Lasgun (Range 5, A2 Assault BS4+ S3 AP0 D1)", "Lasgun"),
    CHAINSWORD("Astartes Chainsword (Melee A3 WS4+ S3 AP0 D1)", "Chainsword")
}

enum class TraitorSergeantWeaponChoice(val label: String, val shortLabel: String) {
    CHAINSWORD("Chainsword & Pistol (Melee A3 WS4+ S3 AP0 D1)", "Chainsword"),
    MELTAGUN("Meltagun [MELTA 2] (Range 3, A1 BS4+ S9 AP-4 D4)", "Meltagun"),
    PLASMAGUN("Plasmagun [RAPID FIRE 1] (Range 6, A1 BS4+ S7 AP-2 D1 • SC: S8 AP-3 D2 Haz)", "Plasmagun")
}

enum class PowerSwordProfile(val label: String) {
    STRIKE("STRIKE (A3 S7 AP-3 D3 DEV)"),
    SWEEP("SWEEP (A5 S6 AP-2 D2 SUST 1)")
}

@Immutable
data class WeaponProfile(
    val name: String,
    val range: Int,
    val attacksPerModel: Int,
    val skill: Int,
    val strength: Int,
    val armorPen: Int,
    val damage: Int,
    val sustainedHits: Int = 0,
    val assault: Boolean = false,
    val pistol: Boolean = false,
    val melta: Int = 0,
    val twinLinked: Boolean = false,
    val rapidFire: Int = 0,
    val antiFly: Int = 0,
    val cleave: Int = 0,
    val sustainedNonMonsterVehicle: Int = 0,
    val devastatingWounds: Boolean = false,
    val lethalHits: Boolean = false,
    val hazardous: Boolean = false,
    val hasSupercharge: Boolean = false,
    val superchargeStrength: Int = 0,
    val superchargeArmorPen: Int = 0,
    val superchargeDamage: Int = 0,
    val superchargeHazardous: Boolean = false
)

@Immutable
data class UnitTemplate(
    val id: String,
    val name: String,
    val faction: Faction,
    val archetype: UnitArchetype,
    val role: String,
    val points: Int,
    val squadSize: Int,
    val woundsPerModel: Int,
    val toughness: Int,
    val save: Int,
    val invulnSave: Int? = null,
    val armorPen: Int,
    val moveCm: Int,
    val strength: Int,
    val damage: Int,
    val attacksPerModel: Int,
    val range: Int,
    val ballisticSkill: Int,
    val weaponSkill: Int,
    val leadership: Int = 6,
    val objectiveControl: Int = 1,
    val baseDiameterMm: Int = 32,
    val isFly: Boolean = false,
    val isHero: Boolean = false,
    val feelNoPainTarget: Int? = null,
    val skillName: String,
    val skillDesc: String,
    val skillCooldown: Int,
    val passiveName: String,
    val passiveDesc: String,
    val weaponChoice: WarriorWeaponChoice? = null,
    val terminatorWeapon: TerminatorWeaponChoice? = null,
    val legionaryWeapon: LegionaryWeaponChoice? = null,
    val chaosLordWeaponChoice: ChaosLordWeaponChoice? = null,
    val chaosLordWeapons: List<String> = emptyList(),
    val mainWeaponName: String = "Primary Weapon",
    val mainWeaponAssault: Boolean = false,
    val mainWeaponHeavy: Boolean = false,
    val mainWeaponPistol: Boolean = false,
    val mainSustainedHits: Int = 0,
    val mainMelta: Int = 0,
    val mainTwinLinked: Boolean = false,
    val mainRapidFire: Int = 0,
    val mainAntiFly: Int = 0,
    val mainCleave: Int = 0,
    val mainSustainedNonMonsterVehicle: Int = 0,
    val meleeWeaponName: String = "Close Combat Weapon",
    val meleeAttacks: Int = 0,
    val meleeWeaponSkill: Int = 0,
    val meleeStrength: Int = 4,
    val meleeArmorPen: Int = 0,
    val meleeDamage: Int = 1,
    val meleeSustainedHits: Int = 0,
    val meleeTwinLinked: Boolean = false,
    val meleeAntiNonMonsterVehicle: Int = 0,
    val pistolWeaponName: String = "Bolt Pistol",
    val pistolAttacks: Int = 1,
    val pistolDamage: Int = 0,
    val pistolStrength: Int = 4,
    val pistolArmorPen: Int = 0,
    val pistolRange: Int = 3,
    val pistolCooldown: Int = 1,
    val pistolSustainedHits: Int = 0,
    val pistolIsPistol: Boolean = true,
    val pistolMelta: Int = 0,
    val pistolTwinLinked: Boolean = false,
    val pistolRapidFire: Int = 0,
    val pistolAntiFly: Int = 0,
    val leadableIds: List<String> = emptyList(),
    val auxRangedProfile: WeaponProfile? = null,
    val auxRangedProfile2: WeaponProfile? = null,
    val mainDevastatingWounds: Boolean = false,
    val mainLethalHits: Boolean = false,
    val mainIgnoresCover: Boolean = false,
    val mainWeaponTorrent: Boolean = false,
    val mainRandomAttacksDice: Int = 0,
    val meleeAntiPsyker: Int = 0,
    val meleeDevastatingWounds: Boolean = false,
    val isPsyker: Boolean = false,
    val secondaryPassiveName: String = "",
    val secondaryPassiveDesc: String = "",
    val pistolDevastatingWounds: Boolean = false,
    val auxMeleeProfile: WeaponProfile? = null,
    val warriorMeleeProfile: WeaponProfile? = null,
    val warriorRangedProfile: WeaponProfile? = null,
    val terminatorHammerProfile: WeaponProfile? = null,
    val terminatorClawsProfile: WeaponProfile? = null,
    val legionaryBoltgunProfile: WeaponProfile? = null,
    val legionaryChainswordProfile: WeaponProfile? = null,
    val traitorSquadWeapon: TraitorSquadWeaponChoice? = null,
    val traitorSergeantWeapon: TraitorSergeantWeaponChoice? = null,
    val chaosBikerWeapon: ChaosBikerWeaponChoice? = null,
    val mainWeaponHazardous: Boolean = false,
    val mainHasSupercharge: Boolean = false,
    val mainSuperchargeStrength: Int = 0,
    val mainSuperchargeArmorPen: Int = 0,
    val mainSuperchargeDamage: Int = 0,
    val mainSuperchargeHazardous: Boolean = false,
    val pistolHazardous: Boolean = false,
    val pistolHasSupercharge: Boolean = false,
    val pistolSuperchargeStrength: Int = 0,
    val pistolSuperchargeArmorPen: Int = 0,
    val pistolSuperchargeDamage: Int = 0,
    val pistolSuperchargeHazardous: Boolean = false,
    val baseSquadSize: Int? = null,
    val basePoints: Int? = null
) {
    val startingSquadSize: Int get() = (baseSquadSize ?: squadSize).coerceAtLeast(1)
    val startingPoints: Int get() = (basePoints ?: points).coerceAtLeast(0)
    val maxSquadSize: Int get() = if (startingSquadSize > 1) startingSquadSize * 2 else 1
    val supportsReinforcedSquad: Boolean get() = startingSquadSize > 1
    val maxTotalWounds: Int get() = squadSize * woundsPerModel
    val hasAnySuperchargeWeapon: Boolean
        get() = mainHasSupercharge ||
            pistolHasSupercharge ||
            (auxRangedProfile?.hasSupercharge == true) ||
            (auxRangedProfile2?.hasSupercharge == true)
    val hasDualMelee: Boolean
        get() = (archetype == UnitArchetype.CHAOS_LORD && (chaosLordWeaponChoice?.isDualMelee == true || auxMeleeProfile != null)) ||
            (archetype == UnitArchetype.INNER_CIRCLE_COMPANION && auxMeleeProfile != null)

    fun pointsForSquadSize(modelCount: Int): Int {
        val baseSize = startingSquadSize
        val basePts = startingPoints
        if (baseSize <= 1) return basePts
        val clamped = modelCount.coerceIn(baseSize, baseSize * 2)
        return if (clamped <= baseSize) basePts else basePts * 2
    }

    fun resolveSquadSize(modelCountOverride: Int?): UnitTemplate {
        val baseSize = startingSquadSize
        val basePts = startingPoints
        if (baseSize <= 1) return this
        val eff = (modelCountOverride ?: squadSize).coerceIn(baseSize, baseSize * 2)
        val effPts = pointsForSquadSize(eff)
        if (eff == squadSize && effPts == points && baseSquadSize == baseSize && basePoints == basePts) {
            return this
        }
        return copy(
            squadSize = eff,
            points = effPts,
            baseSquadSize = baseSize,
            basePoints = basePts
        )
    }

    fun resolveForSlot(weaponOption: String, squadSizeOverride: Int?): UnitTemplate =
        resolveWeaponOption(weaponOption).resolveSquadSize(squadSizeOverride)

    fun availableWeaponOptions(): List<UnitWeaponOptionInfo> = when (archetype) {
        UnitArchetype.LEGIONARY -> LegionaryWeaponChoice.entries.map {
            UnitWeaponOptionInfo(it.name, it.shortLabel, it.label)
        }
        UnitArchetype.TERMINATOR -> TerminatorWeaponChoice.entries.map {
            UnitWeaponOptionInfo(it.name, it.shortLabel, it.label)
        }
        UnitArchetype.WARRIOR -> WarriorWeaponChoice.entries.map {
            UnitWeaponOptionInfo(it.name, it.shortLabel, it.label)
        }
        UnitArchetype.CHAOS_LORD -> ChaosLordWeaponChoice.entries.map {
            UnitWeaponOptionInfo(it.name, it.shortLabel, it.label)
        }
        UnitArchetype.CHAOS_BIKER -> ChaosBikerWeaponChoice.entries.map {
            UnitWeaponOptionInfo(it.name, it.shortLabel, it.label)
        }
        else -> emptyList()
    }

    fun activeWeaponOptionKey(): String = when (archetype) {
        UnitArchetype.LEGIONARY -> (legionaryWeapon ?: if (isRangedMain) LegionaryWeaponChoice.BOLTGUN else LegionaryWeaponChoice.CHAINSWORD).name
        UnitArchetype.TERMINATOR -> (terminatorWeapon ?: TerminatorWeaponChoice.THUNDER_HAMMER_SHIELD).name
        UnitArchetype.WARRIOR -> (weaponChoice ?: WarriorWeaponChoice.BONESWORDS).name
        UnitArchetype.CHAOS_LORD -> (chaosLordWeaponChoice ?: ChaosLordWeaponChoice.HAMMER_PISTOL).name
        UnitArchetype.CHAOS_BIKER -> (chaosBikerWeapon ?: ChaosBikerWeaponChoice.PLASMA_GUN).name
        UnitArchetype.TRAITOR_GUARDSMAN -> "${traitorSquadWeapon ?: TraitorSquadWeaponChoice.LASGUN}|${traitorSergeantWeapon ?: TraitorSergeantWeaponChoice.CHAINSWORD}"
        else -> ""
    }

    fun resolveWeaponOption(optionKey: String): UnitTemplate {
        val key = optionKey.trim().ifBlank { activeWeaponOptionKey() }
        if (key.isBlank()) return this
        return when (archetype) {
            UnitArchetype.CHAOS_BIKER -> {
                val choice = ChaosBikerWeaponChoice.entries.firstOrNull { it.name == key }
                    ?: chaosBikerWeapon
                    ?: ChaosBikerWeaponChoice.PLASMA_GUN
                if (choice == ChaosBikerWeaponChoice.PLASMA_GUN) {
                    copy(
                        chaosBikerWeapon = choice,
                        range = 8,
                        attacksPerModel = 2,
                        ballisticSkill = 3,
                        weaponSkill = 3,
                        strength = 5,
                        armorPen = 1,
                        damage = 1,
                        mainWeaponName = "Combi-bolter",
                        mainWeaponAssault = false,
                        mainWeaponPistol = false,
                        mainRapidFire = 2,
                        auxRangedProfile = WeaponProfile(
                            name = "Plasma gun",
                            range = 8,
                            attacksPerModel = 1,
                            skill = 3,
                            strength = 7,
                            armorPen = 2,
                            damage = 1,
                            rapidFire = 1,
                            hasSupercharge = true,
                            superchargeStrength = 8,
                            superchargeArmorPen = 3,
                            superchargeDamage = 2,
                            superchargeHazardous = true
                        ),
                        pistolWeaponName = "Bolt pistol",
                        pistolAttacks = 1,
                        pistolDamage = 1,
                        pistolStrength = 4,
                        pistolArmorPen = 0,
                        pistolRange = 3,
                        pistolCooldown = 1,
                        pistolIsPistol = true,
                        meleeWeaponName = "Close combat weapon",
                        meleeAttacks = 3,
                        meleeWeaponSkill = 3,
                        meleeStrength = 4,
                        meleeArmorPen = 0,
                        meleeDamage = 1
                    )
                } else {
                    copy(
                        chaosBikerWeapon = choice,
                        range = 8,
                        attacksPerModel = 2,
                        ballisticSkill = 3,
                        weaponSkill = 3,
                        strength = 5,
                        armorPen = 1,
                        damage = 1,
                        mainWeaponName = "Combi-bolter",
                        mainWeaponAssault = false,
                        mainWeaponPistol = false,
                        mainRapidFire = 2,
                        auxRangedProfile = null,
                        pistolWeaponName = "None",
                        pistolAttacks = 0,
                        pistolDamage = 0,
                        pistolStrength = 0,
                        pistolArmorPen = 0,
                        pistolRange = 0,
                        pistolCooldown = 1,
                        pistolIsPistol = false,
                        meleeWeaponName = "Astartes chainsword",
                        meleeAttacks = 4,
                        meleeWeaponSkill = 3,
                        meleeStrength = 5,
                        meleeArmorPen = 1,
                        meleeDamage = 1
                    )
                }
            }
            UnitArchetype.TRAITOR_GUARDSMAN -> {
                val parts = key.split("|")
                val squadChoice = parts.firstOrNull { p -> TraitorSquadWeaponChoice.entries.any { it.name == p } }?.let { TraitorSquadWeaponChoice.valueOf(it) }
                    ?: traitorSquadWeapon
                    ?: TraitorSquadWeaponChoice.LASGUN
                val sgtChoice = parts.getOrNull(1)?.let { p -> TraitorSergeantWeaponChoice.entries.any { it.name == p } }?.let { if (it) TraitorSergeantWeaponChoice.valueOf(parts[1]) else null }
                    ?: parts.firstOrNull { p -> TraitorSergeantWeaponChoice.entries.any { it.name == p } }?.let { TraitorSergeantWeaponChoice.valueOf(it) }
                    ?: traitorSergeantWeapon
                    ?: TraitorSergeantWeaponChoice.CHAINSWORD

                val sqProf = when (squadChoice) {
                    TraitorSquadWeaponChoice.LASGUN -> WeaponProfile(name = "Lasgun", range = 5, attacksPerModel = 2, skill = 4, strength = 3, armorPen = 0, damage = 1, assault = true)
                    TraitorSquadWeaponChoice.CHAINSWORD -> WeaponProfile(name = "Astartes Chainsword", range = 1, attacksPerModel = 3, skill = 4, strength = 3, armorPen = 0, damage = 1)
                }
                val sgtAuxProf = when (sgtChoice) {
                    TraitorSergeantWeaponChoice.CHAINSWORD -> null
                    TraitorSergeantWeaponChoice.MELTAGUN -> WeaponProfile(name = "Meltagun", range = 3, attacksPerModel = 1, skill = 4, strength = 9, armorPen = 4, damage = 4, melta = 2)
                    TraitorSergeantWeaponChoice.PLASMAGUN -> WeaponProfile(
                        name = "Plasmagun",
                        range = 6,
                        attacksPerModel = 1,
                        skill = 4,
                        strength = 7,
                        armorPen = 2,
                        damage = 1,
                        rapidFire = 1,
                        hasSupercharge = true,
                        superchargeStrength = 8,
                        superchargeArmorPen = 3,
                        superchargeDamage = 2,
                        superchargeHazardous = true
                    )
                }
                val isRangedSq = squadChoice == TraitorSquadWeaponChoice.LASGUN
                copy(
                    traitorSquadWeapon = squadChoice,
                    traitorSergeantWeapon = sgtChoice,
                    range = if (isRangedSq) sqProf.range else 1,
                    attacksPerModel = sqProf.attacksPerModel,
                    ballisticSkill = sqProf.skill,
                    weaponSkill = sqProf.skill,
                    strength = sqProf.strength,
                    armorPen = sqProf.armorPen,
                    damage = sqProf.damage,
                    mainWeaponName = sqProf.name,
                    mainWeaponAssault = sqProf.assault,
                    mainWeaponPistol = false,
                    auxRangedProfile = sgtAuxProf,
                    meleeWeaponName = if (isRangedSq) "Close combat weapon" else sqProf.name,
                    meleeAttacks = if (isRangedSq) 2 else sqProf.attacksPerModel,
                    meleeWeaponSkill = sqProf.skill,
                    meleeStrength = sqProf.strength,
                    meleeArmorPen = sqProf.armorPen,
                    meleeDamage = sqProf.damage
                )
            }
            UnitArchetype.LEGIONARY -> {
                val choice = LegionaryWeaponChoice.entries.firstOrNull { it.name == key }
                    ?: legionaryWeapon
                    ?: LegionaryWeaponChoice.BOLTGUN
                val boltgunProf = legionaryBoltgunProfile ?: WeaponProfile(
                    name = "Boltgun",
                    range = 5,
                    attacksPerModel = 2,
                    skill = 3,
                    strength = 5,
                    armorPen = 1,
                    damage = 1,
                    assault = true
                )
                val chainswordProf = legionaryChainswordProfile ?: WeaponProfile(
                    name = "Astartes Chainsword",
                    range = 1,
                    attacksPerModel = 4,
                    skill = 3,
                    strength = 5,
                    armorPen = 1,
                    damage = 1
                )
                if (choice == LegionaryWeaponChoice.BOLTGUN) {
                    copy(
                        legionaryWeapon = choice,
                        range = boltgunProf.range.coerceAtLeast(2),
                        attacksPerModel = boltgunProf.attacksPerModel,
                        ballisticSkill = boltgunProf.skill,
                        weaponSkill = chainswordProf.skill,
                        strength = boltgunProf.strength,
                        armorPen = boltgunProf.armorPen,
                        damage = boltgunProf.damage,
                        mainWeaponName = boltgunProf.name,
                        mainWeaponAssault = boltgunProf.assault,
                        mainWeaponPistol = boltgunProf.pistol,
                        mainSustainedHits = boltgunProf.sustainedHits,
                        mainTwinLinked = boltgunProf.twinLinked,
                        meleeWeaponName = "Close combat weapon",
                        meleeAttacks = 3,
                        meleeWeaponSkill = 3,
                        meleeStrength = 4,
                        meleeArmorPen = 0,
                        meleeDamage = 1,
                        meleeSustainedHits = 0,
                        meleeTwinLinked = false,
                        legionaryBoltgunProfile = boltgunProf,
                        legionaryChainswordProfile = chainswordProf
                    )
                } else {
                    copy(
                        legionaryWeapon = choice,
                        range = 1,
                        attacksPerModel = chainswordProf.attacksPerModel,
                        ballisticSkill = boltgunProf.skill,
                        weaponSkill = chainswordProf.skill,
                        strength = chainswordProf.strength,
                        armorPen = chainswordProf.armorPen,
                        damage = chainswordProf.damage,
                        mainWeaponName = chainswordProf.name,
                        mainWeaponAssault = false,
                        mainWeaponPistol = false,
                        mainSustainedHits = chainswordProf.sustainedHits,
                        mainTwinLinked = chainswordProf.twinLinked,
                        meleeWeaponName = chainswordProf.name,
                        meleeAttacks = chainswordProf.attacksPerModel,
                        meleeWeaponSkill = chainswordProf.skill,
                        meleeStrength = chainswordProf.strength,
                        meleeArmorPen = chainswordProf.armorPen,
                        meleeDamage = chainswordProf.damage,
                        meleeSustainedHits = chainswordProf.sustainedHits,
                        meleeTwinLinked = chainswordProf.twinLinked,
                        legionaryBoltgunProfile = boltgunProf,
                        legionaryChainswordProfile = chainswordProf
                    )
                }
            }

            UnitArchetype.TERMINATOR -> {
                val choice = TerminatorWeaponChoice.entries.firstOrNull { it.name == key }
                    ?: terminatorWeapon
                    ?: TerminatorWeaponChoice.THUNDER_HAMMER_SHIELD
                val hammerProf = terminatorHammerProfile ?: WeaponProfile(
                    name = "Thunder Hammer & Storm Shield",
                    range = 1,
                    attacksPerModel = 3,
                    skill = 3,
                    strength = 8,
                    armorPen = 2,
                    damage = 3
                )
                val clawsProf = terminatorClawsProfile ?: WeaponProfile(
                    name = "Twin Lightning Claws",
                    range = 1,
                    attacksPerModel = 6,
                    skill = 3,
                    strength = 5,
                    armorPen = 2,
                    damage = 1,
                    twinLinked = true
                )
                val active = if (choice == TerminatorWeaponChoice.THUNDER_HAMMER_SHIELD) hammerProf else clawsProf
                val resolvedWounds = when {
                    choice == TerminatorWeaponChoice.LIGHTNING_CLAWS && woundsPerModel == 4 -> 3
                    choice == TerminatorWeaponChoice.THUNDER_HAMMER_SHIELD && woundsPerModel == 3 -> 4
                    else -> woundsPerModel
                }
                copy(
                    terminatorWeapon = choice,
                    woundsPerModel = resolvedWounds,
                    range = 1,
                    attacksPerModel = active.attacksPerModel,
                    weaponSkill = active.skill,
                    strength = active.strength,
                    armorPen = active.armorPen,
                    damage = active.damage,
                    mainWeaponName = active.name,
                    mainWeaponAssault = false,
                    mainWeaponPistol = false,
                    mainSustainedHits = active.sustainedHits,
                    mainTwinLinked = active.twinLinked,
                    terminatorHammerProfile = hammerProf,
                    terminatorClawsProfile = clawsProf
                )
            }

            UnitArchetype.WARRIOR -> {
                val choice = WarriorWeaponChoice.entries.firstOrNull { it.name == key }
                    ?: weaponChoice
                    ?: WarriorWeaponChoice.BONESWORDS
                val meleeProf = warriorMeleeProfile ?: WeaponProfile(
                    name = "Tyranid Warrior Claws & Talons",
                    range = 1,
                    attacksPerModel = 6,
                    skill = 3,
                    strength = 5,
                    armorPen = 2,
                    damage = 1,
                    twinLinked = true
                )
                val rangedProf = warriorRangedProfile ?: WeaponProfile(
                    name = "Deathspitter",
                    range = 5,
                    attacksPerModel = 3,
                    skill = 4,
                    strength = 5,
                    armorPen = 1,
                    damage = 1
                )
                val active = if (choice == WarriorWeaponChoice.BONESWORDS) meleeProf else rangedProf
                copy(
                    weaponChoice = choice,
                    range = active.range,
                    attacksPerModel = active.attacksPerModel,
                    ballisticSkill = rangedProf.skill,
                    weaponSkill = meleeProf.skill,
                    strength = active.strength,
                    armorPen = active.armorPen,
                    damage = active.damage,
                    mainWeaponName = active.name,
                    mainWeaponAssault = active.assault,
                    mainWeaponPistol = active.pistol,
                    mainSustainedHits = active.sustainedHits,
                    mainTwinLinked = active.twinLinked,
                    meleeWeaponName = meleeProf.name,
                    meleeAttacks = meleeProf.attacksPerModel,
                    meleeWeaponSkill = meleeProf.skill,
                    meleeStrength = meleeProf.strength,
                    meleeArmorPen = meleeProf.armorPen,
                    meleeDamage = meleeProf.damage,
                    meleeSustainedHits = meleeProf.sustainedHits,
                    meleeTwinLinked = meleeProf.twinLinked,
                    warriorMeleeProfile = meleeProf,
                    warriorRangedProfile = rangedProf
                )
            }

            UnitArchetype.CHAOS_LORD -> {
                val choice = ChaosLordWeaponChoice.entries.firstOrNull { it.name == key }
                    ?: chaosLordWeaponChoice
                    ?: ChaosLordWeaponChoice.HAMMER_PISTOL
                val primaryMelee = when (choice.slot1) {
                    "daemon_hammer" -> WeaponProfile(name = "Daemon hammer", range = 1, attacksPerModel = 5, skill = 3, strength = 8, armorPen = 2, damage = 2)
                    "astartes_chainblade" -> WeaponProfile(name = "Astartes chainblade", range = 1, attacksPerModel = 7, skill = 2, strength = 5, armorPen = 1, damage = 1)
                    else -> WeaponProfile(name = "Accursed weapon", range = 1, attacksPerModel = 6, skill = 2, strength = 6, armorPen = 2, damage = 1)
                }
                val secMelee = if (choice.slot2 == "power_fist") {
                    WeaponProfile(name = "Power fist", range = 1, attacksPerModel = 5, skill = 3, strength = 8, armorPen = 2, damage = 2)
                } else null
                val hasPistol = choice.slot2 == "plasma_pistol"
                copy(
                    chaosLordWeaponChoice = choice,
                    chaosLordWeapons = listOf(choice.slot1, choice.slot2),
                    range = 1,
                    attacksPerModel = primaryMelee.attacksPerModel,
                    weaponSkill = primaryMelee.skill,
                    ballisticSkill = 2,
                    strength = primaryMelee.strength,
                    armorPen = primaryMelee.armorPen,
                    damage = primaryMelee.damage,
                    mainWeaponName = primaryMelee.name,
                    mainWeaponAssault = false,
                    mainWeaponPistol = false,
                    meleeWeaponName = primaryMelee.name,
                    meleeAttacks = primaryMelee.attacksPerModel,
                    meleeWeaponSkill = primaryMelee.skill,
                    meleeStrength = primaryMelee.strength,
                    meleeArmorPen = primaryMelee.armorPen,
                    meleeDamage = primaryMelee.damage,
                    pistolWeaponName = if (hasPistol) "Plasma pistol" else "None",
                    pistolAttacks = if (hasPistol) 1 else 0,
                    pistolDamage = if (hasPistol) 1 else 0,
                    pistolStrength = if (hasPistol) 7 else 0,
                    pistolArmorPen = if (hasPistol) 2 else 0,
                    pistolRange = if (hasPistol) 3 else 0,
                    pistolCooldown = 1,
                    pistolIsPistol = true,
                    pistolHasSupercharge = hasPistol,
                    pistolSuperchargeStrength = if (hasPistol) 8 else 0,
                    pistolSuperchargeArmorPen = if (hasPistol) 3 else 0,
                    pistolSuperchargeDamage = if (hasPistol) 2 else 0,
                    pistolSuperchargeHazardous = hasPistol,
                    auxMeleeProfile = secMelee
                )
            }

            else -> this
        }
    }
    val hasPistol: Boolean get() = pistolDamage > 0 && pistolRange > 0
    val hasAuxRanged: Boolean get() = auxRangedProfile != null && auxRangedProfile.damage > 0 && auxRangedProfile.range > 1
    val isRangedMain: Boolean get() = range > 1
    val effectiveMeleeWeaponName: String
        get() = if (isRangedMain) meleeWeaponName.ifBlank { "Close Combat Weapon" } else mainWeaponName
    val effectiveMeleeAttacks: Int
        get() = if (isRangedMain && meleeAttacks > 0) meleeAttacks else attacksPerModel
    val effectiveMeleeWeaponSkill: Int
        get() = if (isRangedMain && meleeWeaponSkill in 2..6) meleeWeaponSkill else weaponSkill
    val effectiveMeleeStrength: Int
        get() = if (isRangedMain) meleeStrength else strength
    val effectiveMeleeArmorPen: Int
        get() = if (isRangedMain) meleeArmorPen else armorPen
    val effectiveMeleeDamage: Int
        get() = if (isRangedMain) meleeDamage.coerceAtLeast(1) else damage
    val effectiveMeleeSustainedHits: Int
        get() = if (isRangedMain) meleeSustainedHits.coerceAtLeast(0) else mainSustainedHits.coerceAtLeast(0)
    val effectiveMeleeTwinLinked: Boolean
        get() = if (isRangedMain) meleeTwinLinked else mainTwinLinked

    val category: UnitRoleCategory
        get() = when {
            archetype == UnitArchetype.DEATH_COMPANY_ASSAULT_INTERCESSOR ||
                archetype == UnitArchetype.DEATHWATCH_BLACKSHIELD ||
                archetype == UnitArchetype.INNER_CIRCLE_COMPANION ||
                role.contains("Alliance", ignoreCase = true) ||
                role.contains("Death Company", ignoreCase = true) ->
                UnitRoleCategory.ALLIANCE_IMPERIUM

            archetype == UnitArchetype.PLAGUEBEARER ||
                role.contains("Allies Chaos", ignoreCase = true) ->
                UnitRoleCategory.ALLIES_CHAOS

            archetype == UnitArchetype.CHAOS_LORD || archetype == UnitArchetype.POSSESSED_CHAMPION || role.contains("Character", ignoreCase = true) ->
                UnitRoleCategory.CHARACTER

            isHero || archetype == UnitArchetype.CAPTAIN || archetype == UnitArchetype.CAPTAIN_TITUS || archetype == UnitArchetype.TITUS_BLACKSHIELD || archetype == UnitArchetype.MALUM_CAEDO || archetype == UnitArchetype.HIVE_TYRANT ||
                role.contains("Hero", ignoreCase = true) || role.contains("Leader", ignoreCase = true) ->
                UnitRoleCategory.HERO

            archetype == UnitArchetype.INVADER_ATV || archetype == UnitArchetype.CHAOS_BIKER || role.contains("Mounted", ignoreCase = true) ->
                UnitRoleCategory.MOUNTED

            role.contains("Battleline", ignoreCase = true) ||
                archetype == UnitArchetype.INTERCESSOR || archetype == UnitArchetype.ASSAULT_MARINE ||
                archetype == UnitArchetype.LEGIONARY || archetype == UnitArchetype.TERMAGANT ||
                archetype == UnitArchetype.HORMAGAUNT ->
                UnitRoleCategory.BATTLELINE

            archetype == UnitArchetype.DREADNOUGHT || archetype == UnitArchetype.BRUTALIS_DREADNOUGHT ||
                archetype == UnitArchetype.CARNIFEX || archetype == UnitArchetype.PSYCHOPHAGE ||
                archetype == UnitArchetype.SPORE_MINE ||
                role.contains("Walker", ignoreCase = true) || role.contains("Monster", ignoreCase = true) ||
                role.contains("Vehicle", ignoreCase = true) ->
                UnitRoleCategory.VEHICLE_MONSTER

            else -> UnitRoleCategory.INFANTRY
        }
}

@Immutable
data class RosterSlot(
    val slotId: String,
    val templateId: String,
    val weaponOption: String = "",
    val squadSizeOverride: Int? = null
)

enum class TerrainType {
    OPEN,
    RUIN_WALL,
    PILLAR,
    BARRICADE,
    CONTAINER,
    CRATE,
    CRATER,
    OBJECTIVE
}

@Immutable
data class GridPos(val x: Int, val y: Int) {
    fun manhattan(other: GridPos): Int = kotlin.math.abs(x - other.x) + kotlin.math.abs(y - other.y)
    fun chebyshev(other: GridPos): Int = maxOf(kotlin.math.abs(x - other.x), kotlin.math.abs(y - other.y))
}

@Immutable
data class WorldPos(val x: Float, val y: Float)

@Immutable
data class MovePreview(
    val targetX: Float,
    val targetY: Float,
    val distanceCm: Float,
    val path: List<WorldPos>
)

@Immutable
class SectorMap(val id: Long, val rows: Array<Array<TerrainType>>) {
    operator fun get(y: Int): Array<TerrainType> = rows[y]
    fun at(x: Int, y: Int): TerrainType = rows[y][x]
    override fun equals(other: Any?): Boolean = other is SectorMap && other.id == id && other.rows === rows
    override fun hashCode(): Int = id.hashCode()
}

@Immutable
data class BattleUnit(
    val uid: String,
    val template: UnitTemplate,
    val faction: Faction,
    val x: Int,
    val y: Int,
    val facing: Facing,
    val totalWounds: Int,
    val maxTotalWounds: Int,
    val moveCmLeft: Float,
    val hasAdvanced: Boolean = false,
    val hasCharged: Boolean = false,
    val hasShot: Boolean = false,
    val hasFought: Boolean = false,
    val hasUsedExtraMelee: Boolean = false,
    val hasFiredMain: Boolean = false,
    val hasFiredPistol: Boolean = false,
    val hasFiredAux: Boolean = false,
    val hasFiredAux2: Boolean = false,
    val worldX: Float = x.toFloat(),
    val worldY: Float = y.toFloat(),
    val facingDeg: Float = facing.yawDegrees(),
    val skillCooldownLeft: Int = 0,
    val pistolCooldownLeft: Int = 0,
    val buffTurnsLeft: Int = 0,
    val activeBuffLabel: String? = null,
    val damageReductionTurns: Int = 0,
    val stealthTurnsLeft: Int = 0,
    val auraBuffed: Boolean = false,
    val kills: Int = 0,
    val damageDealt: Int = 0,
    val ownerPlayerId: String = "PLAYER",
    val ownerPlayerName: String = "",
    val markedByTeam: Int? = null,
    val meleeChargeBuffActive: Boolean = false,
    val bladeguardRerollBuffActive: Boolean = false,
    val legionaryWoundRerollBuffActive: Boolean = false,
    val unholyBloodshedActive: Boolean = false,
    val darkPactApBuffActive: Boolean = false,
    val darkPactRerollUsed: Boolean = false,
    val brutalisChargeBuffActive: Boolean = false,
    val brutalisAttackStacks: Int = 0,
    val brutalisStackEarnedThisTurn: Boolean = false,
    val chaosSpawnBuffStacks: Int = 0,
    val chaosSpawnStackEarnedThisTurn: Boolean = false,
    val attachedLeaderUid: String? = null,
    val bodyguardUid: String? = null,
    val isHero: Boolean = false,
    val hasFeelNoPain: Boolean = false,
    val inheritedPassiveIds: List<String> = emptyList(),
    val honourOfUltramarPendingRemoval: Boolean = false,
    val powerSwordProfile: PowerSwordProfile = PowerSwordProfile.STRIKE,
    val chaosLordMeleeChoice: Int = 0,
    val chaosLordGloryBuffActive: Boolean = false,
    val wrathNextTurnMoveBonusCm: Int = 0,
    val wrathChargeBonusDice: Int = 0,
    val attackedCountThisEnemyTurn: Int = 0,
    val wasChargedByEnemy: Boolean = false,
    val titusXenosBaneActive: Boolean = false,
    val titusBlackshieldAuraActive: Boolean = false,
    val titusBlackshieldMeleeStacks: Int = 0,
    val titusBlackshieldStacksThisTurn: Int = 0,
    val deathwatchXenosBuffActive: Boolean = false,
    val innerCircleMeleeStacks: Int = 0,
    val centurionRerollHit1sActive: Boolean = false,
    val bioStimulusActiveThisTurn: Boolean = false,
    val seededThisTurn: Boolean = false,
    val superchargeEnabled: Boolean = false
) {
    val isDevastatorCenturion: Boolean
        get() = template.archetype == UnitArchetype.DEVASTATOR_CENTURION || template.id == "devastator_centurion"
    val isInvaderAtv: Boolean
        get() = template.archetype == UnitArchetype.INVADER_ATV || template.id == "invader_atvs"
    val isChaosBiker: Boolean
        get() = template.archetype == UnitArchetype.CHAOS_BIKER || template.id == "chaos_bikers"
    val isPlaguebearer: Boolean
        get() = template.archetype == UnitArchetype.PLAGUEBEARER || template.id == "plaguebearers"
    val isPsychophage: Boolean
        get() = template.archetype == UnitArchetype.PSYCHOPHAGE || template.id == "psychophage"
    val canFireAllRanged: Boolean
        get() = isMonsterOrVehicle || isDevastatorCenturion || isInvaderAtv || isChaosBiker
    val isCaptainTitus: Boolean
        get() = template.archetype == UnitArchetype.CAPTAIN_TITUS || template.id == "captain_titus"
    val isTitusBlackshield: Boolean
        get() = template.archetype == UnitArchetype.TITUS_BLACKSHIELD || template.id == "titus_blackshield"
    val isDeathwatchBlackshield: Boolean
        get() = template.archetype == UnitArchetype.DEATHWATCH_BLACKSHIELD || template.id == "deathwatch_blackshield"
    val isInnerCircleCompanion: Boolean
        get() = template.archetype == UnitArchetype.INNER_CIRCLE_COMPANION || template.id == "inner_circle_companion"
    val isMalumCaedo: Boolean
        get() = template.archetype == UnitArchetype.MALUM_CAEDO || template.id == "malum_caedo"
    val isChaosLord: Boolean
        get() = template.archetype == UnitArchetype.CHAOS_LORD || template.id == "chaos_lord"
    val isPossessedChampion: Boolean
        get() = template.archetype == UnitArchetype.POSSESSED_CHAMPION || template.id == "possessed_champion"
    val isHeroLeader: Boolean
        get() = isHero || template.isHero || isCaptainTitus || isTitusBlackshield || isMalumCaedo
    val hasHonourOfUltramar: Boolean
        get() = isCaptainTitus
    val isCharacterLeader: Boolean
        get() = isHeroLeader || isChaosLord || isPossessedChampion || template.leadableIds.isNotEmpty()
    val hasDualMelee: Boolean
        get() = template.hasDualMelee
    val hasExtraMelee: Boolean
        get() = isMalumCaedo || (template.auxRangedProfile?.let { it.range <= 1 && it.damage > 0 } == true)
    val hasMultiProfileExtraMelee: Boolean
        get() = isMalumCaedo
    fun activeExtraMeleeProfile(): WeaponProfile? {
        if (!hasExtraMelee) return null
        if (!isMalumCaedo) return template.auxRangedProfile?.takeIf { it.range <= 1 && it.damage > 0 }
        return when (powerSwordProfile) {
            PowerSwordProfile.STRIKE -> {
                val base = template.auxRangedProfile?.takeIf { it.range <= 1 }
                    ?: WeaponProfile(
                        name = "Power Sword (Strike)",
                        range = 1,
                        attacksPerModel = 3,
                        skill = 2,
                        strength = 7,
                        armorPen = 3,
                        damage = 3,
                        devastatingWounds = true
                    )
                if (base.devastatingWounds) base else base.copy(devastatingWounds = true)
            }
            PowerSwordProfile.SWEEP -> {
                template.warriorMeleeProfile?.takeIf { it.range <= 1 }
                    ?: WeaponProfile(
                        name = "Power Sword (Sweep)",
                        range = 1,
                        attacksPerModel = 5,
                        skill = 2,
                        strength = 6,
                        armorPen = 2,
                        damage = 2,
                        sustainedHits = 1
                    )
            }
        }
    }
    val activeChaosMeleeProfile: WeaponProfile?
        get() = if ((isChaosLord || isInnerCircleCompanion) && chaosLordMeleeChoice == 1) template.auxMeleeProfile else null
    val pos: GridPos get() = GridPos(x, y)
    val worldPos: WorldPos get() = WorldPos(worldX, worldY)
    val isAlive: Boolean get() = totalWounds > 0
    val isCloaked: Boolean get() = stealthTurnsLeft > 0
    val isMarked: Boolean get() = markedByTeam != null
    val effectiveTeam: Int
        get() = when (ownerPlayerId) {
            "p1", "p2", "player" -> 0
            "p3", "p4", "AI", "ai" -> 1
            else -> if (faction == Faction.MARINES) 0 else 1
        }
    fun isEnemyOf(other: BattleUnit): Boolean = effectiveTeam != other.effectiveTeam
    fun isAllyOf(other: BattleUnit): Boolean = effectiveTeam == other.effectiveTeam
    val isMonsterOrVehicle: Boolean
        get() = template.archetype == UnitArchetype.DREADNOUGHT ||
            template.archetype == UnitArchetype.BRUTALIS_DREADNOUGHT ||
            template.archetype == UnitArchetype.CARNIFEX ||
            template.archetype == UnitArchetype.HIVE_TYRANT ||
            template.archetype == UnitArchetype.PSYCHOPHAGE ||
            template.archetype == UnitArchetype.INVADER_ATV
    val hasRangedProfile: Boolean
        get() = template.range > 1 ||
            template.hasPistol ||
            template.hasAuxRanged ||
            template.auxRangedProfile2 != null ||
            template.archetype == UnitArchetype.CARNIFEX ||
            template.archetype == UnitArchetype.HIVE_TYRANT ||
            template.archetype == UnitArchetype.PSYCHOPHAGE
    val hasMeleeProfile: Boolean get() = template.range <= 1 || hasCharged || (canFireAllRanged && template.meleeAttacks > 0)
    val canAdvance: Boolean get() = isAlive && !hasAdvanced && !hasShot && !hasCharged && !hasFought && !seededThisTurn
    val canCharge: Boolean get() = isAlive && !hasAdvanced && !hasCharged && !hasFought
    val canShoot: Boolean
        get() {
            if (!isAlive || hasCharged) return false
            if (hasAdvanced && !template.mainWeaponAssault) {
                val hasAssaultAux = (template.hasAuxRanged && template.auxRangedProfile?.assault == true && !hasFiredAux) ||
                    (template.auxRangedProfile2?.assault == true && !hasFiredAux2)
                if (!hasAssaultAux) return false
            }
            return if (canFireAllRanged) {
                (!hasFiredMain && template.range > 1) ||
                    (!hasFiredPistol && template.hasPistol && pistolCooldownLeft == 0) ||
                    (!hasFiredAux && template.hasAuxRanged) ||
                    (!hasFiredAux2 && template.auxRangedProfile2 != null)
            } else {
                !hasShot && hasRangedProfile
            }
        }
    val canFight: Boolean get() = isAlive && !hasFought && hasMeleeProfile
    val aliveModels: Int
        get() {
            if (totalWounds <= 0) return 0
            val wPer = template.woundsPerModel.coerceAtLeast(1)
            return ((totalWounds + wPer - 1) / wPer).coerceIn(1, template.squadSize)
        }
    val effectiveDamage: Int
        get() {
            var d = activeChaosMeleeProfile?.damage ?: template.damage
            if (buffTurnsLeft > 0) d += 1
            if (chaosLordGloryBuffActive && !template.isRangedMain) d += 1
            return d
        }
    val effectiveHitBonus: Int
        get() {
            var bonus = 0
            if (auraBuffed) bonus += 1
            if (buffTurnsLeft > 0) bonus += 1
            return bonus
        }
    val effectiveBallisticSkill: Int
        get() = (template.ballisticSkill - effectiveHitBonus).coerceIn(2, 6)
    val effectiveWeaponSkill: Int
        get() = ((activeChaosMeleeProfile?.skill ?: template.weaponSkill) - effectiveHitBonus).coerceIn(2, 6)
    val effectiveMeleeWeaponSkill: Int
        get() = ((activeChaosMeleeProfile?.skill ?: template.effectiveMeleeWeaponSkill) - effectiveHitBonus).coerceIn(2, 6)
    val effectiveMainAttacksPerModel: Int
        get() = (activeChaosMeleeProfile?.attacksPerModel ?: template.attacksPerModel) +
            (if (template.archetype == UnitArchetype.BRUTALIS_DREADNOUGHT) brutalisAttackStacks.coerceIn(0, 4) else 0) +
            (if (!template.isRangedMain) titusBlackshieldMeleeStacks.coerceIn(0, 5) else 0) +
            (if (!template.isRangedMain) innerCircleMeleeStacks.coerceIn(0, 2) else 0) +
            (if (chaosLordGloryBuffActive && !template.isRangedMain) 1 else 0)
    val effectiveMainStrength: Int
        get() = (activeChaosMeleeProfile?.strength ?: template.strength) +
            (if (meleeChargeBuffActive && !template.isRangedMain) 1 else 0) +
            (if (brutalisChargeBuffActive && !template.isRangedMain) 2 else 0) +
            (if (chaosLordGloryBuffActive && !template.isRangedMain) 1 else 0) +
            (if (titusXenosBaneActive || titusBlackshieldAuraActive) 1 else 0) +
            (if (template.archetype == UnitArchetype.CHAOS_SPAWN) chaosSpawnBuffStacks.coerceIn(0, 2) else 0)
    val effectiveMainArmorPen: Int
        get() = ((activeChaosMeleeProfile?.armorPen ?: template.armorPen) +
            (if (meleeChargeBuffActive && !template.isRangedMain) 1 else 0) +
            (if (brutalisChargeBuffActive && !template.isRangedMain) 1 else 0) +
            (if (chaosLordGloryBuffActive && !template.isRangedMain) 1 else 0) +
            (if (titusXenosBaneActive || titusBlackshieldAuraActive) 1 else 0) +
            (if (darkPactApBuffActive) 1 else 0) +
            (if (template.archetype == UnitArchetype.CHAOS_SPAWN) chaosSpawnBuffStacks.coerceIn(0, 2) else 0)).coerceAtMost(6)
}

enum class WeaponMode {
    MAIN,
    MELEE,
    EXTRA_MELEE,
    PISTOL,
    AUX_RANGED,
    AUX_RANGED_2,
    SKILL
}

enum class CoverTag(val label: String) {
    OPEN("OPEN"),
    COVER("COVER")
}

enum class DarkPactChoice(val label: String) {
    NONE("NO PACT"),
    LETHAL_HITS("LETHAL HITS"),
    SUSTAINED_HITS_1("SUSTAINED 1")
}

@Immutable
data class TargetPreview(
    val targetUid: String,
    val targetName: String,
    val hitChance: Int,
    val hitRollNeeded: Int,
    val woundRollNeeded: Int,
    val saveRollNeeded: Int,
    val usingInvuln: Boolean,
    val isMelee: Boolean,
    val weaponStrength: Int,
    val weaponAp: Int,
    val targetToughness: Int,
    val expectedTotalDamage: Int,
    val attacksCount: Int,
    val coverTag: CoverTag,
    val weaponMode: WeaponMode,
    val weaponName: String = "",
    val sustainedHits: Int = 0,
    val lethalHits: Boolean = false,
    val rerollWoundOnes: Boolean = false,
    val twinLinked: Boolean = false,
    val meltaBonus: Int = 0,
    val rapidFireBonus: Int = 0,
    val antiFlyTriggered: Boolean = false,
    val antiNonMonsterVehicleTriggered: Boolean = false,
    val heavyApplied: Boolean = false,
    val cleaveBonus: Int = 0,
    val darkPactChoice: DarkPactChoice = DarkPactChoice.NONE,
    val markedBonusApplied: Boolean = false,
    val devastatingWounds: Boolean = false,
    val torrent: Boolean = false,
    val randomAttacksDice: Int = 0,
    val ignoresCover: Boolean = false,
    val antiPsykerTriggered: Boolean = false,
    val feedingFrenzyHitBonus: Boolean = false,
    val feedingFrenzyWoundBonus: Boolean = false,
    val bioStimulusApBonus: Boolean = false,
    val hazardous: Boolean = false,
    val superchargeApplied: Boolean = false,
    val inRange: Boolean,
    val hasLos: Boolean
)

@Immutable
data class ChargePreview(
    val targetUid: String,
    val targetName: String,
    val distanceTiles: Float,
    val distanceCm: Float,
    val requiredRoll: Int,
    val destinationX: Float,
    val destinationY: Float,
    val path: List<WorldPos>
)

@Immutable
data class ProjectileVfx(
    val id: Long,
    val fromX: Float,
    val fromY: Float,
    val toX: Float,
    val toY: Float,
    val colorArgb: Long,
    val isBeam: Boolean = false,
    val isMelee: Boolean = false,
    val isTeleportBeacon: Boolean = false,
    val isWarpLightning: Boolean = false,
    val isBolterAmmo: Boolean = false,
    val isPlasmaAmmo: Boolean = false,
    val isMissileAmmo: Boolean = false,
    val startTimeMs: Long
)

@Immutable
data class FloatingTextVfx(
    val id: Long,
    val gridX: Float,
    val gridY: Float,
    val text: String,
    val colorArgb: Long,
    val startTimeMs: Long
)

@Immutable
data class TurnSplashData(
    val round: Int,
    val activeFaction: Faction,
    val isPlayerTurn: Boolean,
    val marineModelsAlive: Int,
    val xenosModelsAlive: Int,
    val playerKills: Int,
    val playerLosses: Int,
    val commanderLabel: String = "",
    val playerFaction: Faction = Faction.MARINES,
    val enemyFaction: Faction = Faction.XENOS,
    val playerModelsAlive: Int = marineModelsAlive,
    val enemyModelsAlive: Int = xenosModelsAlive
)

@Immutable
data class BattleSummary(
    val winner: Faction,
    val playerWon: Boolean,
    val rounds: Int,
    val playerKills: Int,
    val enemyKills: Int,
    val totalDamageDealt: Int,
    val winnerLabel: String = ""
)

enum class AppScreen {
    MAIN_MENU,
    LOAD_GAME,
    SKIRMISH_SETUP,
    SKIRMISH_BATTLE,
    COOP_LOBBY,
    COOP_BATTLE,
    SETTINGS
}

enum class CoopSlotMode(val label: String) {
    HOST("HOST"),
    LAN_CLIENT("ONLINE"),
    AI_BOT("AI BOT"),
    OFF("CLOSED")
}

enum class CoopNetworkRole {
    LOCAL_OR_HOST,
    CLIENT
}

@Immutable
data class DiscoveredCoopRoom(
    val roomCode: String,
    val hostName: String,
    val hostIp: String,
    val port: Int,
    val activePlayers: Int,
    val lastSeenMs: Long
)

@Immutable
data class CoopRosterUnit(
    val entryId: String,
    val ownerPlayerId: String,
    val templateId: String,
    val weaponOption: String = "",
    val squadSizeOverride: Int? = null
)

@Immutable
data class CoopPlayer(
    val id: String,
    val name: String,
    val faction: Faction,
    val slotMode: CoopSlotMode,
    val ready: Boolean = true,
    val connectedClient: Boolean = false
) {
    val isHost: Boolean get() = slotMode == CoopSlotMode.HOST
    val isAi: Boolean get() = slotMode == CoopSlotMode.AI_BOT
    val isActive: Boolean get() = slotMode != CoopSlotMode.OFF
}

@Immutable
data class CoopState(
    val inRoom: Boolean = false,
    val roomCode: String = "482915",
    val hostIp: String = "127.0.0.1",
    val port: Int = 40999,
    val networkRole: CoopNetworkRole = CoopNetworkRole.LOCAL_OR_HOST,
    val serverRunning: Boolean = false,
    val clientConnected: Boolean = false,
    val hostCommanderName: String = "Commander 1",
    val joinCommanderName: String = "Commander 2",
    val joinRoomCodeInput: String = "",
    val joinIpInput: String = "",
    val localPlayerId: String = "p1",
    val selectedConfigPlayerId: String = "p1",
    val pointLimit: Int = 1000,
    val networkStatus: String = "Ready to create or join a room",
    val lobbyError: String? = null,
    val discoveredRooms: List<DiscoveredCoopRoom> = emptyList(),
    val players: List<CoopPlayer> = listOf(
        CoopPlayer("p1", "Commander 1", Faction.MARINES, CoopSlotMode.HOST, true, true),
        CoopPlayer("p2", "Commander 2", Faction.MARINES, CoopSlotMode.LAN_CLIENT, true, false),
        CoopPlayer("p3", "AI Vanguard", Faction.XENOS, CoopSlotMode.AI_BOT, true, false),
        CoopPlayer("p4", "Commander 4", Faction.XENOS, CoopSlotMode.LAN_CLIENT, true, false)
    ),
    val assignedUnits: List<CoopRosterUnit> = listOf(
        CoopRosterUnit("c1", "p1", "intercessors"),
        CoopRosterUnit("c2", "p1", "assault_intercessors"),
        CoopRosterUnit("c3", "p2", "terminators"),
        CoopRosterUnit("c4", "p2", "hellblasters"),
        CoopRosterUnit("c5", "p3", "warriors"),
        CoopRosterUnit("c6", "p3", "von_ryans_leaper"),
        CoopRosterUnit("c7", "p4", "carnifex"),
        CoopRosterUnit("c8", "p4", "termagants")
    ),
    val spawnAiEnemyIfSameFaction: Boolean = true,
    val remoteTemplates: Map<String, UnitTemplate>? = null
)

@Immutable
data class SettingsState(
    val soundVolume: Float = 0.8f,
    val sfxEnabled: Boolean = true,
    val bgmVolume: Float = 0.8f,
    val bgmEnabled: Boolean = true,
    val graphicsLevel: Int = 3, // 1 = Low, 2 = Medium, 3 = High, 4 = Ultra
    val screenBrightness: Float = 1.0f,
    val stepByStepDiceRoll: Boolean = true
)

@Immutable
data class DiceRerollDetail(
    val dieIndex: Int,
    val originalValue: Int,
    val newValue: Int,
    val passed: Boolean
)

@Immutable
data class DiceStepDetail(
    val phaseName: String,
    val stepLabel: String,
    val targetNeeded: Int,
    val rolled: Int,
    val passed: Int,
    val failed: Int,
    val diceValues: List<Int> = emptyList(),
    val note: String = "",
    val rerolls: List<DiceRerollDetail> = emptyList()
)

@Immutable
data class OverheadDiceStep(
    val id: Long,
    val worldX: Float,
    val worldY: Float,
    val unitName: String,
    val attackerName: String,
    val defenderName: String,
    val weaponName: String,
    val weaponStatsSummary: String,
    val tagsAndRerollsSummary: String,
    val isDefenderRoll: Boolean,
    val step: DiceStepDetail,
    val stepIndex: Int,
    val totalSteps: Int,
    val isCounterAttack: Boolean = false,
    val durationMs: Long = 3000L
)

@Immutable
data class CombatLogEntry(
    val id: Long = 0L,
    val round: Int = 1,
    val faction: Faction = Faction.MARINES,
    val title: String,
    val subtitle: String,
    val steps: List<DiceStepDetail>,
    val resultSummary: String,
    val isCounterOrFightFirst: Boolean = false,
    val isSuccess: Boolean = true
)
