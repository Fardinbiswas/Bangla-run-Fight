package com.example.friendsfight.engine3d

import android.opengl.GLES30
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Immutable GPU-resident 3D triangle mesh (VAO + interleaved VBO + EBO).
 * Vertex layout: [x, y, z, nx, ny, nz, u, v] (8 floats = 32 bytes stride).
 */
class Mesh3D(
    vertices: FloatArray,
    indices: ShortArray
) {
    private val vaoId: Int
    private val vboId: Int
    private val eboId: Int
    private val indexCount: Int = indices.size

    private val mvpTemp = FloatArray(16)
    private val normalMatTemp = FloatArray(9)

    init {
        val ids = IntArray(3)
        GLES30.glGenVertexArrays(1, ids, 0)
        vaoId = ids[0]
        GLES30.glGenBuffers(2, ids, 1)
        vboId = ids[1]
        eboId = ids[2]

        val vBuf = ByteBuffer.allocateDirect(vertices.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .put(vertices)
        vBuf.position(0)

        val iBuf = ByteBuffer.allocateDirect(indices.size * 2)
            .order(ByteOrder.nativeOrder())
            .asShortBuffer()
            .put(indices)
        iBuf.position(0)

        GLES30.glBindVertexArray(vaoId)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vboId)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, vertices.size * 4, vBuf, GLES30.GL_STATIC_DRAW)

        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, eboId)
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, indices.size * 2, iBuf, GLES30.GL_STATIC_DRAW)

        val stride = 8 * 4
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)

        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 3 * 4)

        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, stride, 6 * 4)

        GLES30.glBindVertexArray(0)
    }

    fun draw(shader: LitShaderProgram, stack: MatrixStack, vpMatrix: FloatArray) {
        stack.multiplyMVP(vpMatrix, mvpTemp)
        stack.extractNormalMatrix(normalMatTemp)
        GLES30.glUniformMatrix4fv(shader.uMvpLocation, 1, false, mvpTemp, 0)
        GLES30.glUniformMatrix4fv(shader.uModelLocation, 1, false, stack.current(), 0)
        GLES30.glUniformMatrix3fv(shader.uNormalMatLocation, 1, false, normalMatTemp, 0)

        GLES30.glBindVertexArray(vaoId)
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, indexCount, GLES30.GL_UNSIGNED_SHORT, 0)
        GLES30.glBindVertexArray(0)
    }

    fun release() {
        val vaos = intArrayOf(vaoId)
        val bufs = intArrayOf(vboId, eboId)
        GLES30.glDeleteVertexArrays(1, vaos, 0)
        GLES30.glDeleteBuffers(2, bufs, 0)
    }
}
