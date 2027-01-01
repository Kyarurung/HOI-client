float random(ivec2 cell) {
    uint seed = uint(cell.x) * 1597334677u ^ uint(cell.y) * 3812015801u;
    seed = (seed ^ (seed >> 15)) * 2246822519u;
    return float((seed ^ (seed >> 13)) & 0xffffu) / 65535.0;
}

float cloudy(vec2 at) {
    ivec2 cell = ivec2(floor(at));
    vec2 part = at - floor(at);
    part *= part * (3.0 - 2.0 * part);
    return mix(mix(random(cell), random(cell + ivec2(1, 0)), part.x), mix(random(cell + ivec2(0, 1)), random(cell + ivec2(1, 1)), part.x), part.y);
}
