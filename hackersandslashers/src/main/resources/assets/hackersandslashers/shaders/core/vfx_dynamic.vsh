#version 150

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;
in vec3 Normal;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec4 VfxParams;

out vec4 vertexColor;
out vec2 texCoord0;
out vec2 vfxChannel;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    vertexColor = Color;
    texCoord0 = UV0;

    // VfxParams.z > 0.5 uses per-vertex packed UV1 (additive * 1000, glow * 1000);
    // otherwise uses uniform VfxParams.xy for meshes that do not author per-vertex UV1 channels.
    vfxChannel = (VfxParams.z > 0.5)
        ? vec2(float(UV1.x) / 1000.0, float(UV1.y) / 1000.0)
        : VfxParams.xy;

    // Preserve unused attributes in compiled binary
    float dummy = float(UV2.x) * 0.0 + Normal.x * 0.0;
    gl_Position.z += dummy;
}

