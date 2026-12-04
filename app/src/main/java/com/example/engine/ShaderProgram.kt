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
    var uMetallic: Int = -1
        private set
    var uRoughness: Int = -1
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
        uMetallic = GLES30.glGetUniformLocation(programId, "uMetallic")
        uRoughness = GLES30.glGetUniformLocation(programId, "uRoughness")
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
            out vec3 vLocalPos;
            out vec3 vNormal;

            void main() {
                vec4 worldPos = uModelMatrix * vec4(aPosition, 1.0);
                vWorldPos = worldPos.xyz;
                vLocalPos = aPosition;
                vNormal = normalize(mat3(uModelMatrix) * aNormal);
                gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
            }
        """

        private const val FRAGMENT_SHADER = """#version 300 es
            precision mediump float;

            in vec3 vWorldPos;
            in vec3 vLocalPos;
            in vec3 vNormal;

            uniform vec4 uColor;
            uniform float uEmissive;
            uniform int uPatternMode;
            uniform float uMetallic;
            uniform float uRoughness;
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

            float ggxSpec(vec3 N, vec3 V, vec3 L, float rough) {
                vec3 H = normalize(L + V);
                float ndh = max(dot(N, H), 0.0);
                float a = max(rough * rough, 0.03);
                float a2 = a * a;
                float denom = (ndh * ndh * (a2 - 1.0) + 1.0);
                return a2 / max(3.14159 * denom * denom, 0.001);
            }

            void main() {
                vec3 N = normalize(vNormal);
                vec3 V = normalize(uCameraPos - vWorldPos);
                vec3 L = normalize(uLightDir);

                vec3 baseColor = uColor.rgb;
                float metallic = clamp(uMetallic, 0.0, 1.0);
                float roughness = clamp(uRoughness, 0.08, 1.0);
                float localEmissive = uEmissive;

                if (uPatternMode == 1) {
                    // Wet urban/foundry floor tiles + animated rain puddles
                    vec2 g = abs(fract(vWorldPos.xz * 0.25) - 0.5);
                    float line = step(0.47, max(g.x, g.y));
                    float noise = fract(sin(dot(floor(vWorldPos.xz * 1.5), vec2(12.9898, 78.233))) * 43758.5453);
                    float puddle = smoothstep(0.55, 0.85, sin(vWorldPos.x * 0.35) * cos(vWorldPos.z * 0.35) * 0.5 + 0.5) * uWetness;
                    float ripple = 0.03 * sin(vWorldPos.x * 7.0 + uTime * 6.0) * puddle;
                    baseColor = mix(baseColor * (0.88 + 0.14 * noise), baseColor * 0.52, line * 0.58);
                    baseColor = mix(baseColor, baseColor * 0.72 + vec3(0.05, 0.07, 0.10), puddle);
                    roughness = mix(0.68, 0.16, puddle) - ripple;
                    metallic = mix(0.08, 0.45, puddle);
                } else if (uPatternMode == 2) {
                    // Reinforced concrete/steel cover ribs + hazard edge wear
                    float panel = step(0.46, abs(fract(vWorldPos.x * 0.5 + vWorldPos.z * 0.5) - 0.5));
                    float topEdge = smoothstep(0.65, 0.95, N.y);
                    float stripe = step(0.82, fract((vWorldPos.x + vWorldPos.z) * 1.4)) * step(vWorldPos.y, 0.26);
                    baseColor = mix(baseColor, baseColor * 0.70, panel * 0.45);
                    baseColor = mix(baseColor, vec3(0.75, 0.55, 0.15), stripe * 0.35);
                    baseColor += vec3(0.08, 0.09, 0.11) * topEdge;
                    roughness = mix(0.55, 0.30, uWetness);
                } else if (uPatternMode == 3) {
                    // Animated molten lava / psionic rift veins
                    float vein = 0.68 + 0.32 * sin(vWorldPos.x * 2.4 + uTime * 2.6 + cos(vWorldPos.z * 1.9 - uTime * 1.8));
                    baseColor *= vein;
                } else if (uPatternMode == 4) {
                    // PBR Brushed Gunmetal & Chamfered COG-Style Heavy Military Armor Plating
                    float brushed = sin(vLocalPos.x * 42.0 + vLocalPos.y * 14.0) * 0.045;
                    float seamY = smoothstep(0.44, 0.49, abs(fract(vLocalPos.y * 2.4) - 0.5));
                    float seamX = smoothstep(0.45, 0.495, abs(fract(vLocalPos.x * 2.1 + 0.25) - 0.5));
                    float seam = max(seamY, seamX) * 0.35;
                    // Chamfer bevel highlight (normals near 45 deg bevel angles catch crisp edge-wear)
                    float bevelEdge = smoothstep(0.32, 0.72, abs(N.x * N.y) + abs(N.y * N.z) + abs(N.x * N.z));
                    baseColor = baseColor * (1.0 + brushed - seam) + vec3(0.14, 0.15, 0.18) * bevelEdge * 0.65;
                    metallic = max(metallic, 0.74);
                    roughness = mix(min(roughness, 0.34), 0.18, bevelEdge);
                } else if (uPatternMode == 5) {
                    // Organic Abyssal Chitin Carapace + Pulsing Bioluminescent Veins
                    float ribs = sin(vLocalPos.y * 26.0 + abs(vLocalPos.x) * 10.0) * 0.5 + 0.5;
                    float vein = smoothstep(0.84, 0.98, sin(vLocalPos.x * 16.0 + vLocalPos.z * 16.0 + uTime * 2.8) * 0.5 + 0.5);
                    baseColor = baseColor * (0.76 + 0.34 * ribs) + vec3(0.95, 0.30, 0.14) * vein * 0.24;
                    metallic = max(metallic, 0.28);
                    roughness = mix(0.42, 0.20, ribs);
                } else if (uPatternMode == 6) {
                    // Illuminated Tactical Armor LED Cell / Optical Helmet Visor Glass
                    float scan = 0.84 + 0.16 * sin(vLocalPos.y * 36.0 - uTime * 4.5);
                    float glassGlint = pow(1.0 - max(dot(N, V), 0.0), 2.2) * 0.55;
                    baseColor = baseColor * scan + vec3(0.75, 0.92, 1.0) * glassGlint;
                    roughness = 0.10;
                    metallic = 0.90;
                    localEmissive = max(localEmissive, 0.92);
                }

                // Schlick Fresnel F0 & Metallic/Dielectric PBR Balance
                float ndv = max(dot(N, V), 0.0);
                float ndl = max(dot(N, L), 0.0);
                vec3 F0 = mix(vec3(0.04), baseColor, metallic);
                vec3 F = F0 + (1.0 - F0) * pow(1.0 - ndv, 4.0);

                // Hemisphere environment ambient + metallic sky reflection approximation
                float hemi = N.y * 0.5 + 0.5;
                vec3 envGround = vec3(0.11, 0.13, 0.17);
                vec3 envSky = vec3(0.32, 0.37, 0.46);
                vec3 ambientEnv = mix(envGround, envSky, hemi);

                vec3 R = reflect(-V, N);
                float reflHemi = R.y * 0.5 + 0.5;
                vec3 envReflect = mix(uFogColor * 0.85, vec3(0.68, 0.76, 0.88), reflHemi) * (1.0 - roughness * 0.65);

                // Primary directional key light (GGX Specular + Diffuse)
                float D = ggxSpec(N, V, L, roughness);
                vec3 kD = (1.0 - F) * (1.0 - metallic * 0.75);
                vec3 keyDiffuse = kD * baseColor * (ambientEnv + vec3(0.95, 0.93, 0.88) * ndl);
                vec3 keySpec = F * D * ndl * 0.58;

                // Secondary subtle cool fill light from opposite azimuth for 3D armor readability
                vec3 Lfill = normalize(vec3(-0.65, 0.35, -0.55));
                float fillDiff = max(dot(N, Lfill), 0.0);
                vec3 fillContrib = kD * baseColor * vec3(0.24, 0.32, 0.44) * fillDiff;

                // Dynamic combat point light (muzzle flash, explosions, showcase rim light)
                vec3 pDir = uPointLightPos - vWorldPos;
                float pDist = length(pDir);
                vec3 pVec = pDir / max(pDist, 0.001);
                float pAtten = 1.0 / (1.0 + 0.08 * pDist + 0.025 * pDist * pDist);
                float pDiff = max(dot(N, pVec), 0.0);
                float pSpec = ggxSpec(N, V, pVec, roughness) * 0.35;
                vec3 pointContrib = (kD * baseColor * pDiff + F * pSpec * pDiff) * uPointLightColor * pAtten * 1.55;

                // Tactical weapon-mounted flashlight spotlight cone
                vec3 toFrag = vWorldPos - uSpotPos;
                float sDist = length(toFrag);
                vec3 sVec = toFrag / max(sDist, 0.001);
                float cone = smoothstep(0.84, 0.96, dot(sVec, normalize(uSpotDir)));
                float sAtten = 1.0 / (1.0 + 0.06 * sDist + 0.015 * sDist * sDist);
                float sDiff = max(dot(N, -sVec), 0.0);
                vec3 spotContrib = (kD * baseColor * sDiff + F * 0.25 * sDiff) * uSpotColor * cone * sAtten * 1.35;

                // Atmospheric Fresnel Rim Light (makes sculpted pauldrons & helmets pop in heavy fog!)
                float rimPow = pow(1.0 - ndv, 2.8) * uFresnelStrength;
                vec3 rimLight = (uFogColor * 1.45 + vec3(0.14, 0.20, 0.28)) * rimPow;

                vec3 lit = keyDiffuse + keySpec + fillContrib + envReflect * F * (0.35 + metallic * 0.55)
                    + pointContrib + spotContrib + rimLight;
                lit = mix(lit, baseColor * 1.45, clamp(localEmissive, 0.0, 1.0));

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
