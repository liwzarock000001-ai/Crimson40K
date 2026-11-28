package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface GameDao {
    @Query("SELECT * FROM saved_config WHERE id = 1")
    fun observeConfig(): Flow<SavedConfigEntity?>

    @Query("SELECT * FROM saved_config WHERE id = 1")
    suspend fun getConfigOnce(): SavedConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveConfig(config: SavedConfigEntity)

    @Query("DELETE FROM saved_config")
    suspend fun clearConfig()

    @Query("SELECT * FROM battle_records ORDER BY timestamp DESC LIMIT 30")
    fun observeRecentBattles(): Flow<List<BattleRecordEntity>>

    @Query("SELECT * FROM battle_records ORDER BY timestamp DESC LIMIT 30")
    suspend fun getRecentBattlesOnce(): List<BattleRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBattleRecord(record: BattleRecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBattleRecords(records: List<BattleRecordEntity>)

    @Query("DELETE FROM battle_records")
    suspend fun clearBattleRecords()

    @Transaction
    suspend fun replaceBattleRecords(records: List<BattleRecordEntity>) {
        clearBattleRecords()
        if (records.isNotEmpty()) {
            insertBattleRecords(records)
        }
    }

    @Query("SELECT * FROM saved_skirmish_battle WHERE id = 1")
    fun observeSavedBattle(): Flow<SavedSkirmishBattleEntity?>

    @Query("SELECT * FROM saved_skirmish_battle WHERE id = 1")
    suspend fun getSavedBattleOnce(): SavedSkirmishBattleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSkirmishBattle(battle: SavedSkirmishBattleEntity)

    @Query("DELETE FROM saved_skirmish_battle")
    suspend fun clearSavedBattle()
}
