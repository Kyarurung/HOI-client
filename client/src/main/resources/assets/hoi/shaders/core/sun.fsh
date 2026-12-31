#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <hoi:sky.glsl>

uniform sampler2D Depth;

layout(location = 0) in vec2 place;
layout(location = 1) flat in float strength;

layout(location = 0) out vec4 fragColor;

const float PIXELS = 684.5;
const float SECTOR = 0.5235988;

float bell(float away, float width) {
    return exp(-0.5 * away * away / (width * width));
}

vec4 circle(float along, float radius, vec3 color, float opacity) {
    float away = length(place - ColorModulator.xy * along) * PIXELS / radius;
    float edge = 1.5 / radius;
    return vec4(color, 1.0) * opacity * (1.0 - smoothstep(1.0 - edge, 1.0 + edge, away)) * mix(0.8, 1.1, pow(min(away, 1.0), 6.0));
}

void main() {
    vec2 out_from = (place - ColorModulator.xy) * PIXELS;
    float away = length(out_from);
    float sector = (atan(out_from.y, out_from.x) + 0.2587 * (ColorModulator.x + ColorModulator.y)) / SECTOR;
    float near = round(sector);
    float side = away * sin((sector - near) * SECTOR);
    bool long_ray = mod(near, 2.0) < 0.5;
    float ray = (long_ray ? 0.48 * exp(-away / 250.0) : 0.21 * exp(-away / 125.0)) * bell(side, 2.0 + away * 0.003);

    vec4 light = vec4(SUN_COLOR, 1.0) * ray;
    light += circle(0.585, 27.0, vec3(0.98, 0.84, 0.78), 0.22);
    light += circle(0.30, 61.0, vec3(0.98, 0.83, 0.78), 0.08);
    light += circle(-0.265, 92.0, vec3(0.84, 1.0, 0.86), 0.045);
    light += circle(-0.455, 20.0, vec3(0.93, 0.85, 0.79), 0.30);
    light += circle(-1.10, 56.0, vec3(0.99, 0.80, 0.78), 0.13);
    light += circle(-1.46, 37.0, vec3(0.94, 0.91, 0.85), 0.06);
    light.rgb += vec3(0.042, 0.055, 0.032) * vec3(bell(away - 398.0, 12.0), bell(away - 413.0, 12.0), bell(away - 428.0, 12.0));
    if (texelFetch(Depth, ivec2(gl_FragCoord.xy), 0).r > 0.0) light += vec4(SUN_COLOR, 1.0) * 0.5 * sun_glow(away);
    fragColor = min(light, 1.0) * strength;
}
