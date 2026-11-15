#version 150

uniform sampler2D Sampler0;
uniform vec4 ColorModulator;

in vec4 vertexColor;
in vec2 texCoord0;
in vec2 vfxChannel;

out vec4 fragColor;

void main() {
    vec4 tex = texture(Sampler0, texCoord0);

    float lifetimeAlpha = vertexColor.a * ColorModulator.a;
    float texAlpha = tex.a;
    if (lifetimeAlpha * texAlpha < 0.005) {
        discard;
    }

    float additive = clamp(vfxChannel.x, 0.0, 1.0);
    float glow = max(0.0, vfxChannel.y);
    float glowWeight = clamp(glow, 0.0, 1.0);

    float luma = max(tex.r, max(tex.g, tex.b));
    float edgeFeather = smoothstep(0.01, 0.12, luma);
    float coverageAlpha = mix(texAlpha, texAlpha * edgeFeather, glowWeight) * lifetimeAlpha;
    if (coverageAlpha < 0.005) {
        discard;
    }

    vec3 baseTint = vertexColor.rgb * ColorModulator.rgb;
    vec3 baseRgb = tex.rgb * baseTint;

    vec3 finalRgb = baseRgb;
    if (glow > 0.001) {
        float coreFactor = smoothstep(0.35, 0.92, luma);
        float tintLuma = max(baseTint.r, max(baseTint.g, baseTint.b));
        float tintMask = smoothstep(0.12, 0.45, tintLuma);
        float whiteCoreWeight = coreFactor * 0.92 * tintMask * glowWeight;
        vec3 coreColor = mix(baseTint, vec3(1.0, 1.0, 1.0), whiteCoreWeight);
        float emissiveIntensity = 1.0 + pow(coreFactor, 2.0) * 1.8 * glow * tintMask;
        vec3 glowRgb = coreColor * emissiveIntensity;
        finalRgb = mix(baseRgb, glowRgb, glowWeight);
    }

    // Premultiplied alpha crossfade between translucent (additive=0) and additive (additive=1)
    float outAlpha = coverageAlpha * (1.0 - additive);
    fragColor = vec4(finalRgb * coverageAlpha, outAlpha);
}

