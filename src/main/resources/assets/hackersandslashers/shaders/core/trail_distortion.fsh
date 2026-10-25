#version 150

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

uniform vec2 ScreenSize;
uniform vec4 ColorModulator;

in vec4 vertexColor;
in vec2 texCoord0;

out vec4 fragColor;

void main() {
    vec4 tex = texture(Sampler0, texCoord0);

    // 1. Lifetime fade of the entire effect over time
    float lifetimeFade = vertexColor.a;
    float effectAlpha = lifetimeFade * tex.a;
    if (effectAlpha < 0.005) {
        discard;
    }

    // 2. Color Opacity (configured by the JSON "opacity" parameter via ColorModulator.a)
    // 1.0 = completely solid color (cannot see through)
    // 0.5 = 50% color, 50% refracted background
    // 0.0 = pure transparent air distortion (no color)
    float colorOpacity = clamp(ColorModulator.a, 0.0, 1.0);

    // 3. Screen UV & Distortion displacement
    vec2 screenUV = gl_FragCoord.xy / ScreenSize;

    vec2 dispDir;
    if (abs(tex.r - tex.g) > 0.05 || abs(tex.g - tex.b) > 0.05) {
        // Tangent space normal map (R=X, G=Y)
        dispDir = (tex.rg * 2.0 - 1.0);
    } else {
        // Grayscale height/alpha mask: sample contour in UV space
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

    // Distortion strength scales with lifetime fade and configured opacity
    float distortionIntensity = clamp(ColorModulator.a, 0.0, 1.0);
    float baseStrength = 0.06;
    vec2 distortion = dispDir * baseStrength * lifetimeFade * distortionIntensity;

    // 4. Sample the distorted background (pure optical heat haze without chromatic aberration)
    vec3 sceneDistorted = texture(Sampler1, clamp(screenUV + distortion, 0.001, 0.999)).rgb;

    // 5. Output pure optical haze with natural scene colors
    fragColor = vec4(sceneDistorted, effectAlpha);
}
