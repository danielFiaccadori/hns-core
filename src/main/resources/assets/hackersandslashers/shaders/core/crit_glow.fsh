#version 150

uniform sampler2D Sampler0;
uniform vec4 ColorModulator;

in vec4 vertexColor;
in vec2 texCoord0;

out vec4 fragColor;

void main() {
    float centerAlpha = texture(Sampler0, texCoord0).a;

    // 8-tap sampling kernel to softly dilate and blur the crit icon silhouette
    vec2 step = vec2(1.0 / 18.0, 1.0 / 18.0);
    float a = 0.0;
    a += texture(Sampler0, texCoord0 + vec2(-step.x, 0.0)).a;
    a += texture(Sampler0, texCoord0 + vec2(step.x, 0.0)).a;
    a += texture(Sampler0, texCoord0 + vec2(0.0, -step.y)).a;
    a += texture(Sampler0, texCoord0 + vec2(0.0, step.y)).a;
    a += texture(Sampler0, texCoord0 + vec2(-step.x, -step.y) * 0.707).a;
    a += texture(Sampler0, texCoord0 + vec2(step.x, -step.y) * 0.707).a;
    a += texture(Sampler0, texCoord0 + vec2(-step.x, step.y) * 0.707).a;
    a += texture(Sampler0, texCoord0 + vec2(step.x, step.y) * 0.707).a;

    float surrounding = a / 8.0;

    // Form an outer neon aura around the silhouette, softer in the center so it never obscures the icon
    float aura = clamp(surrounding * 1.6, 0.0, 1.0);
    float rimEmphasis = mix(aura * 0.4, aura, clamp(1.0 - centerAlpha * 0.8, 0.0, 1.0));

    if (rimEmphasis < 0.01) {
        discard;
    }

    // Vibrant Light Purple Neon (#d48cff / vec3(0.83, 0.55, 1.0))
    vec3 lightPurpleNeon = vec3(0.83, 0.55, 1.0);

    // Subtle tint modulation if custom color is passed
    vec3 glowColor = mix(lightPurpleNeon, vertexColor.rgb * vec3(1.1, 0.7, 1.3), 0.25);

    // Reduced overall alpha: soft, translucent neon bloom (around 45% max)
    float finalAlpha = rimEmphasis * vertexColor.a * ColorModulator.a * 0.48;
    fragColor = vec4(glowColor, finalAlpha);
}
