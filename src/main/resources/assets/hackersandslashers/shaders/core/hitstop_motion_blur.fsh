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
        fragColor = vec4(baseColor.rgb, 1.0);
        return;
    }

    // Normalized elliptical distance to focal center, aspect-ratio corrected
    float aspect = ScreenSize.x / max(ScreenSize.y, 1.0);
    vec2 diff = texCoord0 - FocalCenter;
    diff.x *= aspect;
    vec2 radius = FocalRadius;
    radius.x *= aspect;

    float dist = length(diff / max(radius, vec2(0.001)));

    // Smoothstep focal mask: 0.0 in the center character deadzone, ramping to 1.0 in periphery
    float mask = smoothstep(0.3, 0.9, dist);
    if (mask <= 0.001) {
        fragColor = vec4(baseColor.rgb, 1.0);
        return;
    }

    // Lateral displacement (uniform across screen)
    vec2 lateralDisp = MotionVector;

    // Forward radial displacement (expands outward from focal center)
    vec2 radialDir = texCoord0 - FocalCenter;
    vec2 radialDisp = radialDir * ForwardIntensity;

    // Displacement scaled by focal mask so blur length eases in naturally
    vec2 totalDisp = (lateralDisp + radialDisp) * mask;

    // Clamp maximum blur offset (at most ~4% of screen) to prevent dizzying streaks
    float maxOffset = 0.040;
    float len = length(totalDisp);
    if (len > maxOffset && len > 0.0001) {
        totalDisp = (totalDisp / len) * maxOffset;
    }

    // Directional accumulation blur: 8 evenly distributed bilateral samples
    vec4 accum = vec4(0.0);
    const int SAMPLES = 8;
    for (int i = 0; i < SAMPLES; i++) {
        float t = (float(i) / float(SAMPLES - 1)) - 0.5; // -0.5 to +0.5 along motion line
        vec2 sampleUV = clamp(texCoord0 + totalDisp * t, vec2(0.001), vec2(0.999));
        accum += texture(Sampler0, sampleUV);
    }

    vec4 blurredColor = accum / float(SAMPLES);

    // Smoothly blend base scene with blurred scene based on mask and remaining lifetime strength
    float blendAmount = clamp(mask * BlurStrength, 0.0, 1.0);
    vec3 finalRgb = mix(baseColor.rgb, blurredColor.rgb, blendAmount);

    // Always output alpha 1.0 to guarantee frame is never culled by destination blend
    fragColor = vec4(finalRgb, 1.0);
}
