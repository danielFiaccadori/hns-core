#version 150

uniform sampler2D Sampler0;
uniform vec4 ColorModulator;

in vec4 vertexColor;
in vec2 texCoord0;

out vec4 fragColor;

void main() {
    vec4 tex = texture(Sampler0, texCoord0);

    // 1. Alpha cutoff for transparent parts of skins, items, or armors
    if (tex.a < 0.05) {
        discard;
    }

    // 2. Alpha calculation from vertex and modulator
    float a = vertexColor.a * ColorModulator.a;
    if (a < 0.005) {
        discard;
    }

    // 3. Texture luminance to preserve detail (eyes, shading, weapon edges)
    float luma = dot(tex.rgb, vec3(0.299, 0.587, 0.114));

    // 4. Overexposed / blown-out glow math:
    // Blend the textured details with the tint, blowing out midtones and highlights
    vec3 tint = vertexColor.rgb * ColorModulator.rgb;
    vec3 baseTint = tex.rgb * tint * 1.5;

    // Mix towards incandescent tint + luminance boost for an intense flash appearance
    vec3 blownColor = mix(baseTint, tint + vec3(0.65 * luma), 0.70);
    // Incandescent hot core on high luma regions
    blownColor += vec3(pow(luma, 2.0) * 0.75) * tint;

    // 5. Premultiplied Alpha output:
    // Emitted light scales directly with alpha, fading completely to zero as afterimage expires
    vec3 finalRgb = blownColor * a;
    float finalAlpha = a * tex.a;

    fragColor = vec4(finalRgb, finalAlpha);
}
