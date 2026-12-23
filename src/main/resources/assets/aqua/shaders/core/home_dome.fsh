#version 330

// Aqua Client - surroundings of the VR home, drawn from maths alone: 0 = a mountain lake at dusk,
// 1 = a deck among the stars. Both stand on a round wooden deck that stays put while you move.
layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
    mat4 TextureMat;
};

in vec3 ray;
flat in vec4 state;
flat in vec2 stand;
flat in float height;
flat in int place;
flat in float time;
flat in vec2 heading;

out vec4 fragColor;

float hash(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float noise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1, 0)), f.x), mix(hash(i + vec2(0, 1)), hash(i + vec2(1, 1)), f.x), f.y);
}

float fbm(vec2 p) {
    float v = 0.0, a = 0.5;
    for (int i = 0; i < 4; i++) {
        v += a * noise(p);
        p = p * 2.03 + 17.1;
        a *= 0.5;
    }
    return v;
}

vec3 stars(vec3 d, float density, float size) {
    vec3 a = abs(d);
    vec2 uv;
    float face;
    if (a.x > a.y && a.x > a.z) { uv = d.yz / a.x; face = d.x > 0.0 ? 1.0 : 2.0; }
    else if (a.y > a.z) { uv = d.xz / a.y; face = d.y > 0.0 ? 3.0 : 4.0; }
    else { uv = d.xy / a.z; face = d.z > 0.0 ? 5.0 : 6.0; }
    vec3 sum = vec3(0.0);
    for (int k = 0; k < 2; k++) {
        float s = size * (k == 0 ? 1.0 : 2.1);
        vec2 g = uv * s + face * 31.7;
        vec2 id = floor(g);
        float h = hash(id + float(k) * 9.1);
        if (h < density) {
            vec2 c = vec2(hash(id + 3.7), hash(id + 8.9)) * 0.7 + 0.15;
            float r = length(fract(g) - c);
            float w = max(0.035, fwidth(g.x) * 0.9);
            float b = pow(hash(id + 5.5), 3.0) * 0.9 + 0.25;
            b *= 0.8 + 0.2 * sin(time * (0.7 + h * 9.0) + h * 80.0);
            vec3 tone = mix(vec3(0.72, 0.83, 1.0), vec3(1.0, 0.88, 0.74), hash(id + 1.3));
            sum += tone * b * (1.0 - smoothstep(0.0, w * 1.6, r)) * (k == 0 ? 1.0 : 0.6);
        }
    }
    return sum;
}

// Height of a ridge at an angle round the horizon.
float ridge(float a, float seed, float rough) {
    // The noise is walked on a circle so there is no seam.
    vec2 c = vec2(cos(a), sin(a));
    return fbm(c * rough + seed) + 0.35 * fbm(c * rough * 3.7 + seed * 2.0) + 0.1 * noise(c * rough * 17.0 + seed);
}

// d: direction with the sun side turned to -z
vec3 duskSky(vec3 d, bool withStars) {
    float y = max(d.y, 0.0);
    vec3 low = vec3(0.98, 0.62, 0.40), mid = vec3(0.62, 0.42, 0.52), high = vec3(0.13, 0.17, 0.33);
    float side = -d.z * 0.5 + 0.5; // 1 towards the sun
    low = mix(vec3(0.46, 0.44, 0.58), low, side * side);
    mid = mix(vec3(0.27, 0.31, 0.48), mid, side);
    vec3 c = mix(low, mid, smoothstep(0.0, 0.22, y));
    c = mix(c, high, smoothstep(0.12, 0.75, y));
    vec3 sun = normalize(vec3(0.35, 0.10, -1.0));
    float s = max(dot(d, sun), 0.0);
    c += vec3(1.0, 0.62, 0.32) * (pow(s, 12.0) * 0.28 + pow(s, 120.0) * 0.45);
    // Long thin clouds, lit from below.
    vec2 cp = d.xz / (y + 0.16);
    float cloud = smoothstep(0.52, 0.86, fbm(vec2(cp.x * 0.55 + time * 0.004, cp.y * 1.7)));
    cloud *= smoothstep(0.03, 0.2, y) * (1.0 - smoothstep(0.55, 0.9, y));
    c = mix(c, mix(vec3(0.42, 0.36, 0.50), vec3(1.0, 0.70, 0.55), side), cloud * 0.6);
    if (withStars) {
        c += stars(d, 0.10, 34.0) * smoothstep(0.3, 0.8, y) * 0.7;
    }
    return c;
}

vec3 dusk(vec3 d, bool withStars) {
    vec3 c = duskSky(d, withStars);
    float a = atan(d.x, -d.z);
    float up = d.y / max(length(d.xz), 1.0e-4);
    float side = -d.z * 0.5 + 0.5;
    vec3 haze = mix(vec3(0.44, 0.43, 0.58), vec3(0.93, 0.62, 0.48), side * side);
    for (int i = 0; i < 4; i++) {
        float f = float(i);
        float top = 0.02 + ridge(a, 3.1 + f * 7.7, 1.6 + f * 0.75) * (0.36 - f * 0.075) - 0.075 + f * 0.004;
        float w = max(fwidth(up), 0.0006);
        float m = smoothstep(top + w, top - w, up);
        vec3 near = vec3(0.075, 0.095, 0.135);
        vec3 rock = mix(haze, near, 0.30 + f * 0.21);
        // Snow and light on the far peaks, mist at their feet.
        float relief = noise(vec2(a * 46.0, up * 60.0 + f * 9.0));
        rock += vec3(0.30, 0.20, 0.17) * (0.10 + 0.25 * side) * relief * smoothstep(top - 0.12, top, up) * (1.0 - f * 0.28);
        rock = mix(haze, rock, 0.45 + 0.55 * smoothstep(-0.01, 0.10 - f * 0.012, up));
        c = mix(c, rock, m);
    }
    return c;
}

vec3 space(vec3 d) {
    vec3 c = mix(vec3(0.010, 0.013, 0.028), vec3(0.026, 0.030, 0.060), d.y * 0.5 + 0.5);
    // The band of a galaxy.
    vec3 axis = normalize(vec3(0.45, 0.80, 0.25));
    float b = dot(d, axis);
    float band = exp(-b * b * 14.0);
    vec2 q = vec2(atan(d.x, -d.z) * 2.2, b * 5.0);
    vec2 r = vec2(cos(q.x), sin(q.x)) * 2.4 + q.y * 0.8;
    float dust = fbm(r + 3.0);
    float glow = band * smoothstep(0.25, 0.85, fbm(r * 1.4 + 11.0));
    c += mix(vec3(0.10, 0.17, 0.34), vec3(0.46, 0.36, 0.34), dust) * glow * 0.75;
    c *= 1.0 - 0.55 * band * smoothstep(0.52, 0.78, dust);
    c += stars(d, 0.16, 38.0) * (0.75 + band * 0.6);
    // A planet low on one side, lit from the left.
    vec3 centre = normalize(vec3(0.72, 0.16, -1.0));
    float size = 0.30;
    vec3 u = normalize(cross(vec3(0, 1, 0), centre)), v = cross(centre, u);
    vec2 p = vec2(dot(d, u), dot(d, v)) / size;
    float rr = length(p);
    if (dot(d, centre) > 0.0) {
        if (rr < 1.02) {
            float z = sqrt(max(0.0, 1.0 - rr * rr));
            vec3 n = vec3(p, z);
            float light = max(dot(n, normalize(vec3(0.75, 0.45, 0.35))), 0.0);
            float bands = fbm(vec2(n.x * 1.3 + 4.0, n.y * 6.5 + fbm(n.xy * 3.0) * 0.8));
            vec3 ground = mix(vec3(0.16, 0.33, 0.50), vec3(0.72, 0.80, 0.86), smoothstep(0.35, 0.75, bands));
            vec3 body = ground * (light * 1.05 + 0.015);
            body += vec3(0.35, 0.60, 1.0) * pow(1.0 - z, 3.0) * (light * 0.9 + 0.04);
            float e = fwidth(rr);
            c = mix(c, body, 1.0 - smoothstep(1.0 - e, 1.0 + e, rr));
        }
        float halo = exp(-max(rr - 1.0, 0.0) * 9.0) * step(1.0, rr);
        c += vec3(0.20, 0.42, 0.85) * halo * 0.35 * smoothstep(-0.7, 0.9, dot(p / max(rr, 0.001), normalize(vec2(0.75, 0.45))));
    }
    return c;
}

// The deck: planks, a dark edge and a thin light round it.
vec4 deck(vec2 p, float t, vec3 light, vec3 glow) {
    const float R = 3.6;
    float r = length(p);
    float w = max(fwidth(r), 0.0005);
    float inside = 1.0 - smoothstep(R - w, R + w, r);
    float plank = p.x / 0.36;
    float id = floor(plank);
    float seam = abs(fract(plank) - 0.5) * 2.0;
    float sw = max(fwidth(plank) * 2.0, 0.02);
    float end = fract(p.y / 2.6 + hash(vec2(id, 2.0)) * 5.0);
    float ew = max(fwidth(p.y / 2.6) * 1.2, 0.006);
    float gap = max(smoothstep(1.0 - sw * 1.5, 1.0, seam), 1.0 - smoothstep(0.0, ew, min(end, 1.0 - end)));
    float fade = clamp(1.0 - fwidth(plank) * 1.2, 0.0, 1.0);
    float tone = 0.82 + 0.26 * hash(vec2(id, floor(p.y / 2.6 + hash(vec2(id, 2.0)) * 5.0)));
    float grain = noise(vec2(p.x * 38.0, p.y * 2.4 + id * 7.0));
    vec3 wood = vec3(0.30, 0.215, 0.155) * tone * mix(1.0, 0.86 + 0.28 * grain, fade);
    wood *= 1.0 - 0.62 * gap * fade;
    vec3 c = wood * light;
    // Soft shade towards the edge and a warm strip of light on it.
    c *= 0.72 + 0.28 * smoothstep(R, R - 1.6, r);
    float strip = smoothstep(0.05 + w, 0.0, abs(r - (R - 0.13)));
    c += glow * (strip * 0.9 + exp(-abs(r - (R - 0.13)) * 5.0) * 0.16);
    return vec4(c, inside);
}

void main() {
    vec3 d = normalize(ray);
    // Turn so that "ahead" of the home is where the view is best.
    vec2 f = heading, s = vec2(-f.y, f.x);
    vec3 e = vec3(dot(d.xz, s), d.y, -dot(d.xz, f));
    vec2 at = vec2(dot(stand, s), -dot(stand, f));
    vec3 c;
    if (place == 0) {
        if (d.y > -0.004) {
            c = dusk(e, true);
        } else {
            // The lake: a darkened, rippled mirror of the mountains.
            float t = (height + 0.55) / -d.y;
            vec2 p = at + e.xz * t;
            float calm = clamp(1.0 - t / 60.0, 0.0, 1.0);
            vec2 q = p * vec2(0.55, 1.3);
            float rx = noise(q * 1.7 + time * vec2(0.10, 0.23)) - 0.5, rz = noise(q * 1.5 - time * vec2(0.16, 0.12) + 9.0) - 0.5;
            vec3 m = normalize(vec3(e.x + rx * 0.10 * calm, abs(e.y) + 0.012 + abs(rz) * 0.05 * calm, e.z + rz * 0.10 * calm));
            float fresnel = 0.30 + 0.70 * pow(1.0 - clamp(-d.y, 0.0, 1.0), 4.0);
            c = mix(vec3(0.045, 0.075, 0.105), dusk(m, false), fresnel * 0.86);
            c = mix(c, dusk(normalize(vec3(e.x, 0.004, e.z)), false), smoothstep(0.03, 0.0, -d.y) * 0.6);
        }
    } else {
        c = space(e);
    }
    if (d.y < -0.02) {
        float t = height / -d.y;
        vec2 p = at + e.xz * t;
        vec3 light = place == 0 ? vec3(1.05, 0.86, 0.78) : vec3(0.52, 0.60, 0.78);
        vec3 glow = place == 0 ? vec3(1.0, 0.66, 0.36) : vec3(0.35, 0.62, 1.0);
        vec4 floorColor = deck(p, t, light, glow);
        c = mix(c, floorColor.rgb, floorColor.a);
    }
    c += (hash(gl_FragCoord.xy + 0.5) - 0.5) / 255.0;
    // Opens like a curtain from the middle of the view of the home.
    float open = state.r;
    float angle = acos(clamp(-e.z, -1.0, 1.0)) / 3.14159;
    float edge = smoothstep(open * 1.25 - 0.22, open * 1.25, angle);
    float a = state.a * (1.0 - edge);
    if (a < 0.003) {
        discard;
    }
    fragColor = vec4(c, a);
}
