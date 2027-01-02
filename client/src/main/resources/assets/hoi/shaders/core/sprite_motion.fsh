#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

layout(location = 2) flat in vec4 mode;
layout(location = 3) in vec2 maskPlace;
layout(location = 4) in vec2 texturePlace;

layout(location = 0) out vec4 fragColor;

void main() {
    bool pulse = mode.r > 0.25 && mode.r < 0.75;
    if (mode.r > 0.75 && (texturePlace.y < 0.0 || texturePlace.y > 1.0)) discard;
    vec4 mask = texture(Sampler0, maskPlace);
    vec4 color = mask * (pulse ? vec4(mode.g) : texture(Sampler1, texturePlace));
    fragColor = vec4(color.rgb * color.a * mode.a * mix(1.0, mask.a, mode.b), 0.0) * ColorModulator;
}
