// Aqua Client - the eight living skies, worked out for every pixel from the direction you look in.
// d: direction (y is up), t: seconds. 0 galaxy, 1 aether, 2 nocturne, 3 amethyst, 4 opaline, 5 rain, 6 snow, 7 fire.

float skyHash(vec3 p) {
    p = fract(p * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yxz + 33.33);
    return fract((p.x + p.y) * p.z);
}

float skyNoise(vec3 p) {
    vec3 i = floor(p), f = fract(p);
    f = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);
    vec2 e = vec2(0.0, 1.0);
    return mix(mix(mix(skyHash(i), skyHash(i + e.yxx), f.x), mix(skyHash(i + e.xyx), skyHash(i + e.yyx), f.x), f.y),
               mix(mix(skyHash(i + e.xxy), skyHash(i + e.yxy), f.x), mix(skyHash(i + e.xyy), skyHash(i + e.yyy), f.x), f.y), f.z);
}

float skyFbm(vec3 p, int octaves) {
    float v = 0.0, a = 0.5;
    for (int i = 0; i < octaves; i++) {
        v += a * skyNoise(p);
        p = p.zxy * 2.03 + 11.7;
        a *= 0.5;
    }
    return v / (1.0 - a * 2.0);
}

vec3 skyWarp(vec3 p, float t) {
    return vec3(skyFbm(p + vec3(0.0, t, 3.1), 2), skyFbm(p + vec3(7.3, -t, 1.7), 2), skyFbm(p + vec3(2.9, 5.1, t), 2)) - 0.5;
}

// Round stars of different sizes that twinkle slowly.
float skyStars(vec3 d, float t, float scale, float share) {
    vec3 p = d * scale, i = floor(p);
    float h = skyHash(i + 5.0);
    if (h > share) {
        return 0.0;
    }
    vec3 at = vec3(skyHash(i + 1.3), skyHash(i + 2.7), skyHash(i + 4.1)) * 0.6 + 0.2;
    float size = 0.055 + 0.10 * skyHash(i + 9.0) * skyHash(i + 6.0);
    float s = 1.0 - smoothstep(size * 0.25, size, length(fract(p) - at));
    return s * (0.55 + 0.45 * sin(t * (0.6 + 2.0 * h / share) + h * 900.0));
}

// Hanging curtains of light: x is how bright, y how high above the hem.
vec2 skyCurtain(vec3 d, float t, float hem, float swing, float height) {
    vec2 c = normalize(d.xz + 1.0e-5);
    float fold = skyFbm(vec3(c * 1.7, t * 0.03), 3) - 0.5;
    float edge = hem + swing * fold + 0.018 * (skyNoise(vec3(c * 22.0, t * 0.10)) - 0.5);
    float up = d.y - edge;
    // Rays: many thin ones inside a few wide ones.
    float wide = skyNoise(vec3(c * 7.0 + fold * 2.0, t * 0.07));
    float thin = skyNoise(vec3(c * 34.0 + fold * 6.0, t * 0.16));
    float rays = 0.22 + 1.25 * wide * wide + 0.55 * thin * wide;
    float body = smoothstep(-0.012, 0.028, up) * exp(-max(up, 0.0) / height);
    return vec2(body * rays, clamp(up / height, 0.0, 3.0));
}

// A banded planet with rings, far away. rgb, and how much it covers.
vec4 skyPlanet(vec3 d, vec3 at, float size, float t) {
    vec3 n = normalize(vec3(0.115, 0.897, 0.417)), sun = normalize(vec3(-1.16, 0.22, 0.30));
    vec3 c = at / size;
    float b = dot(d, c), h = b * b - dot(c, c) + 1.0;
    float px = 1.4 * fwidth(b) + 0.004;
    vec4 o = vec4(0.0);
    float ball = b > 0.0 ? smoothstep(-px * 2.0, px * 2.0, h) : 0.0;
    float hit = b - sqrt(max(h, 0.0));
    if (ball > 0.0) {
        vec3 s = normalize(d * hit - c);
        float lat = dot(s, n);
        float bands = skyNoise(vec3(lat * 9.0, 1.0, 4.0)) * 0.6 + skyNoise(vec3(lat * 26.0 + skyNoise(s * 4.0 + t * 0.01) * 0.8, 3.0, 2.0)) * 0.4;
        vec3 skin = mix(vec3(0.36, 0.16, 0.66), vec3(0.98, 0.66, 0.92), bands);
        float day = smoothstep(-0.25, 0.9, dot(s, sun));
        float rim = pow(1.0 - max(dot(s, -d), 0.0), 3.0);
        o = vec4(skin * (0.10 + 1.0 * day) + vec3(0.75, 0.35, 1.0) * rim * (0.25 + 0.6 * day), ball);
    }
    float k = dot(c, n) / dot(d, n);
    if (k > 0.0) {
        vec3 q = d * k - c;
        float r = length(q);
        float band = smoothstep(1.32, 1.36, r) * (1.0 - smoothstep(2.34, 2.40, r));
        if (band > 0.0) {
            float lines = 0.35 + 0.65 * skyNoise(vec3(r * 15.0, 2.0, 8.0)) * (0.7 + 0.5 * skyNoise(vec3(r * 44.0, 5.0, 1.0)));
            lines *= 1.0 - 0.85 * smoothstep(1.93, 1.95, r) * (1.0 - smoothstep(2.02, 2.04, r));
            // The planet's own shadow falls across its rings.
            float along = dot(q, sun);
            float shade = along < 0.0 ? smoothstep(0.90, 1.06, length(q - sun * along)) : 1.0;
            float a = band * lines * 0.92;
            vec3 ring = mix(vec3(0.70, 0.40, 0.95), vec3(1.0, 0.80, 0.94), lines) * (0.16 + 0.92 * shade);
            bool front = k < hit || ball <= 0.0;
            o = front ? vec4(mix(o.rgb, ring, a), max(o.a, a)) : vec4(mix(ring, o.rgb, o.a), max(o.a, a));
        }
    }
    return o;
}

vec3 skyGalaxy(vec3 d, float t) {
    float y = d.y;
    vec3 c = mix(vec3(0.36, 0.09, 0.64), vec3(0.115, 0.030, 0.33), smoothstep(0.0, 0.36, y));
    c = mix(c, vec3(0.045, 0.015, 0.16), smoothstep(0.35, 1.0, y));
    vec3 w = skyWarp(d * 1.6, t * 0.012);
    float cloud = skyFbm(d * 2.4 + w * 2.2, 4), dust = skyFbm(d * 4.6 - w * 2.0 + 9.0, 3);
    float arm = exp(-pow(dot(d, normalize(vec3(0.35, 0.42, 0.84))) * 2.3 + w.x, 2.0));
    float neb = smoothstep(0.42, 0.80, cloud) * (0.35 + arm) * smoothstep(0.02, 0.30, y);
    c += neb * mix(vec3(0.16, 0.10, 0.62), vec3(0.72, 0.16, 0.74), smoothstep(0.40, 0.66, dust)) * 0.80;
    c *= 1.0 - 0.45 * arm * smoothstep(0.52, 0.70, dust) * smoothstep(0.05, 0.3, y);
    float up = smoothstep(0.02, 0.22, y);
    c += up * (vec3(0.95, 0.90, 1.0) * skyStars(d, t, 48.0, 0.10) + vec3(0.80, 0.78, 1.0) * skyStars(d.zxy, t, 118.0, 0.09 + 0.10 * arm) * 0.8);
    vec2 a = skyCurtain(d, t, 0.155, 0.13, 0.26);
    c += a.x * mix(mix(vec3(1.05, 0.30, 0.86), vec3(0.62, 0.22, 1.0), smoothstep(0.0, 0.30, a.y)), vec3(0.22, 0.16, 0.95), smoothstep(0.25, 1.1, a.y)) * 1.05;
    vec4 p = skyPlanet(d, normalize(vec3(0.62, 0.50, -0.60)), 0.215, t);
    c = mix(c, p.rgb + a.x * 0.10, p.a);
    // The last light: a thin line exactly on the horizon.
    c += vec3(0.95, 0.30, 0.90) * (0.55 * exp(-abs(y) * 330.0) + 0.24 * exp(-abs(y) * 24.0));
    return mix(c, vec3(0.40, 0.10, 0.68), smoothstep(0.0, -0.05, y));
}

float skyVein(vec3 p, float width) {
    return abs(skyFbm(p, 2) - 0.5) / width;
}

vec3 skyAether(vec3 d, float t) {
    vec3 w = skyWarp(d * 1.5, t * 0.035);
    float smoke = skyFbm(d * 2.2 + w * 1.6 + vec3(0.0, t * 0.01, 0.0), 4);
    vec3 c = mix(vec3(0.060, 0.052, 0.082), vec3(0.185, 0.160, 0.230), smoothstep(0.25, 0.80, smoke));
    vec3 light = vec3(0.56, 0.26, 1.0);
    vec3 p = d * 1.35 + w * 1.9;
    float power = skyNoise(d * 2.3 + vec3(t * 0.05, 4.0, -t * 0.03));
    float v = skyVein(p + vec3(0.0, t * 0.012, 0.0), 0.006 + 0.020 * power * power);
    float on = smoothstep(0.22, 0.74, power);
    c += light * (on * (1.30 / (1.0 + v * v * 1.6) + 0.20 / (1.0 + v * 0.55)) + 0.10 / (1.0 + v * v));
    c += vec3(0.75, 0.66, 1.0) * on * on * 1.05 / (1.0 + v * v * 9.0);
    float v2 = skyVein(d * 2.6 - w * 1.5 + 17.0, 0.0065);
    c += light * 0.30 / (1.0 + v2 * v2) * smoothstep(0.40, 0.75, skyNoise(d * 2.0 - t * 0.04 + 8.0));
    float low = exp(-max(d.y, 0.0) * 7.0);
    c = mix(c, vec3(0.250, 0.180, 0.370), low * 0.75);
    return mix(c, vec3(0.200, 0.145, 0.300), smoothstep(0.02, -0.06, d.y));
}

vec3 skyNocturne(vec3 d, float t) {
    vec3 q = d * vec3(1.5, 2.3, 1.5);
    vec3 w = skyWarp(q * 0.8, t * 0.014);
    vec3 p = q + w * 2.3 + vec3(t * 0.008, 0.0, 0.0);
    float a = skyFbm(p, 4), b = skyFbm(p * 1.9 + 6.0, 3);
    float body = smoothstep(0.36, 0.72, a);
    float lit = smoothstep(0.0, 0.16, a - skyFbm(p + vec3(0.10, 0.24, 0.05), 4) + 0.03);
    vec3 c = vec3(0.034, 0.022, 0.070);
    c += vec3(0.80, 0.82, 1.0) * skyStars(d, t, 90.0, 0.05) * 0.55 * (1.0 - body) * smoothstep(0.05, 0.3, d.y);
    c = mix(c, vec3(0.205, 0.100, 0.370), body * 0.85);
    c += vec3(0.400, 0.260, 0.660) * body * lit * (0.40 + 0.6 * b) * 0.85;
    float low = exp(-max(d.y, 0.0) * 8.5);
    c = mix(c, vec3(0.235, 0.100, 0.470), low * 0.90);
    return mix(c, vec3(0.200, 0.080, 0.420), smoothstep(0.02, -0.06, d.y));
}

vec3 skyAmethyst(vec3 d, float t) {
    float y = d.y;
    vec3 w = skyWarp(d * 1.3, t * 0.016);
    vec3 c = mix(vec3(0.060, 0.015, 0.145), vec3(0.205, 0.045, 0.420), smoothstep(0.30, 0.85, y));
    // Stone: slow marble with bright seams.
    vec3 p = d * 2.1 + w * 3.0;
    float stone = skyFbm(p, 4);
    c = mix(c, vec3(0.330, 0.075, 0.620), smoothstep(0.42, 0.78, stone) * smoothstep(0.08, 0.45, y) * 0.75);
    float seam = skyVein(p * 0.9 + 4.0, 0.020);
    c += vec3(0.62, 0.22, 1.0) * 0.26 / (1.0 + seam * seam) * smoothstep(0.12, 0.42, y);
    vec2 a = skyCurtain(d.zyx, t * 1.2, 0.42, 0.42, 0.20);
    float shine = skyFbm(vec3(d.xz * 7.0, d.y * 2.0) + w * 3.0, 3);
    c += a.x * mix(vec3(0.95, 0.42, 1.0), vec3(0.42, 0.14, 0.95), smoothstep(0.0, 0.9, a.y)) * (0.55 + 1.2 * shine);
    c += vec3(0.9, 0.86, 1.0) * skyStars(d, t, 84.0, 0.05) * smoothstep(0.08, 0.3, y) * 0.8;
    c += vec3(0.300, 0.075, 0.610) * exp(-pow((y - 0.115) * 11.0, 2.0)) * 0.95;
    c = mix(c, vec3(0.095, 0.020, 0.215), 0.8 * exp(-pow((y + 0.005) * 22.0, 2.0)));
    return mix(c, vec3(0.110, 0.025, 0.250), smoothstep(0.0, -0.06, y));
}

vec3 skyOpaline(vec3 d, float t) {
    vec3 w = skyWarp(d * 1.1, t * 0.016);
    float mist = skyFbm(d * 2.0 + w * 1.4, 4);
    vec3 c = mix(vec3(0.022, 0.060, 0.090), vec3(0.055, 0.170, 0.205), smoothstep(0.30, 0.75, mist));
    float veil = skyVein(d * vec3(1.05, 0.62, 1.05) + w * 1.25 + vec3(t * 0.006, 0.0, 0.0), 0.030);
    float hue = skyNoise(d * 1.7 + vec3(3.0, t * 0.02, 0.0));
    float along = 0.35 + 0.95 * skyNoise(d * 2.4 + vec3(t * 0.04, 1.0, 6.0));
    vec3 tint = mix(vec3(0.26, 0.82, 0.86), vec3(0.62, 0.56, 1.0), smoothstep(0.32, 0.66, hue));
    c += tint * along * (0.56 / (1.0 + veil * veil * 0.55) + 0.20 / (1.0 + veil * 0.8));
    c += vec3(0.90, 0.92, 1.0) * along * along * 0.15 / (1.0 + veil * veil * 5.0);
    c += vec3(0.40, 0.36, 0.86) * exp(-max(d.y, 0.0) * 8.0) * 0.38 * (0.4 + mist);
    return mix(c, vec3(0.120, 0.180, 0.300), smoothstep(0.02, -0.06, d.y));
}

vec3 skyRain(vec3 d, float t) {
    vec3 q = d * vec3(1.7, 3.1, 1.7);
    vec3 w = skyWarp(q * 0.7, t * 0.022);
    vec3 p = q + w * 3.0 + vec3(t * 0.018, 0.0, t * 0.010);
    float a = skyFbm(p, 5), under = skyFbm(p * 0.6 + 8.0, 3);
    vec3 c = mix(vec3(0.050, 0.062, 0.076), vec3(0.245, 0.285, 0.320), smoothstep(0.24, 0.72, a));
    c *= 0.72 + 0.75 * under;
    float y = max(d.y, 0.0);
    // Rain hanging under the clouds, far off.
    vec2 r = normalize(d.xz + 1.0e-5);
    float veil = skyNoise(vec3(r * 9.0 + vec2(d.y * 1.4), t * 0.05)) * (0.6 + 0.4 * skyNoise(vec3(r * 60.0 + d.y * 3.0, d.y * 5.0 + t * 0.9)));
    c = mix(c, vec3(0.300, 0.360, 0.400), smoothstep(0.30, 0.02, y) * veil * 0.75);
    c = mix(c, vec3(0.470, 0.560, 0.615), exp(-y * 11.0) * 0.92);
    return mix(c, vec3(0.450, 0.540, 0.595), smoothstep(0.01, -0.05, d.y));
}

vec3 skySnow(vec3 d, float t) {
    vec3 q = d * vec3(1.4, 2.8, 1.4);
    vec3 w = skyWarp(q * 0.7, t * 0.012);
    float a = skyFbm(q + w * 2.2 + vec3(t * 0.010, 0.0, 0.0), 4);
    float y = clamp(d.y, 0.0, 1.0);
    vec3 c = mix(vec3(0.700, 0.715, 0.720), vec3(0.830, 0.885, 0.915), smoothstep(0.03, 0.55, y));
    c += (a - 0.5) * vec3(0.200, 0.180, 0.165) * smoothstep(1.0, 0.1, y * 0.9);
    c = mix(c, vec3(0.745, 0.765, 0.775), exp(-y * 14.0) * 0.8);
    return mix(c, vec3(0.735, 0.755, 0.765), smoothstep(0.0, -0.05, d.y));
}

vec3 skyFire(vec3 d, float t) {
    vec3 q = d * vec3(1.45, 1.9, 1.45);
    vec3 w = skyWarp(q * 0.9 - vec3(0.0, t * 0.05, 0.0), t * 0.055);
    vec3 w2 = skyWarp(q * 1.6 + w * 2.6, t * 0.04);
    vec3 p = q * 1.25 + w * 1.7 + w2 * 1.3 - vec3(0.0, t * 0.055, 0.0);
    float a = skyFbm(p, 5) + 0.16 * (skyFbm(p * 5.0 + w2 * 3.0, 3) - 0.5);
    float h = smoothstep(0.29, 0.84, a);
    vec3 c = mix(vec3(0.090, 0.012, 0.006), vec3(0.560, 0.070, 0.010), smoothstep(0.08, 0.42, h));
    c = mix(c, vec3(0.970, 0.330, 0.025), smoothstep(0.36, 0.68, h));
    c = mix(c, vec3(1.000, 0.770, 0.230), smoothstep(0.66, 0.98, h));
    // Smoke in front, carried by the same wind.
    float smoke = smoothstep(0.56, 0.86, skyFbm(q * 1.3 - w * 2.4 + vec3(5.0, -t * 0.03, 2.0), 4));
    c *= mix(vec3(1.0), vec3(0.20, 0.10, 0.08), smoke);
    float y = max(d.y, 0.0);
    c = mix(c, vec3(0.720, 0.180, 0.030), exp(-y * 9.0) * 0.75);
    return mix(c, vec3(0.600, 0.140, 0.025), smoothstep(0.01, -0.05, d.y));
}

vec3 livingSky(vec3 d, float t, int kind) {
    vec3 c = kind == 0 ? skyGalaxy(d, t) : kind == 1 ? skyAether(d, t) : kind == 2 ? skyNocturne(d, t) : kind == 3 ? skyAmethyst(d, t)
            : kind == 4 ? skyOpaline(d, t) : kind == 5 ? skyRain(d, t) : kind == 6 ? skySnow(d, t) : skyFire(d, t);
    return max(c, vec3(0.0));
}

// Turns every colour round the wheel by the given part of a full turn and scales how strong it is.
vec3 skyTurn(vec3 c, float turn, float strength) {
    float a = turn * 6.2831853, k = cos(a), s = sin(a);
    vec3 axis = vec3(0.57735);
    float grey = dot(c, vec3(0.299, 0.587, 0.114));
    c = c * k + cross(axis, c) * s + axis * dot(axis, c) * (1.0 - k);
    return max(mix(vec3(grey), c, strength), vec3(0.0));
}
