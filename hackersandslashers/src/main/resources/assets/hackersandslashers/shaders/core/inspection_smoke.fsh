#version 150

uniform sampler2D Sampler0;
uniform float Time;
uniform vec2 RuneCenterUV;
uniform vec2 ChamberSize;
uniform vec3 SmokeColor;
uniform float Intensity;
uniform float HasIconTex;
uniform vec4 IconSpriteUV;
uniform float FrontPass;

in vec4 vertexColor;
in vec2 texCoord0;

out vec4 fragColor;

float hash21(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float valueNoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);

    float a = hash21(i);
    float b = hash21(i + vec2(1.0, 0.0));
    float c = hash21(i + vec2(0.0, 1.0));
    float d = hash21(i + vec2(1.0, 1.0));

    return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
}

float fbm(vec2 p) {
    float v = 0.0;
    float amp = 0.5;
    mat2 rot = mat2(0.8, 0.6, -0.6, 0.8);
    for (int i = 0; i < 4; i++) {
        v += amp * valueNoise(p);
        p = rot * p * 2.03 + vec2(17.1, 31.7);
        amp *= 0.5;
    }
    return v;
}

vec4 sampleIconRGBARaw(vec2 localUV) {
    if (localUV.x < 0.0 || localUV.x > 1.0 || localUV.y < 0.0 || localUV.y > 1.0) {
        return vec4(0.0);
    }
    vec2 atlasUV = mix(IconSpriteUV.xy, IconSpriteUV.zw, localUV);
    return texture(Sampler0, atlasUV);
}

// Smoothstep-bilinear sampling so nearest-neighbor item sprites never pixelate the smoke mask or bloom
vec4 sampleIconRGBASmooth(vec2 localUV, vec2 cellPixels) {
    if (localUV.x < -0.1 || localUV.x > 1.1 || localUV.y < -0.1 || localUV.y > 1.1) {
        return vec4(0.0);
    }
    vec2 fPos = localUV * cellPixels - 0.5;
    vec2 base = floor(fPos);
    vec2 f = fract(fPos);
    vec2 u = f * f * (3.0 - 2.0 * f);

    vec4 c00 = sampleIconRGBARaw((base + vec2(0.5, 0.5)) / cellPixels);
    vec4 c10 = sampleIconRGBARaw((base + vec2(1.5, 0.5)) / cellPixels);
    vec4 c01 = sampleIconRGBARaw((base + vec2(0.5, 1.5)) / cellPixels);
    vec4 c11 = sampleIconRGBARaw((base + vec2(1.5, 1.5)) / cellPixels);

    // Premultiply RGB by alpha before blending to prevent transparent-pixel dark fringes
    vec3 rgb00 = c00.rgb * c00.a;
    vec3 rgb10 = c10.rgb * c10.a;
    vec3 rgb01 = c01.rgb * c01.a;
    vec3 rgb11 = c11.rgb * c11.a;

    float a = mix(mix(c00.a, c10.a, u.x), mix(c01.a, c11.a, u.x), u.y);
    vec3 rgb = mix(mix(rgb00, rgb10, u.x), mix(rgb01, rgb11, u.x), u.y);
    return vec4(rgb, a);
}

float sampleIconAlphaSmooth(vec2 localUV, vec2 cellPixels) {
    return sampleIconRGBASmooth(localUV, cellPixels).a;
}

// Extracts only bright + saturated pixels (ignoring neutral/dark stone) and boosts color saturation
vec3 sampleSaturatedEmission(vec2 localUV, vec2 cellPixels) {
    vec4 s = sampleIconRGBASmooth(localUV, cellPixels);
    if (s.a <= 0.005) {
        return vec3(0.0);
    }
    vec3 rgb = s.rgb / max(s.a, 0.005);
    float maxC = max(rgb.r, max(rgb.g, rgb.b));
    float minC = min(rgb.r, min(rgb.g, rgb.b));
    float sat = (maxC - minC) / max(maxC, 0.001);
    float luma = dot(rgb, vec3(0.299, 0.587, 0.114));

    float brightMask = smoothstep(0.25, 0.72, maxC);
    float satMask = smoothstep(0.20, 0.62, sat);
    float hotCore = smoothstep(0.84, 0.99, luma);
    float energy = max(brightMask * satMask, hotCore * 0.68) * s.a;

    vec3 vivid = max(mix(vec3(luma), rgb, 1.65), vec3(0.0));
    vec3 tinted = mix(vivid, max(SmokeColor * 1.25, vivid), 0.14);
    // Subtle hot core lift so saturated red/blue cores stay luminescent without washing out the halo
    tinted = mix(tinted, vec3(1.0), 0.14 * energy);
    return tinted * energy;
}

// Soft circular Gaussian-like dilation (preserving detached fragments) with upward smoke drift
float computeSilhouetteField(vec2 iconLocal, vec2 cellPixels) {
    float sum = sampleIconAlphaSmooth(iconLocal + vec2(0.0, 0.05), cellPixels) * 1.4;
    float weightSum = 1.4;

    const float STEP_ANGLE = 0.78539816; // pi / 4 (8 directions)
    for (int i = 0; i < 8; i++) {
        float ang = float(i) * STEP_ANGLE;
        vec2 dir = vec2(cos(ang), sin(ang));

        sum += sampleIconAlphaSmooth(iconLocal + dir * 0.20 + vec2(0.0, 0.13), cellPixels) * 0.90;
        weightSum += 0.90;

        sum += sampleIconAlphaSmooth(iconLocal + dir * 0.42 + vec2(0.0, 0.28), cellPixels) * 0.48;
        weightSum += 0.48;
    }

    float avg = sum / max(weightSum, 0.001);
    return smoothstep(0.02, 0.44, avg);
}

// Multi-ring additive bloom extracted from saturated/bright areas of the rune texture
vec3 computeSaturatedBloom(vec2 iconLocal, vec2 cellPixels) {
    if (iconLocal.x < -0.65 || iconLocal.x > 1.65 || iconLocal.y < -0.65 || iconLocal.y > 1.65) {
        return vec3(0.0);
    }

    vec3 accum = sampleSaturatedEmission(iconLocal, cellPixels) * 1.25;

    const float STEP_ANGLE = 0.78539816;
    for (int i = 0; i < 8; i++) {
        float ang = float(i) * STEP_ANGLE;
        vec2 dir = vec2(cos(ang), sin(ang));

        accum += sampleSaturatedEmission(iconLocal + dir * 0.08, cellPixels) * 0.85;
        accum += sampleSaturatedEmission(iconLocal + dir * 0.17, cellPixels) * 0.55;
        accum += sampleSaturatedEmission(iconLocal + dir * 0.29, cellPixels) * 0.36;
        accum += sampleSaturatedEmission(iconLocal + dir * 0.45, cellPixels) * 0.20;
    }

    // Divide by energy-conserving gain (~4.2) rather than tap count so sparse 16x16 rune veins still bloom brightly
    vec3 rawBloom = accum / 4.2;
    return rawBloom / (vec3(1.0) + rawBloom * 0.40);
}

void main() {
    if (Intensity <= 0.001) {
        discard;
    }

    float aspect = ChamberSize.x / max(ChamberSize.y, 1.0);
    vec2 p = (texCoord0 - RuneCenterUV) * vec2(aspect, 1.0);

    vec2 shapedP = vec2(p.x * 1.10, p.y < 0.0 ? p.y * 0.85 : p.y * 1.20);
    float dist = length(shapedP);
    float radialMask = 1.0 - smoothstep(0.05, 0.29, dist);

    vec2 cellPixels = max(vec2(1.0), vec2(textureSize(Sampler0, 0)) * abs(IconSpriteUV.zw - IconSpriteUV.xy));
    vec2 iconSizeUV = vec2(16.0) / max(ChamberSize, vec2(1.0));
    vec2 iconLocal = (texCoord0 - RuneCenterUV) / iconSizeUV + 0.5;

    // Front pass: pure additive saturated glow radiating from bright/saturated areas of the sprite
    if (FrontPass > 0.5) {
        float pulse = 0.88 + 0.12 * sin(Time * 2.2);
        vec3 bloomRgb;
        if (HasIconTex > 0.5) {
            bloomRgb = computeSaturatedBloom(iconLocal, cellPixels);
        } else {
            float fallbackGlow = exp(-dist * dist * 55.0) * 0.72;
            bloomRgb = mix(SmokeColor, vec3(1.0), 0.12) * fallbackGlow;
        }

        float strength = clamp(Intensity * 2.05, 0.0, 1.0) * pulse * vertexColor.a;
        vec3 finalGlow = bloomRgb * strength * vertexColor.rgb;
        float glowPeak = max(finalGlow.r, max(finalGlow.g, finalGlow.b));
        if (glowPeak <= 0.002) {
            discard;
        }
        // Keep tiny non-zero alpha for driver compatibility while preserving ~98% additive destination pass-through
        fragColor = vec4(finalGlow, min(glowPeak * 0.04, 0.03));
        return;
    }

    // Back pass: muted atmospheric smoke behind the rune
    float shapeMask = radialMask;
    if (HasIconTex > 0.5) {
        float silhouette = computeSilhouetteField(iconLocal, cellPixels);
        shapeMask = max(silhouette, radialMask * 0.35);
    }

    if (shapeMask <= 0.002) {
        discard;
    }

    float t = Time * 0.36;
    vec2 q = p * 5.6;

    vec2 warp1 = vec2(
        fbm(q + vec2(0.0, t * 0.85)),
        fbm(q + vec2(5.2, 1.3 + t * 0.65))
    );
    vec2 r = q + 1.15 * (warp1 - 0.5) + vec2(0.0, t * 1.15);
    float n = fbm(r + 0.60 * vec2(
        fbm(r + vec2(1.7, 9.2)),
        fbm(r + vec2(8.3, 2.8))
    ));

    float coreBoost = 1.0 - smoothstep(0.0, 0.16, dist);
    float density = smoothstep(0.20, 0.68, n + coreBoost * 0.20) * shapeMask;

    float alpha = clamp(density * Intensity, 0.0, 1.0) * vertexColor.a;
    if (alpha <= 0.002) {
        discard;
    }

    // Keep background smoke slightly more muted so the saturated foreground crystal bloom pops
    float smokeLuma = dot(SmokeColor, vec3(0.299, 0.587, 0.114));
    vec3 mutedSmoke = mix(SmokeColor, vec3(smokeLuma), 0.22);
    vec3 darkMist = mutedSmoke * 0.48 + vec3(0.05);
    vec3 brightCore = mix(mutedSmoke, vec3(0.92), 0.28);
    vec3 rgb = mix(darkMist, brightCore, smoothstep(0.24, 0.72, n)) * vertexColor.rgb;

    fragColor = vec4(rgb * alpha, alpha);
}
