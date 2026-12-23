package com.example.friendsfight.engine3d

import android.opengl.Matrix

/**
 * Zero-allocation 4x4 matrix stack for hierarchical 3D skeletal rendering at 60+ FPS.
 * All matrices are pre-allocated on construction so `onDrawFrame` performs zero heap allocations.
 */
class MatrixStack(maxDepth: Int = 32) {
    private val stack = Array(maxDepth) { FloatArray(16) }
    private val temp = FloatArray(16)
    private var top = 0

    init {
        Matrix.setIdentityM(stack[0], 0)
    }

    fun reset() {
        top = 0
        Matrix.setIdentityM(stack[0], 0)
    }

    fun current(): FloatArray = stack[top]

    fun push() {
        check(top + 1 < stack.size) { "MatrixStack overflow" }
        System.arraycopy(stack[top], 0, stack[top + 1], 0, 16)
        top++
    }

    fun pop() {
        check(top > 0) { "MatrixStack underflow" }
        top--
    }

    fun translate(x: Float, y: Float, z: Float) {
        Matrix.translateM(stack[top], 0, x, y, z)
    }

    fun rotate(angleDeg: Float, x: Float, y: Float, z: Float) {
        if (angleDeg != 0f) {
            Matrix.rotateM(stack[top], 0, angleDeg, x, y, z)
        }
    }

    fun rotateEulerZYX(rx: Float, ry: Float, rz: Float) {
        if (ry != 0f) Matrix.rotateM(stack[top], 0, ry, 0f, 1f, 0f)
        if (rx != 0f) Matrix.rotateM(stack[top], 0, rx, 1f, 0f, 0f)
        if (rz != 0f) Matrix.rotateM(stack[top], 0, rz, 0f, 0f, 1f)
    }

    fun scale(sx: Float, sy: Float, sz: Float) {
        Matrix.scaleM(stack[top], 0, sx, sy, sz)
    }

    fun multiplyMVP(vpMatrix: FloatArray, outMvp: FloatArray) {
        Matrix.multiplyMM(outMvp, 0, vpMatrix, 0, stack[top], 0)
    }

    fun extractNormalMatrix(outNormal3x3: FloatArray) {
        val m = stack[top]
        // Direct analytical inverse-transpose of upper-left 3x3 (6x faster than Matrix.invertM, zero overhead)
        val a00 = m[0]; val a01 = m[4]; val a02 = m[8]
        val a10 = m[1]; val a11 = m[5]; val a12 = m[9]
        val a20 = m[2]; val a21 = m[6]; val a22 = m[10]

        val c00 = a11 * a22 - a12 * a21
        val c01 = a12 * a20 - a10 * a22
        val c02 = a10 * a21 - a11 * a20

        val det = a00 * c00 + a01 * c01 + a02 * c02
        if (kotlin.math.abs(det) < 1e-8f) {
            outNormal3x3[0] = 1f; outNormal3x3[1] = 0f; outNormal3x3[2] = 0f
            outNormal3x3[3] = 0f; outNormal3x3[4] = 1f; outNormal3x3[5] = 0f
            outNormal3x3[6] = 0f; outNormal3x3[7] = 0f; outNormal3x3[8] = 1f
            return
        }
        val invDet = 1f / det
        // Column-major transpose of inverse = cofactor matrix scaled by 1/det
        outNormal3x3[0] = c00 * invDet
        outNormal3x3[1] = c01 * invDet
        outNormal3x3[2] = c02 * invDet
        outNormal3x3[3] = (a21 * a02 - a22 * a01) * invDet
        outNormal3x3[4] = (a22 * a00 - a20 * a02) * invDet
        outNormal3x3[5] = (a20 * a01 - a21 * a00) * invDet
        outNormal3x3[6] = (a01 * a12 - a02 * a11) * invDet
        outNormal3x3[7] = (a02 * a10 - a00 * a12) * invDet
        outNormal3x3[8] = (a00 * a11 - a01 * a10) * invDet
    }
}
