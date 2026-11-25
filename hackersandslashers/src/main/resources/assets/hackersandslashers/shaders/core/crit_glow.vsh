#version 150

in vec3 Position;
in vec4 Color;
in vec2 UV0;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec4 ColorModulator;

out vec4 vertexColor;
out vec2 texCoord0;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    // Keep Color.a intact without pre-multiplying by ColorModulator.a here,
    // so ColorModulator.a can serve as splitIntensity in the fragment shader
    // while vertexColor.a retains the icon's true opacity and fade.
    vertexColor = Color;
    texCoord0 = UV0;
}
