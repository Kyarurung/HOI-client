#ifndef HOI_SKY_GLSL
#define HOI_SKY_GLSL

vec3 sky_color(samplerCube day, samplerCube night, vec3 look, float dark) {
    vec3 picture = vec3(look.x, -look.yz);
    if (dark <= 0.0) return texture(day, picture).rgb;
    if (dark >= 1.0) return texture(night, picture).rgb;
    return mix(texture(day, picture).rgb, texture(night, picture).rgb, dark);
}

#endif
