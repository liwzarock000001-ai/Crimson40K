package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [SavedConfigEntity::class, BattleRecordEntity::class, SavedSkirmishBattleEntity::class],
    version = 5,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun gameDao(): GameDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE saved_config ADD COLUMN p4RosterJson TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE saved_config ADD COLUMN p2Enabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE saved_config ADD COLUMN p4Enabled INTEGER NOT NULL DEFAULT 1")

                db.execSQL("ALTER TABLE saved_skirmish_battle ADD COLUMN enemyFaction TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE saved_skirmish_battle ADD COLUMN reserveUnitsJson TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE saved_skirmish_battle ADD COLUMN isDeploymentPhase INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE saved_skirmish_battle ADD COLUMN deploymentTurnPlayerId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE saved_skirmish_battle ADD COLUMN deploymentTurnPlayerName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE saved_skirmish_battle ADD COLUMN deploymentTeamIndex INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE saved_skirmish_battle ADD COLUMN isCoopMode INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE saved_skirmish_battle ADD COLUMN coopTurnOrderJson TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE saved_skirmish_battle ADD COLUMN coopTurnIndex INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE saved_skirmish_battle ADD COLUMN activeCoopPlayerId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE saved_skirmish_battle ADD COLUMN activeCoopPlayerName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE saved_skirmish_battle ADD COLUMN selectedUnitUid TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE saved_skirmish_battle ADD COLUMN selectedReserveUnitUid TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE saved_skirmish_battle ADD COLUMN combatLogsJson TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: runCatching {
                    Room.databaseBuilder(
                        context.applicationContext,
                        AppDatabase::class.java,
                        "crimson_sector.db"
                    )
                        .addMigrations(MIGRATION_4_5)
                        .build()
                }.getOrElse {
                    Room.inMemoryDatabaseBuilder(
                        context.applicationContext,
                        AppDatabase::class.java
                    )
                        .build()
                }.also { INSTANCE = it }
            }
        }
    }
}
