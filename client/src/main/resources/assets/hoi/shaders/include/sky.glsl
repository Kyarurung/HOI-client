#ifndef HOI_SKY_GLSL
#define HOI_SKY_GLSL

const vec3 SUN_COLOR = vec3(0.965, 0.922, 0.863);

float sun_glow(float away) {
    return exp(-away * away / 108900.0) / (1.0 + pow(away / 80.0, 2.6));
}

vec3 sky_color(samplerCube day, samplerCube night, vec3 look, vec3 sun, float dark) {
    vec3 picture = vec3(look.x, -look.yz);
    vec3 light = texture(day, picture).rgb;
    float ahead = dot(look, sun);
    if (ahead > 0.0) light = mix(light, SUN_COLOR, sun_glow(978.0 * length(cross(look, sun)) / ahead));
    return mix(light, texture(night, picture).rgb, dark);
}

#endif
