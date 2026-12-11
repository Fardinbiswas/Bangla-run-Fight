package com.example.friendsfight.engine3d

import android.opengl.GLSurfaceView
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLDisplay

/**
 * Selects a 4x MSAA EGL configuration for crisp anti-aliased 3D edges,
 * gracefully falling back to non-MSAA RGBA8888 + 16/24-bit depth if unsupported.
 */
object GlSurfaceConfig {
    fun configureMsaa(view: GLSurfaceView) {
        view.setEGLConfigChooser(MsaaConfigChooser())
    }

    private class MsaaConfigChooser : GLSurfaceView.EGLConfigChooser {
        override fun chooseConfig(egl: EGL10, display: EGLDisplay): EGLConfig {
            val msaaAttribs = intArrayOf(
                EGL10.EGL_RED_SIZE, 8,
                EGL10.EGL_GREEN_SIZE, 8,
                EGL10.EGL_BLUE_SIZE, 8,
                EGL10.EGL_ALPHA_SIZE, 8,
                EGL10.EGL_DEPTH_SIZE, 24,
                EGL10.EGL_RENDERABLE_TYPE, 4, // EGL_OPENGL_ES2_BIT / ES3 compatible
                EGL10.EGL_SAMPLE_BUFFERS, 1,
                EGL10.EGL_SAMPLES, 4,
                EGL10.EGL_NONE
            )
            findBest(egl, display, msaaAttribs)?.let { return it }

            val fallback24 = intArrayOf(
                EGL10.EGL_RED_SIZE, 8,
                EGL10.EGL_GREEN_SIZE, 8,
                EGL10.EGL_BLUE_SIZE, 8,
                EGL10.EGL_ALPHA_SIZE, 8,
                EGL10.EGL_DEPTH_SIZE, 24,
                EGL10.EGL_RENDERABLE_TYPE, 4,
                EGL10.EGL_NONE
            )
            findBest(egl, display, fallback24)?.let { return it }

            val fallback16 = intArrayOf(
                EGL10.EGL_RED_SIZE, 8,
                EGL10.EGL_GREEN_SIZE, 8,
                EGL10.EGL_BLUE_SIZE, 8,
                EGL10.EGL_DEPTH_SIZE, 16,
                EGL10.EGL_NONE
            )
            return findBest(egl, display, fallback16)
                ?: throw IllegalStateException("No compatible EGLConfig found")
        }

        private fun findBest(egl: EGL10, display: EGLDisplay, attribs: IntArray): EGLConfig? {
            val count = IntArray(1)
            if (!egl.eglChooseConfig(display, attribs, null, 0, count) || count[0] <= 0) {
                return null
            }
            val configs = arrayOfNulls<EGLConfig>(count[0])
            if (!egl.eglChooseConfig(display, attribs, configs, count[0], count)) {
                return null
            }
            return configs.firstOrNull()
        }
    }
}
