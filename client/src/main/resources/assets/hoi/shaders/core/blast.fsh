#version 330
#extension GL_ARB_separate_shader_objects : require

#include <hoi:blast.glsl>
#include <hoi:noise.glsl>

uniform sampler2D Scene;
uniform sampler2D Depth;

layout(location = 0) in vec2 corner;
layout(location = 1) flat in vec4 open[4];

layout(location = 0) out vec4 fragColor;

const vec3 WHITE = vec3(1.0, 0.98, 0.94);
const vec3 HOT = vec3(1.0, 0.62, 0.26);
const vec3 DUST = vec3(0.74, 0.60, 0.36);

float bump(float value) { return exp(-value * value); }

vec3 hot(float light) { return mix(HOT, WHITE, smoothstep(0.05, 0.7, light)); }

vec2 cut(vec3 from, vec3 ray, vec3 size) {
    vec3 a = ray / size, b = from / size;
    float aa = dot(a, a), ab = dot(a, b), inside = ab * ab - aa * (dot(b, b) - 1.0);
    return inside <= 0.0 ? vec2(0.0) : max((-ab + vec2(-1.0, 1.0) * sqrt(inside)) / aa, 0.0);
}

float through(vec2 part, float far) { return max(min(part.y, far) - part.x, 0.0); }

float wisps(vec3 at, float wave) {
    vec2 flow = at.xz + at.y * vec2(0.6, -0.45);
    float torn = 0.55 * cloudy(flow * 0.55) + 0.3 * cloudy(flow * 1.7 + 11.0) + 0.15 * cloudy(flow * 4.3 + 29.0);
    return smoothstep(0.22, 0.72, torn) * (1.0 - smoothstep(9.0, 15.0, wave) * smoothstep(0.25, 0.8, at.y / wave));
}

vec2 onto(vec3 at) {
    vec4 point = View * vec4(at, 1.0);
    return point.xy / max(point.w, 0.001);
}

void main() {
    float depth = texelFetch(Depth, ivec2(gl_FragCoord.xy), 0).r;
    vec3 seen = place(corner, max(depth, 1.0e-6));
    float far = length(seen);
    vec3 look = seen / far;
    if (depth <= 0.0) far = 4000.0;
    int count = int(Flash.w);
    vec2 shift = vec2(0.0);
    for (int i = 0; i < count; i++) {
        float unit = Place[i].w, wave = Light[i].y * unit, ring = Light[i].z;
        vec3 middle = Place[i].xyz;
        float along = dot(middle, look);
        if (ring > 0.0) {
            vec3 beside = look * along - middle;
            float away = length(beside), wide = (0.35 + wave * 0.05);
            if (along > 0.0 && beside.y > -0.2 && along - sqrt(max(wave * wave - away * away, 0.0)) < far && abs(away - wave) < wide * 3.0)
                shift += (onto(middle + beside * 1.02) - corner) * bump((away - wave) / wide) * ring * 0.9;
            vec2 ground = seen.xz - middle.xz;
            float out_to = length(ground);
            if (depth > 0.0 && abs(seen.y - middle.y) < 3.0 && abs(out_to - wave) < wide * 3.0)
                shift += (onto(seen + vec3(ground.x, 0.0, ground.y) / max(out_to, 0.01) * 0.6) - corner) * bump((out_to - wave) / wide) * ring;
        }
        if (Air[i].x > 0.0 && along > 0.0) {
            vec3 heated = look * along - middle;
            float amount = Air[i].x * bump(length(heated.xz) / (4.5 * unit)) * smoothstep(-1.0, 1.0, heated.y) * (1.0 - smoothstep(6.0, 12.0, heated.y / unit)) * step(along - 5.0 * unit, far);
            if (amount > 0.01) {
                vec2 wobble = corner * vec2(Screen.y) * along / unit;
                float rise = Screen.x * 2.2;
                shift += amount * 0.10 * unit * Screen.y / along * (vec2(cloudy(wobble * 1.7 - vec2(0.0, rise)), cloudy(wobble * 1.7 + vec2(37.0, -rise))) - 0.5);
            }
        }
    }
    vec3 color = texture(Scene, clamp((corner + shift * Screen.z) * 0.5 + 0.5, 0.0, 1.0)).rgb;
    vec3 glow = vec3(0.0), lit = vec3(0.0);
    for (int i = 0; i < count && depth > 0.0; i++) {
        float light = Light[i].x, away = length(seen - Place[i].xyz - vec3(0.0, Air[i].z * Place[i].w, 0.0)) / Place[i].w;
        lit = max(lit, hot(light) * light * 2.4 / (1.0 + away * away / 30.0));
    }
    lit *= 1.0 - smoothstep(60.0, 80.0, length(seen.xz));
    color *= (1.0 + lit) / (1.0 + lit * max(color.r, max(color.g, color.b)));
    float near = 1.0e6;
    for (int i = 0; i < count; i++) {
        float unit = Place[i].w, light = Light[i].x, wave = Light[i].y * unit, shown = open[i / 4][i % 4];
        vec3 ground = Place[i].xyz, middle = ground + vec3(0.0, Air[i].z * unit, 0.0);
        vec3 heat = hot(light);
        float along = dot(middle, look), aside = length(look * max(along, 0.0) - middle) / unit;
        glow = max(glow, heat * light * shown * (bump(aside / 2.6) * 0.9 + 0.5 / (1.0 + aside * aside / 14.0)));
        if (i == 0) near = aside / min(7.0, 0.25 * length(middle) / unit);
        if (Light[i].w > 0.0) {
            vec2 outer = cut(-ground, look, vec3(wave * 0.97)), inner = cut(-ground, look, vec3(wave * 0.84));
            float front = through(vec2(outer.x, inner.y > 0.0 ? inner.x : outer.y), far) * wisps((look * outer.x - ground) / unit, wave / unit);
            float back = inner.y > 0.0 ? through(vec2(inner.y, outer.y), far) * wisps((look * outer.y - ground) / unit, wave / unit) : 0.0;
            float white = Light[i].w * (1.0 - exp(-(front + back) / unit * 0.75)) * 0.92;
            color = mix(color, mix(vec3(0.95, 0.96, 0.98), vec3(0.42, 0.46, 0.56), Screen.w * 0.8) + heat * light * 0.3, white);
        }
        if (Air[i].y > 0.0) {
            vec3 size = vec3(15.0, 4.2, 15.0) * unit * (0.55 + 0.45 * Air[i].y);
            vec2 part = cut(-ground, look, size);
            float deep = through(part, far) / unit;
            if (deep > 0.0) {
                vec3 at = look * min(part.y, far) - ground;
                float thick = 0.6 + 0.8 * cloudy(at.xz / unit * 0.45 + Screen.x * 0.12) * (0.6 + 0.8 * cloudy(at.xz / unit * 1.6 - Screen.x * 0.2));
                color = mix(color, DUST * mix(1.0, 0.34, Screen.w) + heat * light * 0.4, 0.86 * Air[i].y * (1.0 - exp(-deep * 0.26 * thick * smoothstep(0.0, 1.0, deep * unit / (size.y * 2.2)))));
            }
        }
    }
    color = 1.0 - (1.0 - min(color, 1.0)) * exp(-glow);
    float reach = 0.35 + 0.65 * open[0][0];
    color *= 1.0 - 0.22 * Flash.y * reach;
    fragColor = vec4(mix(color, WHITE, (0.14 + 0.8 * bump(near)) * Flash.x * reach), 1.0);
}
