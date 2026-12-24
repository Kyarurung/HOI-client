#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>

uniform samplerCube Sampler0;
uniform samplerCube Sampler1;

layout(location = 0) in vec3 direction;

layout(location = 0) out vec4 fragColor;

void main() {
    fragColor = vec4(mix(texture(Sampler0, direction).rgb, texture(Sampler1, direction).rgb, ColorModulator.a), 1.0);
}
