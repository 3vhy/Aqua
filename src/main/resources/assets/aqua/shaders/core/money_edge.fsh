#version 330

// Aqua Client - the frame of light around the screen when money arrives. Six looks, one per tier.
// Everything drifts slowly and stays near the edge: no flicker, and the middle is never covered.
layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
    mat4 TextureMat;
};

in vec4 vertexColor;
in vec2 pos;
flat in int look;
flat in vec4 info;

out vec4 fragColor;

float hash1(float n) { return fract(sin(n * 127.1 + info.w * 31.7) * 43758.5453); }
float hash2(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }
vec2 hash22(vec2 p) { return fract(sin(vec2(dot(p, vec2(127.1, 311.7)), dot(p, vec2(269.5, 183.3)))) * 43758.5453); }

float noise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash2(i), hash2(i + vec2(1, 0)), f.x), mix(hash2(i + vec2(0, 1)), hash2(i + vec2(1, 1)), f.x), f.y);
}

float fbm(vec2 p) {
    float s = 0.0, a = 0.5;
    for (int i = 0; i < 4; i++) {
        s += a * noise(p);
        p = mat2(1.6, 1.2, -1.2, 1.6) * p + 3.7;
        a *= 0.5;
    }
    return s;
}

float smin(float a, float b, float k) {
    float h = clamp(0.5 + 0.5 * (b - a) / k, 0.0, 1.0);
    return mix(b, a, h) - k * h * (1.0 - h);
}

// Distance from the screen's edge, inwards, with round corners.
float edge(vec2 p) {
    vec2 b = vec2(info.x, 1.0) * 0.5;
    vec2 q = abs(p - b) - b + 0.16;
    return -(length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - 0.16);
}

// ---------------------------------------------------------------- gold: a liquid that runs down

float drips(vec2 p, float n, float layer, float t, float grow) {
    float w = info.x / n;
    float c0 = floor(p.x / w);
    float d = 1.0;
    for (float i = -1.0; i <= 1.0; i += 1.0) {
        float c = c0 + i;
        float h1 = hash1(c + layer * 57.0), h2 = hash1(c * 1.7 + 11.0 + layer * 91.0), h3 = hash1(c * 2.3 + 29.0 + layer * 13.0);
        float x = (c + 0.2 + 0.6 * h1) * w;
        float g = smoothstep(h2 * 0.45, 1.0, grow);
        float len = g * (0.045 + 0.20 * h3 * h3) * (0.86 + 0.14 * sin(t * 0.7 + h1 * 6.3));
        float r = 0.0065 + 0.0085 * h2;
        float neck = r * (1.0 - 0.42 * smoothstep(0.0, len, p.y));
        float body = length(vec2(p.x - x, p.y - clamp(p.y, 0.0, len))) - neck;
        float bulb = length(vec2(p.x - x, (p.y - len) * 0.82)) - r * 1.18;
        d = smin(d, smin(body, bulb, 0.012), 0.016);
        // Now and then a drop lets go.
        float q = fract(t * 0.21 + h2);
        if (h3 > 0.45 && g > 0.9) {
            float fall = max(0.0, q - 0.35) / 0.65;
            d = min(d, length(vec2(p.x - x, (p.y - len - fall * fall * 0.62) * 0.8)) - r * 0.72 * (1.0 - fall));
        }
    }
    return d;
}

float gold(vec2 p, float t, float grow) {
    float top = p.y - grow * (0.022 + 0.018 * noise(vec2(p.x * 2.6 + t * 0.12, 1.0)) + 0.006 * sin(p.x * 8.0 + t * 0.9));
    float d = top;
    if (p.y < 0.42) {
        d = smin(d, drips(p, 9.0, 0.0, t, grow), 0.022);
        d = smin(d, drips(p, 17.0, 1.0, t * 1.2, grow), 0.018);
    }
    float side = min(p.x, info.x - p.x) - grow * (0.007 + 0.010 * noise(vec2(p.y * 3.0 - t * 0.35, p.x < 1.0 ? 4.0 : 9.0)));
    float low = 1.0 - p.y - grow * (0.012 + 0.014 * noise(vec2(p.x * 3.0 - t * 0.2, 6.0)));
    return smin(smin(d, side, 0.03), low, 0.03);
}

float thick(float d) {
    float k = clamp(-d / 0.014, 0.0, 1.0);
    return sqrt(max(0.0, 1.0 - (1.0 - k) * (1.0 - k))) * 0.014;
}

vec4 liquidGold(vec2 p, float t, float grow) {
    float d = gold(p, t, grow);
    float px = max(fwidth(d), 0.0006);
    float glow = exp(-max(d, 0.0) * 34.0) * 0.42;
    float a = smoothstep(px, -px, d);
    if (a < 0.004) {
        return vec4(vec3(1.0, 0.66, 0.18), glow * grow);
    }
    float e = 0.0022;
    float h = thick(d);
    vec2 g = vec2(thick(gold(p + vec2(e, 0.0), t, grow)) - h, thick(gold(p + vec2(0.0, e), t, grow)) - h) / e;
    g += (vec2(noise(p * 26.0 + vec2(0.0, -t * 0.5)), noise(p * 26.0 + vec2(7.0, -t * 0.5))) - 0.5) * 0.30;
    vec3 n = normalize(vec3(-g, 0.85));
    vec3 r = reflect(vec3(0.0, 0.0, -1.0), n);
    float up = -r.y;
    vec3 c = mix(vec3(0.30, 0.12, 0.01), vec3(0.86, 0.50, 0.08), smoothstep(-0.85, 0.05, up));
    c = mix(c, vec3(1.0, 0.80, 0.30), smoothstep(-0.05, 0.55, up));
    c += vec3(1.0, 0.96, 0.78) * (pow(clamp(dot(r, normalize(vec3(-0.45, -0.72, 0.52))), 0.0, 1.0), 18.0) * 1.1);
    c += vec3(1.0, 0.86, 0.5) * pow(clamp(dot(r, normalize(vec3(0.7, 0.35, 0.6))), 0.0, 1.0), 10.0) * 0.35;
    return vec4(mix(vec3(1.0, 0.66, 0.18), clamp(c, 0.0, 1.0), a), max(a, glow * grow));
}

// ---------------------------------------------------------------- diamond: ice growing from the rim

vec4 crystal(vec2 p, float t, float grow) {
    float d = edge(p);
    vec2 q = p * 11.0;
    vec2 cell = floor(q), f = fract(q);
    float f1 = 9.0, f2 = 9.0;
    vec2 id = vec2(0.0), to = vec2(0.0);
    for (int y = -1; y <= 1; y++) {
        for (int x = -1; x <= 1; x++) {
            vec2 o = vec2(float(x), float(y));
            vec2 v = o + 0.15 + 0.7 * hash22(cell + o) - f;
            // Long shards rather than round cells.
            float len = dot(v, v) + 0.35 * abs(v.x * 0.6 + v.y * 0.8);
            if (len < f1) {
                f2 = f1;
                f1 = len;
                id = cell + o;
                to = v;
            } else if (len < f2) {
                f2 = len;
            }
        }
    }
    float h = hash2(id + info.w);
    float reach = grow * (0.018 + 0.15 * h * h) + 0.012 * noise(id * 3.1);
    float shard = smoothstep(0.004, -0.004, d - reach);
    float line = 1.0 - smoothstep(0.02, 0.11, f2 - f1);
    float facet = 0.5 + 0.5 * dot(normalize(to + 1e-4), normalize(vec2(h - 0.5, hash2(id + 5.0) - 0.5) + 1e-4));
    float sweep = pow(0.5 + 0.5 * sin((p.x + p.y) * 3.2 - t * 1.5 + h * 1.8), 14.0);
    vec3 c = mix(vec3(0.10, 0.46, 0.80), vec3(0.62, 0.95, 1.0), facet);
    c = mix(c, vec3(0.70, 0.76, 1.0), 0.35 * h);
    c += vec3(0.9, 1.0, 1.0) * (line * 0.55 + sweep * 0.55 * facet);
    float a = shard * (0.34 + 0.34 * facet + 0.45 * line + 0.3 * sweep);
    float haze = exp(-d * 15.0) * 0.55 * grow;
    float all = a + haze * (1.0 - a);
    return vec4(mix(vec3(0.35, 0.82, 1.0), clamp(c, 0.0, 1.0), a / max(all, 0.001)), all);
}

// ---------------------------------------------------------------- nebula: gas and stars

vec4 nebula(vec2 p, float t, float grow) {
    float d = edge(p);
    vec2 q = p * 2.6;
    vec2 w = vec2(fbm(q + t * 0.07), fbm(q + vec2(5.2, 1.3) - t * 0.06));
    float n = fbm(q + 2.2 * w + vec2(t * 0.05, -t * 0.04));
    float n2 = fbm(q * 1.7 - 1.6 * w + 8.0);
    float reach = grow * (0.05 + 0.42 * n);
    float a = smoothstep(reach, reach * 0.12, d);
    vec3 c = mix(vec3(0.13, 0.05, 0.42), vec3(0.62, 0.16, 0.86), smoothstep(0.25, 0.62, n));
    c = mix(c, vec3(1.0, 0.36, 0.66), smoothstep(0.45, 0.78, w.x * 0.6 + n2 * 0.6));
    c = mix(c, vec3(0.22, 0.62, 1.0), smoothstep(0.52, 0.80, w.y + 0.18 * n2) * 0.75);
    c += vec3(1.0, 0.85, 0.95) * pow(n2, 5.0) * 2.2;
    float body = a * (0.50 + 0.45 * n);
    // Stars that breathe slowly.
    vec2 s = p * 30.0, si = floor(s), sf = fract(s) - 0.5;
    vec2 so = (hash22(si) - 0.5) * 0.7;
    float sh = hash2(si + 3.0);
    float star = sh > 0.72 ? exp(-dot(sf - so, sf - so) * (90.0 + 200.0 * sh)) * (0.65 + 0.35 * sin(t * (0.8 + sh) + sh * 40.0)) : 0.0;
    star *= smoothstep(0.26 * grow, 0.02, d);
    float all = clamp(body + star, 0.0, 1.0);
    return vec4(mix(c, vec3(1.0), star / max(body + star, 0.001)), all);
}

// ---------------------------------------------------------------- mythic: aurora fire with threads of light

vec4 mythic(vec2 p, float t, float grow) {
    float d = edge(p);
    vec2 inward = vec2(edge(p + vec2(0.01, 0.0)) - d, edge(p + vec2(0.0, 0.01)) - d) * 100.0;
    float base = fbm(p * 3.0 + vec2(0.0, t * 0.25));
    float tongue = fbm(p * vec2(6.5, 5.0) - inward * t * 0.16 + base * 1.5);
    float reach = grow * (0.045 + 0.36 * tongue * (0.6 + 0.6 * base));
    float k = clamp(d / max(reach, 0.001), 0.0, 1.0);
    float a = 1.0 - smoothstep(0.05, 1.0, k);
    vec3 c = mix(vec3(1.0, 0.90, 0.55), vec3(1.0, 0.50, 0.10), smoothstep(0.0, 0.28, k));
    c = mix(c, vec3(0.93, 0.10, 0.28), smoothstep(0.22, 0.58, k));
    c = mix(c, vec3(0.42, 0.12, 0.95), smoothstep(0.52, 0.98, k + 0.25 * (base - 0.5)));
    float wave = fbm(p * 4.2 + vec2(t * 0.10, -t * 0.07));
    float wave2 = fbm(p * 5.1 + vec2(9.0 - t * 0.09, t * 0.08));
    float px = 0.0035;
    float thread = smoothstep(px * 5.0, 0.0, abs(wave - 0.47)) + smoothstep(px * 4.0, 0.0, abs(wave2 - 0.52));
    thread *= smoothstep(0.22 * grow, 0.03, d);
    float all = clamp(a * 0.88 + thread * 0.75, 0.0, 1.0);
    return vec4(mix(c, vec3(1.0, 0.95, 0.82), clamp(thread, 0.0, 1.0) * 0.85), all);
}

// ---------------------------------------------------------------- coin and silver: rims of light

vec4 coin(vec2 p, float t, float grow, vec3 tint) {
    float d = edge(p);
    vec2 c = p - vec2(info.x, 1.0) * 0.5;
    float ang = atan(c.y, c.x);
    float glint = pow(0.5 + 0.5 * cos(ang - t * 1.6), 26.0) + 0.7 * pow(0.5 + 0.5 * cos(ang + 3.1 - t * 1.6), 26.0);
    float soft = exp(-d * 24.0) * (0.36 + 0.10 * noise(p * 5.0 + t * 0.4));
    float line = smoothstep(0.0055, 0.0015, abs(d - 0.005));
    float a = soft + line * 0.30 + glint * (exp(-d * 18.0) * 0.50 + line * 0.55);
    return vec4(mix(tint, vec3(1.0, 0.94, 0.80), clamp(glint * 0.7 + line * 0.3, 0.0, 1.0)), clamp(a, 0.0, 1.0) * grow);
}

vec4 silver(vec2 p, float t, float grow, vec3 tint) {
    float d = edge(p);
    vec2 c = p - vec2(info.x, 1.0) * 0.5;
    float ang = atan(c.y, c.x * 0.72);
    float a = exp(-d * 19.0) * 0.30;
    float bright = 0.0;
    for (float i = 0.0; i < 4.0; i += 1.0) {
        float at = 0.012 + i * 0.013 + (0.010 + 0.004 * i) * sin(ang * (3.0 + i) + t * (0.8 + 0.22 * i) * (mod(i, 2.0) < 0.5 ? 1.0 : -1.0) + i * 1.9);
        float w = 0.0016 + 0.0014 * (0.5 + 0.5 * sin(ang * 2.0 - t * 0.9 + i));
        float ribbon = smoothstep(w * 2.2, 0.0, abs(d - at * grow));
        float shine = pow(0.5 + 0.5 * sin(ang * 2.0 + t * 1.1 + i * 1.3), 4.0);
        a += ribbon * (0.34 + 0.55 * shine);
        bright += ribbon * shine;
    }
    return vec4(mix(tint, vec3(1.0), clamp(0.35 + bright, 0.0, 1.0)), clamp(a, 0.0, 1.0) * grow);
}

void main() {
    float t = info.y, grow = info.z;
    vec4 c;
    if (look == 0) {
        c = coin(pos, t, grow, vertexColor.rgb);
    } else if (look == 1) {
        c = silver(pos, t, grow, vertexColor.rgb);
    } else if (look == 2) {
        c = liquidGold(pos, t, grow);
    } else if (look == 3) {
        c = crystal(pos, t, grow);
    } else if (look == 4) {
        c = nebula(pos, t, grow);
    } else {
        c = mythic(pos, t, grow);
    }
    c.a *= vertexColor.a;
    if (c.a < 0.004) {
        discard;
    }
    c.rgb += (hash2(gl_FragCoord.xy) - 0.5) / 255.0;
    fragColor = c * ColorModulator;
}
