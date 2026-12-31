#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;

layout(location = 2) in vec4 vertexColor;
layout(location = 3) in vec2 texCoord0;
layout(location = 4) in vec2 corner;
layout(location = 5) flat in float bold;
layout(location = 6) flat in vec3 dark;

layout(location = 0) out vec4 fragColor;

const float ROOM = 2.0;
const float NARROW = 0.35;
const float NUDGE = 0.02;

vec2 across, down, cornerAcross, cornerDown, low, high, boldCorner, boldPlace, nudge, texels, corners;

vec2 inside(vec2 before, vec2 after) {
    return nudge * vec2(greaterThan(mix(before, after, step(0.0, nudge)) * texels, NUDGE * corners));
}

float glyph(vec2 place, vec2 at) {
    if (any(lessThan(at, low)) || any(greaterThanEqual(at, high))) return 0.0;
#ifdef IS_GRAYSCALE
    return textureLod(Sampler0, place + inside(at - low, high - at), 0.0).r;
#else
    return textureLod(Sampler0, place + inside(at - low, high - at), 0.0).a;
#endif
}

float ink(vec2 pixel) {
    vec2 place = texCoord0 + across * pixel.x + down * pixel.y;
    vec2 at = corner + cornerAcross * pixel.x + cornerDown * pixel.y;
    float alpha = glyph(place, at);
    return bold > 0.0 ? max(alpha, glyph(place - boldPlace, at - boldCorner)) : alpha;
}

void main() {
    across = dFdx(texCoord0);
    down = dFdy(texCoord0);
    cornerAcross = dFdx(corner);
    cornerDown = dFdy(corner);
    vec2 page = vec2(textureSize(Sampler0, 0));
    vec2 toward = sign(cornerAcross + cornerDown);
    nudge = NUDGE / page * toward;
    texels = fwidth(texCoord0) * page;
    corners = fwidth(corner);
    if (bold < 0.0) {
#ifdef IS_GRAYSCALE
        vec4 texel = texture(Sampler0, texCoord0 + inside(corner, 1.0 - corner)).rrrr;
#else
        vec4 texel = texture(Sampler0, texCoord0 + inside(corner, 1.0 - corner));
#endif
        vec4 color = texel * vertexColor * ColorModulator;
        if (color.a < 0.1) discard;
        fragColor = color;
        return;
    }
    mat2 side = inverse(mat2(cornerAcross, cornerDown));
    vec2 size = vec2(length(side[0]), length(side[1]));
    boldCorner = vec2(bold / size.x, 0.0);
    boldPlace = mat2(across, down) * side * boldCorner;
    vec2 tie = 0.00001 * toward;
    low = ROOM / size - tie;
    high = 1.0 - ROOM / size - boldCorner - tie;
    if (dark.y > 0.5 && corner.x < low.x || dark.z > 0.5 && corner.x >= high.x + boldCorner.x) discard;
    if (ink(vec2(0.0)) > 0.99) discard;
    vec2 axes[4] = vec2[](vec2(1.0, 0.0), vec2(0.0, 1.0), vec2(1.0, 1.0), vec2(1.0, -1.0));
    vec4 ahead = vec4(ink(axes[0]), ink(axes[1]), ink(axes[2]), ink(axes[3]));
    vec4 behind = vec4(ink(-axes[0]), ink(-axes[1]), ink(-axes[2]), ink(-axes[3]));
    vec4 open = (1.0 - ahead) * (1.0 - behind);
    float straight = 1.0 - open.x * open.y;
    float diagonal = 1.0 - open.z * open.w;
    if (straight + diagonal == 0.0) discard;
    float narrow = 0.0;
    float wide = 0.0;
    for (int i = 0; i < 4; i++) {
        vec4 front = vec4(ahead[i], ink(axes[i] * 2.0), ink(axes[i] * 3.0), ink(axes[i] * 4.0));
        vec4 back = vec4(behind[i], ink(-axes[i] * 2.0), ink(-axes[i] * 3.0), ink(-axes[i] * 4.0));
        front.y = max(front.x, front.y);
        back.y = max(back.x, back.y);
        if (i < 2) narrow = max(narrow, max(min(front.x, back.y), min(front.y, back.x)));
        front.z = max(front.y, front.z);
        back.z = max(back.y, back.z);
        wide = max(wide, max(max(min(front.x, max(back.z, back.w)), min(max(front.z, front.w), back.x)), max(min(front.y, back.z), min(front.z, back.y))));
    }
    float edge = 1.0 - (1.0 - straight * mix(1.0, NARROW * (1.0 - dark.x), narrow)) * (1.0 - diagonal * (1.0 - wide));
    vec4 color = vec4(vertexColor.rgb, vertexColor.a * edge) * ColorModulator;
    if (color.a < 0.02) discard;
    fragColor = color;
}
