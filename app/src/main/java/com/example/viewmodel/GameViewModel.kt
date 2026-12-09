package com.example.viewmodel

import android.app.Application
import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.BattleRecordEntity
import com.example.data.GameRepository
import com.example.data.SavedConfigEntity
import com.example.data.SavedSkirmishBattleEntity
import com.example.engine.AiController
import com.example.engine.AiDecision
import com.example.engine.BattleStateSerializer
import com.example.engine.DefaultCatalog
import com.example.engine.MapGenerator
import com.example.engine.BackgroundMusicPlayer
import com.example.engine.SoundEffects
import com.example.engine.SoundType
import com.example.engine.TacticalRules
import com.example.model.AppScreen
import com.example.model.BattleSummary
import com.example.model.BattleUnit
import com.example.model.ChargePreview
import com.example.model.CombatLogEntry
import com.example.model.CoopNetworkRole
import com.example.model.CoopPlayer
import com.example.model.CoopRosterUnit
import com.example.model.CoopSlotMode
import com.example.model.CoopState
import com.example.model.DarkPactChoice
import com.example.model.DiceStepDetail
import com.example.model.Facing
import com.example.model.Faction
import com.example.model.FloatingTextVfx
import com.example.model.GridPos
import com.example.model.MovePreview
import com.example.model.OverheadDiceStep
import com.example.model.ProjectileVfx
import com.example.model.RosterSlot
import com.example.model.SectorMap
import com.example.model.SettingsState
import com.example.model.TargetPreview
import com.example.model.TerrainType
import com.example.model.TurnSplashData
import com.example.model.UnitArchetype
import com.example.model.UnitTemplate
import com.example.model.WeaponMode
import com.example.model.WorldPos
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import org.json.JSONObject
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.random.Random

@Immutable
data class SetupUiState(
    val playerFaction: Faction = Faction.MARINES,
    val enemyFaction: Faction = Faction.BLACK_LEGION,
    val pointLimit: Int = 2000,
    val templates: Map<String, UnitTemplate> = DefaultCatalog.defaultTemplates.associateBy { it.id },
    val p1Roster: List<RosterSlot> = DefaultCatalog.defaultMarineRoster(),
    val p2Roster: List<RosterSlot> = listOf(RosterSlot("p2_1", "intercessors")),
    val p3Roster: List<RosterSlot> = DefaultCatalog.defaultBlackLegionRoster(),
    val p4Roster: List<RosterSlot> = listOf(RosterSlot("p4_1", "legionaries")),
    val p2Enabled: Boolean = true,
    val p4Enabled: Boolean = true,
    val marineRoster: List<RosterSlot> = DefaultCatalog.defaultMarineRoster(),
    val blackLegionRoster: List<RosterSlot> = DefaultCatalog.defaultBlackLegionRoster(),
    val xenosRoster: List<RosterSlot> = DefaultCatalog.defaultXenosRoster(),
    val editingTemplateId: String? = null,
    val statusMessage: String? = null,
    val statusIsError: Boolean = false
) {
    fun rosterForPlayer(playerId: String): List<RosterSlot> = when (playerId) {
        "p1" -> if (p1Roster == DefaultCatalog.defaultMarineRoster() && marineRoster != DefaultCatalog.defaultMarineRoster()) marineRoster else p1Roster
        "p2" -> p2Roster
        "p3" -> if (p3Roster == DefaultCatalog.defaultBlackLegionRoster() && enemyFaction == Faction.XENOS && xenosRoster != DefaultCatalog.defaultXenosRoster()) xenosRoster else p3Roster
        "p4" -> p4Roster
        else -> p1Roster
    }
    fun pointsForPlayer(playerId: String): Int = rosterForPlayer(playerId).sumOf { slot ->
        val tpl = templates[slot.templateId] ?: return@sumOf 0
        tpl.pointsForSquadSize(slot.squadSizeOverride ?: tpl.startingSquadSize)
    }
    val team1Points: Int get() = pointsForPlayer("p1") + (if (p2Enabled) pointsForPlayer("p2") else 0)
    val team2Points: Int get() = pointsForPlayer("p3") + (if (p4Enabled) pointsForPlayer("p4") else 0)

    val validationWarning: String?
        get() {
            val team1Roster = rosterForPlayer("p1") + (if (p2Enabled) rosterForPlayer("p2") else emptyList())
            val team2Roster = rosterForPlayer("p3") + (if (p4Enabled) rosterForPlayer("p4") else emptyList())
            val team1Heroes = team1Roster.count {
                val t = templates[it.templateId]
                t != null && (t.isHero || t.archetype == UnitArchetype.CAPTAIN_TITUS || t.archetype == UnitArchetype.TITUS_BLACKSHIELD || t.id == "captain_titus" || t.id == "titus_blackshield")
            }
            val team2Heroes = team2Roster.count {
                val t = templates[it.templateId]
                t != null && (t.isHero || t.archetype == UnitArchetype.CAPTAIN_TITUS || t.archetype == UnitArchetype.TITUS_BLACKSHIELD || t.id == "captain_titus" || t.id == "titus_blackshield")
            }
            val team1ChaosSpawns = team1Roster.count {
                val t = templates[it.templateId]
                t != null && (t.archetype == UnitArchetype.CHAOS_SPAWN || t.id == "chaos_spawn")
            }
            val team2ChaosSpawns = team2Roster.count {
                val t = templates[it.templateId]
                t != null && (t.archetype == UnitArchetype.CHAOS_SPAWN || t.id == "chaos_spawn")
            }
            val team1PossessedChamps = team1Roster.count {
                val t = templates[it.templateId]
                t != null && (t.archetype == UnitArchetype.POSSESSED_CHAMPION || t.id == "possessed_champion")
            }
            val team2PossessedChamps = team2Roster.count {
                val t = templates[it.templateId]
                t != null && (t.archetype == UnitArchetype.POSSESSED_CHAMPION || t.id == "possessed_champion")
            }
            val team1ChaosLords = team1Roster.count {
                val t = templates[it.templateId]
                t != null && (t.archetype == UnitArchetype.CHAOS_LORD || t.id == "chaos_lord")
            }
            val team2ChaosLords = team2Roster.count {
                val t = templates[it.templateId]
                t != null && (t.archetype == UnitArchetype.CHAOS_LORD || t.id == "chaos_lord")
            }
            val team1InnerCircle = team1Roster.count {
                val t = templates[it.templateId]
                t != null && (t.archetype == UnitArchetype.INNER_CIRCLE_COMPANION || t.id == "inner_circle_companion")
            }
            val team2InnerCircle = team2Roster.count {
                val t = templates[it.templateId]
                t != null && (t.archetype == UnitArchetype.INNER_CIRCLE_COMPANION || t.id == "inner_circle_companion")
            }
            val team1DevCenturions = team1Roster.count {
                val t = templates[it.templateId]
                t != null && (t.archetype == UnitArchetype.DEVASTATOR_CENTURION || t.id == "devastator_centurion")
            }
            val team2DevCenturions = team2Roster.count {
                val t = templates[it.templateId]
                t != null && (t.archetype == UnitArchetype.DEVASTATOR_CENTURION || t.id == "devastator_centurion")
            }
            val team1InvaderAtvs = team1Roster.count {
                val t = templates[it.templateId]
                t != null && (t.archetype == UnitArchetype.INVADER_ATV || t.id == "invader_atvs")
            }
            val team2InvaderAtvs = team2Roster.count {
                val t = templates[it.templateId]
                t != null && (t.archetype == UnitArchetype.INVADER_ATV || t.id == "invader_atvs")
            }
            val team1Plaguebearers = team1Roster.count {
                val t = templates[it.templateId]
                t != null && (t.archetype == UnitArchetype.PLAGUEBEARER || t.id == "plaguebearers")
            }
            val team2Plaguebearers = team2Roster.count {
                val t = templates[it.templateId]
                t != null && (t.archetype == UnitArchetype.PLAGUEBEARER || t.id == "plaguebearers")
            }
            val team1Biovores = team1Roster.count {
                val t = templates[it.templateId]
                t != null && (t.archetype == UnitArchetype.BIOVORE || t.id == "biovores")
            }
            val team2Biovores = team2Roster.count {
                val t = templates[it.templateId]
                t != null && (t.archetype == UnitArchetype.BIOVORE || t.id == "biovores")
            }
            val team1ChaosBikers = team1Roster.count {
                val t = templates[it.templateId]
                t != null && (t.archetype == UnitArchetype.CHAOS_BIKER || t.id == "chaos_bikers")
            }
            val team2ChaosBikers = team2Roster.count {
                val t = templates[it.templateId]
                t != null && (t.archetype == UnitArchetype.CHAOS_BIKER || t.id == "chaos_bikers")
            }
            val team1BloodSlaughterers = team1Roster.count {
                val t = templates[it.templateId]
                t != null && (t.archetype == UnitArchetype.BLOOD_SLAUGHTERER || t.id == "blood_slaughterer")
            }
            val team2BloodSlaughterers = team2Roster.count {
                val t = templates[it.templateId]
                t != null && (t.archetype == UnitArchetype.BLOOD_SLAUGHTERER || t.id == "blood_slaughterer")
            }

            return when {
                playerFaction == enemyFaction -> "Team 1 and Team 2 must be different factions."
                team1Points == 0 -> "Team 1 requires at least 1 squad."
                team2Points == 0 -> "Team 2 requires at least 1 squad."
                team1Points > pointLimit -> "Team 1 points exceed $pointLimit pt limit."
                team2Points > pointLimit -> "Team 2 points exceed $pointLimit pt limit."
                team1Heroes > 1 -> "Team 1 can have at most 1 Hero (Epic Hero limit)."
                team2Heroes > 1 -> "Team 2 can have at most 1 Hero (Epic Hero limit)."
                team1ChaosSpawns > 2 -> "Team 1 can have at most 2 Chaos Spawn units."
                team2ChaosSpawns > 2 -> "Team 2 can have at most 2 Chaos Spawn units."
                team1PossessedChamps > 2 -> "Team 1 can have at most 2 Possessed Champion units."
                team2PossessedChamps > 2 -> "Team 2 can have at most 2 Possessed Champion units."
                team1ChaosLords > 2 -> "Team 1 can have at most 2 Chaos Lord units."
                team2ChaosLords > 2 -> "Team 2 can have at most 2 Chaos Lord units."
                team1InnerCircle > 3 -> "Team 1 can have at most 3 Inner Circle Companion units."
                team2InnerCircle > 3 -> "Team 2 can have at most 3 Inner Circle Companion units."
                team1DevCenturions > 3 -> "Team 1 can have at most 3 Devastator Centurion units."
                team2DevCenturions > 3 -> "Team 2 can have at most 3 Devastator Centurion units."
                team1InvaderAtvs > 3 -> "Team 1 can have at most 3 Invader ATV units."
                team2InvaderAtvs > 3 -> "Team 2 can have at most 3 Invader ATV units."
                team1Plaguebearers > 3 -> "Team 1 can have at most 3 Plaguebearers units."
                team2Plaguebearers > 3 -> "Team 2 can have at most 3 Plaguebearers units."
                team1Biovores > 3 -> "Team 1 can have at most 3 Biovores units."
                team2Biovores > 3 -> "Team 2 can have at most 3 Biovores units."
                team1ChaosBikers > 3 -> "Team 1 can have at most 3 Chaos Bikers units."
                team2ChaosBikers > 3 -> "Team 2 can have at most 3 Chaos Bikers units."
                team1BloodSlaughterers > 3 -> "Team 1 can have at most 3 Blood Slaughterer units."
                team2BloodSlaughterers > 3 -> "Team 2 can have at most 3 Blood Slaughterer units."
                else -> null
            }
        }
    val canDeploy: Boolean get() = validationWarning == null
}

@Immutable
data class BattleUiState(
    val active: Boolean = false,
    val round: Int = 1,
    val activeFaction: Faction = Faction.MARINES,
    val playerFaction: Faction = Faction.MARINES,
    val enemyFaction: Faction = Faction.XENOS,
    val map: SectorMap = SectorMap(1L, MapGenerator.generateSectorMap(1L)),
    val units: List<BattleUnit> = emptyList(),
    val selectedUnitUid: String? = null,
    val weaponMode: WeaponMode = WeaponMode.MAIN,
    val selectedDarkPact: DarkPactChoice = DarkPactChoice.NONE,
    val moveModeActive: Boolean = false,
    val cmStepChoice: Float = 3f,
    val movePreview: MovePreview? = null,
    val reachableTiles: Map<GridPos, Int> = emptyMap(),
    val moveParents: Map<GridPos, GridPos> = emptyMap(),
    val attackableUids: Set<String> = emptySet(),
    val targetPreview: TargetPreview? = null,
    val chargeModeActive: Boolean = false,
    val chargeableUids: Set<String> = emptySet(),
    val chargePreview: ChargePreview? = null,
    val projectiles: List<ProjectileVfx> = emptyList(),
    val floatingTexts: List<FloatingTextVfx> = emptyList(),
    val autoFocusCamera: Boolean = false,
    val focusGridPos: GridPos? = null,
    val centerTrigger: Int = 0,
    val soundEnabled: Boolean = true,
    val isAiThinking: Boolean = false,
    val isAnimating: Boolean = false,
    val turnSplash: TurnSplashData? = null,
    val summary: BattleSummary? = null,
    val unitCardCollapsed: Boolean = false,
    val playerKills: Int = 0,
    val enemyKills: Int = 0,
    val graphicsLevel: Int = 3,
    val screenBrightness: Float = 1.0f,
    val stepByStepDiceRoll: Boolean = true,
    val overheadDiceStep: OverheadDiceStep? = null,
    val isCoopMode: Boolean = false,
    val coopTurnOrder: List<CoopPlayer> = emptyList(),
    val coopTurnIndex: Int = 0,
    val activeCoopPlayerId: String? = null,
    val activeCoopPlayerName: String = "",
    val localControlledPlayerId: String? = null,
    val saveBannerMessage: String? = null,
    val isDeploymentPhase: Boolean = false,
    val reserveUnits: List<BattleUnit> = emptyList(),
    val selectedReserveUnitUid: String? = null,
    val deploymentTurnPlayerId: String? = null,
    val deploymentTurnPlayerName: String = "",
    val deploymentTeamIndex: Int = 0,
    val combatLogs: List<CombatLogEntry> = emptyList(),
    val syncRevision: Long = 0L
) {
    val isPlayerTurn: Boolean
        get() = !isAiThinking && summary == null && if (isDeploymentPhase) {
            if (!isCoopMode) {
                deploymentTeamIndex == 0
            } else {
                val active = deploymentTurnPlayerId ?: return false
                val localId = localControlledPlayerId ?: return false
                active == localId
            }
        } else if (!isCoopMode) {
            activeFaction == playerFaction
        } else {
            val active = activeCoopPlayerId ?: return false
            val localId = localControlledPlayerId ?: return false
            active == localId
        }

    fun canAcceptInput(isRemoteClientAction: Boolean = false): Boolean =
        !isAnimating && !isAiThinking && summary == null && (isRemoteClientAction || isPlayerTurn)

    val selectedUnit: BattleUnit? get() = units.firstOrNull { it.uid == selectedUnitUid && it.isAlive }
    val marineAliveModels: Int get() = units.filter { it.faction == Faction.MARINES && it.isAlive }.sumOf { it.aliveModels }
    val blackLegionAliveModels: Int get() = units.filter { it.faction == Faction.BLACK_LEGION && it.isAlive }.sumOf { it.aliveModels }
    val xenosAliveModels: Int get() = units.filter { it.faction == Faction.XENOS && it.isAlive }.sumOf { it.aliveModels }
    val resolvedEnemyFaction: Faction
        get() = if (isCoopMode) {
            enemyFaction
        } else {
            units.firstOrNull { it.faction != playerFaction }?.faction ?: enemyFaction
        }
    val playerAliveModels: Int
        get() = units.filter {
            it.isAlive && if (isCoopMode) it.effectiveTeam == 0 else it.faction == playerFaction
        }.sumOf { it.aliveModels }
    val enemyAliveModels: Int
        get() = units.filter {
            it.isAlive && if (isCoopMode) it.effectiveTeam == 1 else it.faction != playerFaction
        }.sumOf { it.aliveModels }

    fun canCommandUnit(unit: BattleUnit, isRemoteClientAction: Boolean = false): Boolean {
        if (!unit.isAlive || isDeploymentPhase) return false
        if (!isRemoteClientAction && !isPlayerTurn) return false
        return if (!isCoopMode) {
            unit.faction == playerFaction
        } else {
            unit.ownerPlayerId == activeCoopPlayerId
        }
    }
}

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences("crimson_settings", Context.MODE_PRIVATE)
    private val repository: GameRepository
    private val sound = SoundEffects(application)

    private val _setupState = MutableStateFlow(SetupUiState())
    val setupState: StateFlow<SetupUiState> = _setupState.asStateFlow()

    private val _battleState = MutableStateFlow(BattleUiState())
    val battleState: StateFlow<BattleUiState> = _battleState.asStateFlow()

    private val _currentScreen = MutableStateFlow(AppScreen.MAIN_MENU)
    val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

    private val _coopState = MutableStateFlow(CoopState())
    val coopState: StateFlow<CoopState> = _coopState.asStateFlow()

    private val _settingsState = MutableStateFlow(
        SettingsState(
            soundVolume = prefs.getFloat("sound_volume", 0.8f).coerceIn(0f, 1f),
            sfxEnabled = prefs.getBoolean("sfx_enabled", true),
            bgmVolume = prefs.getFloat("bgm_volume", 0.8f).coerceIn(0f, 1f),
            bgmEnabled = prefs.getBoolean("bgm_enabled", true),
            graphicsLevel = prefs.getInt("graphics_level", 3).coerceIn(1, 4),
            screenBrightness = prefs.getFloat("screen_brightness", 1.0f).coerceIn(0.5f, 1.5f),
            stepByStepDiceRoll = prefs.getBoolean("step_by_step_dice_roll", true)
        )
    )
    val settingsState: StateFlow<SettingsState> = _settingsState.asStateFlow()

    val savedConfig: StateFlow<SavedConfigEntity?>
    val savedSkirmishBattle: StateFlow<SavedSkirmishBattleEntity?>

    internal var overheadStepDurationMs: Long = 3000L
    private var nextIdCounter = 100L
    private var nextSyncRevision = 1L
    private var lastAppliedRemoteSyncRevision = 0L
    private var lastDeployTeam0Idx = -1
    private var lastDeployTeam1Idx = -1
    private var aiJob: Job? = null
    private var actionJob: Job? = null
    private var activeActionToken = 0L
    private var splashDismissJob: Job? = null
    private var saveBannerJob: Job? = null
    private var setupStatusJob: Job? = null

    private fun launchAction(block: suspend () -> Unit) {
        actionJob?.cancel()
        val token = ++activeActionToken
        actionJob = viewModelScope.launch {
            try {
                block()
            } finally {
                if (activeActionToken == token) {
                    var unlocked = false
                    _battleState.update { st ->
                        if (st.isAnimating) {
                            unlocked = true
                            recomputeSelectionOverlays(st.copy(isAnimating = false))
                        } else st
                    }
                    if (unlocked) {
                        syncCoopHostIfNeeded(_battleState.value)
                    }
                }
            }
        }
    }

    private data class PendingRemoteCoopAction(
        val senderPlayerId: String,
        val actionType: String,
        val unitUid: String?,
        val targetUid: String?,
        val wx: Float?,
        val wy: Float?,
        val cm: Float?,
        val mode: WeaponMode?,
        val left: Boolean?
    )

    private val remoteActionQueue = Channel<PendingRemoteCoopAction>(Channel.UNLIMITED)

    // Cloud Online Co-op bridge callbacks (wired in MainActivity only after Google Sign-In)
    var onlineLobbySyncPublisher: ((CoopState, Map<String, UnitTemplate>) -> Unit)? = null
    var onlineHostStatePublisher: ((BattleUiState, Map<String, UnitTemplate>) -> Unit)? = null
    var onlineClientActionSender: ((actionType: String, unitUid: String?, targetUid: String?, wx: Float?, wy: Float?, cm: Float?, mode: WeaponMode?, left: Boolean?) -> Unit)? = null

    init {
        val dao = AppDatabase.getInstance(application).gameDao()
        repository = GameRepository(dao)
        savedConfig = repository.savedConfig
            .catch { emit(null) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
        savedSkirmishBattle = repository.savedSkirmishBattle
            .catch { emit(null) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

        val initialSettings = _settingsState.value
        sound.enabled = initialSettings.sfxEnabled
        sound.volume = initialSettings.soundVolume
        BackgroundMusicPlayer.init(application)
        BackgroundMusicPlayer.setVolume(initialSettings.bgmVolume)
        BackgroundMusicPlayer.setEnabled(initialSettings.bgmEnabled)
        _battleState.update {
            it.copy(
                soundEnabled = initialSettings.sfxEnabled,
                graphicsLevel = initialSettings.graphicsLevel,
                screenBrightness = initialSettings.screenBrightness,
                stepByStepDiceRoll = initialSettings.stepByStepDiceRoll
            )
        }
        loadSavedSetup()

        viewModelScope.launch {
            for (cmd in remoteActionQueue) {
                val runningJob = actionJob
                if (runningJob?.isActive == true) {
                    runningJob.join()
                }
                if (_battleState.value.isAnimating && actionJob?.isActive != true) {
                    _battleState.update { st ->
                        if (st.isAnimating) recomputeSelectionOverlays(st.copy(isAnimating = false)) else st
                    }
                }
                executeRemoteCoopActionNow(
                    senderPlayerId = cmd.senderPlayerId,
                    actionType = cmd.actionType,
                    unitUid = cmd.unitUid,
                    targetUid = cmd.targetUid,
                    wx = cmd.wx,
                    wy = cmd.wy,
                    cm = cmd.cm,
                    mode = cmd.mode,
                    left = cmd.left
                )
            }
        }
    }

    fun setScreen(screen: AppScreen) {
        sound.play(SoundType.CLICK)
        if (_setupState.value.statusMessage != null) {
            setupStatusJob?.cancel()
            _setupState.update { it.copy(statusMessage = null, statusIsError = false) }
        }
        _currentScreen.value = screen
    }

    fun loadSavedSetupAndOpen() {
        sound.play(SoundType.CLICK)
        viewModelScope.launch {
            val saved = repository.getSavedConfigOnce()
            if (saved != null) {
                applySavedConfigToSetupState(saved, withLoadedMessage = true)
                scheduleSetupStatusAutoDismiss()
            }
            _currentScreen.value = AppScreen.SKIRMISH_SETUP
        }
    }

    fun saveSkirmishBattleToDatabase() {
        val state = _battleState.value
        if (!state.active || state.isCoopMode || state.summary != null) return
        sound.play(SoundType.CLICK)
        val templates = _setupState.value.templates
        saveBannerJob?.cancel()
        saveBannerJob = viewModelScope.launch {
            repository.saveSkirmishBattle(
                SavedSkirmishBattleEntity(
                    round = state.round,
                    playerFaction = state.playerFaction.name,
                    activeFaction = state.activeFaction.name,
                    mapId = state.map.id,
                    unitsJson = BattleStateSerializer.serializeUnits(state.units),
                    templatesJson = DefaultCatalog.serializeTemplates(templates),
                    playerKills = state.playerKills,
                    enemyKills = state.enemyKills,
                    marineModelsAlive = state.marineAliveModels,
                    xenosModelsAlive = state.xenosAliveModels
                )
            )
            _battleState.update { it.copy(saveBannerMessage = "SKIRMISH SAVED (ROUND ${state.round})") }
            delay(2200)
            _battleState.update { it.copy(saveBannerMessage = null) }
        }
    }

    fun loadSavedSkirmishBattle() {
        sound.play(SoundType.CLICK)
        viewModelScope.launch {
            val saved = repository.getSavedBattleOnce() ?: return@launch
            aiJob?.cancel()
            actionJob?.cancel()
            val templates = DefaultCatalog.deserializeTemplates(saved.templatesJson)
            val units = BattleStateSerializer.deserializeUnits(saved.unitsJson, templates)
            if (units.isEmpty()) return@launch
            val playerFaction = runCatching { Faction.valueOf(saved.playerFaction) }.getOrDefault(Faction.MARINES)
            val activeFaction = runCatching { Faction.valueOf(saved.activeFaction) }.getOrDefault(playerFaction)
            val normalizedUnits = units.map { u ->
                if (u.ownerPlayerId == "PLAYER") {
                    u.copy(ownerPlayerId = if (u.faction == playerFaction) "player" else "AI")
                } else u
            }
            val enemyFaction = normalizedUnits.firstOrNull { it.faction != playerFaction }?.faction
                ?: if (playerFaction == Faction.MARINES) Faction.XENOS else Faction.MARINES
            val rawMap = MapGenerator.generateSectorMap(saved.mapId)
            val map = SectorMap(saved.mapId, rawMap)
            val firstUnit = normalizedUnits.firstOrNull { it.faction == playerFaction && it.isAlive }
            val settings = _settingsState.value
            val playerModels = normalizedUnits.filter { it.faction == playerFaction && it.isAlive }.sumOf { it.aliveModels }
            val enemyModels = normalizedUnits.filter { it.faction != playerFaction && it.isAlive }.sumOf { it.aliveModels }

            val loadedState = BattleUiState(
                active = true,
                round = saved.round.coerceAtLeast(1),
                activeFaction = activeFaction,
                playerFaction = playerFaction,
                enemyFaction = enemyFaction,
                map = map,
                units = TacticalRules.applyAuras(normalizedUnits),
                selectedUnitUid = firstUnit?.uid,
                autoFocusCamera = true,
                focusGridPos = firstUnit?.pos,
                soundEnabled = settings.sfxEnabled,
                graphicsLevel = settings.graphicsLevel,
                screenBrightness = settings.screenBrightness,
                stepByStepDiceRoll = settings.stepByStepDiceRoll,
                playerKills = saved.playerKills,
                enemyKills = saved.enemyKills,
                isCoopMode = false,
                turnSplash = TurnSplashData(
                    round = saved.round,
                    activeFaction = activeFaction,
                    isPlayerTurn = activeFaction == playerFaction,
                    marineModelsAlive = normalizedUnits.filter { it.faction == Faction.MARINES && it.isAlive }.sumOf { it.aliveModels },
                    xenosModelsAlive = normalizedUnits.filter { it.faction == Faction.XENOS && it.isAlive }.sumOf { it.aliveModels },
                    playerKills = saved.playerKills,
                    playerLosses = saved.enemyKills,
                    commanderLabel = "SAVED SKIRMISH RESUMED",
                    playerFaction = playerFaction,
                    enemyFaction = enemyFaction,
                    playerModelsAlive = playerModels,
                    enemyModelsAlive = enemyModels
                )
            )
            _battleState.value = recomputeSelectionOverlays(loadedState)
            _currentScreen.value = AppScreen.SKIRMISH_BATTLE
            scheduleSplashAutoDismiss()
        }
    }

    // --- CO-OP ROOM GATEWAY, LOBBY & HOST AUTHORITY ACTIONS ---
    fun updateHostCommanderName(name: String) {
        _coopState.update { it.copy(hostCommanderName = name.take(20), lobbyError = null) }
    }

    fun updateJoinCommanderName(name: String) {
        _coopState.update { it.copy(joinCommanderName = name.take(20), lobbyError = null) }
    }

    fun updateJoinRoomCode(code: String) {
        _coopState.update { it.copy(joinRoomCodeInput = code.take(24), lobbyError = null) }
    }

    fun dismissCoopLobbyError() {
        _coopState.update { it.copy(lobbyError = null) }
    }

    fun enterOnlineRoom(roomCode: String, assignedSlot: String, isHost: Boolean) {
        sound.play(SoundType.CLICK)
        lastAppliedRemoteSyncRevision = 0L
        setupStatusJob?.cancel()
        _setupState.update { it.copy(statusMessage = null, statusIsError = false) }
        _coopState.update { st ->
            val updatedPlayers = if (isHost) {
                val hostName = st.hostCommanderName.trim().ifBlank { "Commander 1" }
                st.players.map { p ->
                    when (p.id) {
                        "p1" -> p.copy(name = hostName, slotMode = CoopSlotMode.HOST, connectedClient = true)
                        else -> p.copy(
                            slotMode = if (p.slotMode == CoopSlotMode.HOST) CoopSlotMode.LAN_CLIENT else p.slotMode,
                            connectedClient = false
                        )
                    }
                }
            } else {
                st.players
            }
            st.copy(
                inRoom = true,
                roomCode = roomCode,
                networkRole = if (isHost) CoopNetworkRole.LOCAL_OR_HOST else CoopNetworkRole.CLIENT,
                serverRunning = isHost,
                clientConnected = !isHost,
                localPlayerId = assignedSlot,
                selectedConfigPlayerId = if (isHost) "p1" else assignedSlot,
                lobbyError = null,
                players = updatedPlayers,
                networkStatus = if (isHost) "Cloud Room #$roomCode Live" else "Connected to Cloud Room #$roomCode"
            )
        }
    }

    fun applyOnlineRoomSnapshot(
        roomCode: String,
        hostName: String,
        players: List<CoopPlayer>,
        assignedUnits: List<CoopRosterUnit>,
        spawnAi: Boolean,
        status: String,
        customTemplates: Map<String, UnitTemplate>? = null,
        pointLimit: Int? = null,
        localSlotId: String? = null,
        isHost: Boolean? = null
    ) {
        if (status == "FINISHED") return
        if (_coopState.value.roomCode != roomCode) {
            lastAppliedRemoteSyncRevision = 0L
        }
        _coopState.update { current ->
            val resolvedIsHost = isHost ?: (current.networkRole == CoopNetworkRole.LOCAL_OR_HOST)
            val resolvedLocalId = localSlotId?.takeIf { it.isNotBlank() } ?: current.localPlayerId
            val resolvedPlayers = if (players.isNotEmpty()) players else current.players
            val joinedPeers = resolvedPlayers.count { !it.isHost && it.connectedClient }
            val nextStatusText = if (resolvedIsHost) {
                if (joinedPeers > 0) "Cloud Room #$roomCode • $joinedPeers online ally" else "Cloud Room #$roomCode Live"
            } else {
                "Cloud Room #$roomCode • $status"
            }
            current.copy(
                inRoom = true,
                roomCode = roomCode,
                networkRole = if (resolvedIsHost) CoopNetworkRole.LOCAL_OR_HOST else CoopNetworkRole.CLIENT,
                serverRunning = resolvedIsHost,
                clientConnected = !resolvedIsHost,
                localPlayerId = resolvedLocalId,
                hostCommanderName = hostName.ifBlank { current.hostCommanderName },
                players = resolvedPlayers,
                assignedUnits = assignedUnits,
                spawnAiEnemyIfSameFaction = spawnAi,
                pointLimit = (pointLimit ?: current.pointLimit).coerceIn(500, 5000),
                lobbyError = null,
                networkStatus = nextStatusText,
                remoteTemplates = customTemplates ?: current.remoteTemplates
            )
        }
    }

    fun leaveCoopRoom() {
        sound.play(SoundType.CLICK)
        resetOnlineCoopState()
    }

    fun resetOnlineCoopState(errorMessage: String? = null) {
        lastAppliedRemoteSyncRevision = 0L
        _coopState.update {
            it.copy(
                inRoom = false,
                networkRole = CoopNetworkRole.LOCAL_OR_HOST,
                serverRunning = false,
                clientConnected = false,
                localPlayerId = "p1",
                lobbyError = errorMessage,
                networkStatus = "Ready for long-distance Online Co-op",
                remoteTemplates = null
            )
        }
        if (_battleState.value.isCoopMode && _battleState.value.active) {
            aiJob?.cancel()
            actionJob?.cancel()
            splashDismissJob?.cancel()
            saveBannerJob?.cancel()
            _battleState.update { st -> st.copy(active = false, summary = null, isAiThinking = false, isAnimating = false, turnSplash = null) }
        }
    }

    private fun broadcastLobbyUpdate() {
        val st = _coopState.value
        if (st.inRoom) {
            onlineLobbySyncPublisher?.invoke(st, _setupState.value.templates)
        }
    }

    private fun canEditCoopSlotInLobby(coop: CoopState, playerId: String): Boolean {
        if (coop.networkRole == CoopNetworkRole.CLIENT) {
            return playerId == coop.localPlayerId
        }
        if (playerId == "p1") return true
        val slot = coop.players.firstOrNull { it.id == playerId } ?: return false
        return slot.slotMode == CoopSlotMode.AI_BOT
    }

    fun updateCoopPlayerFaction(playerId: String, faction: Faction) {
        val currentCoop = _coopState.value
        if (!canEditCoopSlotInLobby(currentCoop, playerId)) return
        sound.play(SoundType.CLICK)
        _coopState.update { state ->
            val currentPlayer = state.players.firstOrNull { it.id == playerId }
            val updated = state.players.map { p ->
                if (p.id == playerId) p.copy(faction = faction) else p
            }
            val updatedUnits = if (currentPlayer != null && currentPlayer.faction != faction) {
                val others = state.assignedUnits.filterNot { it.ownerPlayerId == playerId }
                val starterIds = when (faction) {
                    Faction.MARINES -> listOf("intercessors", "hellblasters")
                    Faction.BLACK_LEGION -> listOf("legionaries", "legionaries")
                    Faction.XENOS -> listOf("genestealers", "termagants")
                }
                val tplMap = if (currentCoop.networkRole == CoopNetworkRole.CLIENT) {
                    currentCoop.remoteTemplates ?: _setupState.value.templates
                } else {
                    _setupState.value.templates
                }
                val replacements = starterIds.map { tid ->
                    CoopRosterUnit("c_${nextIdCounter++}", playerId, tid, tplMap[tid]?.activeWeaponOptionKey().orEmpty())
                }
                others + replacements
            } else {
                state.assignedUnits
            }
            state.copy(players = updated, assignedUnits = updatedUnits, selectedConfigPlayerId = playerId, lobbyError = null)
        }
        broadcastLobbyUpdate()
    }

    fun cycleCoopPlayerSlotMode(playerId: String) {
        if (playerId == "p1") return // Host slot is always HOST
        if (_coopState.value.networkRole == CoopNetworkRole.CLIENT) return
        sound.play(SoundType.CLICK)
        _coopState.update { state ->
            val targetPlayer = state.players.firstOrNull { it.id == playerId } ?: return@update state
            if (targetPlayer.connectedClient) {
                return@update state.copy(lobbyError = "${targetPlayer.name} is currently connected to this slot.")
            }
            val nextMode = when (targetPlayer.slotMode) {
                CoopSlotMode.LAN_CLIENT -> CoopSlotMode.AI_BOT
                CoopSlotMode.AI_BOT -> CoopSlotMode.OFF
                CoopSlotMode.OFF -> CoopSlotMode.LAN_CLIENT
                CoopSlotMode.HOST -> CoopSlotMode.HOST
            }
            val defaultHumanName = when (playerId) {
                "p2" -> "Commander 2"
                "p3" -> "Commander 3"
                else -> "Commander 4"
            }
            val defaultAiName = when (playerId) {
                "p2" -> "AI Ally (P2)"
                "p3" -> "AI Vanguard (P3)"
                else -> "AI Ravager (P4)"
            }
            val nextName = when (nextMode) {
                CoopSlotMode.AI_BOT -> if (targetPlayer.name.startsWith("Commander") || targetPlayer.name.startsWith("AI")) defaultAiName else targetPlayer.name
                CoopSlotMode.LAN_CLIENT -> if (targetPlayer.name.startsWith("AI")) defaultHumanName else targetPlayer.name
                else -> targetPlayer.name
            }
            val updatedPlayers = state.players.map { p ->
                if (p.id != playerId) p
                else p.copy(slotMode = nextMode, name = nextName, connectedClient = false)
            }
            // Ensure an AI_BOT slot has starter squads if empty so it deploys right away
            val hasUnits = state.assignedUnits.any { it.ownerPlayerId == playerId }
            val updatedUnits = if (nextMode == CoopSlotMode.AI_BOT && !hasUnits) {
                val starterIds = when (targetPlayer.faction) {
                    Faction.MARINES -> listOf("intercessors", "hellblasters")
                    Faction.BLACK_LEGION -> listOf("legionaries", "legionaries")
                    Faction.XENOS -> listOf("genestealers", "termagants")
                }
                state.assignedUnits + starterIds.map { tid ->
                    CoopRosterUnit("c_${nextIdCounter++}", playerId, tid, _setupState.value.templates[tid]?.activeWeaponOptionKey().orEmpty())
                }
            } else {
                state.assignedUnits
            }
            state.copy(players = updatedPlayers, assignedUnits = updatedUnits, lobbyError = null)
        }
        broadcastLobbyUpdate()
    }

    fun updateCoopPlayerName(playerId: String, name: String) {
        val currentCoop = _coopState.value
        if (!canEditCoopSlotInLobby(currentCoop, playerId)) return
        _coopState.update { state ->
            val updated = state.players.map { p ->
                if (p.id == playerId) p.copy(name = name.take(22)) else p
            }
            state.copy(players = updated, lobbyError = null)
        }
        broadcastLobbyUpdate()
    }

    fun selectCoopConfigPlayer(playerId: String) {
        sound.play(SoundType.CLICK)
        _coopState.update { it.copy(selectedConfigPlayerId = playerId, lobbyError = null) }
    }

    fun setCoopPointLimit(points: Int) {
        if (_coopState.value.networkRole == CoopNetworkRole.CLIENT) return
        sound.play(SoundType.CLICK)
        _coopState.update {
            it.copy(pointLimit = points.coerceIn(500, 5000), lobbyError = null)
        }
        broadcastLobbyUpdate()
    }

    fun addCoopUnitForPlayer(playerId: String, templateId: String) {
        val current = _coopState.value
        if (!canEditCoopSlotInLobby(current, playerId)) return
        val templates = if (current.networkRole == CoopNetworkRole.CLIENT) {
            current.remoteTemplates ?: _setupState.value.templates
        } else {
            _setupState.value.templates
        }
        val unitTpl = templates[templateId]
        if (isHeroTemplate(unitTpl)) {
            val hasHero = current.assignedUnits.any { u ->
                u.ownerPlayerId == playerId && isHeroTemplate(templates[u.templateId])
            }
            if (hasHero) {
                sound.play(SoundType.CLICK)
                _coopState.update {
                    it.copy(lobbyError = "Maximum 1 Hero (${unitTpl?.name ?: "Captain Titus"}) allowed per army.")
                }
                return
            }
        }
        if (isChaosSpawnTemplate(unitTpl)) {
            val spawnCount = current.assignedUnits.count { u ->
                u.ownerPlayerId == playerId && isChaosSpawnTemplate(templates[u.templateId])
            }
            if (spawnCount >= 2) {
                sound.play(SoundType.CLICK)
                _coopState.update {
                    it.copy(lobbyError = "Maximum 2 Chaos Spawn units allowed per army.")
                }
                return
            }
        }
        if (isPossessedChampionTemplate(unitTpl)) {
            val champCount = current.assignedUnits.count { u ->
                u.ownerPlayerId == playerId && isPossessedChampionTemplate(templates[u.templateId])
            }
            if (champCount >= 2) {
                sound.play(SoundType.CLICK)
                _coopState.update {
                    it.copy(lobbyError = "Maximum 2 Possessed Champion units allowed per army.")
                }
                return
            }
        }
        if (isChaosLordTemplate(unitTpl)) {
            val lordCount = current.assignedUnits.count { u ->
                u.ownerPlayerId == playerId && isChaosLordTemplate(templates[u.templateId])
            }
            if (lordCount >= 2) {
                sound.play(SoundType.CLICK)
                _coopState.update {
                    it.copy(lobbyError = "Maximum 2 Chaos Lord units allowed per army.")
                }
                return
            }
        }
        if (isInnerCircleTemplate(unitTpl)) {
            val icCount = current.assignedUnits.count { u ->
                u.ownerPlayerId == playerId && isInnerCircleTemplate(templates[u.templateId])
            }
            if (icCount >= 3) {
                sound.play(SoundType.CLICK)
                _coopState.update {
                    it.copy(lobbyError = "Maximum 3 Inner Circle Companion units allowed per army.")
                }
                return
            }
        }
        if (isDevastatorCenturionTemplate(unitTpl)) {
            val centCount = current.assignedUnits.count { u ->
                u.ownerPlayerId == playerId && isDevastatorCenturionTemplate(templates[u.templateId])
            }
            if (centCount >= 3) {
                sound.play(SoundType.CLICK)
                _coopState.update {
                    it.copy(lobbyError = "Maximum 3 Devastator Centurion units allowed per army.")
                }
                return
            }
        }
        if (isInvaderAtvTemplate(unitTpl)) {
            val atvCount = current.assignedUnits.count { u ->
                u.ownerPlayerId == playerId && isInvaderAtvTemplate(templates[u.templateId])
            }
            if (atvCount >= 3) {
                sound.play(SoundType.CLICK)
                _coopState.update {
                    it.copy(lobbyError = "Maximum 3 Invader ATV units allowed per army.")
                }
                return
            }
        }
        if (isPlaguebearerTemplate(unitTpl)) {
            val plagueCount = current.assignedUnits.count { u ->
                u.ownerPlayerId == playerId && isPlaguebearerTemplate(templates[u.templateId])
            }
            if (plagueCount >= 3) {
                sound.play(SoundType.CLICK)
                _coopState.update {
                    it.copy(lobbyError = "Maximum 3 Plaguebearers units allowed per army.")
                }
                return
            }
        }
        if (isChaosBikerTemplate(unitTpl)) {
            val bikerCount = current.assignedUnits.count { u ->
                u.ownerPlayerId == playerId && isChaosBikerTemplate(templates[u.templateId])
            }
            if (bikerCount >= 3) {
                sound.play(SoundType.CLICK)
                _coopState.update {
                    it.copy(lobbyError = "Maximum 3 Chaos Bikers units allowed per army.")
                }
                return
            }
        }
        if (isBloodSlaughtererTemplate(unitTpl)) {
            val bsCount = current.assignedUnits.count { u ->
                u.ownerPlayerId == playerId && isBloodSlaughtererTemplate(templates[u.templateId])
            }
            if (bsCount >= 3) {
                sound.play(SoundType.CLICK)
                _coopState.update {
                    it.copy(lobbyError = "Maximum 3 Blood Slaughterer units allowed per army.")
                }
                return
            }
        }
        val unitCost = unitTpl?.startingPoints ?: 0
        val currentUsed = current.assignedUnits
            .filter { it.ownerPlayerId == playerId }
            .sumOf { u ->
                val t = templates[u.templateId] ?: return@sumOf 0
                t.pointsForSquadSize(u.squadSizeOverride ?: t.startingSquadSize)
            }
        if (currentUsed + unitCost > current.pointLimit) {
            sound.play(SoundType.CLICK)
            val remaining = (current.pointLimit - currentUsed).coerceAtLeast(0)
            val name = unitTpl?.name ?: templateId
            _coopState.update {
                it.copy(lobbyError = "Cannot add $name ($unitCost PT): only $remaining / ${current.pointLimit} PT left")
            }
            return
        }
        sound.play(SoundType.CLICK)
        val entry = CoopRosterUnit("c_${nextIdCounter++}", playerId, templateId, unitTpl?.activeWeaponOptionKey().orEmpty())
        _coopState.update { it.copy(assignedUnits = it.assignedUnits + entry, lobbyError = null) }
        broadcastLobbyUpdate()
    }

    fun setCoopUnitWeapon(entryId: String, weaponOption: String) {
        val current = _coopState.value
        val targetUnit = current.assignedUnits.firstOrNull { it.entryId == entryId } ?: return
        if (!canEditCoopSlotInLobby(current, targetUnit.ownerPlayerId)) return
        sound.play(SoundType.CLICK)
        _coopState.update { st ->
            st.copy(
                assignedUnits = st.assignedUnits.map { u ->
                    if (u.entryId == entryId) u.copy(weaponOption = weaponOption) else u
                },
                lobbyError = null
            )
        }
        broadcastLobbyUpdate()
    }

    fun setCoopUnitSquadSize(entryId: String, models: Int) {
        val current = _coopState.value
        val targetUnit = current.assignedUnits.firstOrNull { it.entryId == entryId } ?: return
        if (!canEditCoopSlotInLobby(current, targetUnit.ownerPlayerId)) return
        val templates = if (current.networkRole == CoopNetworkRole.CLIENT) {
            current.remoteTemplates ?: _setupState.value.templates
        } else {
            _setupState.value.templates
        }
        val tpl = templates[targetUnit.templateId] ?: return
        if (!tpl.supportsReinforcedSquad) return
        val clamped = models.coerceIn(tpl.startingSquadSize, tpl.maxSquadSize)
        val newCost = tpl.pointsForSquadSize(clamped)
        val otherUsed = current.assignedUnits
            .filter { it.ownerPlayerId == targetUnit.ownerPlayerId && it.entryId != entryId }
            .sumOf { u ->
                val t = templates[u.templateId] ?: return@sumOf 0
                t.pointsForSquadSize(u.squadSizeOverride ?: t.startingSquadSize)
            }
        if (otherUsed + newCost > current.pointLimit) {
            sound.play(SoundType.CLICK)
            _coopState.update {
                it.copy(lobbyError = "Cannot reinforce ${tpl.name} to $clamped models ($newCost PT): exceeds ${current.pointLimit} PT limit.")
            }
            return
        }
        sound.play(SoundType.CLICK)
        val normalizedOverride = if (clamped == tpl.startingSquadSize) null else clamped
        _coopState.update { st ->
            st.copy(
                assignedUnits = st.assignedUnits.map { u ->
                    if (u.entryId == entryId) u.copy(squadSizeOverride = normalizedOverride) else u
                },
                lobbyError = null
            )
        }
        broadcastLobbyUpdate()
    }

    fun removeCoopUnit(entryId: String) {
        val current = _coopState.value
        val targetUnit = current.assignedUnits.firstOrNull { it.entryId == entryId }
        if (targetUnit != null && !canEditCoopSlotInLobby(current, targetUnit.ownerPlayerId)) return
        sound.play(SoundType.CLICK)
        _coopState.update {
            it.copy(assignedUnits = it.assignedUnits.filterNot { u -> u.entryId == entryId }, lobbyError = null)
        }
        broadcastLobbyUpdate()
    }

    fun toggleCoopAiOpposition() {
        if (_coopState.value.networkRole == CoopNetworkRole.CLIENT) return
        sound.play(SoundType.CLICK)
        _coopState.update { it.copy(spawnAiEnemyIfSameFaction = !it.spawnAiEnemyIfSameFaction, lobbyError = null) }
        broadcastLobbyUpdate()
    }

    fun updateCoopJoinIp(ip: String) {
        _coopState.update { it.copy(joinIpInput = ip, lobbyError = null) }
    }

    fun selectLocalClientPlayerId(playerId: String) {
        sound.play(SoundType.CLICK)
        _coopState.update { it.copy(localPlayerId = playerId, lobbyError = null) }
    }

    fun startCoopMatch() {
        val coop = _coopState.value
        if (coop.networkRole == CoopNetworkRole.CLIENT) return
        val activePlayers = coop.players.filter { p ->
            p.slotMode == CoopSlotMode.HOST ||
                p.slotMode == CoopSlotMode.AI_BOT ||
                (p.slotMode == CoopSlotMode.LAN_CLIENT && p.connectedClient)
        }
        if (activePlayers.isEmpty()) return
        val templates = _setupState.value.templates
        val overPlayer = activePlayers.firstOrNull { p ->
            val pPts = coop.assignedUnits
                .filter { it.ownerPlayerId == p.id }
                .sumOf { u ->
                    val t = templates[u.templateId] ?: return@sumOf 0
                    t.pointsForSquadSize(u.squadSizeOverride ?: t.startingSquadSize)
                }
            pPts > coop.pointLimit
        }
        if (overPlayer != null) {
            _coopState.update {
                it.copy(lobbyError = "${overPlayer.name} exceeds ${coop.pointLimit} PT limit! Remove squads or raise limit.")
            }
            return
        }
        val overHeroPlayer = activePlayers.firstOrNull { p ->
            coop.assignedUnits.count { it.ownerPlayerId == p.id && isHeroTemplate(templates[it.templateId]) } > 1
        }
        if (overHeroPlayer != null) {
            _coopState.update {
                it.copy(lobbyError = "${overHeroPlayer.name} has more than 1 Hero. Maximum 1 Hero per army.")
            }
            return
        }
        val overSpawnPlayer = activePlayers.firstOrNull { p ->
            coop.assignedUnits.count { it.ownerPlayerId == p.id && isChaosSpawnTemplate(templates[it.templateId]) } > 2
        }
        if (overSpawnPlayer != null) {
            _coopState.update {
                it.copy(lobbyError = "${overSpawnPlayer.name} has more than 2 Chaos Spawn units. Maximum 2 per army.")
            }
            return
        }
        val overChampPlayer = activePlayers.firstOrNull { p ->
            coop.assignedUnits.count { it.ownerPlayerId == p.id && isPossessedChampionTemplate(templates[it.templateId]) } > 2
        }
        if (overChampPlayer != null) {
            _coopState.update {
                it.copy(lobbyError = "${overChampPlayer.name} has more than 2 Possessed Champion units. Maximum 2 per army.")
            }
            return
        }
        val overLordPlayer = activePlayers.firstOrNull { p ->
            coop.assignedUnits.count { it.ownerPlayerId == p.id && isChaosLordTemplate(templates[it.templateId]) } > 2
        }
        if (overLordPlayer != null) {
            _coopState.update {
                it.copy(lobbyError = "${overLordPlayer.name} has more than 2 Chaos Lord units. Maximum 2 per army.")
            }
            return
        }
        val overInnerCirclePlayer = activePlayers.firstOrNull { p ->
            coop.assignedUnits.count { it.ownerPlayerId == p.id && isInnerCircleTemplate(templates[it.templateId]) } > 3
        }
        if (overInnerCirclePlayer != null) {
            _coopState.update {
                it.copy(lobbyError = "${overInnerCirclePlayer.name} has more than 3 Inner Circle Companion units. Maximum 3 per army.")
            }
            return
        }
        val overDevCenturionPlayer = activePlayers.firstOrNull { p ->
            coop.assignedUnits.count { it.ownerPlayerId == p.id && isDevastatorCenturionTemplate(templates[it.templateId]) } > 3
        }
        if (overDevCenturionPlayer != null) {
            _coopState.update {
                it.copy(lobbyError = "${overDevCenturionPlayer.name} has more than 3 Devastator Centurion units. Maximum 3 per army.")
            }
            return
        }
        val overInvaderAtvPlayer = activePlayers.firstOrNull { p ->
            coop.assignedUnits.count { it.ownerPlayerId == p.id && isInvaderAtvTemplate(templates[it.templateId]) } > 3
        }
        if (overInvaderAtvPlayer != null) {
            _coopState.update {
                it.copy(lobbyError = "${overInvaderAtvPlayer.name} has more than 3 Invader ATV units. Maximum 3 per army.")
            }
            return
        }
        val overPlaguebearerPlayer = activePlayers.firstOrNull { p ->
            coop.assignedUnits.count { it.ownerPlayerId == p.id && isPlaguebearerTemplate(templates[it.templateId]) } > 3
        }
        if (overPlaguebearerPlayer != null) {
            _coopState.update {
                it.copy(lobbyError = "${overPlaguebearerPlayer.name} has more than 3 Plaguebearers units. Maximum 3 per army.")
            }
            return
        }
        val overChaosBikerPlayer = activePlayers.firstOrNull { p ->
            coop.assignedUnits.count { it.ownerPlayerId == p.id && isChaosBikerTemplate(templates[it.templateId]) } > 3
        }
        if (overChaosBikerPlayer != null) {
            _coopState.update {
                it.copy(lobbyError = "${overChaosBikerPlayer.name} has more than 3 Chaos Bikers units. Maximum 3 per army.")
            }
            return
        }
        val overBloodSlaughtererPlayer = activePlayers.firstOrNull { p ->
            coop.assignedUnits.count { it.ownerPlayerId == p.id && isBloodSlaughtererTemplate(templates[it.templateId]) } > 3
        }
        if (overBloodSlaughtererPlayer != null) {
            _coopState.update {
                it.copy(lobbyError = "${overBloodSlaughtererPlayer.name} has more than 3 Blood Slaughterer units. Maximum 3 per army.")
            }
            return
        }
        val team0HasUnits = activePlayers.any { it.id in listOf("p1", "p2") && coop.assignedUnits.any { u -> u.ownerPlayerId == it.id } }
        if (!team0HasUnits) {
            _coopState.update {
                it.copy(lobbyError = "Team 1 needs at least 1 squad before starting.")
            }
            return
        }
        val team1HasUnitsCheck = activePlayers.any { it.id in listOf("p3", "p4") && coop.assignedUnits.any { u -> u.ownerPlayerId == it.id } }
        if (!team1HasUnitsCheck && !coop.spawnAiEnemyIfSameFaction) {
            _coopState.update {
                it.copy(lobbyError = "Team 2 needs an AI Bot, joined player, or AI Opposition enabled.")
            }
            return
        }

        _coopState.update { it.copy(lobbyError = null) }
        aiJob?.cancel()
        actionJob?.cancel()
        sound.play(SoundType.TURN_HORN)

        val mapId = System.currentTimeMillis()
        val rawMap = MapGenerator.generateSectorMap(mapId)
        val map = SectorMap(mapId, rawMap)
        val reserveUnits = mutableListOf<BattleUnit>()

        for (player in activePlayers) {
            val playerSlots = coop.assignedUnits.filter { it.ownerPlayerId == player.id }
            val teamIndex = if (player.id in listOf("p1", "p2")) 0 else 1
            val facing = if (teamIndex == 0) Facing.EAST else Facing.WEST
            for (slot in playerSlots) {
                val baseTpl = templates[slot.templateId] ?: continue
                val tpl = baseTpl.resolveForSlot(slot.weaponOption, slot.squadSizeOverride)
                val heroFlag = isHeroTemplate(tpl)
                reserveUnits.add(
                    BattleUnit(
                        uid = "COOP_${player.id}_${nextIdCounter++}",
                        template = tpl,
                        faction = player.faction,
                        x = -1,
                        y = -1,
                        facing = facing,
                        totalWounds = tpl.maxTotalWounds,
                        maxTotalWounds = tpl.maxTotalWounds,
                        moveCmLeft = tpl.moveCm.toFloat(),
                        worldX = -1f,
                        worldY = -1f,
                        facingDeg = facing.yawDegrees(),
                        ownerPlayerId = player.id,
                        ownerPlayerName = player.name,
                        isHero = heroFlag,
                        hasFeelNoPain = heroFlag || tpl.feelNoPainTarget != null
                    )
                )
            }
        }

        val team1HasUnits = activePlayers.any { it.id in listOf("p3", "p4") && coop.assignedUnits.any { u -> u.ownerPlayerId == it.id } }
        val team0PrimaryFaction = activePlayers.firstOrNull { p ->
            p.id in listOf("p1", "p2") && coop.assignedUnits.any { u -> u.ownerPlayerId == p.id }
        }?.faction ?: Faction.MARINES
        if (!team1HasUnits && coop.spawnAiEnemyIfSameFaction) {
            val aiFaction = when (team0PrimaryFaction) {
                Faction.MARINES -> Faction.XENOS
                Faction.BLACK_LEGION, Faction.XENOS -> Faction.MARINES
            }
            val aiTemplateIds = when (aiFaction) {
                Faction.XENOS -> listOf("carnifex", "genestealers", "von_ryans_leaper", "termagants", "hormagaunts")
                Faction.BLACK_LEGION -> listOf("legionaries", "legionaries", "legionaries")
                Faction.MARINES -> listOf("captain", "dreadnought", "terminators", "bladeguard_veterans", "hellblasters", "intercessors", "assault_intercessors", "death_company_assault_intercessor")
            }
            for (tid in aiTemplateIds) {
                val tpl = templates[tid] ?: continue
                val heroFlag = isHeroTemplate(tpl)
                reserveUnits.add(
                    BattleUnit(
                        uid = "COOP_AI_${nextIdCounter++}",
                        template = tpl,
                        faction = tpl.faction,
                        x = -1,
                        y = -1,
                        facing = Facing.WEST,
                        totalWounds = tpl.maxTotalWounds,
                        maxTotalWounds = tpl.maxTotalWounds,
                        moveCmLeft = tpl.moveCm.toFloat(),
                        worldX = -1f,
                        worldY = -1f,
                        facingDeg = Facing.WEST.yawDegrees(),
                        ownerPlayerId = "AI",
                        ownerPlayerName = "AI Command",
                        isHero = heroFlag,
                        hasFeelNoPain = heroFlag || tpl.feelNoPainTarget != null
                    )
                )
            }
        }

        if (reserveUnits.isEmpty()) return

        val firstPlayer = activePlayers.firstOrNull { p ->
            reserveUnits.any { it.ownerPlayerId == p.id }
        } ?: activePlayers.first()
        val firstPlayerIndex = activePlayers.indexOf(firstPlayer).coerceAtLeast(0)
        val firstReserve = reserveUnits.firstOrNull { it.ownerPlayerId == firstPlayer.id }
        val settings = _settingsState.value
        val localControlId = if (coop.networkRole == CoopNetworkRole.CLIENT) {
            coop.localPlayerId
        } else {
            "p1"
        }

        val firstTeamIndex = if (firstPlayer.id in listOf("p1", "p2")) 0 else 1
        lastDeployTeam0Idx = if (firstTeamIndex == 0) 0 else -1
        lastDeployTeam1Idx = if (firstTeamIndex == 1) 0 else -1

        val team1PrimaryFaction = reserveUnits.firstOrNull { it.effectiveTeam == 1 }?.faction ?: Faction.XENOS
        val initialState = BattleUiState(
            active = true,
            round = 1,
            activeFaction = firstPlayer.faction,
            playerFaction = team0PrimaryFaction,
            enemyFaction = team1PrimaryFaction,
            map = map,
            units = emptyList(),
            reserveUnits = reserveUnits,
            selectedReserveUnitUid = firstReserve?.uid,
            isDeploymentPhase = true,
            deploymentTurnPlayerId = firstPlayer.id,
            deploymentTurnPlayerName = firstPlayer.name,
            deploymentTeamIndex = firstTeamIndex,
            selectedUnitUid = null,
            autoFocusCamera = true,
            focusGridPos = GridPos(
                if (firstTeamIndex == 0) MapGenerator.DEPLOY_COLS / 2 else MapGenerator.GRID_W - 1 - MapGenerator.DEPLOY_COLS / 2,
                MapGenerator.GRID_H / 2
            ),
            soundEnabled = settings.sfxEnabled,
            graphicsLevel = settings.graphicsLevel,
            screenBrightness = settings.screenBrightness,
            stepByStepDiceRoll = settings.stepByStepDiceRoll,
            isCoopMode = true,
            coopTurnOrder = activePlayers,
            coopTurnIndex = firstPlayerIndex,
            activeCoopPlayerId = firstPlayer.id,
            activeCoopPlayerName = firstPlayer.name,
            localControlledPlayerId = localControlId,
            turnSplash = buildCoopTurnSplash(
                round = 0,
                activeFaction = firstPlayer.faction,
                isPlayerTurn = firstPlayer.id == localControlId && !firstPlayer.isAi,
                units = reserveUnits,
                playerFaction = team0PrimaryFaction,
                enemyFaction = team1PrimaryFaction,
                playerKills = 0,
                enemyKills = 0,
                commanderLabel = "DEPLOYMENT: ${firstPlayer.name.uppercase()}"
            )
        )
        val afterLeadingAi = resolveAiDeploymentTurns(initialState)
        val readyState = if (afterLeadingAi.reserveUnits.isEmpty()) {
            transitionDeploymentToCombat(afterLeadingAi, afterLeadingAi.units)
        } else {
            recomputeSelectionOverlays(afterLeadingAi)
        }
        _battleState.value = readyState
        _currentScreen.value = AppScreen.COOP_BATTLE
        scheduleSplashAutoDismiss()
        syncCoopHostIfNeeded(readyState)
        if (!readyState.isDeploymentPhase && readyState.isAiThinking && readyState.activeCoopPlayerId != null) {
            runAiTurnLoop(readyState.activeFaction, aiOwnerId = readyState.activeCoopPlayerId)
        }
    }

    private fun buildSpawnCandidates(cols: List<Int>, map: Array<Array<TerrainType>>): List<GridPos> {
        val spots = mutableListOf<GridPos>()
        val centerY = MapGenerator.GRID_H / 2
        val rows = (0 until MapGenerator.GRID_H).sortedBy { abs(it - centerY) }
        for (col in cols) {
            for (row in rows) {
                if (row in 0 until MapGenerator.GRID_H && col in 0 until MapGenerator.GRID_W && MapGenerator.isWalkable(map[row][col])) {
                    spots.add(GridPos(col, row))
                }
            }
        }
        return spots
    }

    private fun syncCoopHostIfNeeded(state: BattleUiState) {
        if (state.isCoopMode && _coopState.value.networkRole == CoopNetworkRole.LOCAL_OR_HOST && _coopState.value.serverRunning) {
            val stamped = state.copy(
                isAnimating = false,
                syncRevision = nextSyncRevision++
            )
            onlineHostStatePublisher?.invoke(stamped, _setupState.value.templates)
        }
    }

    fun republishActiveCoopBattleState() {
        val state = _battleState.value
        if (!state.active || !state.isCoopMode) return
        syncCoopHostIfNeeded(state)
    }

    fun restoreOnlineBattleState(
        syncedBattle: BattleUiState,
        roomStatus: String,
        isHost: Boolean,
        forceApply: Boolean = false
    ) {
        if (!isHost) {
            applyOnlineBattleState(syncedBattle, roomStatus, forceApply = forceApply)
            return
        }
        if (roomStatus != "ACTIVE" && roomStatus != "FINISHED") return
        val current = _battleState.value
        if (current.isCoopMode && current.active) {
            if (_currentScreen.value != AppScreen.COOP_BATTLE) {
                _currentScreen.value = AppScreen.COOP_BATTLE
            }
            if (roomStatus == "ACTIVE") {
                nextSyncRevision = maxOf(nextSyncRevision, syncedBattle.syncRevision + 1L)
                syncCoopHostIfNeeded(current)
            }
            return
        }
        if (roomStatus == "FINISHED" && syncedBattle.summary == null && !syncedBattle.active) {
            return
        }

        aiJob?.cancel()
        actionJob?.cancel()
        splashDismissJob?.cancel()
        saveBannerJob?.cancel()

        nextSyncRevision = maxOf(nextSyncRevision, syncedBattle.syncRevision + 1L)
        val maxParsedUidNum = (syncedBattle.units + syncedBattle.reserveUnits)
            .mapNotNull { it.uid.substringAfterLast('_').toLongOrNull() }
            .maxOrNull() ?: 0L
        nextIdCounter = maxOf(nextIdCounter, maxParsedUidNum + 1L)

        val cleanUnits = TacticalRules.applyAuras(syncedBattle.units.filter { it.isAlive })
        val localId = "p1"
        val settings = _settingsState.value
        val activeIsAi = !syncedBattle.isDeploymentPhase && (
            syncedBattle.activeCoopPlayerId == "AI" ||
                syncedBattle.coopTurnOrder.firstOrNull { it.id == syncedBattle.activeCoopPlayerId }?.isAi == true
            )
        val resolvedSelUid = if (!syncedBattle.isDeploymentPhase && !activeIsAi && syncedBattle.activeCoopPlayerId == localId) {
            val curSel = syncedBattle.selectedUnitUid
            if (curSel != null && cleanUnits.any { it.uid == curSel && it.ownerPlayerId == localId }) {
                curSel
            } else {
                cleanUnits.firstOrNull { it.ownerPlayerId == localId }?.uid
            }
        } else {
            syncedBattle.selectedUnitUid
        }
        val activeName = if (syncedBattle.isDeploymentPhase) {
            syncedBattle.deploymentTurnPlayerName.ifBlank { "DEPLOYMENT" }
        } else {
            syncedBattle.activeCoopPlayerName.ifBlank { syncedBattle.activeFaction.displayName }
        }
        val isLocalTurn = if (syncedBattle.isDeploymentPhase) {
            syncedBattle.deploymentTurnPlayerId == localId
        } else {
            !activeIsAi && syncedBattle.activeCoopPlayerId == localId
        }
        val restoreSplash = if (syncedBattle.summary != null) {
            null
        } else {
            buildCoopTurnSplash(
                round = if (syncedBattle.isDeploymentPhase) 0 else syncedBattle.round,
                activeFaction = syncedBattle.activeFaction,
                isPlayerTurn = isLocalTurn,
                units = if (syncedBattle.isDeploymentPhase) cleanUnits + syncedBattle.reserveUnits else cleanUnits,
                playerFaction = syncedBattle.playerFaction,
                enemyFaction = syncedBattle.enemyFaction,
                playerKills = syncedBattle.playerKills,
                enemyKills = syncedBattle.enemyKills,
                commanderLabel = if (syncedBattle.isDeploymentPhase) {
                    "RECONNECTED • DEPLOY: ${activeName.uppercase()}"
                } else {
                    "RECONNECTED • ${activeName.uppercase()}"
                }
            )
        }
        lastDeployTeam0Idx = 0
        lastDeployTeam1Idx = 0

        val baseRestored = syncedBattle.copy(
            active = syncedBattle.active || syncedBattle.summary != null,
            units = cleanUnits,
            selectedUnitUid = resolvedSelUid,
            localControlledPlayerId = localId,
            isAnimating = false,
            isAiThinking = syncedBattle.summary == null && activeIsAi,
            turnSplash = restoreSplash,
            movePreview = null,
            chargePreview = null,
            targetPreview = null,
            graphicsLevel = settings.graphicsLevel,
            screenBrightness = settings.screenBrightness,
            soundEnabled = settings.sfxEnabled,
            stepByStepDiceRoll = settings.stepByStepDiceRoll
        )

        val resolvedDeploymentState = if (
            baseRestored.isDeploymentPhase &&
            baseRestored.summary == null &&
            isAiDeployOwner(baseRestored.deploymentTurnPlayerId, baseRestored.coopTurnOrder)
        ) {
            val afterAi = resolveAiDeploymentTurns(baseRestored)
            if (afterAi.reserveUnits.isEmpty()) {
                transitionDeploymentToCombat(afterAi, afterAi.units)
            } else {
                recomputeSelectionOverlays(afterAi)
            }
        } else {
            recomputeSelectionOverlays(baseRestored)
        }

        _battleState.value = resolvedDeploymentState
        _currentScreen.value = AppScreen.COOP_BATTLE
        if (resolvedDeploymentState.turnSplash != null) {
            scheduleSplashAutoDismiss()
        }
        syncCoopHostIfNeeded(resolvedDeploymentState)

        val finalActiveIsAi = !resolvedDeploymentState.isDeploymentPhase &&
            resolvedDeploymentState.active &&
            resolvedDeploymentState.summary == null &&
            (resolvedDeploymentState.activeCoopPlayerId == "AI" ||
                resolvedDeploymentState.coopTurnOrder.firstOrNull { it.id == resolvedDeploymentState.activeCoopPlayerId }?.isAi == true)
        if (finalActiveIsAi) {
            runAiTurnLoop(resolvedDeploymentState.activeFaction, aiOwnerId = resolvedDeploymentState.activeCoopPlayerId)
        }
    }

    fun applyOnlineBattleState(syncedBattle: BattleUiState, roomStatus: String, forceApply: Boolean = false) {
        if (_coopState.value.networkRole != CoopNetworkRole.CLIENT) return
        if (roomStatus == "FINISHED" && syncedBattle.summary == null && !syncedBattle.active) {
            lastAppliedRemoteSyncRevision = 0L
            aiJob?.cancel()
            actionJob?.cancel()
            splashDismissJob?.cancel()
            saveBannerJob?.cancel()
            _battleState.value = syncedBattle.copy(isAnimating = false)
            _coopState.update {
                it.copy(
                    inRoom = false,
                    networkRole = CoopNetworkRole.LOCAL_OR_HOST,
                    serverRunning = false,
                    clientConnected = false,
                    localPlayerId = "p1",
                    lobbyError = "Host ended the match."
                )
            }
            _currentScreen.value = AppScreen.COOP_LOBBY
            return
        }
        val prev = _battleState.value
        if (!forceApply &&
            prev.isCoopMode &&
            prev.active &&
            syncedBattle.active &&
            roomStatus == "ACTIVE" &&
            syncedBattle.syncRevision > 0L &&
            syncedBattle.syncRevision <= lastAppliedRemoteSyncRevision &&
            prev.isDeploymentPhase == syncedBattle.isDeploymentPhase &&
            prev.round == syncedBattle.round &&
            prev.activeCoopPlayerId == syncedBattle.activeCoopPlayerId &&
            prev.units.size == syncedBattle.units.size &&
            prev.reserveUnits.size == syncedBattle.reserveUnits.size
        ) {
            if (_currentScreen.value != AppScreen.COOP_BATTLE) {
                _currentScreen.value = AppScreen.COOP_BATTLE
            }
            return
        }
        if (syncedBattle.syncRevision > 0L) {
            lastAppliedRemoteSyncRevision = maxOf(lastAppliedRemoteSyncRevision, syncedBattle.syncRevision)
        }

        val cleanUnits = syncedBattle.units.filter { it.isAlive }
        val localId = _coopState.value.localPlayerId
        val adjustedSummary = syncedBattle.summary?.let { sum ->
            if (syncedBattle.isCoopMode && sum.winnerLabel.isNotBlank()) {
                val localTeam = if (localId in listOf("p3", "p4")) 1 else 0
                val winnerTeam = if (sum.winnerLabel.contains("TEAM 2")) 1 else 0
                sum.copy(playerWon = localTeam == winnerTeam)
            } else sum
        }
        val enteredDeployment = !prev.active && syncedBattle.active && syncedBattle.isDeploymentPhase
        val combatTurnChanged = syncedBattle.active &&
            !syncedBattle.isDeploymentPhase &&
            adjustedSummary == null &&
            (!prev.active || prev.isDeploymentPhase || prev.round != syncedBattle.round || prev.activeCoopPlayerId != syncedBattle.activeCoopPlayerId)
        val clientSplash = when {
            enteredDeployment -> {
                val deployId = syncedBattle.deploymentTurnPlayerId
                val poolUnits = syncedBattle.units + syncedBattle.reserveUnits
                buildCoopTurnSplash(
                    round = 0,
                    activeFaction = syncedBattle.activeFaction,
                    isPlayerTurn = deployId != null && deployId == localId,
                    units = poolUnits,
                    playerFaction = syncedBattle.playerFaction,
                    enemyFaction = syncedBattle.enemyFaction,
                    playerKills = syncedBattle.playerKills,
                    enemyKills = syncedBattle.enemyKills,
                    commanderLabel = "DEPLOYMENT: ${syncedBattle.deploymentTurnPlayerName.ifBlank { "SQUADS" }.uppercase()}"
                )
            }
            combatTurnChanged -> {
                val activeId = syncedBattle.activeCoopPlayerId
                val activeName = syncedBattle.activeCoopPlayerName.ifBlank { syncedBattle.activeFaction.displayName }
                val isAiTurn = syncedBattle.isAiThinking || activeId == "AI" ||
                    syncedBattle.coopTurnOrder.firstOrNull { it.id == activeId }?.isAi == true
                val label = when {
                    !prev.active || prev.isDeploymentPhase -> "BATTLE START • ${activeName.uppercase()}"
                    isAiTurn -> "${activeName.uppercase()} (AI) TURN"
                    activeId == localId -> "YOUR TURN (${activeName.uppercase()})"
                    else -> "${activeName.uppercase()} TURN"
                }
                buildCoopTurnSplash(
                    round = syncedBattle.round,
                    activeFaction = syncedBattle.activeFaction,
                    isPlayerTurn = !isAiTurn && activeId == localId,
                    units = syncedBattle.units,
                    playerFaction = syncedBattle.playerFaction,
                    enemyFaction = syncedBattle.enemyFaction,
                    playerKills = syncedBattle.playerKills,
                    enemyKills = syncedBattle.enemyKills,
                    commanderLabel = label
                )
            }
            else -> if (adjustedSummary != null) null else prev.turnSplash
        }
        val activeIsAi = syncedBattle.activeCoopPlayerId == "AI" ||
            syncedBattle.coopTurnOrder.firstOrNull { it.id == syncedBattle.activeCoopPlayerId }?.isAi == true
        val resolvedSelUid = if (!syncedBattle.isDeploymentPhase && !activeIsAi && syncedBattle.activeCoopPlayerId == localId) {
            val curSel = syncedBattle.selectedUnitUid
            if (curSel != null && cleanUnits.any { it.uid == curSel && it.ownerPlayerId == localId }) {
                curSel
            } else {
                cleanUnits.firstOrNull { it.ownerPlayerId == localId }?.uid
            }
        } else {
            syncedBattle.selectedUnitUid
        }
        val selectionReplaced = resolvedSelUid != syncedBattle.selectedUnitUid
        val configured = syncedBattle.copy(
            units = cleanUnits,
            selectedUnitUid = resolvedSelUid,
            localControlledPlayerId = localId,
            isAnimating = false,
            isAiThinking = syncedBattle.isAiThinking && activeIsAi,
            summary = adjustedSummary,
            turnSplash = clientSplash,
            movePreview = if (selectionReplaced) null else syncedBattle.movePreview,
            chargePreview = if (selectionReplaced) null else syncedBattle.chargePreview,
            targetPreview = if (selectionReplaced) null else syncedBattle.targetPreview,
            graphicsLevel = _settingsState.value.graphicsLevel,
            screenBrightness = _settingsState.value.screenBrightness,
            soundEnabled = _settingsState.value.sfxEnabled,
            stepByStepDiceRoll = _settingsState.value.stepByStepDiceRoll
        )
        _battleState.value = recomputeSelectionOverlays(configured)
        if (enteredDeployment || combatTurnChanged) {
            scheduleSplashAutoDismiss()
        }
        if ((configured.active || configured.summary != null) && _currentScreen.value != AppScreen.COOP_BATTLE) {
            _currentScreen.value = AppScreen.COOP_BATTLE
        }
    }

    fun executeRemoteCoopAction(
        senderPlayerId: String,
        actionType: String,
        unitUid: String? = null,
        targetUid: String? = null,
        wx: Float? = null,
        wy: Float? = null,
        cm: Float? = null,
        mode: WeaponMode? = null,
        left: Boolean? = null
    ) {
        if (_coopState.value.networkRole != CoopNetworkRole.LOCAL_OR_HOST) return
        remoteActionQueue.trySend(
            PendingRemoteCoopAction(
                senderPlayerId = senderPlayerId,
                actionType = actionType,
                unitUid = unitUid,
                targetUid = targetUid,
                wx = wx,
                wy = wy,
                cm = cm,
                mode = mode,
                left = left
            )
        )
    }

    private fun executeRemoteCoopActionNow(
        senderPlayerId: String,
        actionType: String,
        unitUid: String? = null,
        targetUid: String? = null,
        wx: Float? = null,
        wy: Float? = null,
        cm: Float? = null,
        mode: WeaponMode? = null,
        left: Boolean? = null
    ) {
        if (_coopState.value.networkRole != CoopNetworkRole.LOCAL_OR_HOST) return
        val state = _battleState.value
        if (!state.active || !state.isCoopMode) return
        val senderSlot = state.coopTurnOrder.firstOrNull { it.id == senderPlayerId } ?: return
        if (senderSlot.slotMode != CoopSlotMode.LAN_CLIENT) return
        val expectedPlayerId = if (state.isDeploymentPhase) state.deploymentTurnPlayerId else state.activeCoopPlayerId
        if (expectedPlayerId != senderPlayerId) return

        // Align selectedUnitUid to the client's intended unitUid before unit-targeted actions
        if (!state.isDeploymentPhase &&
            !unitUid.isNullOrBlank() &&
            actionType != "DEPLOY_UNIT" &&
            actionType != "JOIN_SQUAD" &&
            actionType != "END_TURN"
        ) {
            val intendedUnit = state.units.firstOrNull { it.uid == unitUid && it.isAlive }
            if (intendedUnit != null && state.canCommandUnit(intendedUnit, true) && state.selectedUnitUid != unitUid) {
                val aligned = recomputeSelectionOverlays(
                    state.copy(
                        selectedUnitUid = unitUid,
                        movePreview = null,
                        chargePreview = null,
                        targetPreview = null
                    )
                )
                _battleState.value = aligned
            }
        }

        // For STRIKE, ensure targetPreview exists and matches client's targetUid / weaponMode
        if (actionType == "STRIKE" && !state.isDeploymentPhase && !targetUid.isNullOrBlank()) {
            val cur = _battleState.value
            val attacker = resolveCommandableUnit(cur, true)
            val target = cur.units.firstOrNull { it.uid == targetUid && it.isAlive }
            if (attacker != null && target != null) {
                val curPreview = cur.targetPreview
                val intendedMode = mode ?: curPreview?.weaponMode ?: cur.weaponMode
                if (curPreview == null || curPreview.targetUid != targetUid || curPreview.weaponMode != intendedMode) {
                    val pactChoice = if (TacticalRules.hasDarkPactPassive(attacker, cur.units)) {
                        cm?.toInt()?.let { DarkPactChoice.entries.getOrNull(it) } ?: cur.selectedDarkPact
                    } else {
                        DarkPactChoice.NONE
                    }
                    val rebuilt = TacticalRules.canTarget(attacker, target, intendedMode, cur.map.rows, cur.units, pactChoice)
                    if (rebuilt != null && rebuilt.inRange && rebuilt.hasLos) {
                        _battleState.value = cur.copy(
                            weaponMode = intendedMode,
                            targetPreview = rebuilt
                        )
                    }
                }
            }
        }

        when (actionType) {
            "DEPLOY_UNIT" -> if (wx != null && wy != null) {
                onWorldTapped(
                    wx = wx,
                    wy = wy,
                    fromLanClient = true,
                    deployUnitIndex = cm?.toInt(),
                    deployUnitUid = unitUid
                )
            }
            "TAP_WORLD" -> if (wx != null && wy != null) onWorldTapped(wx, wy, fromLanClient = true)
            "TOGGLE_MOVE" -> toggleMoveMode(fromLanClient = true, desiredActive = left)
            "ADVANCE" -> advanceMove(fromLanClient = true)
            "SET_CM" -> if (cm != null) setCmStep(cm, fromLanClient = true)
            "WALK_CM" -> walkForwardCm(fromLanClient = true)
            "CONFIRM_MOVE" -> confirmMovePreview(fromLanClient = true)
            "CANCEL_MOVE" -> cancelMovePreview(fromLanClient = true)
            "TOGGLE_CHARGE" -> toggleChargeMode(fromLanClient = true, desiredActive = left)
            "CONFIRM_CHARGE" -> confirmChargeRoll(fromLanClient = true)
            "CANCEL_CHARGE" -> cancelChargePreview(fromLanClient = true)
            "SELECT_DARK_PACT" -> cm?.toInt()?.let { DarkPactChoice.entries.getOrNull(it) }?.let { selectDarkPact(it, fromLanClient = true) }
            "STRIKE" -> confirmStrike(fromLanClient = true, darkPactOverride = cm?.toInt()?.let { DarkPactChoice.entries.getOrNull(it) })
            "WEAPON_MODE" -> if (mode != null) {
                if (mode == WeaponMode.EXTRA_MELEE && left == true) {
                    switchPowerSwordProfile(fromLanClient = true)
                } else {
                    selectWeaponMode(mode, fromLanClient = true)
                }
            }
            "ROTATE" -> if (left != null) rotateSelectedUnit(left, fromLanClient = true)
            "JOIN_SQUAD" -> {
                val cur = _battleState.value
                val hero = (!unitUid.isNullOrBlank()).let { hasUid ->
                    if (hasUid) cur.units.firstOrNull { it.uid == unitUid && it.isAlive } else null
                } ?: wx?.let { cur.units.getOrNull(it.roundToInt()) }
                    ?: cur.units.firstOrNull { it.isCharacterLeader && it.bodyguardUid == null && it.ownerPlayerId == senderPlayerId }
                val squad = (!targetUid.isNullOrBlank()).let { hasUid ->
                    if (hasUid) cur.units.firstOrNull { it.uid == targetUid && it.isAlive } else null
                } ?: wy?.let { cur.units.getOrNull(it.roundToInt()) }
                    ?: hero?.let { h ->
                        cur.units.firstOrNull { u ->
                            u.isAlive && u.uid != h.uid && u.isAllyOf(h) &&
                                TacticalRules.canLeadSquad(h, u) && TacticalRules.isWithinJoiningReach(h, u)
                        }
                    }
                if (hero != null && squad != null) joinSquad(hero.uid, squad.uid, fromLanClient = true)
            }
            "SWITCH_CHAOS_LORD_MELEE" -> switchChaosLordMelee(fromLanClient = true)
            "TOGGLE_SUPERCHARGE" -> toggleSupercharge(fromLanClient = true, desiredActive = left)
            "PARTNER_SKILL" -> activateAttachedPartnerSkill(fromLanClient = true)
            "FIGHT_FIRST" -> triggerFightFirst(fromLanClient = true)
            "SPORE_MINE_AI" -> if (!unitUid.isNullOrBlank()) executeSporeMineAi(unitUid, fromLanClient = true)
            "END_TURN" -> endPlayerTurn(fromLanClient = true)
        }
    }

    private fun resolveCommandableUnit(state: BattleUiState, fromLanClient: Boolean): BattleUnit? {
        val currentSel = state.selectedUnit
        if (currentSel != null && state.canCommandUnit(currentSel, fromLanClient)) return currentSel
        val fallback = state.units.firstOrNull { it.isAlive && state.canCommandUnit(it, fromLanClient) }
        if (fallback != null) {
            _battleState.update { st ->
                if (st.selectedUnitUid == null || st.selectedUnit?.let { !st.canCommandUnit(it, fromLanClient) } == true) {
                    st.copy(selectedUnitUid = fallback.uid)
                } else st
            }
        }
        return fallback
    }

    fun updateSettings(newSettings: SettingsState) {
        val clamped = newSettings.copy(
            soundVolume = newSettings.soundVolume.coerceIn(0f, 1f),
            bgmVolume = newSettings.bgmVolume.coerceIn(0f, 1f),
            graphicsLevel = newSettings.graphicsLevel.coerceIn(1, 4),
            screenBrightness = newSettings.screenBrightness.coerceIn(0.5f, 1.5f)
        )
        sound.enabled = clamped.sfxEnabled
        sound.volume = clamped.soundVolume
        BackgroundMusicPlayer.setEnabled(clamped.bgmEnabled)
        BackgroundMusicPlayer.setVolume(clamped.bgmVolume)
        sound.play(SoundType.CLICK)
        _settingsState.value = clamped
        prefs.edit {
            putFloat("sound_volume", clamped.soundVolume)
            putBoolean("sfx_enabled", clamped.sfxEnabled)
            putFloat("bgm_volume", clamped.bgmVolume)
            putBoolean("bgm_enabled", clamped.bgmEnabled)
            putInt("graphics_level", clamped.graphicsLevel)
            putFloat("screen_brightness", clamped.screenBrightness)
            putBoolean("step_by_step_dice_roll", clamped.stepByStepDiceRoll)
        }
        _battleState.update {
            it.copy(
                soundEnabled = clamped.sfxEnabled,
                graphicsLevel = clamped.graphicsLevel,
                screenBrightness = clamped.screenBrightness,
                stepByStepDiceRoll = clamped.stepByStepDiceRoll
            )
        }
    }

    private fun defaultRosterForFaction(faction: Faction): List<RosterSlot> = when (faction) {
        Faction.MARINES -> DefaultCatalog.defaultMarineRoster()
        Faction.BLACK_LEGION -> DefaultCatalog.defaultBlackLegionRoster()
        Faction.XENOS -> DefaultCatalog.defaultXenosRoster()
    }

    private fun defaultBotRosterForFaction(faction: Faction, tag: String): List<RosterSlot> = when (faction) {
        Faction.MARINES -> listOf(RosterSlot("${tag}_1", "intercessors"))
        Faction.BLACK_LEGION -> listOf(RosterSlot("${tag}_1", "legionaries"))
        Faction.XENOS -> listOf(RosterSlot("${tag}_1", "termagants"))
    }

    private fun validRosterOrFallback(
        roster: List<RosterSlot>,
        faction: Faction,
        templates: Map<String, UnitTemplate>,
        fallback: List<RosterSlot>
    ): List<RosterSlot> {
        val matching = roster.filter { templates[it.templateId]?.faction == faction }
        return if (matching.isNotEmpty()) matching else fallback
    }

    private fun applySavedConfigToSetupState(saved: SavedConfigEntity, withLoadedMessage: Boolean) {
        val faction = runCatching { Faction.valueOf(saved.playerFaction) }.getOrDefault(Faction.MARINES)
        val parsedEnemy = saved.enemyFaction.takeIf { it.isNotBlank() }
            ?.let { runCatching { Faction.valueOf(it) }.getOrNull() }
            ?.takeIf { it != faction }
            ?: if (faction == Faction.MARINES) Faction.BLACK_LEGION else Faction.MARINES
        val templates = DefaultCatalog.deserializeTemplates(saved.customTemplatesJson)
        val rawP1 = DefaultCatalog.deserializeRoster(saved.marineRosterJson, defaultRosterForFaction(faction))
        val rawP3 = DefaultCatalog.deserializeRoster(saved.blackLegionRosterJson, defaultRosterForFaction(parsedEnemy))
        val rawP2 = DefaultCatalog.deserializeRoster(saved.xenosRosterJson, defaultBotRosterForFaction(faction, "p2"))
        val p4Json = prefs.getString("skirmish_p4_roster", "") ?: ""
        val rawP4 = DefaultCatalog.deserializeRoster(p4Json, defaultBotRosterForFaction(parsedEnemy, "p4"))
        val p2On = prefs.getBoolean("skirmish_p2_enabled", true)
        val p4On = prefs.getBoolean("skirmish_p4_enabled", true)

        val p1 = validRosterOrFallback(rawP1, faction, templates, defaultRosterForFaction(faction))
        val p2 = validRosterOrFallback(rawP2, faction, templates, defaultBotRosterForFaction(faction, "p2"))
        val p3 = validRosterOrFallback(rawP3, parsedEnemy, templates, defaultRosterForFaction(parsedEnemy))
        val p4 = validRosterOrFallback(rawP4, parsedEnemy, templates, defaultBotRosterForFaction(parsedEnemy, "p4"))

        _setupState.update {
            it.copy(
                playerFaction = faction,
                enemyFaction = parsedEnemy,
                pointLimit = saved.pointLimit.coerceIn(1000, 5000),
                templates = templates,
                p1Roster = p1,
                p2Roster = p2,
                p3Roster = p3,
                p4Roster = p4,
                p2Enabled = p2On,
                p4Enabled = p4On,
                marineRoster = p1,
                blackLegionRoster = p3,
                xenosRoster = p2,
                statusMessage = if (withLoadedMessage) "Loaded saved Skirmish roster & unit stats." else it.statusMessage,
                statusIsError = if (withLoadedMessage) false else it.statusIsError
            )
        }
    }

    private suspend fun persistSetupConfig(s: SetupUiState) {
        prefs.edit()
            .putString("skirmish_p4_roster", DefaultCatalog.serializeRoster(s.p4Roster))
            .putBoolean("skirmish_p2_enabled", s.p2Enabled)
            .putBoolean("skirmish_p4_enabled", s.p4Enabled)
            .apply()
        repository.saveConfig(
            SavedConfigEntity(
                id = 1,
                playerFaction = s.playerFaction.name,
                enemyFaction = s.enemyFaction.name,
                pointLimit = s.pointLimit,
                marineRosterJson = DefaultCatalog.serializeRoster(s.p1Roster),
                blackLegionRosterJson = DefaultCatalog.serializeRoster(s.p3Roster),
                xenosRosterJson = DefaultCatalog.serializeRoster(s.p2Roster),
                customTemplatesJson = DefaultCatalog.serializeTemplates(s.templates)
            )
        )
    }

    private fun loadSavedSetup() {
        viewModelScope.launch {
            runCatching {
                val saved = repository.getSavedConfigOnce() ?: return@launch
                applySavedConfigToSetupState(saved, withLoadedMessage = false)
            }
        }
    }

    // --- SETUP ACTIONS ---
    fun togglePlayerFaction() {
        sound.play(SoundType.CLICK)
        _setupState.update { state ->
            val all = Faction.entries
            val next = all[(all.indexOf(state.playerFaction) + 1) % all.size]
            val nextEnemy = if (state.enemyFaction == next) state.playerFaction else state.enemyFaction
            state.copy(
                playerFaction = next,
                enemyFaction = nextEnemy,
                p1Roster = validRosterOrFallback(state.p1Roster, next, state.templates, defaultRosterForFaction(next)),
                p2Roster = validRosterOrFallback(state.p2Roster, next, state.templates, defaultBotRosterForFaction(next, "p2")),
                p3Roster = validRosterOrFallback(state.p3Roster, nextEnemy, state.templates, defaultRosterForFaction(nextEnemy)),
                p4Roster = validRosterOrFallback(state.p4Roster, nextEnemy, state.templates, defaultBotRosterForFaction(nextEnemy, "p4")),
                statusMessage = null
            )
        }
    }

    fun selectPlayerFaction(faction: Faction) {
        sound.play(SoundType.CLICK)
        _setupState.update { state ->
            val nextEnemy = if (state.enemyFaction == faction) state.playerFaction else state.enemyFaction
            state.copy(
                playerFaction = faction,
                enemyFaction = nextEnemy,
                p1Roster = validRosterOrFallback(state.p1Roster, faction, state.templates, defaultRosterForFaction(faction)),
                p2Roster = validRosterOrFallback(state.p2Roster, faction, state.templates, defaultBotRosterForFaction(faction, "p2")),
                p3Roster = validRosterOrFallback(state.p3Roster, nextEnemy, state.templates, defaultRosterForFaction(nextEnemy)),
                p4Roster = validRosterOrFallback(state.p4Roster, nextEnemy, state.templates, defaultBotRosterForFaction(nextEnemy, "p4")),
                statusMessage = null
            )
        }
    }

    fun selectEnemyFaction(faction: Faction) {
        sound.play(SoundType.CLICK)
        _setupState.update { state ->
            val nextPlayer = if (state.playerFaction == faction) state.enemyFaction else state.playerFaction
            state.copy(
                playerFaction = nextPlayer,
                enemyFaction = faction,
                p1Roster = validRosterOrFallback(state.p1Roster, nextPlayer, state.templates, defaultRosterForFaction(nextPlayer)),
                p2Roster = validRosterOrFallback(state.p2Roster, nextPlayer, state.templates, defaultBotRosterForFaction(nextPlayer, "p2")),
                p3Roster = validRosterOrFallback(state.p3Roster, faction, state.templates, defaultRosterForFaction(faction)),
                p4Roster = validRosterOrFallback(state.p4Roster, faction, state.templates, defaultBotRosterForFaction(faction, "p4")),
                statusMessage = null
            )
        }
    }

    fun setPointLimit(points: Int) {
        _setupState.update {
            it.copy(pointLimit = points.coerceIn(1000, 5000), statusMessage = null)
        }
    }

    private fun isHeroTemplate(tpl: UnitTemplate?): Boolean =
        tpl != null && (
            tpl.isHero ||
                tpl.archetype == UnitArchetype.CAPTAIN_TITUS ||
                tpl.archetype == UnitArchetype.TITUS_BLACKSHIELD ||
                tpl.id == "captain_titus" ||
                tpl.id == "titus_blackshield"
            )

    private fun isChaosSpawnTemplate(tpl: UnitTemplate?): Boolean =
        tpl != null && (tpl.archetype == UnitArchetype.CHAOS_SPAWN || tpl.id == "chaos_spawn")

    private fun isPossessedChampionTemplate(tpl: UnitTemplate?): Boolean =
        tpl != null && (tpl.archetype == UnitArchetype.POSSESSED_CHAMPION || tpl.id == "possessed_champion")

    private fun isChaosLordTemplate(tpl: UnitTemplate?): Boolean =
        tpl != null && (tpl.archetype == UnitArchetype.CHAOS_LORD || tpl.id == "chaos_lord")

    private fun isInnerCircleTemplate(tpl: UnitTemplate?): Boolean =
        tpl != null && (tpl.archetype == UnitArchetype.INNER_CIRCLE_COMPANION || tpl.id == "inner_circle_companion")

    private fun isDevastatorCenturionTemplate(tpl: UnitTemplate?): Boolean =
        tpl != null && (tpl.archetype == UnitArchetype.DEVASTATOR_CENTURION || tpl.id == "devastator_centurion")

    private fun isInvaderAtvTemplate(tpl: UnitTemplate?): Boolean =
        tpl != null && (tpl.archetype == UnitArchetype.INVADER_ATV || tpl.id == "invader_atvs")

    private fun isPlaguebearerTemplate(tpl: UnitTemplate?): Boolean =
        tpl != null && (tpl.archetype == UnitArchetype.PLAGUEBEARER || tpl.id == "plaguebearers")

    private fun isChaosBikerTemplate(tpl: UnitTemplate?): Boolean =
        tpl != null && (tpl.archetype == UnitArchetype.CHAOS_BIKER || tpl.id == "chaos_bikers")

    private fun isBloodSlaughtererTemplate(tpl: UnitTemplate?): Boolean =
        tpl != null && (tpl.archetype == UnitArchetype.BLOOD_SLAUGHTERER || tpl.id == "blood_slaughterer")

    fun toggleP2Enabled() {
        sound.play(SoundType.CLICK)
        _setupState.update { it.copy(p2Enabled = !it.p2Enabled) }
    }

    fun toggleP4Enabled() {
        sound.play(SoundType.CLICK)
        _setupState.update { it.copy(p4Enabled = !it.p4Enabled) }
    }

    fun addRosterUnitForPlayer(playerId: String, templateId: String) {
        sound.play(SoundType.CLICK)
        _setupState.update { state ->
            val tpl = state.templates[templateId]
            val isTeam1 = playerId in listOf("p1", "p2")
            val teamRosters = if (isTeam1) {
                state.rosterForPlayer("p1") + (if (state.p2Enabled) state.rosterForPlayer("p2") else emptyList())
            } else {
                state.rosterForPlayer("p3") + (if (state.p4Enabled) state.rosterForPlayer("p4") else emptyList())
            }
            if (isHeroTemplate(tpl)) {
                val existingHeroes = teamRosters.count { isHeroTemplate(state.templates[it.templateId]) }
                if (existingHeroes >= 1) {
                    return@update state.copy(
                        statusMessage = "Maximum 1 Hero allowed per team!",
                        statusIsError = true
                    )
                }
            }
            if (isChaosSpawnTemplate(tpl)) {
                val existingSpawns = teamRosters.count { isChaosSpawnTemplate(state.templates[it.templateId]) }
                if (existingSpawns >= 2) {
                    return@update state.copy(
                        statusMessage = "Maximum 2 Chaos Spawn units allowed per team!",
                        statusIsError = true
                    )
                }
            }
            if (isPossessedChampionTemplate(tpl)) {
                val existingChamps = teamRosters.count { isPossessedChampionTemplate(state.templates[it.templateId]) }
                if (existingChamps >= 2) {
                    return@update state.copy(
                        statusMessage = "Maximum 2 Possessed Champion units allowed per team!",
                        statusIsError = true
                    )
                }
            }
            if (isChaosLordTemplate(tpl)) {
                val existingLords = teamRosters.count { isChaosLordTemplate(state.templates[it.templateId]) }
                if (existingLords >= 2) {
                    return@update state.copy(
                        statusMessage = "Maximum 2 Chaos Lord units allowed per team!",
                        statusIsError = true
                    )
                }
            }
            if (isInnerCircleTemplate(tpl)) {
                val existingIc = teamRosters.count { isInnerCircleTemplate(state.templates[it.templateId]) }
                if (existingIc >= 3) {
                    return@update state.copy(
                        statusMessage = "Maximum 3 Inner Circle Companion units allowed per team!",
                        statusIsError = true
                    )
                }
            }
            if (isDevastatorCenturionTemplate(tpl)) {
                val existingCent = teamRosters.count { isDevastatorCenturionTemplate(state.templates[it.templateId]) }
                if (existingCent >= 3) {
                    return@update state.copy(
                        statusMessage = "Maximum 3 Devastator Centurion units allowed per team!",
                        statusIsError = true
                    )
                }
            }
            if (isInvaderAtvTemplate(tpl)) {
                val existingAtvs = teamRosters.count { isInvaderAtvTemplate(state.templates[it.templateId]) }
                if (existingAtvs >= 3) {
                    return@update state.copy(
                        statusMessage = "Maximum 3 Invader ATV units allowed per team!",
                        statusIsError = true
                    )
                }
            }
            if (isPlaguebearerTemplate(tpl)) {
                val existingPlagues = teamRosters.count { isPlaguebearerTemplate(state.templates[it.templateId]) }
                if (existingPlagues >= 3) {
                    return@update state.copy(
                        statusMessage = "Maximum 3 Plaguebearers units allowed per team!",
                        statusIsError = true
                    )
                }
            }
            if (isChaosBikerTemplate(tpl)) {
                val existingBikers = teamRosters.count { isChaosBikerTemplate(state.templates[it.templateId]) }
                if (existingBikers >= 3) {
                    return@update state.copy(
                        statusMessage = "Maximum 3 Chaos Bikers units allowed per team!",
                        statusIsError = true
                    )
                }
            }
            if (isBloodSlaughtererTemplate(tpl)) {
                val existingBs = teamRosters.count { isBloodSlaughtererTemplate(state.templates[it.templateId]) }
                if (existingBs >= 3) {
                    return@update state.copy(
                        statusMessage = "Maximum 3 Blood Slaughterer units allowed per team!",
                        statusIsError = true
                    )
                }
            }
            val cost = tpl?.startingPoints ?: 0
            val teamPoints = if (isTeam1) state.team1Points else state.team2Points
            if (teamPoints + cost > state.pointLimit) {
                return@update state.copy(
                    statusMessage = "Exceeds ${state.pointLimit} PT team limit!",
                    statusIsError = true
                )
            }
            val slot = RosterSlot("slot_${nextIdCounter++}", templateId, tpl?.activeWeaponOptionKey().orEmpty())
            when (playerId) {
                "p1" -> state.copy(p1Roster = state.p1Roster + slot, statusMessage = null)
                "p2" -> state.copy(p2Roster = state.p2Roster + slot, statusMessage = null)
                "p3" -> state.copy(p3Roster = state.p3Roster + slot, statusMessage = null)
                "p4" -> state.copy(p4Roster = state.p4Roster + slot, statusMessage = null)
                else -> state
            }
        }
    }

    fun setRosterSlotWeapon(playerId: String, slotId: String, weaponOption: String) {
        sound.play(SoundType.CLICK)
        _setupState.update { state ->
            fun updateList(list: List<RosterSlot>): List<RosterSlot> =
                list.map { if (it.slotId == slotId) it.copy(weaponOption = weaponOption) else it }
            when (playerId) {
                "p1" -> state.copy(p1Roster = updateList(state.p1Roster), statusMessage = null)
                "p2" -> state.copy(p2Roster = updateList(state.p2Roster), statusMessage = null)
                "p3" -> state.copy(p3Roster = updateList(state.p3Roster), statusMessage = null)
                "p4" -> state.copy(p4Roster = updateList(state.p4Roster), statusMessage = null)
                else -> state
            }
        }
    }

    fun setRosterSlotSquadSize(playerId: String, slotId: String, models: Int) {
        sound.play(SoundType.CLICK)
        _setupState.update { state ->
            val roster = state.rosterForPlayer(playerId)
            val targetSlot = roster.firstOrNull { it.slotId == slotId } ?: return@update state
            val tpl = state.templates[targetSlot.templateId] ?: return@update state
            if (!tpl.supportsReinforcedSquad) return@update state
            val clamped = models.coerceIn(tpl.startingSquadSize, tpl.maxSquadSize)
            val currentSlotCost = tpl.pointsForSquadSize(targetSlot.squadSizeOverride ?: tpl.startingSquadSize)
            val nextSlotCost = tpl.pointsForSquadSize(clamped)
            val isTeam1 = playerId in listOf("p1", "p2")
            val teamPoints = if (isTeam1) state.team1Points else state.team2Points
            if (teamPoints - currentSlotCost + nextSlotCost > state.pointLimit) {
                return@update state.copy(
                    statusMessage = "Cannot set ${tpl.name} to $clamped models ($nextSlotCost PT): exceeds ${state.pointLimit} PT team limit!",
                    statusIsError = true
                )
            }
            val normalizedOverride = if (clamped == tpl.startingSquadSize) null else clamped
            fun updateList(list: List<RosterSlot>): List<RosterSlot> =
                list.map { if (it.slotId == slotId) it.copy(squadSizeOverride = normalizedOverride) else it }
            when (playerId) {
                "p1" -> state.copy(p1Roster = updateList(state.p1Roster), statusMessage = null, statusIsError = false)
                "p2" -> state.copy(p2Roster = updateList(state.p2Roster), statusMessage = null, statusIsError = false)
                "p3" -> state.copy(p3Roster = updateList(state.p3Roster), statusMessage = null, statusIsError = false)
                "p4" -> state.copy(p4Roster = updateList(state.p4Roster), statusMessage = null, statusIsError = false)
                else -> state
            }
        }
    }

    fun removeRosterSlotForPlayer(playerId: String, slotId: String) {
        sound.play(SoundType.CLICK)
        _setupState.update { state ->
            when (playerId) {
                "p1" -> state.copy(p1Roster = state.p1Roster.filterNot { it.slotId == slotId })
                "p2" -> state.copy(p2Roster = state.p2Roster.filterNot { it.slotId == slotId })
                "p3" -> state.copy(p3Roster = state.p3Roster.filterNot { it.slotId == slotId })
                "p4" -> state.copy(p4Roster = state.p4Roster.filterNot { it.slotId == slotId })
                else -> state
            }
        }
    }

    fun randomizeRosterForPlayer(playerId: String) {
        sound.play(SoundType.CLICK)
        _setupState.update { state ->
            val isTeam1 = playerId in listOf("p1", "p2")
            val faction = if (isTeam1) state.playerFaction else state.enemyFaction
            val teammateId = when (playerId) {
                "p1" -> if (state.p2Enabled) "p2" else null
                "p2" -> "p1"
                "p3" -> if (state.p4Enabled) "p4" else null
                "p4" -> "p3"
                else -> null
            }
            val teammateRoster = teammateId?.let { state.rosterForPlayer(it) } ?: emptyList()
            val teammatePoints = teammateRoster.sumOf { slot ->
                val t = state.templates[slot.templateId] ?: return@sumOf 0
                t.pointsForSquadSize(slot.squadSizeOverride ?: t.startingSquadSize)
            }
            val teammateHasHero = teammateRoster.any { isHeroTemplate(state.templates[it.templateId]) }
            val teammateChaosSpawnCount = teammateRoster.count { isChaosSpawnTemplate(state.templates[it.templateId]) }
            val teammatePossessedChampCount = teammateRoster.count { isPossessedChampionTemplate(state.templates[it.templateId]) }
            val teammateChaosLordCount = teammateRoster.count { isChaosLordTemplate(state.templates[it.templateId]) }
            val teammateInnerCircleCount = teammateRoster.count { isInnerCircleTemplate(state.templates[it.templateId]) }
            val teammateDevCenturionCount = teammateRoster.count { isDevastatorCenturionTemplate(state.templates[it.templateId]) }
            val teammateInvaderAtvCount = teammateRoster.count { isInvaderAtvTemplate(state.templates[it.templateId]) }
            val teammatePlaguebearerCount = teammateRoster.count { isPlaguebearerTemplate(state.templates[it.templateId]) }
            val teammateChaosBikerCount = teammateRoster.count { isChaosBikerTemplate(state.templates[it.templateId]) }
            val teammateBloodSlaughtererCount = teammateRoster.count { isBloodSlaughtererTemplate(state.templates[it.templateId]) }
            val availableBudget = (state.pointLimit - teammatePoints).coerceAtLeast(0)

            val pool = state.templates.values.filter { it.faction == faction }
            val chosen = mutableListOf<RosterSlot>()
            var spent = 0
            var pickedHero = teammateHasHero
            var chaosSpawnCount = teammateChaosSpawnCount
            var possessedChampCount = teammatePossessedChampCount
            var chaosLordCount = teammateChaosLordCount
            var innerCircleCount = teammateInnerCircleCount
            var devCenturionCount = teammateDevCenturionCount
            var invaderAtvCount = teammateInvaderAtvCount
            var plaguebearerCount = teammatePlaguebearerCount
            var chaosBikerCount = teammateChaosBikerCount
            var bloodSlaughtererCount = teammateBloodSlaughtererCount
            val rng = Random(System.nanoTime())
            var guard = 0
            while (guard < 30) {
                guard++
                val affordable = pool.filter { tpl ->
                    spent + tpl.startingPoints <= availableBudget &&
                        (!pickedHero || !isHeroTemplate(tpl)) &&
                        (!isChaosSpawnTemplate(tpl) || chaosSpawnCount < 2) &&
                        (!isPossessedChampionTemplate(tpl) || possessedChampCount < 2) &&
                        (!isChaosLordTemplate(tpl) || chaosLordCount < 2) &&
                        (!isInnerCircleTemplate(tpl) || innerCircleCount < 3) &&
                        (!isDevastatorCenturionTemplate(tpl) || devCenturionCount < 3) &&
                        (!isInvaderAtvTemplate(tpl) || invaderAtvCount < 3) &&
                        (!isPlaguebearerTemplate(tpl) || plaguebearerCount < 3) &&
                        (!isChaosBikerTemplate(tpl) || chaosBikerCount < 3) &&
                        (!isBloodSlaughtererTemplate(tpl) || bloodSlaughtererCount < 3)
                }
                if (affordable.isEmpty()) break
                val pick = affordable[rng.nextInt(affordable.size)]
                if (isHeroTemplate(pick)) pickedHero = true
                if (isChaosSpawnTemplate(pick)) chaosSpawnCount++
                if (isPossessedChampionTemplate(pick)) possessedChampCount++
                if (isChaosLordTemplate(pick)) chaosLordCount++
                if (isInnerCircleTemplate(pick)) innerCircleCount++
                if (isDevastatorCenturionTemplate(pick)) devCenturionCount++
                if (isInvaderAtvTemplate(pick)) invaderAtvCount++
                if (isPlaguebearerTemplate(pick)) plaguebearerCount++
                if (isChaosBikerTemplate(pick)) chaosBikerCount++
                if (isBloodSlaughtererTemplate(pick)) bloodSlaughtererCount++
                chosen.add(RosterSlot("rnd_${nextIdCounter++}", pick.id, pick.activeWeaponOptionKey()))
                spent += pick.startingPoints
                if (chosen.size >= 4) break
            }
            if (chosen.isEmpty() && pool.isNotEmpty()) {
                val cheapest = pool.filter {
                    (!teammateHasHero || !isHeroTemplate(it)) &&
                        (!isChaosSpawnTemplate(it) || chaosSpawnCount < 2) &&
                        (!isPossessedChampionTemplate(it) || possessedChampCount < 2) &&
                        (!isChaosLordTemplate(it) || chaosLordCount < 2) &&
                        (!isInnerCircleTemplate(it) || innerCircleCount < 3) &&
                        (!isDevastatorCenturionTemplate(it) || devCenturionCount < 3) &&
                        (!isInvaderAtvTemplate(it) || invaderAtvCount < 3) &&
                        (!isPlaguebearerTemplate(it) || plaguebearerCount < 3) &&
                        (!isChaosBikerTemplate(it) || chaosBikerCount < 3) &&
                        (!isBloodSlaughtererTemplate(it) || bloodSlaughtererCount < 3)
                }.minByOrNull { it.startingPoints } ?: pool.minBy { it.startingPoints }
                if (cheapest.startingPoints <= availableBudget) {
                    chosen.add(RosterSlot("rnd_${nextIdCounter++}", cheapest.id, cheapest.activeWeaponOptionKey()))
                }
            }
            when (playerId) {
                "p1" -> state.copy(p1Roster = chosen, statusMessage = null)
                "p2" -> state.copy(p2Roster = chosen, statusMessage = null)
                "p3" -> state.copy(p3Roster = chosen, statusMessage = null)
                "p4" -> state.copy(p4Roster = chosen, statusMessage = null)
                else -> state
            }
        }
    }

    fun openStatEditor(templateId: String) {
        sound.play(SoundType.CLICK)
        _setupState.update { it.copy(editingTemplateId = templateId) }
    }

    fun closeStatEditor() {
        _setupState.update { it.copy(editingTemplateId = null) }
    }

    fun saveEditedTemplate(updated: UnitTemplate) {
        sound.play(SoundType.CLICK)
        val normalized = updated.copy(baseSquadSize = null, basePoints = null)
        fun normalizeRoster(list: List<RosterSlot>): List<RosterSlot> = list.map { slot ->
            if (slot.templateId != normalized.id || slot.squadSizeOverride == null) {
                slot
            } else if (!normalized.supportsReinforcedSquad) {
                slot.copy(squadSizeOverride = null)
            } else {
                val clamped = slot.squadSizeOverride.coerceIn(normalized.startingSquadSize, normalized.maxSquadSize)
                slot.copy(squadSizeOverride = if (clamped == normalized.startingSquadSize) null else clamped)
            }
        }
        _setupState.update { state ->
            state.copy(
                templates = state.templates + (normalized.id to normalized),
                p1Roster = normalizeRoster(state.p1Roster),
                p2Roster = normalizeRoster(state.p2Roster),
                p3Roster = normalizeRoster(state.p3Roster),
                p4Roster = normalizeRoster(state.p4Roster),
                editingTemplateId = null,
                statusMessage = "Saved ${normalized.name} stats!",
                statusIsError = false
            )
        }
        scheduleSetupStatusAutoDismiss()
        val s = _setupState.value
        viewModelScope.launch {
            persistSetupConfig(s)
        }
        broadcastLobbyUpdate()
    }

    fun saveSetupToDatabase() {
        sound.play(SoundType.CLICK)
        val s = _setupState.value
        viewModelScope.launch {
            persistSetupConfig(s)
            _setupState.update {
                it.copy(
                    statusMessage = "Saved all unit stats & Skirmish rosters!",
                    statusIsError = false
                )
            }
            scheduleSetupStatusAutoDismiss()
            broadcastLobbyUpdate()
        }
    }

    fun resetSetupToDefaults() {
        sound.play(SoundType.CLICK)
        viewModelScope.launch {
            prefs.edit()
                .remove("skirmish_p4_roster")
                .remove("skirmish_p2_enabled")
                .remove("skirmish_p4_enabled")
                .apply()
            repository.resetConfig()
            _setupState.value = SetupUiState(
                statusMessage = "Reset to Crimson Sector defaults",
                statusIsError = false
            )
            scheduleSetupStatusAutoDismiss()
            broadcastLobbyUpdate()
        }
    }

    fun clearStatusMessage() {
        setupStatusJob?.cancel()
        _setupState.update { it.copy(statusMessage = null, statusIsError = false) }
    }

    // --- BATTLE LIFECYCLE ---
    fun deployToBattle() {
        val setup = _setupState.value
        if (!setup.canDeploy) return
        aiJob?.cancel()
        actionJob?.cancel()
        sound.play(SoundType.TURN_HORN)

        val mapId = System.currentTimeMillis()
        val rawMap = MapGenerator.generateSectorMap(mapId)
        val map = SectorMap(mapId, rawMap)
        val reserveUnits = mutableListOf<BattleUnit>()

        val team1Players = listOf(
            CoopPlayer("p1", "Commander (Player)", setup.playerFaction, CoopSlotMode.HOST, true, true),
            CoopPlayer("p2", "Teammate Bot Ally", setup.playerFaction, if (setup.p2Enabled) CoopSlotMode.AI_BOT else CoopSlotMode.OFF, true, false)
        )
        val team2Players = listOf(
            CoopPlayer("p3", "Enemy Commander", setup.enemyFaction, CoopSlotMode.AI_BOT, true, false),
            CoopPlayer("p4", "Enemy Bot Ally", setup.enemyFaction, if (setup.p4Enabled) CoopSlotMode.AI_BOT else CoopSlotMode.OFF, true, false)
        )
        val allPlayers = team1Players + team2Players
        val rostersByPlayer = mapOf(
            "p1" to setup.p1Roster,
            "p2" to if (setup.p2Enabled) setup.p2Roster else emptyList(),
            "p3" to setup.p3Roster,
            "p4" to if (setup.p4Enabled) setup.p4Roster else emptyList()
        )

        for (player in allPlayers) {
            val slots = rostersByPlayer[player.id] ?: continue
            val teamIndex = if (player.id in listOf("p1", "p2")) 0 else 1
            val facing = if (teamIndex == 0) Facing.EAST else Facing.WEST
            for (slot in slots) {
                val baseTpl = setup.templates[slot.templateId] ?: continue
                val tpl = baseTpl.resolveForSlot(slot.weaponOption, slot.squadSizeOverride)
                val heroFlag = isHeroTemplate(tpl)
                reserveUnits.add(
                    BattleUnit(
                        uid = "SKIRMISH_${player.id}_${nextIdCounter++}",
                        template = tpl,
                        faction = player.faction,
                        x = -1,
                        y = -1,
                        facing = facing,
                        totalWounds = tpl.maxTotalWounds,
                        maxTotalWounds = tpl.maxTotalWounds,
                        moveCmLeft = tpl.moveCm.toFloat(),
                        worldX = -1f,
                        worldY = -1f,
                        facingDeg = facing.yawDegrees(),
                        ownerPlayerId = player.id,
                        ownerPlayerName = player.name,
                        isHero = heroFlag,
                        hasFeelNoPain = heroFlag || tpl.feelNoPainTarget != null
                    )
                )
            }
        }

        if (reserveUnits.isEmpty()) return

        val firstPlayer = allPlayers.firstOrNull { p -> reserveUnits.any { it.ownerPlayerId == p.id } } ?: allPlayers.first()
        val firstPlayerIndex = allPlayers.indexOf(firstPlayer).coerceAtLeast(0)
        val firstReserve = reserveUnits.firstOrNull { it.ownerPlayerId == firstPlayer.id }
        val settings = _settingsState.value
        val localControlId = "p1"
        val firstTeamIndex = if (firstPlayer.id in listOf("p1", "p2")) 0 else 1

        lastDeployTeam0Idx = if (firstTeamIndex == 0) 0 else -1
        lastDeployTeam1Idx = if (firstTeamIndex == 1) 0 else -1

        val initialState = BattleUiState(
            active = true,
            round = 1,
            activeFaction = firstPlayer.faction,
            playerFaction = setup.playerFaction,
            enemyFaction = setup.enemyFaction,
            map = map,
            units = emptyList(),
            reserveUnits = reserveUnits,
            selectedReserveUnitUid = firstReserve?.uid,
            isDeploymentPhase = true,
            deploymentTurnPlayerId = firstPlayer.id,
            deploymentTurnPlayerName = firstPlayer.name,
            deploymentTeamIndex = firstTeamIndex,
            selectedUnitUid = null,
            autoFocusCamera = true,
            focusGridPos = GridPos(
                if (firstTeamIndex == 0) MapGenerator.DEPLOY_COLS / 2 else MapGenerator.GRID_W - 1 - MapGenerator.DEPLOY_COLS / 2,
                MapGenerator.GRID_H / 2
            ),
            soundEnabled = settings.sfxEnabled,
            graphicsLevel = settings.graphicsLevel,
            screenBrightness = settings.screenBrightness,
            stepByStepDiceRoll = settings.stepByStepDiceRoll,
            isCoopMode = true,
            coopTurnOrder = allPlayers,
            coopTurnIndex = firstPlayerIndex,
            activeCoopPlayerId = firstPlayer.id,
            activeCoopPlayerName = firstPlayer.name,
            localControlledPlayerId = localControlId,
            turnSplash = buildCoopTurnSplash(
                round = 0,
                activeFaction = firstPlayer.faction,
                isPlayerTurn = firstPlayer.id == localControlId && !firstPlayer.isAi,
                units = reserveUnits,
                playerFaction = setup.playerFaction,
                enemyFaction = setup.enemyFaction,
                playerKills = 0,
                enemyKills = 0,
                commanderLabel = "DEPLOYMENT: ${firstPlayer.name.uppercase()}"
            )
        )
        val afterLeadingAi = resolveAiDeploymentTurns(initialState)
        val readyState = if (afterLeadingAi.reserveUnits.isEmpty()) {
            transitionDeploymentToCombat(afterLeadingAi, afterLeadingAi.units)
        } else {
            afterLeadingAi
        }
        _battleState.value = recomputeSelectionOverlays(readyState)
        scheduleSplashAutoDismiss()
        _currentScreen.value = AppScreen.SKIRMISH_BATTLE
    }

    private fun spawnArmy(
        roster: List<RosterSlot>,
        templates: Map<String, UnitTemplate>,
        faction: Faction,
        ownerPlayerId: String,
        ownerPlayerName: String,
        startCols: List<Int>,
        facing: Facing,
        map: Array<Array<TerrainType>>,
        out: MutableList<BattleUnit>
    ) {
        val candidateSpots = buildSpawnCandidates(startCols, map)
        roster.forEachIndexed { index, slot ->
            val baseTpl = templates[slot.templateId] ?: return@forEachIndexed
            val tpl = baseTpl.resolveWeaponOption(slot.weaponOption)
            val pos = candidateSpots.getOrElse(index) { GridPos(startCols.first(), (index + 1).coerceIn(1, MapGenerator.GRID_H - 2)) }
            val heroFlag = isHeroTemplate(tpl)
            out.add(
                BattleUnit(
                    uid = "${faction.name}_${index}_${nextIdCounter++}",
                    template = tpl,
                    faction = faction,
                    x = pos.x,
                    y = pos.y,
                    facing = facing,
                    totalWounds = tpl.maxTotalWounds,
                    maxTotalWounds = tpl.maxTotalWounds,
                    moveCmLeft = tpl.moveCm.toFloat(),
                    worldX = pos.x.toFloat(),
                    worldY = pos.y.toFloat(),
                    facingDeg = facing.yawDegrees(),
                    ownerPlayerId = ownerPlayerId,
                    ownerPlayerName = ownerPlayerName,
                    isHero = heroFlag,
                    hasFeelNoPain = heroFlag || tpl.feelNoPainTarget != null
                )
            )
        }
    }

    fun returnToSetup() {
        val wasCoop = _battleState.value.isCoopMode
        aiJob?.cancel()
        actionJob?.cancel()
        splashDismissJob?.cancel()
        saveBannerJob?.cancel()
        sound.play(SoundType.CLICK)
        val inactive = _battleState.value.copy(
            active = false,
            summary = null,
            isAiThinking = false,
            isAnimating = false,
            turnSplash = null,
            saveBannerMessage = null,
            combatLogs = emptyList()
        )
        _battleState.value = inactive
        if (wasCoop) {
            syncCoopHostIfNeeded(inactive)
            resetOnlineCoopState()
            _currentScreen.value = AppScreen.COOP_LOBBY
        } else {
            _currentScreen.value = AppScreen.SKIRMISH_SETUP
        }
    }

    private fun shouldForwardToLanHost(fromLanClient: Boolean): Boolean =
        !fromLanClient && _battleState.value.isCoopMode && _coopState.value.networkRole == CoopNetworkRole.CLIENT

    private fun forwardClientAction(action: String, fill: (JSONObject) -> Unit = {}) {
        val payload = JSONObject().apply(fill)
        val unitUid = payload.optString("unitUid").takeIf { it.isNotBlank() } ?: _battleState.value.selectedUnitUid
        val targetUid = payload.optString("targetUid").takeIf { it.isNotBlank() }
        val wx = if (payload.has("wx")) payload.optDouble("wx").toFloat() else null
        val wy = if (payload.has("wy")) payload.optDouble("wy").toFloat() else null
        val cm = if (payload.has("cm")) payload.optDouble("cm").toFloat() else null
        val mode = if (payload.has("mode")) runCatching { WeaponMode.valueOf(payload.optString("mode")) }.getOrNull() else null
        val left = if (payload.has("left")) payload.optBoolean("left") else null
        onlineClientActionSender?.invoke(action, unitUid, targetUid, wx, wy, cm, mode, left)
    }

    fun selectReserveUnit(unitUid: String) {
        val state = _battleState.value
        if (!state.isDeploymentPhase || !state.canAcceptInput(false)) return
        val unit = state.reserveUnits.firstOrNull { it.uid == unitUid } ?: return
        if (state.isCoopMode && unit.ownerPlayerId != state.deploymentTurnPlayerId) return
        sound.play(SoundType.CLICK)
        _battleState.update { it.copy(selectedReserveUnitUid = unitUid) }
    }

    private fun pickNextDeployer(
        currentTeam: Int,
        reserves: List<BattleUnit>,
        turnOrder: List<CoopPlayer>
    ): Pair<String, Int>? {
        val team0Players = turnOrder.filter { it.isActive && it.id in listOf("p1", "p2") && reserves.any { u -> u.ownerPlayerId == it.id } }
        val team1Players = turnOrder.filter { it.isActive && it.id in listOf("p3", "p4") && reserves.any { u -> u.ownerPlayerId == it.id } }
        val aiHasReserves = reserves.any { it.ownerPlayerId == "AI" }

        fun nextTeam0(): Pair<String, Int>? {
            if (team0Players.isEmpty()) return null
            lastDeployTeam0Idx = (lastDeployTeam0Idx + 1) % team0Players.size
            return team0Players[lastDeployTeam0Idx].id to 0
        }

        fun nextTeam1(): Pair<String, Int>? {
            if (team1Players.isNotEmpty()) {
                lastDeployTeam1Idx = (lastDeployTeam1Idx + 1) % team1Players.size
                return team1Players[lastDeployTeam1Idx].id to 1
            }
            return if (aiHasReserves) "AI" to 1 else null
        }

        return if (currentTeam == 0) {
            nextTeam1() ?: nextTeam0()
        } else {
            nextTeam0() ?: nextTeam1()
        }
    }

    private fun isAiDeployOwner(ownerId: String?, turnOrder: List<CoopPlayer>): Boolean {
        if (ownerId == null) return false
        if (ownerId == "AI") return true
        return turnOrder.firstOrNull { it.id == ownerId }?.isAi == true
    }

    private fun resolveAiDeploymentTurns(initial: BattleUiState): BattleUiState {
        var currentUnits = initial.units
        var currentReserves = initial.reserveUnits
        var lastTeam = initial.deploymentTeamIndex
        var nextPid = initial.deploymentTurnPlayerId
        var nextTeam = initial.deploymentTeamIndex
        var safety = 0

        while (safety < 40 && nextPid != null && currentReserves.isNotEmpty() && isAiDeployOwner(nextPid, initial.coopTurnOrder)) {
            safety++
            val aiUnit = currentReserves.firstOrNull { it.ownerPlayerId == nextPid }
            if (aiUnit != null) {
                val aiTeam = if (nextPid in listOf("p1", "p2")) 0 else 1
                val cols = if (aiTeam == 0) {
                    listOf(4, 3, 5, 2, 1, 0)
                } else {
                    listOf(
                        MapGenerator.GRID_W - 5,
                        MapGenerator.GRID_W - 4,
                        MapGenerator.GRID_W - 6,
                        MapGenerator.GRID_W - 3,
                        MapGenerator.GRID_W - 2,
                        MapGenerator.GRID_W - 1
                    )
                }
                val candidates = buildSpawnCandidates(cols, initial.map.rows)
                val spot = candidates.firstOrNull { cand ->
                    currentUnits.none { it.isAlive && it.x == cand.x && it.y == cand.y }
                } ?: break
                val facing = if (aiTeam == 0) Facing.EAST else Facing.WEST
                val placedAi = aiUnit.copy(
                    x = spot.x,
                    y = spot.y,
                    worldX = spot.x.toFloat(),
                    worldY = spot.y.toFloat(),
                    facing = facing,
                    facingDeg = facing.yawDegrees()
                )
                currentUnits = TacticalRules.applyAuras(currentUnits + placedAi)
                currentReserves = currentReserves.filterNot { it.uid == aiUnit.uid }
                lastTeam = aiTeam
            }
            val nextPick = pickNextDeployer(lastTeam, currentReserves, initial.coopTurnOrder)
            nextPid = nextPick?.first
            nextTeam = nextPick?.second ?: lastTeam
        }

        if (nextPid == null || currentReserves.isEmpty()) {
            return initial.copy(
                units = currentUnits,
                reserveUnits = emptyList(),
                selectedReserveUnitUid = null,
                deploymentTurnPlayerId = null,
                deploymentTurnPlayerName = ""
            )
        }
        val nextPlayer = initial.coopTurnOrder.firstOrNull { it.id == nextPid }
        val nextReserve = currentReserves.firstOrNull { it.ownerPlayerId == nextPid }
        return initial.copy(
            units = currentUnits,
            reserveUnits = currentReserves,
            selectedReserveUnitUid = nextReserve?.uid,
            deploymentTurnPlayerId = nextPid,
            deploymentTurnPlayerName = nextPlayer?.name ?: nextPid,
            deploymentTeamIndex = nextTeam,
            activeFaction = nextPlayer?.faction ?: initial.activeFaction,
            activeCoopPlayerId = nextPid,
            activeCoopPlayerName = nextPlayer?.name ?: nextPid,
            focusGridPos = if (initial.autoFocusCamera && nextTeam != initial.deploymentTeamIndex) {
                GridPos(
                    if (nextTeam == 0) MapGenerator.DEPLOY_COLS / 2 else MapGenerator.GRID_W - 1 - MapGenerator.DEPLOY_COLS / 2,
                    MapGenerator.GRID_H / 2
                )
            } else initial.focusGridPos
        )
    }

    private fun transitionDeploymentToCombat(state: BattleUiState, deployedUnits: List<BattleUnit>): BattleUiState {
        val firstIdx = state.coopTurnOrder.indexOfFirst { p ->
            p.isActive && deployedUnits.any { it.ownerPlayerId == p.id && it.isAlive }
        }.takeIf { it >= 0 } ?: 0
        val firstPlayer = state.coopTurnOrder.getOrNull(firstIdx)
        val firstUnit = firstPlayer?.let { p -> deployedUnits.firstOrNull { it.ownerPlayerId == p.id && it.isAlive } }
        val isAiFirst = firstPlayer?.isAi == true
        val activeFac = firstPlayer?.faction ?: state.activeFaction
        return recomputeSelectionOverlays(
            state.copy(
                units = deployedUnits,
                reserveUnits = emptyList(),
                selectedReserveUnitUid = null,
                isDeploymentPhase = false,
                deploymentTurnPlayerId = null,
                deploymentTurnPlayerName = "",
                round = 1,
                activeFaction = activeFac,
                selectedUnitUid = firstUnit?.uid,
                coopTurnIndex = firstIdx,
                activeCoopPlayerId = firstPlayer?.id,
                activeCoopPlayerName = firstPlayer?.name ?: "",
                isAiThinking = isAiFirst,
                focusGridPos = if (state.autoFocusCamera) firstUnit?.pos else state.focusGridPos,
                turnSplash = buildCoopTurnSplash(
                    round = 1,
                    activeFaction = activeFac,
                    isPlayerTurn = !isAiFirst && firstPlayer?.id == state.localControlledPlayerId,
                    units = deployedUnits,
                    playerFaction = state.playerFaction,
                    enemyFaction = state.enemyFaction,
                    playerKills = 0,
                    enemyKills = 0,
                    commanderLabel = "BATTLE START • ${firstPlayer?.name?.uppercase() ?: "ROUND 1"}"
                )
            )
        )
    }

    private fun handleDeploymentTap(
        state: BattleUiState,
        wx: Float,
        wy: Float,
        fromLanClient: Boolean,
        deployUnitIndex: Int?,
        deployUnitUid: String? = null
    ) {
        val pos = GridPos(
            wx.roundToInt().coerceIn(0, MapGenerator.GRID_W - 1),
            wy.roundToInt().coerceIn(0, MapGenerator.GRID_H - 1)
        )
        val expectedOwner = state.deploymentTurnPlayerId
        val unitToDeploy = when {
            !deployUnitUid.isNullOrBlank() ->
                state.reserveUnits.firstOrNull { it.uid == deployUnitUid && (expectedOwner == null || it.ownerPlayerId == expectedOwner) }
            deployUnitIndex != null ->
                state.reserveUnits.getOrNull(deployUnitIndex)?.takeIf { expectedOwner == null || it.ownerPlayerId == expectedOwner }
            else -> null
        } ?: state.reserveUnits.firstOrNull {
            it.uid == state.selectedReserveUnitUid && (expectedOwner == null || it.ownerPlayerId == expectedOwner)
        } ?: state.reserveUnits.firstOrNull {
            expectedOwner == null || it.ownerPlayerId == expectedOwner
        } ?: return

        val teamIndex = state.deploymentTeamIndex
        if (!TacticalRules.isWithinDeploymentZone(pos.x, pos.y, teamIndex)) {
            val sideName = if (teamIndex == 0) "WEST" else "EAST"
            spawnFloatingText(pos, "DEPLOY IN $sideName ${MapGenerator.DEPLOY_COLS}-TILE ZONE", 0xFFFF4D58L)
            return
        }
        if (!MapGenerator.isWalkable(state.map.rows[pos.y][pos.x])) {
            spawnFloatingText(pos, "BLOCKED TILE", 0xFFFF4D58L)
            return
        }
        if (state.units.any { it.isAlive && it.x == pos.x && it.y == pos.y }) {
            spawnFloatingText(pos, "TILE OCCUPIED", 0xFFFF4D58L)
            return
        }

        if (shouldForwardToLanHost(fromLanClient)) {
            val idx = state.reserveUnits.indexOfFirst { it.uid == unitToDeploy.uid }.coerceAtLeast(0)
            forwardClientAction("DEPLOY_UNIT") {
                it.put("unitUid", unitToDeploy.uid)
                it.put("wx", wx.toDouble())
                it.put("wy", wy.toDouble())
                it.put("cm", idx.toDouble())
            }
            return
        }

        sound.play(SoundType.CLICK)
        val facing = if (teamIndex == 0) Facing.EAST else Facing.WEST
        val placed = unitToDeploy.copy(
            x = pos.x,
            y = pos.y,
            worldX = pos.x.toFloat(),
            worldY = pos.y.toFloat(),
            facing = facing,
            facingDeg = facing.yawDegrees()
        )
        val currentUnits = TacticalRules.applyAuras(state.units + placed)
        val currentReserves = state.reserveUnits.filterNot { it.uid == unitToDeploy.uid }
        spawnFloatingText(pos, "DEPLOYED!", 0xFF38D96CL)

        val nextPick = pickNextDeployer(teamIndex, currentReserves, state.coopTurnOrder)
        val afterPlayerDeploy = state.copy(
            units = currentUnits,
            reserveUnits = currentReserves,
            deploymentTurnPlayerId = nextPick?.first,
            deploymentTeamIndex = nextPick?.second ?: teamIndex
        )
        val afterAiDeploy = resolveAiDeploymentTurns(afterPlayerDeploy)

        if (afterAiDeploy.reserveUnits.isEmpty()) {
            sound.play(SoundType.TURN_HORN)
            val readyBattle = transitionDeploymentToCombat(afterAiDeploy, afterAiDeploy.units)
            _battleState.value = readyBattle
            syncCoopHostIfNeeded(readyBattle)
            scheduleSplashAutoDismiss()
            if (readyBattle.isAiThinking && readyBattle.activeCoopPlayerId != null) {
                runAiTurnLoop(readyBattle.activeFaction, aiOwnerId = readyBattle.activeCoopPlayerId)
            }
        } else {
            _battleState.value = afterAiDeploy
            syncCoopHostIfNeeded(afterAiDeploy)
        }
    }

    // --- BATTLE INTERACTION ---
    fun onTileTapped(pos: GridPos) {
        onWorldTapped(pos.x.toFloat(), pos.y.toFloat())
    }

    fun onWorldTapped(
        wx: Float,
        wy: Float,
        fromLanClient: Boolean = false,
        deployUnitIndex: Int? = null,
        deployUnitUid: String? = null
    ) {
        val state = _battleState.value
        if (!state.canAcceptInput(fromLanClient)) return

        if (state.isDeploymentPhase) {
            handleDeploymentTap(state, wx, wy, fromLanClient, deployUnitIndex, deployUnitUid)
            return
        }

        if (shouldForwardToLanHost(fromLanClient)) {
            forwardClientAction("TAP_WORLD") {
                it.put("wx", wx.toDouble())
                it.put("wy", wy.toDouble())
            }
            return
        }

        val pos = GridPos(
            wx.roundToInt().coerceIn(0, MapGenerator.GRID_W - 1),
            wy.roundToInt().coerceIn(0, MapGenerator.GRID_H - 1)
        )

        // 0. Check if Assault Terminator is in Teleport Strike mode
        val selected = state.selectedUnit
        if (selected != null && state.canCommandUnit(selected, fromLanClient) &&
            (selected.template.archetype == UnitArchetype.TERMINATOR || selected.template.archetype == UnitArchetype.CHAOS_TERMINATOR) &&
            state.weaponMode == WeaponMode.SKILL
        ) {
            if (pos in state.reachableTiles.keys) {
                launchAction {
                    performTeleport(selected.uid, pos)
                }
            } else {
                val dist = maxOf(abs(pos.x - selected.x), abs(pos.y - selected.y))
                val enemies = state.units.filter { it.isAlive && selected.isEnemyOf(it) }
                val minEnemy = enemies.minOfOrNull { maxOf(abs(pos.x - it.x), abs(pos.y - it.y)) } ?: 99
                when {
                    dist > 9 -> spawnFloatingText(pos, "MAX RANGE 9", 0xFFFF4D58L)
                    minEnemy <= 4 -> spawnFloatingText(pos, "TOO CLOSE TO ENEMY (MIN 5)", 0xFFFF4D58L)
                    !MapGenerator.isWalkable(state.map.rows[pos.y][pos.x]) -> spawnFloatingText(pos, "BLOCKED TILE", 0xFFFF4D58L)
                    else -> spawnFloatingText(pos, "OCCUPIED TILE", 0xFFFF4D58L)
                }
            }
            return
        }

        // 0b. Check if Biovore is in Seed Spore Mine mode
        if (selected != null && state.canCommandUnit(selected, fromLanClient) &&
            selected.template.archetype == UnitArchetype.BIOVORE &&
            state.weaponMode == WeaponMode.SKILL
        ) {
            if (pos in state.reachableTiles.keys) {
                launchAction {
                    performSeedSporeMine(selected.uid, pos)
                }
            } else {
                val dist = maxOf(abs(pos.x - selected.x), abs(pos.y - selected.y))
                val enemies = state.units.filter { it.isAlive && selected.isEnemyOf(it) }
                val minEnemyCm = enemies.minOfOrNull {
                    hypot(pos.x - it.worldX, pos.y - it.worldY) * TacticalRules.CM_PER_TILE
                } ?: 999f
                when {
                    dist > 8 -> spawnFloatingText(pos, "MAX RANGE 8", 0xFFFF4D58L)
                    minEnemyCm < 7.95f -> spawnFloatingText(pos, "TOO CLOSE TO ENEMY (MIN 8CM)", 0xFFFF4D58L)
                    !MapGenerator.isWalkable(state.map.rows[pos.y][pos.x]) -> spawnFloatingText(pos, "BLOCKED TILE", 0xFFFF4D58L)
                    else -> spawnFloatingText(pos, "OCCUPIED TILE", 0xFFFF4D58L)
                }
            }
            return
        }

        // 1. Check if tapped an alive unit (model base footprint, continuous center hitbox, or tile match)
        val unitHit = state.units
            .filter { it.isAlive }
            .minByOrNull { TacticalRules.minPointToModelEdgeTiles(it, wx, wy, state.units) }
            ?.takeIf {
                TacticalRules.minPointToModelEdgeTiles(it, wx, wy, state.units) < 0.36f ||
                    hypot(it.worldX - wx, it.worldY - wy) < 0.65f ||
                    it.pos == pos
            }

        if (unitHit != null) {
            val activeTeam = if (state.isCoopMode) {
                if (state.activeCoopPlayerId in listOf("p1", "p2", null)) 0 else 1
            } else null
            val isFriendlyUnit = if (state.isCoopMode) {
                unitHit.effectiveTeam == activeTeam
            } else {
                unitHit.faction == state.activeFaction
            }
            if (state.canCommandUnit(unitHit, fromLanClient)) {
                val effectiveHit = if (unitHit.uid == state.selectedUnitUid) {
                    val partnerUid = unitHit.attachedLeaderUid ?: unitHit.bodyguardUid
                    state.units.firstOrNull { it.uid == partnerUid && it.isAlive && state.canCommandUnit(it, fromLanClient) } ?: unitHit
                } else {
                    unitHit
                }
                sound.play(SoundType.CLICK)
                val updated = state.copy(
                    selectedUnitUid = effectiveHit.uid,
                    weaponMode = defaultWeaponModeFor(effectiveHit, state.units),
                    selectedDarkPact = DarkPactChoice.NONE,
                    moveModeActive = false,
                    movePreview = null,
                    targetPreview = null,
                    chargeModeActive = false,
                    chargePreview = null,
                    focusGridPos = if (state.autoFocusCamera) effectiveHit.pos else state.focusGridPos
                )
                val ready = recomputeSelectionOverlays(updated)
                _battleState.value = ready
                syncCoopHostIfNeeded(ready)
                return
            } else if (isFriendlyUnit) {
                spawnFloatingText(pos, "ALLY: ${unitHit.ownerPlayerName.uppercase()}", 0xFF64DFDFL)
                return
            } else if (state.chargeModeActive) {
                val sel = state.selectedUnit ?: return
                val cPreview = TacticalRules.findChargeEngagementSpot(sel, unitHit, state.units, state.map.rows)
                if (cPreview != null) {
                    sound.play(SoundType.CLICK)
                    _battleState.update {
                        it.copy(
                            chargePreview = cPreview,
                            movePreview = null,
                            targetPreview = null
                        )
                    }
                    syncCoopHostIfNeeded(_battleState.value)
                } else {
                    val minEdgeDist = TacticalRules.minModelEdgeDistanceTiles(sel, sel.worldX, sel.worldY, unitHit, state.units)
                    val hasWrath = sel.wrathChargeBonusDice > 0 || (TacticalRules.partnerOf(sel, state.units)?.wrathChargeBonusDice ?: 0) > 0
                    val maxChargeCm = 12.0f + (if (hasWrath) 6.0f else 0f)
                    val msg = when {
                        unitHit.isCloaked -> "CHAMELEONIC CLOAK: UNTARGETABLE"
                        !sel.canCharge -> if (sel.hasAdvanced) "NO CHARGE AFTER ADVANCE" else "ALREADY CHARGED"
                        TacticalRules.isWithinMeleeReach(sel, unitHit, state.units) -> "ALREADY IN MELEE"
                        (minEdgeDist - TacticalRules.MELEE_REACH_TILES) * TacticalRules.CM_PER_TILE > maxChargeCm + 0.05f -> "OUT OF ${maxChargeCm.toInt()} CM CHARGE"
                        else -> "NO CHARGE PATH"
                    }
                    spawnFloatingText(pos, msg, 0xFFFF4D58L)
                }
                return
            } else if (!state.moveModeActive) {
                val sel = state.selectedUnit ?: return
                if (!state.canCommandUnit(sel, fromLanClient)) return
                if (unitHit.isCloaked) {
                    spawnFloatingText(pos, "CHAMELEONIC CLOAK: UNTARGETABLE", 0xFF4CC9F0L)
                    return
                }
                val pactChoice = if (TacticalRules.hasDarkPactPassive(sel, state.units)) state.selectedDarkPact else DarkPactChoice.NONE
                val preview = TacticalRules.canTarget(sel, unitHit, state.weaponMode, state.map.rows, state.units, pactChoice)
                if (preview != null && preview.inRange && preview.hasLos) {
                    sound.play(SoundType.CLICK)
                    _battleState.update { it.copy(targetPreview = preview, movePreview = null) }
                    syncCoopHostIfNeeded(_battleState.value)
                } else {
                    val isEngaged = TacticalRules.isEngagedInMelee(sel, state.units)
                    val isMeleeStrike = TacticalRules.effectiveIsMelee(sel, state.weaponMode, unitHit, allUnits = state.units)
                    val hasPistolPrivilege = (state.weaponMode == WeaponMode.PISTOL && sel.template.pistolIsPistol) ||
                        sel.template.mainWeaponPistol ||
                        (state.weaponMode == WeaponMode.AUX_RANGED && sel.template.auxRangedProfile?.pistol == true)
                    val canShootWhileEngaged = hasPistolPrivilege || sel.isMonsterOrVehicle
                    val reason = when {
                        sel.skillCooldownLeft > 0 && state.weaponMode == WeaponMode.SKILL -> "ON COOLDOWN"
                        sel.pistolCooldownLeft > 0 && state.weaponMode == WeaponMode.PISTOL -> "ON COOLDOWN"
                        isEngaged && !isMeleeStrike && !canShootWhileEngaged -> "IN MELEE: PISTOL/MELEE ONLY"
                        !TacticalRules.canUseMode(sel, state.weaponMode, state.units) -> when {
                            state.weaponMode == WeaponMode.EXTRA_MELEE && sel.hasFought -> "EXTRA LOCKED: MAIN MELEE ALREADY FOUGHT"
                            state.weaponMode == WeaponMode.EXTRA_MELEE && sel.hasUsedExtraMelee -> "EXTRA ATTACK ALREADY USED"
                            state.weaponMode == WeaponMode.EXTRA_MELEE && sel.hasAdvanced -> "NO MELEE AFTER ADVANCE"
                            sel.hasAdvanced && state.weaponMode == WeaponMode.PISTOL -> "NO PISTOL AFTER ADVANCE"
                            sel.hasAdvanced && state.weaponMode == WeaponMode.AUX_RANGED && sel.template.auxRangedProfile?.assault != true -> "NO SHOOT AFTER ADVANCE"
                            sel.hasAdvanced && state.weaponMode == WeaponMode.AUX_RANGED_2 && sel.template.auxRangedProfile2?.assault != true -> "NO SHOOT AFTER ADVANCE"
                            sel.hasAdvanced && !sel.template.mainWeaponAssault -> "NO SHOOT AFTER ADVANCE"
                            sel.hasCharged -> "MELEE ONLY AFTER CHARGE"
                            TacticalRules.modeUsesMelee(sel, state.weaponMode) -> "ALREADY FOUGHT"
                            else -> "ALREADY SHOT"
                        }
                        preview == null -> "UNAVAILABLE"
                        !preview.inRange -> "OUT OF RANGE"
                        else -> "NO LOS"
                    }
                    spawnFloatingText(pos, reason, 0xFF9AA3B2L)
                }
                return
            }
        }

        // 2. Ground tap -> Charge mode guard or continuous cm movement preview
        val sel = state.selectedUnit ?: return
        if (!state.canCommandUnit(sel, fromLanClient)) return

        if (state.chargeModeActive) {
            spawnFloatingText(pos, "TAP ENEMY WITHIN 12 CM", 0xFFFFB703L)
            return
        }

        if (sel.isCloaked) {
            spawnFloatingText(pos, "CLOAKED: CANNOT MOVE!", 0xFF4CC9F0L)
            return
        }

        if (TacticalRules.isEngagedInMelee(sel, state.units)) {
            spawnFloatingText(pos, "MELEE DUEL LOCK: KILL FOE FIRST!", 0xFFFF4D58L)
            return
        }

        if (sel.moveCmLeft < 0.25f) {
            spawnFloatingText(pos, "0.0 CM LEFT", 0xFF9AA3B2L)
            return
        }

        val clampedX = wx.coerceIn(0f, (MapGenerator.GRID_W - 1).toFloat())
        val clampedY = wy.coerceIn(0f, (MapGenerator.GRID_H - 1).toFloat())
        val preview = TacticalRules.computeCmMovePreview(sel, clampedX, clampedY, state.units, state.map.rows)
        if (preview != null) {
            sound.play(SoundType.CLICK)
            _battleState.update {
                it.copy(
                    movePreview = preview,
                    targetPreview = null
                )
            }
            syncCoopHostIfNeeded(_battleState.value)
        } else {
            val rawCenterDist = hypot(clampedX - sel.worldX, clampedY - sel.worldY)
            val leadProj = if (rawCenterDist > 0.001f) {
                TacticalRules.leadingModelProjectionTiles(
                    sel,
                    (clampedX - sel.worldX) / rawCenterDist,
                    (clampedY - sel.worldY) / rawCenterDist,
                    state.units
                )
            } else 0f
            val effectiveDistTiles = if (rawCenterDist > leadProj + 0.05f) {
                rawCenterDist - leadProj
            } else {
                rawCenterDist
            }
            val effectiveDistCm = effectiveDistTiles * TacticalRules.CM_PER_TILE
            val msg = if (effectiveDistCm > sel.moveCmLeft + 0.05f) {
                "OUT OF CM (${"%.1f".format(sel.moveCmLeft)} cm)"
            } else {
                "BLOCKED"
            }
            spawnFloatingText(pos, msg, 0xFFFF4D58L)
        }
    }

    fun toggleMoveMode(fromLanClient: Boolean = false, desiredActive: Boolean? = null) {
        val state = _battleState.value
        if (!state.canAcceptInput(fromLanClient) || state.isDeploymentPhase) return
        if (shouldForwardToLanHost(fromLanClient)) {
            forwardClientAction("TOGGLE_MOVE") { it.put("left", !state.moveModeActive) }
            return
        }
        val selected = resolveCommandableUnit(state, fromLanClient) ?: return
        if (selected.seededThisTurn) {
            spawnFloatingText(selected.pos, "SEEDED THIS TURN: CHARGE ONLY!", 0xFFFFB703L)
            return
        }
        if (selected.isCloaked) {
            spawnFloatingText(selected.pos, "CLOAKED: CANNOT MOVE!", 0xFF4CC9F0L)
            return
        }
        if (TacticalRules.isEngagedInMelee(selected, state.units)) {
            spawnFloatingText(selected.pos, "LOCKED IN MELEE: KILL ENEMY FIRST!", 0xFFFF4D58L)
            return
        }
        sound.play(SoundType.CLICK)
        _battleState.update { st ->
            val next = desiredActive ?: !st.moveModeActive
            recomputeSelectionOverlays(
                st.copy(
                    selectedUnitUid = selected.uid,
                    moveModeActive = next,
                    movePreview = if (next) st.movePreview else null,
                    chargeModeActive = false,
                    chargePreview = null,
                    targetPreview = null
                )
            )
        }
        syncCoopHostIfNeeded(_battleState.value)
    }

    fun advanceMove(fromLanClient: Boolean = false) {
        val state = _battleState.value
        if (!state.canAcceptInput(fromLanClient) || state.isDeploymentPhase) return
        if (shouldForwardToLanHost(fromLanClient)) {
            forwardClientAction("ADVANCE")
            return
        }
        val selected = resolveCommandableUnit(state, fromLanClient) ?: return
        if (!TacticalRules.canAdvance(selected, state.units)) {
            val msg = when {
                selected.isCloaked -> "CLOAKED: CANNOT ADVANCE!"
                selected.seededThisTurn -> "SEEDED THIS TURN: CANNOT ADVANCE!"
                TacticalRules.isEngagedInMelee(selected, state.units) -> "LOCKED IN MELEE: CANNOT ADVANCE!"
                else -> "CANNOT ADVANCE"
            }
            spawnFloatingText(selected.pos, msg, 0xFFFF4D58L)
            return
        }
        sound.play(SoundType.CLICK)
        val advRes = TacticalRules.resolveAdvance(selected)
        val partnerUid = selected.attachedLeaderUid ?: selected.bodyguardUid
        val updatedUnits = state.units.map { u ->
            if (u.uid != selected.uid && u.uid != partnerUid) u
            else {
                val canAssault = TacticalRules.hasEffectivePassive(u, "assault_intercessors", state.units) || u.template.mainWeaponAssault
                val advTag = when {
                    advRes.isAutoNoRoll -> "ADVANCE AUTO +${advRes.bonusCm.toInt()} cm (NO SHOOT/CHRG)"
                    advRes.impaledPenalty -> "ADVANCE +${advRes.roll} cm (${advRes.rawRoll}-2 IMPALED)"
                    canAssault -> "ADVANCE +${advRes.roll} cm (ASSAULT)"
                    else -> "ADVANCE +${advRes.roll} cm (NO SHOOT/CHRG)"
                }
                u.copy(
                    moveCmLeft = u.moveCmLeft + advRes.bonusCm,
                    hasAdvanced = true,
                    activeBuffLabel = advTag
                )
            }
        }
        val floatMsg = when {
            advRes.isAutoNoRoll -> "RELENTLESS SLAUGHTER: AUTO +${advRes.bonusCm.toInt()} cm"
            advRes.impaledPenalty -> "ADVANCE +${advRes.roll} cm (${advRes.rawRoll}-2 IMPALED)"
            else -> "ADVANCE +${advRes.roll} cm (+${advRes.bonusCm.toInt()} cm)"
        }
        spawnFloatingText(selected.pos, floatMsg, if (advRes.impaledPenalty) 0xFFFFB703L else 0xFF38D96CL)
        val advLog = CombatLogEntry(
            id = nextIdCounter++,
            round = state.round,
            faction = selected.faction,
            title = "${selected.template.name.uppercase()} • ADVANCE",
            subtitle = when {
                advRes.isAutoNoRoll -> "RELENTLESS SLAUGHTER • AUTO"
                advRes.impaledPenalty -> "MOVEMENT PHASE • 1D6 (-2 IMPALED)"
                else -> "MOVEMENT PHASE • 1D6"
            },
            steps = listOf(
                DiceStepDetail(
                    phaseName = "ADVANCE",
                    stepLabel = when {
                        advRes.isAutoNoRoll -> "AUTO ADVANCE (+6\" NO ROLL)"
                        advRes.impaledPenalty -> "1D6-2 ADVANCE"
                        else -> "1D6 ADVANCE"
                    },
                    targetNeeded = 1,
                    rolled = if (advRes.isAutoNoRoll) 0 else 1,
                    passed = 1,
                    failed = 0,
                    diceValues = if (advRes.isAutoNoRoll) emptyList() else listOf(advRes.rawRoll),
                    note = when {
                        advRes.isAutoNoRoll -> "NO ADVANCE ROLL • NO SHOOT/CHRG"
                        advRes.impaledPenalty -> "RAW ${advRes.rawRoll} -2 IMPALED = +${advRes.roll} cm"
                        selected.template.mainWeaponAssault -> "ASSAULT OK"
                        else -> "NO SHOOT/CHRG"
                    }
                )
            ),
            resultSummary = if (advRes.isAutoNoRoll) "+${advRes.bonusCm.toInt()} cm Move (AUTO)" else "+${advRes.roll} cm Move",
            isSuccess = true
        )
        val nextState = state.copy(
            units = updatedUnits,
            weaponMode = WeaponMode.MAIN,
            moveModeActive = true,
            chargeModeActive = false,
            chargePreview = null,
            movePreview = null,
            targetPreview = null,
            combatLogs = appendCombatLogs(state.combatLogs, listOf(advLog))
        )
        val ready = recomputeSelectionOverlays(nextState)
        _battleState.value = ready
        syncCoopHostIfNeeded(ready)
    }

    fun toggleChargeMode(fromLanClient: Boolean = false, desiredActive: Boolean? = null) {
        val state = _battleState.value
        if (!state.canAcceptInput(fromLanClient) || state.isDeploymentPhase) return
        if (shouldForwardToLanHost(fromLanClient)) {
            forwardClientAction("TOGGLE_CHARGE") { it.put("left", !state.chargeModeActive) }
            return
        }
        val selected = resolveCommandableUnit(state, fromLanClient) ?: return
        val inMelee = TacticalRules.isEngagedInMelee(selected, state.units)
        if (inMelee || !selected.canCharge) {
            val msg = when {
                selected.isCloaked -> "CLOAKED: CANNOT CHARGE!"
                inMelee -> "LOCKED IN MELEE: DUEL ACTIVE!"
                selected.hasAdvanced -> "NO CHARGE AFTER ADVANCE"
                selected.hasCharged -> "ALREADY CHARGED"
                else -> "ALREADY FOUGHT"
            }
            spawnFloatingText(selected.pos, msg, 0xFFFF4D58L)
            return
        }
        sound.play(SoundType.CLICK)
        val next = desiredActive ?: !state.chargeModeActive
        val nextState = state.copy(
            selectedUnitUid = selected.uid,
            chargeModeActive = next,
            chargePreview = null,
            moveModeActive = false,
            movePreview = null,
            targetPreview = null,
            weaponMode = WeaponMode.MAIN
        )
        val ready = recomputeSelectionOverlays(nextState)
        _battleState.value = ready
        syncCoopHostIfNeeded(ready)
    }

    fun cancelChargePreview(fromLanClient: Boolean = false) {
        val state = _battleState.value
        if (!state.canAcceptInput(fromLanClient)) return
        if (shouldForwardToLanHost(fromLanClient)) {
            forwardClientAction("CANCEL_CHARGE")
            return
        }
        sound.play(SoundType.CLICK)
        _battleState.update { it.copy(chargePreview = null) }
        syncCoopHostIfNeeded(_battleState.value)
    }

    fun confirmChargeRoll(fromLanClient: Boolean = false) {
        val state = _battleState.value
        if (!state.canAcceptInput(fromLanClient) || state.isDeploymentPhase) return
        if (shouldForwardToLanHost(fromLanClient)) {
            forwardClientAction("CONFIRM_CHARGE")
            return
        }
        val selected = state.selectedUnit ?: return
        if (!state.canCommandUnit(selected, fromLanClient)) return
        val preview = state.chargePreview ?: return
        launchAction {
            executeChargeAttempt(selected.uid, preview)
        }
    }

    private suspend fun executeChargeAttempt(unitUid: String, preview: ChargePreview) {
        val state = _battleState.value
        val charger = state.units.firstOrNull { it.uid == unitUid && it.isAlive } ?: return
        val d1 = Random.nextInt(1, 7)
        val d2 = Random.nextInt(1, 7)
        val chargeBonus = TacticalRules.chargeRollBonus(charger, state.units)
        val total = d1 + d2 + chargeBonus
        val chargeSuccess = total >= preview.requiredRoll
        val bonusSuffix = when {
            chargeBonus > 0 -> "+$chargeBonus"
            chargeBonus < 0 -> "$chargeBonus"
            else -> ""
        }
        val rollExpr = if (chargeBonus != 0) "$d1+$d2$bonusSuffix=$total" else "$d1+$d2=$total"
        val bonusReason = buildList {
            if (TacticalRules.hasEffectivePassive(charger, "plaguebearers", state.units) || charger.isPlaguebearer) add("+1 NURGLE")
            if (charger.impaledTurnsLeft > 0) add("-2 IMPALED")
        }.joinToString(" ")
        val chargeLog = CombatLogEntry(
            id = nextIdCounter++,
            round = state.round,
            faction = charger.faction,
            title = "${charger.template.name.uppercase()} ▸ ${preview.targetName.uppercase()}",
            subtitle = "CHARGE • ${"%.1f".format(preview.distanceCm)} cm (NEED ${preview.requiredRoll}+)",
            steps = listOf(
                DiceStepDetail(
                    phaseName = "CHARGE",
                    stepLabel = if (chargeBonus != 0) "2D6$bonusSuffix (${preview.requiredRoll}+)" else "2D6 (${preview.requiredRoll}+)",
                    targetNeeded = preview.requiredRoll,
                    rolled = 2,
                    passed = if (chargeSuccess) 1 else 0,
                    failed = if (chargeSuccess) 0 else 1,
                    diceValues = listOf(d1, d2),
                    note = if (chargeBonus != 0) "RAW ${d1 + d2} $bonusSuffix ($bonusReason) = $total" else "TOTAL $total"
                )
            ),
            resultSummary = if (chargeSuccess) "CHARGE SUCCESS ($rollExpr)" else "CHARGE FAILED ($rollExpr)",
            isSuccess = chargeSuccess
        )

        if (chargeSuccess) {
            sound.play(SoundType.MELEE)
            spawnFloatingText(charger.pos, "CHARGE $rollExpr! (${preview.requiredRoll}+)", 0xFFFFD166L)
            _battleState.update { st -> st.copy(combatLogs = appendCombatLogs(st.combatLogs, listOf(chargeLog))) }
            performChargeDash(unitUid, preview)
        } else {
            sound.play(SoundType.CLICK)
            spawnFloatingText(charger.pos, "CHARGE FAIL $rollExpr (${preview.requiredRoll}+)", 0xFFFF4D58L)
            val partnerUid = charger.attachedLeaderUid ?: charger.bodyguardUid
            val updatedUnits = state.units.map { u ->
                if (u.uid != unitUid && u.uid != partnerUid) u else u.copy(hasCharged = true, moveCmLeft = 0f)
            }
            val next = recomputeSelectionOverlays(
                state.copy(
                    units = updatedUnits,
                    chargeModeActive = false,
                    chargePreview = null,
                    chargeableUids = emptySet(),
                    combatLogs = appendCombatLogs(state.combatLogs, listOf(chargeLog))
                )
            )
            _battleState.value = next
            syncCoopHostIfNeeded(next)
        }
    }

    private suspend fun performChargeDash(unitUid: String, preview: ChargePreview) {
        val stateBefore = _battleState.value
        val unit = stateBefore.units.firstOrNull { it.uid == unitUid && it.isAlive } ?: return
        val partnerUid = unit.attachedLeaderUid ?: unit.bodyguardUid
        val target = stateBefore.units.firstOrNull { it.uid == preview.targetUid && it.isAlive }
        if (preview.path.isEmpty()) return

        val destGrid = GridPos(
            preview.destinationX.roundToInt().coerceIn(0, MapGenerator.GRID_W - 1),
            preview.destinationY.roundToInt().coerceIn(0, MapGenerator.GRID_H - 1)
        )

        if (unit.template.archetype == UnitArchetype.BRUTALIS_DREADNOUGHT) {
            spawnFloatingText(unit.pos, "⚡ BRUTALIS CHARGE: +2S +1AP!", 0xFFFFB703L)
        }

        _battleState.update { state ->
            val updatedUnits = state.units.map { u ->
                if (u.uid != unitUid && u.uid != partnerUid) u
                else {
                    val isBrutalis = u.template.archetype == UnitArchetype.BRUTALIS_DREADNOUGHT
                    u.copy(
                        hasCharged = true,
                        moveCmLeft = 0f,
                        brutalisChargeBuffActive = isBrutalis,
                        activeBuffLabel = if (isBrutalis) {
                            "BRUTALIS +2S +1AP • STK ${u.brutalisAttackStacks}/4"
                        } else {
                            "CHARGED"
                        }
                    )
                }
            }
            state.copy(
                units = updatedUnits,
                weaponMode = if (unit.canFireAllRanged && unit.template.isRangedMain) WeaponMode.MELEE else WeaponMode.MAIN,
                moveModeActive = false,
                movePreview = null,
                chargeModeActive = false,
                chargePreview = null,
                chargeableUids = emptySet(),
                reachableTiles = emptyMap(),
                moveParents = emptyMap(),
                attackableUids = emptySet(),
                targetPreview = null,
                isAnimating = true
            )
        }

        try {
            var curX = unit.worldX
            var curY = unit.worldY
            for (wp in preview.path) {
                val segLen = hypot(wp.x - curX, wp.y - curY)
                if (segLen < 0.01f) continue
                val subSteps = (segLen / 0.35f).roundToInt().coerceAtLeast(1)
                val segDeg = TacticalRules.angleDegToward(curX, curY, wp.x, wp.y)
                val segFacing = TacticalRules.nearestFacingFromDeg(segDeg)
                for (s in 1..subSteps) {
                    delay(48L)
                    val t = s / subSteps.toFloat()
                    val nx = curX + (wp.x - curX) * t
                    val ny = curY + (wp.y - curY) * t
                    val gx = nx.roundToInt().coerceIn(0, MapGenerator.GRID_W - 1)
                    val gy = ny.roundToInt().coerceIn(0, MapGenerator.GRID_H - 1)
                    _battleState.update { st ->
                        val updatedUnits = st.units.map { u ->
                            if (u.uid != unitUid && u.uid != partnerUid) u
                            else u.copy(
                                worldX = nx,
                                worldY = ny,
                                x = gx,
                                y = gy,
                                facing = segFacing,
                                facingDeg = segDeg
                            )
                        }
                        st.copy(
                            units = updatedUnits,
                            focusGridPos = if (st.autoFocusCamera) GridPos(gx, gy) else st.focusGridPos
                        )
                    }
                }
                curX = wp.x
                curY = wp.y
            }

            val finalFacingDeg = if (target != null) {
                TacticalRules.angleDegToward(preview.destinationX, preview.destinationY, target.worldX, target.worldY)
            } else unit.facingDeg
            val finalFacing = TacticalRules.nearestFacingFromDeg(finalFacingDeg)

            _battleState.update { state ->
                val alignedUnits = state.units.map { u ->
                    if (u.uid != unitUid && u.uid != partnerUid) u
                    else u.copy(
                        x = destGrid.x,
                        y = destGrid.y,
                        worldX = preview.destinationX,
                        worldY = preview.destinationY,
                        facing = finalFacing,
                        facingDeg = finalFacingDeg
                    )
                }
                val withAuras = TacticalRules.applyAuras(alignedUnits)
                val updatedUnit = withAuras.firstOrNull { it.uid == unitUid }
                val updatedTarget = target?.let { t -> withAuras.firstOrNull { it.uid == t.uid && it.isAlive } }
                val postChargeMode = if (updatedUnit != null && updatedUnit.canFireAllRanged && updatedUnit.template.isRangedMain) {
                    WeaponMode.MELEE
                } else {
                    WeaponMode.MAIN
                }
                val autoTargetPreview = if (state.isPlayerTurn && updatedUnit != null && updatedTarget != null) {
                    TacticalRules.canTarget(updatedUnit, updatedTarget, postChargeMode, state.map.rows, withAuras)
                        ?.takeIf { it.inRange }
                } else null

                recomputeSelectionOverlays(
                    state.copy(
                        units = withAuras,
                        weaponMode = postChargeMode,
                        isAnimating = false,
                        targetPreview = autoTargetPreview,
                        focusGridPos = if (state.autoFocusCamera) destGrid else state.focusGridPos
                    )
                )
            }
            syncCoopHostIfNeeded(_battleState.value)
        } finally {
            var unlocked = false
            _battleState.update { st ->
                if (st.isAnimating) {
                    unlocked = true
                    recomputeSelectionOverlays(st.copy(isAnimating = false))
                } else st
            }
            if (unlocked) {
                syncCoopHostIfNeeded(_battleState.value)
            }
        }
    }

    fun setCmStep(stepCm: Float, fromLanClient: Boolean = false) {
        val state = _battleState.value
        if (!state.canAcceptInput(fromLanClient)) return
        if (shouldForwardToLanHost(fromLanClient)) {
            forwardClientAction("SET_CM") { it.put("cm", stepCm.toDouble()) }
            return
        }
        sound.play(SoundType.CLICK)
        _battleState.update { it.copy(cmStepChoice = stepCm) }
        syncCoopHostIfNeeded(_battleState.value)
    }

    fun walkForwardCm(fromLanClient: Boolean = false) {
        val state = _battleState.value
        if (!state.canAcceptInput(fromLanClient) || state.isDeploymentPhase) return
        if (shouldForwardToLanHost(fromLanClient)) {
            forwardClientAction("WALK_CM")
            return
        }
        val selected = resolveCommandableUnit(state, fromLanClient) ?: return
        if (selected.seededThisTurn) {
            spawnFloatingText(selected.pos, "SEEDED THIS TURN: CHARGE ONLY!", 0xFFFFB703L)
            return
        }
        if (selected.isCloaked) {
            spawnFloatingText(selected.pos, "CLOAKED: CANNOT MOVE!", 0xFF4CC9F0L)
            return
        }
        if (TacticalRules.isEngagedInMelee(selected, state.units)) {
            spawnFloatingText(selected.pos, "LOCKED IN MELEE: CANNOT MOVE!", 0xFFFF4D58L)
            return
        }
        val requested = if (state.cmStepChoice <= 0f) selected.moveCmLeft else state.cmStepChoice
        val preview = TacticalRules.computeForwardCmPreview(selected, requested, state.units, state.map.rows)
        if (preview == null) {
            spawnFloatingText(
                selected.pos,
                if (selected.moveCmLeft < 0.2f) "0.0 CM LEFT" else "PATH BLOCKED",
                0xFFFF4D58L
            )
            return
        }
        launchAction {
            performContinuousMove(selected.uid, preview)
        }
    }

    fun confirmMovePreview(fromLanClient: Boolean = false) {
        val state = _battleState.value
        if (!state.canAcceptInput(fromLanClient) || state.isDeploymentPhase) return
        if (shouldForwardToLanHost(fromLanClient)) {
            forwardClientAction("CONFIRM_MOVE")
            return
        }
        val selected = state.selectedUnit ?: return
        if (!state.canCommandUnit(selected, fromLanClient)) return
        if (selected.isCloaked) {
            _battleState.update { it.copy(movePreview = null, moveModeActive = false) }
            spawnFloatingText(selected.pos, "CLOAKED: CANNOT MOVE!", 0xFF4CC9F0L)
            return
        }
        if (TacticalRules.isEngagedInMelee(selected, state.units)) {
            _battleState.update { it.copy(movePreview = null, moveModeActive = false) }
            spawnFloatingText(selected.pos, "LOCKED IN MELEE!", 0xFFFF4D58L)
            return
        }
        val preview = state.movePreview ?: return
        launchAction {
            performContinuousMove(selected.uid, preview)
        }
    }

    fun cancelMovePreview(fromLanClient: Boolean = false) {
        val state = _battleState.value
        if (!state.canAcceptInput(fromLanClient)) return
        if (shouldForwardToLanHost(fromLanClient)) {
            forwardClientAction("CANCEL_MOVE")
            return
        }
        sound.play(SoundType.CLICK)
        _battleState.update { it.copy(movePreview = null) }
        syncCoopHostIfNeeded(_battleState.value)
    }

    private suspend fun performTeleport(unitUid: String, dest: GridPos) {
        val state = _battleState.value
        val unit = state.units.firstOrNull { it.uid == unitUid && it.isAlive } ?: return
        val startPos = unit.pos

        sound.play(SoundType.WARP_BEACON)
        val beaconVfx = ProjectileVfx(
            id = nextIdCounter++,
            fromX = unit.worldX,
            fromY = unit.worldY,
            toX = dest.x.toFloat(),
            toY = dest.y.toFloat(),
            colorArgb = 0xFF4CC9F0L,
            isTeleportBeacon = true,
            startTimeMs = System.currentTimeMillis()
        )
        _battleState.value = state.copy(
            weaponMode = WeaponMode.MAIN,
            moveModeActive = false,
            movePreview = null,
            reachableTiles = emptyMap(),
            moveParents = emptyMap(),
            attackableUids = emptySet(),
            targetPreview = null,
            isAnimating = true,
            focusGridPos = if (state.autoFocusCamera) dest else state.focusGridPos,
            projectiles = state.projectiles + beaconVfx
        )
        try {
            spawnFloatingText(dest, "TELEPORT BEACON...", 0xFF4CC9F0L)
            delay(500L)

            sound.play(SoundType.WARP_STRIKE)
            val lightningVfx = ProjectileVfx(
                id = nextIdCounter++,
                fromX = dest.x.toFloat(),
                fromY = dest.y.toFloat(),
                toX = dest.x.toFloat(),
                toY = dest.y.toFloat(),
                colorArgb = 0xFFFFFFFFL,
                isWarpLightning = true,
                startTimeMs = System.currentTimeMillis()
            )
            spawnFloatingText(startPos, "WARP OUT", 0xFF64DFDFL)
            spawnFloatingText(dest, "TELEPORT STRIKE!", 0xFF48CAE4L)

            val updatedUnits = _battleState.value.units.map { u ->
                if (u.uid != unitUid) u
                else {
                    val nextFacing = TacticalRules.facingToward(u.pos, dest)
                    val nextDeg = TacticalRules.angleDegToward(u.worldX, u.worldY, dest.x.toFloat(), dest.y.toFloat())
                    u.copy(
                        x = dest.x,
                        y = dest.y,
                        worldX = dest.x.toFloat(),
                        worldY = dest.y.toFloat(),
                        facing = nextFacing,
                        facingDeg = nextDeg,
                        moveCmLeft = 0f,
                        skillCooldownLeft = u.template.skillCooldown
                    )
                }
            }
            val withAuras = TacticalRules.applyAuras(updatedUnits)
            _battleState.value = recomputeSelectionOverlays(
                _battleState.value.copy(
                    units = withAuras,
                    isAnimating = false,
                    focusGridPos = if (_battleState.value.autoFocusCamera) dest else _battleState.value.focusGridPos,
                    projectiles = _battleState.value.projectiles + lightningVfx
                )
            )
            syncCoopHostIfNeeded(_battleState.value)
            scheduleVfxCleanup()
        } finally {
            var unlocked = false
            _battleState.update { st ->
                if (st.isAnimating) {
                    unlocked = true
                    recomputeSelectionOverlays(st.copy(isAnimating = false))
                } else st
            }
            if (unlocked) {
                syncCoopHostIfNeeded(_battleState.value)
            }
        }
    }

    private suspend fun performSeedSporeMine(unitUid: String, dest: GridPos) {
        val state = _battleState.value
        val biovore = state.units.firstOrNull { it.uid == unitUid && it.isAlive } ?: return
        sound.play(SoundType.SURGE)

        val startPos = biovore.pos
        val vfx = ProjectileVfx(
            id = nextIdCounter++,
            fromX = biovore.worldX,
            fromY = biovore.worldY,
            toX = dest.x.toFloat(),
            toY = dest.y.toFloat(),
            colorArgb = 0xFF9D4EDDL,
            isBeam = false,
            isMelee = false,
            startTimeMs = System.currentTimeMillis()
        )

        val updatedUnits = state.units.map { u ->
            if (u.uid != unitUid) u
            else u.copy(
                skillCooldownLeft = u.template.skillCooldown,
                hasShot = true
            )
        }.toMutableList()

        _battleState.value = state.copy(
            units = updatedUnits,
            weaponMode = WeaponMode.MAIN,
            moveModeActive = false,
            movePreview = null,
            reachableTiles = emptyMap(),
            moveParents = emptyMap(),
            attackableUids = emptySet(),
            targetPreview = null,
            isAnimating = true,
            projectiles = state.projectiles + vfx
        )
        spawnFloatingText(startPos, "SEED SPORE", 0xFFE0AAFFL)

        try {
            delay(350L)
            sound.play(SoundType.SURGE)

            val sporeTemplate = DefaultCatalog.defaultTemplates.firstOrNull { it.id == "spore_mine" }
                ?: DefaultCatalog.defaultTemplates.first { it.archetype == UnitArchetype.SPORE_MINE }
            val sporeWounds = sporeTemplate.woundsPerModel * sporeTemplate.squadSize
            val newSporeMine = BattleUnit(
                uid = "spore_mine_${nextIdCounter++}",
                template = sporeTemplate,
                faction = biovore.faction,
                x = dest.x,
                y = dest.y,
                facing = biovore.facing,
                totalWounds = sporeWounds,
                maxTotalWounds = sporeWounds,
                moveCmLeft = 0f,
                hasCharged = false,
                seededThisTurn = true,
                activeBuffLabel = "SEEDED (CHARGE ONLY)",
                worldX = dest.x.toFloat(),
                worldY = dest.y.toFloat(),
                facingDeg = biovore.facingDeg,
                ownerPlayerId = biovore.ownerPlayerId,
                ownerPlayerName = biovore.ownerPlayerName
            )
            updatedUnits.add(newSporeMine)

            spawnFloatingText(dest, "SPORE MINE SEEDED!", 0xFFC77DFFL)

            val log = CombatLogEntry(
                id = nextIdCounter++,
                round = state.round,
                faction = biovore.faction,
                title = "${biovore.template.name.uppercase()} • SEED SPORE MINE",
                subtitle = "SPAWN POS (${dest.x}, ${dest.y}) [≥8cm FROM FOES]",
                steps = listOf(
                    DiceStepDetail(
                        phaseName = "SKILL",
                        stepLabel = "Seed Spore Mine",
                        targetNeeded = 1,
                        rolled = 1,
                        passed = 1,
                        failed = 0,
                        diceValues = listOf(6),
                        note = "M ${sporeTemplate.moveCm} cm (seeded turn: Charge only), Detonate: 1D6/enemy model, <4 = 1W"
                    )
                ),
                resultSummary = "Living Spore Mine deployed (Charge allowed, Move/Adv next turn)",
                isSuccess = true
            )

            val finalUnits = TacticalRules.applyAuras(updatedUnits)
            _battleState.value = recomputeSelectionOverlays(
                _battleState.value.copy(
                    units = finalUnits,
                    isAnimating = false,
                    selectedUnitUid = newSporeMine.uid,
                    focusGridPos = if (_battleState.value.autoFocusCamera) dest else _battleState.value.focusGridPos,
                    combatLogs = appendCombatLogs(_battleState.value.combatLogs, listOf(log))
                )
            )
            syncCoopHostIfNeeded(_battleState.value)
            scheduleVfxCleanup()
        } finally {
            var unlocked = false
            _battleState.update { st ->
                if (st.isAnimating) {
                    unlocked = true
                    recomputeSelectionOverlays(st.copy(isAnimating = false))
                } else st
            }
            if (unlocked) {
                syncCoopHostIfNeeded(_battleState.value)
            }
        }
    }

    fun executeSporeMineAi(unitUid: String, fromLanClient: Boolean = false) {
        val state = _battleState.value
        if (!state.canAcceptInput(fromLanClient) || state.isDeploymentPhase) return
        if (shouldForwardToLanHost(fromLanClient)) {
            forwardClientAction("SPORE_MINE_AI") { it.put("unitUid", unitUid) }
            return
        }
        val unit = state.units.firstOrNull { it.uid == unitUid && it.isAlive } ?: return
        if (!state.canCommandUnit(unit, fromLanClient)) return
        if (unit.template.archetype != UnitArchetype.SPORE_MINE) return
        launchAction {
            executeSporeMineAiAction(unitUid)
        }
    }

    private suspend fun executeSporeMineAiAction(unitUid: String) {
        var state = _battleState.value
        var mine = state.units.firstOrNull { it.uid == unitUid && it.isAlive } ?: return
        val enemies = state.units.filter { it.isAlive && mine.isEnemyOf(it) && !it.isCloaked }
        if (enemies.isEmpty()) {
            spawnFloatingText(mine.pos, "NO VALID ENEMIES", 0xFFFF4D58L)
            return
        }

        // Step 1: Already in melee reach -> immediately detonate on highest-value enemy!
        val adjTarget = AiController.pickBestSporeMineAdjacentTarget(mine, enemies, state.units, state.map.rows)
        if (adjTarget != null) {
            spawnFloatingText(mine.pos, "🧠 AI DETONATE ▸ ${adjTarget.template.name.uppercase()}", 0xFFC77DFFL)
            delay(220L)
            executeAttack(mine.uid, adjTarget.uid, WeaponMode.MAIN)
            return
        }

        // Step 2: Cunning movement (only when NOT seededThisTurn and movement cm remain)
        if (!mine.seededThisTurn && mine.moveCmLeft >= 2.0f) {
            val plan = AiController.pickCunningSporeMineMove(mine, enemies, state.units, state.map.rows)
            val canEngageThisTurn = plan != null && (plan.detonateTarget != null || plan.chargePreview != null)
            if (canEngageThisTurn && plan != null && plan.path.isNotEmpty()) {
                spawnFloatingText(mine.pos, "🧠 SPORE AI: ${plan.label}", 0xFF4CC9F0L)
                performMoveAlongPath(mine.uid, plan.path, plan.cost)
                delay(240L)

                state = _battleState.value
                mine = state.units.firstOrNull { it.uid == unitUid && it.isAlive } ?: return
                val freshEnemies = state.units.filter { it.isAlive && mine.isEnemyOf(it) && !it.isCloaked }
                val adjAfterMove = AiController.pickBestSporeMineAdjacentTarget(mine, freshEnemies, state.units, state.map.rows)
                if (adjAfterMove != null) {
                    executeAttack(mine.uid, adjAfterMove.uid, WeaponMode.MAIN)
                    return
                }
            } else if (!canEngageThisTurn && mine.canAdvance) {
                val (roll, bonusCm) = TacticalRules.rollAdvanceBonus()
                val updatedUnits = state.units.map { u ->
                    if (u.uid != mine.uid) u
                    else u.copy(
                        moveCmLeft = u.moveCmLeft + bonusCm,
                        hasAdvanced = true,
                        activeBuffLabel = "ADVANCE +$roll cm (AI)"
                    )
                }
                val advLog = CombatLogEntry(
                    id = nextIdCounter++,
                    round = state.round,
                    faction = mine.faction,
                    title = "${mine.template.name.uppercase()} • AI ADVANCE",
                    subtitle = "CUNNING FLANK • +$roll cm",
                    steps = listOf(
                        DiceStepDetail(
                            phaseName = "ADVANCE",
                            stepLabel = "1D6 ADVANCE",
                            targetNeeded = 1,
                            rolled = 1,
                            passed = 1,
                            failed = 0,
                            diceValues = listOf(roll),
                            note = "Total Move ${"%.1f".format(mine.moveCmLeft + bonusCm)} cm"
                        )
                    ),
                    resultSummary = "+$roll cm Cunning Advance",
                    isSuccess = true
                )
                _battleState.value = recomputeSelectionOverlays(
                    state.copy(
                        units = updatedUnits,
                        combatLogs = appendCombatLogs(state.combatLogs, listOf(advLog))
                    )
                )
                spawnFloatingText(mine.pos, "🧠 AI ADVANCE +$roll cm", 0xFF38D96CL)
                delay(240L)

                state = _battleState.value
                mine = state.units.firstOrNull { it.uid == unitUid && it.isAlive } ?: return
                val advEnemies = state.units.filter { it.isAlive && mine.isEnemyOf(it) && !it.isCloaked }
                val advPlan = AiController.pickCunningSporeMineMove(mine, advEnemies, state.units, state.map.rows)
                if (advPlan != null && advPlan.path.isNotEmpty()) {
                    spawnFloatingText(mine.pos, "🧠 SPORE AI: ${advPlan.label}", 0xFF4CC9F0L)
                    performMoveAlongPath(mine.uid, advPlan.path, advPlan.cost)
                    delay(220L)

                    state = _battleState.value
                    mine = state.units.firstOrNull { it.uid == unitUid && it.isAlive } ?: return
                    val adjAfterAdv = AiController.pickBestSporeMineAdjacentTarget(mine, advEnemies, state.units, state.map.rows)
                    if (adjAfterAdv != null) {
                        executeAttack(mine.uid, adjAfterAdv.uid, WeaponMode.MAIN)
                    }
                }
                return
            } else if (plan != null && plan.path.isNotEmpty()) {
                spawnFloatingText(mine.pos, "🧠 SPORE AI: ${plan.label}", 0xFF4CC9F0L)
                performMoveAlongPath(mine.uid, plan.path, plan.cost)
                return
            }
        }

        // Step 3: Cunning Charge attempt (available both when seededThisTurn and after regular move!)
        state = _battleState.value
        mine = state.units.firstOrNull { it.uid == unitUid && it.isAlive } ?: return
        if (mine.canCharge && !TacticalRules.isEngagedInMelee(mine, state.units)) {
            val freshEnemies = state.units.filter { it.isAlive && mine.isEnemyOf(it) && !it.isCloaked }
            val bestCharge = AiController.pickBestSporeMineCharge(mine, freshEnemies, state.units, state.map.rows)
            if (bestCharge != null) {
                val (preview, _) = bestCharge
                spawnFloatingText(mine.pos, "🧠 AI CHARGE ▸ ${preview.targetName.uppercase()} (${preview.requiredRoll}+)", 0xFFFFD166L)
                delay(220L)
                executeChargeAttempt(mine.uid, preview)
                delay(280L)

                val postChargeState = _battleState.value
                val mineAfterCharge = postChargeState.units.firstOrNull { it.uid == unitUid && it.isAlive } ?: return
                val postEnemies = postChargeState.units.filter { it.isAlive && mineAfterCharge.isEnemyOf(it) && !it.isCloaked }
                val adjAfterCharge = AiController.pickBestSporeMineAdjacentTarget(
                    mineAfterCharge,
                    postEnemies,
                    postChargeState.units,
                    postChargeState.map.rows
                )
                if (adjAfterCharge != null) {
                    executeAttack(mineAfterCharge.uid, adjAfterCharge.uid, WeaponMode.MAIN)
                }
                return
            }
        }

        // Step 4: Fallback if seeded & out of charge range, or already expended
        if (mine.seededThisTurn) {
            spawnFloatingText(mine.pos, "🧠 SEEDED: OUT OF 12cm CHARGE", 0xFFFFB703L)
        } else if (mine.hasCharged) {
            spawnFloatingText(mine.pos, "🧠 NO CHARGE TARGET IN REACH", 0xFF9AA3B2L)
        } else {
            spawnFloatingText(mine.pos, "🧠 AMBUSH POSITION HELD", 0xFF4CC9F0L)
        }
    }

    private suspend fun performContinuousMove(unitUid: String, preview: MovePreview) {
        val stateBefore = _battleState.value
        val unit = stateBefore.units.firstOrNull { it.uid == unitUid && it.isAlive } ?: return
        val partnerUid = unit.attachedLeaderUid ?: unit.bodyguardUid
        if (preview.path.isEmpty()) return
        sound.play(SoundType.CLICK)

        val destGrid = GridPos(
            preview.targetX.roundToInt().coerceIn(0, MapGenerator.GRID_W - 1),
            preview.targetY.roundToInt().coerceIn(0, MapGenerator.GRID_H - 1)
        )

        _battleState.update { state ->
            val updatedUnits = state.units.map { u ->
                if (u.uid != unitUid && u.uid != partnerUid) u
                else u.copy(moveCmLeft = (u.moveCmLeft - preview.distanceCm).coerceAtLeast(0f))
            }
            state.copy(
                units = updatedUnits,
                movePreview = null,
                reachableTiles = emptyMap(),
                moveParents = emptyMap(),
                attackableUids = emptySet(),
                targetPreview = null,
                isAnimating = true
            )
        }

        try {
            var curX = unit.worldX
            var curY = unit.worldY
            for (wp in preview.path) {
                val segLen = hypot(wp.x - curX, wp.y - curY)
                if (segLen < 0.01f) continue
                val subSteps = (segLen / 0.25f).roundToInt().coerceAtLeast(1)
                val segDeg = TacticalRules.angleDegToward(curX, curY, wp.x, wp.y)
                val segFacing = TacticalRules.nearestFacingFromDeg(segDeg)
                for (s in 1..subSteps) {
                    delay(75L)
                    val t = s / subSteps.toFloat()
                    val nx = curX + (wp.x - curX) * t
                    val ny = curY + (wp.y - curY) * t
                    val gx = nx.roundToInt().coerceIn(0, MapGenerator.GRID_W - 1)
                    val gy = ny.roundToInt().coerceIn(0, MapGenerator.GRID_H - 1)
                    _battleState.update { st ->
                        val updatedUnits = st.units.map { u ->
                            if (u.uid != unitUid && u.uid != partnerUid) u
                            else u.copy(
                                worldX = nx,
                                worldY = ny,
                                x = gx,
                                y = gy,
                                facing = segFacing,
                                facingDeg = segDeg
                            )
                        }
                        st.copy(
                            units = updatedUnits,
                            focusGridPos = if (st.autoFocusCamera) GridPos(gx, gy) else st.focusGridPos
                        )
                    }
                }
                curX = wp.x
                curY = wp.y
            }

            _battleState.update { state ->
                val withAuras = TacticalRules.applyAuras(state.units)
                recomputeSelectionOverlays(
                    state.copy(
                        units = withAuras,
                        isAnimating = false,
                        focusGridPos = if (state.autoFocusCamera) destGrid else state.focusGridPos
                    )
                )
            }
            syncCoopHostIfNeeded(_battleState.value)
        } finally {
            var unlocked = false
            _battleState.update { st ->
                if (st.isAnimating) {
                    unlocked = true
                    recomputeSelectionOverlays(st.copy(isAnimating = false))
                } else st
            }
            if (unlocked) {
                syncCoopHostIfNeeded(_battleState.value)
            }
        }
    }

    private suspend fun performMoveAlongPath(unitUid: String, path: List<GridPos>, totalCost: Int) {
        if (path.isEmpty()) return
        sound.play(SoundType.CLICK)
        val unitBefore = _battleState.value.units.firstOrNull { it.uid == unitUid && it.isAlive }
        val partnerUid = unitBefore?.attachedLeaderUid ?: unitBefore?.bodyguardUid
        val dest = path.last()
        val cmCost = totalCost * TacticalRules.CM_PER_TILE

        _battleState.update { state ->
            val updatedUnits = state.units.map { u ->
                if (u.uid != unitUid && u.uid != partnerUid) u
                else u.copy(moveCmLeft = (u.moveCmLeft - cmCost).coerceAtLeast(0f))
            }
            state.copy(
                units = updatedUnits,
                reachableTiles = emptyMap(),
                moveParents = emptyMap(),
                attackableUids = emptySet(),
                targetPreview = null,
                isAnimating = true
            )
        }

        try {
            for (step in path) {
                delay(220L)
                _battleState.update { state ->
                    val updatedUnits = state.units.map { u ->
                        if (u.uid != unitUid && u.uid != partnerUid) u
                        else {
                            val nextDeg = TacticalRules.angleDegToward(u.worldX, u.worldY, step.x.toFloat(), step.y.toFloat())
                            val nextFacing = TacticalRules.nearestFacingFromDeg(nextDeg)
                            u.copy(
                                x = step.x,
                                y = step.y,
                                worldX = step.x.toFloat(),
                                worldY = step.y.toFloat(),
                                facing = nextFacing,
                                facingDeg = nextDeg
                            )
                        }
                    }
                    state.copy(
                        units = updatedUnits,
                        focusGridPos = if (state.autoFocusCamera) step else state.focusGridPos
                    )
                }
            }

            _battleState.update { state ->
                val withAuras = TacticalRules.applyAuras(state.units)
                recomputeSelectionOverlays(
                    state.copy(
                        units = withAuras,
                        isAnimating = false,
                        focusGridPos = if (state.autoFocusCamera) dest else state.focusGridPos
                    )
                )
            }
            syncCoopHostIfNeeded(_battleState.value)
        } finally {
            var unlocked = false
            _battleState.update { st ->
                if (st.isAnimating) {
                    unlocked = true
                    recomputeSelectionOverlays(st.copy(isAnimating = false))
                } else st
            }
            if (unlocked) {
                syncCoopHostIfNeeded(_battleState.value)
            }
        }
    }

    fun selectDarkPact(choice: DarkPactChoice, fromLanClient: Boolean = false) {
        val state = _battleState.value
        if (!state.canAcceptInput(fromLanClient) || state.isDeploymentPhase) return
        if (shouldForwardToLanHost(fromLanClient)) {
            forwardClientAction("SELECT_DARK_PACT") { it.put("cm", choice.ordinal.toDouble()) }
            return
        }
        val attacker = state.selectedUnit ?: return
        if (!TacticalRules.hasDarkPactPassive(attacker, state.units)) return
        sound.play(SoundType.CLICK)
        val curPreview = state.targetPreview
        val updatedPreview = if (curPreview != null) {
            val target = state.units.firstOrNull { it.uid == curPreview.targetUid && it.isAlive }
            if (target != null) {
                TacticalRules.canTarget(attacker, target, curPreview.weaponMode, state.map.rows, state.units, choice)
            } else curPreview
        } else null
        val next = state.copy(selectedDarkPact = choice, targetPreview = updatedPreview)
        _battleState.value = next
        syncCoopHostIfNeeded(next)
    }

    fun confirmStrike(fromLanClient: Boolean = false, darkPactOverride: DarkPactChoice? = null) {
        val state = _battleState.value
        if (!state.canAcceptInput(fromLanClient) || state.isDeploymentPhase) return
        if (shouldForwardToLanHost(fromLanClient)) {
            val preview = state.targetPreview
            if (preview != null) {
                _battleState.update { it.copy(targetPreview = null) }
            }
            forwardClientAction("STRIKE") {
                it.put("cm", state.selectedDarkPact.ordinal.toDouble())
                if (preview != null) {
                    it.put("targetUid", preview.targetUid)
                    it.put("mode", preview.weaponMode.name)
                }
            }
            return
        }
        val attacker = state.selectedUnit ?: return
        if (!state.canCommandUnit(attacker, fromLanClient)) return
        val preview = state.targetPreview ?: return
        val target = state.units.firstOrNull { it.uid == preview.targetUid && it.isAlive } ?: run {
            _battleState.update { recomputeSelectionOverlays(it.copy(targetPreview = null)) }
            return
        }
        val pactChoice = if (TacticalRules.hasDarkPactPassive(attacker, state.units)) {
            darkPactOverride ?: preview.darkPactChoice
        } else DarkPactChoice.NONE
        val verified = TacticalRules.canTarget(attacker, target, preview.weaponMode, state.map.rows, state.units, pactChoice)
        if (verified == null || !verified.inRange || !verified.hasLos) {
            _battleState.update { recomputeSelectionOverlays(it.copy(targetPreview = null)) }
            return
        }
        _battleState.update { it.copy(targetPreview = null) }
        launchAction {
            executeAttack(attacker.uid, target.uid, preview.weaponMode, darkPactChoice = pactChoice)
        }
    }

    fun triggerFightFirst(fromLanClient: Boolean = false) {
        val state = _battleState.value
        if (!state.canAcceptInput(fromLanClient) || state.isDeploymentPhase) return
        if (shouldForwardToLanHost(fromLanClient)) {
            forwardClientAction("FIGHT_FIRST")
            return
        }
        val selected = state.selectedUnit ?: return
        if (!state.canCommandUnit(selected, fromLanClient)) return
        if (selected.template.archetype != UnitArchetype.VON_RYANS_LEAPER) return
        if (selected.hasFought) {
            spawnFloatingText(selected.pos, "ALREADY FOUGHT", 0xFF9AA3B2L)
            return
        }
        val adjEnemy = state.units
            .filter { it.isAlive && !it.isCloaked && selected.isEnemyOf(it) }
            .minByOrNull { TacticalRules.minModelEdgeDistanceTiles(selected, selected.worldX, selected.worldY, it, state.units) }
            ?.takeIf { TacticalRules.isWithinMeleeReach(selected, it, state.units) }
        if (adjEnemy == null) {
            spawnFloatingText(selected.pos, "NO ADJACENT ENEMY", 0xFFFF4D58L)
            return
        }
        launchAction {
            spawnFloatingText(selected.pos, "⚡ FIGHT FIRST!", 0xFFFFD166L)
            executeAttack(selected.uid, adjEnemy.uid, WeaponMode.MAIN, skipCounterAttack = true)
        }
    }

    private suspend fun executeAttack(
        attackerUid: String,
        targetUid: String,
        mode: WeaponMode,
        skipCounterAttack: Boolean = false,
        darkPactChoice: DarkPactChoice = DarkPactChoice.NONE
    ) {
        var state = _battleState.value
        var attacker = state.units.firstOrNull { it.uid == attackerUid && it.isAlive } ?: return
        var target = state.units.firstOrNull { it.uid == targetUid && it.isAlive } ?: return

        try {
            val initialCheck = TacticalRules.canTarget(attacker, target, mode, state.map.rows, state.units, darkPactChoice)
            if (initialCheck == null || !initialCheck.inRange || !initialCheck.hasLos) {
                _battleState.update { st ->
                    if (!st.active) st else recomputeSelectionOverlays(st.copy(targetPreview = null, isAnimating = false))
                }
                return
            }
            val isMelee = TacticalRules.effectiveIsMelee(attacker, mode, target, allUnits = state.units)

        // Von Ryan's Leaper Tabletop Passive: Fight First pre-strike when engaged in melee
        var leaperPreStruck = false
        if (isMelee && !skipCounterAttack &&
            target.template.archetype == UnitArchetype.VON_RYANS_LEAPER &&
            target.isAlive && target.aliveModels > 0 && !target.hasFought && !target.isCloaked
        ) {
            leaperPreStruck = true
            _battleState.update { it.copy(isAnimating = true) }
            spawnFloatingText(target.pos, "⚡ FIGHT FIRST!", 0xFFFFD166L)
            sound.play(SoundType.MELEE)
            val preOutcome = TacticalRules.resolveMeleeCounterAttack(target, attacker, state.map.rows, allUnits = state.units)
            if (preOutcome != null) {
                val preNow = System.currentTimeMillis()
                val preProj = ProjectileVfx(
                    id = nextIdCounter++,
                    fromX = target.worldX,
                    fromY = target.worldY,
                    toX = attacker.worldX,
                    toY = attacker.worldY,
                    colorArgb = 0xFFC77DFFL,
                    isBeam = false,
                    isMelee = true,
                    startTimeMs = preNow
                )
                val preFloats = preOutcome.floatingTexts.mapIndexed { idx, pair ->
                    FloatingTextVfx(
                        id = nextIdCounter++,
                        gridX = pair.first.x.toFloat(),
                        gridY = pair.first.y.toFloat() - idx * 0.35f,
                        text = pair.second.first,
                        colorArgb = pair.second.second,
                        startTimeMs = preNow + 200L + idx * 180L
                    )
                }
                val leaperWithFought = preOutcome.updatedDefender.copy(hasFought = true)
                val preExtraMap = preOutcome.extraUpdatedUnits.associateBy { it.uid }
                val preUnits = TacticalRules.applyAuras(
                    state.units.map { u ->
                        when (u.uid) {
                            leaperWithFought.uid -> leaperWithFought
                            preOutcome.updatedAttacker.uid -> preOutcome.updatedAttacker
                            in preExtraMap -> preExtraMap.getValue(u.uid)
                            else -> u
                        }
                    }
                )
                val targetIsSide0 = if (state.isCoopMode) target.effectiveTeam == 0 else target.faction == state.playerFaction
                val preKillsPlayer = if (targetIsSide0 && preOutcome.updatedAttacker.totalWounds == 0) 1 else 0
                val preKillsEnemy = if (!targetIsSide0 && preOutcome.updatedAttacker.totalWounds == 0) 1 else 0
                val preLogs = preOutcome.logEntry?.let {
                    listOf(
                        it.copy(
                            id = nextIdCounter++,
                            round = state.round,
                            subtitle = "⚡ FIGHT FIRST • ${TacticalRules.weaponDisplayName(target, WeaponMode.MAIN, true).uppercase()}"
                        )
                    )
                } ?: emptyList()
                val preUpdated = state.copy(
                    units = preUnits,
                    projectiles = (state.projectiles + preProj).filter { preNow - it.startTimeMs < 1800 },
                    floatingTexts = (state.floatingTexts + preFloats).filter { preNow - it.startTimeMs < 3200 },
                    playerKills = state.playerKills + preKillsPlayer,
                    enemyKills = state.enemyKills + preKillsEnemy,
                    focusGridPos = if (state.autoFocusCamera) attacker.pos else state.focusGridPos,
                    combatLogs = appendCombatLogs(state.combatLogs, preLogs)
                )
                val afterPre = checkVictoryOrUpdate(recomputeSelectionOverlays(preUpdated))
                _battleState.value = afterPre
                syncCoopHostIfNeeded(afterPre)
                scheduleVfxCleanup()
                delay(900L)
            }
            state = _battleState.value
            val nextAttacker = state.units.firstOrNull { it.uid == attackerUid && it.isAlive }
            val nextTarget = state.units.firstOrNull { it.uid == targetUid && it.isAlive }
            val stillValidAfterPre = if (nextAttacker != null && nextTarget != null) {
                TacticalRules.canTarget(nextAttacker, nextTarget, mode, state.map.rows, state.units, darkPactChoice)
                    ?.let { it.inRange && it.hasLos } == true
            } else false
            if (!state.active || state.summary != null || nextAttacker == null || nextTarget == null || !stillValidAfterPre) {
                _battleState.update { st ->
                    if (!st.active) st else recomputeSelectionOverlays(st.copy(targetPreview = null, isAnimating = false))
                }
                syncCoopHostIfNeeded(_battleState.value)
                return
            }
            attacker = nextAttacker
            target = nextTarget
        }

        val legionaryOwner = when {
            attacker.template.archetype == UnitArchetype.LEGIONARY -> attacker
            else -> TacticalRules.partnerOf(attacker, state.units)?.takeIf { it.template.archetype == UnitArchetype.LEGIONARY }
        }
        if (legionaryOwner != null &&
            !TacticalRules.effectiveLegionaryWoundReroll(attacker, state.units) &&
            legionaryOwner.skillCooldownLeft == 0
        ) {
            spawnFloatingText(attacker.pos, "⛧ VETERANS: REROLL WOUND 1s (1T)", 0xFFFFB703L)
        }

        val activeWeaponName = when (mode) {
            WeaponMode.MAIN -> attacker.template.mainWeaponName
            WeaponMode.PISTOL -> attacker.template.pistolWeaponName
            WeaponMode.AUX_RANGED -> attacker.template.auxRangedProfile?.name.orEmpty()
            WeaponMode.AUX_RANGED_2 -> attacker.template.auxRangedProfile2?.name.orEmpty()
            WeaponMode.SKILL -> attacker.template.skillName
            else -> ""
        }

        val isPlasma = !isMelee && (mode == WeaponMode.SKILL ||
            TacticalRules.weaponHasSupercharge(attacker, mode, isMelee) ||
            TacticalRules.isSuperchargeActive(attacker, mode, isMelee) ||
            attacker.template.archetype == UnitArchetype.HELLBLASTER ||
            attacker.template.mainWeaponName.contains("plasma", ignoreCase = true) ||
            activeWeaponName.contains("plasma", ignoreCase = true))

        val isMissile = !isMelee && !isPlasma && (
            activeWeaponName.contains("missile", ignoreCase = true) ||
            activeWeaponName.contains("rocket", ignoreCase = true) ||
            activeWeaponName.contains("fragstorm", ignoreCase = true) ||
            activeWeaponName.contains("krak", ignoreCase = true) ||
            activeWeaponName.contains("cyclone", ignoreCase = true) ||
            activeWeaponName.contains("hunter-killer", ignoreCase = true) ||
            activeWeaponName.contains("havoc launcher", ignoreCase = true) ||
            activeWeaponName.contains("torpedo", ignoreCase = true)
        )

        if (isPlasma) {
            sound.play(SoundType.PLASMA)
            spawnFloatingText(attacker.pos, "⚡ CHARGING PLASMA...", 0xFF32C5FFL)
            _battleState.update { it.copy(targetPreview = null, isAnimating = true) }
            delay(SoundEffects.PLASMA_SFX_DURATION_MS)
            if (!_battleState.value.active || _battleState.value.summary != null) return
        } else {
            sound.play(if (isMelee) SoundType.MELEE else SoundType.BOLTER)
        }

        val projColor = when {
            attacker.faction == Faction.MARINES && isPlasma -> 0xFF32C5FFL
            isMissile -> 0xFFFFB703L
            attacker.template.archetype == UnitArchetype.DEATH_COMPANY_ASSAULT_INTERCESSOR -> 0xFFE04854L
            attacker.faction == Faction.MARINES -> 0xFFFFD166L
            attacker.faction == Faction.BLACK_LEGION && isPlasma -> 0xFFFF9E2CL
            attacker.faction == Faction.BLACK_LEGION -> 0xFFE6A832L
            else -> 0xFFC77DFFL
        }

        val outcome = TacticalRules.resolveAttack(
            attacker = attacker,
            primaryTarget = target,
            allUnits = state.units,
            mode = mode,
            map = state.map.rows,
            darkPactChoice = darkPactChoice
        )

        val fireTime = System.currentTimeMillis()
        val baseProj = if (outcome.updatedTargets.isNotEmpty()) {
            ProjectileVfx(
                id = nextIdCounter++,
                fromX = attacker.worldX,
                fromY = attacker.worldY,
                toX = target.worldX,
                toY = target.worldY,
                colorArgb = projColor,
                isBeam = false,
                isMelee = isMelee,
                isBolterAmmo = !isMelee && !isPlasma && !isMissile,
                isPlasmaAmmo = isPlasma,
                isMissileAmmo = isMissile,
                startTimeMs = fireTime
            )
        } else null

        var projSpawnedDuringSteps = false
        if (isPlasma && baseProj != null) {
            projSpawnedDuringSteps = true
            _battleState.update { cur ->
                cur.copy(
                    projectiles = (cur.projectiles + baseProj).filter { fireTime - it.startTimeMs < 1800 }
                )
            }
            syncCoopHostIfNeeded(_battleState.value)
        }

        val stagedSteps = if (state.stepByStepDiceRoll) {
            buildStagedDiceReveals(
                entries = outcome.logEntries,
                primaryAttacker = attacker,
                primaryTarget = target,
                allUnits = state.units,
                updatedTargets = outcome.updatedTargets,
                isCounterAttack = false
            )
        } else emptyList()
        if (stagedSteps.isNotEmpty()) {
            val stepWaitMs = overheadStepDurationMs.coerceAtLeast(0L)
            stagedSteps.forEachIndexed { idx, staged ->
                val cur = _battleState.value
                if (!cur.active || cur.summary != null) return
                val spawnImpactVfx = staged.step.phaseName == "WOUND" || staged.step.phaseName == "SAVE" || idx == stagedSteps.lastIndex
                val nextProjectiles = if (!projSpawnedDuringSteps && baseProj != null && spawnImpactVfx) {
                    projSpawnedDuringSteps = true
                    val pNow = System.currentTimeMillis()
                    (cur.projectiles + baseProj.copy(startTimeMs = pNow)).filter { pNow - it.startTimeMs < 1800 }
                } else cur.projectiles
                val overhead = OverheadDiceStep(
                    id = nextIdCounter++,
                    worldX = staged.worldX,
                    worldY = staged.worldY,
                    unitName = staged.unitName,
                    attackerName = staged.attackerName,
                    defenderName = staged.defenderName,
                    weaponName = staged.weaponName,
                    weaponStatsSummary = staged.weaponStatsSummary,
                    tagsAndRerollsSummary = staged.tagsAndRerollsSummary,
                    isDefenderRoll = staged.isDefenderRoll,
                    step = staged.step,
                    stepIndex = idx + 1,
                    totalSteps = stagedSteps.size,
                    isCounterAttack = staged.isCounterAttack,
                    durationMs = stepWaitMs.coerceAtLeast(1L)
                )
                val focusTile = if (cur.autoFocusCamera) {
                    GridPos(
                        staged.worldX.roundToInt().coerceIn(0, MapGenerator.GRID_W - 1),
                        staged.worldY.roundToInt().coerceIn(0, MapGenerator.GRID_H - 1)
                    )
                } else cur.focusGridPos
                val stepSnapshot = cur.copy(
                    targetPreview = null,
                    isAnimating = true,
                    overheadDiceStep = overhead,
                    focusGridPos = focusTile,
                    projectiles = nextProjectiles
                )
                _battleState.value = stepSnapshot
                syncCoopHostIfNeeded(stepSnapshot)
                if (stepWaitMs > 0L) delay(stepWaitMs)
            }
            _battleState.update { it.copy(overheadDiceStep = null) }
        } else {
            spawnFloatingText(target.pos, "🎲 TABLETOP ROLL (2s)...", 0xFFFFD166L)
            _battleState.update { it.copy(targetPreview = null, isAnimating = true) }
            delay(2000L)
        }

        val now = System.currentTimeMillis()
        val proj = if (!projSpawnedDuringSteps) baseProj?.copy(startTimeMs = now) else null
        val floats = outcome.floatingTexts.mapIndexed { idx, pair ->
            FloatingTextVfx(
                id = nextIdCounter++,
                gridX = pair.first.x.toFloat(),
                gridY = pair.first.y.toFloat() - idx * 0.35f,
                text = pair.second.first,
                colorArgb = pair.second.second,
                startTimeMs = now + 450L + idx * 180L
            )
        }

        val targetMap = outcome.updatedTargets.associateBy { it.uid }
        val newUnits = TacticalRules.applyAuras(
            state.units.map { u ->
                when (u.uid) {
                    outcome.updatedAttacker.uid -> outcome.updatedAttacker
                    in targetMap -> targetMap.getValue(u.uid)
                    else -> u
                }
            }
        )

        val attackerIsSide0 = if (state.isCoopMode) attacker.effectiveTeam == 0 else attacker.faction == state.playerFaction
        val selfDied = attacker.isAlive && !outcome.updatedAttacker.isAlive
        val addedPlayerKills = (if (attackerIsSide0) outcome.killsCount else 0) + (if (!attackerIsSide0 && selfDied) 1 else 0)
        val addedEnemyKills = (if (!attackerIsSide0) outcome.killsCount else 0) + (if (attackerIsSide0 && selfDied) 1 else 0)

        val survivingAttacker = newUnits.firstOrNull { it.uid == attacker.uid }
        val counterDefenders = if (isMelee && mode != WeaponMode.EXTRA_MELEE && !skipCounterAttack && !leaperPreStruck && survivingAttacker != null && survivingAttacker.isAlive) {
            val baseDefs = outcome.updatedTargets.mapNotNull { t ->
                newUnits.firstOrNull { it.uid == t.uid && it.isAlive && it.aliveModels > 0 && !it.isCloaked }?.takeIf { def ->
                    def.aliveModels > 0 && TacticalRules.isWithinMeleeReach(def, survivingAttacker, newUnits)
                }
            }
            val withPartners = mutableListOf<BattleUnit>()
            for (def in baseDefs) {
                if (withPartners.none { it.uid == def.uid }) withPartners.add(def)
                val pUid = def.attachedLeaderUid ?: def.bodyguardUid
                if (pUid != null && withPartners.none { it.uid == pUid }) {
                    val partner = newUnits.firstOrNull { it.uid == pUid && it.isAlive && it.aliveModels > 0 && !it.isCloaked }
                    if (partner != null && TacticalRules.isWithinMeleeReach(partner, survivingAttacker, newUnits)) {
                        withPartners.add(partner)
                    }
                }
            }
            withPartners
        } else emptyList()
        val willCounterAttack = counterDefenders.isNotEmpty()

        val (postAttackUnits, departedAttackHou) = if (!willCounterAttack) {
            resolveHonourOfUltramarDepartures(newUnits, requireHasFought = true)
        } else {
            newUnits to emptyList()
        }
        val houAttackFloats = departedAttackHou.mapIndexed { idx, d ->
            FloatingTextVfx(
                id = nextIdCounter++,
                gridX = d.x.toFloat(),
                gridY = d.y.toFloat() - idx * 0.35f,
                text = "HONOUR FULFILLED • TITUS FALLS",
                colorArgb = 0xFFFFD166L,
                startTimeMs = now + 600L
            )
        }
        val houAttackKillsPlayer = departedAttackHou.count { d ->
            val dIsSide0 = if (state.isCoopMode) d.effectiveTeam == 0 else d.faction == state.playerFaction
            !dIsSide0
        }
        val houAttackKillsEnemy = departedAttackHou.count { d ->
            val dIsSide0 = if (state.isCoopMode) d.effectiveTeam == 0 else d.faction == state.playerFaction
            dIsSide0
        }

        val attackLogs = outcome.logEntries.map { it.copy(id = nextIdCounter++, round = state.round) }
        val aliveAfter = postAttackUnits.filter { it.isAlive }
        val nextSelectedUnit = aliveAfter.firstOrNull { it.uid == state.selectedUnitUid }
        val updated = state.copy(
            units = aliveAfter,
            weaponMode = defaultWeaponModeFor(nextSelectedUnit, aliveAfter),
            selectedDarkPact = DarkPactChoice.NONE,
            moveModeActive = false,
            movePreview = null,
            chargeModeActive = false,
            chargePreview = null,
            chargeableUids = emptySet(),
            targetPreview = null,
            isAnimating = willCounterAttack,
            projectiles = (if (proj != null) state.projectiles + proj else state.projectiles).filter { now - it.startTimeMs < 1800 },
            floatingTexts = (state.floatingTexts + floats + houAttackFloats).filter { now - it.startTimeMs < 3200 },
            focusGridPos = if (state.autoFocusCamera) target.pos else state.focusGridPos,
            playerKills = state.playerKills + addedPlayerKills + houAttackKillsPlayer,
            enemyKills = state.enemyKills + addedEnemyKills + houAttackKillsEnemy,
            combatLogs = appendCombatLogs(state.combatLogs, attackLogs)
        )
        val afterHit = checkVictoryOrUpdate(recomputeSelectionOverlays(updated))
        _battleState.value = afterHit
        syncCoopHostIfNeeded(afterHit)
        scheduleVfxCleanup()

        if (willCounterAttack) {
            for (survivingDefender in counterDefenders) {
                val preCheck = _battleState.value
                if (!preCheck.active || preCheck.summary != null) return
                val liveAtkBefore = preCheck.units.firstOrNull { it.uid == attacker.uid && it.isAlive }
                    ?: preCheck.units.firstOrNull { it.uid == attacker.bodyguardUid && it.isAlive }
                    ?: break
                val liveDefBefore = preCheck.units.firstOrNull { it.uid == survivingDefender.uid && it.isAlive } ?: continue

                if (!preCheck.stepByStepDiceRoll) {
                    spawnFloatingText(liveDefBefore.pos, "⚔️ COUNTER-ATTACK (2s)", 0xFFFFD166L)
                    delay(2000L)
                }

                val currentState = _battleState.value
                if (!currentState.active || currentState.summary != null) return
                val liveDefender = currentState.units.firstOrNull { it.uid == liveDefBefore.uid && it.isAlive }
                val liveAttacker = currentState.units.firstOrNull { it.uid == liveAtkBefore.uid && it.isAlive }

                if (liveDefender != null && liveAttacker != null && liveDefender.aliveModels > 0) {
                    val facingDeg = TacticalRules.angleDegToward(liveDefender.worldX, liveDefender.worldY, liveAttacker.worldX, liveAttacker.worldY)
                    val facing = TacticalRules.nearestFacingFromDeg(facingDeg)
                    val rotatedDefender = liveDefender.copy(facing = facing, facingDeg = facingDeg)

                    sound.play(SoundType.MELEE)
                    val counterOutcome = TacticalRules.resolveMeleeCounterAttack(
                        rotatedDefender,
                        liveAttacker,
                        currentState.map.rows,
                        allUnits = currentState.units
                    )
                    if (counterOutcome != null) {
                        val counterProjColor = when {
                            liveDefender.template.archetype == UnitArchetype.DEATH_COMPANY_ASSAULT_INTERCESSOR -> 0xFFE04854L
                            liveDefender.faction == Faction.MARINES -> 0xFFFFD166L
                            liveDefender.faction == Faction.BLACK_LEGION -> 0xFFE6A832L
                            else -> 0xFFC77DFFL
                        }
                        val counterStaged = if (currentState.stepByStepDiceRoll && counterOutcome.logEntry != null) {
                            buildStagedDiceReveals(
                                entries = listOf(counterOutcome.logEntry),
                                primaryAttacker = rotatedDefender,
                                primaryTarget = liveAttacker,
                                allUnits = currentState.units,
                                updatedTargets = listOf(counterOutcome.updatedAttacker),
                                isCounterAttack = true
                            )
                        } else emptyList()

                        var counterProjSpawned = false
                        if (counterStaged.isNotEmpty()) {
                            val stepWaitMs = overheadStepDurationMs.coerceAtLeast(0L)
                            counterStaged.forEachIndexed { idx, staged ->
                                val cur = _battleState.value
                                if (!cur.active || cur.summary != null) return
                                val spawnVfx = staged.step.phaseName == "WOUND" || staged.step.phaseName == "SAVE" || idx == counterStaged.lastIndex
                                val nextProj = if (!counterProjSpawned && spawnVfx) {
                                    counterProjSpawned = true
                                    val cNow = System.currentTimeMillis()
                                    (cur.projectiles + ProjectileVfx(
                                        id = nextIdCounter++,
                                        fromX = liveDefender.worldX,
                                        fromY = liveDefender.worldY,
                                        toX = liveAttacker.worldX,
                                        toY = liveAttacker.worldY,
                                        colorArgb = counterProjColor,
                                        isBeam = false,
                                        isMelee = true,
                                        startTimeMs = cNow
                                    )).filter { cNow - it.startTimeMs < 1800 }
                                } else cur.projectiles
                                val overhead = OverheadDiceStep(
                                    id = nextIdCounter++,
                                    worldX = staged.worldX,
                                    worldY = staged.worldY,
                                    unitName = staged.unitName,
                                    attackerName = staged.attackerName,
                                    defenderName = staged.defenderName,
                                    weaponName = staged.weaponName,
                                    weaponStatsSummary = staged.weaponStatsSummary,
                                    tagsAndRerollsSummary = staged.tagsAndRerollsSummary,
                                    isDefenderRoll = staged.isDefenderRoll,
                                    step = staged.step,
                                    stepIndex = idx + 1,
                                    totalSteps = counterStaged.size,
                                    isCounterAttack = staged.isCounterAttack,
                                    durationMs = stepWaitMs.coerceAtLeast(1L)
                                )
                                val focusTile = if (cur.autoFocusCamera) {
                                    GridPos(
                                        staged.worldX.roundToInt().coerceIn(0, MapGenerator.GRID_W - 1),
                                        staged.worldY.roundToInt().coerceIn(0, MapGenerator.GRID_H - 1)
                                    )
                                } else cur.focusGridPos
                                val stepSnapshot = cur.copy(
                                    isAnimating = true,
                                    overheadDiceStep = overhead,
                                    focusGridPos = focusTile,
                                    projectiles = nextProj
                                )
                                _battleState.value = stepSnapshot
                                syncCoopHostIfNeeded(stepSnapshot)
                                if (stepWaitMs > 0L) delay(stepWaitMs)
                            }
                            _battleState.update { it.copy(overheadDiceStep = null) }
                        }

                        val latestBeforeCommit = _battleState.value
                        if (!latestBeforeCommit.active || latestBeforeCommit.summary != null) return
                        val counterNow = System.currentTimeMillis()
                        val counterProj = if (!counterProjSpawned) {
                            ProjectileVfx(
                                id = nextIdCounter++,
                                fromX = liveDefender.worldX,
                                fromY = liveDefender.worldY,
                                toX = liveAttacker.worldX,
                                toY = liveAttacker.worldY,
                                colorArgb = counterProjColor,
                                isBeam = false,
                                isMelee = true,
                                startTimeMs = counterNow
                            )
                        } else null
                        val counterFloats = counterOutcome.floatingTexts.mapIndexed { idx, pair ->
                            FloatingTextVfx(
                                id = nextIdCounter++,
                                gridX = pair.first.x.toFloat(),
                                gridY = pair.first.y.toFloat() - idx * 0.35f,
                                text = pair.second.first,
                                colorArgb = pair.second.second,
                                startTimeMs = counterNow + 250L + idx * 180L
                            )
                        }

                        val extraMap = counterOutcome.extraUpdatedUnits.associateBy { it.uid }
                        val afterCounterUnits = TacticalRules.applyAuras(
                            latestBeforeCommit.units.map { u ->
                                when (u.uid) {
                                    counterOutcome.updatedDefender.uid -> counterOutcome.updatedDefender
                                    counterOutcome.updatedAttacker.uid -> counterOutcome.updatedAttacker
                                    in extraMap -> extraMap.getValue(u.uid)
                                    else -> u
                                }
                            }.filter { it.isAlive }
                        )

                        val defIsSide0 = if (latestBeforeCommit.isCoopMode) liveDefender.effectiveTeam == 0 else liveDefender.faction == latestBeforeCommit.playerFaction
                        val counterKillsPlayer = if (defIsSide0 && counterOutcome.updatedAttacker.totalWounds == 0) 1 else 0
                        val counterKillsEnemy = if (!defIsSide0 && counterOutcome.updatedAttacker.totalWounds == 0) 1 else 0

                        val counterLogs = counterOutcome.logEntry?.let {
                            listOf(it.copy(id = nextIdCounter++, round = latestBeforeCommit.round))
                        } ?: emptyList()
                        val stateAfterCounter = latestBeforeCommit.copy(
                            units = afterCounterUnits,
                            overheadDiceStep = null,
                            projectiles = (if (counterProj != null) latestBeforeCommit.projectiles + counterProj else latestBeforeCommit.projectiles).filter { counterNow - it.startTimeMs < 1800 },
                            floatingTexts = (latestBeforeCommit.floatingTexts + counterFloats).filter { counterNow - it.startTimeMs < 3200 },
                            playerKills = latestBeforeCommit.playerKills + counterKillsPlayer,
                            enemyKills = latestBeforeCommit.enemyKills + counterKillsEnemy,
                            combatLogs = appendCombatLogs(latestBeforeCommit.combatLogs, counterLogs)
                        )
                        val afterCounter = checkVictoryOrUpdate(recomputeSelectionOverlays(stateAfterCounter))
                        _battleState.value = afterCounter
                        syncCoopHostIfNeeded(afterCounter)
                        scheduleVfxCleanup()
                        delay(500L)
                    }
                }
            }
            _battleState.update { st ->
                if (!st.active) st else {
                    val (settledUnits, departedHou) = resolveHonourOfUltramarDepartures(st.units, requireHasFought = true)
                    val endKillsPlayer = departedHou.count { d ->
                        val dIsSide0 = if (st.isCoopMode) d.effectiveTeam == 0 else d.faction == st.playerFaction
                        !dIsSide0
                    }
                    val endKillsEnemy = departedHou.count { d ->
                        val dIsSide0 = if (st.isCoopMode) d.effectiveTeam == 0 else d.faction == st.playerFaction
                        dIsSide0
                    }
                    val houNow = System.currentTimeMillis()
                    val endFloats = departedHou.map { d ->
                        FloatingTextVfx(
                            id = nextIdCounter++,
                            gridX = d.x.toFloat(),
                            gridY = d.y.toFloat(),
                            text = "HONOUR FULFILLED • TITUS FALLS",
                            colorArgb = 0xFFFFD166L,
                            startTimeMs = houNow
                        )
                    }
                    checkVictoryOrUpdate(
                        recomputeSelectionOverlays(
                            st.copy(
                                units = TacticalRules.applyAuras(settledUnits.filter { it.isAlive }),
                                isAnimating = false,
                                overheadDiceStep = null,
                                playerKills = st.playerKills + endKillsPlayer,
                                enemyKills = st.enemyKills + endKillsEnemy,
                                floatingTexts = (st.floatingTexts + endFloats).filter { houNow - it.startTimeMs < 3200 }
                            )
                        )
                    )
                }
            }
            syncCoopHostIfNeeded(_battleState.value)
        }
        } finally {
            var unlocked = false
            _battleState.update { st ->
                if (st.isAnimating || st.overheadDiceStep != null) {
                    unlocked = true
                    recomputeSelectionOverlays(st.copy(isAnimating = false, overheadDiceStep = null))
                } else st
            }
            if (unlocked) {
                syncCoopHostIfNeeded(_battleState.value)
            }
            autoAdvanceCoopTurnIfActivePlayerEliminated()
        }
    }

    private data class StagedDiceReveal(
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
        val isCounterAttack: Boolean = false
    )

    private fun buildStagedDiceReveals(
        entries: List<CombatLogEntry>,
        primaryAttacker: BattleUnit,
        primaryTarget: BattleUnit,
        allUnits: List<BattleUnit>,
        updatedTargets: List<BattleUnit>,
        isCounterAttack: Boolean = false
    ): List<StagedDiceReveal> {
        val candidateUnits = (allUnits + updatedTargets).associateBy { it.uid }
        val result = mutableListOf<StagedDiceReveal>()
        for (entry in entries) {
            val subtitleParts = entry.subtitle.substringBefore(" •").split(" vs ")
            val atkName = subtitleParts.getOrNull(0)?.trim().orEmpty()
            val defName = subtitleParts.getOrNull(1)?.trim().orEmpty()
            val atkUnit = candidateUnits.values.firstOrNull {
                it.template.name.equals(atkName, ignoreCase = true) && !it.isAllyOf(primaryTarget)
            } ?: primaryAttacker
            val defUnit = candidateUnits.values.firstOrNull {
                it.template.name.equals(defName, ignoreCase = true) && it.isAllyOf(primaryTarget)
            } ?: updatedTargets.firstOrNull {
                it.template.name.equals(defName, ignoreCase = true)
            } ?: primaryTarget

            for (step in entry.steps) {
                val isDefStep = step.phaseName == "SAVE" ||
                    step.phaseName == "FNP" ||
                    (step.phaseName == "LEADERSHIP" && step.stepLabel.contains("Centurion", ignoreCase = true))
                val anchor = if (isDefStep) defUnit else atkUnit
                result.add(
                    StagedDiceReveal(
                        worldX = anchor.worldX,
                        worldY = anchor.worldY,
                        unitName = anchor.template.name,
                        attackerName = atkUnit.template.name,
                        defenderName = defUnit.template.name,
                        weaponName = entry.title,
                        weaponStatsSummary = entry.subtitle,
                        tagsAndRerollsSummary = step.note,
                        isDefenderRoll = isDefStep,
                        step = step,
                        isCounterAttack = isCounterAttack
                    )
                )
            }
        }
        return result
    }

    private fun autoAdvanceCoopTurnIfActivePlayerEliminated() {
        val st = _battleState.value
        if (!st.active || !st.isCoopMode || st.isDeploymentPhase || st.summary != null || st.isAnimating) return
        val activeId = st.activeCoopPlayerId ?: return
        val isAi = st.isAiThinking || activeId == "AI" || st.coopTurnOrder.firstOrNull { it.id == activeId }?.isAi == true
        if (isAi) return
        if (st.units.none { it.ownerPlayerId == activeId && it.isAlive }) {
            advanceCoopTurnAfter(st, activeId)
        }
    }

    fun selectWeaponMode(mode: WeaponMode, fromLanClient: Boolean = false) {
        val state = _battleState.value
        if (!state.canAcceptInput(fromLanClient) || state.isDeploymentPhase) return
        if (shouldForwardToLanHost(fromLanClient)) {
            forwardClientAction("WEAPON_MODE") { it.put("mode", mode.name) }
            return
        }
        val selected = resolveCommandableUnit(state, fromLanClient) ?: return
        sound.play(SoundType.CLICK)

        if (mode == WeaponMode.SKILL) {
            if (selected.isTitusBlackshield) {
                spawnFloatingText(selected.pos, "XENOS BANE & SLAYER: AUTO", 0xFFFFD166L)
                return
            }
            if (selected.hasHonourOfUltramar) {
                spawnFloatingText(selected.pos, "HONOUR OF ULTRAMAR: AUTO (2+ IN FIGHT)", 0xFFFFD166L)
                return
            }
            if (selected.template.archetype == UnitArchetype.BLADEGUARD) {
                spawnFloatingText(selected.pos, "SWORDS & SHIELDS: AUTO (REROLL 1s)", 0xFF4CC9F0L)
                return
            }
            if (selected.template.archetype == UnitArchetype.DREADNOUGHT) {
                spawnFloatingText(selected.pos, "DUTY ETERNAL: AUTO (-1 WOUND IF S > T)", 0xFF4CC9F0L)
                return
            }
            if (selected.template.archetype == UnitArchetype.BLOOD_SLAUGHTERER) {
                spawnFloatingText(selected.pos, "RELENTLESS SLAUGHTER: AUTO (+6\" ON ADVANCE)", 0xFFFFD166L)
                return
            }
            if (selected.template.archetype == UnitArchetype.SPORE_MINE) {
                val adjEnemy = state.units.firstOrNull {
                    it.isAlive && selected.isEnemyOf(it) && TacticalRules.isWithinMeleeReach(selected, it, state.units)
                }
                if (adjEnemy != null) {
                    launchAction {
                        executeAttack(selected.uid, adjEnemy.uid, WeaponMode.MAIN)
                    }
                } else {
                    spawnFloatingText(selected.pos, "NO ENEMY IN MELEE RANGE", 0xFFFF4D58L)
                }
                return
            }

            val activatedPair = TacticalRules.activateSelfSkillWithPartner(selected, state.units)
            if (activatedPair != null) {
                val (selfUpdated, partnerUpdated) = activatedPair
                val units = TacticalRules.applyAuras(
                    state.units.map { u ->
                        when (u.uid) {
                            selfUpdated.uid -> selfUpdated
                            partnerUpdated?.uid -> partnerUpdated
                            else -> u
                        }
                    }
                )
                when (selected.template.archetype) {
                    UnitArchetype.VON_RYANS_LEAPER -> spawnFloatingText(selected.pos, "CHAMELEONIC CLOAK! (1T INVISIBLE)", 0xFF4CC9F0L)
                    UnitArchetype.ASSAULT_MARINE -> spawnFloatingText(selected.pos, "⚡ SHOCK ASSAULT! +1S +1AP MELEE", 0xFFFFD166L)
                    UnitArchetype.BLADEGUARD -> spawnFloatingText(selected.pos, "⚔️ REROLL 1s (HIT & SAVE 1T)", 0xFF4CC9F0L)
                    UnitArchetype.LEGIONARY -> spawnFloatingText(selected.pos, "⛧ VETERANS: REROLL WOUND 1s (1T)", 0xFFFFB703L)
                    UnitArchetype.CHAOS_LORD -> spawnFloatingText(selected.pos, "⚔️ CHANCE FOR GLORY! (+1 A/S/AP/D)", 0xFFFFD166L)
                    UnitArchetype.DEVASTATOR_CENTURION -> spawnFloatingText(selected.pos, "🎯 TARGETING PROTOCOLS: REROLL HIT 1s (RANGED)", 0xFF4CC9F0L)
                    UnitArchetype.INVADER_ATV -> spawnFloatingText(selected.pos, "🏎️ RAPID ADVANCE & FIRE SUPPORT!", 0xFF38D96CL)
                    else -> spawnFloatingText(selected.pos, "BOUNDING LEAP!", 0xFF38D96CL)
                }
                val next = recomputeSelectionOverlays(
                    state.copy(
                        units = units,
                        weaponMode = WeaponMode.MAIN,
                        moveModeActive = if (selected.template.archetype == UnitArchetype.VON_RYANS_LEAPER) false else state.moveModeActive,
                        chargeModeActive = if (selected.template.archetype == UnitArchetype.VON_RYANS_LEAPER) false else state.chargeModeActive,
                        movePreview = null,
                        chargePreview = if (selected.template.archetype == UnitArchetype.VON_RYANS_LEAPER) null else state.chargePreview,
                        targetPreview = null
                    )
                )
                _battleState.value = next
                syncCoopHostIfNeeded(next)
                return
            } else if (selected.template.archetype == UnitArchetype.VON_RYANS_LEAPER) {
                val reason = when {
                    TacticalRules.isEngagedInMelee(selected, state.units) -> "IN MELEE: CANNOT CLOAK!"
                    selected.isCloaked -> "ALREADY CLOAKED"
                    selected.skillCooldownLeft > 0 -> "CLOAK COOLDOWN (${selected.skillCooldownLeft}T)"
                    else -> "ALREADY FOUGHT"
                }
                spawnFloatingText(selected.pos, reason, 0xFFFF4D58L)
                return
            }
        }

        if (mode == WeaponMode.EXTRA_MELEE) {
            if (!selected.hasExtraMelee) return
            if (selected.hasFought) {
                spawnFloatingText(selected.pos, "MAIN MELEE FOUGHT • EXTRA LOCKED", 0xFFFF4D58L)
                return
            }
            if (selected.hasUsedExtraMelee) {
                spawnFloatingText(selected.pos, "EXTRA ATTACK ALREADY USED", 0xFF9AA3B2L)
                return
            }
            if (selected.hasAdvanced) {
                spawnFloatingText(selected.pos, "NO MELEE AFTER ADVANCE", 0xFFFF4D58L)
                return
            }
        }

        val nextMode = if (mode == WeaponMode.MAIN) WeaponMode.MAIN else if (state.weaponMode == mode) WeaponMode.MAIN else mode
        val next = recomputeSelectionOverlays(
            state.copy(
                selectedUnitUid = selected.uid,
                weaponMode = nextMode,
                selectedDarkPact = DarkPactChoice.NONE,
                moveModeActive = false,
                movePreview = null,
                chargeModeActive = false,
                chargePreview = null,
                targetPreview = null
            )
        )
        _battleState.value = next
        syncCoopHostIfNeeded(next)
    }

    fun activateAttachedPartnerSkill(fromLanClient: Boolean = false) {
        val state = _battleState.value
        if (!state.canAcceptInput(fromLanClient) || state.isDeploymentPhase) return
        if (shouldForwardToLanHost(fromLanClient)) {
            forwardClientAction("PARTNER_SKILL")
            return
        }
        val selected = resolveCommandableUnit(state, fromLanClient) ?: return
        val partner = TacticalRules.partnerOf(selected, state.units) ?: return
        val activatedPair = TacticalRules.activateSelfSkillWithPartner(partner, state.units) ?: return
        val (partnerUpdated, selfUpdated) = activatedPair
        sound.play(SoundType.CLICK)
        val units = TacticalRules.applyAuras(
            state.units.map { u ->
                when (u.uid) {
                    partnerUpdated.uid -> partnerUpdated
                    selfUpdated?.uid -> selfUpdated
                    else -> u
                }
            }
        )
        when (partner.template.archetype) {
            UnitArchetype.ASSAULT_MARINE -> spawnFloatingText(selected.pos, "⚡ SHOCK ASSAULT! +1S +1AP MELEE", 0xFFFFD166L)
            UnitArchetype.LEGIONARY -> spawnFloatingText(selected.pos, "⛧ VETERANS: REROLL WOUND 1s (1T)", 0xFFFFB703L)
            UnitArchetype.CHAOS_LORD -> spawnFloatingText(selected.pos, "⚔️ CHANCE FOR GLORY! (+1 A/S/AP/D)", 0xFFFFD166L)
            else -> spawnFloatingText(selected.pos, "${partner.template.skillName.uppercase()} ACTIVE!", 0xFF4CC9F0L)
        }
        val next = recomputeSelectionOverlays(
            state.copy(units = units, weaponMode = WeaponMode.MAIN, movePreview = null, targetPreview = null)
        )
        _battleState.value = next
        syncCoopHostIfNeeded(next)
    }

    fun switchPowerSwordProfile(fromLanClient: Boolean = false) {
        val state = _battleState.value
        if (!state.canAcceptInput(fromLanClient) || state.isDeploymentPhase) return
        if (shouldForwardToLanHost(fromLanClient)) {
            forwardClientAction("WEAPON_MODE") {
                it.put("mode", WeaponMode.EXTRA_MELEE.name)
                it.put("left", true)
            }
            return
        }
        val selected = resolveCommandableUnit(state, fromLanClient) ?: return
        if (!selected.hasMultiProfileExtraMelee) return
        if (selected.hasFought) {
            spawnFloatingText(selected.pos, "MAIN MELEE FOUGHT • EXTRA LOCKED", 0xFFFF4D58L)
            return
        }
        if (selected.hasUsedExtraMelee) {
            spawnFloatingText(selected.pos, "EXTRA ATTACK ALREADY USED", 0xFF9AA3B2L)
            return
        }
        sound.play(SoundType.CLICK)
        val nextProfile = if (selected.powerSwordProfile == com.example.model.PowerSwordProfile.STRIKE) {
            com.example.model.PowerSwordProfile.SWEEP
        } else {
            com.example.model.PowerSwordProfile.STRIKE
        }
        val units = state.units.map { u ->
            if (u.uid == selected.uid) u.copy(powerSwordProfile = nextProfile) else u
        }
        val updatedSelected = units.firstOrNull { it.uid == selected.uid }
        val nextMode = if (updatedSelected != null && TacticalRules.canUseMode(updatedSelected, WeaponMode.EXTRA_MELEE, units)) {
            WeaponMode.EXTRA_MELEE
        } else {
            state.weaponMode
        }
        val updatedTargetPreview = state.targetPreview?.let { prev ->
            val target = units.firstOrNull { it.uid == prev.targetUid && it.isAlive }
            if (updatedSelected != null && target != null) {
                TacticalRules.canTarget(updatedSelected, target, nextMode, state.map.rows, units, prev.darkPactChoice)
            } else null
        }
        val next = recomputeSelectionOverlays(
            state.copy(
                selectedUnitUid = selected.uid,
                units = units,
                weaponMode = nextMode,
                moveModeActive = false,
                movePreview = null,
                chargeModeActive = false,
                chargePreview = null,
                targetPreview = updatedTargetPreview
            )
        )
        _battleState.value = next
        spawnFloatingText(selected.pos, "⚔️ POWER SWORD: ${nextProfile.name}", 0xFFFFD166L)
        syncCoopHostIfNeeded(next)
    }

    fun switchChaosLordMelee(fromLanClient: Boolean = false) {
        val state = _battleState.value
        if (!state.canAcceptInput(fromLanClient) || state.isDeploymentPhase) return
        if (shouldForwardToLanHost(fromLanClient)) {
            forwardClientAction("SWITCH_CHAOS_LORD_MELEE")
            return
        }
        val selected = resolveCommandableUnit(state, fromLanClient) ?: return
        if (!selected.hasDualMelee || selected.hasFought) return
        sound.play(SoundType.CLICK)
        val nextChoice = if (selected.chaosLordMeleeChoice == 0) 1 else 0
        val switchedName = if (nextChoice == 1) {
            selected.template.auxMeleeProfile?.name ?: "Power fist"
        } else {
            selected.template.meleeWeaponName
        }
        val units = state.units.map { u ->
            if (u.uid == selected.uid) u.copy(chaosLordMeleeChoice = nextChoice) else u
        }
        val updatedTargetPreview = state.targetPreview?.let { prev ->
            val updatedAttacker = units.firstOrNull { it.uid == selected.uid }
            val target = units.firstOrNull { it.uid == prev.targetUid && it.isAlive }
            if (updatedAttacker != null && target != null) {
                TacticalRules.canTarget(updatedAttacker, target, prev.weaponMode, state.map.rows, units, prev.darkPactChoice)
            } else prev
        }
        val next = recomputeSelectionOverlays(
            state.copy(
                selectedUnitUid = selected.uid,
                units = units,
                weaponMode = WeaponMode.MAIN,
                targetPreview = updatedTargetPreview
            )
        )
        _battleState.value = next
        spawnFloatingText(selected.pos, "⚔️ SWITCHED: ${switchedName.uppercase()}", 0xFFFFD166L)
        syncCoopHostIfNeeded(next)
    }

    fun toggleSupercharge(fromLanClient: Boolean = false, desiredActive: Boolean? = null) {
        val state = _battleState.value
        if (!state.canAcceptInput(fromLanClient) || state.isDeploymentPhase) return
        val selected = resolveCommandableUnit(state, fromLanClient) ?: return
        if (!selected.template.hasAnySuperchargeWeapon) return
        val nextSc = desiredActive ?: !selected.superchargeEnabled
        if (shouldForwardToLanHost(fromLanClient)) {
            forwardClientAction("TOGGLE_SUPERCHARGE") {
                it.put("unitUid", selected.uid)
                it.put("left", nextSc)
            }
            return
        }
        sound.play(SoundType.CLICK)
        val updatedUnits = state.units.map { u ->
            if (u.uid == selected.uid) u.copy(superchargeEnabled = nextSc) else u
        }
        val updatedSelected = updatedUnits.firstOrNull { it.uid == selected.uid }
        val updatedTargetPreview = state.targetPreview?.let { prev ->
            val target = updatedUnits.firstOrNull { it.uid == prev.targetUid && it.isAlive }
            if (updatedSelected != null && target != null) {
                TacticalRules.canTarget(updatedSelected, target, prev.weaponMode, state.map.rows, updatedUnits, prev.darkPactChoice)
            } else prev
        }
        val next = recomputeSelectionOverlays(
            state.copy(
                selectedUnitUid = selected.uid,
                units = updatedUnits,
                targetPreview = updatedTargetPreview
            )
        )
        _battleState.value = next
        spawnFloatingText(
            pos = selected.pos,
            text = if (nextSc) "⚡ SUPERCHARGE ON [HAZARDOUS]" else "SUPERCHARGE OFF",
            colorArgb = if (nextSc) 0xFFFF9E2CL else 0xFF9FB4C8L
        )
        syncCoopHostIfNeeded(next)
    }

    fun rotateSelectedUnit(left: Boolean, fromLanClient: Boolean = false) {
        val state = _battleState.value
        if (!state.canAcceptInput(fromLanClient) || state.isDeploymentPhase) return
        if (shouldForwardToLanHost(fromLanClient)) {
            forwardClientAction("ROTATE") { it.put("left", left) }
            return
        }
        val selected = resolveCommandableUnit(state, fromLanClient) ?: return
        sound.play(SoundType.CLICK)
        val delta = if (left) 45f else -45f
        val nextDeg = ((selected.facingDeg + delta) % 360f + 360f) % 360f
        val nextFacing = TacticalRules.nearestFacingFromDeg(nextDeg)
        val units = state.units.map {
            if (it.uid == selected.uid || it.uid == selected.attachedLeaderUid || it.uid == selected.bodyguardUid) {
                it.copy(facing = nextFacing, facingDeg = nextDeg)
            } else it
        }
        _battleState.value = state.copy(selectedUnitUid = selected.uid, units = units, movePreview = null)
        syncCoopHostIfNeeded(_battleState.value)
    }

    fun joinSquad(heroUid: String, targetSquadUid: String, fromLanClient: Boolean = false) {
        val state = _battleState.value
        if (!state.canAcceptInput(fromLanClient) || state.isDeploymentPhase) return
        if (shouldForwardToLanHost(fromLanClient)) {
            val hIdx = state.units.indexOfFirst { it.uid == heroUid }
            val sIdx = state.units.indexOfFirst { it.uid == targetSquadUid }
            forwardClientAction("JOIN_SQUAD") {
                it.put("unitUid", heroUid)
                it.put("targetUid", targetSquadUid)
                if (hIdx >= 0 && sIdx >= 0) {
                    it.put("wx", hIdx.toDouble())
                    it.put("wy", sIdx.toDouble())
                }
            }
            return
        }
        sound.play(SoundType.CLICK)
        val now = System.currentTimeMillis()
        var didJoin = false
        _battleState.update { st ->
            val units = st.units.toMutableList()
            val heroIdx = units.indexOfFirst { it.uid == heroUid && it.isCharacterLeader }
            val squadIdx = units.indexOfFirst { it.uid == targetSquadUid }
            if (heroIdx < 0 || squadIdx < 0) return@update st
            val hero = units[heroIdx]
            val squad = units[squadIdx]
            if (!TacticalRules.canLeadSquad(hero, squad) || !TacticalRules.isWithinJoiningReach(hero, squad)) {
                return@update st
            }
            val syncedMove = minOf(hero.moveCmLeft, squad.moveCmLeft)
            val syncedAdv = hero.hasAdvanced || squad.hasAdvanced
            val syncedCharged = hero.hasCharged || squad.hasCharged
            val sharedFnp = hero.hasFeelNoPain ||
                hero.template.feelNoPainTarget != null ||
                hero.isHeroLeader ||
                squad.hasFeelNoPain ||
                squad.template.feelNoPainTarget != null
            val rawHero = hero.copy(
                isHero = hero.isHero,
                bodyguardUid = squad.uid,
                worldX = squad.worldX,
                worldY = squad.worldY,
                x = squad.x,
                y = squad.y,
                facing = squad.facing,
                facingDeg = squad.facingDeg,
                moveCmLeft = syncedMove,
                hasAdvanced = syncedAdv,
                hasCharged = syncedCharged,
                hasFeelNoPain = sharedFnp
            )
            val rawSquad = squad.copy(
                attachedLeaderUid = hero.uid,
                moveCmLeft = syncedMove,
                hasAdvanced = syncedAdv,
                hasCharged = syncedCharged,
                hasFeelNoPain = sharedFnp
            )
            val (updatedHero, updatedSquad) = TacticalRules.syncPartnerSharedState(rawHero, rawSquad)
            units[heroIdx] = updatedHero
            units[squadIdx] = updatedSquad
            didJoin = true
            val fx = FloatingTextVfx(nextIdCounter++, updatedHero.pos.x.toFloat(), updatedHero.pos.y.toFloat(), "${hero.template.name.uppercase()} JOINED!", 0xFF51CF66L, now)
            recomputeSelectionOverlays(
                st.copy(
                    units = TacticalRules.applyAuras(units),
                    floatingTexts = (st.floatingTexts + fx).filter { now - it.startTimeMs < 3200 },
                    movePreview = null,
                    chargePreview = null,
                    targetPreview = null
                )
            )
        }
        if (didJoin) {
            scheduleVfxCleanup()
        }
        syncCoopHostIfNeeded(_battleState.value)
    }

    fun toggleAutoFocus() {
        sound.play(SoundType.CLICK)
        _battleState.update { it.copy(autoFocusCamera = !it.autoFocusCamera) }
    }

    fun centerCamera() {
        sound.play(SoundType.CLICK)
        _battleState.update { state ->
            val target = if (state.isDeploymentPhase) {
                GridPos(
                    if (state.deploymentTeamIndex == 0) MapGenerator.DEPLOY_COLS / 2 else MapGenerator.GRID_W - 1 - MapGenerator.DEPLOY_COLS / 2,
                    MapGenerator.GRID_H / 2
                )
            } else {
                state.selectedUnit?.pos ?: GridPos(MapGenerator.GRID_W / 2, MapGenerator.GRID_H / 2)
            }
            state.copy(focusGridPos = target, centerTrigger = state.centerTrigger + 1)
        }
    }

    fun toggleSound() {
        sound.enabled = !sound.enabled
        if (sound.enabled) sound.play(SoundType.CLICK)
        _battleState.update { it.copy(soundEnabled = sound.enabled) }
    }

    fun toggleStepByStepDiceRoll() {
        val next = !_settingsState.value.stepByStepDiceRoll
        sound.play(SoundType.CLICK)
        _settingsState.update { it.copy(stepByStepDiceRoll = next) }
        prefs.edit { putBoolean("step_by_step_dice_roll", next) }
        _battleState.update { it.copy(stepByStepDiceRoll = next) }
    }

    fun toggleUnitCardCollapsed() {
        _battleState.update { it.copy(unitCardCollapsed = !it.unitCardCollapsed) }
    }

    fun dismissTurnSplash() {
        splashDismissJob?.cancel()
        _battleState.update { it.copy(turnSplash = null) }
    }

    fun endPlayerTurn(fromLanClient: Boolean = false) {
        var state = _battleState.value
        if (!fromLanClient && state.isAnimating && actionJob?.isActive != true && aiJob?.isActive != true) {
            state = recomputeSelectionOverlays(state.copy(isAnimating = false))
            _battleState.value = state
        }
        if (!state.canAcceptInput(fromLanClient) || state.isDeploymentPhase) return
        if (shouldForwardToLanHost(fromLanClient)) {
            forwardClientAction("END_TURN")
            return
        }
        sound.play(SoundType.TURN_HORN)

        if (!state.isCoopMode) {
            val (settledUnits, departedHou) = resolveHonourOfUltramarDepartures(state.units, requireHasFought = false)
            val aiFaction = settledUnits.firstOrNull { it.isAlive && it.faction != state.playerFaction }?.faction ?: state.enemyFaction
            val refreshedUnits = refreshFactionForNewTurn(clearTurnScopedMeleeBuffs(settledUnits), aiFaction)
            val firstAi = refreshedUnits.firstOrNull { it.faction == aiFaction && it.isAlive }
            val playerModels = refreshedUnits.filter { it.faction == state.playerFaction && it.isAlive }.sumOf { it.aliveModels }
            val enemyModels = refreshedUnits.filter { it.faction == aiFaction && it.isAlive }.sumOf { it.aliveModels }

            val updated = checkVictoryOrUpdate(
                state.copy(
                    activeFaction = aiFaction,
                    units = TacticalRules.applyAuras(refreshedUnits),
                    selectedUnitUid = firstAi?.uid,
                    weaponMode = WeaponMode.MAIN,
                    selectedDarkPact = DarkPactChoice.NONE,
                    moveModeActive = false,
                    movePreview = null,
                    chargeModeActive = false,
                    chargePreview = null,
                    chargeableUids = emptySet(),
                    reachableTiles = emptyMap(),
                    attackableUids = emptySet(),
                    targetPreview = null,
                    playerKills = state.playerKills + departedHou.count { it.faction != state.playerFaction },
                    enemyKills = state.enemyKills + departedHou.count { it.faction == state.playerFaction },
                    isAiThinking = true,
                    isAnimating = false,
                    focusGridPos = if (state.autoFocusCamera) firstAi?.pos else state.focusGridPos,
                    turnSplash = TurnSplashData(
                        round = state.round,
                        activeFaction = aiFaction,
                        isPlayerTurn = false,
                        marineModelsAlive = refreshedUnits.filter { it.faction == Faction.MARINES && it.isAlive }.sumOf { it.aliveModels },
                        xenosModelsAlive = refreshedUnits.filter { it.faction == Faction.XENOS && it.isAlive }.sumOf { it.aliveModels },
                        playerKills = state.playerKills + departedHou.count { it.faction != state.playerFaction },
                        playerLosses = state.enemyKills + departedHou.count { it.faction == state.playerFaction },
                        playerFaction = state.playerFaction,
                        enemyFaction = aiFaction,
                        playerModelsAlive = playerModels,
                        enemyModelsAlive = enemyModels
                    )
                )
            )
            _battleState.value = updated
            if (updated.summary == null) {
                scheduleSplashAutoDismiss()
                runAiTurnLoop(aiFaction)
            }
            return
        }

        // 4-Player Co-op Sequential Turn Rotation (P1 -> P2 -> P3 -> P4 -> optional AI -> Next Round)
        advanceCoopTurnAfter(state, state.activeCoopPlayerId)
    }

    private fun activateCoopTurnForPlayer(
        state: BattleUiState,
        playerIdx: Int,
        targetRound: Int
    ) {
        val player = state.coopTurnOrder.getOrNull(playerIdx) ?: return
        val isAiTurn = player.isAi
        val (settledUnits, departedHou) = resolveHonourOfUltramarDepartures(state.units, requireHasFought = false)
        val refreshedUnits = TacticalRules.applyAuras(
            refreshCoopPlayerForNewTurn(clearTurnScopedMeleeBuffs(settledUnits), player.id, finishedOwnerId = state.activeCoopPlayerId)
        )
        val firstUnit = refreshedUnits.firstOrNull { it.ownerPlayerId == player.id && it.isAlive }
        val houKills0 = departedHou.count { it.effectiveTeam != 0 }
        val houKills1 = departedHou.count { it.effectiveTeam == 0 }
        val updated = checkVictoryOrUpdate(
            recomputeSelectionOverlays(
                state.copy(
                    round = targetRound,
                    activeFaction = player.faction,
                    units = refreshedUnits,
                    selectedUnitUid = firstUnit?.uid,
                    coopTurnIndex = playerIdx,
                    activeCoopPlayerId = player.id,
                    activeCoopPlayerName = player.name,
                    weaponMode = WeaponMode.MAIN,
                    selectedDarkPact = DarkPactChoice.NONE,
                    moveModeActive = false,
                    movePreview = null,
                    chargeModeActive = false,
                    chargePreview = null,
                    targetPreview = null,
                    playerKills = state.playerKills + houKills0,
                    enemyKills = state.enemyKills + houKills1,
                    isAiThinking = isAiTurn,
                    isAnimating = false,
                    focusGridPos = if (state.autoFocusCamera) firstUnit?.pos else state.focusGridPos,
                    turnSplash = buildCoopTurnSplash(
                        round = targetRound,
                        activeFaction = player.faction,
                        isPlayerTurn = !isAiTurn && player.id == state.localControlledPlayerId,
                        units = refreshedUnits,
                        playerFaction = state.playerFaction,
                        enemyFaction = state.enemyFaction,
                        playerKills = state.playerKills + houKills0,
                        enemyKills = state.enemyKills + houKills1,
                        commanderLabel = if (isAiTurn) "${player.name.uppercase()} (AI) TURN" else "${player.name.uppercase()} TURN"
                    )
                )
            )
        )
        if (updated.summary == null && firstUnit == null) {
            _battleState.value = updated
            advanceCoopTurnAfter(updated, player.id)
            return
        }
        _battleState.value = updated
        syncCoopHostIfNeeded(updated)
        if (updated.summary == null) {
            scheduleSplashAutoDismiss()
            if (isAiTurn) {
                runAiTurnLoop(player.faction, aiOwnerId = player.id)
            }
        }
    }

    private fun advanceCoopTurnAfter(state: BattleUiState, finishedOwnerId: String?) {
        if (!state.active || state.summary != null || !state.isCoopMode) return
        val turnOrder = state.coopTurnOrder
        if (turnOrder.isEmpty()) return
        if (finishedOwnerId != "AI") {
            val currentIdx = finishedOwnerId?.let { id ->
                turnOrder.indexOfFirst { it.id == id }.takeIf { it >= 0 }
            } ?: state.coopTurnIndex.coerceIn(-1, turnOrder.lastIndex)
            val nextPlayerIdx = ((currentIdx + 1) until turnOrder.size).firstOrNull { idx ->
                val p = turnOrder[idx]
                p.isActive && state.units.any { it.ownerPlayerId == p.id && it.isAlive }
            }
            if (nextPlayerIdx != null) {
                activateCoopTurnForPlayer(state, nextPlayerIdx, state.round)
                return
            }

            // End of player/bot turnOrder slots in this round: check fallback Team 2 "AI" units
            val aliveAiUnits = state.units.filter { it.ownerPlayerId == "AI" && it.isAlive }
            if (aliveAiUnits.isNotEmpty()) {
                val aiFaction = aliveAiUnits.first().faction
                val (settledUnits, departedHou) = resolveHonourOfUltramarDepartures(state.units, requireHasFought = false)
                val refreshedUnits = TacticalRules.applyAuras(
                    refreshCoopPlayerForNewTurn(clearTurnScopedMeleeBuffs(settledUnits), "AI", finishedOwnerId = finishedOwnerId)
                )
                val firstAi = refreshedUnits.firstOrNull { it.ownerPlayerId == "AI" && it.isAlive }
                val houKills0 = departedHou.count { it.effectiveTeam != 0 }
                val houKills1 = departedHou.count { it.effectiveTeam == 0 }
                val updated = checkVictoryOrUpdate(
                    state.copy(
                        activeFaction = aiFaction,
                        units = refreshedUnits,
                        selectedUnitUid = firstAi?.uid,
                        activeCoopPlayerId = "AI",
                        activeCoopPlayerName = "AI Command",
                        weaponMode = WeaponMode.MAIN,
                        selectedDarkPact = DarkPactChoice.NONE,
                        moveModeActive = false,
                        movePreview = null,
                        chargeModeActive = false,
                        chargePreview = null,
                        chargeableUids = emptySet(),
                        reachableTiles = emptyMap(),
                        attackableUids = emptySet(),
                        targetPreview = null,
                        playerKills = state.playerKills + houKills0,
                        enemyKills = state.enemyKills + houKills1,
                        isAiThinking = true,
                        isAnimating = false,
                        focusGridPos = if (state.autoFocusCamera) firstAi?.pos else state.focusGridPos,
                        turnSplash = buildCoopTurnSplash(
                            round = state.round,
                            activeFaction = aiFaction,
                            isPlayerTurn = false,
                            units = refreshedUnits,
                            playerFaction = state.playerFaction,
                            enemyFaction = state.enemyFaction,
                            playerKills = state.playerKills + houKills0,
                            enemyKills = state.enemyKills + houKills1,
                            commanderLabel = "AI COMMAND TURN"
                        )
                    )
                )
                _battleState.value = updated
                syncCoopHostIfNeeded(updated)
                if (updated.summary == null) {
                    scheduleSplashAutoDismiss()
                    runAiTurnLoop(aiFaction, aiOwnerId = "AI")
                }
                return
            }
        }

        // Advance to next Round and first alive player/bot in turnOrder
        val nextRound = state.round + 1
        val firstIdx = turnOrder.indexOfFirst { p ->
            p.isActive && state.units.any { it.ownerPlayerId == p.id && it.isAlive }
        }.takeIf { it >= 0 } ?: return
        activateCoopTurnForPlayer(state, firstIdx, nextRound)
    }

    private fun aiProgressFingerprint(units: List<BattleUnit>): List<Any> =
        units.map { u ->
            listOf(
                u.uid,
                u.totalWounds,
                u.x,
                u.y,
                u.worldX,
                u.worldY,
                u.moveCmLeft,
                u.hasShot,
                u.hasFought,
                u.hasUsedExtraMelee,
                u.hasFiredMain,
                u.hasFiredPistol,
                u.hasFiredAux,
                u.hasFiredAux2,
                u.hasAdvanced,
                u.hasCharged,
                u.skillCooldownLeft,
                u.pistolCooldownLeft,
                u.buffTurnsLeft,
                u.stealthTurnsLeft,
                u.chaosLordGloryBuffActive,
                u.legionaryWoundRerollBuffActive,
                u.meleeChargeBuffActive,
                u.deathwatchXenosBuffActive,
                u.titusXenosBaneActive,
                u.centurionRerollHit1sActive
            )
        }

    private fun runAiTurnLoop(aiFaction: Faction, aiOwnerId: String? = null) {
        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            try {
                delay(1400)
                var guard = 0
                var consecutiveNoOps = 0
                var lastNoOpDecision: AiDecision? = null
                while (guard < 40) {
                    guard++
                    val current = _battleState.value
                    if (!current.active || current.summary != null ||
                        (current.isCoopMode && current.activeCoopPlayerId != aiOwnerId) ||
                        (!current.isCoopMode && current.activeFaction != aiFaction)
                    ) break

                    val decision = withContext(Dispatchers.Default) {
                        AiController.decideNextAction(
                            aiFaction = aiFaction,
                            units = current.units,
                            map = current.map.rows,
                            aiOwnerId = aiOwnerId
                        )
                    }
                    val beforeSnap = aiProgressFingerprint(current.units)
                when (decision) {
                    is AiDecision.SelfSkill -> {
                        val aiUnit = current.units.firstOrNull { it.uid == decision.unitUid }
                        val activatedPair = aiUnit?.let { TacticalRules.activateSelfSkillWithPartner(it, current.units) }
                        val units = if (activatedPair != null) {
                            val (updatedSrc, updatedPartner) = activatedPair
                            TacticalRules.applyAuras(
                                current.units.map { u ->
                                    when (u.uid) {
                                        updatedSrc.uid -> updatedSrc
                                        updatedPartner?.uid -> updatedPartner
                                        else -> u
                                    }
                                }
                            )
                        } else {
                            current.units
                        }
                        val u = units.firstOrNull { it.uid == decision.unitUid }
                        if (u != null) {
                            when (u.template.archetype) {
                                UnitArchetype.VON_RYANS_LEAPER -> spawnFloatingText(u.pos, "CHAMELEONIC CLOAK!", 0xFF4CC9F0L)
                                UnitArchetype.ASSAULT_MARINE -> spawnFloatingText(u.pos, "⚡ SHOCK ASSAULT! +1S +1AP", 0xFFFFD166L)
                                UnitArchetype.BLADEGUARD -> spawnFloatingText(u.pos, "⚔️ REROLL 1s (HIT & SAVE)", 0xFF4CC9F0L)
                                UnitArchetype.LEGIONARY -> spawnFloatingText(u.pos, "⛧ VETERANS: REROLL WOUND 1s!", 0xFFFFB703L)
                                UnitArchetype.CHAOS_LORD -> spawnFloatingText(u.pos, "⚔️ CHANCE FOR GLORY! (+1 A/S/AP/D)", 0xFFFFD166L)
                                UnitArchetype.DEVASTATOR_CENTURION -> spawnFloatingText(u.pos, "🎯 TARGETING: REROLL HIT 1s (RANGED)", 0xFF4CC9F0L)
                                else -> spawnFloatingText(u.pos, "LEAP!", 0xFFC77DFFL)
                            }
                        }
                        _battleState.update { it.copy(units = units, focusGridPos = if (it.autoFocusCamera) u?.pos else it.focusGridPos) }
                        syncCoopHostIfNeeded(_battleState.value)
                        delay(840)
                    }
                    is AiDecision.Teleport -> {
                        performTeleport(decision.unitUid, decision.targetPos)
                        delay(900)
                    }
                    is AiDecision.SeedSporeMine -> {
                        performSeedSporeMine(decision.unitUid, decision.targetPos)
                        delay(900)
                    }
                    is AiDecision.Advance -> {
                        val advUnit0 = current.units.firstOrNull { it.uid == decision.unitUid }
                        val advRes = if (advUnit0 != null) {
                            TacticalRules.resolveAdvance(advUnit0)
                        } else {
                            val (r, c) = TacticalRules.rollAdvanceBonus()
                            com.example.engine.AdvanceResult(rawRoll = r, roll = r, bonusCm = c)
                        }
                        val advPartnerUid = advUnit0?.attachedLeaderUid ?: advUnit0?.bodyguardUid
                        val units = current.units.map { u ->
                            if (u.uid != decision.unitUid && u.uid != advPartnerUid) u
                            else {
                                val canAssault = TacticalRules.hasEffectivePassive(u, "assault_intercessors", current.units) || u.template.mainWeaponAssault
                                val advTag = when {
                                    advRes.isAutoNoRoll -> "ADVANCE AUTO +${advRes.bonusCm.toInt()} cm"
                                    advRes.impaledPenalty -> "ADVANCE +${advRes.roll} cm (${advRes.rawRoll}-2 IMPALED)"
                                    canAssault -> "ADVANCE +${advRes.roll} cm (ASSAULT)"
                                    else -> "ADVANCE +${advRes.roll} cm"
                                }
                                u.copy(
                                    moveCmLeft = u.moveCmLeft + advRes.bonusCm,
                                    hasAdvanced = true,
                                    activeBuffLabel = advTag
                                )
                            }
                        }
                        val u = units.firstOrNull { it.uid == decision.unitUid }
                        val advLog = u?.let { advUnit ->
                            CombatLogEntry(
                                id = nextIdCounter++,
                                round = current.round,
                                faction = advUnit.faction,
                                title = "${advUnit.template.name.uppercase()} • ADVANCE",
                                subtitle = when {
                                    advRes.isAutoNoRoll -> "RELENTLESS SLAUGHTER • AUTO"
                                    advRes.impaledPenalty -> "MOVEMENT PHASE • 1D6 (-2 IMPALED)"
                                    else -> "MOVEMENT PHASE • 1D6"
                                },
                                steps = listOf(
                                    DiceStepDetail(
                                        phaseName = "ADVANCE",
                                        stepLabel = when {
                                            advRes.isAutoNoRoll -> "AUTO ADVANCE (+6\" NO ROLL)"
                                            advRes.impaledPenalty -> "1D6-2 ADVANCE"
                                            else -> "1D6 ADVANCE"
                                        },
                                        targetNeeded = 1,
                                        rolled = if (advRes.isAutoNoRoll) 0 else 1,
                                        passed = 1,
                                        failed = 0,
                                        diceValues = if (advRes.isAutoNoRoll) emptyList() else listOf(advRes.rawRoll),
                                        note = when {
                                            advRes.isAutoNoRoll -> "NO ADVANCE ROLL • NO SHOOT/CHRG"
                                            advRes.impaledPenalty -> "RAW ${advRes.rawRoll} -2 IMPALED = +${advRes.roll} cm"
                                            advUnit.template.mainWeaponAssault -> "ASSAULT OK"
                                            else -> "NO SHOOT/CHRG"
                                        }
                                    )
                                ),
                                resultSummary = if (advRes.isAutoNoRoll) "+${advRes.bonusCm.toInt()} cm Move (AUTO)" else "+${advRes.roll} cm Move",
                                isSuccess = true
                            )
                        }
                        if (u != null) {
                            val floatMsg = when {
                                advRes.isAutoNoRoll -> "RELENTLESS SLAUGHTER: AUTO +${advRes.bonusCm.toInt()} cm"
                                advRes.impaledPenalty -> "ADVANCE +${advRes.roll} cm (${advRes.rawRoll}-2 IMPALED)"
                                else -> "ADVANCE +${advRes.roll} cm"
                            }
                            spawnFloatingText(u.pos, floatMsg, if (advRes.impaledPenalty) 0xFFFFB703L else 0xFF38D96CL)
                        }
                        _battleState.update { st ->
                            st.copy(
                                units = units,
                                focusGridPos = if (st.autoFocusCamera) u?.pos else st.focusGridPos,
                                combatLogs = if (advLog != null) appendCombatLogs(st.combatLogs, listOf(advLog)) else st.combatLogs
                            )
                        }
                        syncCoopHostIfNeeded(_battleState.value)
                        delay(650)
                    }
                    is AiDecision.Charge -> {
                        executeChargeAttempt(decision.unitUid, decision.preview)
                        delay(850)
                    }
                    is AiDecision.Move -> {
                        performMoveAlongPath(decision.unitUid, decision.path, decision.cost)
                        delay(700)
                    }
                    is AiDecision.Attack -> {
                        val curAtk = _battleState.value.units.firstOrNull { it.uid == decision.attackerUid }
                        if (curAtk != null && curAtk.superchargeEnabled != decision.supercharge) {
                            _battleState.update { st ->
                                st.copy(
                                    units = st.units.map { u ->
                                        if (u.uid == decision.attackerUid) u.copy(superchargeEnabled = decision.supercharge) else u
                                    }
                                )
                            }
                        }
                        executeAttack(
                            attackerUid = decision.attackerUid,
                            targetUid = decision.targetUid,
                            mode = decision.mode,
                            darkPactChoice = decision.darkPactChoice
                        )
                        delay(1300)
                    }
                    AiDecision.TurnComplete -> break
                }
                val afterSnap = aiProgressFingerprint(_battleState.value.units)
                if (afterSnap == beforeSnap) {
                    consecutiveNoOps++
                    if (decision == lastNoOpDecision || consecutiveNoOps >= 2) break
                    lastNoOpDecision = decision
                } else {
                    consecutiveNoOps = 0
                    lastNoOpDecision = null
                }
            }

            // Transition to next Co-op player/bot or back to Skirmish player turn
            val endState = _battleState.value
            val stillSameTurn = endState.active && endState.summary == null &&
                ((endState.isCoopMode && endState.activeCoopPlayerId == aiOwnerId) ||
                    (!endState.isCoopMode && endState.activeFaction == aiFaction))
            if (stillSameTurn) {
                sound.play(SoundType.TURN_HORN)
                if (endState.isCoopMode) {
                    advanceCoopTurnAfter(endState, aiOwnerId)
                } else {
                    val nextRound = endState.round + 1
                    val (settledEndUnits, departedEndHou) = resolveHonourOfUltramarDepartures(endState.units, requireHasFought = false)
                    val refreshed = TacticalRules.applyAuras(refreshFactionForNewTurn(clearTurnScopedMeleeBuffs(settledEndUnits), endState.playerFaction))
                    val firstPlayer = refreshed.firstOrNull { it.faction == endState.playerFaction && it.isAlive }
                    val resolvedEnemy = refreshed.firstOrNull { it.faction != endState.playerFaction }?.faction ?: endState.enemyFaction
                    val playerModels = refreshed.filter { it.faction == endState.playerFaction && it.isAlive }.sumOf { it.aliveModels }
                    val enemyModels = refreshed.filter { it.faction != endState.playerFaction && it.isAlive }.sumOf { it.aliveModels }
                    val nextPlayerKills = endState.playerKills + departedEndHou.count { it.faction != endState.playerFaction }
                    val nextEnemyKills = endState.enemyKills + departedEndHou.count { it.faction == endState.playerFaction }
                    val nextState = checkVictoryOrUpdate(
                        endState.copy(
                            round = nextRound,
                            activeFaction = endState.playerFaction,
                            units = refreshed,
                            selectedUnitUid = firstPlayer?.uid,
                            weaponMode = WeaponMode.MAIN,
                            selectedDarkPact = DarkPactChoice.NONE,
                            moveModeActive = false,
                            movePreview = null,
                            chargeModeActive = false,
                            chargePreview = null,
                            chargeableUids = emptySet(),
                            isAiThinking = false,
                            isAnimating = false,
                            playerKills = nextPlayerKills,
                            enemyKills = nextEnemyKills,
                            focusGridPos = if (endState.autoFocusCamera) firstPlayer?.pos else endState.focusGridPos,
                            turnSplash = TurnSplashData(
                                round = nextRound,
                                activeFaction = endState.playerFaction,
                                isPlayerTurn = true,
                                marineModelsAlive = refreshed.filter { it.faction == Faction.MARINES && it.isAlive }.sumOf { it.aliveModels },
                                xenosModelsAlive = refreshed.filter { it.faction == Faction.XENOS && it.isAlive }.sumOf { it.aliveModels },
                                playerKills = nextPlayerKills,
                                playerLosses = nextEnemyKills,
                                playerFaction = endState.playerFaction,
                                enemyFaction = resolvedEnemy,
                                playerModelsAlive = playerModels,
                                enemyModelsAlive = enemyModels
                            )
                        )
                    )
                    _battleState.value = recomputeSelectionOverlays(nextState)
                    if (nextState.summary == null) {
                        scheduleSplashAutoDismiss()
                    }
                }
            }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                val cur = _battleState.value
                if (cur.active && cur.summary == null) {
                    val healed = cur.copy(isAnimating = false)
                    if (healed.isCoopMode && healed.activeCoopPlayerId == aiOwnerId) {
                        _battleState.value = healed
                        advanceCoopTurnAfter(healed, aiOwnerId)
                    } else if (!healed.isCoopMode && healed.activeFaction == aiFaction) {
                        _battleState.value = recomputeSelectionOverlays(healed.copy(isAiThinking = false, activeFaction = healed.playerFaction))
                    }
                }
            }
        }
    }

    private fun resolveHonourOfUltramarDepartures(
        units: List<BattleUnit>,
        requireHasFought: Boolean
    ): Pair<List<BattleUnit>, List<BattleUnit>> {
        val departing = units.filter { u ->
            u.isAlive && u.honourOfUltramarPendingRemoval && (!requireHasFought || u.hasFought)
        }
        if (departing.isEmpty()) return units to emptyList()
        val departingUids = departing.map { it.uid }.toSet()
        val departingByUid = departing.associateBy { it.uid }
        val updated = units.map { u ->
            when {
                u.uid in departingUids -> u.copy(
                    totalWounds = 0,
                    honourOfUltramarPendingRemoval = false,
                    bodyguardUid = null
                )
                u.attachedLeaderUid in departingUids -> {
                    val depLeader = departingByUid[u.attachedLeaderUid]
                    val depId = depLeader?.template?.id ?: "captain_titus"
                    val newInherited = (u.inheritedPassiveIds + depId + (depLeader?.inheritedPassiveIds ?: emptyList())).distinct()
                    val preservedFnp = u.hasFeelNoPain || (depLeader?.hasFeelNoPain == true) || TacticalRules.feelNoPainTarget(depLeader ?: u) != null
                    u.copy(
                        attachedLeaderUid = null,
                        hasFeelNoPain = preservedFnp,
                        deathwatchXenosBuffActive = u.deathwatchXenosBuffActive || (depLeader?.deathwatchXenosBuffActive == true),
                        inheritedPassiveIds = newInherited
                    )
                }
                else -> u
            }
        }
        return updated to departing
    }

    private fun refreshCoopPlayerForNewTurn(
        units: List<BattleUnit>,
        ownerId: String,
        finishedOwnerId: String? = null
    ): List<BattleUnit> {
        val incomingTeam = if (ownerId in listOf("p1", "p2")) 0 else 1
        return units.map { u ->
            if (!u.isAlive) u
            else {
                val clearedMark = if (u.markedByTeam != null && u.markedByTeam != incomingTeam) null else u.markedByTeam
                if (u.ownerPlayerId != ownerId) {
                    val finishedTurn = finishedOwnerId != null && u.ownerPlayerId == finishedOwnerId
                    val nextImpaled = if (finishedTurn) 0 else u.impaledTurnsLeft
                    if (u.markedByTeam == clearedMark && u.impaledTurnsLeft == nextImpaled) u
                    else u.copy(markedByTeam = clearedMark, impaledTurnsLeft = nextImpaled)
                } else {
                    val nextBuffTurns = (u.buffTurnsLeft - 1).coerceAtLeast(0)
                    val nextDamageReduction = (u.damageReductionTurns - 1).coerceAtLeast(0)
                    val nextStealthTurns = (u.stealthTurnsLeft - 1).coerceAtLeast(0)
                    val impaledMove = if (u.impaledTurnsLeft > 0) {
                        (u.template.moveCm - 5).coerceAtLeast(3).toFloat()
                    } else u.template.moveCm.toFloat()
                    u.copy(
                        moveCmLeft = impaledMove,
                        hasAdvanced = false,
                        hasCharged = false,
                        hasShot = false,
                        hasFought = false,
                        hasUsedExtraMelee = false,
                        hasFiredMain = false,
                        hasFiredPistol = false,
                        hasFiredAux = false,
                        hasFiredAux2 = false,
                        skillCooldownLeft = (u.skillCooldownLeft - 1).coerceAtLeast(0),
                        pistolCooldownLeft = (u.pistolCooldownLeft - 1).coerceAtLeast(0),
                        buffTurnsLeft = nextBuffTurns,
                        damageReductionTurns = nextDamageReduction,
                        stealthTurnsLeft = nextStealthTurns,
                        activeBuffLabel = if (nextBuffTurns > 0 || nextDamageReduction > 0 || nextStealthTurns > 0) u.activeBuffLabel else null,
                        markedByTeam = clearedMark,
                        meleeChargeBuffActive = false,
                        bladeguardRerollBuffActive = false,
                        legionaryWoundRerollBuffActive = false,
                        unholyBloodshedActive = false,
                        darkPactApBuffActive = false,
                        darkPactRerollUsed = false,
                        chaosLordGloryBuffActive = false,
                        brutalisChargeBuffActive = false,
                        brutalisStackEarnedThisTurn = false,
                        chaosSpawnStackEarnedThisTurn = false,
                        titusBlackshieldStacksThisTurn = 0,
                        deathwatchXenosBuffActive = false,
                        centurionRerollHit1sActive = false,
                        seededThisTurn = false,
                        superchargeEnabled = false
                    )
                }
            }
        }
    }

    private fun clearTurnScopedMeleeBuffs(units: List<BattleUnit>): List<BattleUnit> =
        units.map { u ->
            if (!u.meleeChargeBuffActive && !u.bladeguardRerollBuffActive && !u.chaosLordGloryBuffActive && !u.brutalisChargeBuffActive && !u.brutalisStackEarnedThisTurn && !u.chaosSpawnStackEarnedThisTurn && u.titusBlackshieldStacksThisTurn == 0 && !u.unholyBloodshedActive && !u.darkPactApBuffActive && !u.darkPactRerollUsed && !u.deathwatchXenosBuffActive && !u.centurionRerollHit1sActive) u
            else u.copy(
                meleeChargeBuffActive = false,
                bladeguardRerollBuffActive = false,
                chaosLordGloryBuffActive = false,
                brutalisChargeBuffActive = false,
                brutalisStackEarnedThisTurn = false,
                chaosSpawnStackEarnedThisTurn = false,
                titusBlackshieldStacksThisTurn = 0,
                deathwatchXenosBuffActive = false,
                centurionRerollHit1sActive = false,
                unholyBloodshedActive = false,
                darkPactApBuffActive = false,
                darkPactRerollUsed = false,
                activeBuffLabel = if (u.activeBuffLabel == "+1S +1AP MELEE" ||
                    u.activeBuffLabel == "REROLL 1s (HIT & SAVE)" ||
                    u.activeBuffLabel == "CHANCE FOR GLORY (+1 ALL)" ||
                    u.activeBuffLabel == "UNHOLY BLOODSHED (DEV WOUNDS)" ||
                    u.activeBuffLabel == "DARK PACT: AP-1 ALL" ||
                    u.activeBuffLabel == "UNHOLY BLOODSHED + AP-1" ||
                    u.activeBuffLabel == "+1A +1D vs XENOS" ||
                    u.activeBuffLabel == "REROLL HIT 1s (RANGED)" ||
                    u.activeBuffLabel?.startsWith("BRUTALIS") == true
                ) null else u.activeBuffLabel
            )
        }

    private fun refreshFactionForNewTurn(units: List<BattleUnit>, faction: Faction): List<BattleUnit> {
        val incomingTeam = units.firstOrNull { it.faction == faction && it.isAlive }?.effectiveTeam
            ?: if (faction == Faction.MARINES) 0 else 1
        return units.map { u ->
            if (!u.isAlive) u
            else {
                val clearedMark = if (u.markedByTeam != null && u.markedByTeam != incomingTeam) null else u.markedByTeam
                if (u.faction != faction) {
                    val clearedImpaled = 0
                    if (u.markedByTeam == clearedMark && u.impaledTurnsLeft == clearedImpaled) u
                    else u.copy(markedByTeam = clearedMark, impaledTurnsLeft = clearedImpaled)
                } else {
                    val nextBuffTurns = (u.buffTurnsLeft - 1).coerceAtLeast(0)
                    val nextDamageReduction = (u.damageReductionTurns - 1).coerceAtLeast(0)
                    val nextStealthTurns = (u.stealthTurnsLeft - 1).coerceAtLeast(0)
                    val impaledMove = if (u.impaledTurnsLeft > 0) {
                        (u.template.moveCm - 5).coerceAtLeast(3).toFloat()
                    } else u.template.moveCm.toFloat()
                    u.copy(
                        moveCmLeft = impaledMove,
                        hasAdvanced = false,
                        hasCharged = false,
                        hasShot = false,
                        hasFought = false,
                        hasUsedExtraMelee = false,
                        hasFiredMain = false,
                        hasFiredPistol = false,
                        hasFiredAux = false,
                        hasFiredAux2 = false,
                        skillCooldownLeft = (u.skillCooldownLeft - 1).coerceAtLeast(0),
                        pistolCooldownLeft = (u.pistolCooldownLeft - 1).coerceAtLeast(0),
                        buffTurnsLeft = nextBuffTurns,
                        damageReductionTurns = nextDamageReduction,
                        stealthTurnsLeft = nextStealthTurns,
                        activeBuffLabel = if (nextBuffTurns > 0 || nextDamageReduction > 0 || nextStealthTurns > 0) u.activeBuffLabel else null,
                        markedByTeam = clearedMark,
                        meleeChargeBuffActive = false,
                        bladeguardRerollBuffActive = false,
                        legionaryWoundRerollBuffActive = false,
                        unholyBloodshedActive = false,
                        darkPactApBuffActive = false,
                        darkPactRerollUsed = false,
                        chaosLordGloryBuffActive = false,
                        brutalisChargeBuffActive = false,
                        brutalisStackEarnedThisTurn = false,
                        chaosSpawnStackEarnedThisTurn = false,
                        titusBlackshieldStacksThisTurn = 0,
                        deathwatchXenosBuffActive = false,
                        centurionRerollHit1sActive = false,
                        seededThisTurn = false,
                        superchargeEnabled = false
                    )
                }
            }
        }
    }

    private fun defaultWeaponModeFor(unit: BattleUnit?, allUnits: List<BattleUnit>): WeaponMode {
        if (unit == null) return WeaponMode.MAIN
        if (!unit.canFireAllRanged || !unit.template.isRangedMain) return WeaponMode.MAIN
        if (unit.hasCharged) return if (unit.isMonsterOrVehicle) WeaponMode.MELEE else WeaponMode.MAIN
        val candidates = listOf(
            WeaponMode.MAIN,
            WeaponMode.PISTOL,
            WeaponMode.AUX_RANGED,
            WeaponMode.AUX_RANGED_2,
            if (unit.isMonsterOrVehicle) WeaponMode.MELEE else WeaponMode.MAIN
        )
        return candidates.firstOrNull { TacticalRules.canUseMode(unit, it, allUnits) } ?: WeaponMode.MAIN
    }

    private fun recomputeSelectionOverlays(state: BattleUiState): BattleUiState {
        val selected = state.selectedUnit
        if (selected == null || !state.canCommandUnit(selected, isRemoteClientAction = true) || state.isAnimating) {
            return state.copy(
                reachableTiles = emptyMap(),
                moveParents = emptyMap(),
                attackableUids = emptySet(),
                chargeableUids = emptySet()
            )
        }

        val inMelee = TacticalRules.isEngagedInMelee(selected, state.units)

        if ((selected.template.archetype == UnitArchetype.TERMINATOR || selected.template.archetype == UnitArchetype.CHAOS_TERMINATOR) && state.weaponMode == WeaponMode.SKILL) {
            val canTeleport = !inMelee && selected.skillCooldownLeft == 0 && !selected.hasAdvanced && !selected.hasCharged
            val teleportTiles = if (canTeleport) {
                TacticalRules.computeTeleportTiles(selected, state.map.rows, state.units)
            } else emptySet()
            return state.copy(
                moveModeActive = false,
                chargeModeActive = false,
                reachableTiles = teleportTiles.associateWith { 0 },
                moveParents = emptyMap(),
                attackableUids = emptySet(),
                chargeableUids = emptySet()
            )
        }

        if (selected.template.archetype == UnitArchetype.BIOVORE && state.weaponMode == WeaponMode.SKILL) {
            val canSeed = !inMelee && selected.skillCooldownLeft == 0 && !selected.hasAdvanced && !selected.hasCharged
            val seedTiles = if (canSeed) {
                TacticalRules.computeSeedSporeMineTiles(selected, state.map.rows, state.units, maxDist = 8, minEnemyDistCm = 8.0f)
            } else emptySet()
            return state.copy(
                moveModeActive = false,
                chargeModeActive = false,
                reachableTiles = seedTiles.associateWith { 0 },
                moveParents = emptyMap(),
                attackableUids = emptySet(),
                chargeableUids = emptySet()
            )
        }

        val effectiveMoveMode = if (inMelee || selected.seededThisTurn || selected.isCloaked) false else state.moveModeActive
        val effectiveChargeMode = if (inMelee || selected.isCloaked) false else state.chargeModeActive

        val chargeable = if (effectiveChargeMode) {
            TacticalRules.computeChargeableTargets(selected, state.units, state.map.rows)
        } else emptySet()

        val attackable = if (effectiveChargeMode) {
            emptySet()
        } else {
            state.units
                .filter { it.isAlive && selected.isEnemyOf(it) }
                .filter { enemy ->
                    val p = TacticalRules.canTarget(selected, enemy, state.weaponMode, state.map.rows, state.units)
                    p != null && p.inRange && p.hasLos
                }
                .map { it.uid }
                .toSet()
        }

        return state.copy(
            moveModeActive = effectiveMoveMode,
            chargeModeActive = effectiveChargeMode,
            movePreview = if (inMelee || selected.isCloaked) null else state.movePreview,
            chargePreview = if (inMelee || selected.isCloaked) null else state.chargePreview,
            reachableTiles = emptyMap(),
            moveParents = emptyMap(),
            attackableUids = attackable,
            chargeableUids = chargeable
        )
    }

    private fun checkVictoryOrUpdate(state: BattleUiState): BattleUiState {
        if (state.isCoopMode) {
            val team0Alive = state.units.any { it.effectiveTeam == 0 && it.isAlive }
            val team1Alive = state.units.any { it.effectiveTeam == 1 && it.isAlive }
            if (team0Alive && team1Alive) return state

            aiJob?.cancel()
            actionJob?.cancel()
            sound.play(SoundType.VICTORY)
            val winningTeam = if (team0Alive) 0 else 1
            val winnerFaction = state.units.firstOrNull { it.effectiveTeam == winningTeam && it.isAlive }?.faction
                ?: if (winningTeam == 0) Faction.MARINES else Faction.XENOS
            val winnerLabel = if (winningTeam == 0) "TEAM 1 (WEST)" else "TEAM 2 (EAST)"
            val localTeam = if (state.localControlledPlayerId in listOf("p3", "p4")) 1 else 0
            val playerWon = winningTeam == localTeam
            val totalDmg = state.units.filter { it.effectiveTeam == localTeam }.sumOf { it.damageDealt }

            return state.copy(
                isAiThinking = false,
                isAnimating = false,
                reachableTiles = emptyMap(),
                attackableUids = emptySet(),
                targetPreview = null,
                summary = BattleSummary(
                    winner = winnerFaction,
                    playerWon = playerWon,
                    rounds = state.round,
                    playerKills = state.playerKills,
                    enemyKills = state.enemyKills,
                    totalDamageDealt = totalDmg,
                    winnerLabel = winnerLabel
                )
            )
        }

        val playerAlive = state.units.any { it.faction == state.playerFaction && it.isAlive }
        val enemyAlive = state.units.any { it.faction != state.playerFaction && it.isAlive }
        if (playerAlive && enemyAlive) return state

        aiJob?.cancel()
        actionJob?.cancel()
        sound.play(SoundType.VICTORY)
        val winner = if (playerAlive) {
            state.playerFaction
        } else {
            state.units.firstOrNull { it.faction != state.playerFaction }?.faction ?: state.enemyFaction
        }
        val playerWon = winner == state.playerFaction
        val totalDmg = state.units.filter { it.faction == state.playerFaction }.sumOf { it.damageDealt }

        viewModelScope.launch {
            repository.recordBattle(
                BattleRecordEntity(
                    winnerFaction = winner.displayName,
                    playerFaction = state.playerFaction.displayName,
                    playerWon = playerWon,
                    rounds = state.round,
                    playerKills = state.playerKills,
                    enemyKills = state.enemyKills
                )
            )
        }

        return state.copy(
            isAiThinking = false,
            isAnimating = false,
            reachableTiles = emptyMap(),
            attackableUids = emptySet(),
            targetPreview = null,
            summary = BattleSummary(
                winner = winner,
                playerWon = playerWon,
                rounds = state.round,
                playerKills = state.playerKills,
                enemyKills = state.enemyKills,
                totalDamageDealt = totalDmg
            )
        )
    }

    private fun spawnFloatingText(pos: GridPos, text: String, colorArgb: Long) {
        val now = System.currentTimeMillis()
        val fx = FloatingTextVfx(nextIdCounter++, pos.x.toFloat(), pos.y.toFloat(), text, colorArgb, now)
        _battleState.update { state ->
            state.copy(floatingTexts = (state.floatingTexts + fx).filter { now - it.startTimeMs < 3200 })
        }
        scheduleVfxCleanup()
    }

    private fun scheduleVfxCleanup() {
        viewModelScope.launch {
            delay(3400)
            val now = System.currentTimeMillis()
            _battleState.update { state ->
                val nextProj = state.projectiles.filter { now - it.startTimeMs < 1800 }
                val nextFloats = state.floatingTexts.filter { now - it.startTimeMs < 3200 }
                if (nextProj.size == state.projectiles.size && nextFloats.size == state.floatingTexts.size) {
                    state
                } else {
                    state.copy(projectiles = nextProj, floatingTexts = nextFloats)
                }
            }
        }
    }

    private fun appendCombatLogs(
        existing: List<CombatLogEntry>,
        additions: List<CombatLogEntry>,
        maxEntries: Int = 40
    ): List<CombatLogEntry> {
        if (additions.isEmpty()) return existing
        return (additions.reversed() + existing).take(maxEntries)
    }

    private fun buildCoopTurnSplash(
        round: Int,
        activeFaction: Faction,
        isPlayerTurn: Boolean,
        units: List<BattleUnit>,
        playerFaction: Faction,
        enemyFaction: Faction,
        playerKills: Int,
        enemyKills: Int,
        commanderLabel: String
    ): TurnSplashData {
        val team0Models = units.filter { it.effectiveTeam == 0 && it.isAlive }.sumOf { it.aliveModels }
        val team1Models = units.filter { it.effectiveTeam == 1 && it.isAlive }.sumOf { it.aliveModels }
        return TurnSplashData(
            round = round,
            activeFaction = activeFaction,
            isPlayerTurn = isPlayerTurn,
            marineModelsAlive = units.filter { it.faction == Faction.MARINES && it.isAlive }.sumOf { it.aliveModels },
            xenosModelsAlive = units.filter { it.faction == Faction.XENOS && it.isAlive }.sumOf { it.aliveModels },
            playerKills = playerKills,
            playerLosses = enemyKills,
            commanderLabel = commanderLabel,
            playerFaction = playerFaction,
            enemyFaction = enemyFaction,
            playerModelsAlive = team0Models,
            enemyModelsAlive = team1Models
        )
    }

    private fun scheduleSetupStatusAutoDismiss(durationMs: Long = 3200L) {
        setupStatusJob?.cancel()
        setupStatusJob = viewModelScope.launch {
            delay(durationMs)
            _setupState.update { it.copy(statusMessage = null, statusIsError = false) }
        }
    }

    private fun scheduleSplashAutoDismiss() {
        splashDismissJob?.cancel()
        splashDismissJob = viewModelScope.launch {
            delay(2800)
            _battleState.update { it.copy(turnSplash = null) }
        }
    }
}
