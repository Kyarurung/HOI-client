#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
layout(location = 3) in ivec2 UV2;

layout(location = 2) flat out vec4 mode;
layout(location = 3) out vec2 maskPlace;
layout(location = 4) out vec2 texturePlace;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    mode = Color;
    maskPlace = UV0;
    texturePlace = vec2(UV2) / 2048.0;
}
