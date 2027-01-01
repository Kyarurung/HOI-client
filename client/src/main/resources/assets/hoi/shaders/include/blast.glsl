const int MOST = 16;

layout(std140) uniform Blasts {
    mat4 Back;
    mat4 View;
    vec4 Screen;
    vec4 Flash;
    vec4 Place[MOST];
    vec4 Light[MOST];
    vec4 Air[MOST];
};

vec3 place(vec2 at, float depth) {
#ifndef RENDERPEARL_DEPTH_IS_ZERO_TO_ONE
    depth = depth * 2.0 - 1.0;
#endif
    vec4 point = Back * vec4(at, depth, 1.0);
    return point.xyz / point.w;
}
