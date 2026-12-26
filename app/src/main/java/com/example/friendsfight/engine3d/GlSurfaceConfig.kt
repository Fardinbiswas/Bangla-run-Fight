package com.example.friendsfight.engine3d

import android.app.ActivityManager
import android.content.Context
import android.opengl.GLSurfaceView
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLDisplay

/**
 * Selects an optimal EGL configuration tuned for mobile GPU fill-rate:
 * - High-RAM devices (> 5.5 GB): 2x MSAA RGBA8888 + 24-bit depth (crisp edges, smooth 60 FPS)
 * - Mid/Low-RAM devices: non-MSAA RGBA8888 + 24/16-bit depth (eliminates 4x tile-GPU stutter!)
 */
object GlSurfaceConfig {
    fun configureMsaa(view: GLSurfaceView) {
        val sampleCount = recommendedMsaaSamples(view.context)
        view.setEGLConfigChooser(MsaaConfigChooser(sampleCount))
    }

    private fun recommendedMsaaSamples(context: Context): Int {
        return try {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return 0
            val info = ActivityManager.MemoryInfo()
            am.getMemoryInfo(info)
            val totalMb = info.totalMem / (1024L * 1024L)
            when {
                am.isLowRamDevice || totalMb < 5500L -> 0
                else -> 2
            }
        } catch (_: Exception) {
            0
        }
    }

    private class MsaaConfigChooser(private val samples: Int) : GLSurfaceView.EGLConfigChooser {
        override fun chooseConfig(egl: EGL10, display: EGLDisplay): EGLConfig {
            if (samples > 0) {
                val msaaAttribs = intArrayOf(
                    EGL10.EGL_RED_SIZE, 8,
                    EGL10.EGL_GREEN_SIZE, 8,
                    EGL10.EGL_BLUE_SIZE, 8,
                    EGL10.EGL_ALPHA_SIZE, 8,
                    EGL10.EGL_DEPTH_SIZE, 24,
                    EGL10.EGL_RENDERABLE_TYPE, 4,
                    EGL10.EGL_SAMPLE_BUFFERS, 1,
                    EGL10.EGL_SAMPLES, samples,
                    EGL10.EGL_NONE
                )
                findBest(egl, display, msaaAttribs)?.let { return it }
            }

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
