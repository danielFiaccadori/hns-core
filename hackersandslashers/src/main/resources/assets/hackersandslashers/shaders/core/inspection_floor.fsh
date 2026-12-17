#version 150

uniform sampler2D Sampler0;
uniform vec4 SpriteUV;
uniform float TileScale;
uniform float HasBlock;

in vec4 vertexColor;
in vec2 texCoord0;

out vec4 fragColor;

void main() {
    // Quantize radial mask to the exact 16px-per-block texel grid of the floor tile
    float gridSize = 16.0 * TileScale;
    vec2 qUV = (floor(texCoord0 * gridSize) + 0.5) / gridSize;
    vec2 centered = qUV * 2.0 - 1.0;
    float dist = length(centered);

    float shadowDist = length(centered * vec2(1.45, 2.0));
    float shadowFactor = (1.0 - smoothstep(0.10, 0.65, shadowDist)) * 0.48;

    if (HasBlock < 0.5) {
        float airShadow = (1.0 - smoothstep(0.15, 0.72, shadowDist)) * 0.38;
        if (airShadow <= 0.01) {
            discard;
        }
        fragColor = vec4(0.0, 0.0, 0.0, airShadow);
        return;
    }

    float edgeFade = 1.0 - smoothstep(0.32, 0.96, dist);
    if (edgeFade <= 0.01) {
        discard;
    }

    // Center the main 1x1 block directly under the player's feet and tile outward seamlessly
    vec2 wrapped = fract((texCoord0 - 0.5) * TileScale + 0.5);
    vec2 atlasUV = mix(SpriteUV.xy, SpriteUV.zw, wrapped);

    vec4 tex = texture(Sampler0, atlasUV);
    if (tex.a <= 0.01) {
        discard;
    }

    vec3 litRgb = tex.rgb * vertexColor.rgb * (1.0 - shadowFactor);
    float outAlpha = tex.a * vertexColor.a * edgeFade;
    fragColor = vec4(litRgb, outAlpha);
}
