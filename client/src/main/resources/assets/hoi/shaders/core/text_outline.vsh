#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
layout(location = 3) in ivec2 UV2;

layout(location = 2) out vec4 vertexColor;
layout(location = 3) out vec2 texCoord0;
layout(location = 4) out vec2 corner;
layout(location = 5) flat out float bold;
layout(location = 6) flat out vec3 dark;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    vertexColor = Color;
    texCoord0 = UV0;
    corner = vec2((UV2.y >> 1) & 1, (UV2.y >> 2) & 1);
    dark = vec3((UV2.y >> 3) & 1, (UV2.y >> 4) & 1, (UV2.y >> 5) & 1);
    bold = (UV2.y & 1) == 0 ? -1.0 : float(UV2.x) / 256.0;
}
