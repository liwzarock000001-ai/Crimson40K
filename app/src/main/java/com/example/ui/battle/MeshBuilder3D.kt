package com.example.ui.battle

import android.content.Context
import android.content.res.AssetManager
import com.example.engine.MapGenerator
import com.example.model.SectorMap
import com.example.model.TerrainType
import com.example.model.UnitArchetype
import java.io.File
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Interleaved vertex layout: [x, y, z, nx, ny, nz, r, g, b, a] (10 floats = 40 bytes per vertex).
 * Convention: a >= 1.5f marks self-illuminated emissive surfaces (eye lenses, plasma, hammer arcs, magma).
 */
class MeshGeometry(
    data: FloatArray,
    texCoords: FloatArray? = null,
    textureBytes: ByteArray? = null,
    measureBaseFootprint: Boolean = false
) {
    @Volatile
    private var _data: FloatArray? = data

    @Volatile
    private var _texCoords: FloatArray? = texCoords

    @Volatile
    private var _textureBytes: ByteArray? = textureBytes

    val vertexCount: Int = data.size / 10

    val baseFootprintDiameter: Float = if (measureBaseFootprint) {
        computeBaseFootprintDiameter(data)
    } else {
        0f
    }

    val data: FloatArray
        get() = _data ?: FloatArray(0)

    val texCoords: FloatArray?
        get() = _texCoords

    val textureBytes: ByteArray?
        get() = _textureBytes

    val buffer: FloatBuffer by lazy {
        val d = _data ?: FloatArray(0)
        ByteBuffer.allocateDirect(d.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(d)
                position(0)
            }
    }

    val uvBuffer: FloatBuffer? by lazy {
        _texCoords?.let { uvs ->
            ByteBuffer.allocateDirect(uvs.size * 4)
                .order(ByteOrder.nativeOrder())
                .asFloatBuffer()
                .apply {
                    put(uvs)
                    position(0)
                }
        }
    }

    fun hasCpuData(): Boolean = _data != null

    fun releaseCpuMemory() {
        _data = null
        _texCoords = null
        _textureBytes = null
    }

    companion object {
        private fun computeBaseFootprintDiameter(data: FloatArray): Float {
            if (data.size < 30) return 0f
            var minY = Float.POSITIVE_INFINITY
            var maxY = Float.NEGATIVE_INFINITY
            var i = 0
            while (i + 2 < data.size) {
                val y = data[i + 1]
                if (y < minY) minY = y
                if (y > maxY) maxY = y
                i += 10
            }
            val height = (maxY - minY).coerceAtLeast(1e-4f)
            val sliceMaxY = minY + height * 0.10f
            var bMinX = Float.POSITIVE_INFINITY
            var bMaxX = Float.NEGATIVE_INFINITY
            var bMinZ = Float.POSITIVE_INFINITY
            var bMaxZ = Float.NEGATIVE_INFINITY
            var hits = 0
            i = 0
            while (i + 2 < data.size) {
                val y = data[i + 1]
                if (y <= sliceMaxY) {
                    val x = data[i]
                    val z = data[i + 2]
                    if (x < bMinX) bMinX = x
                    if (x > bMaxX) bMaxX = x
                    if (z < bMinZ) bMinZ = z
                    if (z > bMaxZ) bMaxZ = z
                    hits++
                }
                i += 10
            }
            if (hits == 0) return 0f
            val spanX = (bMaxX - bMinX).coerceAtLeast(0f)
            val spanZ = (bMaxZ - bMinZ).coerceAtLeast(0f)
            return (spanX + spanZ) * 0.5f
        }
    }
}

class MeshAccumulator {
    private val floats = ArrayList<Float>(4096)

    fun addTriangle(
        ax: Float, ay: Float, az: Float,
        bx: Float, by: Float, bz: Float,
        cx: Float, cy: Float, cz: Float,
        r: Float, g: Float, b: Float, a: Float = 1f
    ) {
        val ux = bx - ax
        val uy = by - ay
        val uz = bz - az
        val vx = cx - ax
        val vy = cy - ay
        val vz = cz - az
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
        nx /= len
        ny /= len
        nz /= len

        pushVertex(ax, ay, az, nx, ny, nz, r, g, b, a)
        pushVertex(bx, by, bz, nx, ny, nz, r, g, b, a)
        pushVertex(cx, cy, cz, nx, ny, nz, r, g, b, a)
    }

    fun addTriangleSmooth(
        ax: Float, ay: Float, az: Float, nax: Float, nay: Float, naz: Float,
        bx: Float, by: Float, bz: Float, nbx: Float, nby: Float, nbz: Float,
        cx: Float, cy: Float, cz: Float, ncx: Float, ncy: Float, ncz: Float,
        r: Float, g: Float, b: Float, a: Float = 1f
    ) {
        pushVertex(ax, ay, az, nax, nay, naz, r, g, b, a)
        pushVertex(bx, by, bz, nbx, nby, nbz, r, g, b, a)
        pushVertex(cx, cy, cz, ncx, ncy, ncz, r, g, b, a)
    }

    private fun pushVertex(
        x: Float, y: Float, z: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float, a: Float
    ) {
        floats.add(x)
        floats.add(y)
        floats.add(z)
        floats.add(nx)
        floats.add(ny)
        floats.add(nz)
        floats.add(r)
        floats.add(g)
        floats.add(b)
        floats.add(a)
    }

    fun addQuad(
        ax: Float, ay: Float, az: Float,
        bx: Float, by: Float, bz: Float,
        cx: Float, cy: Float, cz: Float,
        dx: Float, dy: Float, dz: Float,
        r: Float, g: Float, b: Float, a: Float = 1f
    ) {
        addTriangle(ax, ay, az, bx, by, bz, cx, cy, cz, r, g, b, a)
        addTriangle(ax, ay, az, cx, cy, cz, dx, dy, dz, r, g, b, a)
    }

    fun addBox(
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float, a: Float = 1f
    ) {
        val hx = sx * 0.5f
        val hy = sy * 0.5f
        val hz = sz * 0.5f
        val x0 = cx - hx; val x1 = cx + hx
        val y0 = cy - hy; val y1 = cy + hy
        val z0 = cz - hz; val z1 = cz + hz

        addQuad(x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, r * 1.06f, g * 1.06f, b * 1.06f, a)
        addQuad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, r * 0.65f, g * 0.65f, b * 0.65f, a)
        addQuad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, r * 0.96f, g * 0.96f, b * 0.96f, a)
        addQuad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, r * 0.86f, g * 0.86f, b * 0.86f, a)
        addQuad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, r * 0.92f, g * 0.92f, b * 0.92f, a)
        addQuad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, r * 0.80f, g * 0.80f, b * 0.80f, a)
    }

    fun addOrientedBox(
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        rotXDeg: Float = 0f, rotYDeg: Float = 0f, rotZDeg: Float = 0f,
        r: Float, g: Float, b: Float, a: Float = 1f
    ) {
        val hx = sx * 0.5f
        val hy = sy * 0.5f
        val hz = sz * 0.5f
        val corners = arrayOf(
            floatArrayOf(-hx, -hy, -hz),
            floatArrayOf(hx, -hy, -hz),
            floatArrayOf(hx, -hy, hz),
            floatArrayOf(-hx, -hy, hz),
            floatArrayOf(-hx, hy, -hz),
            floatArrayOf(hx, hy, -hz),
            floatArrayOf(hx, hy, hz),
            floatArrayOf(-hx, hy, hz)
        )
        for (c in corners) {
            rotatePointInPlace(c, rotXDeg, rotYDeg, rotZDeg)
            c[0] += cx; c[1] += cy; c[2] += cz
        }
        fun q(i0: Int, i1: Int, i2: Int, i3: Int, mul: Float) {
            addQuad(
                corners[i0][0], corners[i0][1], corners[i0][2],
                corners[i1][0], corners[i1][1], corners[i1][2],
                corners[i2][0], corners[i2][1], corners[i2][2],
                corners[i3][0], corners[i3][1], corners[i3][2],
                r * mul, g * mul, b * mul, a
            )
        }
        q(7, 6, 5, 4, 1.06f) // +Y
        q(0, 1, 2, 3, 0.65f) // -Y
        q(3, 2, 6, 7, 0.96f) // +Z
        q(1, 0, 4, 5, 0.86f) // -Z
        q(2, 1, 5, 6, 0.92f) // +X
        q(0, 3, 7, 4, 0.80f) // -X
    }

    fun addCylinder(
        cx: Float, yBottom: Float, cz: Float,
        radiusBottom: Float, radiusTop: Float, height: Float,
        segments: Int,
        r: Float, g: Float, b: Float, a: Float = 1f
    ) {
        val yTop = yBottom + height
        for (i in 0 until segments) {
            val a0 = (2.0 * PI * i / segments).toFloat()
            val a1 = (2.0 * PI * (i + 1) / segments).toFloat()
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)

            val bx0 = cx + c0 * radiusBottom; val bz0 = cz + s0 * radiusBottom
            val bx1 = cx + c1 * radiusBottom; val bz1 = cz + s1 * radiusBottom
            val tx0 = cx + c0 * radiusTop; val tz0 = cz + s0 * radiusTop
            val tx1 = cx + c1 * radiusTop; val tz1 = cz + s1 * radiusTop

            addQuad(bx0, yBottom, bz0, bx1, yBottom, bz1, tx1, yTop, tz1, tx0, yTop, tz0, r, g, b, a)
            if (radiusTop > 0.001f) {
                addTriangle(cx, yTop, cz, tx0, yTop, tz0, tx1, yTop, tz1, r * 1.08f, g * 1.08f, b * 1.08f, a)
            }
        }
    }

    /**
     * Smooth tapered limb/barrel/greave cylinder directly connecting two 3D points p0 -> p1.
     */
    fun addOrientedCylinder(
        p0x: Float, p0y: Float, p0z: Float,
        p1x: Float, p1y: Float, p1z: Float,
        r0: Float, r1: Float,
        segments: Int = 10,
        capStart: Boolean = true,
        capEnd: Boolean = true,
        r: Float, g: Float, b: Float, a: Float = 1f
    ) {
        var ax = p1x - p0x
        var ay = p1y - p0y
        var az = p1z - p0z
        val len = sqrt(ax * ax + ay * ay + az * az).coerceAtLeast(1e-5f)
        ax /= len; ay /= len; az /= len

        // Orthonormal basis (u, v) perpendicular to axis a
        val refX = if (kotlin.math.abs(ay) < 0.9f) 0f else 1f
        val refY = if (kotlin.math.abs(ay) < 0.9f) 1f else 0f
        val refZ = 0f
        var ux = ay * refZ - az * refY
        var uy = az * refX - ax * refZ
        var uz = ax * refY - ay * refX
        val uLen = sqrt(ux * ux + uy * uy + uz * uz).coerceAtLeast(1e-5f)
        ux /= uLen; uy /= uLen; uz /= uLen

        val vx = ay * uz - az * uy
        val vy = az * ux - ax * uz
        val vz = ax * uy - ay * ux

        val slope = (r0 - r1) / len
        for (i in 0 until segments) {
            val t0 = (2.0 * PI * i / segments).toFloat()
            val t1 = (2.0 * PI * (i + 1) / segments).toFloat()
            val c0 = cos(t0); val s0 = sin(t0)
            val c1 = cos(t1); val s1 = sin(t1)

            val d0x = ux * c0 + vx * s0; val d0y = uy * c0 + vy * s0; val d0z = uz * c0 + vz * s0
            val d1x = ux * c1 + vx * s1; val d1y = uy * c1 + vy * s1; val d1z = uz * c1 + vz * s1

            // Smooth surface normals tilted by taper slope
            var n0x = d0x + ax * slope; var n0y = d0y + ay * slope; var n0z = d0z + az * slope
            val nl0 = sqrt(n0x * n0x + n0y * n0y + n0z * n0z).coerceAtLeast(1e-5f)
            n0x /= nl0; n0y /= nl0; n0z /= nl0

            var n1x = d1x + ax * slope; var n1y = d1y + ay * slope; var n1z = d1z + az * slope
            val nl1 = sqrt(n1x * n1x + n1y * n1y + n1z * n1z).coerceAtLeast(1e-5f)
            n1x /= nl1; n1y /= nl1; n1z /= nl1

            val bx0 = p0x + d0x * r0; val by0 = p0y + d0y * r0; val bz0 = p0z + d0z * r0
            val bx1 = p0x + d1x * r0; val by1 = p0y + d1y * r0; val bz1 = p0z + d1z * r0
            val tx0 = p1x + d0x * r1; val ty0 = p1y + d0y * r1; val tz0 = p1z + d0z * r1
            val tx1 = p1x + d1x * r1; val ty1 = p1y + d1y * r1; val tz1 = p1z + d1z * r1

            addTriangleSmooth(
                bx0, by0, bz0, n0x, n0y, n0z,
                bx1, by1, bz1, n1x, n1y, n1z,
                tx1, ty1, tz1, n1x, n1y, n1z,
                r, g, b, a
            )
            addTriangleSmooth(
                bx0, by0, bz0, n0x, n0y, n0z,
                tx1, ty1, tz1, n1x, n1y, n1z,
                tx0, ty0, tz0, n0x, n0y, n0z,
                r, g, b, a
            )
            if (capStart && r0 > 0.001f) {
                addTriangleSmooth(
                    p0x, p0y, p0z, -ax, -ay, -az,
                    bx1, by1, bz1, -ax, -ay, -az,
                    bx0, by0, bz0, -ax, -ay, -az,
                    r * 0.78f, g * 0.78f, b * 0.78f, a
                )
            }
            if (capEnd && r1 > 0.001f) {
                addTriangleSmooth(
                    p1x, p1y, p1z, ax, ay, az,
                    tx0, ty0, tz0, ax, ay, az,
                    tx1, ty1, tz1, ax, ay, az,
                    r * 1.06f, g * 1.06f, b * 1.06f, a
                )
            }
        }
    }

    /**
     * Smooth oriented ellipsoid/dome/pauldron shell with analytical smooth vertex normals.
     * phi: polar angle from +Y pole (0 .. PI). theta: azimuth around Y (0 .. 2*PI).
     */
    fun addOrientedEllipsoid(
        cx: Float, cy: Float, cz: Float,
        rx: Float, ry: Float, rz: Float,
        rotXDeg: Float = 0f, rotYDeg: Float = 0f, rotZDeg: Float = 0f,
        latSegs: Int = 6,
        lonSegs: Int = 10,
        phiStartDeg: Float = 0f,
        phiEndDeg: Float = 180f,
        thetaStartDeg: Float = 0f,
        thetaEndDeg: Float = 360f,
        r: Float, g: Float, b: Float, a: Float = 1f
    ) {
        val phi0 = (phiStartDeg * PI / 180.0).toFloat()
        val phi1 = (phiEndDeg * PI / 180.0).toFloat()
        val th0 = (thetaStartDeg * PI / 180.0).toFloat()
        val th1 = (thetaEndDeg * PI / 180.0).toFloat()

        val pos = FloatArray(3)
        val nrm = FloatArray(3)

        fun eval(phi: Float, th: Float, outP: FloatArray, outN: FloatArray) {
            val sp = sin(phi); val cp = cos(phi)
            val ct = cos(th); val st = sin(th)
            val lx = sp * ct
            val ly = cp
            val lz = sp * st

            outP[0] = lx * rx
            outP[1] = ly * ry
            outP[2] = lz * rz
            rotatePointInPlace(outP, rotXDeg, rotYDeg, rotZDeg)
            outP[0] += cx; outP[1] += cy; outP[2] += cz

            outN[0] = lx / rx.coerceAtLeast(1e-4f)
            outN[1] = ly / ry.coerceAtLeast(1e-4f)
            outN[2] = lz / rz.coerceAtLeast(1e-4f)
            rotatePointInPlace(outN, rotXDeg, rotYDeg, rotZDeg)
            val nLen = sqrt(outN[0] * outN[0] + outN[1] * outN[1] + outN[2] * outN[2]).coerceAtLeast(1e-5f)
            outN[0] /= nLen; outN[1] /= nLen; outN[2] /= nLen
        }

        val p00 = FloatArray(3); val n00 = FloatArray(3)
        val p10 = FloatArray(3); val n10 = FloatArray(3)
        val p11 = FloatArray(3); val n11 = FloatArray(3)
        val p01 = FloatArray(3); val n01 = FloatArray(3)

        for (i in 0 until latSegs) {
            val va = phi0 + (phi1 - phi0) * (i.toFloat() / latSegs)
            val vb = phi0 + (phi1 - phi0) * ((i + 1).toFloat() / latSegs)
            for (j in 0 until lonSegs) {
                val ua = th0 + (th1 - th0) * (j.toFloat() / lonSegs)
                val ub = th0 + (th1 - th0) * ((j + 1).toFloat() / lonSegs)

                eval(va, ua, p00, n00)
                eval(vb, ua, p10, n10)
                eval(vb, ub, p11, n11)
                eval(va, ub, p01, n01)

                addTriangleSmooth(
                    p00[0], p00[1], p00[2], n00[0], n00[1], n00[2],
                    p10[0], p10[1], p10[2], n10[0], n10[1], n10[2],
                    p11[0], p11[1], p11[2], n11[0], n11[1], n11[2],
                    r, g, b, a
                )
                addTriangleSmooth(
                    p00[0], p00[1], p00[2], n00[0], n00[1], n00[2],
                    p11[0], p11[1], p11[2], n11[0], n11[1], n11[2],
                    p01[0], p01[1], p01[2], n01[0], n01[1], n01[2],
                    r, g, b, a
                )
            }
        }
        // Dummy read so pos/nrm keep scope neat if refactored
        pos[0] = nrm[0]
    }

    /**
     * Smooth curved arc/torus segment — ideal for Gold Pauldron Trim Rims, Knee Arches, Omega emblem, and Halos.
     */
    fun addArcTube(
        cx: Float, cy: Float, cz: Float,
        majorRx: Float, majorRz: Float, tubeR: Float,
        rotXDeg: Float = 0f, rotYDeg: Float = 0f, rotZDeg: Float = 0f,
        startDeg: Float = 0f, endDeg: Float = 360f,
        arcSegs: Int = 12, tubeSegs: Int = 6,
        r: Float, g: Float, b: Float, a: Float = 1f
    ) {
        val a0 = (startDeg * PI / 180.0).toFloat()
        val a1 = (endDeg * PI / 180.0).toFloat()

        val p00 = FloatArray(3); val n00 = FloatArray(3)
        val p10 = FloatArray(3); val n10 = FloatArray(3)
        val p11 = FloatArray(3); val n11 = FloatArray(3)
        val p01 = FloatArray(3); val n01 = FloatArray(3)

        fun eval(u: Float, v: Float, outP: FloatArray, outN: FloatArray) {
            val cu = cos(u); val su = sin(u)
            val cv = cos(v); val sv = sin(v)
            val ringX = majorRx * cu
            val ringZ = majorRz * su
            // Outward radial in XZ plane
            var radX = cu / majorRx.coerceAtLeast(1e-4f)
            var radZ = su / majorRz.coerceAtLeast(1e-4f)
            val rl = sqrt(radX * radX + radZ * radZ).coerceAtLeast(1e-5f)
            radX /= rl; radZ /= rl

            val nxLocal = radX * cv
            val nyLocal = sv
            val nzLocal = radZ * cv

            outP[0] = ringX + nxLocal * tubeR
            outP[1] = nyLocal * tubeR
            outP[2] = ringZ + nzLocal * tubeR
            rotatePointInPlace(outP, rotXDeg, rotYDeg, rotZDeg)
            outP[0] += cx; outP[1] += cy; outP[2] += cz

            outN[0] = nxLocal; outN[1] = nyLocal; outN[2] = nzLocal
            rotatePointInPlace(outN, rotXDeg, rotYDeg, rotZDeg)
        }

        for (i in 0 until arcSegs) {
            val ua = a0 + (a1 - a0) * (i.toFloat() / arcSegs)
            val ub = a0 + (a1 - a0) * ((i + 1).toFloat() / arcSegs)
            for (j in 0 until tubeSegs) {
                val va = (2.0 * PI * j / tubeSegs).toFloat()
                val vb = (2.0 * PI * (j + 1) / tubeSegs).toFloat()

                eval(ua, va, p00, n00)
                eval(ub, va, p10, n10)
                eval(ub, vb, p11, n11)
                eval(ua, vb, p01, n01)

                addTriangleSmooth(
                    p00[0], p00[1], p00[2], n00[0], n00[1], n00[2],
                    p10[0], p10[1], p10[2], n10[0], n10[1], n10[2],
                    p11[0], p11[1], p11[2], n11[0], n11[1], n11[2],
                    r, g, b, a
                )
                addTriangleSmooth(
                    p00[0], p00[1], p00[2], n00[0], n00[1], n00[2],
                    p11[0], p11[1], p11[2], n11[0], n11[1], n11[2],
                    p01[0], p01[1], p01[2], n01[0], n01[1], n01[2],
                    r, g, b, a
                )
            }
        }
    }

    private fun rotatePointInPlace(p: FloatArray, rotXDeg: Float, rotYDeg: Float, rotZDeg: Float) {
        if (rotZDeg != 0f) {
            val rad = (rotZDeg * PI / 180.0).toFloat()
            val c = cos(rad); val s = sin(rad)
            val x = p[0] * c - p[1] * s
            val y = p[0] * s + p[1] * c
            p[0] = x; p[1] = y
        }
        if (rotXDeg != 0f) {
            val rad = (rotXDeg * PI / 180.0).toFloat()
            val c = cos(rad); val s = sin(rad)
            val y = p[1] * c - p[2] * s
            val z = p[1] * s + p[2] * c
            p[1] = y; p[2] = z
        }
        if (rotYDeg != 0f) {
            val rad = (rotYDeg * PI / 180.0).toFloat()
            val c = cos(rad); val s = sin(rad)
            val x = p[0] * c + p[2] * s
            val z = -p[0] * s + p[2] * c
            p[0] = x; p[2] = z
        }
    }

    fun addDisc(
        cx: Float, y: Float, cz: Float,
        radius: Float,
        segments: Int,
        r: Float, g: Float, b: Float, a: Float = 1f
    ) {
        for (i in 0 until segments) {
            val a0 = (2.0 * PI * i / segments).toFloat()
            val a1 = (2.0 * PI * (i + 1) / segments).toFloat()
            val x0 = cx + cos(a0) * radius; val z0 = cz + sin(a0) * radius
            val x1 = cx + cos(a1) * radius; val z1 = cz + sin(a1) * radius
            addTriangle(cx, y, cz, x1, y, z1, x0, y, z0, r, g, b, a)
        }
    }

    fun addRing(
        cx: Float, y: Float, cz: Float,
        innerR: Float, outerR: Float,
        segments: Int,
        r: Float, g: Float, b: Float, a: Float = 1f
    ) {
        for (i in 0 until segments) {
            val a0 = (2.0 * PI * i / segments).toFloat()
            val a1 = (2.0 * PI * (i + 1) / segments).toFloat()
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            addQuad(
                cx + c0 * innerR, y, cz + s0 * innerR,
                cx + c0 * outerR, y, cz + s0 * outerR,
                cx + c1 * outerR, y, cz + s1 * outerR,
                cx + c1 * innerR, y, cz + s1 * innerR,
                r, g, b, a
            )
        }
    }

    fun addMeshTranslated(
        src: MeshGeometry,
        tx: Float,
        ty: Float,
        tz: Float,
        sx: Float = 1f,
        sy: Float = 1f,
        sz: Float = 1f,
        tintR: Float = 1f,
        tintG: Float = 1f,
        tintB: Float = 1f,
        tintA: Float = 1f
    ) {
        val d = src.data
        var i = 0
        while (i < d.size) {
            floats.add(d[i] * sx + tx)
            floats.add(d[i + 1] * sy + ty)
            floats.add(d[i + 2] * sz + tz)
            floats.add(d[i + 3])
            floats.add(d[i + 4])
            floats.add(d[i + 5])
            floats.add(d[i + 6] * tintR)
            floats.add(d[i + 7] * tintG)
            floats.add(d[i + 8] * tintB)
            floats.add(d[i + 9] * tintA)
            i += 10
        }
    }

    fun addMeshRotatedY(
        src: MeshGeometry,
        tx: Float,
        ty: Float,
        tz: Float,
        rotYDeg: Float,
        sx: Float = 1f,
        sy: Float = 1f,
        sz: Float = 1f
    ) {
        val rad = (rotYDeg * PI / 180.0).toFloat()
        val c = cos(rad)
        val s = sin(rad)
        val d = src.data
        var i = 0
        while (i < d.size) {
            val px = d[i] * sx
            val py = d[i + 1] * sy
            val pz = d[i + 2] * sz
            val nx = d[i + 3]
            val ny = d[i + 4]
            val nz = d[i + 5]
            floats.add(px * c + pz * s + tx)
            floats.add(py + ty)
            floats.add(-px * s + pz * c + tz)
            floats.add(nx * c + nz * s)
            floats.add(ny)
            floats.add(-nx * s + nz * c)
            floats.add(d[i + 6])
            floats.add(d[i + 7])
            floats.add(d[i + 8])
            floats.add(d[i + 9])
            i += 10
        }
    }

    fun build(measureBaseFootprint: Boolean = false): MeshGeometry =
        MeshGeometry(floats.toFloatArray(), measureBaseFootprint = measureBaseFootprint)
}

object MeshCatalog3D {

    const val EMISSIVE_ALPHA = 2.0f

    val unitCube: MeshGeometry by lazy {
        MeshAccumulator().apply { addBox(0f, 0f, 0f, 1f, 1f, 1f, 1f, 1f, 1f) }.build()
    }

    val shadowDisc: MeshGeometry by lazy {
        MeshAccumulator().apply {
            addDisc(0f, 0.009f, 0f, 0.44f, 16, 0.01f, 0.01f, 0.015f, 0.36f)
            addDisc(0f, 0.012f, 0f, 0.30f, 16, 0.005f, 0.005f, 0.01f, 0.68f)
        }.build()
    }

    val tileQuad: MeshGeometry by lazy {
        MeshAccumulator().apply {
            addQuad(
                -0.485f, 0.003f, -0.485f,
                -0.485f, 0.003f, 0.485f,
                0.485f, 0.003f, 0.485f,
                0.485f, 0.003f, -0.485f,
                1f, 1f, 1f, 1f
            )
        }.build()
    }

    val ringTile: MeshGeometry by lazy {
        MeshAccumulator().apply {
            addRing(0f, 0.018f, 0f, 0.37f, 0.45f, 20, 1f, 1f, 1f, 0.9f)
        }.build()
    }

    val cmRadiusRing: MeshGeometry by lazy {
        MeshAccumulator().apply {
            addRing(0f, 0.015f, 0f, 0.975f, 1.0f, 48, 1f, 1f, 1f, 0.92f)
        }.build()
    }

    val rangeRadiusRing: MeshGeometry by lazy {
        MeshAccumulator().apply {
            addRing(0f, 0.019f, 0f, 0.972f, 1.0f, 64, 1f, 1f, 1f, 0.96f)
        }.build()
    }

    val facingArrow: MeshGeometry by lazy {
        MeshAccumulator().apply {
            addTriangle(
                0.54f, 0.028f, 0f,
                0.36f, 0.028f, -0.14f,
                0.36f, 0.028f, 0.14f,
                1f, 1f, 1f, 1f
            )
            addBox(0.38f, 0.022f, 0f, 0.12f, 0.02f, 0.15f, 0.85f, 0.85f, 0.85f, 1f)
        }.build()
    }

    // 1. Dark Gothic Cathedral Ruin Wall (tall, ragged battlements, lancet pillar arches & rubble)
    val rockBoulder: MeshGeometry by lazy {
        MeshAccumulator().apply {
            val darkStone = 0.21f; val midStone = 0.28f; val trimStone = 0.36f
            // Rubble & ruined floor plinth
            addBox(0f, 0.045f, 0f, 0.94f, 0.09f, 0.90f, 0.17f, 0.17f, 0.18f)
            addBox(-0.22f, 0.11f, 0.26f, 0.24f, 0.10f, 0.20f, midStone, midStone, midStone + 0.02f)
            addBox(0.24f, 0.10f, -0.24f, 0.22f, 0.08f, 0.18f, darkStone, darkStone, darkStone + 0.02f)
            // Main Gothic wall spine along X with lancet pillars
            addBox(0f, 0.42f, -0.18f, 0.90f, 0.70f, 0.24f, darkStone, darkStone, darkStone + 0.03f)
            addBox(-0.34f, 0.78f, -0.18f, 0.20f, 0.96f, 0.28f, midStone, midStone, midStone + 0.03f)
            addBox(0.02f, 0.68f, -0.18f, 0.18f, 0.76f, 0.26f, darkStone, darkStone, darkStone + 0.03f)
            addBox(0.35f, 0.88f, -0.18f, 0.20f, 1.12f, 0.28f, midStone, midStone, midStone + 0.03f)
            // Gothic lintel arch & jagged crown
            addBox(0f, 0.94f, -0.18f, 0.56f, 0.14f, 0.24f, trimStone, trimStone, trimStone + 0.04f)
            addBox(0.28f, 1.32f, -0.18f, 0.18f, 0.32f, 0.24f, midStone, midStone, midStone + 0.03f)
            // Side buttress & second-story ruin deck ledge
            addBox(-0.34f, 0.54f, 0.12f, 0.22f, 0.82f, 0.44f, darkStone * 0.95f, darkStone, darkStone + 0.04f)
            addBox(-0.08f, 0.52f, 0.06f, 0.54f, 0.07f, 0.44f, trimStone * 0.9f, trimStone * 0.9f, trimStone)
        }.build()
    }

    // 2A. Glowing Fire & Rising Black Smoke Plume (top-left burning wreckage marker in photo)
    val smokeWreckage: MeshGeometry by lazy {
        MeshAccumulator().apply {
            // Scorched wreckage crater & debris
            addCylinder(0f, 0f, 0f, 0.46f, 0.34f, 0.10f, 10, 0.13f, 0.11f, 0.10f)
            addOrientedBox(-0.14f, 0.14f, 0.10f, 0.34f, 0.14f, 0.22f, rotYDeg = 28f, r = 0.20f, g = 0.18f, b = 0.16f)
            // Bright glowing orange-yellow fire core
            addOrientedEllipsoid(0f, 0.26f, 0f, 0.26f, 0.28f, 0.26f, latSegs = 5, lonSegs = 8, r = 1.0f, g = 0.62f, b = 0.14f, a = EMISSIVE_ALPHA)
            addOrientedEllipsoid(0.05f, 0.46f, -0.03f, 0.20f, 0.22f, 0.20f, latSegs = 4, lonSegs = 8, r = 0.95f, g = 0.42f, b = 0.08f, a = EMISSIVE_ALPHA)
            // Billowing dark soot smoke column rising high
            addOrientedEllipsoid(-0.03f, 0.74f, 0.02f, 0.30f, 0.30f, 0.28f, latSegs = 5, lonSegs = 9, r = 0.22f, g = 0.19f, b = 0.17f)
            addOrientedEllipsoid(0.06f, 1.06f, -0.04f, 0.34f, 0.32f, 0.32f, latSegs = 5, lonSegs = 9, r = 0.15f, g = 0.14f, b = 0.14f)
            addOrientedEllipsoid(-0.04f, 1.38f, 0.05f, 0.29f, 0.28f, 0.27f, latSegs = 4, lonSegs = 8, r = 0.11f, g = 0.11f, b = 0.12f)
            addOrientedEllipsoid(0.03f, 1.66f, 0.01f, 0.21f, 0.22f, 0.20f, latSegs = 4, lonSegs = 8, r = 0.09f, g = 0.09f, b = 0.10f)
        }.build()
    }

    // 2B. Yellow-Black Mechanicus Industrial Reactor / Pipe Rig (left-edge yellow rig in photo)
    val treePine: MeshGeometry by lazy {
        MeshAccumulator().apply {
            val hazardYellow = 0.78f; val hazardG = 0.61f; val hazardB = 0.15f
            val darkSteel = 0.17f; val midSteel = 0.32f
            // Heavy armored base skid
            addBox(0f, 0.07f, 0f, 0.88f, 0.14f, 0.84f, darkSteel, darkSteel, darkSteel + 0.02f)
            // Main yellow-ochre turbine cylinder & hazard bands
            addCylinder(0f, 0.14f, 0f, 0.32f, 0.30f, 0.54f, 12, hazardYellow, hazardG, hazardB)
            addCylinder(0f, 0.28f, 0f, 0.335f, 0.335f, 0.10f, 12, darkSteel, darkSteel, darkSteel + 0.02f)
            addCylinder(0f, 0.54f, 0f, 0.325f, 0.325f, 0.09f, 12, darkSteel, darkSteel, darkSteel + 0.02f)
            // Steel exhaust pipes & manifold dome
            addCylinder(0f, 0.68f, 0f, 0.25f, 0.14f, 0.20f, 12, midSteel, midSteel + 0.02f, midSteel + 0.04f)
            addCylinder(-0.24f, 0.14f, -0.20f, 0.08f, 0.08f, 0.88f, 8, midSteel, midSteel, midSteel + 0.03f)
            addCylinder(0.24f, 0.14f, 0.20f, 0.08f, 0.08f, 0.78f, 8, hazardYellow * 0.9f, hazardG * 0.9f, hazardB)
        }.build()
    }

    // 2C. Industrial Promethium Fuel Drum Cluster (mid-board industrial barrel stacks)
    val fuelBarrels: MeshGeometry by lazy {
        MeshAccumulator().apply {
            val metalDark = 0.20f; val rustRed = 0.48f; val brassRing = 0.62f
            addBox(0f, 0.04f, 0f, 0.88f, 0.08f, 0.86f, metalDark, metalDark, metalDark + 0.02f)
            // Three clustered tall fuel barrels
            addCylinder(-0.20f, 0.08f, -0.16f, 0.19f, 0.19f, 0.56f, 10, rustRed, 0.18f, 0.14f)
            addCylinder(-0.20f, 0.36f, -0.16f, 0.20f, 0.20f, 0.05f, 10, brassRing, 0.50f, 0.22f)
            addCylinder(0.20f, 0.08f, -0.10f, 0.19f, 0.19f, 0.62f, 10, 0.24f, 0.34f, 0.22f)
            addCylinder(0.20f, 0.38f, -0.10f, 0.20f, 0.20f, 0.05f, 10, metalDark, metalDark, metalDark)
            addCylinder(0.02f, 0.08f, 0.22f, 0.20f, 0.20f, 0.52f, 10, 0.64f, 0.48f, 0.16f)
            addCylinder(0.02f, 0.32f, 0.22f, 0.21f, 0.21f, 0.05f, 10, metalDark, metalDark, metalDark)
        }.build()
    }

    // 3. Gothic Iron Palisade / Broken Parapet Fence (blocking LoS & movement)
    val barricade: MeshGeometry by lazy {
        MeshAccumulator().apply {
            val ironDark = 0.18f; val ironMid = 0.26f; val stoneBase = 0.28f
            addBox(0f, 0.08f, 0f, 0.94f, 0.16f, 0.38f, stoneBase, stoneBase, stoneBase + 0.02f)
            addBox(0f, 0.38f, 0f, 0.90f, 0.44f, 0.20f, ironDark, ironDark, ironDark + 0.03f)
            // Vertical Gothic pillars & spiked finials
            for (px in listOf(-0.36f, -0.12f, 0.12f, 0.36f)) {
                addBox(px, 0.44f, 0f, 0.10f, 0.56f, 0.26f, ironMid, ironMid, ironMid + 0.03f)
                addBox(px, 0.76f, 0f, 0.06f, 0.14f, 0.12f, 0.44f, 0.40f, 0.30f)
            }
            addBox(0f, 0.62f, 0f, 0.86f, 0.06f, 0.14f, 0.36f, 0.36f, 0.38f)
        }.build()
    }

    // 4. Olive-Green Munitorum Armored Shipping Container (bottom-left green containers in photo)
    val armoredContainer: MeshGeometry by lazy {
        MeshAccumulator().apply {
            val oliveR = 0.27f; val oliveG = 0.38f; val oliveB = 0.21f
            val trimR = 0.17f; val trimG = 0.19f; val trimB = 0.18f
            val brassR = 0.66f; val brassG = 0.54f; val brassB = 0.24f
            // Main container hull
            addBox(0f, 0.35f, 0f, 0.92f, 0.68f, 0.78f, oliveR, oliveG, oliveB)
            // Corrugated side ribs
            for (rx in listOf(-0.32f, -0.16f, 0f, 0.16f, 0.32f)) {
                addBox(rx, 0.36f, 0f, 0.07f, 0.60f, 0.84f, oliveR * 1.12f, oliveG * 1.12f, oliveB * 1.12f)
            }
            // Heavy gunmetal end frames & top lock hatch
            addBox(-0.44f, 0.36f, 0f, 0.08f, 0.72f, 0.84f, trimR, trimG, trimB)
            addBox(0.44f, 0.36f, 0f, 0.08f, 0.72f, 0.84f, trimR, trimG, trimB)
            addBox(0f, 0.71f, 0f, 0.78f, 0.05f, 0.60f, oliveR * 0.85f, oliveG * 0.85f, oliveB * 0.85f)
            // Brass Munitorum Aquila/hatch boss
            addCylinder(0f, 0.73f, 0f, 0.14f, 0.12f, 0.05f, 8, brassR, brassG, brassB)
        }.build()
    }

    // 5. Tan / Wooden Munitorum Supply Cargo Crate (top-right crates in photo)
    val cargoCrate: MeshGeometry by lazy {
        MeshAccumulator().apply {
            val woodR = 0.56f; val woodG = 0.42f; val woodB = 0.24f
            val darkTrim = 0.20f
            addBox(0f, 0.30f, 0f, 0.88f, 0.60f, 0.76f, woodR, woodG, woodB)
            // Plank ribs & iron strapping
            for (rx in listOf(-0.28f, 0f, 0.28f)) {
                addBox(rx, 0.31f, 0f, 0.10f, 0.62f, 0.80f, woodR * 0.82f, woodG * 0.82f, woodB * 0.82f)
            }
            addBox(-0.41f, 0.31f, 0f, 0.07f, 0.64f, 0.80f, darkTrim, darkTrim, darkTrim + 0.02f)
            addBox(0.41f, 0.31f, 0f, 0.07f, 0.64f, 0.80f, darkTrim, darkTrim, darkTrim + 0.02f)
            addBox(0f, 0.61f, 0f, 0.72f, 0.04f, 0.58f, woodR * 1.08f, woodG * 1.08f, woodB * 1.08f)
        }.build()
    }

    // 6. Dark Urban Blast Crater (central dark sculpted crater in photo — walkable cover)
    val crater: MeshGeometry by lazy {
        MeshAccumulator().apply {
            addRing(0f, 0.024f, 0f, 0.28f, 0.48f, 14, 0.24f, 0.22f, 0.21f)
            addCylinder(0f, 0.008f, 0f, 0.47f, 0.36f, 0.055f, 14, 0.18f, 0.17f, 0.17f)
            addDisc(0f, 0.015f, 0f, 0.30f, 14, 0.11f, 0.10f, 0.10f)
            addOrientedBox(-0.18f, 0.04f, 0.22f, 0.12f, 0.06f, 0.10f, rotYDeg = 22f, r = 0.26f, g = 0.25f, b = 0.24f)
            addOrientedBox(0.22f, 0.04f, -0.16f, 0.11f, 0.05f, 0.09f, rotYDeg = -34f, r = 0.22f, g = 0.21f, b = 0.21f)
        }.build()
    }

    val objectiveTile: MeshGeometry by lazy {
        MeshAccumulator().apply {
            addCylinder(0f, 0.005f, 0f, 0.47f, 0.43f, 0.06f, 8, 0.14f, 0.12f, 0.14f)
            addRing(0f, 0.07f, 0f, 0.26f, 0.39f, 16, 0.62f, 0.49f, 0.21f)
            addDisc(0f, 0.068f, 0f, 0.25f, 16, 0.72f, 0.16f, 0.14f, EMISSIVE_ALPHA)
        }.build()
    }

    val teleportBeacon: MeshGeometry by lazy {
        MeshAccumulator().apply {
            addCylinder(0f, 0f, 0f, 0.28f, 0.22f, 0.12f, 12, 0.85f, 0.65f, 0.25f)
            addCylinder(0f, 0.12f, 0f, 0.14f, 0.14f, 1.10f, 10, 0.52f, 0.56f, 0.62f)
            addCylinder(0f, 1.22f, 0f, 0.20f, 0.05f, 0.35f, 10, 0.85f, 0.65f, 0.25f)
            addRing(0f, 0.65f, 0f, 0.22f, 0.30f, 16, 0.28f, 0.92f, 1.0f)
            addDisc(0f, 0.65f, 0f, 0.22f, 16, 0.35f, 0.95f, 1.0f, EMISSIVE_ALPHA)
            addRing(0f, 0.015f, 0f, 0.45f, 0.58f, 20, 0.30f, 0.95f, 1.0f)
            addRing(0f, 0.020f, 0f, 0.80f, 0.95f, 24, 0.25f, 0.85f, 1.0f)
        }.build()
    }

    val ammoBolter: MeshGeometry by lazy {
        loadGlbSafe(
            "ammo_bolter.glb",
            "Ammo_Bolter.glb",
            "ammo-bolter.glb"
        ) {
            GlbLoader3D.loadMesh(
                stream = it,
                targetHeight = 0.35f,
                rotateYPlus90 = false,
                rotationYDeg = 0f
            )
        } ?: MeshAccumulator().apply {
            addCylinder(0f, -0.08f, 0f, 0.06f, 0.06f, 0.16f, 8, 0.85f, 0.75f, 0.25f)
        }.build()
    }

    val plasmaAmmo: MeshGeometry by lazy {
        loadGlbSafe(
            "pasma_ammo.glb",
            "Pasma_Ammo.glb",
            "pasma-ammo.glb",
            "plasma_ammo.glb"
        ) {
            GlbLoader3D.loadMesh(
                stream = it,
                targetHeight = 0.35f,
                rotateYPlus90 = false,
                rotationYDeg = 0f
            )
        } ?: MeshAccumulator().apply {
            addCylinder(0f, -0.08f, 0f, 0.07f, 0.07f, 0.16f, 8, 0.35f, 0.88f, 1.0f)
        }.build()
    }

    val missileAmmo: MeshGeometry by lazy {
        loadGlbSafe(
            "missile_ammo.glb",
            "Missile_Ammo.glb",
            "missile-ammo.glb"
        ) {
            GlbLoader3D.loadMesh(
                stream = it,
                targetHeight = 0.46f,
                rotateYPlus90 = false,
                rotationYDeg = 0f
            )
        } ?: MeshAccumulator().apply {
            addCylinder(0f, 0f, 0f, 0.045f, 0.045f, 0.35f, 8, 0.42f, 0.45f, 0.48f)
            addCylinder(0f, 0.35f, 0f, 0.045f, 0.005f, 0.11f, 8, 0.85f, 0.20f, 0.15f)
        }.build()
    }

    val missileFlame: MeshGeometry by lazy {
        MeshAccumulator().apply {
            // Tapered rocket exhaust flame jet extending along -X from nozzle at (0,0,0)
            addOrientedCylinder(0f, 0f, 0f, -0.28f, 0f, 0f, 0.045f, 0.005f, 8, true, true, 1.0f, 0.52f, 0.08f, EMISSIVE_ALPHA)
            // Inner intense white-hot core
            addOrientedCylinder(0f, 0f, 0f, -0.16f, 0f, 0f, 0.026f, 0.002f, 6, true, true, 1.0f, 0.95f, 0.65f, EMISSIVE_ALPHA)
            // Outer heat bloom halo
            addOrientedCylinder(0f, 0f, 0f, -0.38f, 0f, 0f, 0.065f, 0.010f, 8, false, false, 1.0f, 0.25f, 0.02f, 0.55f)
        }.build()
    }

    @Volatile
    private var appAssets: AssetManager? = null

    private val archetypeMeshes = mutableMapOf<Pair<UnitArchetype, String>, MeshGeometry>()
    private val archetypeLodMeshes = mutableMapOf<Pair<UnitArchetype, String>, MeshGeometry>()

    fun init(context: Context) {
        val hadAssets = appAssets != null
        appAssets = context.applicationContext.assets
        if (!hadAssets) {
            synchronized(archetypeMeshes) {
                archetypeMeshes.keys.removeAll { it.first == UnitArchetype.TERMINATOR }
                archetypeMeshes.remove(UnitArchetype.CHAOS_TERMINATOR to "")
                archetypeMeshes.keys.removeAll { it.first == UnitArchetype.CHAOS_LORD }
                archetypeMeshes.keys.removeAll { it.first == UnitArchetype.LEGIONARY }
                archetypeMeshes.keys.removeAll { it.first == UnitArchetype.POSSESSED }
                archetypeMeshes.keys.removeAll { it.first == UnitArchetype.POSSESSED_CHAMPION }
                archetypeMeshes.remove(UnitArchetype.BLADEGUARD to "")
                archetypeMeshes.remove(UnitArchetype.INCURSOR to "")
                archetypeMeshes.remove(UnitArchetype.DREADNOUGHT to "")
                archetypeMeshes.remove(UnitArchetype.BRUTALIS_DREADNOUGHT to "")
                archetypeMeshes.remove(UnitArchetype.CAPTAIN_TITUS to "")
                archetypeMeshes.remove(UnitArchetype.TITUS_BLACKSHIELD to "")
                archetypeMeshes.remove(UnitArchetype.MALUM_CAEDO to "")
                archetypeMeshes.remove(UnitArchetype.INTERCESSOR to "")
                archetypeMeshes.remove(UnitArchetype.ASSAULT_MARINE to "")
                archetypeMeshes.remove(UnitArchetype.ASSAULT_INTERCESSOR to "")
                archetypeMeshes.remove(UnitArchetype.CHAOS_SPAWN to "")
                archetypeMeshes.remove(UnitArchetype.DEATH_COMPANY_ASSAULT_INTERCESSOR to "")
                archetypeMeshes.remove(UnitArchetype.DEATHWATCH_BLACKSHIELD to "")
                archetypeMeshes.remove(UnitArchetype.INNER_CIRCLE_COMPANION to "")
                archetypeMeshes.remove(UnitArchetype.DEVASTATOR_CENTURION to "")
                archetypeMeshes.remove(UnitArchetype.INVADER_ATV to "")
                archetypeMeshes.remove(UnitArchetype.PLAGUEBEARER to "")
                archetypeMeshes.remove(UnitArchetype.CHAOS_BIKER to "")
                archetypeMeshes.remove(UnitArchetype.TERMAGANT to "")
                archetypeMeshes.remove(UnitArchetype.HORMAGAUNT to "")
                archetypeMeshes.remove(UnitArchetype.VON_RYANS_LEAPER to "")
                archetypeMeshes.remove(UnitArchetype.GENESTEALER to "")
                archetypeMeshes.remove(UnitArchetype.BIOVORE to "")
                archetypeMeshes.remove(UnitArchetype.SPORE_MINE to "")
                archetypeMeshes.remove(UnitArchetype.PSYCHOPHAGE to "")
                archetypeMeshes.remove(UnitArchetype.BLOOD_SLAUGHTERER to "")
            }
            synchronized(archetypeLodMeshes) {
                archetypeLodMeshes.clear()
            }
        }
    }

    fun clearUnitMeshCache() {
        synchronized(archetypeMeshes) {
            archetypeMeshes.clear()
        }
        synchronized(archetypeLodMeshes) {
            archetypeLodMeshes.clear()
        }
    }

    fun evictUnitMesh(archetype: UnitArchetype, variant: String = "") {
        val key = archetype to variant
        synchronized(archetypeMeshes) {
            archetypeMeshes.remove(key)
        }
        synchronized(archetypeLodMeshes) {
            archetypeLodMeshes.remove(key)
        }
    }

    private fun openAssetStream(fileName: String): InputStream? {
        runCatching { appAssets?.open(fileName) }.getOrNull()?.let { return it }
        val devPaths = listOf(
            "src/main/assets/$fileName",
            "app/src/main/assets/$fileName",
            "public/assets/$fileName",
            "public/assets/aistudio/$fileName"
        )
        for (path in devPaths) {
            val file = File(path)
            if (file.isFile) {
                return file.inputStream()
            }
        }
        return javaClass.classLoader?.getResourceAsStream(fileName)
    }

    private inline fun loadGlbSafe(
        vararg fileNames: String,
        loader: (InputStream) -> MeshGeometry?
    ): MeshGeometry? {
        var matchedName: String? = null
        var stream: InputStream? = null
        for (name in fileNames) {
            stream = openAssetStream(name)
            if (stream != null) {
                matchedName = name
                break
            }
        }
        if (stream == null) return null
        return try {
            stream.use { loader(it) }
        } catch (_: OutOfMemoryError) {
            System.gc()
            val retryStream = matchedName?.let { openAssetStream(it) } ?: return null
            try {
                retryStream.use { loader(it) }
            } catch (_: OutOfMemoryError) {
                System.gc()
                null
            }
        }
    }

    fun getUnitMesh(archetype: UnitArchetype, variant: String = ""): MeshGeometry =
        synchronized(archetypeMeshes) {
            archetypeMeshes.getOrPut(archetype to variant) {
                if (archetype == UnitArchetype.TERMINATOR &&
                    (variant.equals("CLAWS", ignoreCase = true) ||
                        variant.equals(com.example.model.TerminatorWeaponChoice.LIGHTNING_CLAWS.name, ignoreCase = true))
                ) {
                    loadGlbSafe(
                        "assault_terminator_lightning_claw.glb",
                        "Assault_Terminator_Lightning_Claw.glb"
                    ) {
                        GlbLoader3D.loadMesh(
                            stream = it,
                            targetHeight = 0.923f,
                            rotateYPlus90 = true,
                            rotationYDeg = 90f
                        )
                    } ?: UnitMeshSculptor3D.build(archetype, variant)
                } else if (archetype == UnitArchetype.TERMINATOR) {
                    loadGlbSafe("assault_terminatorH_S.glb") { stream ->
                        GlbLoader3D.loadMesh(
                            stream = stream,
                            targetHeight = 0.923f,
                            rotateYPlus90 = true,
                            rotationYDeg = 90f
                        )
                    } ?: UnitMeshSculptor3D.build(archetype, variant)
                } else if (archetype == UnitArchetype.INVADER_ATV) {
                    loadGlbSafe(
                        "invaderatvs.glb",
                        "InvaderATVs.glb",
                        "invader_atvs.glb"
                    ) { stream ->
                        GlbLoader3D.loadMesh(
                            stream = stream,
                            targetHeight = 0.95f,
                            rotateYPlus90 = true,
                            rotationYDeg = 90f
                        )
                    } ?: UnitMeshSculptor3D.build(archetype, variant)
                } else if (archetype == UnitArchetype.DEVASTATOR_CENTURION) {
                    loadGlbSafe(
                        "devastator_centurion_heavybolter_boltrifle.glb",
                        "Devastator_Centurion_Heavybolter_Boltrifle.glb",
                        "devastator_centurion.glb"
                    ) { stream ->
                        GlbLoader3D.loadMesh(
                            stream = stream,
                            targetHeight = 0.98f,
                            rotateYPlus90 = true,
                            rotationYDeg = 90f
                        )
                    } ?: UnitMeshSculptor3D.build(archetype, variant)
                } else if (archetype == UnitArchetype.BLADEGUARD) {
                    loadGlbSafe(
                        "blade_guard.glb",
                        "Bladeguard.glb",
                        "bladeguard.glb",
                        "blade-guard.glb"
                    ) {
                        GlbLoader3D.loadMesh(
                            stream = it,
                            targetHeight = 1.015f,
                            rotateYPlus90 = false,
                            rotationYDeg = 0f
                        )
                    } ?: UnitMeshSculptor3D.build(archetype, variant)
                } else if (archetype == UnitArchetype.INCURSOR) {
                    loadGlbSafe(
                        "incursor_squad.glb",
                        "incursor.glb",
                        "Incursor.glb"
                    ) {
                        GlbLoader3D.loadMesh(
                            stream = it,
                            targetHeight = 0.818f,
                            rotateYPlus90 = false,
                            rotationYDeg = 0f
                        )
                    } ?: UnitMeshSculptor3D.build(archetype, variant)
                } else if (archetype == UnitArchetype.DREADNOUGHT) {
                    loadGlbSafe(
                        "redemptor_dreadnought.glb",
                        "Redemptor.Dreadnought.glb"
                    ) {
                        GlbLoader3D.loadMesh(
                            stream = it,
                            targetHeight = 1.12f,
                            rotateYPlus90 = true,
                            rotationYDeg = 90f
                        )
                    } ?: UnitMeshSculptor3D.build(archetype, variant)
                } else if (archetype == UnitArchetype.BRUTALIS_DREADNOUGHT) {
                    loadGlbSafe(
                        "brutalis_dreadnought.glb",
                        "Brutalis_Dreadnought.glb"
                    ) {
                        GlbLoader3D.loadMesh(
                            stream = it,
                            targetHeight = 1.05f,
                            rotateYPlus90 = false,
                            rotationYDeg = 0f
                        )
                    } ?: UnitMeshSculptor3D.build(archetype, variant)
                } else if (archetype == UnitArchetype.MALUM_CAEDO) {
                    loadGlbSafe(
                        "malum_caedo_with_powersword-chainsword.glb",
                        "Malum_Caedo_with_powersword-chainsword.glb",
                        "malum_caedo.glb"
                    ) {
                        GlbLoader3D.loadMesh(
                            stream = it,
                            targetHeight = 1.02f,
                            rotateYPlus90 = false,
                            rotationYDeg = 0f
                        )
                    } ?: UnitMeshSculptor3D.build(UnitArchetype.CAPTAIN, variant)
                } else if (archetype == UnitArchetype.CAPTAIN_TITUS) {
                    loadGlbSafe(
                        "captain_titus.glb",
                        "Captain_Titus.glb"
                    ) {
                        GlbLoader3D.loadMesh(
                            stream = it,
                            targetHeight = 1.02f,
                            rotateYPlus90 = false,
                            rotationYDeg = 0f
                        )
                    } ?: UnitMeshSculptor3D.build(archetype, variant)
                } else if (archetype == UnitArchetype.TITUS_BLACKSHIELD) {
                    loadGlbSafe(
                        "titus_blackshied.glb",
                        "titus_blackshield.glb",
                        "Titus_Blackshield.glb"
                    ) {
                        GlbLoader3D.loadMesh(
                            stream = it,
                            targetHeight = 1.02f,
                            rotateYPlus90 = true,
                            rotationYDeg = 90f
                        )
                    } ?: UnitMeshSculptor3D.build(archetype, variant)
                } else if (archetype == UnitArchetype.CHAOS_TERMINATOR) {
                    loadGlbSafe(
                        "chaos_terminator.glb",
                        "Chaos_Terminator.glb"
                    ) {
                        GlbLoader3D.loadMesh(
                            stream = it,
                            targetHeight = 0.98f,
                            rotateYPlus90 = false,
                            rotationYDeg = 0f
                        )
                    } ?: UnitMeshSculptor3D.build(UnitArchetype.CHAOS_TERMINATOR, variant)
                } else if (archetype == UnitArchetype.DEATH_COMPANY_ASSAULT_INTERCESSOR) {
                    loadGlbSafe(
                        "death_companyassault_Intercessor.glb",
                        "death_company_assault_intercessor.glb",
                        "Death_Company_Assault_Intercessor.glb"
                    ) {
                        GlbLoader3D.loadMesh(
                            stream = it,
                            targetHeight = 0.85f,
                            rotateYPlus90 = false,
                            rotationYDeg = 0f
                        )
                    } ?: UnitMeshSculptor3D.build(archetype, variant)
                } else if (archetype == UnitArchetype.DEATHWATCH_BLACKSHIELD) {
                    loadGlbSafe(
                        "deathwatch_.blackshields.glb",
                        "deathwatch_blackshields.glb",
                        "deathwatch_blackshield.glb",
                        "Deathwatch_Blackshield.glb"
                    ) {
                        GlbLoader3D.loadMesh(
                            stream = it,
                            targetHeight = 0.85f,
                            rotateYPlus90 = true,
                            rotationYDeg = 90f
                        )
                    } ?: UnitMeshSculptor3D.build(archetype, variant)
                } else if (archetype == UnitArchetype.INNER_CIRCLE_COMPANION) {
                    loadGlbSafe(
                        "inner_circle_companion.glb",
                        "Inner_Circle_Companion.glb"
                    ) {
                        GlbLoader3D.loadMesh(
                            stream = it,
                            targetHeight = 0.88f,
                            rotateYPlus90 = true,
                            rotationYDeg = 90f
                        )
                    } ?: UnitMeshSculptor3D.build(archetype, variant)
                } else if (archetype == UnitArchetype.ASSAULT_MARINE || archetype == UnitArchetype.ASSAULT_INTERCESSOR) {
                    loadGlbSafe(
                        "assaultintercessors.glb",
                        "assault_intercessors.glb",
                        "Assault_Intercessors.glb"
                    ) {
                        GlbLoader3D.loadMesh(
                            stream = it,
                            targetHeight = 0.85f,
                            rotateYPlus90 = true,
                            rotationYDeg = 90f
                        )
                    } ?: UnitMeshSculptor3D.build(archetype, variant)
                } else if (archetype == UnitArchetype.CHAOS_LORD &&
                    variant.equals(com.example.model.ChaosLordWeaponChoice.ACCURSED_FIST.name, ignoreCase = true)
                ) {
                    loadGlbSafe(
                        "chaos_lord_accursedweapon_power_fist.glb",
                        "chaos_lord_accursed_power_fist.glb"
                    ) {
                        GlbLoader3D.loadMesh(
                            stream = it,
                            targetHeight = 1.08f,
                            rotateYPlus90 = true,
                            rotationYDeg = 90f
                        )
                    } ?: UnitMeshSculptor3D.build(archetype, variant)
                } else if (archetype == UnitArchetype.LEGIONARY &&
                    variant.equals(com.example.model.LegionaryWeaponChoice.CHAINSWORD.name, ignoreCase = true)
                ) {
                    loadGlbSafe(
                        "legionaries_chainsword.glb",
                        "Legionaries_Chainsword.glb",
                        "Legionaries_chainsword.glb",
                        "legionaries_Chainsword.glb"
                    ) {
                        GlbLoader3D.loadMesh(
                            stream = it,
                            targetHeight = 0.85f,
                            rotateYPlus90 = true,
                            rotationYDeg = 90f
                        )
                    } ?: UnitMeshSculptor3D.build(archetype, variant)
                } else if (archetype == UnitArchetype.LEGIONARY) {
                    loadGlbSafe(
                        "legionaries_boltgun.glb",
                        "Legionaries_Boltgun.glb",
                        "Legionaries_boltgun.glb",
                        "legionaries_Boltgun.glb"
                    ) {
                        GlbLoader3D.loadMesh(
                            stream = it,
                            targetHeight = 0.85f,
                            rotateYPlus90 = true,
                            rotationYDeg = 90f
                        )
                    } ?: UnitMeshSculptor3D.build(archetype, variant)
                } else if (archetype == UnitArchetype.INTERCESSOR) {
                    loadGlbSafe(
                        "intercessors.glb",
                        "Intercessors.glb"
                    ) {
                        GlbLoader3D.loadMesh(
                            stream = it,
                            targetHeight = 0.85f,
                            rotateYPlus90 = true,
                            rotationYDeg = 90f
                        )
                    } ?: UnitMeshSculptor3D.build(archetype, variant)
                } else if (archetype == UnitArchetype.CHAOS_SPAWN) {
                    loadGlbSafe(
                        "chaos_spawn.glb",
                        "Chaos_Spawn.glb"
                    ) {
                        GlbLoader3D.loadMesh(
                            stream = it,
                            targetHeight = 0.92f,
                            rotateYPlus90 = true,
                            rotationYDeg = 90f
                        )
                    } ?: UnitMeshSculptor3D.build(archetype, variant)
                } else if (archetype == UnitArchetype.POSSESSED) {
                    loadGlbSafe(
                        "Possessed.glb",
                        "possessed.glb"
                    ) {
                        GlbLoader3D.loadMesh(
                            stream = it,
                            targetHeight = 0.96f,
                            rotateYPlus90 = true,
                            rotationYDeg = 90f
                        )
                    } ?: UnitMeshSculptor3D.build(archetype, variant)
                } else if (archetype == UnitArchetype.POSSESSED_CHAMPION) {
                    loadGlbSafe(
                        "Possessed_Champion.glb",
                        "possessed_champion.glb"
                    ) {
                        GlbLoader3D.loadMesh(
                            stream = it,
                            targetHeight = 1.00f,
                            rotateYPlus90 = true,
                            rotationYDeg = 90f
                        )
                    } ?: UnitMeshSculptor3D.build(archetype, variant)
                } else if (archetype == UnitArchetype.PLAGUEBEARER) {
                    loadGlbSafe(
                        "plaguebearers.glb",
                        "Plaguebearers.glb",
                        "plaguebearer.glb"
                    ) {
                        GlbLoader3D.loadMesh(
                            stream = it,
                            targetHeight = 0.85f,
                            rotateYPlus90 = true,
                            rotationYDeg = 90f
                        )
                    } ?: UnitMeshSculptor3D.build(archetype, variant)
                } else if (archetype == UnitArchetype.CHAOS_BIKER) {
                    loadGlbSafe(
                        "Chaos.Bikers.glb",
                        "chaos_bikers.glb",
                        "ChaosBikers.glb"
                    ) {
                        GlbLoader3D.loadMesh(
                            stream = it,
                            targetHeight = 0.90f,
                            rotateYPlus90 = false,
                            rotationYDeg = 180f
                        )
                    } ?: UnitMeshSculptor3D.build(archetype, variant)
                } else if (archetype == UnitArchetype.TERMAGANT) {
                    loadGlbSafe(
                        "Termagants.glb",
                        "termagants.glb",
                        "Termagant.glb"
                    ) {
                        GlbLoader3D.loadMesh(
                            stream = it,
                            targetHeight = 0.65f,
                            rotateYPlus90 = true,
                            rotationYDeg = 90f
                        )
                    } ?: UnitMeshSculptor3D.build(archetype, variant)
                } else if (archetype == UnitArchetype.HORMAGAUNT) {
                    loadGlbSafe(
                        "Hormagaunts.glb",
                        "hormagaunts.glb",
                        "Hormagaunt.glb"
                    ) {
                        GlbLoader3D.loadMesh(
                            stream = it,
                            targetHeight = 0.75f,
                            rotateYPlus90 = true,
                            rotationYDeg = 90f
                        )
                    } ?: UnitMeshSculptor3D.build(archetype, variant)
                } else if (archetype == UnitArchetype.VON_RYANS_LEAPER) {
                    loadGlbSafe(
                        "Von.Ryan.s.Leaper.glb",
                        "von_ryans_leaper.glb",
                        "VonRyanLeaper.glb"
                    ) {
                        GlbLoader3D.loadMesh(
                            stream = it,
                            targetHeight = 0.95f,
                            rotateYPlus90 = true,
                            rotationYDeg = 90f
                        )
                    } ?: UnitMeshSculptor3D.build(archetype, variant)
                } else if (archetype == UnitArchetype.GENESTEALER) {
                    loadGlbSafe(
                        "Genestealers.glb",
                        "genestealers.glb",
                        "Genestealer.glb"
                    ) {
                        GlbLoader3D.loadMesh(
                            stream = it,
                            targetHeight = 0.85f,
                            rotateYPlus90 = true,
                            rotationYDeg = 90f
                        )
                    } ?: UnitMeshSculptor3D.build(archetype, variant)
                } else if (archetype == UnitArchetype.BIOVORE) {
                    loadGlbSafe(
                        "Biovore.glb",
                        "biovore.glb",
                        "biovores.glb"
                    ) {
                        GlbLoader3D.loadMesh(
                            stream = it,
                            targetHeight = 1.05f,
                            rotateYPlus90 = true,
                            rotationYDeg = 90f
                        )
                    } ?: UnitMeshSculptor3D.build(archetype, variant)
                } else if (archetype == UnitArchetype.SPORE_MINE) {
                    loadGlbSafe(
                        "spore.mine.glb",
                        "spore_mine.glb",
                        "SporeMine.glb"
                    ) {
                        GlbLoader3D.loadMesh(
                            stream = it,
                            targetHeight = 0.72f,
                            rotateYPlus90 = true,
                            rotationYDeg = 90f
                        )
                    } ?: UnitMeshSculptor3D.build(archetype, variant)
                } else if (archetype == UnitArchetype.PSYCHOPHAGE) {
                    loadGlbSafe(
                        "psychophage.glb",
                        "Psychophage.glb",
                        "psychophage.glb"
                    ) {
                        GlbLoader3D.loadMesh(
                            stream = it,
                            targetHeight = 1.25f,
                            rotateYPlus90 = false,
                            rotationYDeg = 270f
                        )
                    } ?: UnitMeshSculptor3D.build(archetype, variant)
                } else if (archetype == UnitArchetype.BLOOD_SLAUGHTERER) {
                    loadGlbSafe(
                        "Blood.Slaughterer.glb",
                        "blood_slaughterer.glb",
                        "BloodSlaughterer.glb"
                    ) {
                        GlbLoader3D.loadMesh(
                            stream = it,
                            targetHeight = 1.06f,
                            rotateYPlus90 = true,
                            rotationYDeg = 90f,
                            maxTriangles = 110_000
                        )
                    } ?: UnitMeshSculptor3D.build(archetype, variant)
                } else {
                    UnitMeshSculptor3D.build(archetype, variant)
                }
            }
        }

    fun getUnitLodMesh(archetype: UnitArchetype, variant: String = ""): MeshGeometry =
        synchronized(archetypeLodMeshes) {
            archetypeLodMeshes.getOrPut(archetype to variant) {
                UnitMeshSculptor3D.build(archetype, variant)
            }
        }

    fun buildStaticMapBatches(map: SectorMap): Pair<MeshGeometry, MeshGeometry> {
        val floor = MeshAccumulator()
        val w = map.rows.firstOrNull()?.size ?: MapGenerator.GRID_W
        val h = map.rows.size

        // Heavy dark tabletop board base & trim
        floor.addBox(
            cx = w / 2f - 0.5f,
            cy = -0.24f,
            cz = h / 2f - 0.5f,
            sx = w + 0.72f,
            sy = 0.48f,
            sz = h + 0.72f,
            r = 0.16f,
            g = 0.16f,
            b = 0.17f
        )
        floor.addBox(w / 2f - 0.5f, 0.004f, -0.78f, w + 0.62f, 0.03f, 0.08f, 0.28f, 0.27f, 0.25f)
        floor.addBox(w / 2f - 0.5f, 0.004f, h - 0.22f, w + 0.62f, 0.03f, 0.08f, 0.28f, 0.27f, 0.25f)
        floor.addBox(-0.78f, 0.004f, h / 2f - 0.5f, 0.08f, 0.03f, h + 0.62f, 0.28f, 0.27f, 0.25f)
        floor.addBox(w - 0.22f, 0.004f, h / 2f - 0.5f, 0.08f, 0.03f, h + 0.62f, 0.28f, 0.27f, 0.25f)

        // Modular tabletop panel seams (every 12 tiles in X, 16 tiles in Z like physical board tiles)
        var seamX = 11.5f
        while (seamX < w - 1) {
            floor.addBox(seamX, 0.005f, h / 2f - 0.5f, 0.045f, 0.008f, h.toFloat(), 0.14f, 0.13f, 0.13f)
            seamX += 12f
        }
        var seamZ = 15.5f
        while (seamZ < h - 1) {
            floor.addBox(w / 2f - 0.5f, 0.005f, seamZ, w.toFloat(), 0.008f, 0.045f, 0.14f, 0.13f, 0.13f)
            seamZ += 16f
        }

        val obstacles = MeshAccumulator()
        val rows = map.rows
        for (gy in 0 until h) {
            for (gx in 0 until w) {
                val terrain = rows[gy][gx]
                val checker = (gx + gy) % 2 == 0
                val dirt = MapGenerator.isDirtPatch(gx, gy)
                val r: Float
                val g: Float
                val b: Float
                if (terrain == TerrainType.OBJECTIVE) {
                    r = 0.24f; g = 0.46f; b = 0.50f
                } else if (terrain == TerrainType.CRATER) {
                    r = 0.28f; g = 0.25f; b = 0.23f
                } else if (dirt) {
                    r = if (checker) 0.42f else 0.38f
                    g = if (checker) 0.31f else 0.28f
                    b = if (checker) 0.21f else 0.19f
                } else {
                    r = if (checker) 0.54f else 0.50f
                    g = if (checker) 0.54f else 0.50f
                    b = if (checker) 0.53f else 0.49f
                }
                floor.addMeshTranslated(tileQuad, gx.toFloat(), 0f, gy.toFloat(), tintR = r, tintG = g, tintB = b)

                when (terrain) {
                    TerrainType.RUIN_WALL -> {
                        val hasRight = gx + 1 < w && rows[gy][gx + 1] == TerrainType.RUIN_WALL
                        val hasLeft = gx - 1 >= 0 && rows[gy][gx - 1] == TerrainType.RUIN_WALL
                        val hasUp = gy - 1 >= 0 && rows[gy - 1][gx] == TerrainType.RUIN_WALL
                        val hasDown = gy + 1 < h && rows[gy + 1][gx] == TerrainType.RUIN_WALL
                        val rotDeg = when {
                            (hasUp || hasDown) && !(hasLeft || hasRight) -> 90f
                            gx > w / 2 -> 180f
                            else -> 0f
                        }
                        obstacles.addMeshTranslated(shadowDisc, gx - 0.10f, 0f, gy - 0.08f, sx = 1.48f, sz = 1.48f)
                        obstacles.addMeshRotatedY(rockBoulder, gx.toFloat(), 0f, gy.toFloat(), rotDeg)
                    }
                    TerrainType.PILLAR -> {
                        obstacles.addMeshTranslated(shadowDisc, gx - 0.10f, 0f, gy - 0.08f, sx = 1.38f, sz = 1.38f)
                        when {
                            (gy < h / 4 && gx < w * 5 / 18) || (gy >= h - h / 5 && gx >= w - w * 2 / 9) ->
                                obstacles.addMeshTranslated(smokeWreckage, gx.toFloat(), 0f, gy.toFloat())
                            gx in (w * 5 / 18)..(w * 13 / 18) || gy == (h * 3 / 8) ->
                                obstacles.addMeshTranslated(fuelBarrels, gx.toFloat(), 0f, gy.toFloat())
                            else ->
                                obstacles.addMeshTranslated(treePine, gx.toFloat(), 0f, gy.toFloat())
                        }
                    }
                    TerrainType.BARRICADE -> {
                        val hasVert = (gy - 1 >= 0 && rows[gy - 1][gx] == TerrainType.BARRICADE) ||
                            (gy + 1 < h && rows[gy + 1][gx] == TerrainType.BARRICADE)
                        val rotDeg = if (hasVert) 90f else if (gy > h * 9 / 16) 28f else 0f
                        obstacles.addMeshTranslated(shadowDisc, gx - 0.08f, 0f, gy - 0.06f, sx = 1.24f, sz = 1.12f)
                        obstacles.addMeshRotatedY(barricade, gx.toFloat(), 0f, gy.toFloat(), rotDeg)
                    }
                    TerrainType.CONTAINER -> {
                        val isVertical = (gy - 1 >= 0 && rows[gy - 1][gx] == TerrainType.CONTAINER) ||
                            (gy + 1 < h && rows[gy + 1][gx] == TerrainType.CONTAINER)
                        val rotDeg = if (isVertical) 90f else 0f
                        obstacles.addMeshTranslated(shadowDisc, gx - 0.10f, 0f, gy - 0.08f, sx = 1.42f, sz = 1.38f)
                        obstacles.addMeshRotatedY(armoredContainer, gx.toFloat(), 0f, gy.toFloat(), rotDeg)
                    }
                    TerrainType.CRATE -> {
                        obstacles.addMeshTranslated(shadowDisc, gx - 0.08f, 0f, gy - 0.07f, sx = 1.34f, sz = 1.30f)
                        obstacles.addMeshRotatedY(cargoCrate, gx.toFloat(), 0f, gy.toFloat(), if (gy > h / 8) 15f else 0f)
                    }
                    TerrainType.CRATER -> {
                        obstacles.addMeshTranslated(crater, gx.toFloat(), 0f, gy.toFloat())
                    }
                    TerrainType.OBJECTIVE -> {
                        obstacles.addMeshTranslated(objectiveTile, gx.toFloat(), 0f, gy.toFloat())
                    }
                    TerrainType.OPEN -> Unit
                }
            }
        }
        return floor.build() to obstacles.build()
    }
}
