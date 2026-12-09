package com.example.ui.battle

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import com.example.engine.MapGenerator
import com.example.engine.SquadFormation
import com.example.engine.TacticalRules
import com.example.model.Faction
import com.example.model.GridPos
import com.example.model.TerrainType
import com.example.model.UnitArchetype
import com.example.model.WeaponMode
import com.example.viewmodel.BattleUiState
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.IdentityHashMap
import java.util.concurrent.atomic.AtomicReference
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class GlesBattleRenderer(
    private val cameraRig: SharedCameraRig
) : GLSurfaceView.Renderer {

    val sceneRef = AtomicReference(BattleUiState())

    private class GpuVbo(
        val id: Int,
        val vertexCount: Int,
        val uvVboId: Int = 0,
        val texId: Int = 0
    )

    private val vboCache = IdentityHashMap<MeshGeometry, GpuVbo>()
    private var lastBoundVboId = -1

    private var bakedMapId = Long.MIN_VALUE
    private var floorBatchVbo: GpuVbo? = null
    private var terrainBatchVbo: GpuVbo? = null
    private val objectiveCoords = ArrayList<GridPos>(4)

    private var program = 0
    private var aPos = 0
    private var aNormal = 0
    private var aColor = 0
    private var aTexCoord = 0
    private var uMvp = 0
    private var uModel = 0
    private var uEyePos = 0
    private var uTint = 0
    private var uUnlit = 0
    private var uIsUnit = 0
    private var uTime = 0
    private var uGraphicsLevel = 0
    private var uBrightness = 0
    private var uTexture = 0
    private var uHasTexture = 0

    // Pre-allocated scratch matrices & vectors (0 allocations per frame)
    private val projMat = FloatArray(16)
    private val viewMat = FloatArray(16)
    private val vpMat = FloatArray(16)
    private val modelMat = FloatArray(16)
    private val mvpMat = FloatArray(16)
    private val eyePos = FloatArray(3)
    private val genBuf = IntArray(1)
    private val uploadChunkFloats = 128 * 1024
    private val uploadStagingBytes: ByteBuffer = ByteBuffer
        .allocateDirect(uploadChunkFloats * 4)
        .order(ByteOrder.nativeOrder())
    private val uploadStagingFloats: FloatBuffer = uploadStagingBytes.asFloatBuffer()

    // Pre-allocated atmospheric embers & ash particles (0 allocations per frame)
    private val emberCount = 48
    private val emberX = FloatArray(emberCount)
    private val emberZ = FloatArray(emberCount)
    private val emberPhase = FloatArray(emberCount)
    private val emberSpeed = FloatArray(emberCount)
    private val emberSize = FloatArray(emberCount)
    private val emberIsHot = BooleanArray(emberCount)

    private var viewW = 1
    private var viewH = 1
    private var startTimeMs = System.currentTimeMillis()
    private var lastFrameTimeNs = System.nanoTime()
    private val unitVisPos = HashMap<String, FloatArray>(32)
    private val squadOffsetScratch = FloatArray(2)
    private val cachedMeshBaseDiam = HashMap<Pair<UnitArchetype, String>, Float>(32)

    private class VisibleModelItem {
        var wx = 0f
        var wy = 0f
        var wz = 0f
        var yawDeg = 0f
        var scale = 1f
        var shadowScale = 1f
        var shadowOffsetX = 0.06f
        var shadowOffsetZ = 0.05f
        var isCloaked = false
        var vbo: GpuVbo? = null
    }

    private val maxVisibleModels = 256
    private val visibleModels = Array(maxVisibleModels) { VisibleModelItem() }
    private var visibleModelCount = 0

    private fun isSphereInFrustum(wx: Float, wy: Float, wz: Float, radius: Float): Boolean {
        val cx = vpMat[0] * wx + vpMat[4] * wy + vpMat[8] * wz + vpMat[12]
        val cy = vpMat[1] * wx + vpMat[5] * wy + vpMat[9] * wz + vpMat[13]
        val cz = vpMat[2] * wx + vpMat[6] * wy + vpMat[10] * wz + vpMat[14]
        val cw = vpMat[3] * wx + vpMat[7] * wy + vpMat[11] * wz + vpMat[15]

        val margin = maxOf(cw * 0.18f, radius * 1.6f)
        if (cw < -margin) return false
        val bound = cw + margin
        if (cx < -bound || cx > bound) return false
        if (cy < -bound || cy > bound) return false
        if (cz < -bound || cz > bound * 2.2f) return false
        return true
    }

    init {
        for (i in 0 until emberCount) {
            val h1 = ((i * 73 + 17) % 100) / 100f
            val h2 = ((i * 41 + 53) % 100) / 100f
            emberX[i] = h1 * MapGenerator.GRID_W - 0.5f
            emberZ[i] = h2 * MapGenerator.GRID_H - 0.5f
            emberPhase[i] = (i * 0.67f)
            emberSpeed[i] = 0.11f + (i % 5) * 0.04f
            emberSize[i] = 0.036f + (i % 4) * 0.014f
            emberIsHot[i] = i % 3 != 0
        }
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.48f, 0.72f, 0.92f, 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        MeshCatalog3D.clearUnitMeshCache()
        cachedMeshBaseDiam.clear()
        vboCache.clear()
        bakedMapId = Long.MIN_VALUE
        floorBatchVbo = null
        terrainBatchVbo = null
        lastBoundVboId = -1

        program = createProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        aPos = GLES20.glGetAttribLocation(program, "aPos")
        aNormal = GLES20.glGetAttribLocation(program, "aNormal")
        aColor = GLES20.glGetAttribLocation(program, "aColor")
        aTexCoord = GLES20.glGetAttribLocation(program, "aTexCoord")
        uMvp = GLES20.glGetUniformLocation(program, "uMvp")
        uModel = GLES20.glGetUniformLocation(program, "uModel")
        uEyePos = GLES20.glGetUniformLocation(program, "uEyePos")
        uTint = GLES20.glGetUniformLocation(program, "uTint")
        uUnlit = GLES20.glGetUniformLocation(program, "uUnlit")
        uIsUnit = GLES20.glGetUniformLocation(program, "uIsUnit")
        uTime = GLES20.glGetUniformLocation(program, "uTime")
        uGraphicsLevel = GLES20.glGetUniformLocation(program, "uGraphicsLevel")
        uBrightness = GLES20.glGetUniformLocation(program, "uBrightness")
        uTexture = GLES20.glGetUniformLocation(program, "uTexture")
        uHasTexture = GLES20.glGetUniformLocation(program, "uHasTexture")
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewW = width.coerceAtLeast(1)
        viewH = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, viewW, viewH)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        if (program == 0) return

        val state = sceneRef.get()
        val nowNs = System.nanoTime()
        val dtSec = ((nowNs - lastFrameTimeNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameTimeNs = nowNs

        cameraRig.step(0.08f)
        val cam = cameraRig.snapshot()

        val now = System.currentTimeMillis()
        val elapsedSec = ((now - startTimeMs) % 100000L) / 1000f
        val pulse = sin(elapsedSec * 1.8f) * 0.5f + 0.5f

        cam.buildVpMatrixInto(vpMat, projMat, viewMat, eyePos, viewW.toFloat(), viewH.toFloat())

        if (state.map.id != bakedMapId) {
            unitVisPos.clear()
            rebuildStaticMapVbos(state.map)
        }

        GLES20.glUseProgram(program)
        GLES20.glUniform3f(uEyePos, eyePos[0], eyePos[1], eyePos[2])
        GLES20.glUniform1f(uTime, elapsedSec)
        GLES20.glUniform1f(uGraphicsLevel, state.graphicsLevel.coerceIn(1, 4).toFloat())
        GLES20.glUniform1f(uBrightness, state.screenBrightness.coerceIn(0.5f, 1.5f))
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glEnableVertexAttribArray(aNormal)
        GLES20.glEnableVertexAttribArray(aColor)
        lastBoundVboId = -1

        // 1. Batched Weathered Steel Deck & Slab (1 single draw call!)
        floorBatchVbo?.let { vbo ->
            Matrix.setIdentityM(modelMat, 0)
            drawVbo(vbo, 1f, 1f, 1f, 1f, unlit = false)
        }

        // 2. Batched Gothic Ruins, Craters & Grounded Obstacle Shadows (1 single draw call!)
        terrainBatchVbo?.let { vbo ->
            Matrix.setIdentityM(modelMat, 0)
            drawVbo(vbo, 1f, 1f, 1f, 1f, unlit = false)
        }

        // 3. Pulsing Objective Beacon Rings (clean radiant cyan aura)
        val ringVbo = getOrUploadVbo(MeshCatalog3D.ringTile)
        for (i in objectiveCoords.indices) {
            val obj = objectiveCoords[i]
            Matrix.setIdentityM(modelMat, 0)
            Matrix.translateM(modelMat, 0, obj.x.toFloat(), 0.075f + pulse * 0.04f, obj.y.toFloat())
            Matrix.scaleM(modelMat, 0, 0.65f + pulse * 0.14f, 1f, 0.65f + pulse * 0.14f)
            drawVbo(ringVbo, 0.25f, 0.82f, 0.95f, 0.52f, unlit = true)
        }

        // 4. Special Skill Placement Tiles (Teleport / Seed Spore Mine) + Selected/Target Rings
        val tileVbo = getOrUploadVbo(MeshCatalog3D.tileQuad)
        val rangeRingVbo = getOrUploadVbo(MeshCatalog3D.rangeRadiusRing)
        val cubeVbo = getOrUploadVbo(MeshCatalog3D.unitCube)
        val isTeleportMode = state.selectedUnit?.template?.archetype in listOf(UnitArchetype.TERMINATOR, UnitArchetype.CHAOS_TERMINATOR) && state.weaponMode == WeaponMode.SKILL
        val isSeedSporeMineMode = state.selectedUnit?.template?.archetype == UnitArchetype.BIOVORE && state.weaponMode == WeaponMode.SKILL
        if (state.isDeploymentPhase) {
            val rows = state.map.rows
            val units = state.units
            for (gy in 0 until MapGenerator.GRID_H) {
                for (gx in 0 until MapGenerator.GRID_W) {
                    val inWestZone = gx < MapGenerator.DEPLOY_COLS
                    val inEastZone = gx >= MapGenerator.GRID_W - MapGenerator.DEPLOY_COLS
                    if (!inWestZone && !inEastZone) continue
                    if (!MapGenerator.isWalkable(rows[gy][gx])) continue
                    var occupied = false
                    for (uIdx in units.indices) {
                        val u = units[uIdx]
                        if (u.isAlive && u.x == gx && u.y == gy) {
                            occupied = true
                            break
                        }
                    }
                    if (occupied) continue
                    Matrix.setIdentityM(modelMat, 0)
                    Matrix.translateM(modelMat, 0, gx.toFloat(), 0.009f, gy.toFloat())
                    val isActiveSide = (inWestZone && state.deploymentTeamIndex == 0) || (inEastZone && state.deploymentTeamIndex == 1)
                    val alpha = if (isActiveSide) 0.28f + pulse * 0.16f else 0.09f
                    if (inWestZone) {
                        drawVbo(tileVbo, 0.16f, 0.72f, 0.98f, alpha, unlit = true)
                    } else {
                        drawVbo(tileVbo, 0.95f, 0.24f, 0.28f, alpha, unlit = true)
                    }
                }
            }
        }
        if (isTeleportMode || isSeedSporeMineMode) {
            for (pos in state.reachableTiles.keys) {
                Matrix.setIdentityM(modelMat, 0)
                Matrix.translateM(modelMat, 0, pos.x.toFloat(), 0.008f, pos.y.toFloat())
                if (isTeleportMode) {
                    drawVbo(tileVbo, 0.22f, 0.82f, 0.98f, 0.28f + pulse * 0.15f, unlit = true)
                    drawVbo(ringVbo, 0.40f, 0.92f, 1.0f, 0.75f + pulse * 0.20f, unlit = true)
                } else {
                    drawVbo(tileVbo, 0.78f, 0.28f, 0.92f, 0.32f + pulse * 0.18f, unlit = true)
                    drawVbo(ringVbo, 0.92f, 0.45f, 1.0f, 0.82f + pulse * 0.18f, unlit = true)
                }
            }
        }

        val selectedUnit = state.selectedUnit
        if (selectedUnit != null) {
            val selVis = unitVisPos[selectedUnit.uid]
            val sx = selVis?.get(0) ?: selectedUnit.worldX
            val sz = selVis?.get(1) ?: selectedUnit.worldY
            val selSingleScale = baseRingScaleFor(selectedUnit)
            val selRingScale = squadRingScaleFor(selectedUnit, state.units)
            val selTileColR: Float
            val selTileColG: Float
            val selTileColB: Float
            val selTileColA: Float
            val selRingColR: Float
            val selRingColG: Float
            val selRingColB: Float
            when {
                selectedUnit.template.archetype == UnitArchetype.DEATH_COMPANY_ASSAULT_INTERCESSOR -> {
                    selTileColR = 0.76f; selTileColG = 0.22f; selTileColB = 0.26f; selTileColA = 0.22f
                    selRingColR = 0.92f; selRingColG = 0.30f; selRingColB = 0.34f
                }
                selectedUnit.faction == Faction.MARINES -> {
                    selTileColR = 0.72f; selTileColG = 0.78f; selTileColB = 0.86f; selTileColA = 0.20f
                    selRingColR = 0.84f; selRingColG = 0.89f; selRingColB = 0.96f
                }
                selectedUnit.faction == Faction.BLACK_LEGION -> {
                    selTileColR = 0.78f; selTileColG = 0.58f; selTileColB = 0.22f; selTileColA = 0.22f
                    selRingColR = 0.94f; selRingColG = 0.74f; selRingColB = 0.30f
                }
                else -> {
                    selTileColR = 0.65f; selTileColG = 0.36f; selTileColB = 0.78f; selTileColA = 0.20f
                    selRingColR = 0.78f; selRingColG = 0.56f; selRingColB = 0.86f
                }
            }
            Matrix.setIdentityM(modelMat, 0)
            Matrix.translateM(modelMat, 0, sx, 0.012f, sz)
            if (selSingleScale != 1f) {
                Matrix.scaleM(modelMat, 0, selSingleScale, 1f, selSingleScale)
            }
            drawVbo(tileVbo, selTileColR, selTileColG, selTileColB, selTileColA, unlit = true)

            Matrix.setIdentityM(modelMat, 0)
            Matrix.translateM(modelMat, 0, sx, 0.012f, sz)
            if (selRingScale != 1f) {
                Matrix.scaleM(modelMat, 0, selRingScale, 1f, selRingScale)
            }
            drawVbo(ringVbo, selRingColR, selRingColG, selRingColB, 0.92f, unlit = true)

            // Range Rings & Preview Paths
            if (!isTeleportMode && !isSeedSporeMineMode && state.canCommandUnit(selectedUnit)) {
                val selMeleeReachTiles = TacticalRules.unitFormationOuterRadiusTiles(selectedUnit, state.units) +
                    TacticalRules.modelBaseRadiusTiles(selectedUnit) +
                    TacticalRules.MELEE_REACH_TILES
                if (state.chargeModeActive) {
                    val chargeRadiusTiles = (12.0f / TacticalRules.CM_PER_TILE) + selMeleeReachTiles
                    Matrix.setIdentityM(modelMat, 0)
                    Matrix.translateM(modelMat, 0, sx, 0.020f, sz)
                    Matrix.scaleM(modelMat, 0, chargeRadiusTiles, 1f, chargeRadiusTiles)
                    drawVbo(rangeRingVbo, 1.0f, 0.45f, 0.12f, 0.72f + pulse * 0.20f, unlit = true)

                    val cPreview = state.chargePreview
                    if (cPreview != null && cPreview.path.isNotEmpty()) {
                        var prevX = sx
                        var prevZ = sz
                        for (i in cPreview.path.indices) {
                            val wp = cPreview.path[i]
                            val dx = wp.x - prevX
                            val dz = wp.y - prevZ
                            val segDist = sqrt(dx * dx + dz * dz)
                            if (segDist > 0.02f) {
                                val angleDeg = -(atan2(dz, dx) * 180.0 / PI).toFloat()
                                Matrix.setIdentityM(modelMat, 0)
                                Matrix.translateM(modelMat, 0, (prevX + wp.x) * 0.5f, 0.052f, (prevZ + wp.y) * 0.5f)
                                Matrix.rotateM(modelMat, 0, angleDeg, 0f, 1f, 0f)
                                Matrix.scaleM(modelMat, 0, segDist, 0.036f, 0.070f)
                                drawVbo(cubeVbo, 1.0f, 0.58f, 0.14f, 0.94f, unlit = true)
                            }
                            prevX = wp.x
                            prevZ = wp.y
                        }
                        Matrix.setIdentityM(modelMat, 0)
                        Matrix.translateM(modelMat, 0, cPreview.destinationX, 0.024f, cPreview.destinationY)
                        Matrix.scaleM(modelMat, 0, 0.65f + pulse * 0.15f, 1f, 0.65f + pulse * 0.15f)
                        drawVbo(ringVbo, 1.0f, 0.65f, 0.16f, 0.96f, unlit = true)
                    }
                } else {
                    // Blue Movement Range Circle (extends moveCmLeft past outer formation models)
                    val moveRadiusTiles = if (selectedUnit.moveCmLeft < 0.15f) {
                        0.5f
                    } else {
                        TacticalRules.unitFormationOuterRadiusTiles(selectedUnit, state.units) +
                            (selectedUnit.moveCmLeft / TacticalRules.CM_PER_TILE)
                    }
                    Matrix.setIdentityM(modelMat, 0)
                    Matrix.translateM(modelMat, 0, sx, 0.019f, sz)
                    Matrix.scaleM(modelMat, 0, moveRadiusTiles, 1f, moveRadiusTiles)
                    drawVbo(rangeRingVbo, 0.20f, 0.78f, 1.0f, 0.65f + pulse * 0.20f, unlit = true)

                    if (!state.moveModeActive) {
                        val activeMode = state.weaponMode
                        val isEngaged = TacticalRules.isEngagedInMelee(selectedUnit, state.units)
                        val atkRange = when {
                            selectedUnit.hasCharged && activeMode == WeaponMode.MAIN -> 1
                            isEngaged && activeMode == WeaponMode.MAIN && (!selectedUnit.template.mainWeaponPistol || selectedUnit.hasShot) -> 1
                            else -> TacticalRules.weaponRange(selectedUnit, activeMode)
                        }
                        val isMeleeRange = atkRange <= 1
                        val attackReady = TacticalRules.canUseMode(selectedUnit, activeMode, state.units)
                        val rangeRadiusTiles = if (isMeleeRange) {
                            selMeleeReachTiles
                        } else {
                            TacticalRules.unitFormationOuterRadiusTiles(selectedUnit, state.units) +
                                TacticalRules.modelBaseRadiusTiles(selectedUnit) +
                                atkRange.toFloat() + 0.05f
                        }
                        val rangeAlpha = if (attackReady) 0.72f + pulse * 0.18f else 0.28f
                        Matrix.setIdentityM(modelMat, 0)
                        Matrix.translateM(modelMat, 0, sx, 0.020f, sz)
                        Matrix.scaleM(modelMat, 0, rangeRadiusTiles, 1f, rangeRadiusTiles)
                        drawVbo(rangeRingVbo, 0.96f, 0.16f, 0.18f, rangeAlpha, unlit = true)
                    }
                }
            }

            // CM Ruler Preview Path & Landing Ring (visible only to active controlling player)
            val preview = state.movePreview
            if (state.isPlayerTurn && state.canCommandUnit(selectedUnit) && preview != null && preview.path.isNotEmpty()) {
                var prevX = sx
                var prevZ = sz
                for (i in preview.path.indices) {
                    val wp = preview.path[i]
                    val dx = wp.x - prevX
                    val dz = wp.y - prevZ
                    val segDist = sqrt(dx * dx + dz * dz)
                    if (segDist > 0.02f) {
                        val angleDeg = -(atan2(dz, dx) * 180.0 / PI).toFloat()
                        Matrix.setIdentityM(modelMat, 0)
                        Matrix.translateM(modelMat, 0, (prevX + wp.x) * 0.5f, 0.045f, (prevZ + wp.y) * 0.5f)
                        Matrix.rotateM(modelMat, 0, angleDeg, 0f, 1f, 0f)
                        Matrix.scaleM(modelMat, 0, segDist, 0.032f, 0.055f)
                        drawVbo(cubeVbo, 0.30f, 0.94f, 1.0f, 0.88f, unlit = true)
                    }
                    prevX = wp.x
                    prevZ = wp.y
                }
                Matrix.setIdentityM(modelMat, 0)
                Matrix.translateM(modelMat, 0, preview.targetX, 0.022f, preview.targetY)
                Matrix.scaleM(modelMat, 0, 0.62f + pulse * 0.12f, 1f, 0.62f + pulse * 0.12f)
                drawVbo(ringVbo, 0.30f, 0.96f, 1.0f, 0.95f, unlit = true)
                if (selRingScale > 1f) {
                    Matrix.setIdentityM(modelMat, 0)
                    Matrix.translateM(modelMat, 0, preview.targetX, 0.021f, preview.targetY)
                    Matrix.scaleM(modelMat, 0, selRingScale, 1f, selRingScale)
                    drawVbo(ringVbo, 0.30f, 0.96f, 1.0f, 0.45f + pulse * 0.15f, unlit = true)
                }
            }
        }

        val previewTargetUid = state.targetPreview?.targetUid
        if (previewTargetUid != null) {
            val targetUnit = state.units.firstOrNull { it.uid == previewTargetUid }
            if (targetUnit != null) {
                val tgtSingleScale = baseRingScaleFor(targetUnit)
                val tgtRingScale = squadRingScaleFor(targetUnit, state.units)
                Matrix.setIdentityM(modelMat, 0)
                Matrix.translateM(modelMat, 0, targetUnit.worldX, 0.014f, targetUnit.worldY)
                if (tgtSingleScale != 1f) {
                    Matrix.scaleM(modelMat, 0, tgtSingleScale, 1f, tgtSingleScale)
                }
                drawVbo(tileVbo, 0.68f, 0.14f, 0.18f, 0.32f, unlit = true)
                Matrix.setIdentityM(modelMat, 0)
                Matrix.translateM(modelMat, 0, targetUnit.worldX, 0.014f, targetUnit.worldY)
                if (tgtRingScale != 1f) {
                    Matrix.scaleM(modelMat, 0, tgtRingScale, 1f, tgtRingScale)
                }
                drawVbo(ringVbo, 0.85f, 0.18f, 0.22f, 0.92f, unlit = true)
            }
        }

        // 5. 3D Squad Miniatures + Heavy Contact Shadows + Facing Chevrons
        val arrowVbo = getOrUploadVbo(MeshCatalog3D.facingArrow)
        val shadowVbo = getOrUploadVbo(MeshCatalog3D.shadowDisc)

        visibleModelCount = 0
        val moveLerp = (dtSec * 12.0f).coerceIn(0.06f, 0.55f)
        for (uIdx in state.units.indices) {
            val unit = state.units[uIdx]
            if (!unit.isAlive) continue
            var vis = unitVisPos[unit.uid]
            if (vis == null) {
                vis = floatArrayOf(unit.worldX, unit.worldY)
                unitVisPos[unit.uid] = vis
            } else {
                val targetX = unit.worldX
                val targetZ = unit.worldY
                val dx = targetX - vis[0]
                val dz = targetZ - vis[1]
                if (abs(dx) > 2.2f || abs(dz) > 2.2f || (abs(dx) < 0.002f && abs(dz) < 0.002f)) {
                    vis[0] = targetX
                    vis[1] = targetZ
                } else {
                    vis[0] += dx * moveLerp
                    vis[1] += dz * moveLerp
                }
            }
            val ux = vis[0]
            val uz = vis[1]

            val count = unit.aliveModels.coerceIn(1, 20)
            val archetype = unit.template.archetype
            val hasAttachedLeader = unit.attachedLeaderUid != null
            val attachedLeader = if (hasAttachedLeader) {
                state.units.firstOrNull { it.uid == unit.attachedLeaderUid && it.isAlive }
            } else {
                null
            }
            val effectiveBaseDiam = if (count > 1 || attachedLeader != null) {
                effectiveBaseDiamFor(unit, loadMeshIfNeeded = true)
            } else {
                SquadFormation.tabletopBaseDiameterTiles(unit.template.baseDiameterMm)
            }
            val leaderBaseDiam = if (attachedLeader != null) {
                effectiveBaseDiamFor(attachedLeader, loadMeshIfNeeded = true)
            } else {
                effectiveBaseDiam
            }
            val formationOuterRadius = SquadFormation.formationOuterRadius(
                count = count,
                effectiveBaseDiamTiles = effectiveBaseDiam,
                hasAttachedLeader = attachedLeader != null,
                leaderBaseDiamTiles = leaderBaseDiam
            )
            val isDread = archetype == UnitArchetype.DREADNOUGHT ||
                archetype == UnitArchetype.BRUTALIS_DREADNOUGHT
            val isLargeMonsterOrWalker = isDread ||
                archetype == UnitArchetype.CARNIFEX ||
                archetype == UnitArchetype.HIVE_TYRANT ||
                archetype == UnitArchetype.BIOVORE ||
                archetype == UnitArchetype.PSYCHOPHAGE ||
                archetype == UnitArchetype.INVADER_ATV ||
                archetype == UnitArchetype.BLOOD_SLAUGHTERER
            val squadRadius = maxOf(
                if (isLargeMonsterOrWalker) 2.25f else 1.35f,
                formationOuterRadius + effectiveBaseDiam + 0.50f
            )
            val squadInFrustum = isSphereInFrustum(ux, 0.5f, uz, squadRadius)
            if (!squadInFrustum) {
                // Squad is completely off-screen; skip UI rings, arrows, and model transforms
                continue
            }

            val isSelected = unit.uid == state.selectedUnitUid
            val isAttackable = unit.uid in state.attackableUids
            val isChargeable = unit.uid in state.chargeableUids

            val rr: Float
            val rg: Float
            val rb: Float
            when {
                isSelected && (!state.isCoopMode && unit.faction == state.playerFaction || state.isCoopMode && unit.effectiveTeam == 0) -> {
                    when {
                        unit.template.archetype == UnitArchetype.DEATH_COMPANY_ASSAULT_INTERCESSOR -> { rr = 0.94f; rg = 0.34f; rb = 0.38f }
                        unit.faction == Faction.BLACK_LEGION -> { rr = 0.92f; rg = 0.72f; rb = 0.28f }
                        else -> { rr = 0.76f; rg = 0.82f; rb = 0.90f }
                    }
                }
                isSelected -> { rr = 0.76f; rg = 0.56f; rb = 0.86f }
                isChargeable -> { rr = 1.00f; rg = 0.52f; rb = 0.14f }
                isAttackable -> { rr = 0.72f; rg = 0.16f; rb = 0.20f }
                unit.isCloaked -> { rr = 0.35f; rg = 0.92f; rb = 0.98f }
                state.isCoopMode && unit.effectiveTeam == 0 -> { rr = 0.18f; rg = 0.62f; rb = 0.88f }
                state.isCoopMode && unit.effectiveTeam == 1 -> { rr = 0.82f; rg = 0.24f; rb = 0.32f }
                unit.template.archetype == UnitArchetype.DEATH_COMPANY_ASSAULT_INTERCESSOR -> { rr = 0.78f; rg = 0.18f; rb = 0.24f }
                unit.faction == Faction.MARINES -> { rr = 0.22f; rg = 0.38f; rb = 0.60f }
                unit.faction == Faction.BLACK_LEGION -> { rr = 0.78f; rg = 0.58f; rb = 0.20f }
                else -> { rr = 0.44f; rg = 0.21f; rb = 0.52f }
            }

            val singleBaseRingScale = baseRingScaleFor(unit)
            val baseRingScale = if (count <= 1 && attachedLeader == null) {
                singleBaseRingScale
            } else {
                maxOf(singleBaseRingScale, (formationOuterRadius + effectiveBaseDiam * 0.54f) / 0.44f)
            }

            Matrix.setIdentityM(modelMat, 0)
            Matrix.translateM(modelMat, 0, ux, 0.01f, uz)
            if (baseRingScale != 1f) {
                Matrix.scaleM(modelMat, 0, baseRingScale, 1f, baseRingScale)
            }
            drawVbo(ringVbo, rr, rg, rb, if (isSelected || isAttackable || isChargeable || unit.isCloaked) 0.78f + pulse * 0.20f else 0.58f, unlit = true)

            if (unit.isMarked) {
                val markScale = (1.18f + pulse * 0.06f) * baseRingScale
                Matrix.setIdentityM(modelMat, 0)
                Matrix.translateM(modelMat, 0, ux, 0.024f, uz)
                Matrix.scaleM(modelMat, 0, markScale, 1f, markScale)
                drawVbo(ringVbo, 1.00f, 0.42f, 0.12f, 0.72f + pulse * 0.24f, unlit = true)
            }

            Matrix.setIdentityM(modelMat, 0)
            Matrix.translateM(modelMat, 0, ux, 0.01f, uz)
            val yawDeg = unit.facingDeg
            Matrix.rotateM(modelMat, 0, yawDeg, 0f, 1f, 0f)
            if (baseRingScale != 1f) {
                Matrix.scaleM(modelMat, 0, baseRingScale, 1f, baseRingScale)
            }
            val isDeathCompany = unit.template.archetype == UnitArchetype.DEATH_COMPANY_ASSAULT_INTERCESSOR
            val arrowR = when {
                isSelected && isDeathCompany -> 0.96f
                isSelected && unit.faction == Faction.MARINES -> 0.86f
                isSelected && unit.faction == Faction.BLACK_LEGION -> 0.94f
                isSelected -> 0.80f
                else -> rr
            }
            val arrowG = when {
                isSelected && isDeathCompany -> 0.38f
                isSelected && unit.faction == Faction.MARINES -> 0.90f
                isSelected && unit.faction == Faction.BLACK_LEGION -> 0.76f
                isSelected -> 0.68f
                else -> rg
            }
            val arrowB = when {
                isSelected && isDeathCompany -> 0.42f
                isSelected && unit.faction == Faction.MARINES -> 0.96f
                isSelected && unit.faction == Faction.BLACK_LEGION -> 0.34f
                isSelected -> 0.86f
                else -> rb
            }
            drawVbo(arrowVbo, arrowR, arrowG, arrowB, 0.92f, unlit = true)

            val shadowScale = when {
                isDread -> 2.15f
                archetype == UnitArchetype.PSYCHOPHAGE -> 2.55f
                archetype == UnitArchetype.BLOOD_SLAUGHTERER -> 2.05f
                archetype == UnitArchetype.BIOVORE -> 1.95f
                archetype == UnitArchetype.INVADER_ATV -> 1.90f
                archetype == UnitArchetype.CARNIFEX -> 1.85f
                archetype == UnitArchetype.HIVE_TYRANT -> 1.60f
                archetype == UnitArchetype.CHAOS_BIKER -> 1.45f
                archetype == UnitArchetype.CHAOS_SPAWN ||
                    archetype == UnitArchetype.DEVASTATOR_CENTURION -> 1.22f
                count == 1 -> 1.04f
                archetype == UnitArchetype.TERMINATOR ||
                    archetype == UnitArchetype.CHAOS_TERMINATOR ||
                    archetype == UnitArchetype.BLADEGUARD ||
                    archetype == UnitArchetype.INNER_CIRCLE_COMPANION ||
                    archetype == UnitArchetype.VON_RYANS_LEAPER ||
                    archetype == UnitArchetype.POSSESSED ||
                    archetype == UnitArchetype.POSSESSED_CHAMPION -> 1.00f
                archetype == UnitArchetype.TERMAGANT ||
                    archetype == UnitArchetype.HORMAGAUNT ||
                    archetype == UnitArchetype.TRAITOR_GUARDSMAN ||
                    archetype == UnitArchetype.SPORE_MINE -> 0.72f
                else -> 0.82f
            }
            val useClaws = archetype == UnitArchetype.TERMINATOR && (
                unit.template.terminatorWeapon == com.example.model.TerminatorWeaponChoice.LIGHTNING_CLAWS ||
                    (unit.template.terminatorWeapon == null &&
                        unit.template.mainWeaponName.contains("claw", ignoreCase = true) &&
                        !unit.template.mainWeaponName.contains("hammer", ignoreCase = true))
                )
            val useLegionaryChainsword = archetype == UnitArchetype.LEGIONARY && (
                unit.template.legionaryWeapon == com.example.model.LegionaryWeaponChoice.CHAINSWORD ||
                    (unit.template.legionaryWeapon == null &&
                        !unit.template.isRangedMain &&
                        unit.template.mainWeaponName.contains("chainsword", ignoreCase = true))
                )

            for (mIdx in 0 until count) {
                val isTraitorGuards = archetype == UnitArchetype.TRAITOR_GUARDSMAN
                val subVariant = when {
                    useClaws -> "CLAWS"
                    useLegionaryChainsword -> "CHAINSWORD"
                    isTraitorGuards && mIdx == 0 -> "SERGEANT"
                    isTraitorGuards -> "TROOPER"
                    archetype == UnitArchetype.CHAOS_LORD -> unit.template.activeWeaponOptionKey()
                    else -> ""
                }
                SquadFormation.writeModelOffset(
                    count = count,
                    idx = mIdx,
                    effectiveBaseDiamTiles = effectiveBaseDiam,
                    hasAttachedLeader = attachedLeader != null,
                    leaderBaseDiamTiles = leaderBaseDiam,
                    unitUid = unit.uid,
                    outOffset = squadOffsetScratch
                )
                val ox = squadOffsetScratch[0]
                val oz = squadOffsetScratch[1]
                val wx = ux + ox
                val wz = uz + oz

                // Fine-grained model frustum culling
                if (!isSphereInFrustum(wx, 0.5f, wz, if (isLargeMonsterOrWalker) 1.55f else 0.95f)) {
                    continue
                }

                if (visibleModelCount < maxVisibleModels) {
                    val camDx = wx - eyePos[0]
                    val camDy = 0.5f - eyePos[1]
                    val camDz = wz - eyePos[2]
                    val camDist = sqrt(camDx * camDx + camDy * camDy + camDz * camDz)
                    val isHeroOrChampion = count == 1 || mIdx == 0 || unit.isCharacterLeader
                    val useHighPoly = count == 1 || when (state.graphicsLevel) {
                        1 -> isSelected || (isHeroOrChampion && camDist < 6.0f)
                        2 -> isSelected || (isHeroOrChampion && camDist < 10.0f)
                        3 -> isSelected || (isHeroOrChampion && camDist < 16.0f) || count <= 5
                        else -> true
                    }

                    val item = visibleModels[visibleModelCount]
                    item.wx = wx
                    item.wy = if (isSelected) sin(elapsedSec * 2.25f + mIdx) * 0.02f else 0f
                    item.wz = wz
                    item.yawDeg = yawDeg
                    item.scale = modelScaleFor(archetype, subVariant, useHighPoly)
                    item.shadowScale = shadowScale
                    item.shadowOffsetX = if (isLargeMonsterOrWalker) 0.12f else 0.06f
                    item.shadowOffsetZ = if (isLargeMonsterOrWalker) 0.10f else 0.05f
                    item.isCloaked = unit.isCloaked

                    var mesh = if (useHighPoly) {
                        MeshCatalog3D.getUnitMesh(unit.template.archetype, subVariant)
                    } else {
                        MeshCatalog3D.getUnitLodMesh(unit.template.archetype, subVariant)
                    }
                    if (vboCache[mesh] == null && !mesh.hasCpuData()) {
                        MeshCatalog3D.evictUnitMesh(unit.template.archetype, subVariant)
                        mesh = if (useHighPoly) {
                            MeshCatalog3D.getUnitMesh(unit.template.archetype, subVariant)
                        } else {
                            MeshCatalog3D.getUnitLodMesh(unit.template.archetype, subVariant)
                        }
                    }
                    item.vbo = try {
                        getOrUploadVbo(mesh, releaseCpuAfterUpload = useHighPoly)
                    } catch (_: OutOfMemoryError) {
                        System.gc()
                        try {
                            getOrUploadVbo(mesh, releaseCpuAfterUpload = useHighPoly)
                        } catch (_: OutOfMemoryError) {
                            mesh.releaseCpuMemory()
                            if (useHighPoly) {
                                MeshCatalog3D.evictUnitMesh(unit.template.archetype, subVariant)
                            }
                            System.gc()
                            val lodMesh = MeshCatalog3D.getUnitLodMesh(unit.template.archetype, subVariant)
                            getOrUploadVbo(lodMesh, releaseCpuAfterUpload = false)
                        }
                    }
                    visibleModelCount++
                }
            }
        }

        // Pass 1: Batched contact shadows (shadowVbo bound once for all visible models)
        for (i in 0 until visibleModelCount) {
            val item = visibleModels[i]
            Matrix.setIdentityM(modelMat, 0)
            Matrix.translateM(modelMat, 0, item.wx - item.shadowOffsetX, 0f, item.wz - item.shadowOffsetZ)
            Matrix.scaleM(modelMat, 0, item.shadowScale, 1f, item.shadowScale)
            drawVbo(shadowVbo, 1f, 1f, 1f, 1f, unlit = true)
        }

        // In-place sort visible models by VBO ID to group identical meshes and eliminate buffer switching
        for (i in 1 until visibleModelCount) {
            val key = visibleModels[i]
            val keyId = key.vbo?.id ?: 0
            var j = i - 1
            while (j >= 0 && (visibleModels[j].vbo?.id ?: 0) > keyId) {
                visibleModels[j + 1] = visibleModels[j]
                j--
            }
            visibleModels[j + 1] = key
        }

        // Pass 2: Batched unit models (grouped contiguously by mesh VBO)
        for (i in 0 until visibleModelCount) {
            val item = visibleModels[i]
            val unitVbo = item.vbo ?: continue
            Matrix.setIdentityM(modelMat, 0)
            Matrix.translateM(modelMat, 0, item.wx, item.wy, item.wz)
            Matrix.rotateM(modelMat, 0, item.yawDeg, 0f, 1f, 0f)
            if (item.scale != 1f) {
                Matrix.scaleM(modelMat, 0, item.scale, item.scale, item.scale)
            }
            if (item.isCloaked) {
                drawVbo(unitVbo, 0.55f, 0.85f, 0.96f, 0.35f, unlit = false, isUnit = true)
            } else {
                drawVbo(unitVbo, 1f, 1f, 1f, 1f, unlit = false, isUnit = true)
            }
        }

        // 6. 3D Projectile Bolts, Plasma Beams & Melee Slashes (50% slower for clear visual tracking)
        if (state.projectiles.isNotEmpty()) {
            for (pIdx in state.projectiles.indices) {
                val proj = state.projectiles[pIdx]
                val elapsed = (now - proj.startTimeMs).coerceAtLeast(0L)
                if (elapsed < 1300L) {
                    val p = (elapsed / 840f).coerceIn(0f, 1f)
                    val fade = (elapsed / 1200f).coerceIn(0f, 1f)
                    val pr = ((proj.colorArgb shr 16) and 0xFF) / 255f
                    val pg = ((proj.colorArgb shr 8) and 0xFF) / 255f
                    val pb = (proj.colorArgb and 0xFF) / 255f

                    if (proj.isTeleportBeacon) {
                        Matrix.setIdentityM(modelMat, 0)
                        Matrix.translateM(modelMat, 0, proj.toX, 0f, proj.toY)
                        val beaconMesh = getOrUploadVbo(MeshCatalog3D.teleportBeacon)
                        drawVbo(beaconMesh, 1f, 1f, 1f, (1f - fade * 0.3f).coerceIn(0f, 1f), unlit = false)
                    } else if (proj.isWarpLightning) {
                        Matrix.setIdentityM(modelMat, 0)
                        Matrix.translateM(modelMat, 0, proj.toX, 2.75f, proj.toY)
                        Matrix.scaleM(modelMat, 0, 0.22f + (1f - fade) * 0.1f, 5.5f, 0.22f + (1f - fade) * 0.1f)
                        drawVbo(cubeVbo, 0.95f, 0.98f, 1.0f, (1f - fade) * 0.95f, unlit = true)
                        Matrix.setIdentityM(modelMat, 0)
                        Matrix.translateM(modelMat, 0, proj.toX, 0.02f, proj.toY)
                        val ringScale = 0.4f + fade * 1.6f
                        Matrix.scaleM(modelMat, 0, ringScale, 1f, ringScale)
                        drawVbo(ringVbo, 0.30f, 0.88f, 1.0f, (1f - fade) * 0.90f, unlit = true)
                    } else if (proj.isMelee) {
                        Matrix.setIdentityM(modelMat, 0)
                        Matrix.translateM(modelMat, 0, proj.toX, 0.28f, proj.toY)
                        Matrix.scaleM(modelMat, 0, 0.8f + fade * 1.1f, 1f, 0.8f + fade * 1.1f)
                        drawVbo(ringVbo, pr, pg, pb, (1f - fade) * 0.92f, unlit = true)
                    } else {
                        val dx = proj.toX - proj.fromX
                        val dz = proj.toY - proj.fromY
                        val dist = sqrt(dx * dx + dz * dz).coerceAtLeast(0.01f)
                        val angleDeg = -(atan2(dz, dx) * 180.0 / PI).toFloat()
                        if (proj.isBeam || proj.isPlasmaAmmo) {
                            Matrix.setIdentityM(modelMat, 0)
                            Matrix.translateM(modelMat, 0, proj.fromX + dx * p, 0.45f, proj.fromY + dz * p)
                            Matrix.rotateM(modelMat, 0, angleDeg, 0f, 1f, 0f)
                            Matrix.scaleM(modelMat, 0, 0.85f, 0.85f, 0.85f)
                            val plasmaMesh = getOrUploadVbo(MeshCatalog3D.plasmaAmmo)
                            drawVbo(plasmaMesh, pr, pg, pb, 1f, unlit = false)
                        } else if (elapsed < 880L) {
                            Matrix.setIdentityM(modelMat, 0)
                            Matrix.translateM(modelMat, 0, proj.fromX + dx * p, 0.45f, proj.fromY + dz * p)
                            Matrix.rotateM(modelMat, 0, angleDeg, 0f, 1f, 0f)
                            if (proj.isMissileAmmo) {
                                val mLen = 0.46f
                                val flicker = 1.0f + 0.16f * sin(now * 0.045f + pIdx * 17f).toFloat()

                                // 1. Draw Missile Body (missile_ammo.glb)
                                Matrix.rotateM(modelMat, 0, -90f, 0f, 0f, 1f)
                                Matrix.translateM(modelMat, 0, 0f, -mLen * 0.5f, 0f)
                                val missileMesh = getOrUploadVbo(MeshCatalog3D.missileAmmo)
                                drawVbo(missileMesh, 1f, 1f, 1f, 1f, unlit = false)

                                // 2. Draw Rear Thruster Rocket Fire Effect at the tail
                                Matrix.setIdentityM(modelMat, 0)
                                Matrix.translateM(modelMat, 0, proj.fromX + dx * p, 0.45f, proj.fromY + dz * p)
                                Matrix.rotateM(modelMat, 0, angleDeg, 0f, 1f, 0f)
                                Matrix.translateM(modelMat, 0, -mLen * 0.5f, 0f, 0f)
                                Matrix.scaleM(modelMat, 0, flicker, flicker, flicker)
                                val flameMesh = getOrUploadVbo(MeshCatalog3D.missileFlame)
                                drawVbo(flameMesh, 1.0f, 0.75f, 0.25f, 1.0f, unlit = true)
                            } else if (proj.isBolterAmmo) {
                                Matrix.scaleM(modelMat, 0, 0.75f, 0.75f, 0.75f)
                                val bolterMesh = getOrUploadVbo(MeshCatalog3D.ammoBolter)
                                drawVbo(bolterMesh, pr, pg, pb, 1f, unlit = false)
                            } else {
                                Matrix.scaleM(modelMat, 0, 0.40f, 0.07f, 0.07f)
                                drawVbo(cubeVbo, pr, pg, pb, 1f, unlit = true)
                            }
                        }
                    }
                }
            }
        }

        // 7. Clean Warzone Atmosphere (no ash or embers for a clean, clear view)
        val activeEmbers = 0
        for (i in 0 until activeEmbers) {
            val cycle = (elapsedSec * emberSpeed[i] + emberPhase[i]) % 3.2f
            val hFrac = cycle / 3.2f
            val py = 0.06f + hFrac * 2.5f
            val px = emberX[i] + sin(elapsedSec * 0.45f + emberPhase[i]) * 0.28f
            val pz = emberZ[i] + cos(elapsedSec * 0.35f + emberPhase[i]) * 0.24f
            val fade = sin(hFrac * PI).toFloat().coerceIn(0f, 1f)
            val s = emberSize[i]

            Matrix.setIdentityM(modelMat, 0)
            Matrix.translateM(modelMat, 0, px, py, pz)
            Matrix.rotateM(modelMat, 0, elapsedSec * 22.5f + i * 25f, 0f, 1f, 0f)
            Matrix.scaleM(modelMat, 0, s, s, s)

            if (emberIsHot[i]) {
                drawVbo(cubeVbo, 0.96f, 0.36f + (i % 3) * 0.12f, 0.08f, fade * 0.78f, unlit = true)
            } else {
                drawVbo(cubeVbo, 0.45f, 0.46f, 0.50f, fade * 0.36f, unlit = true)
            }
        }

        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
    }

    private fun baseRingScaleFor(unit: com.example.model.BattleUnit): Float {
        val mm = unit.template.baseDiameterMm
        val baseMult = when {
            mm <= 25 -> 0.78f
            mm <= 28 -> 0.86f
            mm <= 32 -> 0.96f
            mm <= 40 -> 1.16f
            mm <= 50 -> 1.38f
            mm <= 60 -> 1.58f
            mm <= 75 -> 1.92f
            mm <= 80 -> 2.08f
            mm <= 90 -> 2.28f
            mm <= 105 -> 2.52f
            else -> 2.88f
        }
        return if (unit.attachedLeaderUid != null) maxOf(baseMult, 1.48f) else baseMult
    }

    private fun modelScaleFor(
        archetype: UnitArchetype,
        subVariant: String,
        useHighPoly: Boolean
    ): Float = when (archetype) {
        // Walkers, Monsters & Mounted (60–120mm tabletop bases @ ~0.0222 tiles/mm)
        UnitArchetype.PSYCHOPHAGE -> 1.75f
        UnitArchetype.BRUTALIS_DREADNOUGHT -> 2.08f
        UnitArchetype.DREADNOUGHT -> 1.95f
        UnitArchetype.BLOOD_SLAUGHTERER -> 1.88f
        UnitArchetype.CARNIFEX -> 1.85f
        UnitArchetype.BIOVORE -> if (useHighPoly) 1.45f else 1.60f
        UnitArchetype.INVADER_ATV -> 1.14f
        UnitArchetype.HIVE_TYRANT -> 1.48f
        UnitArchetype.CHAOS_BIKER -> if (useHighPoly) 1.14f else 1.50f

        // Heavy Infantry / 40–50mm Elites & Characters
        UnitArchetype.VON_RYANS_LEAPER -> if (useHighPoly) 1.28f else 1.64f
        UnitArchetype.CHAOS_SPAWN -> if (useHighPoly) 1.38f else 1.45f
        UnitArchetype.DEVASTATOR_CENTURION -> if (useHighPoly) 1.20f else 1.56f
        UnitArchetype.TERMINATOR -> if (useHighPoly) 1.13f else 1.28f
        UnitArchetype.CHAOS_TERMINATOR -> if (useHighPoly) 1.16f else 1.25f
        UnitArchetype.BLADEGUARD -> if (useHighPoly) 1.04f else 1.38f
        UnitArchetype.INNER_CIRCLE_COMPANION -> if (useHighPoly) 1.32f else 1.38f
        UnitArchetype.POSSESSED -> if (useHighPoly) 1.24f else 1.45f
        UnitArchetype.POSSESSED_CHAMPION -> if (useHighPoly) 1.20f else 1.45f
        UnitArchetype.CAPTAIN -> 1.26f
        UnitArchetype.CAPTAIN_TITUS -> 1.14f
        UnitArchetype.TITUS_BLACKSHIELD -> 1.11f
        UnitArchetype.MALUM_CAEDO -> 1.06f
        UnitArchetype.CHAOS_LORD -> 1.18f

        // Standard Power Armour / 32mm Peers
        UnitArchetype.INTERCESSOR -> if (useHighPoly) 1.12f else 1.33f
        UnitArchetype.ASSAULT_MARINE -> if (useHighPoly) 1.20f else 1.33f
        UnitArchetype.ASSAULT_INTERCESSOR -> if (useHighPoly) 1.20f else 1.33f
        UnitArchetype.DEATH_COMPANY_ASSAULT_INTERCESSOR -> if (useHighPoly) 1.20f else 1.33f
        UnitArchetype.DEATHWATCH_BLACKSHIELD -> if (useHighPoly) 1.12f else 1.33f
        UnitArchetype.HELLBLASTER -> 1.33f
        UnitArchetype.INCURSOR -> if (useHighPoly) 1.16f else 1.33f
        UnitArchetype.LEGIONARY -> when {
            !useHighPoly -> 1.35f
            subVariant == "CHAINSWORD" -> 1.20f
            else -> 1.18f
        }
        UnitArchetype.PLAGUEBEARER -> if (useHighPoly) 1.08f else 1.24f
        UnitArchetype.GENESTEALER -> if (useHighPoly) 1.10f else 2.08f

        // Light Infantry & Swarm Bioforms (25–28mm Peers)
        UnitArchetype.TRAITOR_GUARDSMAN -> 1.40f
        UnitArchetype.HORMAGAUNT -> if (useHighPoly) 1.12f else 2.10f
        UnitArchetype.TERMAGANT -> if (useHighPoly) 1.05f else 2.05f
        UnitArchetype.SPORE_MINE -> if (useHighPoly) 1.25f else 1.38f
    }

    private fun baseSubVariantFor(unit: com.example.model.BattleUnit): String {
        val archetype = unit.template.archetype
        val useClaws = archetype == UnitArchetype.TERMINATOR && (
            unit.template.terminatorWeapon == com.example.model.TerminatorWeaponChoice.LIGHTNING_CLAWS ||
                (unit.template.terminatorWeapon == null &&
                    unit.template.mainWeaponName.contains("claw", ignoreCase = true) &&
                    !unit.template.mainWeaponName.contains("hammer", ignoreCase = true))
            )
        val useLegionaryChainsword = archetype == UnitArchetype.LEGIONARY && (
            unit.template.legionaryWeapon == com.example.model.LegionaryWeaponChoice.CHAINSWORD ||
                (unit.template.legionaryWeapon == null &&
                    !unit.template.isRangedMain &&
                    unit.template.mainWeaponName.contains("chainsword", ignoreCase = true))
            )
        return when {
            useClaws -> "CLAWS"
            useLegionaryChainsword -> "CHAINSWORD"
            archetype == UnitArchetype.CHAOS_LORD -> unit.template.activeWeaponOptionKey()
            else -> ""
        }
    }

    private fun effectiveBaseDiamFor(
        unit: com.example.model.BattleUnit,
        loadMeshIfNeeded: Boolean = true
    ): Float {
        val archetype = unit.template.archetype
        val subVariant = baseSubVariantFor(unit)
        val key = archetype to subVariant
        val visualDiam = cachedMeshBaseDiam[key] ?: if (loadMeshIfNeeded) {
            val mesh = MeshCatalog3D.getUnitMesh(archetype, subVariant)
            val scale = modelScaleFor(archetype, subVariant, useHighPoly = true)
            (mesh.baseFootprintDiameter * scale).also { cachedMeshBaseDiam[key] = it }
        } else {
            0f
        }
        return SquadFormation.effectiveBaseDiameterTiles(
            baseDiameterMm = unit.template.baseDiameterMm,
            visualBaseDiameterTiles = visualDiam
        )
    }

    private fun squadRingScaleFor(
        unit: com.example.model.BattleUnit,
        allUnits: List<com.example.model.BattleUnit>,
        loadMeshIfNeeded: Boolean = true
    ): Float {
        val singleScale = baseRingScaleFor(unit)
        val count = unit.aliveModels.coerceIn(1, 20)
        val hasAttachedLeader = unit.attachedLeaderUid != null
        if (count <= 1 && !hasAttachedLeader) return singleScale
        val effectiveDiam = effectiveBaseDiamFor(unit, loadMeshIfNeeded)
        val leader = if (hasAttachedLeader) {
            allUnits.firstOrNull { it.uid == unit.attachedLeaderUid && it.isAlive }
        } else {
            null
        }
        val leaderDiam = if (leader != null) effectiveBaseDiamFor(leader, loadMeshIfNeeded) else effectiveDiam
        val outerRadius = SquadFormation.formationOuterRadius(
            count = count,
            effectiveBaseDiamTiles = effectiveDiam,
            hasAttachedLeader = leader != null,
            leaderBaseDiamTiles = leaderDiam
        )
        val outerEdge = outerRadius + effectiveDiam * 0.54f
        return maxOf(singleScale, outerEdge / 0.44f)
    }

    private fun rebuildStaticMapVbos(map: com.example.model.SectorMap) {
        floorBatchVbo?.let { deleteVbo(it) }
        terrainBatchVbo?.let { deleteVbo(it) }

        val (floorMesh, terrainMesh) = MeshCatalog3D.buildStaticMapBatches(map)
        floorBatchVbo = uploadVbo(floorMesh, releaseCpuAfterUpload = true)
        terrainBatchVbo = uploadVbo(terrainMesh, releaseCpuAfterUpload = true)

        objectiveCoords.clear()
        val rows = map.rows
        for (gy in 0 until MapGenerator.GRID_H) {
            for (gx in 0 until MapGenerator.GRID_W) {
                if (rows[gy][gx] == TerrainType.OBJECTIVE) {
                    objectiveCoords.add(GridPos(gx, gy))
                }
            }
        }
        bakedMapId = map.id
    }

    private fun getOrUploadVbo(mesh: MeshGeometry, releaseCpuAfterUpload: Boolean = false): GpuVbo {
        vboCache[mesh]?.let { return it }
        return uploadVbo(mesh, releaseCpuAfterUpload).also { vboCache[mesh] = it }
    }

    private fun uploadFloatArrayToVbo(floats: FloatArray): Int {
        GLES20.glGenBuffers(1, genBuf, 0)
        val vboId = genBuf[0]
        if (vboId == 0) return 0
        while (GLES20.glGetError() != GLES20.GL_NO_ERROR) {
            // Drain unrelated prior GL errors before checking allocation status
        }
        val totalBytes = floats.size * 4
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId)
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, totalBytes, null, GLES20.GL_STATIC_DRAW)
        if (GLES20.glGetError() == GLES20.GL_OUT_OF_MEMORY) {
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
            genBuf[0] = vboId
            GLES20.glDeleteBuffers(1, genBuf, 0)
            throw OutOfMemoryError("GL_OUT_OF_MEMORY allocating VBO ($totalBytes bytes)")
        }
        var offsetFloats = 0
        while (offsetFloats < floats.size) {
            val count = minOf(uploadChunkFloats, floats.size - offsetFloats)
            uploadStagingFloats.clear()
            uploadStagingFloats.put(floats, offsetFloats, count)
            uploadStagingBytes.position(0)
            uploadStagingBytes.limit(count * 4)
            GLES20.glBufferSubData(
                GLES20.GL_ARRAY_BUFFER,
                offsetFloats * 4,
                count * 4,
                uploadStagingBytes
            )
            offsetFloats += count
        }
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        return vboId
    }

    private fun decodeSampledBitmap(texBytes: ByteArray, maxDim: Int = 1024): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        BitmapFactory.decodeByteArray(texBytes, 0, texBytes.size, boundsOpts)
        var sampleSize = 1
        val rawMax = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
        while (rawMax > 0 && rawMax / sampleSize > maxDim) {
            sampleSize *= 2
        }
        while (sampleSize <= 16) {
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
            }
            try {
                return BitmapFactory.decodeByteArray(texBytes, 0, texBytes.size, decodeOpts)
            } catch (_: OutOfMemoryError) {
                System.gc()
                sampleSize *= 2
            }
        }
        return null
    }

    private fun uploadVbo(mesh: MeshGeometry, releaseCpuAfterUpload: Boolean = false): GpuVbo {
        var vboId = 0
        var uvVboId = 0
        var texId = 0
        try {
            vboId = uploadFloatArrayToVbo(mesh.data)
            val uvs = mesh.texCoords
            val texBytes = mesh.textureBytes
            if (uvs != null && texBytes != null) {
                val bmp = decodeSampledBitmap(texBytes, maxDim = 1024)
                if (bmp != null) {
                    try {
                        uvVboId = uploadFloatArrayToVbo(uvs)
                        GLES20.glGenTextures(1, genBuf, 0)
                        texId = genBuf[0]
                        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
                        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
                        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
                        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
                        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
                        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
                        GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
                        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
                    } finally {
                        bmp.recycle()
                    }
                }
            }
            val gpuVbo = GpuVbo(vboId, mesh.vertexCount, uvVboId, texId)
            if (releaseCpuAfterUpload) {
                mesh.releaseCpuMemory()
            }
            return gpuVbo
        } catch (t: Throwable) {
            if (vboId != 0) {
                genBuf[0] = vboId
                GLES20.glDeleteBuffers(1, genBuf, 0)
            }
            if (uvVboId != 0) {
                genBuf[0] = uvVboId
                GLES20.glDeleteBuffers(1, genBuf, 0)
            }
            if (texId != 0) {
                genBuf[0] = texId
                GLES20.glDeleteTextures(1, genBuf, 0)
            }
            throw t
        }
    }

    private fun deleteVbo(vbo: GpuVbo) {
        genBuf[0] = vbo.id
        GLES20.glDeleteBuffers(1, genBuf, 0)
        if (vbo.uvVboId != 0) {
            genBuf[0] = vbo.uvVboId
            GLES20.glDeleteBuffers(1, genBuf, 0)
        }
        if (vbo.texId != 0) {
            genBuf[0] = vbo.texId
            GLES20.glDeleteTextures(1, genBuf, 0)
        }
    }

    private fun drawVbo(
        vbo: GpuVbo,
        tintR: Float,
        tintG: Float,
        tintB: Float,
        tintA: Float,
        unlit: Boolean,
        isUnit: Boolean = false
    ) {
        Matrix.multiplyMM(mvpMat, 0, vpMat, 0, modelMat, 0)
        GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpMat, 0)
        GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
        GLES20.glUniform4f(uTint, tintR, tintG, tintB, tintA)
        GLES20.glUniform1f(uUnlit, if (unlit) 1f else 0f)
        GLES20.glUniform1f(uIsUnit, if (isUnit) 1f else 0f)

        val hasTex = vbo.uvVboId != 0 && vbo.texId != 0
        GLES20.glUniform1f(uHasTexture, if (hasTex) 1f else 0f)

        if (lastBoundVboId != vbo.id) {
            lastBoundVboId = vbo.id
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo.id)
            val stride = 10 * 4
            GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, stride, 0)
            GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, stride, 3 * 4)
            GLES20.glVertexAttribPointer(aColor, 4, GLES20.GL_FLOAT, false, stride, 6 * 4)
            if (hasTex && aTexCoord >= 0) {
                GLES20.glEnableVertexAttribArray(aTexCoord)
                GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo.uvVboId)
                GLES20.glVertexAttribPointer(aTexCoord, 2, GLES20.GL_FLOAT, false, 2 * 4, 0)
                GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, vbo.texId)
                GLES20.glUniform1i(uTexture, 0)
            } else if (aTexCoord >= 0) {
                GLES20.glDisableVertexAttribArray(aTexCoord)
                GLES20.glVertexAttrib2f(aTexCoord, 0f, 0f)
            }
        }
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vbo.vertexCount)
    }

    private fun createProgram(vsCode: String, fsCode: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vsCode)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fsCode)
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vs)
        GLES20.glAttachShader(prog, fs)
        GLES20.glLinkProgram(prog)
        return prog
    }

    private fun compileShader(type: Int, code: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, code)
        GLES20.glCompileShader(shader)
        return shader
    }

    companion object {
        private const val VERTEX_SHADER = """
            uniform mat4 uMvp;
            uniform mat4 uModel;
            attribute vec3 aPos;
            attribute vec3 aNormal;
            attribute vec4 aColor;
            attribute vec2 aTexCoord;
            varying vec3 vWorldPos;
            varying vec3 vNormal;
            varying vec4 vColor;
            varying vec2 vTexCoord;
            void main() {
                vec4 worldPos = uModel * vec4(aPos, 1.0);
                vWorldPos = worldPos.xyz;
                vNormal = normalize(mat3(uModel) * aNormal);
                vColor = aColor;
                vTexCoord = aTexCoord;
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform vec3 uEyePos;
            uniform vec4 uTint;
            uniform float uUnlit;
            uniform float uIsUnit;
            uniform float uTime;
            uniform float uGraphicsLevel;
            uniform float uBrightness;
            uniform sampler2D uTexture;
            uniform float uHasTexture;
            varying vec3 vWorldPos;
            varying vec3 vNormal;
            varying vec4 vColor;
            varying vec2 vTexCoord;

            float gritNoise(vec2 p) {
                return fract(sin(dot(p, vec2(12.9898, 78.233))) * 43758.5453);
            }

            void main() {
                vec4 texSample = uHasTexture > 0.5 ? texture2D(uTexture, vTexCoord) : vec4(1.0);
                if (uUnlit > 0.5) {
                    vec4 unlitCol = vColor * uTint * texSample;
                    gl_FragColor = vec4(clamp(unlitCol.rgb * uBrightness, 0.0, 1.0), unlitCol.a);
                    return;
                }

                // Self-illuminated emissive optics, plasma coils, hammer energy & crater magma (alpha >= 1.5)
                if (vColor.a > 1.5) {
                    float pulse = 0.90 + 0.16 * sin(uTime * 3.8 + vWorldPos.x * 2.0);
                    float glowBoost = uGraphicsLevel >= 3.5 ? 1.28 : 1.15;
                    vec3 glow = clamp(vColor.rgb * uTint.rgb * pulse * glowBoost * uBrightness, 0.0, 1.0);
                    gl_FragColor = vec4(glow, uTint.a);
                    return;
                }

                vec4 baseCol = vColor * uTint * texSample;
                vec3 N = normalize(vNormal);
                vec3 V = normalize(uEyePos - vWorldPos);

                if (uIsUnit > 0.5) {
                    // Clean tabletop painted ceramite & metallic lighting for 3D miniatures
                    vec3 sunDir = normalize(vec3(0.50, 0.88, 0.45));
                    vec3 fillDir = normalize(vec3(-0.62, 0.48, -0.55));
                    float diffSun = max(dot(N, sunDir), 0.0);
                    float diffFill = max(dot(N, fillDir), 0.0);

                    float hemi = N.y * 0.5 + 0.5;
                    vec3 ambient = mix(vec3(0.14, 0.15, 0.20), vec3(0.28, 0.31, 0.38), hemi);

                    vec3 H = normalize(sunDir + V);
                    float specMult = uGraphicsLevel >= 2.5 ? (uGraphicsLevel >= 3.5 ? 0.46 : 0.36) : 0.0;
                    float rimMult = uGraphicsLevel >= 2.5 ? (uGraphicsLevel >= 3.5 ? 0.28 : 0.20) : 0.0;
                    float spec = pow(max(dot(N, H), 0.0), 28.0) * specMult;
                    float rim = pow(1.0 - max(dot(N, V), 0.0), 3.0) * rimMult;

                    vec3 lit = baseCol.rgb * (ambient + diffSun * vec3(0.98, 0.96, 0.93) * 0.92 + diffFill * vec3(0.32, 0.42, 0.62) * 0.42)
                             + mix(vec3(0.85, 0.90, 0.98), baseCol.rgb, 0.35) * spec
                             + vec3(0.38, 0.52, 0.78) * rim;

                    float dist = length(uEyePos - vWorldPos);
                    float distFog = uGraphicsLevel >= 1.5 ? clamp((dist - 76.0) / 88.0, 0.0, 0.42) : 0.0;
                    vec3 fogColor = vec3(0.032, 0.036, 0.046);
                    vec3 finalUnit = clamp(mix(lit, fogColor, distFog) * uBrightness, 0.0, 1.0);
                    gl_FragColor = vec4(finalUnit, baseCol.a);
                    return;
                }

                // Clean, soft tabletop grid lines (clean, crisp, and pleasing to the eye)
                if (uGraphicsLevel >= 1.5 && vWorldPos.y < 0.04) {
                    float seamX = abs(fract(vWorldPos.x + 0.5) - 0.5);
                    float seamZ = abs(fract(vWorldPos.z + 0.5) - 0.5);
                    float border = smoothstep(0.485, 0.498, max(seamX, seamZ));
                    baseCol.rgb = mix(baseCol.rgb, baseCol.rgb * 0.90, border);
                }

                // Bright Daylight Illumination + Sky Ambient
                vec3 sunDir = normalize(vec3(0.55, 0.90, 0.42));
                vec3 fillDir = normalize(vec3(-0.65, 0.55, -0.55));
                float diffSun = max(dot(N, sunDir), 0.0);
                float diffFill = max(dot(N, fillDir), 0.0);

                float hemi = N.y * 0.5 + 0.5;
                vec3 ambient = mix(vec3(0.46, 0.44, 0.42), vec3(0.70, 0.78, 0.86), hemi);

                vec3 H = normalize(sunDir + V);
                float specTerrain = uGraphicsLevel >= 2.5 ? (uGraphicsLevel >= 3.5 ? 0.30 : 0.22) : 0.0;
                float rimTerrain = uGraphicsLevel >= 2.5 ? (uGraphicsLevel >= 3.5 ? 0.20 : 0.14) : 0.0;
                float spec = pow(max(dot(N, H), 0.0), 22.0) * specTerrain;
                float rim = pow(1.0 - max(dot(N, V), 0.0), 3.2) * rimTerrain;

                vec3 lit = baseCol.rgb * (ambient + diffSun * vec3(1.0, 0.98, 0.90) * 1.15 + diffFill * vec3(0.46, 0.60, 0.76) * 0.42)
                         + vec3(1.0, 0.98, 0.92) * spec
                         + vec3(0.48, 0.66, 0.85) * rim;

                // Soft clear atmosphere haze
                float dist = length(uEyePos - vWorldPos);
                float distFog = uGraphicsLevel >= 1.5 ? clamp((dist - 88.0) / 110.0, 0.0, 0.32) : 0.0;
                vec3 fogColor = vec3(0.62, 0.80, 0.95);
                vec3 finalRgb = clamp(mix(lit, fogColor, distFog) * uBrightness, 0.0, 1.0);

                gl_FragColor = vec4(finalRgb, baseCol.a);
            }
        """
    }
}
