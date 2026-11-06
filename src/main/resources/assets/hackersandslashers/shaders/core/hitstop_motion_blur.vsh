#version 150

in vec3 Position;
in vec2 UV0;
in vec4 Color;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec4 ColorModulator;

out vec4 vertexColor;
out vec2 texCoord0;

void main() {
    float dummy = (ModelViewMat[0][0] + ProjMat[0][0]) * 0.0;
    gl_Position = vec4(Position.xy, dummy, 1.0);
    vertexColor = Color * ColorModulator;
    texCoord0 = UV0;
}
