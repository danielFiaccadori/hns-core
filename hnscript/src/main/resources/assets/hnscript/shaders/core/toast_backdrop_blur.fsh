#version 150

uniform sampler2D Sampler0;

uniform vec2 ScreenSize;
uniform float BlurRadius;

in vec4 vertexColor;

out vec4 fragColor;

void main() {
    vec2 safeScreen = max(ScreenSize, vec2(1.0));
    vec2 uv = gl_FragCoord.xy / safeScreen;

    if (BlurRadius <= 0.1) {
        vec4 baseSample = texture(Sampler0, clamp(uv, vec2(0.001), vec2(0.999)));
        fragColor = vec4(baseSample.rgb * vertexColor.rgb, vertexColor.a);
        return;
    }

    vec2 texelStep = BlurRadius / safeScreen;

    // 17-tap two-ring Gaussian-weighted disk blur over GL_LINEAR framebuffer capture
    vec3 sum = texture(Sampler0, clamp(uv, vec2(0.001), vec2(0.999))).rgb * 0.06;
    float totalWeight = 0.06;

    const int RING_TAPS = 8;
    const float TWO_PI = 6.28318530718;

    // Inner ring (radius 0.45x, staggered 22.5 deg)
    for (int i = 0; i < RING_TAPS; i++) {
        float angle = (float(i) + 0.5) * (TWO_PI / float(RING_TAPS));
        vec2 offset = vec2(cos(angle), sin(angle)) * texelStep * 0.45;
        vec2 sampleUv = clamp(uv + offset, vec2(0.001), vec2(0.999));
        sum += texture(Sampler0, sampleUv).rgb * 0.0675;
        totalWeight += 0.0675;
    }

    // Outer ring (radius 1.0x)
    for (int i = 0; i < RING_TAPS; i++) {
        float angle = float(i) * (TWO_PI / float(RING_TAPS));
        vec2 offset = vec2(cos(angle), sin(angle)) * texelStep;
        vec2 sampleUv = clamp(uv + offset, vec2(0.001), vec2(0.999));
        sum += texture(Sampler0, sampleUv).rgb * 0.05;
        totalWeight += 0.05;
    }

    vec3 blurredRgb = sum / totalWeight;
    fragColor = vec4(blurredRgb * vertexColor.rgb, vertexColor.a);
}
