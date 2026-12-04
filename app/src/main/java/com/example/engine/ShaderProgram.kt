package com.example.engine

import android.opengl.GLES30
import android.util.Log

/**
 * OpenGL ES 3.0 Physically Based Rendering (PBR) Shader Program.
 *
 * Features:
 * - True Linear-Space Cook-Torrance Microfacet BRDF (GGX NDF, Smith-Schlick Geometry, Schlick Fresnel)
 * - Screen-space derivative micro-normal perturbation (dFdx/dFdy) for brushed steel plates, armor bevels,
 *   organic chitin strata, and animated wet rain ripples
 * - Dual-lobe Clearcoat & Wrap-Diffuse Subsurface Scattering (SSS) for organic Abyssal creatures & visors
 * - Procedural 3-band Sky/Horizon/Ground Image-Based Lighting (IBL) with roughness-aware reflection falloff
 * - Up to 4 simultaneous dynamic point lights + directional key light + cool/warm fill + tactical flashlight cone
 * - ACES Filmic Tone Mapping + sRGB Gamma Correction
 */
class ShaderProgram {

    var programId: Int = 0
        private set

    // Transform & Material Uniforms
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
    var uAoStrength: Int = -1
        private set
    var uSubsurface: Int = -1
        private set
    var uClearcoat: Int = -1
        private set

    // Environment & IBL Lighting Uniforms
    var uLightDir: Int = -1
        private set
    var uKeyLightColor: Int = -1
        private set
    var uFillDir: Int = -1
        private set
    var uFillColor: Int = -1
        private set
    var uEnvSkyColor: Int = -1
        private set
    var uEnvHorizonColor: Int = -1
        private set
    var uEnvGroundColor: Int = -1
        private set
    var uExposure: Int = -1
        private set

    // Dynamic Multi-Light Array (4 simultaneous real-time combat/environment lights)
    var uDynLightCount: Int = -1
        private set
    var uDynLightPos: Int = -1
        private set
    var uDynLightColor: Int = -1
        private set

    // Weapon-Mounted Tactical Flashlight Cone
    var uSpotPos: Int = -1
        private set
    var uSpotDir: Int = -1
        private set
    var uSpotColor: Int = -1
        private set

    // Camera, Fog & Weather Uniforms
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

    private val dynPosBuffer = FloatArray(MAX_DYNAMIC_LIGHTS * 3)
    private val dynColorBuffer = FloatArray(MAX_DYNAMIC_LIGHTS * 3)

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
        uAoStrength = GLES30.glGetUniformLocation(programId, "uAoStrength")
        uSubsurface = GLES30.glGetUniformLocation(programId, "uSubsurface")
        uClearcoat = GLES30.glGetUniformLocation(programId, "uClearcoat")

        uLightDir = GLES30.glGetUniformLocation(programId, "uLightDir")
        uKeyLightColor = GLES30.glGetUniformLocation(programId, "uKeyLightColor")
        uFillDir = GLES30.glGetUniformLocation(programId, "uFillDir")
        uFillColor = GLES30.glGetUniformLocation(programId, "uFillColor")
        uEnvSkyColor = GLES30.glGetUniformLocation(programId, "uEnvSkyColor")
        uEnvHorizonColor = GLES30.glGetUniformLocation(programId, "uEnvHorizonColor")
        uEnvGroundColor = GLES30.glGetUniformLocation(programId, "uEnvGroundColor")
        uExposure = GLES30.glGetUniformLocation(programId, "uExposure")

        uDynLightCount = GLES30.glGetUniformLocation(programId, "uDynLightCount")
        uDynLightPos = GLES30.glGetUniformLocation(programId, "uDynLightPos")
        uDynLightColor = GLES30.glGetUniformLocation(programId, "uDynLightColor")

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

    fun applyEnvironmentLighting(profile: EnvironmentLightProfile, camX: Float, camY: Float, camZ: Float, timeSec: Float, rimScale: Float = 1f) {
        GLES30.glUniform3f(uLightDir, profile.keyDir[0], profile.keyDir[1], profile.keyDir[2])
        GLES30.glUniform3f(uKeyLightColor, profile.keyColor[0], profile.keyColor[1], profile.keyColor[2])
        GLES30.glUniform3f(uFillDir, profile.fillDir[0], profile.fillDir[1], profile.fillDir[2])
        GLES30.glUniform3f(uFillColor, profile.fillColor[0], profile.fillColor[1], profile.fillColor[2])
        GLES30.glUniform3f(uEnvSkyColor, profile.envSkyColor[0], profile.envSkyColor[1], profile.envSkyColor[2])
        GLES30.glUniform3f(uEnvHorizonColor, profile.envHorizonColor[0], profile.envHorizonColor[1], profile.envHorizonColor[2])
        GLES30.glUniform3f(uEnvGroundColor, profile.envGroundColor[0], profile.envGroundColor[1], profile.envGroundColor[2])
        GLES30.glUniform1f(uExposure, profile.exposure)
        GLES30.glUniform3f(uCameraPos, camX, camY, camZ)
        GLES30.glUniform3f(uFogColor, profile.fogColor[0], profile.fogColor[1], profile.fogColor[2])
        GLES30.glUniform1f(uFogDensity, profile.fogDensity)
        GLES30.glUniform1f(uTime, timeSec)
        GLES30.glUniform1f(uWetness, profile.wetness)
        GLES30.glUniform1f(uFresnelStrength, profile.rimStrength * rimScale)
    }

    fun applyDynamicLights(lights: Array<PbrDynamicLight>, activeCount: Int) {
        val count = activeCount.coerceIn(0, MAX_DYNAMIC_LIGHTS)
        for (i in 0 until count) {
            val l = lights[i]
            val idx = i * 3
            dynPosBuffer[idx] = l.x
            dynPosBuffer[idx + 1] = l.y
            dynPosBuffer[idx + 2] = l.z
            dynColorBuffer[idx] = l.r
            dynColorBuffer[idx + 1] = l.g
            dynColorBuffer[idx + 2] = l.b
        }
        GLES30.glUniform1i(uDynLightCount, count)
        if (count > 0) {
            GLES30.glUniform3fv(uDynLightPos, count, dynPosBuffer, 0)
            GLES30.glUniform3fv(uDynLightColor, count, dynColorBuffer, 0)
        }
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
        const val MAX_DYNAMIC_LIGHTS = 4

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
                // Safe non-uniform normal matrix (fallback to upper 3x3 if matrix is near-singular)
                mat3 m3 = mat3(uModelMatrix);
                float det3 = determinant(m3);
                mat3 normalMat = abs(det3) > 0.00001 ? transpose(inverse(m3)) : m3;
                vNormal = normalize(normalMat * aNormal + vec3(0.0, 0.00001, 0.0));
                gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
            }
        """

        private const val FRAGMENT_SHADER = """#version 300 es
            precision highp float;

            const float PI = 3.14159265359;
            const int MAX_LIGHTS = 4;

            in vec3 vWorldPos;
            in vec3 vLocalPos;
            in vec3 vNormal;

            uniform vec4 uColor;
            uniform float uEmissive;
            uniform int uPatternMode;
            uniform float uMetallic;
            uniform float uRoughness;
            uniform float uAoStrength;
            uniform float uSubsurface;
            uniform float uClearcoat;

            uniform vec3 uLightDir;
            uniform vec3 uKeyLightColor;
            uniform vec3 uFillDir;
            uniform vec3 uFillColor;
            uniform vec3 uEnvSkyColor;
            uniform vec3 uEnvHorizonColor;
            uniform vec3 uEnvGroundColor;
            uniform float uExposure;

            uniform int uDynLightCount;
            uniform vec3 uDynLightPos[MAX_LIGHTS];
            uniform vec3 uDynLightColor[MAX_LIGHTS];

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

            // --- Cook-Torrance Microfacet PBR Building Blocks ---

            float DistributionGGX(float NdotH, float roughness) {
                float a = max(roughness * roughness, 0.025);
                float a2 = a * a;
                float denom = (NdotH * NdotH * (a2 - 1.0) + 1.0);
                return a2 / max(PI * denom * denom, 0.0001);
            }

            float GeometrySchlickGGX(float NdotV, float roughness) {
                float r = roughness + 1.0;
                float k = (r * r) / 8.0;
                return NdotV / max(NdotV * (1.0 - k) + k, 0.0001);
            }

            float GeometrySmith(float NdotV, float NdotL, float roughness) {
                return GeometrySchlickGGX(NdotV, roughness) * GeometrySchlickGGX(NdotL, roughness);
            }

            vec3 FresnelSchlick(float cosTheta, vec3 F0) {
                return F0 + (1.0 - F0) * pow(clamp(1.0 - cosTheta, 0.0001, 1.0), 5.0);
            }

            vec3 FresnelSchlickRoughness(float cosTheta, vec3 F0, float roughness) {
                return F0 + (max(vec3(1.0 - roughness), F0) - F0) * pow(clamp(1.0 - cosTheta, 0.0001, 1.0), 5.0);
            }

            // Procedural screen-space micro-bump normal perturbation from scalar heightfield
            vec3 perturbNormal(vec3 N, vec3 dPosX, vec3 dPosY, float dHx, float dHy, float strength) {
                vec3 r1 = cross(dPosY, N);
                vec3 r2 = cross(N, dPosX);
                float det = dot(dPosX, r1);
                if (abs(det) < 0.00001) return N;
                vec3 surfGrad = sign(det) * (dHx * r1 + dHy * r2);
                vec3 perturbed = abs(det) * N - strength * surfGrad;
                float lenSq = dot(perturbed, perturbed);
                return lenSq > 0.000001 ? perturbed * inversesqrt(lenSq) : N;
            }

            // Procedural 3-Band Sky/Horizon/Ground IBL Reflection Sampler
            vec3 sampleEnvironmentIBL(vec3 dir, vec3 keyDir, vec3 keyCol, float roughness) {
                float up = clamp(dir.y, -1.0, 1.0);
                vec3 env = up >= 0.0
                    ? mix(uEnvHorizonColor, uEnvSkyColor, pow(max(up, 0.0001), 0.55))
                    : mix(uEnvHorizonColor * 0.72, uEnvGroundColor, pow(max(-up, 0.0001), 0.50));
                // Specular solar/key-light environment lobe for gleaming steel & visors
                float sunAlign = max(dot(dir, keyDir), 0.0001);
                float lobePower = mix(42.0, 3.0, roughness);
                vec3 sunLobe = keyCol * pow(sunAlign, lobePower) * (1.0 - roughness * 0.75) * 0.45;
                return env + sunLobe;
            }

            // Unified PBR Radiance Evaluation for any Directional, Point, or Spot Light
            vec3 evaluatePbrLight(
                vec3 N,
                vec3 V,
                vec3 L,
                vec3 radiance,
                vec3 albedo,
                vec3 F0,
                float metallic,
                float roughness,
                float subsurface,
                float clearcoat
            ) {
                float NdotV = max(dot(N, V), 0.001);
                float NdotL = max(dot(N, L), 0.0);

                vec3 VL = V + L;
                vec3 H = dot(VL, VL) > 0.0001 ? normalize(VL) : N;
                float NdotH = max(dot(N, H), 0.0);
                float HdotV = max(dot(H, V), 0.0);

                // Base Cook-Torrance Specular + Energy-Conserving Diffuse
                vec3 F = FresnelSchlick(HdotV, F0);
                float D = DistributionGGX(NdotH, roughness);
                float G = GeometrySmith(NdotV, NdotL, roughness);
                vec3 spec = (D * G * F) / max(4.0 * NdotV * NdotL, 0.001);

                vec3 kD = (vec3(1.0) - F) * (1.0 - metallic);
                vec3 direct = (kD * albedo / PI + spec) * radiance * NdotL;

                // Dual-Lobe Clearcoat (wet chitin slime, polished visor glass, lacquered armor bevels)
                if (clearcoat > 0.01 && NdotL > 0.0) {
                    float ccRough = mix(0.18, 0.05, clearcoat);
                    float Dcc = DistributionGGX(NdotH, ccRough);
                    float Fcc = 0.04 + 0.96 * pow(clamp(1.0 - HdotV, 0.0001, 1.0), 5.0);
                    direct += vec3(Dcc * Fcc * 0.25 * clearcoat) * radiance * NdotL;
                }

                // Subsurface Scattering (SSS) wrap-diffuse & back-translucency for organic creatures
                if (subsurface > 0.01) {
                    float wrap = clamp((dot(N, L) + 0.48) / 1.48, 0.0, 1.0);
                    vec3 backRaw = L + N * 0.45;
                    vec3 backLightDir = dot(backRaw, backRaw) > 0.0001 ? normalize(backRaw) : L;
                    float backScatter = pow(clamp(dot(V, -backLightDir), 0.0001, 1.0), 3.0);
                    vec3 sssTint = mix(albedo * vec3(1.35, 0.55, 0.35), albedo * 1.4, 0.35);
                    direct += sssTint * radiance * (wrap * 0.32 + backScatter * 0.55) * subsurface;
                }

                return direct;
            }

            // ACES Filmic Tone Mapping Curve (Stephen Hill / Narkowicz approximation)
            vec3 acesToneMap(vec3 x) {
                const float a = 2.51;
                const float b = 0.03;
                const float c = 2.43;
                const float d = 0.59;
                const float e = 0.14;
                return clamp((x * (a * x + b)) / (x * (c * x + d) + e), 0.0, 1.0);
            }

            void main() {
                vec3 geomN = normalize(vNormal);
                vec3 N = geomN;
                vec3 toCam = uCameraPos - vWorldPos;
                vec3 V = dot(toCam, toCam) > 0.0001 ? normalize(toCam) : vec3(0.0, 0.0, 1.0);
                vec3 Lkey = normalize(uLightDir);
                vec3 dPosX = dFdx(vWorldPos);
                vec3 dPosY = dFdy(vWorldPos);

                // Convert sRGB vertex/uniform color to physical Linear Space
                vec3 albedo = pow(max(uColor.rgb, vec3(0.001)), vec3(2.2));
                float metallic = clamp(uMetallic, 0.0, 1.0);
                float roughness = clamp(uRoughness, 0.06, 0.98);
                float ao = clamp(uAoStrength, 0.25, 1.0);
                float subsurface = clamp(uSubsurface, 0.0, 1.0);
                float clearcoat = clamp(uClearcoat, 0.0, 1.0);
                float localEmissive = uEmissive;

                float bumpHeight = 0.0;
                float bumpStrength = 0.0;

                // --- Procedural Micro-Surface PBR Patterns & Normal Perturbation ---
                if (uPatternMode == 1) {
                    // Wet Tactical Asphalt / Foundry Steel Floor with Dynamic Rain Puddle Ripples
                    vec2 tileUv = vWorldPos.xz * 0.25;
                    vec2 g = abs(fract(tileUv) - 0.5);
                    float seam = smoothstep(0.46, 0.495, max(g.x, g.y));
                    float grain = fract(sin(dot(floor(vWorldPos.xz * 2.5), vec2(12.9898, 78.233))) * 43758.5453);
                    float puddleNoise = sin(vWorldPos.x * 0.34 + 0.6) * cos(vWorldPos.z * 0.31 - 0.4) * 0.5 + 0.5;
                    float puddle = smoothstep(0.46, 0.78, puddleNoise) * clamp(uWetness * 1.15, 0.0, 1.0);
                    float ripple = sin(vWorldPos.x * 9.5 + uTime * 7.2) * cos(vWorldPos.z * 9.5 - uTime * 6.4) * puddle;

                    albedo = mix(albedo * (0.86 + 0.18 * grain), albedo * 0.42, seam * 0.65);
                    albedo = mix(albedo, albedo * 0.62, puddle);
                    roughness = mix(0.74, 0.10, puddle);
                    metallic = mix(0.10, 0.35, puddle);
                    clearcoat = max(clearcoat, puddle * 0.85);
                    ao *= (1.0 - seam * 0.35);

                    bumpHeight = -seam * 0.35 + ripple * 0.08 + grain * 0.04 * (1.0 - puddle);
                    bumpStrength = 0.28;
                } else if (uPatternMode == 2) {
                    // Reinforced Concrete / Steel Cover Barriers + Hazard Striping + Weathering
                    float panel = smoothstep(0.44, 0.49, abs(fract((vWorldPos.x + vWorldPos.z) * 0.45) - 0.5));
                    float topWear = smoothstep(0.60, 0.96, geomN.y);
                    float hazard = step(0.76, fract((vWorldPos.x + vWorldPos.z) * 1.5)) * step(vWorldPos.y, 0.28);
                    float microNoise = sin(vWorldPos.x * 16.0) * sin(vWorldPos.y * 18.0) * sin(vWorldPos.z * 16.0) * 0.04;

                    albedo = mix(albedo * (1.0 + microNoise), albedo * 0.58, panel * 0.52);
                    albedo = mix(albedo, vec3(0.55, 0.32, 0.03), hazard * 0.48);
                    albedo = mix(albedo, albedo * 1.25 + vec3(0.03), topWear * 0.42);
                    roughness = mix(roughness, 0.22, uWetness * (0.45 + 0.55 * topWear));
                    clearcoat = max(clearcoat, uWetness * topWear * 0.55);
                    ao *= (1.0 - panel * 0.28);

                    bumpHeight = -panel * 0.45 + microNoise;
                    bumpStrength = 0.25;
                } else if (uPatternMode == 3) {
                    // Molten Volcanic Rift / Energy Conduit Floor
                    float vein = 0.65 + 0.35 * sin(vWorldPos.x * 2.5 + uTime * 2.8 + cos(vWorldPos.z * 2.1 - uTime * 1.9));
                    albedo *= vein * 1.35;
                    localEmissive = max(localEmissive, 0.85 * vein);
                } else if (uPatternMode == 4) {
                    // Gears-of-War Heavy Brushed Titanium & Chamfered Military Armor Plating
                    float brushed = sin(vLocalPos.x * 58.0 + vLocalPos.y * 16.0) * 0.035 +
                                    sin(vLocalPos.z * 48.0 - vLocalPos.y * 12.0) * 0.025;
                    float seamY = smoothstep(0.44, 0.492, abs(fract(vLocalPos.y * 2.3) - 0.5));
                    float seamX = smoothstep(0.45, 0.494, abs(fract(vLocalPos.x * 2.1 + 0.25) - 0.5));
                    float panelGroove = max(seamY, seamX);

                    // Bevel edge-wear: angled chamfer normals expose bare polished silver-titanium edge glint
                    float bevelEdge = smoothstep(0.28, 0.72, abs(geomN.x * geomN.y) + abs(geomN.y * geomN.z) + abs(geomN.x * geomN.z));
                    // Subtle rain sheen on upward-facing armor shoulders & helmets
                    float rainCoat = clamp(geomN.y * 0.6 + 0.4, 0.0, 1.0) * uWetness;

                    albedo = albedo * (1.0 + brushed - panelGroove * 0.38);
                    albedo = mix(albedo, vec3(0.48, 0.52, 0.58), bevelEdge * 0.32);
                    metallic = clamp(max(metallic, 0.78) + bevelEdge * 0.14 - panelGroove * 0.25, 0.0, 1.0);
                    roughness = clamp(mix(roughness, 0.14, bevelEdge * 0.65 + rainCoat * 0.45) + panelGroove * 0.25, 0.08, 0.92);
                    clearcoat = max(clearcoat, bevelEdge * 0.35 + rainCoat * 0.65);
                    ao *= (1.0 - panelGroove * 0.42);

                    bumpHeight = brushed * 0.4 - panelGroove * 0.55 + bevelEdge * 0.15;
                    bumpStrength = 0.32;
                } else if (uPatternMode == 5) {
                    // Organic Abyssal Chitin Exoskeleton + Pulsing Vascular Bioluminescent Veins
                    float ridge = sin(vLocalPos.y * 28.0 + abs(vLocalPos.x) * 12.0 + sin(vLocalPos.z * 14.0) * 0.8) * 0.5 + 0.5;
                    float pores = sin(vLocalPos.x * 40.0) * cos(vLocalPos.y * 34.0) * sin(vLocalPos.z * 40.0) * 0.06;
                    float veinWave = sin(vLocalPos.x * 16.0 + vLocalPos.z * 16.0 - uTime * 3.1 + ridge * 2.2) * 0.5 + 0.5;
                    float vein = smoothstep(0.82, 0.98, veinWave);

                    albedo = albedo * (0.72 + 0.38 * ridge + pores);
                    vec3 veinGlow = mix(vec3(0.95, 0.22, 0.05), vec3(0.55, 0.16, 0.98), clamp(uColor.b * 1.4, 0.0, 1.0));
                    albedo += veinGlow * vein * 0.28;
                    localEmissive = max(localEmissive, vein * 0.32);

                    // Organic chitin is semi-dielectric with glossy wet clearcoat and subsurface glow
                    roughness = mix(0.46, 0.18, ridge * 0.7 + uWetness * 0.3);
                    subsurface = max(subsurface, 0.38 + vein * 0.35);
                    clearcoat = max(clearcoat, 0.55 + ridge * 0.25 + uWetness * 0.20);
                    ao *= (0.78 + 0.22 * ridge);

                    bumpHeight = ridge * 0.45 + pores + vein * 0.18;
                    bumpStrength = 0.42;
                } else if (uPatternMode == 6) {
                    // Optical Combat Visor Glass / Glowing COG Armor Energy Cell
                    float scan = 0.86 + 0.14 * sin(vLocalPos.y * 42.0 - uTime * 5.2);
                    float viewFresnel = pow(clamp(1.0 - max(dot(geomN, V), 0.0), 0.0001, 1.0), 2.5);
                    albedo = albedo * scan + vec3(0.45, 0.72, 0.95) * viewFresnel * 0.35;
                    roughness = 0.07;
                    metallic = 0.92;
                    clearcoat = 1.0;
                    localEmissive = max(localEmissive, 0.92);
                }

                // Evaluate height derivatives unconditionally outside branches for 100% GLES 3.0 spec safety
                float dHx = dFdx(bumpHeight);
                float dHy = dFdy(bumpHeight);
                if (bumpStrength > 0.001) {
                    N = perturbNormal(geomN, dPosX, dPosY, dHx, dHy, bumpStrength);
                }

                // Physically Based Base Reflectivity F0 (0.04 dielectric -> albedo for metals)
                vec3 F0 = mix(vec3(0.04), albedo, metallic);
                float NdotV = max(dot(N, V), 0.001);

                // --- 1. Image-Based Lighting (IBL) Ambient Irradiance + Specular Environment Reflection ---
                vec3 F_ibl = FresnelSchlickRoughness(NdotV, F0, roughness);
                vec3 kD_ibl = (vec3(1.0) - F_ibl) * (1.0 - metallic);

                float hemi = N.y * 0.5 + 0.5;
                vec3 irradiance = mix(uEnvGroundColor, mix(uEnvHorizonColor, uEnvSkyColor, hemi), clamp(hemi * 1.15, 0.0, 1.0));
                vec3 diffuseIBL = kD_ibl * irradiance * albedo;

                vec3 R = reflect(-V, N);
                vec3 prefilteredEnv = sampleEnvironmentIBL(R, Lkey, uKeyLightColor, roughness);
                // Split-sum BRDF LUT fast analytical fit (Karis / Lazarov mobile PBR)
                vec2 envBRDF = vec2(1.0 - roughness * 0.45, roughness * 0.25);
                vec3 specIBL = prefilteredEnv * (F_ibl * envBRDF.x + envBRDF.y) * (0.65 + metallic * 0.65);

                // Clearcoat IBL reflection lobe (gives polished armor edges & wet chitin crisp sky specular!)
                if (clearcoat > 0.01) {
                    vec3 ccEnv = sampleEnvironmentIBL(R, Lkey, uKeyLightColor, 0.08);
                    float Fcc_ibl = 0.04 + 0.96 * pow(clamp(1.0 - NdotV, 0.0001, 1.0), 5.0);
                    specIBL += ccEnv * Fcc_ibl * clearcoat * 0.55;
                }

                // Subtle height-grounded cavity ambient occlusion
                float groundContactAo = clamp(0.68 + vWorldPos.y * 0.16, 0.68, 1.0);
                vec3 ambientPbr = (diffuseIBL + specIBL) * ao * groundContactAo;

                // --- 2. Primary Directional Key Light + Secondary Environment Bounce Fill ---
                vec3 Lo = evaluatePbrLight(N, V, Lkey, uKeyLightColor, albedo, F0, metallic, roughness, subsurface, clearcoat);
                vec3 Lfill = normalize(uFillDir);
                Lo += evaluatePbrLight(N, V, Lfill, uFillColor, albedo, F0, metallic, roughness, subsurface * 0.85, clearcoat * 0.5);

                // --- 3. Multi-Light Dynamic Environment Array (Muzzle Flashes, Explosions, Lava, Boss Cores) ---
                for (int i = 0; i < MAX_LIGHTS; i++) {
                    if (i >= uDynLightCount) break;
                    vec3 toLight = uDynLightPos[i] - vWorldPos;
                    float distSq = dot(toLight, toLight);
                    float dist = sqrt(max(distSq, 0.0001));
                    vec3 Ldyn = toLight / dist;
                    float atten = 1.0 / (1.0 + 0.09 * dist + 0.032 * distSq);
                    vec3 dynRad = uDynLightColor[i] * atten * 2.25;
                    Lo += evaluatePbrLight(N, V, Ldyn, dynRad, albedo, F0, metallic, roughness, subsurface, clearcoat);
                }

                // --- 4. Weapon-Mounted Volumetric Tactical Flashlight Spotlight Cone ---
                vec3 toFrag = vWorldPos - uSpotPos;
                float sDistSq = dot(toFrag, toFrag);
                float sDist = sqrt(max(sDistSq, 0.0001));
                vec3 sVec = toFrag / sDist;
                float spotCos = dot(sVec, normalize(uSpotDir));
                float cone = smoothstep(0.84, 0.96, spotCos);
                if (cone > 0.001) {
                    float sAtten = 1.0 / (1.0 + 0.055 * sDist + 0.016 * sDistSq);
                    vec3 spotRad = uSpotColor * cone * sAtten * 2.15;
                    Lo += evaluatePbrLight(N, V, -sVec, spotRad, albedo, F0, metallic, roughness, subsurface, clearcoat);
                }

                // --- 5. Atmospheric Fresnel Rim Highlight (Sculpted Silhouette Readability) ---
                float rimPow = pow(clamp(1.0 - NdotV, 0.0001, 1.0), 3.0) * uFresnelStrength;
                vec3 rimTint = mix(uEnvHorizonColor * 1.4, uEnvSkyColor * 1.6, clamp(N.y * 0.5 + 0.5, 0.0, 1.0));
                vec3 rimLight = rimTint * rimPow * (0.45 + metallic * 0.55 + clearcoat * 0.35);

                // --- 6. HDR Linear Composition + Emissive Self-Illumination ---
                vec3 hdrColor = ambientPbr + Lo + rimLight;
                vec3 emissiveColor = albedo * (1.85 + localEmissive * 1.25);
                hdrColor = mix(hdrColor, emissiveColor, clamp(localEmissive, 0.0, 1.0));

                // --- 7. ACES Filmic Tone Mapping & Gamma Correction ---
                vec3 mapped = acesToneMap(max(hdrColor * uExposure, vec3(0.0)));
                vec3 srgbColor = pow(max(mapped, vec3(0.0001)), vec3(1.0 / 2.2));

                // --- 8. Volumetric Height-Blended Atmospheric Fog ---
                float camDist = length(uCameraPos - vWorldPos);
                float heightFade = clamp(1.14 - vWorldPos.y * 0.038, 0.64, 1.14);
                float fogFactor = clamp(1.0 - exp(-uFogDensity * camDist * 1.22 * heightFade), 0.0, 0.92);
                vec3 finalRgb = mix(srgbColor, uFogColor, fogFactor);

                fragColor = vec4(finalRgb, uColor.a);
            }
        """
    }
}
