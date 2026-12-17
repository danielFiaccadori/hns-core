#version 150

uniform sampler2D Sampler0;
uniform vec3 RuneColor;
uniform float HasRune;

in vec4 vertexColor;
in vec2 texCoord0;

out vec4 fragColor;

void main() {
    vec4 tex = texture(Sampler0, texCoord0);
    if (tex.a <= 0.01) {
        discard;
    }

    if (HasRune < 0.5) {
        fragColor = tex * vertexColor;
        return;
    }

    float luma = dot(tex.rgb, vec3(0.299, 0.587, 0.114));
    float centerDist = length(texCoord0 - vec2(0.5));
    float centerGlow = 1.0 - smoothstep(0.05, 0.48, centerDist);

    // Detect translucent interior fill vs solid frame/bevel dynamically from the texture itself
    float semiFill = 1.0 - smoothstep(0.60, 0.90, tex.a);
    float opaqueDarkFill = smoothstep(0.85, 0.98, tex.a) * (1.0 - smoothstep(0.04, 0.14, luma));

    // Inner background tint (boosts dark/black slot centers into a colored backdrop)
    vec3 innerRgb = mix(RuneColor * 0.34, RuneColor * 0.62, centerGlow);
    float innerAlpha = max(tex.a, 0.58);

    // Bevel/rim tint preserving shading contrast while keeping pure black outer outlines dark
    float bevel = clamp((luma - 0.14) / 0.22, 0.0, 1.0);
    vec3 brightRim = mix(RuneColor, vec3(1.0), 0.28);
    vec3 rimRgb = mix(RuneColor * 0.55, brightRim, bevel);
    vec3 outlineRgb = mix(tex.rgb, RuneColor * 0.18, 0.30);

    float isOutline = smoothstep(0.85, 0.98, tex.a) * (1.0 - smoothstep(0.01, 0.05, luma));
    vec3 solidRgb = mix(mix(tex.rgb, rimRgb, 0.88), outlineRgb, isOutline);

    // Blend between interior background and solid rim cleanly
    float fillMask = max(semiFill, opaqueDarkFill * (1.0 - isOutline));
    vec3 finalRgb = mix(solidRgb, innerRgb, fillMask) * vertexColor.rgb;
    float finalAlpha = mix(tex.a, innerAlpha, semiFill) * vertexColor.a;

    fragColor = vec4(finalRgb, finalAlpha);
}
