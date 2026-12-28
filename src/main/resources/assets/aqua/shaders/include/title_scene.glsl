// Aqua Client - light, sky and clouds of the title screen's block world. DynamicTransforms carries:
// ModelViewMat = world to clip, ColorModulator = (time, night, dusk, winter), ModelOffset = eye,
// TextureMat = (right, accent r) (up, accent g) (ahead, accent b) (towards the moon, how far it has risen).
layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
    mat4 TextureMat;
};

#define TIME ColorModulator.x
#define NIGHT ColorModulator.y
#define DUSK ColorModulator.z
#define WINTER ColorModulator.w
#define EYE ModelOffset
#define MOON TextureMat[3].xyz
// Where the light on the blocks comes from (TitleWorld.LIGHT).
#define LIGHT normalize(vec3(0.56, 0.70, 0.24))
#define RISEN TextureMat[3].w

vec3 accent() {
    return vec3(TextureMat[0].w, TextureMat[1].w, TextureMat[2].w);
}

float hash21(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float valueNoise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash21(i), hash21(i + vec2(1.0, 0.0)), f.x), mix(hash21(i + vec2(0.0, 1.0)), hash21(i + vec2(1.0, 1.0)), f.x), f.y);
}

// Mixes a colour for day, dusk and night.
vec3 byHour(vec3 day, vec3 dusk, vec3 night) {
    return day * (1.0 - NIGHT - DUSK) + dusk * DUSK + night * NIGHT;
}

vec3 horizon() {
    vec3 n = mix(vec3(0.070, 0.078, 0.190), accent() * 0.26, 0.22);
    return byHour(vec3(0.66, 0.81, 0.98), vec3(0.93, 0.52, 0.45), n);
}

vec3 skyGradient(vec3 d) {
    vec3 zenith = byHour(vec3(0.24, 0.50, 0.93), vec3(0.17, 0.13, 0.40), vec3(0.010, 0.011, 0.038));
    float h = clamp(d.y, 0.0, 1.0);
    vec3 c = mix(horizon(), zenith, pow(h, 0.52));
    // The west still glows at dusk.
    float west = max(dot(normalize(vec3(d.x, 0.0, d.z) + 1.0e-4), normalize(vec3(MOON.x, 0.0, MOON.z))), 0.0);
    c += DUSK * vec3(1.0, 0.45, 0.16) * 0.42 * pow(west, 3.0) * exp(-h * 5.0);
    return c;
}
