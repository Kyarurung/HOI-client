#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>

layout(location = 0) in vec2 place;
layout(location = 1) flat in float strength;

layout(location = 0) out vec4 fragColor;

const vec3 SUN_COLOR = vec3(1.0, 0.975, 0.93);
const float PIXELS = 684.5;
const float SECTOR = 0.5235988;

float bell(float away, float width) {
    return exp(-0.5 * away * away / (width * width));
}

vec4 circle(float along, float radius, vec3 color, float opacity) {
    float away = length(place - ColorModulator.xy * along) * PIXELS / radius;
    float edge = 1.5 / radius;
    return vec4(color, 1.0) * opacity * (1.0 - smoothstep(1.0 - edge, 1.0 + edge, away)) * mix(0.7, 1.15, pow(min(away, 1.0), 6.0));
}

void main() {
    vec2 out_from = (place - ColorModulator.xy) * PIXELS;
    float away = length(out_from);
    float sector = (atan(out_from.y, out_from.x) + 0.2587 * (ColorModulator.x + ColorModulator.y)) / SECTOR;
    float near = round(sector);
    float side = away * sin((sector - near) * SECTOR);
    bool long_ray = mod(near, 2.0) < 0.5;
    float ray = (long_ray ? exp(-away / 340.0) : 0.55 * exp(-away / 190.0)) * bell(side, 2.4 + away * 0.0035) * smoothstep(20.0, 70.0, away);

    vec4 light = circle(0.585, 27.0, vec3(1.0, 0.94, 0.90), 0.62);
    light += circle(0.30, 61.0, vec3(1.0, 0.95, 0.91), 0.34);
    light += circle(-0.265, 92.0, vec3(0.93, 1.0, 0.95), 0.24);
    light += circle(-0.455, 20.0, vec3(1.0, 0.96, 0.92), 0.72);
    light += circle(-1.10, 56.0, vec3(1.0, 0.92, 0.90), 0.46);
    light += circle(-1.46, 37.0, vec3(1.0, 0.97, 0.94), 0.34);
    light = light * smoothstep(40.0, 130.0, away) + vec4(SUN_COLOR, 1.0) * ray;
    light.rgb += vec3(0.058, 0.076, 0.044) * vec3(bell(away - 398.0, 12.0), bell(away - 413.0, 12.0), bell(away - 428.0, 12.0));
    fragColor = min(light, 1.0) * strength;
}
