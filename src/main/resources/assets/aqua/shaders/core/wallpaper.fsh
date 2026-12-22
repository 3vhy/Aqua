#version 330

// Aqua Client - the wallpapers behind the title screen. Every picture is a formula: a few broad
// sheets of colour that lie over each other, lit along their edges, moving slowly. The nearest edge
// (ground) is the line the character walks on; Wallpaper.groundY computes the same line in Java.
layout(std140) uniform AquaWallpaper {
    vec4 Info;    // time (s), aspect, picture, night 0..1
    vec4 View;    // parallax x, y; snow on the ground 0..1; unused
    vec4 Ground;  // height, amplitude, frequency, speed
    vec4 C[8];
};

in vec2 texCoord;

out vec4 fragColor;

float hash(vec2 p) {
    return fract(sin(dot(p, vec2(12.9898, 78.233))) * 43758.5453);
}

float groundLine(float x) {
    return Ground.x + Ground.y * sin(x * Ground.z + Info.x * Ground.w)
            + Ground.y * 0.45 * sin(x * Ground.z * 1.9 - Info.x * Ground.w * 0.6 + 1.7);
}

float cover(float below, float soft) {
    return smoothstep(-soft, soft, below);
}

// Lays one sheet over the picture: a shadow on what is behind it, its own gradient, a lit edge.
vec3 sheet(vec3 behind, float below, float soft, vec3 edgeColor, vec3 deepColor, float span, float shade, float shine) {
    vec3 shadowed = behind * (1.0 - shade * exp(min(below, 0.0) * 14.0) * step(below, soft));
    float d = clamp(below / span, 0.0, 1.0);
    vec3 c = mix(edgeColor, deepColor, d * (2.0 - d));
    c += shine * exp(-max(below, 0.0) * 46.0);
    return mix(shadowed, c, cover(below, soft));
}

// 0: Flow. Wide satin ribbons that cross the screen.
vec3 flow(vec2 p, float t, float a, float px) {
    float u = p.x / a;
    vec3 col = mix(C[0].rgb, C[1].rgb, smoothstep(-0.1, 0.9, p.y * 1.15 + (u - 0.5) * 0.35));
    col += C[7].rgb * 0.55 * exp(-6.5 * dot((p - vec2(a * 0.72, 0.10)) * vec2(0.75, 1.1), (p - vec2(a * 0.72, 0.10)) * vec2(0.75, 1.1)));
    for (int i = 0; i < 5; i++) {
        float f = float(i);
        float depth = f / 5.0;
        float x = u + View.x * (0.004 + 0.012 * depth);
        float swing = sin(x * (2.5 + 0.55 * f) + f * 2.35 + t * (0.055 + 0.009 * f));
        float second = sin(x * (4.9 - 0.4 * f) - f * 1.7 - t * 0.043);
        float edge = 0.26 + 0.105 * f + (0.17 - 0.014 * f) * swing + 0.045 * second + (mod(f, 2.0) < 0.5 ? -0.16 : 0.17) * (x - 0.5);
        float below = p.y - edge - View.y * 0.006 * depth;
        // Colour travels along the ribbon as well as down it.
        float along = 0.5 + 0.5 * sin(x * 3.1 + f * 1.9 + t * 0.04);
        vec3 ca = mix(C[i + 1].rgb, C[min(i + 2, 7)].rgb, along);
        vec3 cb = mix(C[i + 2 > 6 ? 6 : i + 2].rgb, C[i].rgb, along * 0.8) * 0.82;
        col = sheet(col, below, px * 1.2, ca * 1.12, cb, 0.36, 0.34, 0.10);
        // A soft fold inside the ribbon.
        float fold = below - 0.085 - 0.055 * sin(x * 4.3 + f * 2.2 - t * 0.07);
        col += ca * 0.20 * exp(-fold * fold * 420.0) * cover(below, px * 1.2);
    }
    float g = p.y - groundLine(p.x + View.x * 0.03);
    float along = 0.5 + 0.5 * sin(u * 2.4 + 0.6 + t * 0.05);
    col = sheet(col, g, px * 1.2, mix(C[5].rgb, C[6].rgb, along) * 1.08, C[6].rgb * 0.42, 0.40, 0.36, 0.13);
    return col;
}

float dune(float x, float f, float t) {
    float s = sin(x * (1.25 + 0.34 * f) + f * 2.7 + t * 0.012);
    // A long windward slope and a shorter lee side.
    return 0.72 * s + 0.28 * sin(x * (2.5 + 0.68 * f) + f * 5.4 + 0.9 + t * 0.012);
}

// 1: Dunes. A sun over soft sand ridges fading into haze.
vec3 dunes(vec2 p, float t, float a, float px) {
    float u = p.x / a;
    float horizon = 0.50;
    float sky = clamp(p.y / horizon, 0.0, 1.0);
    vec3 col = mix(C[0].rgb, C[1].rgb, pow(sky, 1.35));
    vec2 sun = vec2(a * 0.70 + View.x * 0.006, 0.235 + View.y * 0.004);
    float r = length(p - sun);
    col += C[7].rgb * (0.42 * exp(-r * 4.6) + 0.20 * exp(-r * 13.0));
    float disc = smoothstep(0.047 + px * 1.3, 0.047 - px * 1.3, r);
    col = mix(col, mix(C[7].rgb, vec3(1.0), 0.72), disc * 0.95);
    // Stars come out at night.
    if (Info.w > 0.02) {
        vec2 g = p * 46.0;
        vec2 id = floor(g);
        float h = hash(id);
        vec2 at = id + 0.2 + 0.6 * vec2(hash(id + 7.1), hash(id + 3.7));
        float s = smoothstep(0.075, 0.0, length(g - at)) * step(0.80, h);
        col += s * Info.w * (0.45 + 0.55 * sin(t * (0.6 + h) + h * 40.0)) * (1.0 - sky) * 0.9;
    }
    for (int i = 0; i < 5; i++) {
        float f = float(i);
        float depth = f / 5.0;
        float x = p.x + View.x * (0.004 + 0.018 * depth) + f * 0.9;
        float edge = 0.445 + 0.047 * f + (0.036 + 0.007 * f) * dune(x, f, t);
        float below = p.y - edge - View.y * 0.006 * depth;
        // The crest throws a soft shadow that slants down the slope, away from the sun.
        float e = 0.02;
        float sx = x + max(below, 0.0) * (1.9 - 0.5 * depth);
        float slope = (dune(sx + e, f, t) - dune(sx - e, f, t)) / (2.0 * e);
        float lit = smoothstep(-0.55, 0.75, slope + 0.25 * sin(sx * 2.1 + f * 1.3));
        vec3 near = mix(C[2].rgb, C[5].rgb, depth);
        vec3 dark = mix(C[1].rgb * 0.92, C[6].rgb, 0.25 + depth * 0.75);
        vec3 c = mix(dark, near, lit);
        vec3 haze = mix(C[1].rgb, c, 0.34 + 0.66 * depth);
        col = sheet(col, below, px * 1.1, haze * 1.06, mix(haze, C[1].rgb, 0.18) * 0.93, 0.18, 0.10, 0.05 * lit);
    }
    float x = p.x + View.x * 0.03;
    float g = p.y - groundLine(x);
    float e = 0.01;
    float slope = (groundLine(x + e) - groundLine(x - e)) / (2.0 * e);
    float lit = smoothstep(-0.16, 0.16, slope);
    vec3 c = mix(C[6].rgb, C[5].rgb, 0.35 + 0.65 * lit);
    // Wind ripples, finer and fainter with distance from the eye.
    float d = clamp(g / 0.4, 0.0, 1.0);
    float ripple = sin((g + 0.035 * sin(x * 3.0 + 1.0) + 0.012 * sin(x * 9.0)) * (190.0 - 120.0 * d) + x * 2.0);
    c *= 1.0 + 0.030 * ripple * smoothstep(0.0, 0.05, g) * (0.4 + d);
    col = sheet(col, g, px * 1.1, c * 1.08, c * 0.50, 0.46, 0.16, 0.07);
    return col;
}

// 2: Silk. One folded cloth that fills the sky, over a dark wave.
vec3 silk(vec2 p, float t, float a, float px) {
    float u = p.x / a;
    vec2 q = vec2(p.x * 0.92 + View.x * 0.010, p.y * 1.25 + View.y * 0.008);
    q += 0.30 * vec2(sin(q.y * 2.3 + t * 0.060), cos(q.x * 1.9 - t * 0.050));
    q += 0.17 * vec2(sin(q.y * 4.1 - t * 0.045 + 1.3), cos(q.x * 3.7 + t * 0.055 + 0.7));
    float f = q.x * 1.5 - q.y * 2.4 + 0.55 * sin(q.x * 1.6 + q.y * 1.1);
    float w = 0.5 + 0.5 * sin(f * 2.1);
    float w2 = 0.5 + 0.5 * sin(f * 2.1 + 1.25 + 0.5 * sin(q.y * 3.0));
    float blend = 0.5 + 0.5 * sin(q.x * 1.3 + q.y * 1.7 + t * 0.03);
    vec3 a0 = mix(C[0].rgb, C[1].rgb, blend);
    vec3 a1 = mix(C[2].rgb, C[3].rgb, blend);
    vec3 a2 = mix(C[4].rgb, C[5].rgb, 1.0 - blend);
    vec3 col = mix(a0, a1, smoothstep(0.10, 0.90, w));
    col = mix(col, a2, smoothstep(0.55, 1.0, w2) * 0.72);
    // Crests catch the light, valleys fall away.
    col += C[7].rgb * 0.34 * pow(w, 7.0);
    col *= 0.70 + 0.42 * smoothstep(0.0, 0.55, w2);
    float g = p.y - groundLine(p.x + View.x * 0.03);
    float along = 0.5 + 0.5 * sin(u * 2.6 - 0.4 + t * 0.05);
    col = sheet(col, g, px * 1.2, mix(C[1].rgb, C[6].rgb, along) * 1.05, C[6].rgb * 0.34, 0.40, 0.40, 0.15);
    return col;
}

float ridge(float x, float f) {
    float s = 0.0;
    float amp = 0.5;
    float fr = 1.7 + 0.5 * f;
    for (int i = 0; i < 5; i++) {
        s += amp * (1.0 - abs(2.0 * fract(x * fr * 0.21 + float(i) * 0.37 + f * 0.61) - 1.0) * 2.0);
        amp *= 0.46;
        fr *= 2.13;
    }
    return s;
}

// 3: Aurora. Curtains of light over far mountains.
vec3 aurora(vec2 p, float t, float a, float px) {
    float u = p.x / a;
    vec3 col = mix(C[0].rgb, C[1].rgb, smoothstep(0.0, 0.62, p.y));
    vec2 sg = p * 58.0;
    vec2 id = floor(sg);
    float h = hash(id);
    vec2 at = id + 0.2 + 0.6 * vec2(hash(id + 7.1), hash(id + 3.7));
    float star = smoothstep(0.085, 0.0, length(sg - at)) * step(0.78, h) * (0.4 + 0.6 * sin(t * (0.5 + h) + h * 50.0));
    col += star * mix(0.25, 1.0, Info.w) * (1.0 - smoothstep(0.2, 0.6, p.y));
    for (int i = 0; i < 3; i++) {
        float f = float(i);
        float x = p.x + View.x * 0.006 * f;
        float base = 0.40 - 0.075 * f + 0.075 * sin(x * (1.35 + 0.4 * f) + f * 2.1 + t * 0.09) + 0.035 * sin(x * 3.3 - t * 0.07 + f);
        float up = base - p.y;
        // Rays: brightness that varies along the curtain and streams upward.
        float ray = 0.62 + 0.38 * sin(x * 21.0 + 3.0 * sin(x * 4.0 + t * 0.21) + f * 4.0 + t * 0.35);
        ray *= 0.66 + 0.34 * sin(x * 7.3 - t * 0.17 + f * 2.0);
        float body = smoothstep(-0.028, 0.012, up) * exp(-max(up, 0.0) * (6.0 + 1.6 * f));
        vec3 c = mix(C[2 + i].rgb, C[3 + i].rgb, clamp(up * 3.4, 0.0, 1.0));
        col += c * body * ray * (0.95 - 0.17 * f);
        col += c * 0.10 * exp(-abs(up) * 5.5);
    }
    for (int i = 0; i < 3; i++) {
        float f = float(i);
        float x = p.x + View.x * (0.006 + 0.006 * f) + f * 1.7;
        float edge = 0.60 + 0.052 * f - (0.115 - 0.018 * f) * ridge(x, f);
        float below = p.y - edge;
        vec3 c = mix(C[1].rgb * 0.72, C[6].rgb, 0.35 + 0.3 * f);
        float snow = smoothstep(0.075, 0.0, below) * (0.20 - 0.05 * f);
        c += C[3].rgb * snow;
        col = mix(col, mix(c, C[1].rgb, clamp(0.35 - below * 1.2, 0.0, 0.35)), cover(below, px * 1.1));
    }
    float g = p.y - groundLine(p.x + View.x * 0.03);
    float along = 0.5 + 0.5 * sin(u * 3.0 + t * 0.06);
    vec3 ice = mix(C[5].rgb, C[6].rgb, 0.45 + 0.35 * along);
    col = sheet(col, g, px * 1.2, ice, C[6].rgb * 0.40, 0.34, 0.25, 0.10);
    // The lights glint in the ground.
    col += mix(C[2].rgb, C[3].rgb, along) * 0.13 * exp(-max(g, 0.0) * 10.0) * cover(g, px) * (0.6 + 0.4 * sin(u * 9.0 + t * 0.2));
    return col;
}

void main() {
    float a = Info.y;
    vec2 p = vec2(texCoord.x * a, 1.0 - texCoord.y);
    float px = max(fwidth(p.y), 1.0e-4);
    float t = Info.x;
    int picture = int(Info.z + 0.5);
    vec3 c = picture == 0 ? flow(p, t, a, px) : picture == 1 ? dunes(p, t, a, px) : picture == 2 ? silk(p, t, a, px) : aurora(p, t, a, px);
    if (View.z > 0.0) {
        // Winter: a blanket of snow on the nearest edge, with a soft drift and a cool shade below.
        float x = p.x + View.x * 0.03;
        float g = p.y - groundLine(x);
        float drift = 0.5 + 0.5 * sin(x * 2.3 + 0.8) * sin(x * 5.1 + 2.0);
        vec3 light = mix(vec3(0.93, 0.96, 1.0), vec3(0.47, 0.58, 0.84), Info.w);
        vec3 deep = mix(vec3(0.58, 0.72, 0.92), vec3(0.13, 0.20, 0.42), Info.w);
        vec3 snow = mix(light, deep, clamp(g / 0.30 + 0.22 * drift * smoothstep(0.0, 0.08, g), 0.0, 1.0));
        c = mix(c, snow, cover(g, px * 1.2) * View.z);
    }
    // A little less light at the very top and bottom, where the bar and the dock sit.
    c *= 1.0 - 0.16 * smoothstep(0.16, 0.0, p.y) - 0.12 * smoothstep(0.80, 1.0, p.y);
    c = c / (1.0 + max(c - 0.86, vec3(0.0)) * 0.8);
    // Dither, so the long gradients never show bands.
    c += (hash(gl_FragCoord.xy + fract(t)) - 0.5) / 255.0;
    fragColor = vec4(clamp(c, 0.0, 1.0), 1.0);
}
