package com.example.engine

import android.opengl.GLES30
import android.util.Log

class ShaderProgram {

    var programId: Int = 0
        private set

    var uMvpMatrix: Int = -1
        private set
    var uModelMatrix: Int = -1
        private set
    var uColor: Int = -1
        private set
    var uEmissive: Int = -1
        private set
    var uPatternMode: Int = -1
        private set
    var uLightDir: Int = -1
        private set
    var uPointLightPos: Int = -1
        private set
    var uPointLightColor: Int = -1
        private set
    var uCameraPos: Int = -1
        private set
    var uFogColor: Int = -1
        private set
    var uFogDensity: Int = -1
        private set

    fun compile(): Boolean {
        val vs = compileShader(GLES30.GL_VERTEX_SHADER, VERTEX_SHADER)
        val fs = compileShader(GLES30.GL_FRAGMENT_SHADER, FRAGMENT_SHADER)
        if (vs == 0 || fs == 0) return false

        programId = GLES30.glCreateProgram()
        GLES30.glAttachShader(programId, vs)
        GLES30.glAttachShader(programId, fs)
        GLES30.glLinkProgram(programId)

        val linkStatus = IntArray(1)
        GLES30.glGetProgramiv(programId, GLES30.GL_LINK_STATUS, linkStatus, 0)
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)

        if (linkStatus[0] == 0) {
            Log.e("ShaderProgram", "Link error: ${GLES30.glGetProgramInfoLog(programId)}")
            GLES30.glDeleteProgram(programId)
            programId = 0
            return false
        }

        uMvpMatrix = GLES30.glGetUniformLocation(programId, "uMvpMatrix")
        uModelMatrix = GLES30.glGetUniformLocation(programId, "uModelMatrix")
        uColor = GLES30.glGetUniformLocation(programId, "uColor")
        uEmissive = GLES30.glGetUniformLocation(programId, "uEmissive")
        uPatternMode = GLES30.glGetUniformLocation(programId, "uPatternMode")
        uLightDir = GLES30.glGetUniformLocation(programId, "uLightDir")
        uPointLightPos = GLES30.glGetUniformLocation(programId, "uPointLightPos")
        uPointLightColor = GLES30.glGetUniformLocation(programId, "uPointLightColor")
        uCameraPos = GLES30.glGetUniformLocation(programId, "uCameraPos")
        uFogColor = GLES30.glGetUniformLocation(programId, "uFogColor")
        uFogDensity = GLES30.glGetUniformLocation(programId, "uFogDensity")
        return true
    }

    fun use() {
        if (programId != 0) GLES30.glUseProgram(programId)
    }

    fun release() {
        if (programId != 0) {
            GLES30.glDeleteProgram(programId)
            programId = 0
        }
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, src)
        GLES30.glCompileShader(shader)
        val status = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e("ShaderProgram", "Shader compile error: ${GLES30.glGetShaderInfoLog(shader)}")
            GLES30.glDeleteShader(shader)
            return 0
        }
        return shader
    }

    companion object {
        private const val VERTEX_SHADER = """#version 300 es
            precision highp float;
            layout(location = 0) in vec3 aPosition;
            layout(location = 1) in vec3 aNormal;

            uniform mat4 uMvpMatrix;
            uniform mat4 uModelMatrix;

            out vec3 vWorldPos;
            out vec3 vNormal;

            void main() {
                vec4 worldPos = uModelMatrix * vec4(aPosition, 1.0);
                vWorldPos = worldPos.xyz;
                vNormal = normalize(mat3(uModelMatrix) * aNormal);
                gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
            }
        """

        private const val FRAGMENT_SHADER = """#version 300 es
            precision mediump float;

            in vec3 vWorldPos;
            in vec3 vNormal;

            uniform vec4 uColor;
            uniform float uEmissive;
            uniform int uPatternMode;
            uniform vec3 uLightDir;
            uniform vec3 uPointLightPos;
            uniform vec3 uPointLightColor;
            uniform vec3 uCameraPos;
            uniform vec3 uFogColor;
            uniform float uFogDensity;

            out vec4 fragColor;

            void main() {
                vec3 N = normalize(vNormal);
                vec3 V = normalize(uCameraPos - vWorldPos);
                vec3 L = normalize(uLightDir);

                // Procedural tactical micro-surface detail (floor grid, concrete ribs, hazard stripes)
                vec3 baseColor = uColor.rgb;
                if (uPatternMode == 1) {
                    // Tactical urban floor tiles + cracks
                    vec2 g = abs(fract(vWorldPos.xz * 0.25) - 0.5);
                    float line = step(0.47, max(g.x, g.y));
                    float noise = fract(sin(dot(floor(vWorldPos.xz * 1.5), vec2(12.9898, 78.233))) * 43758.5453);
                    baseColor = mix(baseColor * (0.90 + 0.14 * noise), baseColor * 0.58, line * 0.55);
                } else if (uPatternMode == 2) {
                    // Cover barrier weathered panels + top edge highlight
                    float panel = step(0.46, abs(fract(vWorldPos.x * 0.5 + vWorldPos.z * 0.5) - 0.5));
                    float topEdge = smoothstep(0.65, 0.95, N.y);
                    baseColor = mix(baseColor, baseColor * 0.72, panel * 0.45);
                    baseColor += vec3(0.06, 0.06, 0.07) * topEdge;
                } else if (uPatternMode == 3) {
                    // Lava / rift pulsing glow striations
                    float vein = 0.75 + 0.25 * sin(vWorldPos.x * 2.2 + vWorldPos.z * 1.7);
                    baseColor *= vein;
                }

                // Hemisphere ambient + key directional diffuse + Blinn-Phong specular
                float hemi = N.y * 0.5 + 0.5;
                vec3 ambient = mix(vec3(0.11, 0.13, 0.17), vec3(0.27, 0.29, 0.34), hemi);
                float diff = max(dot(N, L), 0.0);
                vec3 H = normalize(L + V);
                float spec = pow(max(dot(N, H), 0.0), 28.0) * 0.24;

                // Dynamic combat point light (muzzle flashes, explosions, boss core)
                vec3 pDir = uPointLightPos - vWorldPos;
                float pDist = length(pDir);
                float pAtten = 1.0 / (1.0 + 0.09 * pDist + 0.032 * pDist * pDist);
                float pDiff = max(dot(N, pDir / max(pDist, 0.001)), 0.0);
                vec3 pointContrib = uPointLightColor * pDiff * pAtten * 1.4;

                vec3 lit = baseColor * (ambient + vec3(0.86, 0.84, 0.80) * diff) + vec3(spec) + baseColor * pointContrib;
                lit = mix(lit, baseColor * 1.35, clamp(uEmissive, 0.0, 1.0));

                // Exponential atmospheric fog
                float dist = length(uCameraPos - vWorldPos);
                float fogFactor = clamp(1.0 - exp(-uFogDensity * dist * 1.25), 0.0, 0.92);
                vec3 finalRgb = mix(lit, uFogColor, fogFactor);

                fragColor = vec4(finalRgb, uColor.a);
            }
        """
    }
}
