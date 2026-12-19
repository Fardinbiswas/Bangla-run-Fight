package com.example.friendsfight.engine3d

import android.opengl.GLES30
import android.util.Log

/**
 * Compiles and manages OpenGL ES 3.0 PBR-lit 3D mesh shader and skybox shader.
 */
class LitShaderProgram {
    val programId: Int

    val uMvpLocation: Int
    val uModelLocation: Int
    val uNormalMatLocation: Int
    val uBaseColorLocation: Int
    val uUseTextureLocation: Int
    val uTextureLocation: Int
    val uRoughnessLocation: Int
    val uMetallicLocation: Int
    val uEmissiveLocation: Int
    val uLightDirLocation: Int
    val uLightColorLocation: Int
    val uAmbientSkyLocation: Int
    val uAmbientGroundLocation: Int
    val uRimColorLocation: Int
    val uCameraPosLocation: Int
    val uFogColorLocation: Int
    val uFogDensityLocation: Int

    init {
        val vs = compileShader(GLES30.GL_VERTEX_SHADER, VERTEX_SHADER)
        val fs = compileShader(GLES30.GL_FRAGMENT_SHADER, FRAGMENT_SHADER)
        programId = linkProgram(vs, fs)
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)

        uMvpLocation = GLES30.glGetUniformLocation(programId, "uMVPMatrix")
        uModelLocation = GLES30.glGetUniformLocation(programId, "uModelMatrix")
        uNormalMatLocation = GLES30.glGetUniformLocation(programId, "uNormalMatrix")
        uBaseColorLocation = GLES30.glGetUniformLocation(programId, "uBaseColor")
        uUseTextureLocation = GLES30.glGetUniformLocation(programId, "uUseTexture")
        uTextureLocation = GLES30.glGetUniformLocation(programId, "uTexture")
        uRoughnessLocation = GLES30.glGetUniformLocation(programId, "uRoughness")
        uMetallicLocation = GLES30.glGetUniformLocation(programId, "uMetallic")
        uEmissiveLocation = GLES30.glGetUniformLocation(programId, "uEmissive")
        uLightDirLocation = GLES30.glGetUniformLocation(programId, "uLightDir")
        uLightColorLocation = GLES30.glGetUniformLocation(programId, "uLightColor")
        uAmbientSkyLocation = GLES30.glGetUniformLocation(programId, "uAmbientSky")
        uAmbientGroundLocation = GLES30.glGetUniformLocation(programId, "uAmbientGround")
        uRimColorLocation = GLES30.glGetUniformLocation(programId, "uRimColor")
        uCameraPosLocation = GLES30.glGetUniformLocation(programId, "uCameraPos")
        uFogColorLocation = GLES30.glGetUniformLocation(programId, "uFogColor")
        uFogDensityLocation = GLES30.glGetUniformLocation(programId, "uFogDensity")
    }

    fun use() {
        GLES30.glUseProgram(programId)
    }

    fun setMaterial(
        r: Float,
        g: Float,
        b: Float,
        a: Float = 1f,
        roughness: Float = 0.55f,
        metallic: Float = 0.05f,
        emissiveR: Float = 0f,
        emissiveG: Float = 0f,
        emissiveB: Float = 0f,
        textureId: Int = 0
    ) {
        GLES30.glUniform4f(uBaseColorLocation, r, g, b, a)
        GLES30.glUniform1f(uRoughnessLocation, roughness)
        GLES30.glUniform1f(uMetallicLocation, metallic)
        GLES30.glUniform3f(uEmissiveLocation, emissiveR, emissiveG, emissiveB)
        if (textureId != 0) {
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textureId)
            GLES30.glUniform1i(uTextureLocation, 0)
            GLES30.glUniform1f(uUseTextureLocation, 1f)
        } else {
            GLES30.glUniform1f(uUseTextureLocation, 0f)
        }
    }

    fun setLighting(
        lightDirX: Float, lightDirY: Float, lightDirZ: Float,
        lightR: Float, lightG: Float, lightB: Float,
        skyR: Float, skyG: Float, skyB: Float,
        groundR: Float, groundG: Float, groundB: Float,
        rimR: Float, rimG: Float, rimB: Float,
        camX: Float, camY: Float, camZ: Float,
        fogR: Float, fogG: Float, fogB: Float,
        fogDensity: Float
    ) {
        val len = kotlin.math.sqrt(lightDirX * lightDirX + lightDirY * lightDirY + lightDirZ * lightDirZ).coerceAtLeast(0.001f)
        GLES30.glUniform3f(uLightDirLocation, lightDirX / len, lightDirY / len, lightDirZ / len)
        GLES30.glUniform3f(uLightColorLocation, lightR, lightG, lightB)
        GLES30.glUniform3f(uAmbientSkyLocation, skyR, skyG, skyB)
        GLES30.glUniform3f(uAmbientGroundLocation, groundR, groundG, groundB)
        GLES30.glUniform3f(uRimColorLocation, rimR, rimG, rimB)
        GLES30.glUniform3f(uCameraPosLocation, camX, camY, camZ)
        GLES30.glUniform3f(uFogColorLocation, fogR, fogG, fogB)
        GLES30.glUniform1f(uFogDensityLocation, fogDensity)
    }

    fun release() {
        GLES30.glDeleteProgram(programId)
    }

    companion object {
        private const val VERTEX_SHADER = """#version 300 es
layout(location = 0) in vec3 aPosition;
layout(location = 1) in vec3 aNormal;
layout(location = 2) in vec2 aTexCoord;

uniform mat4 uMVPMatrix;
uniform mat4 uModelMatrix;
uniform mat3 uNormalMatrix;

out vec3 vWorldPos;
out vec3 vNormal;
out vec2 vTexCoord;

void main() {
    vec4 worldPos = uModelMatrix * vec4(aPosition, 1.0);
    vWorldPos = worldPos.xyz;
    vNormal = normalize(uNormalMatrix * aNormal);
    vTexCoord = aTexCoord;
    gl_Position = uMVPMatrix * vec4(aPosition, 1.0);
}
"""

        private const val FRAGMENT_SHADER = """#version 300 es
precision mediump float;

in vec3 vWorldPos;
in vec3 vNormal;
in vec2 vTexCoord;

uniform vec4 uBaseColor;
uniform float uUseTexture;
uniform sampler2D uTexture;
uniform float uRoughness;
uniform float uMetallic;
uniform vec3 uEmissive;

uniform vec3 uLightDir;
uniform vec3 uLightColor;
uniform vec3 uAmbientSky;
uniform vec3 uAmbientGround;
uniform vec3 uRimColor;
uniform vec3 uCameraPos;
uniform vec3 uFogColor;
uniform float uFogDensity;

out vec4 fragColor;

void main() {
    vec3 N = normalize(vNormal);
    vec3 V = normalize(uCameraPos - vWorldPos);
    vec3 L = normalize(uLightDir);
    vec3 H = normalize(L + V);

    vec4 texSample = uUseTexture > 0.5 ? texture(uTexture, vTexCoord) : vec4(1.0);
    vec3 albedo = uBaseColor.rgb * texSample.rgb;
    float alpha = uBaseColor.a * texSample.a;

    // Hemisphere ambient lighting (natural sky + bounce ground light)
    float hemi = N.y * 0.5 + 0.5;
    vec3 ambient = mix(uAmbientGround, uAmbientSky, hemi) * albedo;

    // Soft wrap diffuse + warm subsurface fill bounce for lifelike skin & clothing depth
    float NdotL = dot(N, L);
    float diff = max(NdotL, 0.0);
    float wrapDiff = max((NdotL + 0.34) / 1.34, 0.0) * 0.34;
    vec3 fillDir = normalize(vec3(-L.x, 0.28, 0.65));
    float fillDiff = max(dot(N, fillDir), 0.0) * 0.16 * (1.0 - uMetallic * 0.5);
    vec3 diffuse = ((diff + wrapDiff * (1.0 - uMetallic)) * uLightColor + fillDiff * uAmbientSky) * albedo * (1.0 - uMetallic * 0.55);

    // Specular highlight controlled by roughness & metallic (GGX-inspired tight core + soft sheen)
    float shininess = mix(128.0, 9.0, clamp(uRoughness, 0.04, 1.0));
    float specFactor = pow(max(dot(N, H), 0.0), shininess);
    float specStrength = mix(0.11, 1.02, uMetallic) + (1.0 - uRoughness) * 0.42;
    vec3 specTint = mix(vec3(1.0), albedo, uMetallic);
    vec3 specular = specFactor * specStrength * specTint * uLightColor;

    // Fresnel rim light for crisp 3D depth separation & sunlit silhouette edges
    float fresnel = pow(1.0 - max(dot(N, V), 0.0), 2.8);
    vec3 rim = fresnel * uRimColor * (0.34 + 0.48 * (1.0 - uRoughness));

    vec3 color = ambient + diffuse + specular + rim + uEmissive;

    // Gentle distant atmospheric horizon fog (keeps foreground & mid-range crystal sharp)
    float dist = max(length(uCameraPos - vWorldPos) - 14.0, 0.0);
    float fogFactor = clamp(exp(-pow(dist * uFogDensity, 1.5)), 0.0, 1.0);
    color = mix(uFogColor, color, fogFactor);

    // Punchy ACES-style S-curve tone mapping for rich, vibrant, non-washed-out colors
    vec3 a = color * (color + 0.0245786) - 0.000090537;
    vec3 b = color * (0.983729 * color + 0.4329510) + 0.238081;
    color = clamp(a / b, 0.0, 1.0);
    color = pow(color, vec3(0.94));

    fragColor = vec4(color, alpha);
}
"""

        fun compileShader(type: Int, code: String): Int {
            val shader = GLES30.glCreateShader(type)
            GLES30.glShaderSource(shader, code)
            GLES30.glCompileShader(shader)
            val status = IntArray(1)
            GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, status, 0)
            if (status[0] == 0) {
                val log = GLES30.glGetShaderInfoLog(shader)
                Log.e("LitShaderProgram", "Shader compile error: $log")
                GLES30.glDeleteShader(shader)
                throw RuntimeException("Shader compile failed: $log")
            }
            return shader
        }

        fun linkProgram(vs: Int, fs: Int): Int {
            val prog = GLES30.glCreateProgram()
            GLES30.glAttachShader(prog, vs)
            GLES30.glAttachShader(prog, fs)
            GLES30.glLinkProgram(prog)
            val status = IntArray(1)
            GLES30.glGetProgramiv(prog, GLES30.GL_LINK_STATUS, status, 0)
            if (status[0] == 0) {
                val log = GLES30.glGetProgramInfoLog(prog)
                Log.e("LitShaderProgram", "Program link error: $log")
                GLES30.glDeleteProgram(prog)
                throw RuntimeException("Program link failed: $log")
            }
            return prog
        }
    }
}
