#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <hoi:sky.glsl>

uniform sampler2D Depth;
uniform samplerCube Day;
uniform samplerCube Night;

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

bool sent(vec2 chunk) {
    vec2 beyond = max(chunk - 1.0, 0.0);
    return dot(beyond, beyond) < ColorModulator.x * ColorModulator.x;
}

float to_end(vec2 place) {
    vec2 chunk = floor((place + 8.0) / 16.0);
    if (!sent(chunk)) return 0.0;
    vec2 next = chunk * 16.0 + 8.0 - place;
    float end = sent(chunk + 1.0) ? ColorModulator.y : length(next);
    if (!sent(chunk + vec2(1.0, 0.0))) end = min(end, next.x);
    if (!sent(chunk + vec2(0.0, 1.0))) end = min(end, next.y);
    return end;
}

void main() {
    float depth = texelFetch(Depth, ivec2(gl_FragCoord.xy), 0).r;
    if (depth <= 0.0) discard;
#ifndef RENDERPEARL_DEPTH_IS_ZERO_TO_ONE
    depth = depth * 2.0 - 1.0;
#endif
    vec4 point = ModelViewMat * vec4(texCoord * 2.0 - 1.0, depth, 1.0);
    vec3 away = point.xyz / point.w;
    float gone = 1.0 - smoothstep(0.0, ColorModulator.y, to_end(abs(away.xz + ModelOffset.xz)));
    if (gone <= 0.0 || away.y > ColorModulator.z) discard;
    fragColor = vec4(sky_color(Day, Night, normalize(away), ColorModulator.w) * gone, gone);
}
