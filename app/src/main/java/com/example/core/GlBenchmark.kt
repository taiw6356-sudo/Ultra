package com.example.core

import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

data class GpuBenchmarkResult(
    val score: Int,
    val fps: Float,
    val framesRendered: Int,
    val durationMs: Long,
    val rendererName: String
)

/**
 * Real offscreen OpenGL ES 2.0 GPU benchmark using EGL14 PbufferSurface.
 * Renders a heavy fragment shader (multi-octave trigonometric wave & specular lighting)
 * and calls glFinish() to measure true GPU frame throughput.
 * Returns null if EGL/GLES20 cannot be initialized (so the app never falls back to a fake score).
 */
object GlBenchmark {
    private const val WIDTH = 512
    private const val HEIGHT = 512
    private const val TARGET_FRAMES = 40

    private const val VERTEX_SHADER = """
        attribute vec4 aPos;
        varying vec2 vUv;
        void main() {
            vUv = aPos.xy * 0.5 + 0.5;
            gl_Position = aPos;
        }
    """

    private const val FRAGMENT_SHADER = """
        precision highp float;
        varying vec2 vUv;
        uniform float uTime;
        void main() {
            vec2 p = vUv * 2.0 - 1.0;
            float acc = 0.0;
            for (int i = 1; i <= 12; i++) {
                float fi = float(i);
                p += vec2(
                    sin(p.y * fi * 1.3 + uTime * 0.7) * 0.14,
                    cos(p.x * fi * 1.1 - uTime * 0.5) * 0.14
                );
                acc += abs(sin(length(p) * fi * 2.4));
            }
            float shade = clamp(acc * 0.12, 0.0, 1.0);
            gl_FragColor = vec4(shade * 0.78, shade * 0.63, shade * 0.48, 1.0);
        }
    """

    fun runOffscreenBenchmark(): GpuBenchmarkResult? {
        var display: EGLDisplay = EGL14.EGL_NO_DISPLAY
        var context: EGLContext = EGL14.EGL_NO_CONTEXT
        var surface: EGLSurface = EGL14.EGL_NO_SURFACE
        try {
            display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            if (display == EGL14.EGL_NO_DISPLAY) return null

            val version = IntArray(2)
            if (!EGL14.eglInitialize(display, version, 0, version, 1)) return null

            val configAttribs = intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_NONE
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val numConfigs = IntArray(1)
            if (!EGL14.eglChooseConfig(display, configAttribs, 0, configs, 0, 1, numConfigs, 0) || numConfigs[0] == 0) {
                return null
            }
            val config = configs[0] ?: return null

            val ctxAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
            context = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, ctxAttribs, 0)
            if (context == EGL14.EGL_NO_CONTEXT) return null

            val surfAttribs = intArrayOf(
                EGL14.EGL_WIDTH, WIDTH,
                EGL14.EGL_HEIGHT, HEIGHT,
                EGL14.EGL_NONE
            )
            surface = EGL14.eglCreatePbufferSurface(display, config, surfAttribs, 0)
            if (surface == EGL14.EGL_NO_SURFACE) return null

            if (!EGL14.eglMakeCurrent(display, surface, surface, context)) return null

            val renderer = GLES20.glGetString(GLES20.GL_RENDERER).orEmpty().ifBlank { "OpenGL ES 2.0" }
            val vs = compileShader(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER) ?: return null
            val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER) ?: run {
                GLES20.glDeleteShader(vs)
                return null
            }
            val program = GLES20.glCreateProgram()
            GLES20.glAttachShader(program, vs)
            GLES20.glAttachShader(program, fs)
            GLES20.glLinkProgram(program)
            val linkStatus = IntArray(1)
            GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, linkStatus, 0)
            if (linkStatus[0] == 0) {
                GLES20.glDeleteProgram(program)
                GLES20.glDeleteShader(vs)
                GLES20.glDeleteShader(fs)
                return null
            }

            GLES20.glViewport(0, 0, WIDTH, HEIGHT)
            GLES20.glUseProgram(program)

            val quad = floatArrayOf(
                -1f, -1f,
                 1f, -1f,
                -1f,  1f,
                 1f,  1f
            )
            val buf: FloatBuffer = ByteBuffer.allocateDirect(quad.size * 4)
                .order(ByteOrder.nativeOrder())
                .asFloatBuffer()
                .apply {
                    put(quad)
                    position(0)
                }

            val posLoc = GLES20.glGetAttribLocation(program, "aPos")
            val timeLoc = GLES20.glGetUniformLocation(program, "uTime")
            GLES20.glEnableVertexAttribArray(posLoc)
            GLES20.glVertexAttribPointer(posLoc, 2, GLES20.GL_FLOAT, false, 0, buf)

            // Warm-up frame
            GLES20.glUniform1f(timeLoc, 0f)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GLES20.glFinish()

            val t0 = System.nanoTime()
            for (i in 1..TARGET_FRAMES) {
                GLES20.glUniform1f(timeLoc, i * 0.1f)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
                GLES20.glFinish()
            }
            val durationMs = ((System.nanoTime() - t0) / 1_000_000L).coerceAtLeast(1L)
            val fps = (TARGET_FRAMES * 1000f) / durationMs.toFloat()
            val score = (fps * 85f).toInt().coerceIn(50, 40000)

            GLES20.glDisableVertexAttribArray(posLoc)
            GLES20.glDeleteProgram(program)
            GLES20.glDeleteShader(vs)
            GLES20.glDeleteShader(fs)

            return GpuBenchmarkResult(
                score = score,
                fps = fps,
                framesRendered = TARGET_FRAMES,
                durationMs = durationMs,
                rendererName = renderer
            )
        } catch (_: Throwable) {
            return null
        } finally {
            try {
                if (display != EGL14.EGL_NO_DISPLAY) {
                    EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                    if (surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface)
                    if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
                    EGL14.eglTerminate(display)
                }
            } catch (_: Throwable) {}
        }
    }

    private fun compileShader(type: Int, src: String): Int? {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        val compiled = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, compiled, 0)
        return if (compiled[0] == 0) {
            GLES20.glDeleteShader(shader)
            null
        } else {
            shader
        }
    }
}
