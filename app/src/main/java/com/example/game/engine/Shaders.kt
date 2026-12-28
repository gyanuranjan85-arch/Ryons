package com.example.game.engine

import android.opengl.GLES20
import android.util.Log

private fun compileShader(type: Int, source: String, tag: String): Int {
    val shader = GLES20.glCreateShader(type)
    GLES20.glShaderSource(shader, source)
    GLES20.glCompileShader(shader)
    val compiled = IntArray(1)
    GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, compiled, 0)
    if (compiled[0] == 0) {
        Log.e("RyonsShader", "Compile error [$tag]: ${GLES20.glGetShaderInfoLog(shader)}")
        GLES20.glDeleteShader(shader)
        return 0
    }
    return shader
}

fun linkProgram(vertSrc: String, fragSrc: String, tag: String = "shader"): Int {
    val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertSrc, "$tag.vert")
    val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragSrc, "$tag.frag")
    if (vs == 0 || fs == 0) return 0
    val prog = GLES20.glCreateProgram()
    GLES20.glAttachShader(prog, vs)
    GLES20.glAttachShader(prog, fs)
    GLES20.glLinkProgram(prog)
    val linked = IntArray(1)
    GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, linked, 0)
    if (linked[0] == 0) {
        Log.e("RyonsShader", "Link error [$tag]: ${GLES20.glGetProgramInfoLog(prog)}")
        GLES20.glDeleteProgram(prog)
        return 0
    }
    GLES20.glDeleteShader(vs)
    GLES20.glDeleteShader(fs)
    return prog
}

/** Shared GLSL snippets for HDR packing (0..4 linear HDR into RGBA8), depth packing, and ACES filmic tone mapping */
private object GlslCommon {
    const val HDR_SCALE = "4.0"

    const val ACES_FUNCS = """
        vec3 acesToneMap(vec3 x) {
            const float a = 2.51;
            const float b = 0.03;
            const float c = 2.43;
            const float d = 0.59;
            const float e = 0.14;
            return clamp((x * (a * x + b)) / (x * (c * x + d) + e), 0.0, 1.0);
        }
        vec3 toSrgb(vec3 linearCol) {
            return pow(max(linearCol, vec3(0.0001)), vec3(0.454545));
        }
        vec3 encodeHdr(vec3 linearCol) {
            return clamp(linearCol / 4.0, 0.0, 1.0);
        }
        vec3 decodeHdr(vec3 packedCol) {
            return packedCol * 4.0;
        }
    """

    const val DEPTH_PACK = """
        vec4 packDepth(float depth) {
            float d = clamp(depth, 0.0, 0.99999);
            float r = floor(d * 255.0) / 255.0;
            float g = floor((d * 255.0 - floor(d * 255.0)) * 255.0) / 255.0;
            float b = fract(d * 65025.0);
            return vec4(r, g, b, 1.0);
        }
        float unpackDepth(vec4 rgba) {
            return rgba.r + rgba.g / 255.0 + rgba.b / 65025.0;
        }
    """
}

/**
 * Physically Based Rendering (Cook-Torrance GGX) world shader supporting:
 * - Synced Albedo, Normal Map (universal TBN basis), and packed ORM (AO, Roughness, Metallic)
 * - Analytical IBL sky/horizon/sun environment reflections & clearcoat lobe
 * - Real RGBA-encoded directional soft PCF shadow mapping (4-tap / 9-tap)
 * - Dynamic rain wetness porosity darkening & reflection amplification
 * - Streetlamp & vehicle headlight pools + HDR emissive window/fixture output
 * - Rayleigh/Mie sun-aligned aerial perspective haze
 * - Linear HDR encode for offscreen post-process pipeline OR inline ACES+sRGB fallback for LOW preset
 */
class WorldShader {
    val program: Int = linkProgram(VERT, FRAG, "WorldPBR")
    val uMvp = GLES20.glGetUniformLocation(program, "uMvp")
    val uModel = GLES20.glGetUniformLocation(program, "uModel")
    val uLightVp = GLES20.glGetUniformLocation(program, "uLightVp")
    val uTex = GLES20.glGetUniformLocation(program, "uTex")
    val uNormalTex = GLES20.glGetUniformLocation(program, "uNormalTex")
    val uOrmTex = GLES20.glGetUniformLocation(program, "uOrmTex")
    val uShadowMap = GLES20.glGetUniformLocation(program, "uShadowMap")

    val uSunDir = GLES20.glGetUniformLocation(program, "uSunDir")
    val uSunColor = GLES20.glGetUniformLocation(program, "uSunColor")
    val uSkyColor = GLES20.glGetUniformLocation(program, "uSkyColor")
    val uHorizonColor = GLES20.glGetUniformLocation(program, "uHorizonColor")
    val uGroundColor = GLES20.glGetUniformLocation(program, "uGroundColor")
    val uFogColor = GLES20.glGetUniformLocation(program, "uFogColor")
    val uFogDensity = GLES20.glGetUniformLocation(program, "uFogDensity")
    val uCameraPos = GLES20.glGetUniformLocation(program, "uCameraPos")
    val uNightFactor = GLES20.glGetUniformLocation(program, "uNightFactor")
    val uRainWetness = GLES20.glGetUniformLocation(program, "uRainWetness")

    val uRoughness = GLES20.glGetUniformLocation(program, "uRoughness")
    val uMetallic = GLES20.glGetUniformLocation(program, "uMetallic")
    val uNormalStrength = GLES20.glGetUniformLocation(program, "uNormalStrength")
    val uRainPorosity = GLES20.glGetUniformLocation(program, "uRainPorosity")
    val uClearcoat = GLES20.glGetUniformLocation(program, "uClearcoat")
    val uSpecPower = GLES20.glGetUniformLocation(program, "uSpecPower")
    val uWindowGlow = GLES20.glGetUniformLocation(program, "uWindowGlow")
    val uCharacterBoost = GLES20.glGetUniformLocation(program, "uCharacterBoost")
    val uStreetLampNear = GLES20.glGetUniformLocation(program, "uStreetLampNear")

    val uUseNormalMap = GLES20.glGetUniformLocation(program, "uUseNormalMap")
    val uShadowMode = GLES20.glGetUniformLocation(program, "uShadowMode")
    val uShadowTexelSize = GLES20.glGetUniformLocation(program, "uShadowTexelSize")
    val uHdrMode = GLES20.glGetUniformLocation(program, "uHdrMode")

    val aPos = GLES20.glGetAttribLocation(program, "aPos")
    val aNorm = GLES20.glGetAttribLocation(program, "aNorm")
    val aUv = GLES20.glGetAttribLocation(program, "aUv")
    val aColor = GLES20.glGetAttribLocation(program, "aColor")
    val aEmissive = GLES20.glGetAttribLocation(program, "aEmissive")

    companion object {
        private const val VERT = """
            attribute vec3 aPos;
            attribute vec3 aNorm;
            attribute vec2 aUv;
            attribute vec3 aColor;
            attribute float aEmissive;

            uniform mat4 uMvp;
            uniform mat4 uModel;
            uniform mat4 uLightVp;

            varying vec3 vWorldPos;
            varying vec3 vNormal;
            varying vec2 vUv;
            varying vec3 vColor;
            varying float vEmissive;
            varying vec4 vLightSpacePos;

            void main() {
                vec4 wp = uModel * vec4(aPos, 1.0);
                vWorldPos = wp.xyz;
                vec3 wn = uModel[0].xyz * aNorm.x + uModel[1].xyz * aNorm.y + uModel[2].xyz * aNorm.z;
                vNormal = normalize(wn);
                vUv = aUv;
                vColor = aColor;
                vEmissive = aEmissive;
                vLightSpacePos = uLightVp * wp;
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """

        private const val FRAG = """
            #ifdef GL_FRAGMENT_PRECISION_HIGH
            precision highp float;
            #else
            precision mediump float;
            #endif

            uniform sampler2D uTex;
            uniform sampler2D uNormalTex;
            uniform sampler2D uOrmTex;
            uniform sampler2D uShadowMap;

            uniform vec3 uSunDir;
            uniform vec3 uSunColor;
            uniform vec3 uSkyColor;
            uniform vec3 uHorizonColor;
            uniform vec3 uGroundColor;
            uniform vec3 uFogColor;
            uniform float uFogDensity;
            uniform vec3 uCameraPos;
            uniform float uNightFactor;
            uniform float uRainWetness;

            uniform float uRoughness;
            uniform float uMetallic;
            uniform float uNormalStrength;
            uniform float uRainPorosity;
            uniform float uClearcoat;
            uniform float uSpecPower;
            uniform float uWindowGlow;
            uniform float uCharacterBoost;
            uniform vec3 uStreetLampNear;

            uniform float uUseNormalMap;
            uniform float uShadowMode;
            uniform float uShadowTexelSize;
            uniform float uHdrMode;

            varying vec3 vWorldPos;
            varying vec3 vNormal;
            varying vec2 vUv;
            varying vec3 vColor;
            varying float vEmissive;
            varying vec4 vLightSpacePos;

            const float PI = 3.14159265;

            ${GlslCommon.ACES_FUNCS}
            ${GlslCommon.DEPTH_PACK}

            // Cook-Torrance GGX PBR BRDF
            float distGGX(float ndoth, float rough) {
                float a = rough * rough;
                float a2 = a * a;
                float d = (ndoth * ndoth * (a2 - 1.0) + 1.0);
                return a2 / max(PI * d * d, 0.0005);
            }

            float geomSchlick(float ndotv, float rough) {
                float r = rough + 1.0;
                float k = (r * r) * 0.125;
                return ndotv / max(ndotv * (1.0 - k) + k, 0.0005);
            }

            vec3 fresnelSchlick(float cosT, vec3 f0) {
                return f0 + (1.0 - f0) * pow(clamp(1.0 - cosT, 0.0001, 1.0), 5.0);
            }

            vec3 fresnelSchlickRough(float cosT, vec3 f0, float rough) {
                return f0 + (max(vec3(1.0 - rough), f0) - f0) * pow(clamp(1.0 - cosT, 0.0001, 1.0), 5.0);
            }

            float sampleShadowPCF(vec3 worldNorm, vec3 sunDir) {
                if (uShadowMode < 0.5) return 1.0;
                vec3 proj = vLightSpacePos.xyz / max(vLightSpacePos.w, 0.0001);
                proj = proj * 0.5 + 0.5;
                if (proj.x < 0.02 || proj.x > 0.98 || proj.y < 0.02 || proj.y > 0.98 || proj.z > 0.995) {
                    return 1.0;
                }
                // Fade shadow smoothly near edges of shadow frustum
                float edgeX = smoothstep(0.02, 0.12, proj.x) * smoothstep(0.98, 0.88, proj.x);
                float edgeY = smoothstep(0.02, 0.12, proj.y) * smoothstep(0.98, 0.88, proj.y);
                float edgeFade = edgeX * edgeY;

                float ndotl = max(dot(worldNorm, sunDir), 0.0);
                float bias = max(0.0045 * (1.0 - ndotl), 0.0018);
                float curD = proj.z - bias;
                float ts = uShadowTexelSize * 1.45;

                float shadow = 0.0;
                if (uShadowMode > 1.5) {
                    // 9-tap soft PCF kernel (HIGH preset)
                    for (int x = -1; x <= 1; x++) {
                        for (int y = -1; y <= 1; y++) {
                            float sd = unpackDepth(texture2D(uShadowMap, proj.xy + vec2(float(x), float(y)) * ts));
                            shadow += (curD > sd) ? 0.0 : 1.0;
                        }
                    }
                    shadow /= 9.0;
                } else {
                    // 4-tap rotated PCF soft kernel (MEDIUM preset)
                    shadow += (curD > unpackDepth(texture2D(uShadowMap, proj.xy + vec2(-0.6, -0.8) * ts))) ? 0.0 : 1.0;
                    shadow += (curD > unpackDepth(texture2D(uShadowMap, proj.xy + vec2(0.8, -0.5) * ts))) ? 0.0 : 1.0;
                    shadow += (curD > unpackDepth(texture2D(uShadowMap, proj.xy + vec2(0.5, 0.8) * ts))) ? 0.0 : 1.0;
                    shadow += (curD > unpackDepth(texture2D(uShadowMap, proj.xy + vec2(-0.8, 0.5) * ts))) ? 0.0 : 1.0;
                    shadow *= 0.25;
                }
                // Soft natural ambient-filled shadow floor (never pitch-black!)
                return mix(1.0, mix(0.32, 1.0, shadow), edgeFade);
            }

            void main() {
                vec4 tex = texture2D(uTex, vUv);
                vec3 rawColor = tex.rgb * vColor;
                // Convert authored sRGB albedo into linear space for accurate PBR energy conservation
                vec3 albedo = pow(max(rawColor, vec3(0.0001)), vec3(2.2));

                vec3 orm = texture2D(uOrmTex, vUv).rgb;
                float matAo = mix(1.0, orm.r, 0.72);
                float roughness = clamp(mix(uRoughness, orm.g, step(0.05, uUseNormalMap) * 0.85 + 0.15), 0.05, 0.99);
                float metallic = clamp(max(uMetallic, orm.b * step(0.05, uUseNormalMap)), 0.0, 1.0);

                // Dynamic Rain Wetness response (porous asphalt, concrete & stone darken and turn glossy!)
                float wet = uRainWetness * uRainPorosity;
                if (wet > 0.01) {
                    albedo *= mix(1.0, 0.56, wet);
                    roughness = mix(roughness, 0.13, wet * 0.88);
                }

                // Universal tangent-space normal mapping without vertex tangent attributes
                vec3 n = normalize(vNormal);
                if (uUseNormalMap > 0.5 && uNormalStrength > 0.02) {
                    vec3 refUp = (abs(n.y) < 0.85) ? vec3(0.0, 1.0, 0.0) : vec3(0.0, 0.0, 1.0);
                    vec3 t = normalize(cross(refUp, n));
                    vec3 b = cross(n, t);
                    vec3 nm = texture2D(uNormalTex, vUv).xyz * 2.0 - 1.0;
                    nm.xy *= uNormalStrength;
                    n = normalize(t * nm.x + b * nm.y + n * max(nm.z, 0.25));
                }

                vec3 v = normalize(uCameraPos - vWorldPos);
                vec3 l = normalize(uSunDir);
                vec3 h = normalize(l + v);
                float ndotl = max(dot(n, l), 0.0);
                float ndotv = max(dot(n, v), 0.001);
                float ndoth = max(dot(n, h), 0.0);

                // Soft directional shadow factor (PCF)
                float shadow = sampleShadowPCF(normalize(vNormal), l);

                // Energy-conserving Cook-Torrance specular + diffuse
                vec3 f0 = mix(vec3(0.04), albedo, metallic);
                float D = distGGX(ndoth, roughness);
                float G = geomSchlick(ndotv, roughness) * geomSchlick(ndotl, roughness);
                vec3 F = fresnelSchlick(max(dot(h, v), 0.0), f0);
                vec3 specBrdf = (D * G * F) / max(4.0 * ndotv * ndotl, 0.001);
                vec3 kD = (vec3(1.0) - F) * (1.0 - metallic);

                // Soft architectural wrap fill slightly softens harsh terminator edges on faces
                float wrapDiff = ndotl * 0.86 + 0.14 * max(dot(n, l) * 0.5 + 0.5, 0.0);
                vec3 sunIrradiance = uSunColor * 2.15 * shadow;
                vec3 direct = (kD * albedo / PI * wrapDiff + specBrdf * ndotl * max(uSpecPower, 0.35)) * sunIrradiance;

                // Clearcoat automotive paint / skyscraper glass sharp specular lobe
                if (uClearcoat > 0.02) {
                    float ccD = distGGX(ndoth, 0.11);
                    float ccF = fresnelSchlick(max(dot(h, v), 0.0), vec3(0.04)).r;
                    direct += uSunColor * ccD * ccF * ndotl * uClearcoat * shadow * 0.42;
                }

                // Analytical IBL Environment Diffuse + Specular Reflection
                float hemi = n.y * 0.5 + 0.5;
                vec3 envDiff = mix(uGroundColor, uSkyColor, hemi) * 1.15;
                vec3 refl = reflect(-v, n);
                float rh = clamp(refl.y, 0.0, 1.0);
                vec3 envSpecColor = mix(uGroundColor * 0.7, mix(uHorizonColor, uSkyColor * 1.25, pow(rh, 0.5)), smoothstep(-0.15, 0.15, refl.y));
                vec3 fRough = fresnelSchlickRough(ndotv, f0, roughness);
                vec3 kDEnv = (1.0 - fRough) * (1.0 - metallic);
                float reflStrength = (1.0 - roughness * 0.86) * (0.28 + 0.72 * max(uSpecPower, metallic));
                vec3 ambient = (kDEnv * albedo * envDiff + fRough * envSpecColor * reflStrength) * matAo;

                // Subtle Fresnel silhouette rim keeps characters & vehicles legible day and night
                float rimAmt = mix(0.06, 0.24, uNightFactor) * (1.0 + uCharacterBoost * 0.9);
                float rim = pow(max(1.0 - ndotv, 0.0001), 3.0) * rimAmt;
                vec3 lit = ambient + direct + mix(uHorizonColor, uSkyColor, 0.5) * rim;

                // Dynamic nearest working streetlamp warm point-light illumination at dusk/night or heavy fog
                if (uNightFactor > 0.08 || uRainWetness > 0.35) {
                    vec3 toLamp = uStreetLampNear - vWorldPos;
                    float lDist = length(toLamp);
                    float atten = 1.0 / (1.0 + lDist * lDist * 0.018);
                    vec3 ld = toLamp / max(lDist, 0.01);
                    float lDot = max(dot(n, ld), 0.0);
                    float lSpec = pow(max(dot(n, normalize(ld + v)), 0.0001), mix(48.0, 8.0, roughness)) * (1.0 - roughness) * 0.65;
                    float lampBoost = max(uNightFactor, uRainWetness * 0.45) * 1.85;
                    lit += (albedo * vec3(1.0, 0.76, 0.42) * (0.28 + 0.72 * lDot) + vec3(1.0, 0.82, 0.54) * lSpec) * atten * lampBoost;
                }

                // Clear night readability fill on characters & vehicles
                if (uCharacterBoost > 0.01) {
                    lit += albedo * vec3(0.78, 0.86, 1.0) * mix(0.04, 0.24, uNightFactor) * uCharacterBoost;
                }

                // Auto night-window warm HDR interior glow (alpha < 1 mask)
                float winMask = smoothstep(0.95, 0.25, tex.a) * uWindowGlow;
                float winPower = mix(0.05, 1.85, uNightFactor);
                lit += vec3(1.0, 0.78, 0.44) * winMask * winPower;

                // Explicit emissive fixtures (headlights, traffic bulbs, streetlamp globes, crown strips, sparks)
                if (vEmissive > 0.02) {
                    float emBoost = mix(1.05, 2.75, uNightFactor);
                    lit = mix(lit, albedo * emBoost * 1.15, clamp(vEmissive, 0.0, 1.0));
                }

                // Aerial perspective haze with forward sun Mie light scattering
                vec3 viewVec = vWorldPos - uCameraPos;
                float dist = length(viewVec);
                vec3 viewDirNorm = viewVec / max(dist, 0.001);
                float mieAmt = pow(max(dot(viewDirNorm, l), 0.0001), 6.0) * (1.0 - uNightFactor * 0.85) * 0.42;
                vec3 fogCol = mix(pow(max(uFogColor, vec3(0.0001)), vec3(2.2)), uSunColor * 1.15, mieAmt);
                float fog = 1.0 - exp(-pow(max(dist * uFogDensity, 0.0001), 1.48));
                vec3 finalLinear = mix(lit, fogCol, clamp(fog, 0.0, 0.96));

                if (uHdrMode > 0.5) {
                    gl_FragColor = vec4(encodeHdr(finalLinear), 1.0);
                } else {
                    gl_FragColor = vec4(toSrgb(acesToneMap(finalLinear * 0.92)), 1.0);
                }
            }
        """
    }
}

/** Directional Shadow Map Depth Pass (RGBA-packed depth for 100% universal GLES 2.0 support) */
class ShadowDepthShader {
    val program: Int = linkProgram(VERT, FRAG, "ShadowDepth")
    val uMvp = GLES20.glGetUniformLocation(program, "uMvp")
    val aPos = GLES20.glGetAttribLocation(program, "aPos")

    companion object {
        private const val VERT = """
            attribute vec3 aPos;
            uniform mat4 uMvp;
            varying float vDepth;
            void main() {
                gl_Position = uMvp * vec4(aPos, 1.0);
                vDepth = (gl_Position.z / max(gl_Position.w, 0.0001)) * 0.5 + 0.5;
            }
        """
        private const val FRAG = """
            #ifdef GL_FRAGMENT_PRECISION_HIGH
            precision highp float;
            #else
            precision mediump float;
            #endif
            varying float vDepth;
            ${GlslCommon.DEPTH_PACK}
            void main() {
                gl_FragColor = packDepth(vDepth);
            }
        """
    }
}

/** Fast Linear View-Depth Prepass driving real Depth-Based SSAO, DoF, and Volumetric God-Rays */
class SceneDepthShader {
    val program: Int = linkProgram(VERT, FRAG, "SceneDepth")
    val uMvp = GLES20.glGetUniformLocation(program, "uMvp")
    val uFar = GLES20.glGetUniformLocation(program, "uFar")
    val aPos = GLES20.glGetAttribLocation(program, "aPos")

    companion object {
        private const val VERT = """
            attribute vec3 aPos;
            uniform mat4 uMvp;
            varying float vViewZ;
            void main() {
                gl_Position = uMvp * vec4(aPos, 1.0);
                vViewZ = gl_Position.w;
            }
        """
        private const val FRAG = """
            #ifdef GL_FRAGMENT_PRECISION_HIGH
            precision highp float;
            #else
            precision mediump float;
            #endif
            uniform float uFar;
            varying float vViewZ;
            ${GlslCommon.DEPTH_PACK}
            void main() {
                gl_FragColor = packDepth(clamp(vViewZ / max(uFar, 1.0), 0.0, 0.9999));
            }
        """
    }
}

/** Physical Rayleigh/Mie Sky Dome with HDR sun disc, moon, twinkling stars & multi-layer FBM clouds */
class SkyShader {
    val program: Int = linkProgram(VERT, FRAG, "Sky")
    val uMvp = GLES20.glGetUniformLocation(program, "uMvp")
    val uSunDir = GLES20.glGetUniformLocation(program, "uSunDir")
    val uZenithColor = GLES20.glGetUniformLocation(program, "uZenithColor")
    val uHorizonColor = GLES20.glGetUniformLocation(program, "uHorizonColor")
    val uSunGlowColor = GLES20.glGetUniformLocation(program, "uSunGlowColor")
    val uNightFactor = GLES20.glGetUniformLocation(program, "uNightFactor")
    val uCloudCover = GLES20.glGetUniformLocation(program, "uCloudCover")
    val uTime = GLES20.glGetUniformLocation(program, "uTime")
    val uHdrMode = GLES20.glGetUniformLocation(program, "uHdrMode")
    val aPos = GLES20.glGetAttribLocation(program, "aPos")

    companion object {
        private const val VERT = """
            attribute vec3 aPos;
            uniform mat4 uMvp;
            varying vec3 vDir;
            void main() {
                vDir = normalize(aPos);
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """

        private const val FRAG = """
            precision mediump float;
            uniform vec3 uSunDir;
            uniform vec3 uZenithColor;
            uniform vec3 uHorizonColor;
            uniform vec3 uSunGlowColor;
            uniform float uNightFactor;
            uniform float uCloudCover;
            uniform float uTime;
            uniform float uHdrMode;
            varying vec3 vDir;

            ${GlslCommon.ACES_FUNCS}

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
                float a = 0.5;
                mat2 rot = mat2(0.80, 0.60, -0.60, 0.80);
                for (int i = 0; i < 4; i++) {
                    v += a * noise(p);
                    p = rot * p * 2.04 + vec2(1.7, 9.2);
                    a *= 0.5;
                }
                return v;
            }

            void main() {
                vec3 d = normalize(vDir);
                float h = clamp(d.y, 0.0001, 1.0);
                vec3 zLin = pow(max(uZenithColor, vec3(0.0001)), vec3(2.2));
                vec3 hLin = pow(max(uHorizonColor, vec3(0.0001)), vec3(2.2));
                vec3 sgLin = pow(max(uSunGlowColor, vec3(0.0001)), vec3(2.2));

                vec3 sky = mix(hLin, zLin, pow(h, 0.44));
                float band = exp(-h * 6.0);
                sky = mix(sky, mix(hLin * 1.18, sgLin, 0.34 * (1.0 - uNightFactor)), band * 0.64);

                // HDR Solar Corona & Disc (drives real bloom & volumetric god-rays!)
                vec3 sd = normalize(uSunDir);
                float sdot = max(dot(d, sd), 0.0001);
                float mie = pow(sdot, 5.0) * 0.32 + pow(sdot, 28.0) * 0.58;
                float disc = smoothstep(0.9980, 0.9993, sdot);
                float sunVis = (1.0 - uNightFactor * 0.94) * (1.0 - uCloudCover * 0.68);
                sky += sgLin * (mie + disc * 3.15) * sunVis;

                // Night moon disc & twinkling starfield
                if (uNightFactor > 0.04 && d.y > 0.03) {
                    vec3 md = normalize(-sd + vec3(0.0, 0.36, 0.0));
                    float mdot = max(dot(d, md), 0.0001);
                    float moonDisc = smoothstep(0.9980, 0.9990, mdot);
                    float moonHalo = pow(mdot, 22.0) * 0.28 + pow(mdot, 5.0) * 0.09;
                    sky += vec3(0.84, 0.91, 1.0) * (moonDisc * 1.85 + moonHalo) * uNightFactor * (1.0 - uCloudCover * 0.6);

                    vec2 starUv = floor(d.xz / (d.y + 0.14) * 185.0);
                    float st = hash(starUv);
                    if (st > 0.9945) {
                        float twinkle = 0.68 + 0.32 * sin(uTime * 2.1 + st * 110.0);
                        sky += vec3(0.95, 0.97, 1.0) * twinkle * uNightFactor * smoothstep(0.05, 0.38, d.y) * 1.15 * (1.0 - uCloudCover);
                    }
                }

                // Multi-layer volumetric cumulus + cirrus clouds
                if (d.y > 0.025) {
                    vec2 proj = d.xz / (d.y + 0.22);
                    vec2 uv1 = proj * 0.80 + vec2(uTime * 0.0052, uTime * 0.0020);
                    vec2 uv2 = proj * 1.92 + vec2(uTime * 0.0032, -uTime * 0.0016);
                    float base = fbm(uv1);
                    float detail = fbm(uv2);
                    float covLow = mix(0.46, 0.24, uCloudCover);
                    float density = smoothstep(covLow, 0.78, base * 0.75 + detail * 0.30);
                    float horizonFade = smoothstep(0.025, 0.24, d.y);
                    float cLit = clamp(0.62 + (detail - 0.45) * 0.85 + pow(sdot, 3.0) * 0.65 * (1.0 - uNightFactor), 0.20, 1.45);
                    vec3 cDay = mix(vec3(0.96, 0.97, 1.0), vec3(0.42, 0.46, 0.52), uCloudCover * 0.7) * cLit;
                    vec3 cSun = mix(cDay, sgLin * 1.35, pow(sdot, 3.2) * 0.54 * (1.0 - uCloudCover * 0.5));
                    vec3 cNight = vec3(0.04, 0.06, 0.11) * (0.7 + 0.4 * detail);
                    vec3 cloudColor = mix(cSun, cNight, uNightFactor);
                    sky = mix(sky, cloudColor, density * horizonFade * mix(0.62, 0.88, uCloudCover));
                }

                if (uHdrMode > 0.5) {
                    gl_FragColor = vec4(encodeHdr(sky), 1.0);
                } else {
                    gl_FragColor = vec4(toSrgb(acesToneMap(sky * 0.92)), 1.0);
                }
            }
        """
    }
}

/** Realistic Multi-Octave Water Surface Shader with GGX Sun Glitter, Schlick Fresnel & Foam */
class WaterShader {
    val program: Int = linkProgram(VERT, FRAG, "Water")
    val uMvp = GLES20.glGetUniformLocation(program, "uMvp")
    val uTime = GLES20.glGetUniformLocation(program, "uTime")
    val uSunDir = GLES20.glGetUniformLocation(program, "uSunDir")
    val uSunColor = GLES20.glGetUniformLocation(program, "uSunColor")
    val uSkyColor = GLES20.glGetUniformLocation(program, "uSkyColor")
    val uHorizonColor = GLES20.glGetUniformLocation(program, "uHorizonColor")
    val uFogColor = GLES20.glGetUniformLocation(program, "uFogColor")
    val uFogDensity = GLES20.glGetUniformLocation(program, "uFogDensity")
    val uCameraPos = GLES20.glGetUniformLocation(program, "uCameraPos")
    val uDeepColor = GLES20.glGetUniformLocation(program, "uDeepColor")
    val uRainWetness = GLES20.glGetUniformLocation(program, "uRainWetness")
    val uHdrMode = GLES20.glGetUniformLocation(program, "uHdrMode")
    val uDetail = GLES20.glGetUniformLocation(program, "uDetail")
    val aPos = GLES20.glGetAttribLocation(program, "aPos")
    val aColor = GLES20.glGetAttribLocation(program, "aColor")

    companion object {
        private const val VERT = """
            attribute vec3 aPos;
            attribute vec3 aColor;
            uniform mat4 uMvp;
            varying vec3 vWorldPos;
            varying float vDepth;
            void main() {
                vWorldPos = aPos;
                vDepth = aColor.r;
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """

        private const val FRAG = """
            #ifdef GL_FRAGMENT_PRECISION_HIGH
            precision highp float;
            #else
            precision mediump float;
            #endif
            uniform float uTime;
            uniform vec3 uSunDir;
            uniform vec3 uSunColor;
            uniform vec3 uSkyColor;
            uniform vec3 uHorizonColor;
            uniform vec3 uFogColor;
            uniform float uFogDensity;
            uniform vec3 uCameraPos;
            uniform vec3 uDeepColor;
            uniform float uRainWetness;
            uniform float uHdrMode;
            uniform float uDetail;
            varying vec3 vWorldPos;
            varying float vDepth;

            ${GlslCommon.ACES_FUNCS}

            float hash(vec2 p) {
                p = fract(p * vec2(0.3183099, 0.3678794));
                p += dot(p, p + 19.19);
                return fract(p.x * p.y * 43.17);
            }
            float vnoise(vec2 p) {
                vec2 i = floor(p);
                vec2 f = fract(p);
                f = f * f * (3.0 - 2.0 * f);
                return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x),
                           mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y);
            }
            // Slope of two drifting noise layers: an animated normal map without a texture.
            vec2 rippleSlope(vec2 p, float t) {
                vec2 a = p * 0.16 + vec2(t * 0.11, t * 0.07);
                vec2 b = p * 0.47 + vec2(-t * 0.19, t * 0.23);
                float e = 0.35;
                float ha = vnoise(a);
                float hb = vnoise(b);
                vec2 s = vec2(vnoise(a + vec2(e, 0.0)) - ha, vnoise(a + vec2(0.0, e)) - ha) * 0.34;
                s += vec2(vnoise(b + vec2(e, 0.0)) - hb, vnoise(b + vec2(0.0, e)) - hb) * 0.22;
                return s;
            }

            void main() {
                vec2 p = vWorldPos.xz;
                vec3 toCam = uCameraPos - vWorldPos;
                float dist = length(toCam);
                vec3 v = toCam / max(dist, 0.001);
                float ag = 1.0 + uRainWetness * 0.9;
                vec2 slope = vec2(sin(p.x * 0.09 + p.y * 0.04 + uTime * 0.8),
                                  cos(p.y * 0.11 - p.x * 0.05 - uTime * 0.7)) * 0.025;
                float detail = uDetail * (1.0 - smoothstep(90.0, 340.0, dist));
                if (detail > 0.01) slope += rippleSlope(p, uTime) * detail * ag;
                vec3 n = normalize(vec3(slope.x, 1.0, slope.y));

                float ndotv = max(dot(n, v), 0.001);
                float fresnel = 0.02 + 0.98 * pow(max(1.0 - ndotv, 0.0001), 5.0);

                float daylight = clamp(dot(uSunColor, vec3(0.34)), 0.08, 1.0);
                vec3 shallow = vec3(0.045, 0.23, 0.20) * daylight;
                vec3 deep = pow(max(uDeepColor, vec3(0.0001)), vec3(2.2));
                vec3 body = mix(shallow, deep, smoothstep(0.02, 0.75, vDepth));

                vec3 skyLin = pow(max(uSkyColor, vec3(0.0001)), vec3(2.2));
                vec3 horLin = pow(max(uHorizonColor, vec3(0.0001)), vec3(2.2));
                vec3 refl = reflect(-v, n);
                vec3 env = mix(horLin, skyLin, smoothstep(0.0, 0.5, max(refl.y, 0.0)));
                vec3 col = mix(body, env, clamp(fresnel + 0.06, 0.0, 0.92));

                vec3 l = normalize(uSunDir);
                float ndoth = max(dot(n, normalize(l + v)), 0.0001);
                col += uSunColor * (pow(ndoth, 320.0) * 4.0 + pow(ndoth, 40.0) * 0.16);

                // Two moving bands of foam where the water meets the shore.
                float shore = 1.0 - smoothstep(0.02, 0.22, vDepth);
                float foam = 0.0;
                if (shore > 0.001) {
                    float wobble = vnoise(p * 0.55 + vec2(uTime * 0.25, -uTime * 0.18));
                    float band = sin(vDepth * 90.0 - uTime * 1.9 + wobble * 4.0) * 0.5 + 0.5;
                    foam = shore * smoothstep(0.62, 0.95, band * 0.7 + wobble * 0.5);
                    foam = max(foam, (1.0 - smoothstep(0.0, 0.05, vDepth)) * 0.8);
                }
                col = mix(col, vec3(0.75, 0.80, 0.82) * daylight, foam * 0.75);

                float fog = 1.0 - exp(-pow(max(dist * uFogDensity, 0.0001), 1.48));
                vec3 fogLin = pow(max(uFogColor, vec3(0.0001)), vec3(2.2));
                vec3 finalLin = mix(col, fogLin, clamp(fog, 0.0, 0.96));
                float alpha = clamp(mix(0.55, 0.96, smoothstep(0.0, 0.35, vDepth)) + fresnel * 0.3 + foam * 0.3, 0.0, 0.97);

                if (uHdrMode > 0.5) {
                    gl_FragColor = vec4(encodeHdr(finalLin), alpha);
                } else {
                    gl_FragColor = vec4(toSrgb(acesToneMap(finalLin * 0.92)), alpha);
                }
            }
        """
    }
}

class OverlayQuadShader {
    val program: Int = linkProgram(VERT, FRAG, "OverlayQuad")
    val uMvp = GLES20.glGetUniformLocation(program, "uMvp")
    val uTex = GLES20.glGetUniformLocation(program, "uTex")
    val uColor = GLES20.glGetUniformLocation(program, "uColor")
    val uHdrMode = GLES20.glGetUniformLocation(program, "uHdrMode")
    val uEmissiveBoost = GLES20.glGetUniformLocation(program, "uEmissiveBoost")
    val aPos = GLES20.glGetAttribLocation(program, "aPos")
    val aUv = GLES20.glGetAttribLocation(program, "aUv")

    companion object {
        private const val VERT = """
            attribute vec3 aPos;
            attribute vec2 aUv;
            uniform mat4 uMvp;
            varying vec2 vUv;
            void main() {
                vUv = aUv;
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """

        private const val FRAG = """
            precision mediump float;
            uniform sampler2D uTex;
            uniform vec4 uColor;
            uniform float uHdrMode;
            uniform float uEmissiveBoost;
            varying vec2 vUv;
            void main() {
                vec4 t = texture2D(uTex, vUv);
                vec3 rgb = t.rgb * uColor.rgb * uEmissiveBoost;
                if (uHdrMode > 0.5) {
                    rgb *= 0.25; // Matches HDR/4.0 scene FBO encoding for seamless additive bloom!
                }
                gl_FragColor = vec4(rgb, t.a * uColor.a);
            }
        """
    }
}

/** GPU-friendly batched 3D billboard particle shader */
class ParticleShader {
    val program: Int = linkProgram(VERT, FRAG, "Particles")
    val uVp = GLES20.glGetUniformLocation(program, "uVp")
    val uTex = GLES20.glGetUniformLocation(program, "uTex")
    val uHdrMode = GLES20.glGetUniformLocation(program, "uHdrMode")
    val aPos = GLES20.glGetAttribLocation(program, "aPos")
    val aUv = GLES20.glGetAttribLocation(program, "aUv")
    val aColor = GLES20.glGetAttribLocation(program, "aColor")

    companion object {
        private const val VERT = """
            attribute vec3 aPos;
            attribute vec2 aUv;
            attribute vec4 aColor;
            uniform mat4 uVp;
            varying vec2 vUv;
            varying vec4 vColor;
            void main() {
                vUv = aUv;
                vColor = aColor;
                gl_Position = uVp * vec4(aPos, 1.0);
            }
        """
        private const val FRAG = """
            precision mediump float;
            uniform sampler2D uTex;
            uniform float uHdrMode;
            varying vec2 vUv;
            varying vec4 vColor;
            void main() {
                vec4 t = texture2D(uTex, vUv);
                vec3 col = t.rgb * vColor.rgb;
                if (uHdrMode > 0.5) col *= 0.25;
                float a = t.a * vColor.a;
                if (a < 0.01) discard;
                gl_FragColor = vec4(col, a);
            }
        """
    }
}

/** Real 8-Tap Hemisphere Depth-Based Screen-Space Ambient Occlusion (SSAO) */
class SsaoShader {
    val program: Int = linkProgram(FULLSCREEN_VERT, FRAG, "SSAO")
    val uDepthTex = GLES20.glGetUniformLocation(program, "uDepthTex")
    val uTexelSize = GLES20.glGetUniformLocation(program, "uTexelSize")
    val uRadius = GLES20.glGetUniformLocation(program, "uRadius")
    val uStrength = GLES20.glGetUniformLocation(program, "uStrength")
    val aPos = GLES20.glGetAttribLocation(program, "aPos")

    companion object {
        const val FULLSCREEN_VERT = """
            attribute vec2 aPos;
            varying vec2 vUv;
            void main() {
                vUv = aPos * 0.5 + 0.5;
                gl_Position = vec4(aPos, 0.0, 1.0);
            }
        """
        private const val FRAG = """
            #ifdef GL_FRAGMENT_PRECISION_HIGH
            precision highp float;
            #else
            precision mediump float;
            #endif
            uniform sampler2D uDepthTex;
            uniform vec2 uTexelSize;
            uniform float uRadius;
            uniform float uStrength;
            varying vec2 vUv;

            ${GlslCommon.DEPTH_PACK}

            float rand(vec2 co) {
                return fract(sin(dot(co, vec2(12.9898, 78.233))) * 43758.5453);
            }

            void main() {
                float centerD = unpackDepth(texture2D(uDepthTex, vUv));
                if (centerD >= 0.985) {
                    gl_FragColor = vec4(1.0);
                    return;
                }
                float angle = rand(gl_FragCoord.xy) * 6.28318;
                float ca = cos(angle);
                float sa = sin(angle);
                mat2 rot = mat2(ca, -sa, sa, ca);

                float scale = uRadius / max(centerD * 18.0 + 0.75, 0.75);
                float occ = 0.0;
                for (int i = 0; i < 8; i++) {
                    float fi = float(i);
                    float a = fi * 2.39996;
                    float rad = sqrt((fi + 0.5) / 8.0) * scale;
                    vec2 off = rot * vec2(cos(a), sin(a)) * rad * uTexelSize;
                    float sd = unpackDepth(texture2D(uDepthTex, clamp(vUv + off, vec2(0.002), vec2(0.998))));
                    float diff = centerD - sd;
                    float rangeCheck = smoothstep(0.032, 0.002, abs(diff));
                    occ += smoothstep(0.0012, 0.009, diff) * rangeCheck;
                }
                float ao = clamp(1.0 - (occ / 8.0) * uStrength, 0.36, 1.0);
                gl_FragColor = vec4(vec3(ao), 1.0);
            }
        """
    }
}

/** High-threshold soft-knee HDR bright-pass extraction for crisp emissive bloom */
class BloomExtractShader {
    val program: Int = linkProgram(SsaoShader.FULLSCREEN_VERT, FRAG, "BloomExtract")
    val uSceneTex = GLES20.glGetUniformLocation(program, "uSceneTex")
    val uThreshold = GLES20.glGetUniformLocation(program, "uThreshold")
    val aPos = GLES20.glGetAttribLocation(program, "aPos")

    companion object {
        private const val FRAG = """
            precision mediump float;
            uniform sampler2D uSceneTex;
            uniform float uThreshold;
            varying vec2 vUv;
            ${GlslCommon.ACES_FUNCS}
            void main() {
                vec3 hdr = decodeHdr(texture2D(uSceneTex, vUv).rgb);
                float lum = dot(hdr, vec3(0.2126, 0.7152, 0.0722));
                float knee = 0.25;
                float soft = clamp(lum - uThreshold + knee, 0.0, 2.0 * knee);
                soft = (soft * soft) / (4.0 * knee + 0.0001);
                float contrib = max(soft, lum - uThreshold) / max(lum, 0.0001);
                gl_FragColor = vec4(encodeHdr(hdr * max(contrib, 0.0)), 1.0);
            }
        """
    }
}

/** Separable 9-tap Gaussian Blur used across Bloom pyramid, SSAO smoothing & DoF */
class BlurShader {
    val program: Int = linkProgram(SsaoShader.FULLSCREEN_VERT, FRAG, "SeparableBlur")
    val uTex = GLES20.glGetUniformLocation(program, "uTex")
    val uDirection = GLES20.glGetUniformLocation(program, "uDirection")
    val aPos = GLES20.glGetAttribLocation(program, "aPos")

    companion object {
        private const val FRAG = """
            precision mediump float;
            uniform sampler2D uTex;
            uniform vec2 uDirection;
            varying vec2 vUv;
            void main() {
                vec3 sum = texture2D(uTex, vUv).rgb * 0.227027;
                sum += texture2D(uTex, clamp(vUv + uDirection * 1.3846, vec2(0.001), vec2(0.999))).rgb * 0.316216;
                sum += texture2D(uTex, clamp(vUv - uDirection * 1.3846, vec2(0.001), vec2(0.999))).rgb * 0.316216;
                sum += texture2D(uTex, clamp(vUv + uDirection * 3.2308, vec2(0.001), vec2(0.999))).rgb * 0.070270;
                sum += texture2D(uTex, clamp(vUv - uDirection * 3.2308, vec2(0.001), vec2(0.999))).rgb * 0.070270;
                gl_FragColor = vec4(sum, 1.0);
            }
        """
    }
}

/** Radial Screen-Space Volumetric Crepuscular Light Scattering (God-Rays) */
class VolumetricShader {
    val program: Int = linkProgram(SsaoShader.FULLSCREEN_VERT, FRAG, "Volumetric")
    val uDepthTex = GLES20.glGetUniformLocation(program, "uDepthTex")
    val uSunScreenPos = GLES20.glGetUniformLocation(program, "uSunScreenPos")
    val uSunColor = GLES20.glGetUniformLocation(program, "uSunColor")
    val uIntensity = GLES20.glGetUniformLocation(program, "uIntensity")
    val aPos = GLES20.glGetAttribLocation(program, "aPos")

    companion object {
        private const val FRAG = """
            precision mediump float;
            uniform sampler2D uDepthTex;
            uniform vec2 uSunScreenPos;
            uniform vec3 uSunColor;
            uniform float uIntensity;
            varying vec2 vUv;
            ${GlslCommon.DEPTH_PACK}
            void main() {
                if (uIntensity < 0.01) {
                    gl_FragColor = vec4(0.0);
                    return;
                }
                vec2 delta = (uSunScreenPos - vUv) * (0.92 / 12.0);
                vec2 uv = vUv;
                float illum = 0.0;
                float decay = 1.0;
                for (int i = 0; i < 12; i++) {
                    uv += delta;
                    if (uv.x < 0.0 || uv.x > 1.0 || uv.y < 0.0 || uv.y > 1.0) break;
                    float d = unpackDepth(texture2D(uDepthTex, uv));
                    float skyMask = smoothstep(0.86, 0.99, d);
                    illum += skyMask * decay;
                    decay *= 0.88;
                }
                float sunDist = length(vUv - uSunScreenPos);
                float falloff = smoothstep(1.25, 0.02, sunDist);
                vec3 shaft = uSunColor * (illum / 12.0) * uIntensity * falloff;
                gl_FragColor = vec4(shaft, 1.0);
            }
        """
    }
}

/** Final Post-Processing Composite: SSAO + Volumetric + Dual Bloom + DoF + Color Grade + ACES + sRGB */
class PostCompositeShader {
    val program: Int = linkProgram(SsaoShader.FULLSCREEN_VERT, FRAG, "PostComposite")
    val uSceneTex = GLES20.glGetUniformLocation(program, "uSceneTex")
    val uBloomTex = GLES20.glGetUniformLocation(program, "uBloomTex")
    val uSsaoTex = GLES20.glGetUniformLocation(program, "uSsaoTex")
    val uDepthTex = GLES20.glGetUniformLocation(program, "uDepthTex")
    val uVolTex = GLES20.glGetUniformLocation(program, "uVolTex")

    val uBloomStrength = GLES20.glGetUniformLocation(program, "uBloomStrength")
    val uSsaoStrength = GLES20.glGetUniformLocation(program, "uSsaoStrength")
    val uVolStrength = GLES20.glGetUniformLocation(program, "uVolStrength")
    val uDofStrength = GLES20.glGetUniformLocation(program, "uDofStrength")
    val uExposure = GLES20.glGetUniformLocation(program, "uExposure")
    val uContrast = GLES20.glGetUniformLocation(program, "uContrast")
    val uSaturation = GLES20.glGetUniformLocation(program, "uSaturation")
    val uShadowTint = GLES20.glGetUniformLocation(program, "uShadowTint")
    val uHighlightTint = GLES20.glGetUniformLocation(program, "uHighlightTint")
    val aPos = GLES20.glGetAttribLocation(program, "aPos")

    companion object {
        private const val FRAG = """
            precision mediump float;
            uniform sampler2D uSceneTex;
            uniform sampler2D uBloomTex;
            uniform sampler2D uSsaoTex;
            uniform sampler2D uDepthTex;
            uniform sampler2D uVolTex;

            uniform float uBloomStrength;
            uniform float uSsaoStrength;
            uniform float uVolStrength;
            uniform float uDofStrength;
            uniform float uExposure;
            uniform float uContrast;
            uniform float uSaturation;
            uniform vec3 uShadowTint;
            uniform vec3 uHighlightTint;
            varying vec2 vUv;

            ${GlslCommon.ACES_FUNCS}
            ${GlslCommon.DEPTH_PACK}

            void main() {
                vec3 hdr = decodeHdr(texture2D(uSceneTex, vUv).rgb);

                // Subtle far-distance atmospheric Depth of Field using blurred bloom/soft buffer
                vec3 bloomSample = decodeHdr(texture2D(uBloomTex, vUv).rgb);
                if (uDofStrength > 0.01) {
                    float d = unpackDepth(texture2D(uDepthTex, vUv));
                    float farMask = smoothstep(0.55, 0.96, d) * uDofStrength;
                    vec3 blurSoft = decodeHdr(texture2D(uSceneTex, clamp(vUv + vec2(0.0018, 0.0), vec2(0.0), vec2(1.0))).rgb) * 0.25 +
                                    decodeHdr(texture2D(uSceneTex, clamp(vUv - vec2(0.0018, 0.0), vec2(0.0), vec2(1.0))).rgb) * 0.25 +
                                    decodeHdr(texture2D(uSceneTex, clamp(vUv + vec2(0.0, 0.0028), vec2(0.0), vec2(1.0))).rgb) * 0.25 +
                                    decodeHdr(texture2D(uSceneTex, clamp(vUv - vec2(0.0, 0.0028), vec2(0.0), vec2(1.0))).rgb) * 0.25;
                    hdr = mix(hdr, blurSoft, farMask * 0.55);
                }

                // Real Screen-Space Ambient Occlusion darkening
                if (uSsaoStrength > 0.01) {
                    float ao = texture2D(uSsaoTex, vUv).r;
                    hdr *= mix(1.0, ao, uSsaoStrength);
                }

                // Volumetric God-Rays light scattering
                if (uVolStrength > 0.01) {
                    hdr += texture2D(uVolTex, vUv).rgb * uVolStrength;
                }

                // Controlled emissive HDR bloom
                if (uBloomStrength > 0.01) {
                    hdr += bloomSample * uBloomStrength;
                }

                // Exposure control -> ACES Filmic Tone Mapping
                vec3 mapped = acesToneMap(hdr * uExposure);

                // Cinematic subtle color grading (split-tone shadows/highlights + contrast + saturation)
                float lum = dot(mapped, vec3(0.2126, 0.7152, 0.0722));
                vec3 graded = mix(vec3(lum), mapped, uSaturation);
                graded = (graded - 0.5) * uContrast + 0.5;
                graded *= mix(uShadowTint, uHighlightTint, smoothstep(0.18, 0.82, lum));

                // Delicate optical vignette for cinematic framing
                vec2 vig = vUv - 0.5;
                float vigFactor = 1.0 - dot(vig, vig) * 0.26;
                graded *= clamp(vigFactor, 0.78, 1.0);

                // Linear -> exact sRGB gamma output
                gl_FragColor = vec4(toSrgb(clamp(graded, 0.0, 1.0)), 1.0);
            }
        """
    }
}

/** Alpha-cut leaf cards with soft wrapped sunlight, light through the leaves and a little wind. */
class FoliageShader {
    val program: Int = linkProgram(VERT, FRAG, "Foliage")
    val uMvp = GLES20.glGetUniformLocation(program, "uMvp")
    val uTime = GLES20.glGetUniformLocation(program, "uTime")
    val uTex = GLES20.glGetUniformLocation(program, "uTex")
    val uSunDir = GLES20.glGetUniformLocation(program, "uSunDir")
    val uSunColor = GLES20.glGetUniformLocation(program, "uSunColor")
    val uSkyColor = GLES20.glGetUniformLocation(program, "uSkyColor")
    val uGroundColor = GLES20.glGetUniformLocation(program, "uGroundColor")
    val uFogColor = GLES20.glGetUniformLocation(program, "uFogColor")
    val uFogDensity = GLES20.glGetUniformLocation(program, "uFogDensity")
    val uCameraPos = GLES20.glGetUniformLocation(program, "uCameraPos")
    val uHdrMode = GLES20.glGetUniformLocation(program, "uHdrMode")
    val aPos = GLES20.glGetAttribLocation(program, "aPos")
    val aNorm = GLES20.glGetAttribLocation(program, "aNorm")
    val aUv = GLES20.glGetAttribLocation(program, "aUv")
    val aColor = GLES20.glGetAttribLocation(program, "aColor")
    val aSway = GLES20.glGetAttribLocation(program, "aSway")

    companion object {
        private const val VERT = """
            attribute vec3 aPos;
            attribute vec3 aNorm;
            attribute vec2 aUv;
            attribute vec3 aColor;
            attribute float aSway;
            uniform mat4 uMvp;
            uniform float uTime;
            varying vec2 vUv;
            varying vec3 vColor;
            varying vec3 vNorm;
            varying vec3 vWorld;
            void main() {
                vec3 p = aPos;
                float w = sin(uTime * 1.7 + p.x * 0.35 + p.z * 0.27) * aSway;
                p.x += w * 0.09;
                p.z += w * 0.06;
                vUv = aUv; vColor = aColor; vNorm = aNorm; vWorld = p;
                gl_Position = uMvp * vec4(p, 1.0);
            }
        """

        private const val FRAG = """
            #ifdef GL_FRAGMENT_PRECISION_HIGH
            precision highp float;
            #else
            precision mediump float;
            #endif
            uniform sampler2D uTex;
            uniform vec3 uSunDir;
            uniform vec3 uSunColor;
            uniform vec3 uSkyColor;
            uniform vec3 uGroundColor;
            uniform vec3 uFogColor;
            uniform float uFogDensity;
            uniform vec3 uCameraPos;
            uniform float uHdrMode;
            varying vec2 vUv;
            varying vec3 vColor;
            varying vec3 vNorm;
            varying vec3 vWorld;

            ${GlslCommon.ACES_FUNCS}

            void main() {
                vec4 t = texture2D(uTex, vUv, -0.8);
                if (t.a < 0.38) discard;
                vec3 albedo = pow(max(t.rgb / t.a * vColor, vec3(0.0001)), vec3(2.2));
                vec3 n = normalize(vNorm);
                vec3 l = normalize(uSunDir);
                vec3 v = normalize(uCameraPos - vWorld);
                float wrap = clamp(dot(n, l) * 0.6 + 0.4, 0.0, 1.0);
                float through = pow(max(dot(-v, l), 0.0001), 4.0) * 0.5;
                vec3 amb = mix(uGroundColor, uSkyColor, clamp(n.y * 0.5 + 0.5, 0.0, 1.0));
                vec3 col = albedo * (pow(max(amb, vec3(0.0001)), vec3(1.6)) * 1.3 + uSunColor * (wrap * 0.85 + through));
                float dist = length(uCameraPos - vWorld);
                float fog = 1.0 - exp(-pow(max(dist * uFogDensity, 0.0001), 1.48));
                vec3 fogLin = pow(max(uFogColor, vec3(0.0001)), vec3(2.2));
                col = mix(col, fogLin, clamp(fog, 0.0, 0.96));
                if (uHdrMode > 0.5) {
                    gl_FragColor = vec4(encodeHdr(col), 1.0);
                } else {
                    gl_FragColor = vec4(toSrgb(acesToneMap(col * 0.92)), 1.0);
                }
            }
        """
    }
}
