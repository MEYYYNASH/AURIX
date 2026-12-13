package com.example.share

import android.graphics.Bitmap
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.opengl.GLUtils
import android.view.Surface
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * EGL + OpenGL ES 2.0 renderer attached to a MediaCodec input [Surface].
 *
 * Uses [EGLExt.eglPresentationTimeANDROID] before every [EGL14.eglSwapBuffers] call so the H.264
 * hardware encoder receives exact synthetic 24fps timestamps (0, 41.67ms, 83.33ms, ...) instead of
 * wall-clock [System.nanoTime] values. This eliminates encoder frame drops that previously cut a
 * 10-second render down to ~5 seconds, and keeps GPU-accelerated RGB->YUV conversion crisp and fast.
 */
internal class EglVideoInputSurface(
  surface: Surface,
  private val widthPx: Int,
  private val heightPx: Int
) {
  companion object {
    private const val EGL_RECORDABLE_ANDROID = 0x3142

    private const val VERTEX_SHADER = """
      attribute vec4 aPosition;
      attribute vec2 aTexCoord;
      varying vec2 vTexCoord;
      void main() {
        gl_Position = aPosition;
        vTexCoord = aTexCoord;
      }
    """

    private const val FRAGMENT_SHADER = """
      precision mediump float;
      varying vec2 vTexCoord;
      uniform sampler2D uTexture;
      void main() {
        gl_FragColor = texture2D(uTexture, vTexCoord);
      }
    """

    // Full-screen triangle strip; V is mapped 1->0 bottom->top because Android Bitmap row 0 is top.
    private val QUAD_VERTICES = floatArrayOf(
      // X, Y,     U, V
      -1.0f, -1.0f, 0.0f, 1.0f,
       1.0f, -1.0f, 1.0f, 1.0f,
      -1.0f,  1.0f, 0.0f, 0.0f,
       1.0f,  1.0f, 1.0f, 0.0f
    )
  }

  private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
  private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
  private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE
  private var programId: Int = 0
  private var textureId: Int = 0
  private var positionHandle: Int = -1
  private var texCoordHandle: Int = -1
  private var textureUniformHandle: Int = -1
  private var textureAllocated: Boolean = false

  private val vertexBuffer: FloatBuffer = ByteBuffer
    .allocateDirect(QUAD_VERTICES.size * 4)
    .order(ByteOrder.nativeOrder())
    .asFloatBuffer()
    .apply {
      put(QUAD_VERTICES)
      position(0)
    }

  init {
    try {
      initEgl(surface)
      makeCurrent()
      initGlPipeline()
    } catch (e: Throwable) {
      release()
      throw e
    }
  }

  private fun initEgl(surface: Surface) {
    val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
    require(display != EGL14.EGL_NO_DISPLAY) { "Unable to get EGL14 display" }

    val version = IntArray(2)
    require(EGL14.eglInitialize(display, version, 0, version, 1)) { "Unable to initialize EGL14" }
    eglDisplay = display

    val config = chooseEglConfig(display, withRecordable = true)
      ?: chooseEglConfig(display, withRecordable = false)
      ?: error("Unable to find RGBA8888 EGLConfig for MediaCodec surface")

    val contextAttribs = intArrayOf(
      EGL14.EGL_CONTEXT_CLIENT_VERSION, 2,
      EGL14.EGL_NONE
    )
    val context = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, contextAttribs, 0)
    require(context != null && context != EGL14.EGL_NO_CONTEXT) { "Failed to create EGL20 context" }
    eglContext = context

    val surfaceAttribs = intArrayOf(EGL14.EGL_NONE)
    val windowSurface = EGL14.eglCreateWindowSurface(display, config, surface, surfaceAttribs, 0)
    require(windowSurface != null && windowSurface != EGL14.EGL_NO_SURFACE) {
      "Failed to create EGL window surface"
    }
    eglSurface = windowSurface
  }

  private fun chooseEglConfig(display: EGLDisplay, withRecordable: Boolean): EGLConfig? {
    val attribList = if (withRecordable) {
      intArrayOf(
        EGL14.EGL_RED_SIZE, 8,
        EGL14.EGL_GREEN_SIZE, 8,
        EGL14.EGL_BLUE_SIZE, 8,
        EGL14.EGL_ALPHA_SIZE, 8,
        EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
        EGL_RECORDABLE_ANDROID, 1,
        EGL14.EGL_NONE
      )
    } else {
      intArrayOf(
        EGL14.EGL_RED_SIZE, 8,
        EGL14.EGL_GREEN_SIZE, 8,
        EGL14.EGL_BLUE_SIZE, 8,
        EGL14.EGL_ALPHA_SIZE, 8,
        EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
        EGL14.EGL_NONE
      )
    }
    val configs = arrayOfNulls<EGLConfig>(1)
    val numConfigs = IntArray(1)
    val ok = EGL14.eglChooseConfig(display, attribList, 0, configs, 0, 1, numConfigs, 0)
    return if (ok && numConfigs[0] > 0) configs[0] else null
  }

  private fun makeCurrent() {
    require(EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) {
      "eglMakeCurrent failed"
    }
  }

  private fun initGlPipeline() {
    val vs = compileShader(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER)
    val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER)
    val prog = GLES20.glCreateProgram()
    require(prog != 0) { "glCreateProgram failed" }
    GLES20.glAttachShader(prog, vs)
    GLES20.glAttachShader(prog, fs)
    GLES20.glLinkProgram(prog)

    val linkStatus = IntArray(1)
    GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, linkStatus, 0)
    GLES20.glDeleteShader(vs)
    GLES20.glDeleteShader(fs)
    require(linkStatus[0] == GLES20.GL_TRUE) {
      val log = GLES20.glGetProgramInfoLog(prog)
      GLES20.glDeleteProgram(prog)
      "Failed to link shader program: $log"
    }

    programId = prog
    positionHandle = GLES20.glGetAttribLocation(prog, "aPosition")
    texCoordHandle = GLES20.glGetAttribLocation(prog, "aTexCoord")
    textureUniformHandle = GLES20.glGetUniformLocation(prog, "uTexture")

    val textures = IntArray(1)
    GLES20.glGenTextures(1, textures, 0)
    textureId = textures[0]
    require(textureId != 0) { "glGenTextures failed" }

    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
    GLES20.glPixelStorei(GLES20.GL_UNPACK_ALIGNMENT, 4)
  }

  private fun compileShader(type: Int, source: String): Int {
    val shader = GLES20.glCreateShader(type)
    require(shader != 0) { "glCreateShader($type) failed" }
    GLES20.glShaderSource(shader, source)
    GLES20.glCompileShader(shader)
    val compiled = IntArray(1)
    GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, compiled, 0)
    if (compiled[0] == 0) {
      val log = GLES20.glGetShaderInfoLog(shader)
      GLES20.glDeleteShader(shader)
      error("Shader compile error: $log")
    }
    return shader
  }

  fun drawBitmap(bitmap: Bitmap, presentationTimeNs: Long) {
    GLES20.glViewport(0, 0, widthPx, heightPx)
    GLES20.glClearColor(0f, 0f, 0f, 1f)
    GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

    GLES20.glUseProgram(programId)
    GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)

    if (!textureAllocated) {
      GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
      textureAllocated = true
    } else {
      GLUtils.texSubImage2D(GLES20.GL_TEXTURE_2D, 0, 0, 0, bitmap)
    }
    GLES20.glUniform1i(textureUniformHandle, 0)

    val strideBytes = 4 * 4
    vertexBuffer.position(0)
    GLES20.glEnableVertexAttribArray(positionHandle)
    GLES20.glVertexAttribPointer(positionHandle, 2, GLES20.GL_FLOAT, false, strideBytes, vertexBuffer)

    vertexBuffer.position(2)
    GLES20.glEnableVertexAttribArray(texCoordHandle)
    GLES20.glVertexAttribPointer(texCoordHandle, 2, GLES20.GL_FLOAT, false, strideBytes, vertexBuffer)

    GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

    GLES20.glDisableVertexAttribArray(positionHandle)
    GLES20.glDisableVertexAttribArray(texCoordHandle)

    EGLExt.eglPresentationTimeANDROID(eglDisplay, eglSurface, presentationTimeNs)
    EGL14.eglSwapBuffers(eglDisplay, eglSurface)
  }

  fun release() {
    if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
      runCatching {
        EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)
        if (textureId != 0) {
          GLES20.glDeleteTextures(1, intArrayOf(textureId), 0)
          textureId = 0
        }
        if (programId != 0) {
          GLES20.glDeleteProgram(programId)
          programId = 0
        }
      }
      runCatching {
        EGL14.eglMakeCurrent(
          eglDisplay,
          EGL14.EGL_NO_SURFACE,
          EGL14.EGL_NO_SURFACE,
          EGL14.EGL_NO_CONTEXT
        )
      }
      if (eglSurface != EGL14.EGL_NO_SURFACE) {
        runCatching { EGL14.eglDestroySurface(eglDisplay, eglSurface) }
        eglSurface = EGL14.EGL_NO_SURFACE
      }
      if (eglContext != EGL14.EGL_NO_CONTEXT) {
        runCatching { EGL14.eglDestroyContext(eglDisplay, eglContext) }
        eglContext = EGL14.EGL_NO_CONTEXT
      }
      runCatching { EGL14.eglTerminate(eglDisplay) }
      eglDisplay = EGL14.EGL_NO_DISPLAY
    }
  }
}
