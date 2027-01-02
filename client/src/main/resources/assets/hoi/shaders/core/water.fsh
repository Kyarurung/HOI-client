#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:fog.glsl>
#include <hoi:sky.glsl>
#include <hoi:noise.glsl>

uniform sampler2D Scene;
uniform sampler2D Depth;
uniform samplerCube Day;
uniform samplerCube Night;

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

const float SEA = 65.0 + 8.0 / 9.0;
const float TALLEST = 4.5;
const float REACH = 14.0;
const int STEPS = 16;
const mat2 TURN = mat2(0.8, 0.6, -0.6, 0.8);

vec3 place(vec2 at, float depth) {
#ifndef RENDERPEARL_DEPTH_IS_ZERO_TO_ONE
    depth = depth * 2.0 - 1.0;
#endif
    vec4 point = ModelViewMat * vec4(at, depth, 1.0);
    return point.xyz / point.w;
}

vec2 slope(vec2 at) {
    ivec2 cell = ivec2(floor(at));
    vec2 part = at - floor(at);
    vec2 blend = part * part * part * (part * (part * 6.0 - 15.0) + 10.0);
    vec2 change = 30.0 * part * part * (part * (part - 2.0) + 1.0);
    float a = random(cell), b = random(cell + ivec2(1, 0)), c = random(cell + ivec2(0, 1)), d = random(cell + ivec2(1, 1));
    return change * (vec2(b - a, c - a) + (a - b - c + d) * blend.yx);
}

vec2 ripples(vec2 at, float pixel) {
    vec2 total = vec2(0.0);
    vec2 drift = vec2(0.21, 0.13) * ColorModulator.x;
    float scale = 1.1;
    mat2 turn = mat2(1.0);
    for (int i = 0; i < 4; i++) {
        float kept = 1.0 - smoothstep(0.2, 0.7, pixel * scale);
        if (kept <= 0.0) break;
        total += slope(turn * at * scale + drift) * turn * kept;
        turn = TURN * turn;
        drift = vec2(-drift.y, drift.x) * 1.35;
        scale *= 1.9;
    }
    return total * 0.055;
}

vec3 probe(vec3 from, vec3 at, vec2 size) {
    vec4 clip = TextureMat * vec4(at, 1.0);
    if (clip.w <= 0.0) return vec3(2.0, 2.0, 0.0);
    vec2 screen = clip.xy / clip.w;
    if (any(greaterThan(abs(screen), vec2(1.0)))) return vec3(screen, 0.0);
    ivec2 cell = ivec2((screen * 0.5 + 0.5) * size);
    float depth = texelFetch(Depth, cell, 0).r;
    if (depth <= 0.0) return vec3(screen, 0.0);
    vec3 seen = place((vec2(cell) + 0.5) / size * 2.0 - 1.0, depth);
    return vec3(screen, seen.y > from.y + 0.02 ? length(at) - length(seen) : 0.0);
}

vec4 shore(vec3 from, vec3 ray) {
    float far = min(TALLEST / ray.y, REACH);
    vec2 size = vec2(textureSize(Depth, 0));
    float before = 0.0;
    bool hidden = false;
    for (int i = 1; i <= STEPS; i++) {
        float low = before, high = far * float(i * i) / float(STEPS * STEPS);
        before = high;
        vec3 found = probe(from, from + ray * high, size);
        if (any(greaterThan(abs(found.xy), vec2(1.0)))) return vec4(0.0);
        if (found.z <= 0.0 || hidden) {
            hidden = found.z > 0.0;
            continue;
        }
        for (int j = 0; j < 6; j++) {
            float middle = (low + high) * 0.5;
            vec3 next = probe(from, from + ray * middle, size);
            if (next.z > 0.0) {
                found = next;
                high = middle;
            } else {
                low = middle;
            }
        }
        if (found.z < 0.05 + (high - low) * 2.0 + length(from) * 0.002) {
            vec2 rim = smoothstep(vec2(0.0), vec2(0.12), 1.0 - abs(found.xy));
            return vec4(texelFetch(Scene, ivec2((found.xy * 0.5 + 0.5) * size), 0).rgb, rim.x * rim.y);
        }
        hidden = true;
    }
    return vec4(0.0);
}

void main() {
    ivec2 pixel = ivec2(gl_FragCoord.xy);
#ifdef RIVER
    if (abs(texelFetch(Scene, pixel, 0).a * 255.0 - 180.0) > 1.5) discard;
#endif
    float depth = texelFetch(Depth, pixel, 0).r;
    if (depth <= 0.0) discard;
    vec3 away = place(texCoord * 2.0 - 1.0, depth);
    float far = length(away);
    vec3 look = away / far;
    if (look.y >= 0.0) discard;
#ifndef RIVER
    if (abs(away.y + ColorModulator.z - SEA) > 0.004 + far * 0.00002) discard;
#endif
    float hazy = total_fog_value(fog_spherical_distance(away), fog_cylindrical_distance(away), FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd) * FogColor.a;
    if (hazy > 0.99) discard;

    vec2 tilt = ripples(away.xz + ModelOffset.xy, length(place(texCoord * 2.0 - 1.0 + vec2(0.0, 2.0 / float(textureSize(Depth, 0).y)), depth) - away) / max(-look.y, 0.08));
    vec3 up = normalize(vec3(-tilt.x, 1.0, -tilt.y));
    vec3 ray = reflect(look, up);
    ray.y = max(abs(ray.y), 0.01);
    ray = normalize(ray);
    float mirror = mix(0.05, 0.74, pow(1.0 - clamp(dot(-look, up), 0.0, 1.0), 3.0));

    vec3 sky = sky_color(Day, Night, ray, ColorModulator.y);
    float moon = ColorModulator.y * smoothstep(0.65, 0.95, min(sky.r, min(sky.g, sky.b)));
    float kept = smoothstep(0.08, 0.13, mirror);
    vec4 near = kept > 0.0 ? shore(away, normalize(reflect(look, normalize(vec3(-tilt.x, 3.0, -tilt.y))))) : vec4(0.0);
    near.a *= kept;
    float open = 1.0 - near.a;
    vec2 flat_sun = vec2(ColorModulator.w, ModelOffset.z);
    vec3 sun = vec3(flat_sun.x, sqrt(max(1.0 - dot(flat_sun, flat_sun), 0.0)), flat_sun.y);
    float toward = flat_sun.x > 1.0 ? 0.0 : max(dot(ray, sun), 0.0);
    float glint = (1.0 - ColorModulator.y) * (0.22 * pow(toward, 60.0) + 0.55 * pow(toward, 900.0));
    float light = open * max(glint, moon * 0.6);
    vec3 seen = mix(sky, near.rgb, near.a);
    fragColor = vec4(mix(seen * mirror, mix(sky, vec3(1.0, 0.975, 0.93), 1.0 - ColorModulator.y), light), mix(mirror, 1.0, light)) * (1.0 - hazy);
}
