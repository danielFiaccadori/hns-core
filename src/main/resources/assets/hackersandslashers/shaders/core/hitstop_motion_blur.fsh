#version 150

uniform sampler2D Sampler0;

uniform vec2 ScreenSize;
uniform vec2 MotionVector;
uniform float ForwardIntensity;
uniform vec2 FocalCenter;
uniform vec2 FocalRadius;
uniform float BlurStrength;

in vec4 vertexColor;
in vec2 texCoord0;

out vec4 fragColor;

void main() {
    vec4 baseColor = texture(Sampler0, texCoord0);

    if (BlurStrength <= 0.001) {
        fragColor = baseColor;
        return;
    }

    // Normalized elliptical distance to focal center, aspect-ratio corrected
    float aspect = ScreenSize.x / max(ScreenSize.y, 1.0);
    vec2 diff = texCoord0 - FocalCenter;
    diff.x *= aspect;
    vec2 radius = FocalRadius;
    radius.x *= aspect;

    float dist = length(diff / max(radius, vec2(0.001)));

    // Smoothstep focal mask: 0.0 in the center (deadzone), ramping to 1.0 towards periphery
    float mask = smoothstep(0.7, 1.4, dist);
    if (mask <= 0.001) {
        fragColor = baseColor;
        return;
    }

    // Lateral displacement (uniform across screen)
    vec2 lateralDisp = MotionVector;

    // Forward radial displacement (expands from focal center)
    vec2 radialDir = texCoord0 - FocalCenter;
    vec2 radialDisp = radialDir * ForwardIntensity;

    // Total displacement modulated by focal mask and master strength
    vec2 totalDisp = (lateralDisp + radialDisp) * mask * BlurStrength;

    // Clamp maximum blur offset to keep it subtle and punchy (at most ~1.8% of screen)
    float maxOffset = 0.018;
    float len = length(totalDisp);
    if (len > maxOffset && len > 0.0001) {
        totalDisp = (totalDisp / len) * maxOffset;
    }

    // Directional accumulation blur: 6 bilateral weighted samples
    vec4 accum = vec4(0.0);
    const int SAMPLES = 6;
    float weights[6] = float[6](0.10, 0.20, 0.35, 0.35, 0.20, 0.10);
    float totalWeight = 1.30;

    for (int i = 0; i < SAMPLES; i++) {
        float t = (float(i) / float(SAMPLES - 1)) - 0.5;
        vec2 sampleUV = clamp(texCoord0 + totalDisp * t, vec2(0.001), vec2(0.999));
        accum += texture(Sampler0, sampleUV) * weights[i];
    }

    vec4 blurredColor = accum / totalWeight;

    // Output: smoothly blend base color and blurred color
    fragColor = mix(baseColor, blurredColor, mask * BlurStrength);
}

