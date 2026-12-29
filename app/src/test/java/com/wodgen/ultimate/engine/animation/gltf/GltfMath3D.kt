package com.wodgen.ultimate.engine.animation.gltf

import com.wodgen.ultimate.engine.animation.MutableVec3
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure-Kotlin 3D linear algebra helpers for glTF 2.0 export and FK parity verification.
 * glTF 2.0 native right-handed coordinates: +Y up, +Z forward, +X athlete's left.
 */
internal data class Vec3f(val x: Float = 0f, val y: Float = 0f, val z: Float = 0f) {
    operator fun plus(o: Vec3f) = Vec3f(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3f) = Vec3f(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Float) = Vec3f(x * s, y * s, z * s)
    operator fun unaryMinus() = Vec3f(-x, -y, -z)

    fun dot(o: Vec3f): Float = x * o.x + y * o.y + z * o.z

    fun cross(o: Vec3f): Vec3f = Vec3f(
        y * o.z - z * o.y,
        z * o.x - x * o.z,
        x * o.y - y * o.x
    )

    fun length(): Float = sqrt(x * x + y * y + z * z)

    fun normalized(fallback: Vec3f = Vec3f(0f, 1f, 0f)): Vec3f {
        val len = length()
        return if (len > 1e-6f) Vec3f(x / len, y / len, z / len) else fallback
    }

    fun distTo(o: Vec3f): Float = (this - o).length()

    fun toVec3Data(): Vec3Data = Vec3Data(x, y, z)
}

internal fun Vec3Data.toVec3f(): Vec3f = Vec3f(x, y, z)

/** One-time conversion from legacy (+X fwd, +Y up, +Z right) to glTF (+Z fwd, +Y up, +X left). */
internal fun legacyToGltf(x: Float, y: Float, z: Float): Vec3f = Vec3f(-z, y, x)

internal fun legacyToGltf(v: MutableVec3): Vec3f = Vec3f(-v.z, v.y, v.x)

/** Inverse conversion from glTF (+Z fwd, +Y up, +X left) back to legacy (+X fwd, +Y up, +Z right). */
internal fun gltfToLegacy(v: Vec3f): Vec3f = Vec3f(v.z, v.y, -v.x)

/**
 * Unit quaternion in glTF `[x, y, z, w]` order.
 */
internal data class Quat(
    val x: Float = 0f,
    val y: Float = 0f,
    val z: Float = 0f,
    val w: Float = 1f
) {
    fun normalized(): Quat {
        val len = sqrt(x * x + y * y + z * z + w * w)
        return if (len > 1e-7f) Quat(x / len, y / len, z / len, w / len) else IDENTITY
    }

    fun conjugate(): Quat = Quat(-x, -y, -z, w)

    operator fun times(o: Quat): Quat = Quat(
        x = w * o.x + x * o.w + y * o.z - z * o.y,
        y = w * o.y - x * o.z + y * o.w + z * o.x,
        z = w * o.z + x * o.y - y * o.x + z * o.w,
        w = w * o.w - x * o.x - y * o.y - z * o.z
    )

    fun rotate(v: Vec3f): Vec3f {
        // v' = v + 2 * cross(q.xyz, cross(q.xyz, v) + q.w * v)
        val qv = Vec3f(x, y, z)
        val t = qv.cross(v) * 2f
        return v + t * w + qv.cross(t)
    }

    fun dot(o: Quat): Float = x * o.x + y * o.y + z * o.z + w * o.w

    fun ensureHemisphere(prev: Quat): Quat =
        if (this.dot(prev) < 0f) Quat(-x, -y, -z, -w) else this

    fun angleToRad(o: Quat): Float {
        val d = abs(this.dot(o)).coerceIn(0f, 1f)
        return 2f * acos(d)
    }

    companion object {
        val IDENTITY = Quat(0f, 0f, 0f, 1f)

        fun fromAxisAngle(axis: Vec3f, angleRad: Float): Quat {
            val n = axis.normalized()
            val half = angleRad * 0.5f
            val s = sin(half)
            return Quat(n.x * s, n.y * s, n.z * s, cos(half)).normalized()
        }

        /**
         * Builds a unit quaternion from an orthonormal 3x3 rotation matrix whose columns are
         * (colX, colY, colZ) in right-handed coordinates.
         */
        fun fromBasisColumns(colX: Vec3f, colY: Vec3f, colZ: Vec3f): Quat {
            val m00 = colX.x; val m01 = colY.x; val m02 = colZ.x
            val m10 = colX.y; val m11 = colY.y; val m12 = colZ.y
            val m20 = colX.z; val m21 = colY.z; val m22 = colZ.z
            val trace = m00 + m11 + m22
            val q = if (trace > 0f) {
                val s = sqrt(trace + 1f) * 2f
                Quat(
                    x = (m21 - m12) / s,
                    y = (m02 - m20) / s,
                    z = (m10 - m01) / s,
                    w = 0.25f * s
                )
            } else if (m00 > m11 && m00 > m22) {
                val s = sqrt(1f + m00 - m11 - m22) * 2f
                Quat(
                    x = 0.25f * s,
                    y = (m01 + m10) / s,
                    z = (m02 + m20) / s,
                    w = (m21 - m12) / s
                )
            } else if (m11 > m22) {
                val s = sqrt(1f + m11 - m00 - m22) * 2f
                Quat(
                    x = (m01 + m10) / s,
                    y = 0.25f * s,
                    z = (m12 + m21) / s,
                    w = (m02 - m20) / s
                )
            } else {
                val s = sqrt(1f + m22 - m00 - m11) * 2f
                Quat(
                    x = (m02 + m20) / s,
                    y = (m12 + m21) / s,
                    z = 0.25f * s,
                    w = (m10 - m01) / s
                )
            }
            return q.normalized()
        }

        /**
         * Computes the exact world rotation mapping orthonormal basis `(uRest, vRest)` to `(uTgt, vTgt)`,
         * where `u` is the primary bone axis and `v` is the secondary anatomical reference vector.
         */
        fun rotationFromTwoAxes(
            uRest: Vec3f,
            vRestHint: Vec3f,
            uTgt: Vec3f,
            vTgtHint: Vec3f
        ): Quat {
            val (r0, r1, r2) = buildOrthonormalFrame(uRest, vRestHint)
            val (t0, t1, t2) = buildOrthonormalFrame(uTgt, vTgtHint)
            // R = M_tgt * M_rest^T
            val colX = Vec3f(
                t0.x * r0.x + t1.x * r1.x + t2.x * r2.x,
                t0.y * r0.x + t1.y * r1.x + t2.y * r2.x,
                t0.z * r0.x + t1.z * r1.x + t2.z * r2.x
            )
            val colY = Vec3f(
                t0.x * r0.y + t1.x * r1.y + t2.x * r2.y,
                t0.y * r0.y + t1.y * r1.y + t2.y * r2.y,
                t0.z * r0.y + t1.z * r1.y + t2.z * r2.y
            )
            val colZ = Vec3f(
                t0.x * r0.z + t1.x * r1.z + t2.x * r2.z,
                t0.y * r0.z + t1.y * r1.z + t2.y * r2.z,
                t0.z * r0.z + t1.z * r1.z + t2.z * r2.z
            )
            return fromBasisColumns(colX, colY, colZ)
        }

        fun slerp(a: Quat, bRaw: Quat, u: Float): Quat {
            var b = bRaw
            var dot = a.dot(b)
            if (dot < 0f) {
                b = Quat(-b.x, -b.y, -b.z, -b.w)
                dot = -dot
            }
            if (dot > 0.9995f) {
                return Quat(
                    a.x + (b.x - a.x) * u,
                    a.y + (b.y - a.y) * u,
                    a.z + (b.z - a.z) * u,
                    a.w + (b.w - a.w) * u
                ).normalized()
            }
            val theta0 = acos(dot.coerceIn(-1f, 1f))
            val theta = theta0 * u
            val sinTheta = sin(theta)
            val sinTheta0 = sin(theta0)
            val s0 = cos(theta) - dot * sinTheta / sinTheta0
            val s1 = sinTheta / sinTheta0
            return Quat(
                a.x * s0 + b.x * s1,
                a.y * s0 + b.y * s1,
                a.z * s0 + b.z * s1,
                a.w * s0 + b.w * s1
            ).normalized()
        }

        private fun buildOrthonormalFrame(uRaw: Vec3f, vHint: Vec3f): Triple<Vec3f, Vec3f, Vec3f> {
            val u = uRaw.normalized(Vec3f(0f, 1f, 0f))
            var vProj = vHint - u * vHint.dot(u)
            if (vProj.length() < 1e-4f) {
                val alt = if (abs(u.y) < 0.9f) Vec3f(0f, 1f, 0f) else Vec3f(1f, 0f, 0f)
                vProj = alt - u * alt.dot(u)
            }
            val v = vProj.normalized()
            val w = u.cross(v).normalized()
            return Triple(u, v, w)
        }
    }
}

internal fun lerpVec3(a: Vec3f, b: Vec3f, u: Float): Vec3f = Vec3f(
    a.x + (b.x - a.x) * u,
    a.y + (b.y - a.y) * u,
    a.z + (b.z - a.z) * u
)

/** Column-major 4x4 translation matrix for inverse bind matrices (`T(-worldRest)`). */
internal fun translationMat4ColumnMajor(tx: Float, ty: Float, tz: Float): FloatArray = floatArrayOf(
    1f, 0f, 0f, 0f,
    0f, 1f, 0f, 0f,
    0f, 0f, 1f, 0f,
    tx, ty, tz, 1f
)

/** Evaluates world rest positions for all 21 canonical deforming bones from [CanonicalRigNames.REST_LOCAL_OFFSETS]. */
internal fun computeCanonicalRestWorldPositions(): Map<String, Vec3f> {
    val world = LinkedHashMap<String, Vec3f>(CanonicalRigNames.DEFORMING_BONES.size)
    for (bone in CanonicalRigNames.DEFORMING_BONES) {
        val parent = CanonicalRigNames.BONE_PARENTS[bone]!!
        val parentPos = if (parent == CanonicalRigNames.RIG_ROOT) Vec3f() else world[parent]!!
        val offset = CanonicalRigNames.REST_LOCAL_OFFSETS[bone]!!.toVec3f()
        world[bone] = parentPos + offset
    }
    return world
}

internal fun hypot3(x: Float, y: Float, z: Float): Float = hypot(hypot(x, y), z)
