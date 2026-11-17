#version 150

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform sampler2D Sampler2;

uniform vec2 ScreenSize;
uniform vec4 ColorModulator;
uniform vec4 DistortionConfig;

in vec4 vertexColor;
in vec2 texCoord0;
in vec2 vfxChannel;

out vec4 fragColor;

// Depth-guarded background sampling: prevents foreground objects (player weapon/hands)
// from being refracted or smeared into the distorted background.
vec3 sampleGuardedScene(vec2 targetUV, vec2 fallbackUV, float fragZ) {
    vec2 clampedUV = clamp(targetUV, 0.001, 0.999);
    float sceneDepth = texture(Sampler2, clampedUV).r;
    // In OpenGL window coordinates, smaller depth values are closer to the near plane (camera).
    // If the sampled depth is strictly closer than the trail fragment, it hit a foreground object.
    if (sceneDepth > 0.0 && sceneDepth < (fragZ - 0.0001)) {
        return texture(Sampler1, clamp(fallbackUV, 0.001, 0.999)).rgb;
    }
    return texture(Sampler1, clampedUV).rgb;
}

void main() {
    vec4 tex = texture(Sampler0, texCoord0);

    // 1. Lifetime fade and effect strength (drives distortion/blur radius instead of double-exposure alpha)
    float lifetimeFade = vertexColor.a;
    float effectAlpha = clamp(lifetimeFade * tex.a, 0.0, 1.0);
    if (effectAlpha < 0.005) {
        discard;
    }

    // Smoothly ramp coverage to opaque once inside the active mask so the blurred/distorted buffer
    // replaces the sharp background instead of blending semi-transparently over it.
    float surfaceCoverage = smoothstep(0.005, 0.18, effectAlpha);
    float strengthFactor = sqrt(effectAlpha);

    // 2. Uniform extraction
    // ColorModulator.a: Surface color tint opacity (0.0 = pure distortion, 1.0 = solid surface tint)
    float colorOpacity = clamp(ColorModulator.a, 0.0, 1.0);

    // DistortionConfig:
    // x: type (0.0 = haze, 1.0 = blur, 2.0 = motion_blur)
    // y: intensity multiplier
    int distType = int(DistortionConfig.x + 0.5);
    float intensity = max(0.0, DistortionConfig.y);
    float additive = clamp(vfxChannel.x, 0.0, 1.0);
    float glow = max(0.0, vfxChannel.y);
    float glowWeight = clamp(glow, 0.0, 1.0);

    vec2 screenUV = gl_FragCoord.xy / ScreenSize;
    float fragZ = gl_FragCoord.z;

    vec3 sceneColor = vec3(0.0);

    if (distType == 1) {
        // --- TYPE 1: BLUR (Isotropic Radial Multi-Tap Background Blur) ---
        vec2 blurRadiusUV = vec2(6.5 * intensity * strengthFactor) / ScreenSize;
        vec3 accum = vec3(0.0);
        float totalWeight = 0.0;

        vec2 offsets[8] = vec2[](
            vec2( 0.0,  1.0), vec2( 0.0, -1.0),
            vec2( 1.0,  0.0), vec2(-1.0,  0.0),
            vec2( 0.707,  0.707), vec2(-0.707,  0.707),
            vec2( 0.707, -0.707), vec2(-0.707, -0.707)
        );

        accum += sampleGuardedScene(screenUV, screenUV, fragZ) * 2.0;
        totalWeight += 2.0;

        for (int i = 0; i < 8; i++) {
            vec2 tapUV = screenUV + offsets[i] * blurRadiusUV;
            accum += sampleGuardedScene(tapUV, screenUV, fragZ);
            totalWeight += 1.0;
        }
        sceneColor = accum / totalWeight;

    } else if (distType == 2) {
        // --- TYPE 2: MOTION BLUR (Directional Multi-Tap along true screen-space U tangent) ---
        vec2 dUV_x = dFdx(texCoord0);
        vec2 dUV_y = dFdy(texCoord0);
        // True screen-space tangent along constant V is proportional to (dFdy(v), -dFdx(v)) from the inverse 2x2 UV Jacobian
        vec2 motionDir = vec2(dUV_y.y, -dUV_x.y);
        float motionLen = length(motionDir);
        if (motionLen > 1e-6) {
            motionDir /= motionLen;
        } else {
            vec2 fallbackDir = vec2(dUV_x.x, dUV_y.x);
            float fbLen = length(fallbackDir);
            motionDir = fbLen > 1e-6 ? (fallbackDir / fbLen) : vec2(1.0, 0.0);
        }

        // Interleaved gradient noise breaks multi-tap banding into a continuous smear
        float ign = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
        float jitter = ign - 0.5;

        float maxHalfSpanPx = 14.0 * intensity * strengthFactor;
        vec2 stepUV = (motionDir * (maxHalfSpanPx / 6.0)) / ScreenSize;
        vec3 accum = vec3(0.0);
        float totalWeight = 0.0;

        for (int i = -6; i <= 6; i++) {
            float offsetIndex = float(i) + jitter;
            float weight = 1.0 - (abs(offsetIndex) / 7.0);
            vec2 tapUV = screenUV + stepUV * offsetIndex;
            accum += sampleGuardedScene(tapUV, screenUV, fragZ) * weight;
            totalWeight += weight;
        }
        sceneColor = accum / max(totalWeight, 0.0001);

    } else {
        // --- TYPE 0: HAZE (Refractive Slope / Normal Map Optical Displacement) ---
        bool isNormalMap = (abs(tex.r - tex.g) > 0.05 || abs(tex.g - tex.b) > 0.05);
        vec2 dispDir;
        if (isNormalMap) {
            // Tangent space normal map (R=X, G=Y)
            dispDir = (tex.rg * 2.0 - 1.0);
        } else {
            // Grayscale height/alpha mask: sample contour gradient in UV space
            vec2 dUV = vec2(1.0 / 128.0, 1.0 / 128.0);
            float hL = texture(Sampler0, texCoord0 - vec2(dUV.x, 0.0)).r;
            float hR = texture(Sampler0, texCoord0 + vec2(dUV.x, 0.0)).r;
            float hD = texture(Sampler0, texCoord0 - vec2(0.0, dUV.y)).r;
            float hU = texture(Sampler0, texCoord0 + vec2(0.0, dUV.y)).r;

            vec2 slope = vec2(hR - hL, hU - hD);
            float slopeLen = length(slope);
            if (slopeLen > 0.001) {
                dispDir = slope / slopeLen;
            } else {
                dispDir = (texCoord0 - vec2(0.5, 0.5));
                float len = length(dispDir);
                if (len > 0.001) dispDir /= len; else dispDir = vec2(0.0, 1.0);
            }
        }

        float baseStrength = 0.025 * intensity;
        vec2 distortion = dispDir * baseStrength * effectAlpha;
        sceneColor = sampleGuardedScene(screenUV + distortion, screenUV, fragZ);
    }

    // 3. Layer surface color with optional core glow
    bool isNormalMap = (abs(tex.r - tex.g) > 0.05 || abs(tex.g - tex.b) > 0.05);
    vec3 tint = vertexColor.rgb * ColorModulator.rgb;
    vec3 baseLayerColor = isNormalMap ? tint : (tex.rgb * tint);

    vec3 layerColor = baseLayerColor;
    if (glow > 0.001) {
        float luma = max(tex.r, max(tex.g, tex.b));
        float coreFactor = smoothstep(0.35, 0.92, luma);
        float tintLuma = max(tint.r, max(tint.g, tint.b));
        float tintMask = smoothstep(0.12, 0.45, tintLuma);
        float whiteCoreWeight = coreFactor * 0.92 * tintMask * glowWeight;
        vec3 coreColor = mix(baseLayerColor, vec3(1.0, 1.0, 1.0), whiteCoreWeight);
        float emissiveIntensity = 1.0 + pow(coreFactor, 2.0) * 1.8 * glow * tintMask;
        layerColor = mix(baseLayerColor, coreColor * emissiveIntensity, glowWeight);
    }

    // 4. Dynamic Surface Compositing over Refracted Scene
    float tintFactor = colorOpacity * effectAlpha;
    vec3 translucentRgb = mix(sceneColor, layerColor, tintFactor);
    vec3 additiveRgb = sceneColor + layerColor * tintFactor;
    vec3 finalRgb = mix(translucentRgb, additiveRgb, additive);

    // 5. Output final color with full coverage in effect core and soft alpha edge
    fragColor = vec4(finalRgb, surfaceCoverage);
}
