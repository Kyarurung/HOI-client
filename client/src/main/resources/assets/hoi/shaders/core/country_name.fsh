#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;

layout(location = 2) in vec4 vertexColor;
layout(location = 3) in vec2 texCoord0;
layout(location = 4) in vec2 corner;

layout(location = 0) out vec4 fragColor;

float cover(vec2 center, vec2 across, vec2 down, vec2 low, vec2 high, int taps) {
    float alpha = 0.0;
    for (int row = 0; row < taps; row++) {
        for (int column = 0; column < taps; column++) {
            vec2 tap = (vec2(column, row) + 0.5) / float(taps) - 0.5;
            vec2 place = center + across * tap.x + down * tap.y;
            if (all(greaterThanEqual(place, low)) && all(lessThanEqual(place, high))) alpha += textureLod(Sampler0, place, 0.0).a;
        }
    }
    return alpha / float(taps * taps);
}

void main() {
    vec2 across = dFdx(texCoord0);
    vec2 down = dFdy(texCoord0);
    mat2 glyph = mat2(across, down) * inverse(mat2(dFdx(corner), dFdy(corner)));
    vec2 origin = texCoord0 - glyph * corner;
    vec2 page = vec2(textureSize(Sampler0, 0));
    vec2 room = (float(EDGE_ROOM) + 0.05) / page;
    vec2 low = origin + min(glyph[0], 0.0) + min(glyph[1], 0.0) + room;
    vec2 high = origin + max(glyph[0], 0.0) + max(glyph[1], 0.0) - room;
    int taps = clamp(int(ceil(max(length(across * page), length(down * page)))), 1, 16);
    float body = cover(texCoord0, across, down, low, high, taps);
    float edge = body;
    for (int y = -1; y <= 1; y++) for (int x = -1; x <= 1; x++)
        if (x != 0 || y != 0) edge = max(edge, cover(texCoord0 + across * float(x) + down * float(y), across, down, low, high, min(taps, 8)));
    edge = min(1.0, edge * 2.0 - body);
    if (edge == 0.0) discard;
    vec4 color = vertexColor * ColorModulator;
    fragColor = vec4(color.rgb * TextureMat[0][0] * (body / edge), color.a * edge);
}
