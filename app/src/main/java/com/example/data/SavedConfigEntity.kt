package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "saved_config")
data class SavedConfigEntity(
    @PrimaryKey val id: Int = 1,
    val playerFaction: String,
    val enemyFaction: String = "",
    val pointLimit: Int,
    val marineRosterJson: String,
    val blackLegionRosterJson: String = "",
    val xenosRosterJson: String,
    val p4RosterJson: String = "",
    val p2Enabled: Boolean = true,
    val p4Enabled: Boolean = true,
    val customTemplatesJson: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "battle_records")
data class BattleRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val winnerFaction: String,
    val playerFaction: String,
    val playerWon: Boolean,
    val rounds: Int,
    val playerKills: Int,
    val enemyKills: Int,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "saved_skirmish_battle")
data class SavedSkirmishBattleEntity(
    @PrimaryKey val id: Int = 1,
    val round: Int,
    val playerFaction: String,
    val enemyFaction: String = "",
    val activeFaction: String,
    val mapId: Long,
    val unitsJson: String,
    val reserveUnitsJson: String = "",
    val isDeploymentPhase: Boolean = false,
    val deploymentTurnPlayerId: String = "",
    val deploymentTurnPlayerName: String = "",
    val deploymentTeamIndex: Int = 0,
    val isCoopMode: Boolean = false,
    val coopTurnOrderJson: String = "",
    val coopTurnIndex: Int = 0,
    val activeCoopPlayerId: String = "",
    val activeCoopPlayerName: String = "",
    val selectedUnitUid: String = "",
    val selectedReserveUnitUid: String = "",
    val combatLogsJson: String = "",
    val templatesJson: String,
    val playerKills: Int,
    val enemyKills: Int,
    val marineModelsAlive: Int,
    val xenosModelsAlive: Int,
    val updatedAt: Long = System.currentTimeMillis()
)
