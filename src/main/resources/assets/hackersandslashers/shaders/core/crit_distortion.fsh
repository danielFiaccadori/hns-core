#version 150

uniform sampler2D Sampler0; // Texture mask
uniform sampler2D Sampler1; // Captured scene framebuffer

uniform vec2 ScreenSize;
uniform vec4 ColorModulator; // .a = distIntensity (1.0 at start -> 0.0 at 500ms)

in vec4 vertexColor; // .a = general lifetime fade
in vec2 texCoord0;

out vec4 fragColor;

void main() {
    // 1. Distortion intensity and general fade
    float distIntensity = clamp(ColorModulator.a, 0.0, 1.0);
    float fade = vertexColor.a;
    if (distIntensity * fade < 0.005) {
        discard;
    }

    // 2. Normalized radial coordinates from center of quad (-1.0 to 1.0)
    vec2 localPos = (texCoord0 - vec2(0.5, 0.5)) * 2.0;

    // Elliptical capsule falloff: covers the wide area and smoothly fades at the perimeter
    float dist = length(vec2(localPos.x * 0.70, localPos.y * 1.0));
    if (dist > 1.0) {
        discard;
    }
    float edgeFalloff = smoothstep(1.0, 0.35, dist);

    // 3. Screen UV coordinates
    vec2 screenUV = gl_FragCoord.xy / ScreenSize;

    // 4. Directional shockwave displacement + heat ripple (similar to ground shockwave)
    vec2 radialDir = dist > 0.001 ? (localPos / dist) : vec2(0.0, 1.0);
    
    // Propagating ripple wave across the blast area
    float wavePhase = dist * 16.0 - (1.0 - distIntensity) * 10.0;
    float heatRipple = sin(wavePhase) * (1.0 - dist * 0.4);
    
    // Micro heat turbulence
    vec2 heatTurbulence = vec2(
        sin(texCoord0.y * 28.0 + wavePhase * 1.4),
        cos(texCoord0.x * 28.0 + wavePhase * 1.4)
    ) * 0.35;

    // Combined displacement: strong horizontal kinetic shock + radial blast + heat ripple
    vec2 horizontalShock = vec2(localPos.x * 1.4, localPos.y * 0.4);
    vec2 disp = (horizontalShock * 0.6 + radialDir * heatRipple * 0.5 + heatTurbulence * 0.25);

    // Base strength calibrated for impactful visual punch
    float baseStrength = 0.22;
    vec2 totalDisp = disp * baseStrength * distIntensity * edgeFalloff;

    // 5. Wide Chromatic Aberration: prominent RGB channel split for kinetic impact
    // Red leads outward, Green stays centered, Blue lags behind
    float r = texture(Sampler1, clamp(screenUV + totalDisp * 1.85, 0.001, 0.999)).r;
    float g = texture(Sampler1, clamp(screenUV + totalDisp * 1.00, 0.001, 0.999)).g;
    float b = texture(Sampler1, clamp(screenUV + totalDisp * 0.15, 0.001, 0.999)).b;
    vec3 sceneDistorted = vec3(r, g, b);

    // 6. Smooth alpha blend into the background
    float alpha = edgeFalloff * fade * distIntensity;
    fragColor = vec4(sceneDistorted, alpha);
}
