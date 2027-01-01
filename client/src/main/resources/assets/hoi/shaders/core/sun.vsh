#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>

uniform sampler2D Depth;

layout(location = 0) out vec2 place;
layout(location = 1) flat out float strength;

const int POINTS = 48;

void main() {
    vec2 size = vec2(textureSize(Depth, 0));
    float open = 0.0;
    for (int i = 0; i < POINTS; i++) {
        float part = (float(i) + 0.5) / float(POINTS);
        float turn = float(i) * 2.399963;
        vec2 at = ColorModulator.xy + ModelOffset.x * sqrt(part) * vec2(cos(turn), sin(turn));
        vec2 pixel = clamp((at / vec2(ColorModulator.z, 1.0) * 0.5 + 0.5) * size, vec2(0.0), size - 1.0);
        if (texelFetch(Depth, ivec2(pixel), 0).r <= 0.0) open += 1.0 / float(POINTS);
    }
    strength = ColorModulator.w * open;
    vec2 corner = vec2((gl_VertexIndex << 1) & 2, gl_VertexIndex & 2) * 2.0 - 1.0;
    place = corner * vec2(ColorModulator.z, 1.0);
    gl_Position = strength > 0.0 ? vec4(corner, 0.0, 1.0) : vec4(2.0, 2.0, 2.0, 1.0);
}
