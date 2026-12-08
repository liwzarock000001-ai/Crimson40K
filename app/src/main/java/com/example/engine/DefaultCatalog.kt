package com.example.engine

import com.example.model.ChaosBikerWeaponChoice
import com.example.model.ChaosLordWeaponChoice
import com.example.model.Faction
import com.example.model.LegionaryWeaponChoice
import com.example.model.RosterSlot
import com.example.model.TerminatorWeaponChoice
import com.example.model.UnitArchetype
import com.example.model.UnitTemplate
import com.example.model.WarriorWeaponChoice
import com.example.model.WeaponProfile
import org.json.JSONArray
import org.json.JSONObject

object DefaultCatalog {

    const val CATALOG_EDITION = 35

    val defaultTemplates: List<UnitTemplate> = listOf(
        // --- ULTRAMARINES (Warhammer 40,000 11th Edition) ---
        UnitTemplate(
            id = "invader_atvs",
            name = "Invader ATVs",
            faction = Faction.MARINES,
            archetype = UnitArchetype.INVADER_ATV,
            role = "Mounted • Fast Attack",
            points = 65,
            squadSize = 1,
            woundsPerModel = 8,
            toughness = 6,
            save = 3,
            invulnSave = null,
            armorPen = 1,
            moveCm = 30, // M10 (10")
            strength = 5,
            damage = 1,
            attacksPerModel = 8,
            range = 8, // 24"
            ballisticSkill = 3,
            weaponSkill = 3,
            leadership = 6,
            objectiveControl = 2,
            baseDiameterMm = 80,
            skillName = "Fire Support & Advance",
            skillDesc = "Active Skill (CD 1): Invader ATVs unleash rapid suppressive fire and reposition at high speed.",
            skillCooldown = 1,
            passiveName = "Invader Protocol (Auto + Charge AP/D)",
            passiveDesc = "MAX 3 per army • 80mm Tabletop Base • M10\" T6 Sv3+ 8W Ld6 OC2 • 1 Model Mounted Vehicle (65 pt) • Passive 1: +1 to wound rolls when attacking targets not in melee. Passive 2: Successful charge grants +2 AP and +1 Damage to melee attacks until end of turn. Fires ALL weapons (Onslaught Gatling Cannon, Twin Bolt Rifle & Auxiliary Heavy Bolter).",
            mainWeaponName = "Onslaught Gatling Cannon",
            mainSustainedHits = 1,
            mainDevastatingWounds = true,
            auxRangedProfile = WeaponProfile(
                name = "Twin Bolt Rifle",
                range = 8, // 24"
                attacksPerModel = 4,
                skill = 3,
                strength = 5,
                armorPen = 1,
                damage = 1,
                assault = true,
                rapidFire = 2,
                twinLinked = true
            ),
            auxRangedProfile2 = WeaponProfile(
                name = "Auxiliary Heavy Bolter",
                range = 4, // 12"
                attacksPerModel = 1,
                skill = 3,
                strength = 5,
                armorPen = 1,
                damage = 1
            ),
            meleeWeaponName = "Armoured Impact",
            meleeAttacks = 4,
            meleeWeaponSkill = 3,
            meleeStrength = 5,
            meleeArmorPen = 0,
            meleeDamage = 1
        ),
        UnitTemplate(
            id = "intercessors",
            name = "Intercessor Squad",
            faction = Faction.MARINES,
            archetype = UnitArchetype.INTERCESSOR,
            role = "Battleline Infantry",
            points = 85,
            squadSize = 5,
            woundsPerModel = 2,
            toughness = 5,
            save = 3,
            invulnSave = null,
            armorPen = 1,
            moveCm = 15, // 6"
            strength = 5,
            damage = 1,
            attacksPerModel = 2,
            range = 5, // 24"
            ballisticSkill = 3,
            weaponSkill = 3,
            leadership = 6,
            objectiveControl = 2,
            skillName = "Bolt Volley",
            skillDesc = "Rapid Fire 1 saturation (+1 attack per model, +1 to Hit roll).",
            skillCooldown = 2,
            passiveName = "Bolter Discipline",
            passiveDesc = "Bolt Rifle (S5 AP-1 D1 Assault) • +1 to Hit (BS) when stationary.",
            mainWeaponName = "Bolt Rifle",
            mainWeaponAssault = true,
            meleeWeaponName = "Knives and Fists",
            meleeAttacks = 3,
            meleeWeaponSkill = 3,
            meleeStrength = 5,
            meleeArmorPen = 0,
            meleeDamage = 1,
            pistolWeaponName = "Bolt Pistol",
            pistolAttacks = 1,
            pistolDamage = 1,
            pistolStrength = 4,
            pistolArmorPen = 0,
            pistolRange = 3, // 12"
            pistolCooldown = 1
        ),
        UnitTemplate(
            id = "incursors",
            name = "Incursor Squad",
            faction = Faction.MARINES,
            archetype = UnitArchetype.INCURSOR,
            role = "Phobos Recon",
            points = 90,
            squadSize = 5,
            woundsPerModel = 2,
            toughness = 5,
            save = 3,
            invulnSave = null,
            armorPen = 1,
            moveCm = 20, // 8"
            strength = 5,
            damage = 1,
            attacksPerModel = 2,
            range = 5, // 24"
            ballisticSkill = 3,
            weaponSkill = 3,
            leadership = 6,
            objectiveControl = 1,
            skillName = "Multi-Spectrum Array",
            skillDesc = "Fires Occulus Bolt Carbine (Ignores Cover) & Marks target enemy (+1 to Hit for allied ranged attacks). Cooldown: 1 Turn.",
            skillCooldown = 1,
            passiveName = "Occulus Targeter",
            passiveDesc = "M 8\" (20 cm), Ignores Cover S5 AP-1 Assault Carbine & Sustained Hits 1 S5 AP-1 Paired Combat Blades.",
            mainWeaponName = "Occulus Bolt Carbine",
            mainWeaponAssault = true,
            mainSustainedHits = 0,
            meleeWeaponName = "Paired Combat Blades",
            meleeAttacks = 3,
            meleeWeaponSkill = 3,
            meleeStrength = 5,
            meleeArmorPen = 1,
            meleeDamage = 1,
            meleeSustainedHits = 1,
            pistolWeaponName = "Bolt Pistol",
            pistolAttacks = 1,
            pistolDamage = 1,
            pistolStrength = 5,
            pistolArmorPen = 1,
            pistolRange = 3, // 12"
            pistolCooldown = 1
        ),
        UnitTemplate(
            id = "hellblasters",
            name = "Hellblaster Squad",
            faction = Faction.MARINES,
            archetype = UnitArchetype.HELLBLASTER,
            role = "Heavy Plasma",
            points = 115,
            squadSize = 5,
            woundsPerModel = 2,
            toughness = 5,
            save = 3,
            invulnSave = null,
            armorPen = 2,
            moveCm = 15, // 6"
            strength = 7,
            damage = 2,
            attacksPerModel = 2,
            range = 5, // 24"
            ballisticSkill = 3,
            weaponSkill = 3,
            leadership = 6,
            objectiveControl = 1,
            skillName = "Plasma Overcharge",
            skillDesc = "Supercharged plasma (S8 AP-3 D2 [HAZARDOUS]). Toggle Supercharge button for Main & Pistol!",
            skillCooldown = 2,
            passiveName = "Plasma Specialists",
            passiveDesc = "T5, Assault Plasma Incinerators (S7 AP-2 D2 • SC: S8 AP-3 D2 Haz) & Ceramite Fists (S5 WS3+).",
            mainWeaponName = "Plasma Incinerator",
            mainWeaponAssault = true,
            mainHasSupercharge = true,
            mainSuperchargeStrength = 8,
            mainSuperchargeArmorPen = 3,
            mainSuperchargeDamage = 2,
            mainSuperchargeHazardous = true,
            meleeWeaponName = "Ceramite Fists",
            meleeAttacks = 3,
            meleeWeaponSkill = 3,
            meleeStrength = 5,
            meleeArmorPen = 0,
            meleeDamage = 1,
            pistolWeaponName = "Plasma Pistol",
            pistolAttacks = 1,
            pistolDamage = 1,
            pistolStrength = 7,
            pistolArmorPen = 2,
            pistolRange = 3, // 12"
            pistolCooldown = 1,
            pistolHasSupercharge = true,
            pistolSuperchargeStrength = 8,
            pistolSuperchargeArmorPen = 3,
            pistolSuperchargeDamage = 2,
            pistolSuperchargeHazardous = true
        ),
        UnitTemplate(
            id = "assault_intercessors",
            name = "Assault Intercessors",
            faction = Faction.MARINES,
            archetype = UnitArchetype.ASSAULT_MARINE,
            role = "Battleline Melee",
            points = 85,
            squadSize = 5,
            woundsPerModel = 2,
            toughness = 5,
            save = 3,
            invulnSave = null,
            armorPen = 1,
            moveCm = 15, // 6"
            strength = 5,
            damage = 1,
            attacksPerModel = 4,
            range = 1,
            ballisticSkill = 3,
            weaponSkill = 3,
            leadership = 6,
            objectiveControl = 2,
            skillName = "Targeted Intercession",
            skillDesc = "Requires completing a Charge into melee this turn. Grants +1 Strength and +1 AP (S6 AP-2) to melee weapons until end of turn.",
            skillCooldown = 1,
            passiveName = "Close Support",
            passiveDesc = "Fires Heavy Bolt Pistol (18\") then charges with 4x S5 AP-1 Astartes Chainsword strikes.",
            mainWeaponName = "Astartes Chainsword",
            mainWeaponAssault = false,
            pistolWeaponName = "Heavy Bolt Pistol",
            pistolAttacks = 1,
            pistolDamage = 1,
            pistolStrength = 4,
            pistolArmorPen = 1,
            pistolRange = 4, // 18"
            pistolCooldown = 1
        ),
        UnitTemplate(
            id = "bladeguard_veterans",
            name = "Bladeguard Veterans",
            faction = Faction.MARINES,
            archetype = UnitArchetype.BLADEGUARD,
            role = "Veteran Shieldwall",
            points = 90,
            squadSize = 3,
            woundsPerModel = 3,
            toughness = 5,
            save = 3,
            invulnSave = 4,
            armorPen = 2,
            moveCm = 15, // 6"
            strength = 5,
            damage = 2,
            attacksPerModel = 4,
            range = 1,
            ballisticSkill = 3,
            weaponSkill = 3,
            leadership = 6,
            objectiveControl = 1,
            baseDiameterMm = 40,
            skillName = "Swords & Shields (Auto)",
            skillDesc = "Auto Passive (Always active, with or without Leader): Always re-rolls Hit rolls of 1 and Saving Throw rolls of 1 (with or without attached Leader), plus Relic Storm Shield 4++ Invulnerable Save.",
            skillCooldown = 0,
            passiveName = "Storm Shield • 4++ • Auto Reroll 1s",
            passiveDesc = "Auto Passive: Always re-rolls Hit rolls of 1 and Saving Throw rolls of 1 (with or without attached Leader), plus Relic Storm Shield 4++ Invulnerable Save. 3W, T5, 4A WS3+ S5 AP-2 D2 Master-crafted Power Weapons & Heavy Bolt Pistol.",
            mainWeaponName = "Master-crafted Power Weapon",
            mainWeaponAssault = false,
            pistolWeaponName = "Heavy Bolt Pistol",
            pistolAttacks = 1,
            pistolDamage = 1,
            pistolStrength = 4,
            pistolArmorPen = 1,
            pistolRange = 4, // 18"
            pistolCooldown = 1
        ),
        UnitTemplate(
            id = "captain_titus",
            name = "Captain Titus",
            faction = Faction.MARINES,
            archetype = UnitArchetype.CAPTAIN_TITUS,
            role = "HERO • Chapter Champion",
            points = 105,
            squadSize = 1,
            woundsPerModel = 5,
            toughness = 5,
            save = 2,
            invulnSave = 4,
            armorPen = 1,
            moveCm = 15,
            strength = 5,
            damage = 2,
            attacksPerModel = 2,
            range = 5, // 24"
            ballisticSkill = 2,
            weaponSkill = 2,
            leadership = 5,
            objectiveControl = 2,
            baseDiameterMm = 40,
            isHero = true,
            feelNoPainTarget = 5,
            skillName = "Honour of Ultramar (Auto)",
            skillDesc = "Auto Passive — Timing: Fight phase, this model dies. Condition: Its unit was not yet selected to fight in the phase. Result: Roll 1D6; on 2+, model stays on the battlefield and leaves as soon as its unit finishes fighting (or when the phase closes).",
            skillCooldown = 0,
            passiveName = "Press the Attack • Feel No Pain 5+",
            passiveDesc = "Press the Attack: Melee attacks carry [Sustained Hits 1: non-Monster/Vehicle] (or [Sustained Hits 1] vs any target on Charge/Assault Doctrine). Feel No Pain 5+: Roll 1D6 per allocated wound; 5+ ignores wound. Leader (Max 1 Hero): Joins Intercessors, Assault Intercessors, Hellblasters, or Bladeguard Veterans.",
            mainWeaponName = "Master-crafted Bolter",
            mainWeaponAssault = true,
            mainWeaponHeavy = true,
            mainRapidFire = 1,
            mainSustainedHits = 0,
            meleeWeaponName = "Master-crafted Chainsword",
            meleeAttacks = 8,
            meleeWeaponSkill = 2,
            meleeStrength = 5,
            meleeArmorPen = 1,
            meleeDamage = 2,
            meleeSustainedHits = 0,
            meleeAntiNonMonsterVehicle = 2,
            pistolWeaponName = "Bolt Pistol",
            pistolAttacks = 1,
            pistolDamage = 1,
            pistolStrength = 5,
            pistolArmorPen = 1,
            pistolRange = 3,
            pistolCooldown = 1,
            leadableIds = listOf("intercessors", "assault_intercessors", "hellblasters", "bladeguard_veterans")
        ),
        UnitTemplate(
            id = "titus_blackshield",
            name = "Titus with Blackshield",
            faction = Faction.MARINES,
            archetype = UnitArchetype.TITUS_BLACKSHIELD,
            role = "HERO • Deathwatch Blackshield",
            points = 130,
            squadSize = 1,
            woundsPerModel = 5,
            toughness = 5,
            save = 3,
            invulnSave = 5,
            armorPen = 1,
            moveCm = 15, // 6"
            strength = 5,
            damage = 2,
            attacksPerModel = 7,
            range = 1, // Melee
            ballisticSkill = 2,
            weaponSkill = 2,
            leadership = 5,
            objectiveControl = 1,
            baseDiameterMm = 40,
            isHero = true,
            feelNoPainTarget = 5,
            skillName = "Xenos Slayer (Auto)",
            skillDesc = "Auto Passive (No Cooldown): Each Xenos model slain permanently grants +1 Attack (A) to all melee weapons (Max 5 stacks total, max +2 stacks gained per turn).",
            skillCooldown = 0,
            passiveName = "Blackshield Vigil • 12cm Aura • FNP 5+ (4+ vs Xenos)",
            passiveDesc = "Main Passive: Fighting against Xenos permanently grants +1 S & AP-1 and projects a 12cm friendly aura (+1 S & AP-1). Secondary Passive: Feel No Pain 5+ (4+ against attacks from Xenos). Leader (Max 1 Hero): Joins Intercessors, Assault Intercessors, Hellblasters, Bladeguard Veterans, or Deathwatch Blackshield.",
            mainWeaponName = "Chainsword",
            mainWeaponAssault = false,
            mainCleave = 2,
            mainSustainedHits = 1,
            meleeWeaponName = "Chainsword",
            meleeAttacks = 7,
            meleeWeaponSkill = 2,
            meleeStrength = 5,
            meleeArmorPen = 1,
            meleeDamage = 2,
            meleeSustainedHits = 1,
            pistolWeaponName = "Bolt Pistol",
            pistolAttacks = 1,
            pistolDamage = 1,
            pistolStrength = 4,
            pistolArmorPen = 0,
            pistolRange = 3,
            pistolCooldown = 1,
            pistolIsPistol = true,
            leadableIds = listOf("intercessors", "assault_intercessors", "hellblasters", "bladeguard_veterans", "deathwatch_blackshield")
        ),
        UnitTemplate(
            id = "malum_caedo",
            name = "Malum Caedo",
            faction = Faction.MARINES,
            archetype = UnitArchetype.MALUM_CAEDO,
            role = "HERO • Ultramarine Veteran",
            points = 150,
            squadSize = 1,
            woundsPerModel = 6,
            toughness = 5,
            save = 2,
            invulnSave = null,
            armorPen = 1,
            moveCm = 15,
            strength = 5,
            damage = 2,
            attacksPerModel = 8,
            range = 1,
            ballisticSkill = 2,
            weaponSkill = 2,
            leadership = 6,
            objectiveControl = 1,
            baseDiameterMm = 40,
            isHero = true,
            feelNoPainTarget = 4,
            skillName = "Power Sword [Extra Attacks]",
            skillDesc = "Extra Attacks Rule: Use Power Sword (Strike: A3 WS2+ S7 AP-3 D3 Devastating Wounds, or Sweep: A5 WS2+ S6 AP-2 D2 Sustained Hits 1) BEFORE attacking with Master-crafted Chainsword. If Chainsword fights first, Extra Attacks cannot be used this turn.",
            skillCooldown = 0,
            passiveName = "Master-crafted Chainsword & Dual Power Sword",
            passiveDesc = "Dual Power Swords & Chainsword: Master-crafted Chainsword (A8 WS2+ S5 AP-1 D2, Sustained Hits 1, Anti-Non-Monster/Vehicle 2+, Cleave 2) + Power Sword [Extra Attacks] (Strike A3 S7 AP-3 D3 Dev Wounds OR Sweep A5 S6 AP-2 D2 Sustained 1). Leader of Assault Intercessors and Bladeguard Veterans.",
            mainWeaponName = "Master-crafted Chainsword",
            mainSustainedHits = 1,
            mainCleave = 2,
            meleeWeaponName = "Master-crafted Chainsword",
            meleeAttacks = 8,
            meleeWeaponSkill = 2,
            meleeStrength = 5,
            meleeArmorPen = 1,
            meleeDamage = 2,
            meleeSustainedHits = 1,
            meleeAntiNonMonsterVehicle = 2,
            auxRangedProfile = WeaponProfile(
                name = "Power Sword (Strike)",
                range = 1,
                attacksPerModel = 3,
                skill = 2,
                strength = 7,
                armorPen = 3,
                damage = 3,
                devastatingWounds = true
            ),
            warriorMeleeProfile = WeaponProfile(
                name = "Power Sword (Sweep)",
                range = 1,
                attacksPerModel = 5,
                skill = 2,
                strength = 6,
                armorPen = 2,
                damage = 2,
                sustainedHits = 1
            ),
            leadableIds = listOf("assault_intercessors", "bladeguard_veterans")
        ),
        UnitTemplate(
            id = "terminators",
            name = "Assault Terminator",
            faction = Faction.MARINES,
            archetype = UnitArchetype.TERMINATOR,
            role = "Elite Heavy",
            points = 180,
            squadSize = 5,
            woundsPerModel = 4,
            toughness = 6,
            save = 2,
            invulnSave = 4,
            armorPen = 2,
            moveCm = 12, // 5"
            strength = 8,
            damage = 3,
            attacksPerModel = 3,
            range = 1,
            ballisticSkill = 3,
            weaponSkill = 3,
            leadership = 6,
            objectiveControl = 1,
            baseDiameterMm = 40,
            skillName = "Teleport Strike",
            skillDesc = "Teleports anywhere on the battlefield (> 8 cm from enemies) via Teleport Beacon & Warp Strike.",
            skillCooldown = 4,
            passiveName = "Terminatus Assault",
            passiveDesc = "Rest: Charged this turn. Result: Thunder Hammer gains [SUSTAINED HITS 1 vs MONSTER/VEHICLE]; Lightning Claws gain [SUSTAINED HITS 1 vs NON-MONSTER/VEHICLE].",
            terminatorWeapon = TerminatorWeaponChoice.THUNDER_HAMMER_SHIELD,
            mainWeaponName = "Thunder Hammer & Storm Shield",
            mainWeaponAssault = false,
            pistolDamage = 0,
            terminatorHammerProfile = com.example.model.WeaponProfile(
                name = "Thunder Hammer & Storm Shield",
                range = 1,
                attacksPerModel = 3,
                skill = 3,
                strength = 8,
                armorPen = 2,
                damage = 3,
                sustainedHits = 0
            ),
            terminatorClawsProfile = com.example.model.WeaponProfile(
                name = "Twin Lightning Claws",
                range = 1,
                attacksPerModel = 6,
                skill = 3,
                strength = 5,
                armorPen = 2,
                damage = 1,
                sustainedHits = 0,
                twinLinked = true
            )
        ),
        UnitTemplate(
            id = "devastator_centurion",
            name = "Devastator Centurion",
            faction = Faction.MARINES,
            archetype = UnitArchetype.DEVASTATOR_CENTURION,
            role = "Infantry • Heavy Weapons",
            points = 175,
            squadSize = 3,
            woundsPerModel = 4,
            toughness = 7,
            save = 2,
            invulnSave = null,
            armorPen = 1,
            moveCm = 10, // 4"
            strength = 5,
            damage = 2,
            attacksPerModel = 3,
            range = 6, // 36" Heavy Bolter
            ballisticSkill = 3,
            weaponSkill = 3,
            leadership = 6,
            objectiveControl = 2,
            baseDiameterMm = 50,
            skillName = "Targeting Protocols",
            skillDesc = "Active Skill (CD 1): Re-roll Hit rolls of 1 for ALL ranged weapons (Heavy Bolter & Centurion Bolters) this turn.",
            skillCooldown = 1,
            passiveName = "Centurion Armour Protocol (Ld 6+)",
            passiveDesc = "MAX 3 per army • 50mm Base • M4\" T7 Sv2+ W4 Ld6+ OC2 • Passive: Whenever an enemy declares an attack targeting this unit, roll 2D6 vs Ld 6+; on pass, reduce incoming Damage by 1 (min 1) AND gain a 5++ Invulnerable Save. Fires BOTH Heavy Bolter & Centurion Bolters.",
            mainWeaponName = "Heavy Bolter",
            mainWeaponAssault = false,
            mainRapidFire = 2,
            mainSustainedHits = 1,
            mainTwinLinked = true,
            pistolDamage = 0,
            auxRangedProfile = WeaponProfile(
                name = "Centurion Bolters",
                range = 5, // 24"
                attacksPerModel = 4,
                skill = 3,
                strength = 5,
                armorPen = 1,
                damage = 1,
                rapidFire = 4,
                sustainedHits = 2,
                twinLinked = true
            ),
            meleeWeaponName = "Centurion Fists",
            meleeAttacks = 3,
            meleeWeaponSkill = 3,
            meleeStrength = 5,
            meleeArmorPen = 1,
            meleeDamage = 2
        ),
        UnitTemplate(
            id = "dreadnought",
            name = "Redemptor Dreadnought",
            faction = Faction.MARINES,
            archetype = UnitArchetype.DREADNOUGHT,
            role = "Armored Walker",
            points = 180,
            squadSize = 1,
            woundsPerModel = 12,
            toughness = 10,
            save = 2,
            invulnSave = null,
            armorPen = 1,
            moveCm = 20, // 8"
            strength = 6,
            damage = 1,
            attacksPerModel = 12, // Heavy Onslaught Gatling Cannon
            range = 8, // 24"
            ballisticSkill = 3,
            weaponSkill = 3,
            leadership = 6,
            objectiveControl = 4,
            baseDiameterMm = 90,
            skillName = "Duty Eternal (Auto)",
            skillDesc = "Auto Passive: Incoming attacks with Strength (S) higher than the Toughness (T) of this unit suffer -1 to their Wound rolls.",
            skillCooldown = 1,
            passiveName = "Duty Eternal",
            passiveDesc = "90mm Base • 12W, T10, 2+ Save • Heavy Onslaught Gatling Cannon (A12, S6, AP-1, D1, Devastating Wounds, Sustained Hits 2), Icarus Rocket Pod, Onslaught Gatling Cannon (Devastating Wounds), Fragstorm Grenade Launchers, Redemptor Fist (S12, AP-3, D5). Duty Eternal: Incoming S > T attacks get -1 to Wound.",
            mainWeaponName = "Heavy Onslaught Gatling Cannon",
            mainWeaponAssault = false,
            mainSustainedHits = 2,
            mainDevastatingWounds = true,
            pistolWeaponName = "Onslaught Gatling Cannon",
            pistolAttacks = 8,
            pistolDamage = 1,
            pistolStrength = 5,
            pistolArmorPen = 1,
            pistolRange = 4,
            pistolSustainedHits = 0,
            pistolIsPistol = false,
            pistolDevastatingWounds = true,
            auxRangedProfile = WeaponProfile(
                name = "Icarus Rocket Pod",
                range = 8,
                attacksPerModel = 3,
                skill = 3,
                strength = 7,
                armorPen = 1,
                damage = 2,
                antiFly = 4
            ),
            auxRangedProfile2 = WeaponProfile(
                name = "Fragstorm Grenade Launchers",
                range = 3,
                attacksPerModel = 4,
                skill = 3,
                strength = 4,
                armorPen = 0,
                damage = 1
            ),
            meleeWeaponName = "Redemptor Fist",
            meleeAttacks = 5,
            meleeWeaponSkill = 3,
            meleeStrength = 12,
            meleeArmorPen = 3,
            meleeDamage = 5
        ),
        UnitTemplate(
            id = "brutalis_dreadnought",
            name = "Brutalis Dreadnought",
            faction = Faction.MARINES,
            archetype = UnitArchetype.BRUTALIS_DREADNOUGHT,
            role = "Brutalis Melee Walker",
            points = 160,
            squadSize = 1,
            woundsPerModel = 12,
            toughness = 10,
            save = 2,
            invulnSave = null,
            armorPen = 2,
            moveCm = 20, // 8"
            strength = 10,
            damage = 2,
            attacksPerModel = 8,
            range = 1, // Melee 2cm
            ballisticSkill = 3,
            weaponSkill = 3,
            leadership = 6,
            objectiveControl = 4,
            baseDiameterMm = 90,
            skillName = "Brutalis Charge (Auto)",
            skillDesc = "Auto Passive (No manual use): After completing a Charge, Brutalis Talons gain +2S (S12) & +1AP (AP-3) for melee this turn. If it destroys ≥1 enemy model on the turn it Charged, permanently gain +1 Melee Attack (max 4 stacks, 1 stack/turn).",
            skillCooldown = 1,
            passiveName = "Brutalis Charge (Auto)",
            passiveDesc = "90mm Base • Talons: Cleave 2, Sustained Hits 1: non-Monster/Vehicle, Twin-linked • After Charge: +2S +1AP Melee. Kill ≥1 model on Charge turn: +1A permanent (Max 4, 1/turn).",
            mainWeaponName = "Brutalis Talons",
            mainWeaponAssault = false,
            mainTwinLinked = true,
            mainCleave = 2,
            mainSustainedNonMonsterVehicle = 1,
            pistolWeaponName = "Twin multi-melta",
            pistolAttacks = 2,
            pistolDamage = 4, // D6 avg; +3 Melta at half range
            pistolStrength = 9,
            pistolArmorPen = 4,
            pistolRange = 4, // 18"
            pistolCooldown = 1,
            pistolIsPistol = false,
            pistolMelta = 3,
            pistolTwinLinked = true,
            auxRangedProfile = com.example.model.WeaponProfile(
                name = "Twin Icarus ironhail heavy stubber",
                range = 6, // 36"
                attacksPerModel = 3,
                skill = 3,
                strength = 4,
                armorPen = 0,
                damage = 1,
                twinLinked = true,
                rapidFire = 3,
                antiFly = 3
            )
        ),

        // --- ALLIANCE IMPERIUM (Ultramarines Allied Reinforcement) ---
        UnitTemplate(
            id = "death_company_assault_intercessor",
            name = "Death Company Assault Intercessor",
            faction = Faction.MARINES,
            archetype = UnitArchetype.DEATH_COMPANY_ASSAULT_INTERCESSOR,
            role = "Alliance Imperium • Death Company Infantry",
            points = 125,
            squadSize = 5,
            woundsPerModel = 2,
            toughness = 5,
            save = 3,
            invulnSave = null,
            armorPen = 1,
            moveCm = 15, // 6"
            strength = 5,
            damage = 1,
            attacksPerModel = 4,
            range = 1, // Melee
            ballisticSkill = 3,
            weaponSkill = 3,
            leadership = 6,
            objectiveControl = 1,
            baseDiameterMm = 32,
            feelNoPainTarget = 6,
            skillName = "An Honourable Death in Combat (Auto)",
            skillDesc = "Always-active ability: Each attack gains [SUSTAINED HITS 1] while under Starting Strength, or [SUSTAINED HITS 2] instead (not both) while Below Half-strength.",
            skillCooldown = 0,
            passiveName = "An Honourable Death • Feel No Pain 6+",
            passiveDesc = "32mm Base • Chainsword (4A WS3+ S5 AP-1 D1) & Close-quarters Bolt Pistol (12\" 1A BS3+ S5 AP-1 D1) • An Honourable Death in Combat: [SUSTAINED HITS 1] under Starting Strength, [SUSTAINED HITS 2] Below Half-strength • Auto Passive: Feel No Pain 6+.",
            mainWeaponName = "Chainsword",
            mainWeaponAssault = false,
            pistolWeaponName = "Bolt Pistol",
            pistolAttacks = 1,
            pistolDamage = 1,
            pistolStrength = 5,
            pistolArmorPen = 1,
            pistolRange = 3, // 12"
            pistolCooldown = 1,
            pistolIsPistol = true
        ),
        UnitTemplate(
            id = "deathwatch_blackshield",
            name = "Deathwatch Blackshield",
            faction = Faction.MARINES,
            archetype = UnitArchetype.DEATHWATCH_BLACKSHIELD,
            role = "Alliance Imperium • Deathwatch Blackshield",
            points = 110,
            squadSize = 5,
            woundsPerModel = 2,
            toughness = 5,
            save = 3,
            invulnSave = 6,
            armorPen = 2,
            moveCm = 15, // 6"
            strength = 5,
            damage = 1,
            attacksPerModel = 4,
            range = 1, // Melee
            ballisticSkill = 3,
            weaponSkill = 3,
            leadership = 6,
            objectiveControl = 1,
            baseDiameterMm = 32,
            skillName = "Xenos Purge (Auto)",
            skillDesc = "Auto Passive (No Cooldown): When attacking Xenos, rolls a 2D6 Leadership test (Ld 6+). If passed, gains +1 Attack and +1 Damage to ALL weapons for the rest of the turn against Xenos.",
            skillCooldown = 0,
            passiveName = "Xenos Purge • 6++ Invulnerable",
            passiveDesc = "32mm Base, T5, Sv 3+, 6++ Invuln. Power Sword (Melee A4 WS3+ S5 AP-2 D1) & Bolt Pistol (12\" A1 BS3+ S5 AP-1 D1). Auto Skill: On attacking Xenos, passes 2D6 Ld test (6+) to gain +1 Attack & +1 Damage to all weapons for the turn vs Xenos. Leader: Can be led by Titus with Blackshield.",
            mainWeaponName = "Power Sword",
            mainWeaponAssault = false,
            meleeWeaponName = "Power Sword",
            meleeAttacks = 4,
            meleeWeaponSkill = 3,
            meleeStrength = 5,
            meleeArmorPen = 2,
            meleeDamage = 1,
            pistolWeaponName = "Bolt Pistol",
            pistolAttacks = 1,
            pistolDamage = 1,
            pistolStrength = 5,
            pistolArmorPen = 1,
            pistolRange = 3, // 12"
            pistolCooldown = 1,
            pistolIsPistol = true
        ),
        UnitTemplate(
            id = "inner_circle_companion",
            name = "Inner Circle Companion",
            faction = Faction.MARINES,
            archetype = UnitArchetype.INNER_CIRCLE_COMPANION,
            role = "Alliance Imperium • Inner Circle Companions",
            points = 90,
            squadSize = 3,
            woundsPerModel = 3,
            toughness = 5,
            save = 3,
            invulnSave = null,
            armorPen = 2,
            moveCm = 15, // 6"
            strength = 6,
            damage = 2,
            attacksPerModel = 4,
            range = 1, // Melee
            ballisticSkill = 3,
            weaponSkill = 3,
            leadership = 6,
            objectiveControl = 2,
            baseDiameterMm = 40,
            skillName = "Inner Circle Hunt (Auto)",
            skillDesc = "Auto Skill (Always Active): +1 to Hit roll on all attacks targeting CHARACTER or HERO units. Each time this unit kills an enemy, permanently gain +1 Attack to melee weapons (Max 2 stacks).",
            skillCooldown = 0,
            passiveName = "Stealth • Enmity for the Unworthy",
            passiveDesc = "40mm Base, M6\" T5 Sv3+ 3W Ld6 OC2 • Stealth (Always Active): Enemy Ranged & Melee attacks suffer -1 to Hit roll. Calibanite Greatsword: Strike (4A WS3+ S6 AP-2 D2 [LETHAL HITS]) or Sweep (5A WS3+ S6 AP-2 D1 [SUSTAINED HITS 2]) + Heavy Bolt Pistol (18\" 1A BS3+ S5 AP-1 D1). Max 3 units per army.",
            mainWeaponName = "Calibanite Greatsword (Strike)",
            mainWeaponAssault = false,
            mainLethalHits = true,
            meleeWeaponName = "Calibanite Greatsword (Strike)",
            meleeAttacks = 4,
            meleeWeaponSkill = 3,
            meleeStrength = 6,
            meleeArmorPen = 2,
            meleeDamage = 2,
            auxMeleeProfile = WeaponProfile(
                name = "Calibanite Greatsword (Sweep)",
                range = 1,
                attacksPerModel = 5,
                skill = 3,
                strength = 6,
                armorPen = 2,
                damage = 1,
                sustainedHits = 2
            ),
            pistolWeaponName = "Heavy Bolt Pistol",
            pistolAttacks = 1,
            pistolDamage = 1,
            pistolStrength = 5,
            pistolArmorPen = 1,
            pistolRange = 4, // 18"
            pistolCooldown = 1,
            pistolIsPistol = true
        ),

        // --- BLACK LEGION (Chaos Space Marines) ---
        UnitTemplate(
            id = "legionaries",
            name = "Legionaries",
            faction = Faction.BLACK_LEGION,
            archetype = UnitArchetype.LEGIONARY,
            role = "Chaos Battleline Infantry",
            points = 90,
            squadSize = 5,
            woundsPerModel = 2,
            toughness = 5,
            save = 3,
            invulnSave = null,
            armorPen = 1,
            moveCm = 15, // 6"
            strength = 5,
            damage = 1,
            attacksPerModel = 2,
            range = 5, // 24"
            ballisticSkill = 3,
            weaponSkill = 3,
            leadership = 6,
            objectiveControl = 2,
            skillName = "Veterans of the Long War",
            skillDesc = "Auto-activates when starting to shoot or fight: Re-roll unmodified Wound rolls of 1 for 1 turn (shooting, melee & counter-attacks). Cooldown: 1 Turn.",
            skillCooldown = 1,
            passiveName = "Dark Pacts",
            passiveDesc = "Dark Pacts: 2D6 Ld test (fail: D3 MW) for [LETHAL HITS] or [SUSTAINED HITS 1]. Choose ONE primary weapon per squad: Boltgun (24\" A2 S5 AP-1 D1 Assault) OR Astartes Chainsword (Melee A4 S5 AP-1 D1).",
            legionaryWeapon = LegionaryWeaponChoice.BOLTGUN,
            mainWeaponName = "Boltgun",
            mainWeaponAssault = true,
            meleeWeaponName = "Close combat weapon",
            meleeAttacks = 3,
            meleeWeaponSkill = 3,
            meleeStrength = 4,
            meleeArmorPen = 0,
            meleeDamage = 1,
            pistolWeaponName = "Bolt Pistol",
            pistolAttacks = 1,
            pistolDamage = 1,
            pistolStrength = 4,
            pistolArmorPen = 0,
            pistolRange = 3,
            pistolCooldown = 1,
            legionaryBoltgunProfile = WeaponProfile(
                name = "Boltgun",
                range = 5,
                attacksPerModel = 2,
                skill = 3,
                strength = 5,
                armorPen = 1,
                damage = 1,
                assault = true
            ),
            legionaryChainswordProfile = WeaponProfile(
                name = "Astartes Chainsword",
                range = 1,
                attacksPerModel = 4,
                skill = 3,
                strength = 5,
                armorPen = 1,
                damage = 1
            )
        ),
        UnitTemplate(
            id = "chaos_terminator",
            name = "Chaos Terminators",
            faction = Faction.BLACK_LEGION,
            archetype = UnitArchetype.CHAOS_TERMINATOR,
            role = "Elite Chaos Heavy",
            points = 190,
            squadSize = 5,
            woundsPerModel = 4,
            toughness = 6,
            save = 2,
            invulnSave = 4,
            armorPen = 1,
            moveCm = 12, // 5"
            strength = 5,
            damage = 1,
            attacksPerModel = 2,
            range = 5, // 24"
            ballisticSkill = 3,
            weaponSkill = 3,
            leadership = 6,
            objectiveControl = 1,
            baseDiameterMm = 40,
            skillName = "Teleport Strike",
            skillDesc = "Teleports anywhere on the battlefield (> 8 cm from enemies) via Teleport Beacon & Warp Strike.",
            skillCooldown = 4,
            passiveName = "Mark of Chaos • Dark Pacts",
            passiveDesc = "40mm Base, T6, 2+, 4++ Invuln, 4W. Combi-bolter (24\" A2 BS3+ S5 AP-1 D1 Rapid Fire 2) & Accursed weapon (Melee A4 WS3+ S5 AP-2 D1).",
            mainWeaponName = "Combi-bolter",
            mainWeaponAssault = false,
            mainRapidFire = 2,
            meleeWeaponName = "Accursed weapon",
            meleeAttacks = 4,
            meleeWeaponSkill = 3,
            meleeStrength = 5,
            meleeArmorPen = 2,
            meleeDamage = 1,
            meleeSustainedHits = 0,
            pistolWeaponName = "Bolt Pistol",
            pistolAttacks = 1,
            pistolDamage = 1,
            pistolStrength = 4,
            pistolArmorPen = 0,
            pistolRange = 3,
            pistolCooldown = 1
        ),
        UnitTemplate(
            id = "chaos_lord",
            name = "Chaos Lord",
            faction = Faction.BLACK_LEGION,
            archetype = UnitArchetype.CHAOS_LORD,
            role = "Chaos Lord • Character",
            points = 95,
            squadSize = 1,
            woundsPerModel = 5,
            toughness = 5,
            save = 3,
            invulnSave = 4,
            armorPen = 2,
            moveCm = 15,
            strength = 8,
            damage = 2,
            attacksPerModel = 5,
            range = 1,
            ballisticSkill = 2,
            weaponSkill = 3,
            leadership = 6,
            objectiveControl = 1,
            baseDiameterMm = 40,
            isHero = false,
            skillName = "Chance for Glory",
            skillDesc = "Improve melee weapons by +1 Strength, +1 Attacks, +1 AP, and +1 Damage until end of turn (Cooldown: 2 turns).",
            skillCooldown = 2,
            passiveName = "Dark Pacts",
            passiveDesc = "40mm Base, T5, 3+, 4++ Invuln, 5W, Ld 6+. Dark Pacts (2D6 Ld test for Lethal Hits or Sustained Hits 1; fail = D3 MW). Leads Legionaries & Traitor Guardsmen. Max 2 per army.",
            chaosLordWeaponChoice = ChaosLordWeaponChoice.HAMMER_PISTOL,
            chaosLordWeapons = listOf("daemon_hammer", "plasma_pistol"),
            mainWeaponName = "Daemon hammer",
            mainWeaponAssault = false,
            meleeWeaponName = "Daemon hammer",
            meleeAttacks = 5,
            meleeWeaponSkill = 3,
            meleeStrength = 8,
            meleeArmorPen = 2,
            meleeDamage = 2,
            pistolWeaponName = "Plasma pistol",
            pistolAttacks = 1,
            pistolDamage = 1,
            pistolStrength = 7,
            pistolArmorPen = 2,
            pistolRange = 3,
            pistolCooldown = 1,
            pistolHasSupercharge = true,
            pistolSuperchargeStrength = 8,
            pistolSuperchargeArmorPen = 3,
            pistolSuperchargeDamage = 2,
            pistolSuperchargeHazardous = true,
            leadableIds = listOf("legionaries", "traitor_guardsmen")
        ),
        UnitTemplate(
            id = "chaos_bikers",
            name = "Chaos Bikers",
            faction = Faction.BLACK_LEGION,
            archetype = UnitArchetype.CHAOS_BIKER,
            role = "Mounted • Fast Attack",
            points = 70,
            squadSize = 3,
            woundsPerModel = 3,
            toughness = 6,
            save = 3,
            invulnSave = null,
            armorPen = 1,
            moveCm = 30, // M12"
            strength = 5,
            damage = 1,
            attacksPerModel = 2,
            range = 8, // 24"
            ballisticSkill = 3,
            weaponSkill = 3,
            leadership = 6,
            objectiveControl = 2,
            baseDiameterMm = 75,
            skillName = "Turbo-boost Impact (Auto)",
            skillDesc = "Auto Skill: On any turn this unit Charges, all melee weapons automatically gain +1 Strength until the end of that turn.",
            skillCooldown = 0,
            passiveName = "Dark Pacts",
            passiveDesc = "MAX 3 per army • 75mm Base • M12\" T6 Sv3+ 3W Ld6+ OC2 • 3 models • Dark Pacts (2D6 Ld test for Lethal Hits or Sustained Hits 1; fail = D3 MW). Combi-bolter (24\" A2 BS3+ S5 AP-1 D1 [RAPID FIRE 2]) + Wargear: Plasma gun (24\" A1 BS3+ S7 AP-2 D1 [RF 1] • SC: S8 AP-3 D2 [Hazardous, RF 1]) & Bolt pistol (CCW), OR Astartes chainsword (4A WS3+ S5 AP-1 D1).",
            chaosBikerWeapon = ChaosBikerWeaponChoice.PLASMA_GUN,
            mainWeaponName = "Combi-bolter",
            mainWeaponAssault = false,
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
        ),
        UnitTemplate(
            id = "chaos_spawn",
            name = "Chaos Spawn",
            faction = Faction.BLACK_LEGION,
            archetype = UnitArchetype.CHAOS_SPAWN,
            role = "Chaos Beast",
            points = 70,
            squadSize = 2,
            woundsPerModel = 4,
            toughness = 5,
            save = 4,
            invulnSave = null,
            feelNoPainTarget = 5,
            armorPen = 1,
            moveCm = 20, // 8"
            strength = 5,
            damage = 2,
            attacksPerModel = 6,
            range = 1,
            ballisticSkill = 4,
            weaponSkill = 4,
            leadership = 7,
            objectiveControl = 1,
            baseDiameterMm = 50,
            skillName = "Writhing Mutations (Auto)",
            skillDesc = "Auto Passive: Whenever attacked (if alive), permanently gains +1 S and -1 AP (AP improves by 1), max 2 stacks (max 1 stack per turn).",
            skillCooldown = 0,
            passiveName = "Dark Pacts • Feel No Pain 5+",
            passiveDesc = "50mm Base, 2 models, 4W, T5, Sv 4+, FNP 5+, M 8\" (20 cm), Hideous Mutations (Melee 6A WS4+ S5 AP-1 D2). Dark Pacts (Ld 7+: Lethal Hits / Sustained Hits 1). Auto-gains +1S & AP-1 when attacked (max 2 stacks, 1/turn). Max 2 units per army.",
            mainWeaponName = "Hideous Mutations",
            mainWeaponAssault = false,
            pistolDamage = 0
        ),
        UnitTemplate(
            id = "possessed",
            name = "Possessed",
            faction = Faction.BLACK_LEGION,
            archetype = UnitArchetype.POSSESSED,
            role = "Chaos Daemon-kin Infantry",
            points = 120,
            squadSize = 5,
            woundsPerModel = 3,
            toughness = 6,
            save = 3,
            invulnSave = 5,
            armorPen = 1,
            moveCm = 23, // 9"
            strength = 5,
            damage = 2,
            attacksPerModel = 4,
            range = 1,
            ballisticSkill = 4,
            weaponSkill = 3,
            leadership = 6,
            objectiveControl = 1,
            baseDiameterMm = 40,
            skillName = "Unholy Bloodshed (Auto)",
            skillDesc = "Timing: A Dark Pact taken by this unit. Result: [DEVASTATING WOUNDS] on every weapon carried by its models until the end of that phase. Auto-activates with no cooldown.",
            skillCooldown = 0,
            passiveName = "Dark Pacts • 5++ Invuln",
            passiveDesc = "40mm Base, 5 models, 3W, T6, Sv 3+, 5++ Invuln, M 9\" (23 cm), Hideous mutations (Melee 4A WS3+ S5 AP-1 D2). Dark Pacts (2D6 Ld 6+: Lethal Hits or Sustained Hits 1; fail = D3 MW). Unholy Bloodshed (Auto): Taking a Dark Pact grants [DEVASTATING WOUNDS] on all weapons until end of phase.",
            mainWeaponName = "Hideous mutations",
            mainWeaponAssault = false,
            pistolDamage = 0
        ),
        UnitTemplate(
            id = "possessed_champion",
            name = "Possessed Champion",
            faction = Faction.BLACK_LEGION,
            archetype = UnitArchetype.POSSESSED_CHAMPION,
            role = "Chaos Daemon-kin • Character",
            points = 85,
            squadSize = 1,
            woundsPerModel = 5,
            toughness = 6,
            save = 3,
            invulnSave = 5,
            armorPen = 1,
            moveCm = 23, // 9"
            strength = 6,
            damage = 2,
            attacksPerModel = 5,
            range = 1,
            ballisticSkill = 4,
            weaponSkill = 3,
            leadership = 6,
            objectiveControl = 1,
            baseDiameterMm = 40,
            isHero = false,
            skillName = "Dark Pact Mastery (Auto)",
            skillDesc = "Auto Passive: Can re-roll a failed Dark Pact test once per turn. On a passed Dark Pact test, improves AP by -1 on every weapon carried by this unit until end of turn.",
            skillCooldown = 0,
            passiveName = "Dark Pacts • 5++ Invuln • Leader (Possessed)",
            passiveDesc = "40mm Base, 1 model, 5W, T6, Sv 3+, 5++ Invuln, Ld 6+, OC 1, M 9\" (23 cm). Astartes chainblade (Extra A7 WS3+ S5 AP-1 D1 Sustained 1) & Hideous mutations (Melee A5 WS3+ S6 AP-1 D2 Sustained 1). Leads Possessed only. Max 2 per army.",
            mainWeaponName = "Hideous mutations",
            mainWeaponAssault = false,
            mainSustainedHits = 1,
            pistolDamage = 0,
            auxRangedProfile = com.example.model.WeaponProfile(
                name = "Astartes chainblade",
                range = 1,
                attacksPerModel = 7,
                skill = 3,
                strength = 5,
                armorPen = 1,
                damage = 1,
                sustainedHits = 1
            ),
            leadableIds = listOf("possessed")
        ),
        UnitTemplate(
            id = "traitor_guardsmen",
            name = "Traitor Guardsmen Squad",
            faction = Faction.BLACK_LEGION,
            archetype = UnitArchetype.TRAITOR_GUARDSMAN,
            role = "Traitor Infantry Squad",
            points = 75,
            squadSize = 10,
            woundsPerModel = 1,
            toughness = 3,
            save = 5,
            invulnSave = null,
            armorPen = 0,
            moveCm = 18, // 6"
            strength = 3,
            damage = 1,
            attacksPerModel = 2,
            range = 5,
            ballisticSkill = 4,
            weaponSkill = 4,
            leadership = 7,
            objectiveControl = 2,
            baseDiameterMm = 28,
            skillName = "Fanatical Zeal (Auto)",
            skillDesc = "Auto Passive: +1 Save (5+ -> 4+) when this unit is less than 12 cm (< 4.0f tiles) from any enemy model.",
            skillCooldown = 0,
            passiveName = "Dark Pacts • Proximity Save +1",
            passiveDesc = "10 models (9 Guardsmen + 1 Sergeant). Squad wargear: Lasgun or Chainsword. Sergeant wargear: Chainsword, Meltagun [MELTA 2], or Plasmagun [RAPID FIRE 1]. Dark Pacts (2D6 Ld test for Lethal Hits or Sustained Hits 1; fail = D3 MW). +1 Save when < 12cm from enemy.",
            traitorSquadWeapon = com.example.model.TraitorSquadWeaponChoice.LASGUN,
            traitorSergeantWeapon = com.example.model.TraitorSergeantWeaponChoice.CHAINSWORD,
            mainWeaponName = "Lasgun",
            mainWeaponAssault = true,
            meleeWeaponName = "Close combat weapon",
            meleeAttacks = 2,
            meleeWeaponSkill = 4,
            meleeStrength = 3,
            meleeArmorPen = 0,
            meleeDamage = 1
        ),
        UnitTemplate(
            id = "plaguebearers",
            name = "Plaguebearers",
            faction = Faction.BLACK_LEGION,
            archetype = UnitArchetype.PLAGUEBEARER,
            role = "Allies Chaos • Plague Legions",
            points = 115,
            squadSize = 10,
            woundsPerModel = 2,
            toughness = 5,
            save = 7,
            invulnSave = 5,
            armorPen = 1,
            moveCm = 12, // 5"
            strength = 4,
            damage = 1,
            attacksPerModel = 2,
            range = 1, // Melee
            ballisticSkill = 4,
            weaponSkill = 3,
            leadership = 7,
            objectiveControl = 2,
            baseDiameterMm = 32,
            skillName = "Plague Aura (Auto)",
            skillDesc = "Auto Skill (Always Active): Enemy units within melee range suffer -1 Objective Control (OC).",
            skillCooldown = 0,
            passiveName = "Locus of Nurgle • 5++ Invuln",
            passiveDesc = "MAX 3 per army • 32mm Base • 10 models (115 pt) • M5\" T5 Sv7+ 5++ Invuln W2 Ld7+ OC2 • Plaguesword (Melee A2 WS3+ S4 AP-1 D1 [LETHAL HITS]). Passive: The bearer's unit gets +1 on its Charge rolls. Auto Skill: Enemies within melee range suffer -1 OC.",
            mainWeaponName = "Plaguesword",
            mainWeaponAssault = false,
            mainLethalHits = true,
            meleeWeaponName = "Plaguesword",
            meleeAttacks = 2,
            meleeWeaponSkill = 3,
            meleeStrength = 4,
            meleeArmorPen = 1,
            meleeDamage = 1,
            pistolDamage = 0
        ),

        // --- TYRANIDS (Warhammer 40,000 11th Edition) ---
        UnitTemplate(
            id = "termagants",
            name = "Termagants",
            faction = Faction.XENOS,
            archetype = UnitArchetype.TERMAGANT,
            role = "Endless Multitude",
            points = 55,
            squadSize = 10,
            woundsPerModel = 1,
            toughness = 3,
            save = 5,
            invulnSave = null,
            armorPen = 0,
            moveCm = 15, // 6"
            strength = 5,
            damage = 1,
            attacksPerModel = 1,
            range = 4, // 18"
            ballisticSkill = 4,
            weaponSkill = 4,
            leadership = 8,
            objectiveControl = 2,
            baseDiameterMm = 28,
            skillName = "Acidic Salvo",
            skillDesc = "High-volume fleshborer barrage (+1 attack per model).",
            skillCooldown = 2,
            passiveName = "Skulking Horrors",
            passiveDesc = "10 models, OC 2, Assault Fleshborer (S5). Gains +2 to Save rolls while in Cover.",
            mainWeaponName = "Fleshborer",
            mainWeaponAssault = true,
            meleeWeaponName = "Chitinous Claws & Teeth",
            meleeAttacks = 1,
            meleeWeaponSkill = 4,
            meleeStrength = 3,
            meleeArmorPen = 0,
            meleeDamage = 1,
            pistolDamage = 0
        ),
        UnitTemplate(
            id = "hormagaunts",
            name = "Hormagaunts",
            faction = Faction.XENOS,
            archetype = UnitArchetype.HORMAGAUNT,
            role = "Fast Swarm",
            points = 70,
            squadSize = 10,
            woundsPerModel = 1,
            toughness = 3,
            save = 5,
            invulnSave = null,
            armorPen = 1,
            moveCm = 25, // 10"
            strength = 3,
            damage = 1,
            attacksPerModel = 3,
            range = 1,
            ballisticSkill = 4,
            weaponSkill = 4,
            leadership = 8,
            objectiveControl = 2,
            baseDiameterMm = 28,
            skillName = "Bounding Leap",
            skillDesc = "Surges +9 cm Move & empowers Hormagaunt talons (+1 Hit & +1 Dmg).",
            skillCooldown = 2,
            passiveName = "Hyper-Adaptation",
            passiveDesc = "10 models, M 10\" (25 cm), OC 2, 3x S3 AP-1 Hormagaunt Talons each.",
            mainWeaponName = "Hormagaunt Talons",
            mainWeaponAssault = false,
            pistolDamage = 0
        ),
        UnitTemplate(
            id = "warriors",
            name = "Tyranid Warriors",
            faction = Faction.XENOS,
            archetype = UnitArchetype.WARRIOR,
            role = "Synapse Vanguard",
            points = 75,
            squadSize = 3,
            woundsPerModel = 3,
            toughness = 5,
            save = 4,
            invulnSave = null,
            armorPen = 2,
            moveCm = 15, // 6"
            strength = 5,
            damage = 1,
            attacksPerModel = 6,
            range = 1,
            ballisticSkill = 4,
            weaponSkill = 3,
            leadership = 7,
            objectiveControl = 2,
            baseDiameterMm = 50,
            skillName = "Adrenal Frenzy",
            skillDesc = "Synapse surge: +1 to Hit & +1 Dmg for 2 turns + immediate strike.",
            skillCooldown = 2,
            passiveName = "Synapse Conduit",
            passiveDesc = "Swarm units within 3 tiles gain +1 to Hit (BS/WS). Twin-linked Claws (6A S5 AP-2 D1) or Deathspitter.",
            weaponChoice = WarriorWeaponChoice.BONESWORDS,
            mainWeaponName = "Tyranid Warrior Claws & Talons",
            mainWeaponAssault = false,
            mainTwinLinked = true,
            meleeWeaponName = "Tyranid Warrior Claws & Talons",
            meleeAttacks = 6,
            meleeWeaponSkill = 3,
            meleeStrength = 5,
            meleeArmorPen = 2,
            meleeDamage = 1,
            meleeTwinLinked = true,
            pistolDamage = 0,
            warriorMeleeProfile = com.example.model.WeaponProfile(
                name = "Tyranid Warrior Claws & Talons",
                range = 1,
                attacksPerModel = 6,
                skill = 3,
                strength = 5,
                armorPen = 2,
                damage = 1,
                sustainedHits = 0,
                twinLinked = true
            ),
            warriorRangedProfile = com.example.model.WeaponProfile(
                name = "Deathspitter",
                range = 5, // 24"
                attacksPerModel = 3,
                skill = 4,
                strength = 5,
                armorPen = 1,
                damage = 1,
                sustainedHits = 0,
                assault = false
            )
        ),
        UnitTemplate(
            id = "carnifex",
            name = "Carnifex",
            faction = Faction.XENOS,
            archetype = UnitArchetype.CARNIFEX,
            role = "Living Battering Ram",
            points = 90,
            squadSize = 1,
            woundsPerModel = 8,
            toughness = 9,
            save = 2,
            invulnSave = null,
            armorPen = 3,
            moveCm = 20, // 8"
            strength = 12,
            damage = 4, // D6+1 avg
            attacksPerModel = 4,
            range = 1,
            ballisticSkill = 4,
            weaponSkill = 4,
            leadership = 8,
            objectiveControl = 3,
            baseDiameterMm = 105,
            skillName = "Bio-Plasma Blast",
            skillDesc = "Spews S7 AP-2 D1 bio-plasma up to 12\" (Range 3) in an AoE splash.",
            skillCooldown = 3,
            passiveName = "Living Ram",
            passiveDesc = "M 8\" (20 cm), 8W, T9, 2+ Save, OC 3; Crushing Claws (4A WS4+ S12 AP-3 D4) & 5A Spine Banks.",
            mainWeaponName = "Carnifex Crushing Claws",
            mainWeaponAssault = false,
            pistolWeaponName = "Spine Banks",
            pistolAttacks = 5,
            pistolDamage = 1,
            pistolStrength = 5,
            pistolArmorPen = 0,
            pistolRange = 2, // 6"
            pistolCooldown = 1
        ),
        UnitTemplate(
            id = "genestealers",
            name = "Genestealers",
            faction = Faction.XENOS,
            archetype = UnitArchetype.GENESTEALER,
            role = "Vanguard Infestation",
            points = 75,
            squadSize = 5,
            woundsPerModel = 2,
            toughness = 4,
            save = 5,
            invulnSave = 5,
            armorPen = 2,
            moveCm = 20, // 8"
            strength = 4,
            damage = 1,
            attacksPerModel = 4,
            range = 1,
            ballisticSkill = 4,
            weaponSkill = 2,
            leadership = 7,
            objectiveControl = 1,
            skillName = "Vanguard Predator",
            skillDesc = "Passive: Re-rolls unmodified Hit rolls of 1 and Wound rolls of 1 in combat. Skill: Auto-activates on attack (1 Turn Cooldown).",
            skillCooldown = 1,
            passiveName = "Vanguard Predator • 5++ Invuln",
            passiveDesc = "M 8\" (20 cm), WS 2+, 4A S4 AP-2 D1 Claws & Talons with Hit and Wound re-rolls of 1.",
            mainWeaponName = "Genestealer Claws & Talons",
            mainWeaponAssault = false,
            pistolDamage = 0
        ),
        UnitTemplate(
            id = "von_ryans_leaper",
            name = "Von Ryan's Leapers",
            faction = Faction.XENOS,
            archetype = UnitArchetype.VON_RYANS_LEAPER,
            role = "Ambush Stalker",
            points = 55,
            squadSize = 3,
            woundsPerModel = 3,
            toughness = 5,
            save = 4,
            invulnSave = 6,
            armorPen = 1,
            moveCm = 25, // 10"
            strength = 5,
            damage = 1,
            attacksPerModel = 6,
            range = 1,
            ballisticSkill = 4,
            weaponSkill = 3,
            leadership = 8,
            objectiveControl = 1,
            baseDiameterMm = 40,
            skillName = "Chameleonic Cloak",
            skillDesc = "Cloaks the unit in stealth (invisible/untargetable for 1 turn).",
            skillCooldown = 3,
            passiveName = "Fights First • Stealth • 6++",
            passiveDesc = "M 10\" (25 cm), 6A S5 AP-1 D1 Leaper's Talons, 6++ Invuln, Fights First, and -1 to Hit on incoming ranged attacks.",
            mainWeaponName = "Leaper's Talons",
            mainWeaponAssault = false,
            pistolDamage = 0
        ),
        UnitTemplate(
            id = "biovores",
            name = "Biovores",
            faction = Faction.XENOS,
            archetype = UnitArchetype.BIOVORE,
            role = "Living Artillery",
            points = 50,
            squadSize = 1,
            woundsPerModel = 5,
            toughness = 6,
            save = 4,
            invulnSave = null,
            armorPen = 1,
            moveCm = 12, // 5"
            strength = 6,
            damage = 2,
            attacksPerModel = 1,
            range = 8, // 24"
            ballisticSkill = 4,
            weaponSkill = 5,
            leadership = 8,
            objectiveControl = 1,
            baseDiameterMm = 80,
            skillName = "Seed Spore Mine",
            skillDesc = "Launches a living Spore Mine onto a selected tile at least 8 cm away from all enemy models. Cooldown: 1 Turn.",
            skillCooldown = 1,
            passiveName = "Heavy Artillery",
            passiveDesc = "MAX 3 per army • 50 pts, 5W, T6, Sv 4+, Move 12 cm. Fires Spore Mine Launcher (24\" Rng 8, 1A BS4+ S6 AP-1 D2) or Seeds a living Spore Mine (≥ 8 cm from enemy).",
            mainWeaponName = "Spore Mine Launcher",
            mainWeaponAssault = false,
            meleeWeaponName = "Chitinous Limbs",
            meleeAttacks = 2,
            meleeWeaponSkill = 5,
            meleeStrength = 5,
            meleeArmorPen = 0,
            meleeDamage = 1,
            pistolDamage = 0
        ),
        UnitTemplate(
            id = "spore_mine",
            name = "Spore Mine",
            faction = Faction.XENOS,
            archetype = UnitArchetype.SPORE_MINE,
            role = "Living Biological Munition",
            points = 0,
            squadSize = 1,
            woundsPerModel = 1,
            toughness = 1,
            save = 6,
            invulnSave = null,
            armorPen = 0,
            moveCm = 12, // 12 cm move
            strength = 1,
            damage = 1,
            attacksPerModel = 0,
            range = 1,
            ballisticSkill = 6,
            weaponSkill = 6,
            leadership = 8,
            objectiveControl = 0,
            isFly = true,
            skillName = "Self-Destruct",
            skillDesc = "Detonates: Spore Mine is destroyed. Rolls 1 D6 for every model in the enemy unit; each roll < 4 (1-3) inflicts 1 Mortal Wound.",
            skillCooldown = 1,
            passiveName = "Volatile Bio-Gasbag",
            passiveDesc = "Controllable living mine. M 12 cm, 1W. Detonates in melee range, rolling 1 D6 per enemy model; rolls < 4 inflict 1 Mortal Wound.",
            mainWeaponName = "Bio-Self Destruct",
            mainWeaponAssault = false,
            meleeWeaponName = "Bio-Self Destruct",
            meleeAttacks = 0,
            meleeWeaponSkill = 6,
            meleeStrength = 1,
            meleeArmorPen = 0,
            meleeDamage = 1,
            pistolDamage = 0
        ),
        UnitTemplate(
            id = "psychophage",
            name = "Psychophage",
            faction = Faction.XENOS,
            archetype = UnitArchetype.PSYCHOPHAGE,
            role = "Monster • Bio-Aesthetic Devourer",
            points = 95,
            squadSize = 1,
            woundsPerModel = 10,
            toughness = 9,
            save = 3,
            invulnSave = null,
            armorPen = 1,
            moveCm = 24, // 12"
            strength = 6,
            damage = 1,
            attacksPerModel = 6,
            range = 4, // 12"
            ballisticSkill = 3,
            weaponSkill = 3,
            leadership = 8,
            objectiveControl = 3,
            baseDiameterMm = 120,
            feelNoPainTarget = 5,
            skillName = "Bio-stimulus",
            skillDesc = "Shooting phase, after this model shot: Select 1x enemy unit hit. Friendly Tyranids melee attacks vs it have Armour Penetration improved by 1 (Rest of turn).",
            skillCooldown = 1,
            passiveName = "Feeding Frenzy",
            passiveDesc = "Melee attack by this model: Target under Starting Strength gets +1 to Hit roll; target also Below Half strength gets +1 to Wound roll.",
            secondaryPassiveName = "Feel No Pain 5+",
            secondaryPassiveDesc = "This model has Feel No Pain 5+ against all incoming damage points.",
            mainWeaponName = "Psychoclastic torrent",
            mainWeaponTorrent = true,
            mainRandomAttacksDice = 6,
            mainIgnoresCover = true,
            meleeWeaponName = "Talons and tentacled maw",
            meleeAttacks = 6,
            meleeWeaponSkill = 3,
            meleeStrength = 6,
            meleeArmorPen = 2,
            meleeDamage = 2,
            meleeAntiPsyker = 4,
            meleeDevastatingWounds = true
        )
    )

    fun defaultMarineRoster(): List<RosterSlot> = listOf(
        RosterSlot("m1", "intercessors"),
        RosterSlot("m2", "hellblasters"),
        RosterSlot("m3", "assault_intercessors"),
        RosterSlot("m4", "terminators"),
        RosterSlot("m5", "dreadnought"),
        RosterSlot("m6", "bladeguard_veterans"),
        RosterSlot("m7", "brutalis_dreadnought"),
        RosterSlot("m8", "captain_titus"),
        RosterSlot("m9", "death_company_assault_intercessor"),
        RosterSlot("m10", "invader_atvs")
    )

    fun defaultXenosRoster(): List<RosterSlot> = listOf(
        RosterSlot("x1", "termagants"),
        RosterSlot("x2", "hormagaunts"),
        RosterSlot("x3", "warriors"),
        RosterSlot("x4", "carnifex"),
        RosterSlot("x5", "genestealers"),
        RosterSlot("x6", "biovores"),
        RosterSlot("x7", "psychophage")
    )

    fun defaultBlackLegionRoster(): List<RosterSlot> = listOf(
        RosterSlot("bl1", "chaos_lord"),
        RosterSlot("bl2", "legionaries"),
        RosterSlot("bl3", "chaos_terminator"),
        RosterSlot("bl4", "chaos_spawn"),
        RosterSlot("bl5", "traitor_guardsmen"),
        RosterSlot("bl6", "possessed"),
        RosterSlot("bl7", "possessed_champion"),
        RosterSlot("bl8", "chaos_bikers")
    )

    private fun profileToJson(p: com.example.model.WeaponProfile): JSONObject = JSONObject().apply {
        put("name", p.name)
        put("range", p.range)
        put("attacksPerModel", p.attacksPerModel)
        put("skill", p.skill)
        put("strength", p.strength)
        put("armorPen", p.armorPen)
        put("damage", p.damage)
        put("sustainedHits", p.sustainedHits)
        put("assault", p.assault)
        put("pistol", p.pistol)
        put("melta", p.melta)
        put("twinLinked", p.twinLinked)
        put("rapidFire", p.rapidFire)
        put("antiFly", p.antiFly)
        put("cleave", p.cleave)
        put("sustainedNonMonsterVehicle", p.sustainedNonMonsterVehicle)
        put("devastatingWounds", p.devastatingWounds)
        put("lethalHits", p.lethalHits)
        put("hazardous", p.hazardous)
        put("hasSupercharge", p.hasSupercharge)
        put("superchargeStrength", p.superchargeStrength)
        put("superchargeArmorPen", p.superchargeArmorPen)
        put("superchargeDamage", p.superchargeDamage)
        put("superchargeHazardous", p.superchargeHazardous)
    }

    private fun jsonToProfile(obj: JSONObject?, fallback: com.example.model.WeaponProfile?): com.example.model.WeaponProfile? {
        if (obj == null) return fallback
        val fb = fallback ?: return null
        return com.example.model.WeaponProfile(
            name = obj.optString("name", fb.name).ifBlank { fb.name },
            range = obj.optInt("range", fb.range).coerceIn(1, 12),
            attacksPerModel = obj.optInt("attacksPerModel", fb.attacksPerModel).coerceIn(1, 10),
            skill = obj.optInt("skill", fb.skill).coerceIn(2, 6),
            strength = obj.optInt("strength", fb.strength).coerceIn(1, 20),
            armorPen = obj.optInt("armorPen", fb.armorPen).coerceIn(0, 5),
            damage = obj.optInt("damage", fb.damage).coerceIn(1, 500),
            sustainedHits = obj.optInt("sustainedHits", fb.sustainedHits).coerceIn(0, 6),
            assault = obj.optBoolean("assault", fb.assault),
            pistol = obj.optBoolean("pistol", fb.pistol),
            melta = obj.optInt("melta", fb.melta).coerceIn(0, 10),
            twinLinked = obj.optBoolean("twinLinked", fb.twinLinked),
            rapidFire = obj.optInt("rapidFire", fb.rapidFire).coerceIn(0, 10),
            antiFly = obj.optInt("antiFly", fb.antiFly).coerceIn(0, 6),
            cleave = obj.optInt("cleave", fb.cleave).coerceIn(0, 10),
            sustainedNonMonsterVehicle = obj.optInt("sustainedNonMonsterVehicle", fb.sustainedNonMonsterVehicle).coerceIn(0, 6),
            devastatingWounds = obj.optBoolean("devastatingWounds", fb.devastatingWounds),
            lethalHits = obj.optBoolean("lethalHits", fb.lethalHits),
            hazardous = obj.optBoolean("hazardous", fb.hazardous),
            hasSupercharge = obj.optBoolean("hasSupercharge", fb.hasSupercharge),
            superchargeStrength = obj.optInt("superchargeStrength", fb.superchargeStrength).coerceIn(0, 20),
            superchargeArmorPen = obj.optInt("superchargeArmorPen", fb.superchargeArmorPen).coerceIn(0, 6),
            superchargeDamage = obj.optInt("superchargeDamage", fb.superchargeDamage).coerceIn(0, 500),
            superchargeHazardous = obj.optBoolean("superchargeHazardous", fb.superchargeHazardous)
        )
    }

    fun serializeTemplates(templates: Map<String, UnitTemplate>): String {
        val arr = JSONArray()
        templates.values.forEach { t ->
            arr.put(JSONObject().apply {
                put("catalogEdition", CATALOG_EDITION)
                put("id", t.id)
                put("points", t.points)
                put("squadSize", t.squadSize)
                put("woundsPerModel", t.woundsPerModel)
                put("toughness", t.toughness)
                put("save", t.save)
                put("invulnSave", t.invulnSave ?: 0)
                put("armorPen", t.armorPen)
                put("moveCm", t.moveCm)
                put("strength", t.strength)
                put("damage", t.damage)
                put("attacksPerModel", t.attacksPerModel)
                put("range", t.range)
                put("ballisticSkill", t.ballisticSkill)
                put("weaponSkill", t.weaponSkill)
                put("leadership", t.leadership)
                put("objectiveControl", t.objectiveControl)
                put("baseDiameterMm", t.baseDiameterMm)
                put("isFly", t.isFly)
                put("isHero", t.isHero)
                put("feelNoPainTarget", t.feelNoPainTarget ?: 0)
                put("skillCooldown", t.skillCooldown)
                put("weaponChoice", t.weaponChoice?.name ?: "")
                put("terminatorWeapon", t.terminatorWeapon?.name ?: "")
                put("legionaryWeapon", t.legionaryWeapon?.name ?: "")
                put("chaosLordWeapons", JSONArray(t.chaosLordWeapons))
                put("chaosLordWeaponChoice", t.chaosLordWeaponChoice?.name ?: "")
                put("traitorSquadWeapon", t.traitorSquadWeapon?.name ?: "")
                put("traitorSergeantWeapon", t.traitorSergeantWeapon?.name ?: "")
                put("chaosBikerWeapon", t.chaosBikerWeapon?.name ?: "")
                put("mainWeaponHazardous", t.mainWeaponHazardous)
                put("mainHasSupercharge", t.mainHasSupercharge)
                put("mainSuperchargeStrength", t.mainSuperchargeStrength)
                put("mainSuperchargeArmorPen", t.mainSuperchargeArmorPen)
                put("mainSuperchargeDamage", t.mainSuperchargeDamage)
                put("mainSuperchargeHazardous", t.mainSuperchargeHazardous)
                put("pistolHazardous", t.pistolHazardous)
                put("pistolHasSupercharge", t.pistolHasSupercharge)
                put("pistolSuperchargeStrength", t.pistolSuperchargeStrength)
                put("pistolSuperchargeArmorPen", t.pistolSuperchargeArmorPen)
                put("pistolSuperchargeDamage", t.pistolSuperchargeDamage)
                put("pistolSuperchargeHazardous", t.pistolSuperchargeHazardous)
                t.auxMeleeProfile?.let { put("auxMeleeProfile", profileToJson(it)) }
                put("mainWeaponName", t.mainWeaponName)
                put("mainWeaponAssault", t.mainWeaponAssault)
                put("mainWeaponHeavy", t.mainWeaponHeavy)
                put("mainWeaponPistol", t.mainWeaponPistol)
                put("mainSustainedHits", t.mainSustainedHits)
                put("mainMelta", t.mainMelta)
                put("mainTwinLinked", t.mainTwinLinked)
                put("mainRapidFire", t.mainRapidFire)
                put("mainAntiFly", t.mainAntiFly)
                put("mainCleave", t.mainCleave)
                put("mainSustainedNonMonsterVehicle", t.mainSustainedNonMonsterVehicle)
                put("mainLethalHits", t.mainLethalHits)
                put("meleeWeaponName", t.meleeWeaponName)
                put("meleeAttacks", t.meleeAttacks)
                put("meleeWeaponSkill", t.meleeWeaponSkill)
                put("meleeStrength", t.meleeStrength)
                put("meleeArmorPen", t.meleeArmorPen)
                put("meleeDamage", t.meleeDamage)
                put("meleeSustainedHits", t.meleeSustainedHits)
                put("meleeTwinLinked", t.meleeTwinLinked)
                put("meleeAntiNonMonsterVehicle", t.meleeAntiNonMonsterVehicle)
                put("leadableIds", JSONArray(t.leadableIds))
                put("pistolAttacks", t.pistolAttacks)
                put("pistolDamage", t.pistolDamage)
                put("pistolStrength", t.pistolStrength)
                put("pistolArmorPen", t.pistolArmorPen)
                put("pistolRange", t.pistolRange)
                put("pistolCooldown", t.pistolCooldown)
                put("pistolSustainedHits", t.pistolSustainedHits)
                put("pistolIsPistol", t.pistolIsPistol)
                put("pistolMelta", t.pistolMelta)
                put("pistolTwinLinked", t.pistolTwinLinked)
                put("pistolRapidFire", t.pistolRapidFire)
                put("pistolAntiFly", t.pistolAntiFly)
                t.auxRangedProfile?.let { put("auxRangedProfile", profileToJson(it)) }
                t.auxRangedProfile2?.let { put("auxRangedProfile2", profileToJson(it)) }
                t.warriorMeleeProfile?.let { put("warriorMeleeProfile", profileToJson(it)) }
                t.warriorRangedProfile?.let { put("warriorRangedProfile", profileToJson(it)) }
                t.terminatorHammerProfile?.let { put("terminatorHammerProfile", profileToJson(it)) }
                t.terminatorClawsProfile?.let { put("terminatorClawsProfile", profileToJson(it)) }
                t.legionaryBoltgunProfile?.let { put("legionaryBoltgunProfile", profileToJson(it)) }
                t.legionaryChainswordProfile?.let { put("legionaryChainswordProfile", profileToJson(it)) }
            })
        }
        return arr.toString()
    }

    fun deserializeTemplates(json: String): Map<String, UnitTemplate> {
        val base = defaultTemplates.associateBy { it.id }.toMutableMap()
        if (json.isBlank()) return base
        return try {
            val arr = JSONArray(json)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val id = obj.optString("id")
                val existing = base[id] ?: continue
                val edition = obj.optInt("catalogEdition", 0)
                if (edition < CATALOG_EDITION) {
                    // Upgrade pre-11th-Edition saved configs cleanly to 11th Edition defaults
                    // while preserving valid weapon choice selections.
                    val isLegacyTerminator = id == "terminators" &&
                        !obj.has("terminatorWeapon") &&
                        (obj.optString("mainWeaponName") == "Lightning Claws & Thunder Hammer" || obj.optInt("range", 1) == 4)
                    val twStr = obj.optString("terminatorWeapon")
                    val tw = if (isLegacyTerminator) TerminatorWeaponChoice.THUNDER_HAMMER_SHIELD
                    else if (twStr.isNotBlank()) runCatching { TerminatorWeaponChoice.valueOf(twStr) }.getOrNull() ?: existing.terminatorWeapon
                    else existing.terminatorWeapon
                    val wcStr = obj.optString("weaponChoice")
                    val wc = if (wcStr.isNotBlank()) runCatching { WarriorWeaponChoice.valueOf(wcStr) }.getOrNull() ?: existing.weaponChoice else existing.weaponChoice
                    val lwStr = obj.optString("legionaryWeapon")
                    val lw = if (lwStr.isNotBlank()) runCatching { LegionaryWeaponChoice.valueOf(lwStr) }.getOrNull() ?: existing.legionaryWeapon else existing.legionaryWeapon
                    base[id] = if (id == "terminators" && tw == TerminatorWeaponChoice.LIGHTNING_CLAWS && existing.terminatorClawsProfile != null) {
                        val claws = existing.terminatorClawsProfile
                        existing.copy(
                            terminatorWeapon = tw,
                            woundsPerModel = 3,
                            attacksPerModel = claws.attacksPerModel,
                            weaponSkill = claws.skill,
                            strength = claws.strength,
                            armorPen = claws.armorPen,
                            damage = claws.damage,
                            mainWeaponName = claws.name,
                            mainSustainedHits = claws.sustainedHits,
                            mainTwinLinked = claws.twinLinked
                        )
                    } else if (id == "warriors" && wc == WarriorWeaponChoice.FLESHBORER && existing.warriorRangedProfile != null) {
                        val rngProf = existing.warriorRangedProfile
                        existing.copy(
                            weaponChoice = wc,
                            range = rngProf.range,
                            attacksPerModel = rngProf.attacksPerModel,
                            ballisticSkill = rngProf.skill,
                            strength = rngProf.strength,
                            armorPen = rngProf.armorPen,
                            damage = rngProf.damage,
                            mainWeaponName = rngProf.name,
                            mainWeaponAssault = rngProf.assault,
                            mainWeaponPistol = rngProf.pistol,
                            mainSustainedHits = rngProf.sustainedHits,
                            mainTwinLinked = rngProf.twinLinked
                        )
                    } else if (id == "legionaries" && lw == LegionaryWeaponChoice.CHAINSWORD) {
                        existing.resolveWeaponOption(LegionaryWeaponChoice.CHAINSWORD.name)
                    } else {
                        existing.copy(weaponChoice = wc, terminatorWeapon = tw, legionaryWeapon = lw)
                    }
                    continue
                }
                val wcStr = obj.optString("weaponChoice")
                val wc = if (wcStr.isNotBlank()) runCatching { WarriorWeaponChoice.valueOf(wcStr) }.getOrNull() else existing.weaponChoice
                val twStr = obj.optString("terminatorWeapon")
                val tw = if (twStr.isNotBlank()) runCatching { TerminatorWeaponChoice.valueOf(twStr) }.getOrNull() else existing.terminatorWeapon
                val lwStr = obj.optString("legionaryWeapon")
                val lw = if (lwStr.isNotBlank()) runCatching { LegionaryWeaponChoice.valueOf(lwStr) }.getOrNull() else existing.legionaryWeapon
                val clwStr = obj.optString("chaosLordWeaponChoice")
                val clw = if (clwStr.isNotBlank()) runCatching { ChaosLordWeaponChoice.valueOf(clwStr) }.getOrNull() else existing.chaosLordWeaponChoice
                val tswStr = obj.optString("traitorSquadWeapon")
                val tsw = if (tswStr.isNotBlank()) runCatching { com.example.model.TraitorSquadWeaponChoice.valueOf(tswStr) }.getOrNull() else existing.traitorSquadWeapon
                val tsgtStr = obj.optString("traitorSergeantWeapon")
                val tsgt = if (tsgtStr.isNotBlank()) runCatching { com.example.model.TraitorSergeantWeaponChoice.valueOf(tsgtStr) }.getOrNull() else existing.traitorSergeantWeapon
                val cbwStr = obj.optString("chaosBikerWeapon")
                val cbw = if (cbwStr.isNotBlank()) runCatching { ChaosBikerWeaponChoice.valueOf(cbwStr) }.getOrNull() else existing.chaosBikerWeapon
                val auxMelee = jsonToProfile(obj.optJSONObject("auxMeleeProfile"), existing.auxMeleeProfile)
                val isLegacyTerminator = id == "terminators" &&
                    !obj.has("terminatorWeapon") &&
                    (obj.optString("mainWeaponName") == "Lightning Claws & Thunder Hammer" || obj.optInt("range", 1) == 4)
                val isLegacyCombinedLegionary = id == "legionaries" && !obj.has("legionaryWeapon")
                val rawInv = if (obj.has("invulnSave")) obj.optInt("invulnSave", 0) else (existing.invulnSave ?: 0)
                val parsedInv = if (rawInv in 2..6) rawInv else null
                base[id] = existing.copy(
                    points = obj.optInt("points", existing.points),
                    squadSize = obj.optInt("squadSize", existing.squadSize).coerceIn(1, 20),
                    woundsPerModel = if (isLegacyTerminator) existing.woundsPerModel else obj.optInt("woundsPerModel", existing.woundsPerModel).coerceIn(1, 30),
                    toughness = obj.optInt("toughness", existing.toughness).coerceIn(1, 14),
                    save = obj.optInt("save", existing.save).coerceIn(2, 7),
                    invulnSave = parsedInv,
                    armorPen = if (isLegacyTerminator) existing.armorPen else obj.optInt("armorPen", existing.armorPen).coerceIn(0, 5),
                    moveCm = obj.optInt("moveCm", existing.moveCm).coerceIn(3, 45),
                    strength = if (isLegacyTerminator) existing.strength else obj.optInt("strength", existing.strength).coerceIn(1, 20),
                    damage = if (isLegacyTerminator) existing.damage else obj.optInt("damage", existing.damage).coerceIn(1, 500),
                    attacksPerModel = if (isLegacyTerminator) existing.attacksPerModel else obj.optInt("attacksPerModel", existing.attacksPerModel).coerceIn(1, 10),
                    range = if (isLegacyTerminator) existing.range else obj.optInt("range", existing.range).coerceIn(1, 12),
                    ballisticSkill = obj.optInt("ballisticSkill", existing.ballisticSkill).coerceIn(2, 6),
                    weaponSkill = obj.optInt("weaponSkill", existing.weaponSkill).coerceIn(2, 6),
                    leadership = obj.optInt("leadership", existing.leadership).coerceIn(4, 10),
                    objectiveControl = obj.optInt("objectiveControl", existing.objectiveControl).coerceIn(0, 8),
                    baseDiameterMm = obj.optInt("baseDiameterMm", existing.baseDiameterMm).coerceIn(25, 130),
                    isFly = obj.optBoolean("isFly", existing.isFly),
                    isHero = obj.optBoolean("isHero", existing.isHero),
                    feelNoPainTarget = if (obj.has("feelNoPainTarget")) {
                        obj.optInt("feelNoPainTarget", 0).takeIf { it in 2..6 }
                    } else existing.feelNoPainTarget,
                    skillCooldown = obj.optInt("skillCooldown", existing.skillCooldown).coerceIn(0, 8),
                    weaponChoice = wc,
                    terminatorWeapon = tw,
                    legionaryWeapon = lw,
                    chaosLordWeaponChoice = clw,
                    traitorSquadWeapon = tsw,
                    traitorSergeantWeapon = tsgt,
                    chaosBikerWeapon = cbw,
                    mainWeaponHazardous = obj.optBoolean("mainWeaponHazardous", existing.mainWeaponHazardous),
                    mainHasSupercharge = obj.optBoolean("mainHasSupercharge", existing.mainHasSupercharge),
                    mainSuperchargeStrength = obj.optInt("mainSuperchargeStrength", existing.mainSuperchargeStrength).coerceIn(0, 20),
                    mainSuperchargeArmorPen = obj.optInt("mainSuperchargeArmorPen", existing.mainSuperchargeArmorPen).coerceIn(0, 6),
                    mainSuperchargeDamage = obj.optInt("mainSuperchargeDamage", existing.mainSuperchargeDamage).coerceIn(0, 500),
                    mainSuperchargeHazardous = obj.optBoolean("mainSuperchargeHazardous", existing.mainSuperchargeHazardous),
                    pistolHazardous = obj.optBoolean("pistolHazardous", existing.pistolHazardous),
                    pistolHasSupercharge = obj.optBoolean("pistolHasSupercharge", existing.pistolHasSupercharge),
                    pistolSuperchargeStrength = obj.optInt("pistolSuperchargeStrength", existing.pistolSuperchargeStrength).coerceIn(0, 20),
                    pistolSuperchargeArmorPen = obj.optInt("pistolSuperchargeArmorPen", existing.pistolSuperchargeArmorPen).coerceIn(0, 6),
                    pistolSuperchargeDamage = obj.optInt("pistolSuperchargeDamage", existing.pistolSuperchargeDamage).coerceIn(0, 500),
                    pistolSuperchargeHazardous = obj.optBoolean("pistolSuperchargeHazardous", existing.pistolSuperchargeHazardous),
                    chaosLordWeapons = obj.optJSONArray("chaosLordWeapons")?.let { clArr ->
                        (0 until clArr.length()).mapNotNull { idx -> clArr.optString(idx).takeIf { it.isNotBlank() } }
                    } ?: existing.chaosLordWeapons,
                    auxMeleeProfile = auxMelee,
                    mainWeaponName = if (isLegacyTerminator) existing.mainWeaponName else obj.optString("mainWeaponName", existing.mainWeaponName).ifBlank { existing.mainWeaponName },
                    mainWeaponAssault = if (isLegacyTerminator) existing.mainWeaponAssault else if (obj.has("mainWeaponAssault")) obj.optBoolean("mainWeaponAssault", existing.mainWeaponAssault) else existing.mainWeaponAssault,
                    mainWeaponHeavy = obj.optBoolean("mainWeaponHeavy", existing.mainWeaponHeavy),
                    mainWeaponPistol = if (isLegacyTerminator) existing.mainWeaponPistol else if (obj.has("mainWeaponPistol")) obj.optBoolean("mainWeaponPistol", existing.mainWeaponPistol) else existing.mainWeaponPistol,
                    mainSustainedHits = obj.optInt("mainSustainedHits", existing.mainSustainedHits).coerceIn(0, 6),
                    mainMelta = obj.optInt("mainMelta", existing.mainMelta).coerceIn(0, 10),
                    mainTwinLinked = obj.optBoolean("mainTwinLinked", existing.mainTwinLinked),
                    mainRapidFire = obj.optInt("mainRapidFire", existing.mainRapidFire).coerceIn(0, 10),
                    mainAntiFly = obj.optInt("mainAntiFly", existing.mainAntiFly).coerceIn(0, 6),
                    mainCleave = obj.optInt("mainCleave", existing.mainCleave).coerceIn(0, 10),
                    mainSustainedNonMonsterVehicle = obj.optInt("mainSustainedNonMonsterVehicle", existing.mainSustainedNonMonsterVehicle).coerceIn(0, 6),
                    mainLethalHits = obj.optBoolean("mainLethalHits", existing.mainLethalHits),
                    meleeWeaponName = if (isLegacyCombinedLegionary) existing.meleeWeaponName else obj.optString("meleeWeaponName", existing.meleeWeaponName).ifBlank { existing.meleeWeaponName },
                    meleeAttacks = if (isLegacyCombinedLegionary) existing.meleeAttacks else obj.optInt("meleeAttacks", existing.meleeAttacks).coerceIn(0, 10),
                    meleeWeaponSkill = if (isLegacyCombinedLegionary) existing.meleeWeaponSkill else obj.optInt("meleeWeaponSkill", existing.meleeWeaponSkill).coerceIn(0, 6),
                    meleeStrength = if (isLegacyCombinedLegionary) existing.meleeStrength else obj.optInt("meleeStrength", existing.meleeStrength).coerceIn(1, 20),
                    meleeArmorPen = if (isLegacyCombinedLegionary) existing.meleeArmorPen else obj.optInt("meleeArmorPen", existing.meleeArmorPen).coerceIn(0, 5),
                    meleeDamage = if (isLegacyCombinedLegionary) existing.meleeDamage else obj.optInt("meleeDamage", existing.meleeDamage).coerceIn(1, 500),
                    meleeSustainedHits = if (isLegacyCombinedLegionary) existing.meleeSustainedHits else obj.optInt("meleeSustainedHits", existing.meleeSustainedHits).coerceIn(0, 6),
                    meleeTwinLinked = if (isLegacyCombinedLegionary) existing.meleeTwinLinked else obj.optBoolean("meleeTwinLinked", existing.meleeTwinLinked),
                    meleeAntiNonMonsterVehicle = obj.optInt("meleeAntiNonMonsterVehicle", existing.meleeAntiNonMonsterVehicle).coerceIn(0, 6),
                    leadableIds = obj.optJSONArray("leadableIds")?.let { lArr ->
                        (0 until lArr.length()).mapNotNull { idx -> lArr.optString(idx).takeIf { it.isNotBlank() } }
                    } ?: existing.leadableIds,
                    pistolAttacks = obj.optInt("pistolAttacks", existing.pistolAttacks).coerceIn(1, 10),
                    pistolDamage = obj.optInt("pistolDamage", existing.pistolDamage).coerceIn(0, 200),
                    pistolStrength = obj.optInt("pistolStrength", existing.pistolStrength).coerceIn(1, 20),
                    pistolArmorPen = obj.optInt("pistolArmorPen", existing.pistolArmorPen).coerceIn(0, 5),
                    pistolRange = obj.optInt("pistolRange", existing.pistolRange).coerceIn(1, 8),
                    pistolCooldown = obj.optInt("pistolCooldown", existing.pistolCooldown).coerceIn(1, 6),
                    pistolSustainedHits = obj.optInt("pistolSustainedHits", existing.pistolSustainedHits).coerceIn(0, 6),
                    pistolIsPistol = obj.optBoolean("pistolIsPistol", existing.pistolIsPistol),
                    pistolMelta = obj.optInt("pistolMelta", existing.pistolMelta).coerceIn(0, 10),
                    pistolTwinLinked = obj.optBoolean("pistolTwinLinked", existing.pistolTwinLinked),
                    pistolRapidFire = obj.optInt("pistolRapidFire", existing.pistolRapidFire).coerceIn(0, 10),
                    pistolAntiFly = obj.optInt("pistolAntiFly", existing.pistolAntiFly).coerceIn(0, 6),
                    auxRangedProfile = jsonToProfile(obj.optJSONObject("auxRangedProfile"), existing.auxRangedProfile),
                    auxRangedProfile2 = jsonToProfile(obj.optJSONObject("auxRangedProfile2"), existing.auxRangedProfile2),
                    warriorMeleeProfile = jsonToProfile(obj.optJSONObject("warriorMeleeProfile"), existing.warriorMeleeProfile),
                    warriorRangedProfile = jsonToProfile(obj.optJSONObject("warriorRangedProfile"), existing.warriorRangedProfile),
                    terminatorHammerProfile = jsonToProfile(obj.optJSONObject("terminatorHammerProfile"), existing.terminatorHammerProfile),
                    terminatorClawsProfile = jsonToProfile(obj.optJSONObject("terminatorClawsProfile"), existing.terminatorClawsProfile),
                    legionaryBoltgunProfile = jsonToProfile(obj.optJSONObject("legionaryBoltgunProfile"), existing.legionaryBoltgunProfile),
                    legionaryChainswordProfile = jsonToProfile(obj.optJSONObject("legionaryChainswordProfile"), existing.legionaryChainswordProfile)
                )
            }
            base
        } catch (_: Exception) {
            base
        }
    }

    fun serializeRoster(roster: List<RosterSlot>): String {
        val arr = JSONArray()
        roster.forEach { slot ->
            arr.put(JSONObject().apply {
                put("slotId", slot.slotId)
                put("templateId", slot.templateId)
                if (slot.weaponOption.isNotBlank()) {
                    put("weaponOption", slot.weaponOption)
                }
                slot.squadSizeOverride?.let { put("squadSizeOverride", it) }
            })
        }
        return arr.toString()
    }

    fun deserializeRoster(json: String, fallback: List<RosterSlot>): List<RosterSlot> {
        if (json.isBlank()) return fallback
        return try {
            val arr = JSONArray(json)
            val list = mutableListOf<RosterSlot>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val sqOverride = if (obj.has("squadSizeOverride")) {
                    obj.optInt("squadSizeOverride", 0).takeIf { it > 0 }
                } else null
                list.add(
                    RosterSlot(
                        slotId = obj.getString("slotId"),
                        templateId = obj.getString("templateId"),
                        weaponOption = obj.optString("weaponOption", ""),
                        squadSizeOverride = sqOverride
                    )
                )
            }
            list
        } catch (_: Exception) {
            fallback
        }
    }
}
