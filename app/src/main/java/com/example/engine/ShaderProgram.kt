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
    var uSpotPos: Int = -1
        private set
    var uSpotDir: Int = -1
        private set
    var uSpotColor: Int = -1
        private set
    var uCameraPos: Int = -1
        private set
    var uFogColor: Int = -1
        private set
    var uFogDensity: Int = -1
        private set
    var uTime: Int = -1
        private set
    var uWetness: Int = -1
        private set
    var uFresnelStrength: Int = -1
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
        uSpotPos = GLES30.glGetUniformLocation(programId, "uSpotPos")
        uSpotDir = GLES30.glGetUniformLocation(programId, "uSpotDir")
        uSpotColor = GLES30.glGetUniformLocation(programId, "uSpotColor")
        uCameraPos = GLES30.glGetUniformLocation(programId, "uCameraPos")
        uFogColor = GLES30.glGetUniformLocation(programId, "uFogColor")
        uFogDensity = GLES30.glGetUniformLocation(programId, "uFogDensity")
        uTime = GLES30.glGetUniformLocation(programId, "uTime")
        uWetness = GLES30.glGetUniformLocation(programId, "uWetness")
        uFresnelStrength = GLES30.glGetUniformLocation(programId, "uFresnelStrength")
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
            uniform vec3 uSpotPos;
            uniform vec3 uSpotDir;
            uniform vec3 uSpotColor;
            uniform vec3 uCameraPos;
            uniform vec3 uFogColor;
            uniform float uFogDensity;
            uniform float uTime;
            uniform float uWetness;
            uniform float uFresnelStrength;

            out vec4 fragColor;

            void main() {
                vec3 N = normalize(vNormal);
                vec3 V = normalize(uCameraPos - vWorldPos);
                vec3 L = normalize(uLightDir);

                vec3 baseColor = uColor.rgb;
                float specPower = 28.0;
                float specIntensity = 0.24;

                if (uPatternMode == 1) {
                    // Wet urban/foundry floor tiles + animated rain puddles
                    vec2 g = abs(fract(vWorldPos.xz * 0.25) - 0.5);
                    float line = step(0.47, max(g.x, g.y));
                    float noise = fract(sin(dot(floor(vWorldPos.xz * 1.5), vec2(12.9898, 78.233))) * 43758.5453);
                    float puddle = smoothstep(0.55, 0.85, sin(vWorldPos.x * 0.35) * cos(vWorldPos.z * 0.35) * 0.5 + 0.5) * uWetness;
                    float ripple = 0.03 * sin(vWorldPos.x * 7.0 + uTime * 6.0) * puddle;
                    baseColor = mix(baseColor * (0.88 + 0.14 * noise), baseColor * 0.52, line * 0.58);
                    baseColor = mix(baseColor, baseColor * 0.72 + vec3(0.05, 0.07, 0.10), puddle);
                    specPower = mix(24.0, 64.0, puddle);
                    specIntensity = mix(0.18, 0.68, puddle) + ripple;
                } else if (uPatternMode == 2) {
                    // Reinforced concrete/steel cover ribs + top edge specular bevel
                    float panel = step(0.46, abs(fract(vWorldPos.x * 0.5 + vWorldPos.z * 0.5) - 0.5));
                    float topEdge = smoothstep(0.65, 0.95, N.y);
                    float stripe = step(0.82, fract((vWorldPos.x + vWorldPos.z) * 1.4)) * step(vWorldPos.y, 0.26);
                    baseColor = mix(baseColor, baseColor * 0.70, panel * 0.45);
                    baseColor = mix(baseColor, vec3(0.75, 0.55, 0.15), stripe * 0.35);
                    baseColor += vec3(0.08, 0.09, 0.11) * topEdge;
                    specIntensity = 0.28 + uWetness * 0.22;
                } else if (uPatternMode == 3) {
                    // Animated molten lava / psionic rift veins
                    float vein = 0.68 + 0.32 * sin(vWorldPos.x * 2.4 + uTime * 2.6 + cos(vWorldPos.z * 1.9 - uTime * 1.8));
                    baseColor *= vein;
                }

                // Hemisphere ambient + key directional diffuse + Blinn-Phong specular
                float hemi = N.y * 0.5 + 0.5;
                vec3 ambient = mix(vec3(0.10, 0.12, 0.16), vec3(0.26, 0.29, 0.35), hemi);
                float diff = max(dot(N, L), 0.0);
                vec3 H = normalize(L + V);
                float spec = pow(max(dot(N, H), 0.0), specPower) * specIntensity;

                // Dynamic combat point light (muzzle flash, explosions, boss telegraph)
                vec3 pDir = uPointLightPos - vWorldPos;
                float pDist = length(pDir);
                float pAtten = 1.0 / (1.0 + 0.085 * pDist + 0.028 * pDist * pDist);
                float pDiff = max(dot(N, pDir / max(pDist, 0.001)), 0.0);
                vec3 pointContrib = uPointLightColor * pDiff * pAtten * 1.5;

                // Tactical weapon-mounted flashlight spotlight cone
                vec3 toFrag = vWorldPos - uSpotPos;
                float sDist = length(toFrag);
                vec3 sVec = toFrag / max(sDist, 0.001);
                float cone = smoothstep(0.84, 0.96, dot(sVec, normalize(uSpotDir)));
                float sAtten = 1.0 / (1.0 + 0.06 * sDist + 0.015 * sDist * sDist);
                float sDiff = max(dot(N, -sVec), 0.0);
                vec3 spotContrib = uSpotColor * cone * sDiff * sAtten * 1.35;

                // Atmospheric Fresnel rim lighting for silhouette readability in heavy fog
                float fresnel = pow(1.0 - max(dot(N, V), 0.0), 3.0) * uFresnelStrength;
                vec3 rimLight = (uFogColor * 1.55 + vec3(0.08, 0.12, 0.18)) * fresnel;

                vec3 lit = baseColor * (ambient + vec3(0.86, 0.85, 0.82) * diff)
                    + vec3(spec)
                    + baseColor * (pointContrib + spotContrib)
                    + rimLight;
                lit = mix(lit, baseColor * 1.42, clamp(uEmissive, 0.0, 1.0));

                // Volumetric exponential height-blended atmospheric fog
                float dist = length(uCameraPos - vWorldPos);
                float heightFade = clamp(1.15 - vWorldPos.y * 0.04, 0.65, 1.15);
                float fogFactor = clamp(1.0 - exp(-uFogDensity * dist * 1.25 * heightFade), 0.0, 0.92);
                vec3 finalRgb = mix(lit, uFogColor, fogFactor);

                fragColor = vec4(finalRgb, uColor.a);
            }
        """
    }
}
