#version 150

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;
in vec3 Normal;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;

out vec4 vertexColor;
out vec2 texCoord0;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    vertexColor = Color;
    texCoord0 = UV0;

    // Depth bias towards camera to completely eliminate Z-fighting against base entity models
    gl_Position.z -= 0.0003 * gl_Position.w;

    // Preserve all vertex attributes in compiled binary
    float dummy = float(UV1.x + UV2.x) * 0.0 + Normal.x * 0.0;
    gl_Position.z += dummy;
}
