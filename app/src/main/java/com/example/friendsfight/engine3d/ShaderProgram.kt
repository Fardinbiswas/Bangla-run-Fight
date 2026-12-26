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
    val uSuperModeLocation: Int
    val uWorldScrollZLocation: Int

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
        uSuperModeLocation = GLES30.glGetUniformLocation(programId, "uSuperMode")
        uWorldScrollZLocation = GLES30.glGetUniformLocation(programId, "uWorldScrollZ")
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
        fogDensity: Float,
        superMode: Float = 0f,
        worldScrollZ: Float = 0f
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
        GLES30.glUniform1f(uSuperModeLocation, superMode.coerceIn(0f, 1f))
        GLES30.glUniform1f(uWorldScrollZLocation, worldScrollZ)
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
uniform float uSuperMode;
uniform float uWorldScrollZ;

out vec4 fragColor;

float hash21(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float valueNoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + vec2(1.0, 0.0));
    float c = hash21(i + vec2(0.0, 1.0));
    float d = hash21(i + vec2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

void main() {
    vec3 N = normalize(vNormal);
    vec3 V = normalize(uCameraPos - vWorldPos);
    vec3 L = normalize(uLightDir);
    vec3 H = normalize(L + V);

    vec4 texSample = uUseTexture > 0.5 ? texture(uTexture, vTexCoord) : vec4(1.0);
    vec3 albedo = uBaseColor.rgb * texSample.rgb;
    float alpha = uBaseColor.a * texSample.a;

    // SUPER GRAPHICS ONLY (zero change when uSuperMode == 0.0):
    // Ground ambient occlusion, dappled palm-leaf sunlight shadows & realistic wet puddle reflections!
    float shadowMask = 1.0;
    float ao = 1.0;
    float puddleReflect = 0.0;
    if (uSuperMode > 0.5) {
        // Soft base-to-top contact ambient occlusion grounding walls, trunks & stalls
        ao = mix(0.76, 1.0, smoothstep(0.0, 1.05, max(vWorldPos.y, 0.0)));
        if (N.y > 0.72 && vWorldPos.y < 0.28 && abs(vWorldPos.x) < 12.0) {
            vec2 sp = vec2(vWorldPos.x * 0.42, (vWorldPos.z - uWorldScrollZ) * 0.24);
            // Diagonal dappled frond shadows across sunlit village/urban road
            float canopy = valueNoise(sp * 0.9 + vec2(1.4, 0.0)) * 0.65 + valueNoise(sp * 2.7 + vec2(sp.y * 0.4, -sp.x * 0.3)) * 0.35;
            float sideBias = smoothstep(0.6, 3.6, abs(vWorldPos.x));
            shadowMask = mix(1.0, 0.56, smoothstep(0.46, 0.76, canopy) * (0.45 + 0.55 * sideBias));
            // Subtle sunlit roadside rain puddles reflecting sky dome
            float puddleNoise = valueNoise(vec2(vWorldPos.x * 0.55 + 3.1, (vWorldPos.z - uWorldScrollZ) * 0.16));
            float roadMask = smoothstep(3.8, 1.6, abs(vWorldPos.x));
            puddleReflect = smoothstep(0.76, 0.88, puddleNoise) * roadMask * step(0.18, uRoughness);
            albedo = mix(albedo, albedo * 0.68, puddleReflect);
        }
    }

    // Hemisphere ambient lighting (natural sky + bounce ground light)
    float hemi = N.y * 0.5 + 0.5;
    vec3 ambient = mix(uAmbientGround, uAmbientSky, hemi) * albedo * ao;

    // Soft wrap diffuse + warm subsurface fill bounce for lifelike skin & clothing depth
    float NdotL = dot(N, L);
    float diff = max(NdotL, 0.0);
    float wrapDiff = max((NdotL + 0.34) / 1.34, 0.0) * 0.34;
    vec3 fillDir = normalize(vec3(-L.x, 0.28, 0.65));
    float fillDiff = max(dot(N, fillDir), 0.0) * 0.16 * (1.0 - uMetallic * 0.5);
    vec3 diffuse = (((diff * shadowMask) + wrapDiff * (1.0 - uMetallic)) * uLightColor + fillDiff * uAmbientSky) * albedo * (1.0 - uMetallic * 0.55);

    // Specular highlight controlled by roughness & metallic (GGX-inspired tight core + soft sheen)
    float effRough = mix(uRoughness, 0.07, puddleReflect * 0.88);
    float shininess = mix(128.0, 9.0, clamp(effRough, 0.04, 1.0));
    float specFactor = pow(max(dot(N, H), 0.0), shininess);
    float specStrength = mix(0.11, 1.02, uMetallic) + (1.0 - effRough) * 0.42;
    vec3 specTint = mix(vec3(1.0), albedo, uMetallic);
    vec3 specular = specFactor * specStrength * specTint * uLightColor * mix(1.0, shadowMask, 0.45);

    // Fresnel rim light + subtle sky reflection on wet puddles
    float fresnel = pow(1.0 - max(dot(N, V), 0.0), 2.8);
    vec3 rim = fresnel * uRimColor * (0.34 + 0.48 * (1.0 - effRough));
    vec3 skyReflect = uAmbientSky * puddleReflect * (0.36 + 0.52 * fresnel);

    vec3 color = ambient + diffuse + specular + rim + skyReflect + uEmissive;

    // Gentle distant atmospheric horizon fog (warm golden haze scattering in Super mode)
    float dist = max(length(uCameraPos - vWorldPos) - 14.0, 0.0);
    float fogFactor = clamp(exp(-pow(dist * uFogDensity, 1.5)), 0.0, 1.0);
    vec3 effFog = uSuperMode > 0.5 ? mix(uFogColor, uFogColor * vec3(1.05, 1.02, 0.96), 0.35) : uFogColor;
    color = mix(effFog, color, fogFactor);

    // Punchy ACES-style S-curve tone mapping for rich, vibrant, non-washed-out colors
    vec3 a = color * (color + 0.0245786) - 0.000090537;
    vec3 b = color * (0.983729 * color + 0.4329510) + 0.238081;
    color = clamp(a / b, 0.0, 1.0);
    color = pow(color, vec3(uSuperMode > 0.5 ? 0.90 : 0.94));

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

/**
 * Lightweight procedural atmospheric sky dome shader rendering a smooth zenith-to-horizon
 * gradient, glowing sun halo, and softly drifting sunlit cumulus clouds in a single quad pass.
 * Zero bitmap memory, zero APK bloat, crystal sharp at any resolution.
 */
class SkyDomeShader {
    val programId: Int
    private val uZenithLoc: Int
    private val uHorizonLoc: Int
    private val uSunColorLoc: Int
    private val uSunPosLoc: Int
    private val uCloudTintLoc: Int
    private val uCloudAmountLoc: Int
    private val uTimeLoc: Int
    private val uAspectLoc: Int
    private val vao = IntArray(1)
    private val vbo = IntArray(1)

    init {
        val vs = LitShaderProgram.compileShader(GLES30.GL_VERTEX_SHADER, SKY_VS)
        val fs = LitShaderProgram.compileShader(GLES30.GL_FRAGMENT_SHADER, SKY_FS)
        programId = LitShaderProgram.linkProgram(vs, fs)
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)

        uZenithLoc = GLES30.glGetUniformLocation(programId, "uZenith")
        uHorizonLoc = GLES30.glGetUniformLocation(programId, "uHorizon")
        uSunColorLoc = GLES30.glGetUniformLocation(programId, "uSunColor")
        uSunPosLoc = GLES30.glGetUniformLocation(programId, "uSunPos")
        uCloudTintLoc = GLES30.glGetUniformLocation(programId, "uCloudTint")
        uCloudAmountLoc = GLES30.glGetUniformLocation(programId, "uCloudAmount")
        uTimeLoc = GLES30.glGetUniformLocation(programId, "uTime")
        uAspectLoc = GLES30.glGetUniformLocation(programId, "uAspect")

        val quad = floatArrayOf(
            -1f, -1f,
             1f, -1f,
            -1f,  1f,
             1f,  1f
        )
        val buf = java.nio.ByteBuffer.allocateDirect(quad.size * 4)
            .order(java.nio.ByteOrder.nativeOrder()).asFloatBuffer()
        buf.put(quad).position(0)

        GLES30.glGenVertexArrays(1, vao, 0)
        GLES30.glGenBuffers(1, vbo, 0)
        GLES30.glBindVertexArray(vao[0])
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo[0])
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, quad.size * 4, buf, GLES30.GL_STATIC_DRAW)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 0, 0)
        GLES30.glBindVertexArray(0)
    }

    fun draw(
        zenithR: Float, zenithG: Float, zenithB: Float,
        horizonR: Float, horizonG: Float, horizonB: Float,
        sunR: Float, sunG: Float, sunB: Float,
        sunScreenX: Float, sunScreenY: Float,
        cloudR: Float, cloudG: Float, cloudB: Float,
        cloudAmount: Float,
        time: Float,
        aspect: Float
    ) {
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthMask(false)
        GLES30.glUseProgram(programId)
        GLES30.glUniform3f(uZenithLoc, zenithR, zenithG, zenithB)
        GLES30.glUniform3f(uHorizonLoc, horizonR, horizonG, horizonB)
        GLES30.glUniform3f(uSunColorLoc, sunR, sunG, sunB)
        GLES30.glUniform2f(uSunPosLoc, sunScreenX, sunScreenY)
        GLES30.glUniform3f(uCloudTintLoc, cloudR, cloudG, cloudB)
        GLES30.glUniform1f(uCloudAmountLoc, cloudAmount)
        GLES30.glUniform1f(uTimeLoc, time)
        GLES30.glUniform1f(uAspectLoc, aspect.coerceAtLeast(0.3f))
        GLES30.glBindVertexArray(vao[0])
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)
        GLES30.glBindVertexArray(0)
        GLES30.glDepthMask(true)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
    }

    fun release() {
        GLES30.glDeleteBuffers(1, vbo, 0)
        GLES30.glDeleteVertexArrays(1, vao, 0)
        GLES30.glDeleteProgram(programId)
    }

    companion object {
        private const val SKY_VS = """#version 300 es
layout(location = 0) in vec2 aPos;
out vec2 vUv;
void main() {
    vUv = aPos * 0.5 + 0.5;
    gl_Position = vec4(aPos, 0.9999, 1.0);
}
"""
        private const val SKY_FS = """#version 300 es
precision mediump float;
in vec2 vUv;
uniform vec3 uZenith;
uniform vec3 uHorizon;
uniform vec3 uSunColor;
uniform vec2 uSunPos;
uniform vec3 uCloudTint;
uniform float uCloudAmount;
uniform float uTime;
uniform float uAspect;
out vec4 fragColor;

float hash(vec2 p) {
    return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453123);
}

float noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    return mix(
        mix(hash(i + vec2(0.0, 0.0)), hash(i + vec2(1.0, 0.0)), u.x),
        mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), u.x),
        u.y
    );
}

float fbm(vec2 p) {
    float v = 0.0;
    float a = 0.52;
    for (int i = 0; i < 4; i++) {
        v += a * noise(p);
        p = p * 2.05 + vec2(13.1, 7.7);
        a *= 0.48;
    }
    return v;
}

void main() {
    float h = clamp((vUv.y - 0.34) / 0.66, 0.0, 1.0);
    vec3 sky = mix(uHorizon, uZenith, pow(h, 0.62));

    // Soft atmospheric sun disc + glowing Mie corona
    vec2 d = (vUv - uSunPos) * vec2(uAspect, 1.0);
    float r = length(d);
    float halo = exp(-r * 3.8) * 0.45;
    float core = smoothstep(0.095, 0.025, r) * 0.85;
    sky += uSunColor * (halo + core) * smoothstep(0.26, 0.48, vUv.y);

    // Sunlit drifting cumulus clouds in upper sky band
    if (vUv.y > 0.42 && uCloudAmount > 0.01) {
        float alt = max(vUv.y - 0.35, 0.06);
        vec2 cUv = vec2((vUv.x - 0.5) * uAspect / alt * 0.72 + uTime * 0.018, 0.48 / alt);
        float c = fbm(cUv * 1.45);
        float puff = smoothstep(0.50 - uCloudAmount * 0.14, 0.76, c);
        float fadeHorizon = smoothstep(0.42, 0.58, vUv.y);
        float sunLit = 0.78 + 0.22 * smoothstep(0.46, 0.74, fbm(cUv * 1.45 + vec2(0.18, 0.12)));
        vec3 cloudCol = mix(uCloudTint * 0.86, vec3(1.0, 0.99, 0.97), sunLit);
        sky = mix(sky, cloudCol, puff * fadeHorizon * 0.82 * uCloudAmount);
    }

    // Subtle soft atmospheric band just at horizon line
    float band = exp(-pow((vUv.y - 0.42) * 8.5, 2.0)) * 0.18;
    sky = mix(sky, uHorizon + uSunColor * 0.15, band);

    fragColor = vec4(clamp(sky, 0.0, 1.0), 1.0);
}
"""
    }
}
