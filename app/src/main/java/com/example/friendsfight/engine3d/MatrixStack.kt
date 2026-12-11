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
        // Compute inverse-transpose of upper-left 3x3 for accurate normals under non-uniform scale
        Matrix.invertM(temp, 0, m, 0)
        // Transpose upper 3x3 of temp into column-major 3x3
        outNormal3x3[0] = temp[0]; outNormal3x3[1] = temp[4]; outNormal3x3[2] = temp[8]
        outNormal3x3[3] = temp[1]; outNormal3x3[4] = temp[5]; outNormal3x3[5] = temp[9]
        outNormal3x3[6] = temp[2]; outNormal3x3[7] = temp[6]; outNormal3x3[8] = temp[10]
    }
}
