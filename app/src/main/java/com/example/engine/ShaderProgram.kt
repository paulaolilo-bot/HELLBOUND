package com.example.engine

import android.opengl.GLES30
import android.util.Log

/**
 * OpenGL ES 3.0 High-Fidelity Textured PBR Shader Program.
 *
 * Features:
 * - Real High-Resolution Texture Sampling (Mesh UV, World-Space Triplanar 4K Architecture, 360° Skybox Dome)
 * - Texture-Luminance Micro-Normal Relief Perturbation (dFdx/dFdy) so concrete cracks, asphalt gravel,
 *   Kevlar weave, gunmetal scratches, and organic flesh veins react realistically to all dynamic lights
 * - True Linear-Space Cook-Torrance Microfacet BRDF (GGX NDF, Smith-Schlick Geometry, Schlick Fresnel)
 * - Photorealistic Human Dermal Subsurface Scattering (patternMode = 7) & Ripstop Cloth Sheen (patternMode = 8)
 * - Dual-lobe Clearcoat & Organic SSS for Abyssal creatures and wet rain-slicked surfaces
 * - Procedural 3-band Sky/Horizon/Ground IBL + up to 4 real-time dynamic lights + tactical flashlight cone
 * - ACES Filmic Tone Mapping + sRGB Gamma Correction + Height-Blended Atmospheric Fog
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

    // High-Resolution Texture Uniforms
    var uTexAlbedo: Int = -1
        private set
    var uTexMode: Int = -1
        private set
    var uUvScale: Int = -1
        private set
    var uTexBlend: Int = -1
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

    // Dynamic Multi-Light Array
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

        uTexAlbedo = GLES30.glGetUniformLocation(programId, "uTexAlbedo")
        uTexMode = GLES30.glGetUniformLocation(programId, "uTexMode")
        uUvScale = GLES30.glGetUniformLocation(programId, "uUvScale")
        uTexBlend = GLES30.glGetUniformLocation(programId, "uTexBlend")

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
        if (programId != 0) {
            GLES30.glUseProgram(programId)
            GLES30.glUniform1i(uTexAlbedo, 0)
        }
    }

    fun setTextureState(texMode: Int, uvScaleX: Float = 1f, uvScaleY: Float = 1f, texBlend: Float = 0.85f) {
        GLES30.glUniform1i(uTexMode, texMode)
        GLES30.glUniform2f(uUvScale, uvScaleX, uvScaleY)
        GLES30.glUniform1f(uTexBlend, texBlend)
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

        const val TEX_MODE_NONE = 0
        const val TEX_MODE_MESH_UV = 1
        const val TEX_MODE_TRIPLANAR_WORLD = 2
        const val TEX_MODE_SKYBOX = 3

        private const val VERTEX_SHADER = """#version 300 es
            precision highp float;
            layout(location = 0) in vec3 aPosition;
            layout(location = 1) in vec3 aNormal;
            layout(location = 2) in vec2 aTexCoord;

            uniform mat4 uMvpMatrix;
            uniform mat4 uModelMatrix;

            out vec3 vWorldPos;
            out vec3 vLocalPos;
            out vec3 vNormal;
            out vec2 vTexCoord;

            void main() {
                vec4 worldPos = uModelMatrix * vec4(aPosition, 1.0);
                vWorldPos = worldPos.xyz;
                vLocalPos = aPosition;
                vTexCoord = aTexCoord;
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
            in vec2 vTexCoord;

            uniform sampler2D uTexAlbedo;
            uniform int uTexMode;
            uniform vec2 uUvScale;
            uniform float uTexBlend;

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

            // World-space triplanar sampling eliminates UV stretching on any building, wall, road, or cover block
            vec3 sampleTriplanar(vec3 worldPos, vec3 worldNormal, vec2 scale) {
                vec3 w = abs(worldNormal);
                w = pow(max(w, vec3(0.0001)), vec3(4.0));
                w /= max(w.x + w.y + w.z, 0.0001);
                vec3 tx = texture(uTexAlbedo, worldPos.zy * scale).rgb;
                vec3 ty = texture(uTexAlbedo, worldPos.xz * scale).rgb;
                vec3 tz = texture(uTexAlbedo, worldPos.xy * scale).rgb;
                return tx * w.x + ty * w.y + tz * w.z;
            }

            vec3 sampleEnvironmentIBL(vec3 dir, vec3 keyDir, vec3 keyCol, float roughness) {
                float up = clamp(dir.y, -1.0, 1.0);
                vec3 env = up >= 0.0
                    ? mix(uEnvHorizonColor, uEnvSkyColor, pow(max(up, 0.0001), 0.55))
                    : mix(uEnvHorizonColor * 0.72, uEnvGroundColor, pow(max(-up, 0.0001), 0.50));
                float sunAlign = max(dot(dir, keyDir), 0.0001);
                float lobePower = mix(42.0, 3.0, roughness);
                vec3 sunLobe = keyCol * pow(sunAlign, lobePower) * (1.0 - roughness * 0.75) * 0.45;
                return env + sunLobe;
            }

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

                vec3 F = FresnelSchlick(HdotV, F0);
                float D = DistributionGGX(NdotH, roughness);
                float G = GeometrySmith(NdotV, NdotL, roughness);
                vec3 spec = (D * G * F) / max(4.0 * NdotV * NdotL, 0.001);

                vec3 kD = (vec3(1.0) - F) * (1.0 - metallic);
                vec3 direct = (kD * albedo / PI + spec) * radiance * NdotL;

                if (clearcoat > 0.01 && NdotL > 0.0) {
                    float ccRough = mix(0.20, 0.05, clearcoat);
                    float Dcc = DistributionGGX(NdotH, ccRough);
                    float Fcc = 0.04 + 0.96 * pow(clamp(1.0 - HdotV, 0.0001, 1.0), 5.0);
                    direct += vec3(Dcc * Fcc * 0.25 * clearcoat) * radiance * NdotL;
                }

                if (subsurface > 0.01) {
                    float wrap = clamp((dot(N, L) + 0.50) / 1.50, 0.0, 1.0);
                    vec3 backRaw = L + N * 0.42;
                    vec3 backLightDir = dot(backRaw, backRaw) > 0.0001 ? normalize(backRaw) : L;
                    float backScatter = pow(clamp(dot(V, -backLightDir), 0.0001, 1.0), 2.8);
                    vec3 sssTint = mix(albedo * vec3(1.38, 0.62, 0.42), albedo * 1.35, 0.30);
                    direct += sssTint * radiance * (wrap * 0.34 + backScatter * 0.48) * subsurface;
                }

                return direct;
            }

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
                vec3 dPosX = dFdx(vWorldPos);
                vec3 dPosY = dFdy(vWorldPos);

                // --- 360° Panoramic Skybox Dome Fast Path ---
                if (uTexMode == 3) {
                    vec3 skySample = texture(uTexAlbedo, vTexCoord * uUvScale).rgb;
                    vec3 tintedSky = skySample * uColor.rgb * 1.25;
                    // Blend lower horizon smoothly into biome atmospheric fog
                    float elev = clamp((vLocalPos.y + 0.08) * 2.4, 0.0, 1.0);
                    vec3 skyFinal = mix(uFogColor, tintedSky, smoothstep(0.0, 0.55, elev));
                    fragColor = vec4(skyFinal, 1.0);
                    return;
                }

                vec3 N = geomN;
                vec3 toCam = uCameraPos - vWorldPos;
                vec3 V = dot(toCam, toCam) > 0.0001 ? normalize(toCam) : vec3(0.0, 0.0, 1.0);
                vec3 Lkey = normalize(uLightDir);

                // Sample real high-resolution photographic texture when active
                vec3 texSampleSrgb = vec3(1.0);
                float texLum = 0.5;
                if (uTexMode == 1) {
                    texSampleSrgb = texture(uTexAlbedo, vTexCoord * uUvScale).rgb;
                    texLum = dot(texSampleSrgb, vec3(0.299, 0.587, 0.114));
                } else if (uTexMode == 2) {
                    texSampleSrgb = sampleTriplanar(vWorldPos, geomN, uUvScale);
                    texLum = dot(texSampleSrgb, vec3(0.299, 0.587, 0.114));
                }

                vec3 baseLinear = pow(max(uColor.rgb, vec3(0.001)), vec3(2.2));
                vec3 texLinear = pow(max(texSampleSrgb, vec3(0.001)), vec3(2.2));

                // Multiply/blend real photographic texture detail with material tint while preserving rich texture contrast
                vec3 albedo = uTexMode == 0
                    ? baseLinear
                    : mix(baseLinear, texLinear * mix(vec3(1.0), baseLinear * 1.75, 0.48), clamp(uTexBlend, 0.0, 1.0));

                float metallic = clamp(uMetallic, 0.0, 1.0);
                float roughness = clamp(uRoughness, 0.06, 0.98);
                float ao = clamp(uAoStrength, 0.25, 1.0);
                float subsurface = clamp(uSubsurface, 0.0, 1.0);
                float clearcoat = clamp(uClearcoat, 0.0, 1.0);
                float localEmissive = uEmissive;

                // Texture-driven heightfield + cavity AO (cracks & crevices darken and roughen realistically!)
                float bumpHeight = (uTexMode > 0) ? (texLum - 0.5) * 1.15 : 0.0;
                float bumpStrength = (uTexMode > 0) ? 0.55 : 0.0;
                if (uTexMode > 0) {
                    ao *= mix(0.68, 1.06, clamp(texLum * 1.25, 0.0, 1.0));
                    roughness = clamp(roughness + (0.5 - texLum) * 0.26, 0.08, 0.96);
                }

                // --- Specialized Surface Micro-Detail Enhancements ---
                if (uPatternMode == 1) {
                    // Rain-slicked textured asphalt road with reflective dynamic puddles & raindrop ripples
                    float puddleNoise = sin(vWorldPos.x * 0.30 + 0.5) * cos(vWorldPos.z * 0.27 - 0.4) * 0.5 + 0.5;
                    float microPuddle = smoothstep(0.42, 0.76, puddleNoise + (0.45 - texLum) * 0.35) * clamp(uWetness * 1.25, 0.0, 1.0);
                    float ripple = sin(vWorldPos.x * 11.0 + uTime * 7.5) * cos(vWorldPos.z * 11.0 - uTime * 6.8) * microPuddle;
                    albedo = mix(albedo, albedo * 0.58, microPuddle);
                    roughness = mix(roughness, 0.09, microPuddle);
                    metallic = mix(metallic, 0.30, microPuddle);
                    clearcoat = max(clearcoat, microPuddle * 0.90);
                    bumpHeight = mix(bumpHeight * 1.25, ripple * 0.14, microPuddle);
                    bumpStrength = 0.62;
                } else if (uPatternMode == 2) {
                    // Weathered concrete buildings & cover barriers + soot darkening near ground + wet top sheen
                    float groundGrime = smoothstep(0.0, 1.4, vWorldPos.y);
                    float topWet = smoothstep(0.60, 0.96, geomN.y) * uWetness;
                    albedo *= mix(0.66, 1.05, groundGrime);
                    roughness = mix(roughness, 0.22, topWet * 0.72);
                    clearcoat = max(clearcoat, topWet * 0.55);
                    bumpStrength = 0.68;
                } else if (uPatternMode == 3) {
                    // Molten volcanic rift / fiery breach glow
                    float vein = 0.65 + 0.35 * sin(vWorldPos.x * 2.5 + uTime * 2.8 + cos(vWorldPos.z * 2.1 - uTime * 1.9));
                    albedo *= vein * 1.45;
                    localEmissive = max(localEmissive, 0.88 * vein);
                } else if (uPatternMode == 4) {
                    // Weathered military gunmetal / Kevlar ballistic vest plates
                    float rainCoat = clamp(geomN.y * 0.6 + 0.4, 0.0, 1.0) * uWetness;
                    roughness = clamp(mix(roughness, 0.24, rainCoat * 0.42), 0.12, 0.92);
                    clearcoat = max(clearcoat, rainCoat * 0.35);
                    bumpStrength = 0.58;
                } else if (uPatternMode == 5) {
                    // Organic Alien Flesh & Wet Chitinous Muscle with Subtle Pulsing Veins
                    float veinWave = sin(vLocalPos.x * 14.0 + vLocalPos.y * 16.0 - uTime * 2.8) * 0.5 + 0.5;
                    float redMask = clamp((texSampleSrgb.r - texSampleSrgb.g) * 3.2, 0.0, 1.0);
                    float veinGlow = smoothstep(0.55, 0.95, veinWave) * redMask;
                    albedo += vec3(0.65, 0.09, 0.04) * veinGlow * 0.42;
                    localEmissive = max(localEmissive, veinGlow * 0.24);
                    roughness = mix(0.40, 0.16, uWetness * 0.4 + redMask * 0.4);
                    subsurface = max(subsurface, 0.46 + redMask * 0.35);
                    clearcoat = max(clearcoat, 0.62 + uWetness * 0.24);
                    bumpStrength = 0.72;
                } else if (uPatternMode == 6) {
                    // Optical Scope Lens / Tactical Beacon / Glowing Core
                    float viewFresnel = pow(clamp(1.0 - max(dot(geomN, V), 0.0), 0.0001, 1.0), 2.4);
                    albedo = albedo + vec3(0.35, 0.55, 0.75) * viewFresnel * 0.30;
                    roughness = 0.08;
                    metallic = 0.85;
                    clearcoat = 1.0;
                    localEmissive = max(localEmissive, 0.90);
                } else if (uPatternMode == 7) {
                    // Photorealistic Human Skin (Dermal SSS + Satin Pore Specular + Rain/Sweat Sheen)
                    metallic = 0.0;
                    roughness = clamp(0.46 - uWetness * 0.12 + (0.5 - texLum) * 0.12, 0.26, 0.65);
                    subsurface = max(subsurface, 0.52);
                    clearcoat = max(clearcoat, 0.10 + uWetness * 0.22);
                    bumpHeight = (texLum - 0.5) * 0.35;
                    bumpStrength = 0.24;
                } else if (uPatternMode == 8) {
                    // Ripstop Military Combat BDU Cloth / Fabric Uniform (Matte Weave + Soft Velvet Sheen)
                    metallic = 0.02;
                    roughness = clamp(0.82 - uWetness * 0.18 + (0.5 - texLum) * 0.18, 0.45, 0.96);
                    clearcoat = uWetness * 0.12;
                    bumpStrength = 0.50;
                }

                // Unconditional GLES 3.0 derivative evaluation outside branches
                float dHx = dFdx(bumpHeight);
                float dHy = dFdy(bumpHeight);
                if (bumpStrength > 0.001) {
                    N = perturbNormal(geomN, dPosX, dPosY, dHx, dHy, bumpStrength);
                }

                vec3 F0 = mix(vec3(0.04), albedo, metallic);
                float NdotV = max(dot(N, V), 0.001);

                // --- 1. Image-Based Lighting (IBL) ---
                vec3 F_ibl = FresnelSchlickRoughness(NdotV, F0, roughness);
                vec3 kD_ibl = (vec3(1.0) - F_ibl) * (1.0 - metallic);
                float hemi = N.y * 0.5 + 0.5;
                vec3 irradiance = mix(uEnvGroundColor, mix(uEnvHorizonColor, uEnvSkyColor, hemi), clamp(hemi * 1.15, 0.0, 1.0));
                vec3 diffuseIBL = kD_ibl * irradiance * albedo;

                vec3 R = reflect(-V, N);
                vec3 prefilteredEnv = sampleEnvironmentIBL(R, Lkey, uKeyLightColor, roughness);
                vec2 envBRDF = vec2(1.0 - roughness * 0.45, roughness * 0.25);
                vec3 specIBL = prefilteredEnv * (F_ibl * envBRDF.x + envBRDF.y) * (0.62 + metallic * 0.62);

                if (clearcoat > 0.01) {
                    vec3 ccEnv = sampleEnvironmentIBL(R, Lkey, uKeyLightColor, 0.09);
                    float Fcc_ibl = 0.04 + 0.96 * pow(clamp(1.0 - NdotV, 0.0001, 1.0), 5.0);
                    specIBL += ccEnv * Fcc_ibl * clearcoat * 0.50;
                }

                float groundContactAo = clamp(0.64 + vWorldPos.y * 0.18, 0.64, 1.0);
                vec3 ambientPbr = (diffuseIBL + specIBL) * ao * groundContactAo;

                // --- 2. Primary Key Light + Secondary Environment Bounce Fill ---
                vec3 Lo = evaluatePbrLight(N, V, Lkey, uKeyLightColor, albedo, F0, metallic, roughness, subsurface, clearcoat);
                vec3 Lfill = normalize(uFillDir);
                Lo += evaluatePbrLight(N, V, Lfill, uFillColor, albedo, F0, metallic, roughness, subsurface * 0.85, clearcoat * 0.5);

                // --- 3. Multi-Light Dynamic Environment Array ---
                for (int i = 0; i < MAX_LIGHTS; i++) {
                    if (i >= uDynLightCount) break;
                    vec3 toLight = uDynLightPos[i] - vWorldPos;
                    float distSq = dot(toLight, toLight);
                    float dist = sqrt(max(distSq, 0.0001));
                    vec3 Ldyn = toLight / dist;
                    float atten = 1.0 / (1.0 + 0.09 * dist + 0.030 * distSq);
                    vec3 dynRad = uDynLightColor[i] * atten * 2.25;
                    Lo += evaluatePbrLight(N, V, Ldyn, dynRad, albedo, F0, metallic, roughness, subsurface, clearcoat);
                }

                // --- 4. Weapon-Mounted Tactical Flashlight Cone ---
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

                // --- 5. Atmospheric Fresnel Rim / Cloth Fuzz ---
                float rimPow = pow(clamp(1.0 - NdotV, 0.0001, 1.0), 3.0) * uFresnelStrength;
                vec3 rimTint = mix(uEnvHorizonColor * 1.35, uEnvSkyColor * 1.55, clamp(N.y * 0.5 + 0.5, 0.0, 1.0));
                float clothBoost = (uPatternMode == 8) ? 0.38 : 0.0;
                vec3 rimLight = rimTint * rimPow * (0.35 + metallic * 0.50 + clearcoat * 0.30 + clothBoost);

                // --- 6. HDR Linear Composition + Emissive ---
                vec3 hdrColor = ambientPbr + Lo + rimLight;
                vec3 emissiveColor = albedo * (1.85 + localEmissive * 1.25);
                hdrColor = mix(hdrColor, emissiveColor, clamp(localEmissive, 0.0, 1.0));

                // --- 7. ACES Filmic Tone Mapping & Gamma ---
                vec3 mapped = acesToneMap(max(hdrColor * uExposure, vec3(0.0)));
                vec3 srgbColor = pow(max(mapped, vec3(0.0001)), vec3(1.0 / 2.2));

                // --- 8. Height-Blended Volumetric Atmospheric Fog ---
                float camDist = length(uCameraPos - vWorldPos);
                float heightFade = clamp(1.12 - vWorldPos.y * 0.036, 0.62, 1.12);
                float fogFactor = clamp(1.0 - exp(-uFogDensity * camDist * 1.16 * heightFade), 0.0, 0.90);
                vec3 finalRgb = mix(srgbColor, uFogColor, fogFactor);

                fragColor = vec4(finalRgb, uColor.a);
            }
        """
    }
}
