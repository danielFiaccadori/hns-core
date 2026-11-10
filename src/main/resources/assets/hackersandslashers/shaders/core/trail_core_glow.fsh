#version 150

uniform sampler2D Sampler0;
uniform vec4 ColorModulator;

in vec4 vertexColor;
in vec2 texCoord0;

out vec4 fragColor;

void main() {
    vec4 tex = texture(Sampler0, texCoord0);

    // 1. Lifetime fade and layer opacity
    float lifetimeAlpha = vertexColor.a * ColorModulator.a;
    float texAlpha = tex.a;
    if (lifetimeAlpha * texAlpha < 0.005) {
        discard;
    }

    // 2. Measure luminance/intensity of the texture mask
    float luma = max(tex.r, max(tex.g, tex.b));
    if (luma < 0.01) {
        discard;
    }

    // 3. Smooth feathering at the outer contour to ensure anti-aliased edges
    float edgeFeather = smoothstep(0.01, 0.12, luma) * texAlpha;

    // 4. Core vs Aura separation:
    // - Low-mid luma (fringe): rich, saturated base color (e.g. vivid blue or fiery orange)
    // - High luma (core): blazingly bright, pushing towards incandescent white
    // Note: White core and emissive boost are modulated by tint brightness so dark/shadow weapons stay deep black
    float coreFactor = smoothstep(0.35, 0.92, luma);

    vec3 tint = vertexColor.rgb * ColorModulator.rgb;
    float tintLuma = max(tint.r, max(tint.g, tint.b));
    float whiteCoreWeight = coreFactor * 0.92 * smoothstep(0.12, 0.45, tintLuma);
    vec3 coreColor = mix(tint, vec3(1.0, 1.0, 1.0), whiteCoreWeight);

    // 5. Emissive intensity boost for the hot core:
    // Pushes values beyond 1.0 to trigger HDR bloom on shaders and punchy contrast on vanilla
    float emissiveIntensity = 1.0 + pow(coreFactor, 2.0) * 1.8 * smoothstep(0.12, 0.45, tintLuma);
    vec3 finalRgb = coreColor * emissiveIntensity;

    // 6. Premultiplied Alpha calculation:
    // Body maintains solid alpha coverage over the background, core adds intense light
    float finalAlpha = edgeFeather * lifetimeAlpha;

    fragColor = vec4(finalRgb * finalAlpha, finalAlpha);
}
