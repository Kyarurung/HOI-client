#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:fog.glsl>

uniform sampler2D Scene;
uniform sampler2D Depth;
uniform sampler2D Sight;
uniform sampler2D Land;
uniform sampler2D Noise;

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

int relief(vec2 land) {
    return int(texelFetch(Sight, clamp(ivec2(floor(land)), ivec2(0), textureSize(Sight, 0) - 1), 0).g * 255.0 + 0.5);
}

vec2 cloud(vec2 source, vec2 dx, vec2 dy, float tile, vec2 drift) {
    return textureGrad(Noise, source * tile + drift * ColorModulator.x, dx * tile, dy * tile).rg;
}

vec3 night(vec3 color, float glow) {
    vec3 dark = 0.5 * mix(color, vec3(0.8, 0.925, 1.05) * dot(color, vec3(0.4, 0.3, 0.05)), 0.8 * glow * glow * glow);
    return mix(color, dark, 0.85 * ColorModulator.w);
}

void main() {
    ivec2 pixel = ivec2(gl_FragCoord.xy);
    float depth = max(texelFetch(Depth, pixel, 0).r, 1.0e-7);
#ifndef RENDERPEARL_DEPTH_IS_ZERO_TO_ONE
    depth = depth * 2.0 - 1.0;
#endif
    vec4 point = ModelViewMat * vec4(texCoord * 2.0 - 1.0, depth, 1.0);
    vec3 away = point.xyz / point.w;
    vec2 land = away.xz + ModelOffset.xz;
    vec2 source = vec2(3744.0, 1664.0) + land * vec2(4.0, -4.0);
    vec2 dx = dFdx(source);
    vec2 dy = dFdy(source);
    vec2 size = vec2(textureSize(Sight, 0));
    if (any(lessThan(land, vec2(0.0))) || any(greaterThanEqual(land, size))) discard;

    vec2 side = vec2(0.01, 0.0);
    int top = max(max(relief(land + side), relief(land - side)), max(relief(land + side.yx), relief(land - side.yx)));
    float height = away.y + ModelOffset.y - float(max(top - 1, 0));
    bool model = height > 0.12;
    if (height > 2.2 || height > 0.02 && !model) discard;

    vec3 sight = textureLod(Sight, land / size, 0.0).rgb;
    float cover = sight.b * ColorModulator.y;
    if (!model && top > 0) cover *= clamp((1.0 - min(sight.r / 0.973, 1.0)) * ColorModulator.z, 0.0, 1.0);
    float hazy = total_fog_value(fog_spherical_distance(away), fog_cylindrical_distance(away), FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd) * FogColor.a;
    if (cover <= 0.0 || hazy > 0.99) discard;

    float thick = cloud(source, dx, dy, 0.001, vec2(0.7, 0.7) * 0.0015).r * 2.0;
    thick *= cloud(source, dx, dy, 0.005, vec2(-0.8, -0.2) * 0.0075).r * 1.5;
    thick *= cloud(source, dx, dy, 0.01, vec2(-0.1, -0.9) * 0.012).r;
    thick = mix(0.3, 0.9, smoothstep(0.0, 1.6, thick));
    float tone = mix(0.2, 1.0, cloud(source, dx, dy, 0.005, vec2(0.6, -0.2) * 0.0075).g) * thick;
    vec2 shape = textureGrad(Land, land / size, dx / 4.0 / size, dy / 4.0 / size).rg;
    float opacity = clamp(pow(clamp(shape.r * thick, 0.0, 1.0), 0.45) + shape.g * 2.0 - 1.0, 0.0, 1.0) * cover;
    vec3 fog = night(mix(vec3(0.08, 0.08, 0.1), vec3(0.98, 0.93, 0.93), tone), model ? 1.0 : 0.2);

    vec4 scene = texelFetch(Scene, pixel, 0);
    vec3 lit = pow(clamp((scene.rgb - hazy * FogColor.rgb) / (1.0 - hazy), 0.0, 1.0), vec3(2.2));
    fragColor = vec4(mix(pow(mix(lit, fog, opacity), vec3(1.0 / 2.2)), FogColor.rgb, hazy), scene.a);
}
