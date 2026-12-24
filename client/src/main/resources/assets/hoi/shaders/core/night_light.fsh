#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

void main() {
    int block = int(texCoord.x * 16.0);
    fragColor = vec4(block == 15 ? vec3(1.0) : block == 1 ? ModelOffset : ColorModulator.rgb, 1.0);
}
