package com.example.engine

import com.example.model.WorldPos
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Tabletop base-driven squad formation layout (in world tile units).
 * Guarantees adjacent models in a unit maintain a clean air gap around their
 * circular bases (proportional to [baseDiameterMm] and actual rendered base footprint)
 * so miniature bases never overlap, including around an attached Character leader.
 */
object SquadFormation {

    const val BASE_MM_TO_TILES_DIVISOR = 40.0f
    const val BASE_GAP_MULTIPLIER = 1.35f

    fun tabletopBaseDiameterTiles(baseDiameterMm: Int): Float =
        baseDiameterMm.coerceIn(25, 130) / BASE_MM_TO_TILES_DIVISOR

    fun effectiveBaseDiameterTiles(
        baseDiameterMm: Int,
        visualBaseDiameterTiles: Float = 0f
    ): Float {
        val mmTiles = tabletopBaseDiameterTiles(baseDiameterMm)
        val clampedVisual = if (visualBaseDiameterTiles.isFinite() && visualBaseDiameterTiles > 0f) {
            visualBaseDiameterTiles.coerceIn(mmTiles * 0.85f, mmTiles * 2.0f)
        } else {
            0f
        }
        return maxOf(mmTiles, clampedVisual)
    }

    fun minCenterSpacing(effectiveBaseDiamTiles: Float): Float =
        effectiveBaseDiamTiles * BASE_GAP_MULTIPLIER

    fun leaderClearanceRadius(
        bodyguardBaseDiamTiles: Float,
        leaderBaseDiamTiles: Float
    ): Float = (bodyguardBaseDiamTiles + leaderBaseDiamTiles) * 0.5f * BASE_GAP_MULTIPLIER

    fun formationOuterRadius(
        count: Int,
        effectiveBaseDiamTiles: Float,
        hasAttachedLeader: Boolean = false,
        leaderBaseDiamTiles: Float = effectiveBaseDiamTiles
    ): Float {
        val n = count.coerceIn(1, 20)
        val s = minCenterSpacing(effectiveBaseDiamTiles)
        if (!hasAttachedLeader) {
            return when {
                n <= 1 -> 0f
                n == 2 -> 0.52f * s
                n in 3..5 -> maxOf(0.55f * s, (1.05f * s) / (2f * sin(PI / n).toFloat()))
                n in 6..8 -> {
                    val outer = n - 1
                    maxOf(1.08f * s, (1.08f * s) / (2f * sin(PI / outer).toFloat()))
                }
                n in 9..12 -> {
                    val inner = if (n <= 10) 2 else 3
                    val outer = n - inner
                    val rInner = if (inner == 2) 0.55f * s else 0.65f * s
                    maxOf(rInner + 1.08f * s, (1.08f * s) / (2f * sin(PI / outer).toFloat()))
                }
                else -> {
                    val r1 = 1.08f * s
                    val outer = n - 7
                    maxOf(r1 + 1.08f * s, (1.08f * s) / (2f * sin(PI / outer).toFloat()))
                }
            }
        } else {
            val leaderClr = leaderClearanceRadius(effectiveBaseDiamTiles, leaderBaseDiamTiles)
            return when {
                n == 1 -> leaderClr
                n in 2..8 -> maxOf(leaderClr, (1.05f * s) / (2f * sin(PI / n).toFloat()))
                else -> {
                    val r1 = maxOf(leaderClr, (1.05f * s) / (2f * sin(PI / 7).toFloat()))
                    val outer = n - 7
                    maxOf(r1 + 1.08f * s, (1.08f * s) / (2f * sin(PI / outer).toFloat()))
                }
            }
        }
    }

    /**
     * Zero-allocation per-frame helper writing (dx, dz) into [outOffset].
     */
    fun writeModelOffset(
        count: Int,
        idx: Int,
        effectiveBaseDiamTiles: Float,
        hasAttachedLeader: Boolean,
        leaderBaseDiamTiles: Float,
        unitUid: String,
        outOffset: FloatArray
    ) {
        val n = count.coerceIn(1, 20)
        val i = idx.coerceIn(0, n - 1)
        val s = minCenterSpacing(effectiveBaseDiamTiles)

        val ringSize: Int
        val posInRing: Int
        val radius: Float
        val ringPhase: Float

        if (!hasAttachedLeader) {
            when {
                n <= 1 -> {
                    outOffset[0] = 0f
                    outOffset[1] = 0f
                    return
                }
                n in 2..5 -> {
                    ringSize = n
                    posInRing = i
                    radius = if (n == 2) 0.52f * s else maxOf(0.55f * s, (1.05f * s) / (2f * sin(PI / n).toFloat()))
                    ringPhase = 0f
                }
                n in 6..8 -> {
                    if (i == 0) {
                        outOffset[0] = 0f
                        outOffset[1] = 0f
                        return
                    }
                    ringSize = n - 1
                    posInRing = i - 1
                    radius = maxOf(1.08f * s, (1.08f * s) / (2f * sin(PI / ringSize).toFloat()))
                    ringPhase = 0.31f
                }
                n in 9..12 -> {
                    val innerCount = if (n <= 10) 2 else 3
                    val rInner = if (innerCount == 2) 0.55f * s else 0.65f * s
                    if (i < innerCount) {
                        ringSize = innerCount
                        posInRing = i
                        radius = rInner
                        ringPhase = 0f
                    } else {
                        val outerCount = n - innerCount
                        ringSize = outerCount
                        posInRing = i - innerCount
                        radius = maxOf(rInner + 1.08f * s, (1.08f * s) / (2f * sin(PI / outerCount).toFloat()))
                        ringPhase = (PI / outerCount).toFloat()
                    }
                }
                else -> {
                    val r1 = 1.08f * s
                    when {
                        i == 0 -> {
                            outOffset[0] = 0f
                            outOffset[1] = 0f
                            return
                        }
                        i <= 6 -> {
                            ringSize = 6
                            posInRing = i - 1
                            radius = r1
                            ringPhase = 0.25f
                        }
                        else -> {
                            val outerCount = n - 7
                            ringSize = outerCount
                            posInRing = i - 7
                            radius = maxOf(r1 + 1.08f * s, (1.08f * s) / (2f * sin(PI / outerCount).toFloat()))
                            ringPhase = 0.25f + (PI / outerCount).toFloat()
                        }
                    }
                }
            }
        } else {
            val leaderClr = leaderClearanceRadius(effectiveBaseDiamTiles, leaderBaseDiamTiles)
            when {
                n == 1 -> {
                    ringSize = 1
                    posInRing = 0
                    radius = leaderClr
                    ringPhase = 0f
                }
                n in 2..8 -> {
                    ringSize = n
                    posInRing = i
                    radius = maxOf(leaderClr, (1.03f * s) / (2f * sin(PI / n).toFloat()))
                    ringPhase = 0f
                }
                else -> {
                    val r1 = maxOf(leaderClr, (1.03f * s) / (2f * sin(PI / 7).toFloat()))
                    if (i < 7) {
                        ringSize = 7
                        posInRing = i
                        radius = r1
                        ringPhase = 0f
                    } else {
                        val outerCount = n - 7
                        ringSize = outerCount
                        posInRing = i - 7
                        radius = maxOf(r1 + 1.03f * s, (1.03f * s) / (2f * sin(PI / outerCount).toFloat()))
                        ringPhase = (PI / outerCount).toFloat()
                    }
                }
            }
        }

        val uidPhase = if (unitUid.isEmpty()) {
            0f
        } else {
            (((unitUid.hashCode() and 0x7FFFFFFF) % 360) * (PI / 180.0)).toFloat()
        }
        val angle = uidPhase + ringPhase + (2.0 * PI * posInRing / ringSize.toDouble()).toFloat()
        outOffset[0] = cos(angle) * radius
        outOffset[1] = sin(angle) * radius
    }

    fun computeOffsets(
        count: Int,
        effectiveBaseDiamTiles: Float,
        hasAttachedLeader: Boolean = false,
        leaderBaseDiamTiles: Float = effectiveBaseDiamTiles,
        unitUid: String = ""
    ): List<WorldPos> {
        val n = count.coerceIn(1, 20)
        val buf = FloatArray(2)
        return List(n) { idx ->
            writeModelOffset(
                count = n,
                idx = idx,
                effectiveBaseDiamTiles = effectiveBaseDiamTiles,
                hasAttachedLeader = hasAttachedLeader,
                leaderBaseDiamTiles = leaderBaseDiamTiles,
                unitUid = unitUid,
                outOffset = buf
            )
            WorldPos(buf[0], buf[1])
        }
    }
}
