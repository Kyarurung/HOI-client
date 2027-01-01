#version 330
#extension GL_ARB_separate_shader_objects : require

#include <hoi:blast.glsl>

uniform sampler2D Depth;

layout(location = 0) out vec2 corner;
layout(location = 1) flat out vec4 open[4];

const int POINTS = 24;

void main() {
    vec2 size = vec2(textureSize(Depth, 0));
    for (int i = 0; i < 4; i++) open[i] = vec4(0.0);
    for (int i = 0; i < int(Flash.w); i++) {
        vec3 middle = Place[i].xyz + vec3(0.0, Air[i].z * Place[i].w, 0.0);
        vec4 at = View * vec4(middle, 1.0);
        float seen = 1.0;
        if (at.w > 0.1) {
            float wide = 2.0 * Place[i].w * Screen.y / at.w;
            seen = 0.0;
            for (int j = 0; j < POINTS; j++) {
                float turn = float(j) * 2.399963;
                vec2 spot = at.xy / at.w + wide * sqrt((float(j) + 0.5) / float(POINTS)) * vec2(cos(turn) * size.y / size.x, sin(turn));
                float depth = any(greaterThanEqual(abs(spot), vec2(1.0))) ? 0.0 : texelFetch(Depth, ivec2((spot * 0.5 + 0.5) * size), 0).r;
                if (depth <= 0.0 || length(place(spot, depth)) > length(middle) - 5.0 * Place[i].w) seen += 1.0 / float(POINTS);
            }
        }
        open[i / 4][i % 4] = seen;
    }
    corner = vec2((gl_VertexIndex << 1) & 2, gl_VertexIndex & 2) * 2.0 - 1.0;
    gl_Position = vec4(corner, 0.0, 1.0);
}
