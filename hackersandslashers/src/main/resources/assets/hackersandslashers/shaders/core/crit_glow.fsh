#version 150

uniform sampler2D Sampler0;
uniform vec4 ColorModulator; // .a = splitIntensity (1.0 -> 0.0)

in vec4 vertexColor; // rgb = tint color, a = lifetime fade
in vec2 texCoord0;

out vec4 fragColor;

void main() {
    float splitIntensity = clamp(ColorModulator.a, 0.0, 1.0);
    float fade = vertexColor.a;
    if (fade < 0.005) {
        discard;
    }

    // Horizontal chromatic split offset in UV space
    // 0.07 corresponds to ~1 texel on a 15x15 icon
    float splitOffset = 0.07 * splitIntensity;

    vec2 uvR = texCoord0 - vec2(splitOffset, 0.0);
    vec2 uvG = texCoord0;
    vec2 uvB = texCoord0 + vec2(splitOffset, 0.0);

    float aR = (uvR.x >= 0.0 && uvR.x <= 1.0 && uvR.y >= 0.0 && uvR.y <= 1.0) ? texture(Sampler0, uvR).a : 0.0;
    float aG = (uvG.x >= 0.0 && uvG.x <= 1.0 && uvG.y >= 0.0 && uvG.y <= 1.0) ? texture(Sampler0, uvG).a : 0.0;
    float aB = (uvB.x >= 0.0 && uvB.x <= 1.0 && uvB.y >= 0.0 && uvB.y <= 1.0) ? texture(Sampler0, uvB).a : 0.0;

    float maxAlpha = max(aR, max(aG, aB));
    if (maxAlpha < 0.01) {
        discard;
    }

    // Red fringe on the left (-X), Cyan fringe on the right (+X)
    vec3 redFringe = vec3(1.0, 0.15, 0.25);
    vec3 cyanFringe = vec3(0.15, 0.85, 1.0);
    vec3 baseColor = vertexColor.rgb * ColorModulator.rgb;

    float rExcess = clamp(aR - aG, 0.0, 1.0);
    float bExcess = clamp(aB - aG, 0.0, 1.0);

    vec3 color = baseColor;
    color = mix(color, redFringe, rExcess);
    color = mix(color, cyanFringe, bExcess);

    // Boost emissive punch slightly during initial kinetic impact
    color *= (1.0 + splitIntensity * 0.35);

    float finalAlpha = maxAlpha * fade;
    fragColor = vec4(color, finalAlpha);
}
