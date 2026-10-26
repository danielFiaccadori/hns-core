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

    // 1. Lifetime fade of the entire blast field over time
    float lifetimeFade = vertexColor.a;
    if (lifetimeFade < 0.005) {
        discard;
    }

    // 2. Normalized radial coordinate from center of disc (-1.0 to 1.0)
    vec2 localPos = (texCoord0 - vec2(0.5, 0.5)) * 2.0;
    float distFromCenter = length(localPos);
    if (distFromCenter > 1.0) {
        discard;
    }

    // Smooth falloff towards the outer perimeter so the boundary blends seamlessly
    float edgeFalloff = smoothstep(1.0, 0.5, distFromCenter);

    // 3. Screen UV coordinates
    vec2 screenUV = gl_FragCoord.xy / ScreenSize;

    // 4. Normal map direction from texture (shockwave_pop_distortion.png)
    vec2 normalDisp = (tex.rg * 2.0 - 1.0);

    // 5. Thermal turbulence / heat haze ripple across the filled interior
    // Simulates turbulent expanding hot air from the ground slam
    vec2 radialDir = distFromCenter > 0.001 ? (localPos / distFromCenter) : vec2(0.0, 1.0);
    float wavePhase = distFromCenter * 16.0 - (1.0 - lifetimeFade) * 12.0;
    float heatRipple = sin(wavePhase) * (1.0 - distFromCenter * 0.4);
    
    vec2 heatTurbulence = vec2(
        sin(texCoord0.y * 30.0 + wavePhase * 1.5),
        cos(texCoord0.x * 30.0 + wavePhase * 1.5)
    ) * 0.35;

    // Combined displacement: normal map dome + radial blast wave + micro heat turbulence
    vec2 disp = (normalDisp * 0.6 + radialDir * heatRipple * 0.5 + heatTurbulence * 0.3);

    // 6. Impact scaling: low hops are subtle, high drops produce heavy blast distortion
    float impactScale = clamp(ColorModulator.a, 0.0, 1.0);
    float baseStrength = 0.25;

    vec2 distortion = disp * baseStrength * lifetimeFade * impactScale * edgeFalloff;

    // 7. Sample scene background with distortion (pure optical haze)
    vec3 sceneDistorted = texture(Sampler1, clamp(screenUV + distortion, 0.001, 0.999)).rgb;

    // 8. Output pure optical haze with smooth edge transition
    float alpha = edgeFalloff * lifetimeFade;
    fragColor = vec4(sceneDistorted, alpha);
}
