#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;

layout(location = 2) in vec4 vertexColor;
layout(location = 3) in vec2 texCoord0;
layout(location = 4) in vec2 corner;

layout(location = 0) out vec4 fragColor;

void main() {
    vec2 across = dFdx(texCoord0);
    vec2 down = dFdy(texCoord0);
    mat2 glyph = mat2(across, down) * inverse(mat2(dFdx(corner), dFdy(corner)));
    vec2 origin = texCoord0 - glyph * corner;
    vec2 low = origin + min(glyph[0], 0.0) + min(glyph[1], 0.0);
    vec2 high = origin + max(glyph[0], 0.0) + max(glyph[1], 0.0);
    vec2 page = vec2(textureSize(Sampler0, 0));
    int taps = clamp(int(ceil(max(length(across * page), length(down * page)))), 1, 16);
    float alpha = 0.0;
    for (int row = 0; row < taps; row++) {
        for (int column = 0; column < taps; column++) {
            vec2 tap = (vec2(column, row) + 0.5) / float(taps) - 0.5;
            vec2 place = texCoord0 + across * tap.x + down * tap.y;
            if (taps == 1 || all(greaterThanEqual(place, low)) && all(lessThanEqual(place, high))) alpha += textureLod(Sampler0, place, 0.0).a;
        }
    }
    fragColor = vertexColor * ColorModulator;
    fragColor *= vec4(vec3(TextureMat[0][0]), alpha / float(taps * taps));
}
