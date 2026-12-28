#version 330

// Aqua Client - still 3D models: studio-style lighting, procedural surface patterns worked out per
// pixel in model space, baked occlusion and the enchantment glint.
layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
    mat4 TextureMat;
};

in vec4 vertexColor;
in vec3 viewPos;
in vec3 viewNormal;
in vec3 modelPos;
in vec3 modelNormal;
in vec4 material;
in float occlusion;
flat in float patternScale;
flat in int pattern;
flat in vec3 lightA;
flat in vec3 lightB;
flat in vec3 upDir;
flat in float ortho;

out vec4 fragColor;

// ---------------------------------------------------------------- noise

float hash1(vec3 p) {
    p = fract(p * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yzx + 33.33);
    return fract((p.x + p.y) * p.z);
}

vec3 hash3(vec3 p) {
    p = fract(p * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yxz + 33.33);
    return fract((p.xxy + p.yxx) * p.zyx);
}

float noise(vec3 x) {
    vec3 i = floor(x), f = fract(x);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(mix(hash1(i), hash1(i + vec3(1, 0, 0)), f.x), mix(hash1(i + vec3(0, 1, 0)), hash1(i + vec3(1, 1, 0)), f.x), f.y),
               mix(mix(hash1(i + vec3(0, 0, 1)), hash1(i + vec3(1, 0, 1)), f.x), mix(hash1(i + vec3(0, 1, 1)), hash1(i + vec3(1, 1, 1)), f.x), f.y), f.z);
}

float fbm(vec3 p) {
    float a = 0.5, s = 0.0;
    for (int i = 0; i < 4; i++) {
        s += a * noise(p);
        p = p * 2.03 + 17.1;
        a *= 0.5;
    }
    return s;
}

// x: distance to the nearest cell point, y: to the second nearest, z: a random number of the cell
vec3 cells(vec3 x) {
    vec3 i = floor(x), f = fract(x);
    float d1 = 8.0, d2 = 8.0, id = 0.0;
    for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) for (int c = -1; c <= 1; c++) {
        vec3 g = vec3(a, b, c);
        vec3 r = g + hash3(i + g) - f;
        float d = dot(r, r);
        if (d < d1) {
            d2 = d1;
            d1 = d;
            id = hash1(i + g + 7.7);
        } else if (d < d2) {
            d2 = d;
        }
    }
    return vec3(sqrt(d1), sqrt(d2), id);
}

// The two coordinates across the surface, from the side of the model it faces.
vec2 facing(vec3 p, vec3 n) {
    vec3 a = abs(n);
    return a.z >= a.x && a.z >= a.y ? p.xy : (a.x >= a.y ? vec2(p.z, p.y) : p.xz);
}

vec3 hue(float h) {
    return clamp(abs(fract(h + vec3(0.0, 0.6667, 0.3333)) * 6.0 - 3.0) - 1.0, 0.0, 1.0);
}

// ---------------------------------------------------------------- light

#ifdef MODEL_WORLD
uniform sampler2D Around;

// The real surroundings, looked up by direction, with the sun as a bright spot.
vec3 environment(vec3 r, vec3 V, float gloss) {
    vec3 w = normalize(transpose(mat3(TextureMat)) * r);
    vec2 at = vec2(atan(w.x, w.z) / 6.2831853 + 0.5, 0.5 - asin(clamp(w.y, -1.0, 1.0)) / 3.1415927);
    float blur = mix(0.055, 0.004, gloss);
    // No derivatives across the seam: the picture has one size only.
    vec3 c = textureLod(Around, at, 0.0).rgb * 0.40;
    c += textureLod(Around, at + vec2(blur, 0.0), 0.0).rgb * 0.15 + textureLod(Around, at - vec2(blur, 0.0), 0.0).rgb * 0.15;
    c += textureLod(Around, at + vec2(0.0, blur * 1.6), 0.0).rgb * 0.15 + textureLod(Around, at - vec2(0.0, blur * 1.6), 0.0).rgb * 0.15;
    c = pow(c, vec3(1.7)) * 1.25;
    float sun = pow(max(dot(r, lightA), 0.0), mix(12.0, 220.0, gloss)) * mix(0.25, 1.6, gloss);
    return c + sun * vec3(1.15, 1.10, 1.0);
}
#else
vec3 environment(vec3 r, vec3 V, float gloss) {
    float h = dot(r, upDir);
    float soft = mix(0.60, 0.05, gloss);
    vec3 sky = mix(vec3(0.74, 0.79, 0.86), vec3(0.24, 0.31, 0.43), smoothstep(0.0, 0.9, h));
    vec3 ground = mix(vec3(0.05, 0.055, 0.07), vec3(0.34, 0.31, 0.29), smoothstep(-0.05, -0.95, h));
    vec3 c = mix(ground, sky, smoothstep(-soft, soft * 0.8, h));
    float strip = smoothstep(0.78 - soft * 0.6, 0.93, dot(r, lightA)) + 0.65 * smoothstep(0.82 - soft * 0.6, 0.95, dot(r, lightB));
    // A low, soft card light in front keeps metal from going black when it faces the viewer.
    vec3 side = normalize(cross(upDir, vec3(0.0, 0.0, 1.0)) + vec3(0.0, 0.0, 0.55));
    strip += 0.30 * smoothstep(0.45 - soft * 0.3, 0.95, dot(r, side));
    // Like a photographer's dark card around the lens: faces square to the viewer stay deep, so the
    // bevels beside them stand out.
    c *= mix(0.50, 1.0, smoothstep(0.995, 0.66, dot(r, V)));
    // Two tall window reflections give flat polished faces something to show as they turn.
    float across = dot(r, normalize(cross(upDir, V)));
    c += (smoothstep(0.10, 0.0, abs(across - 0.34)) + 0.5 * smoothstep(0.07, 0.0, abs(across + 0.46))) * 0.30 * gloss * vec3(0.95, 1.0, 1.08);
    return c + strip * vec3(1.20, 1.16, 1.08) * mix(0.35, 1.0, gloss);
}
#endif

float height = 0.0; // set by surfacePattern: relief in model pixels

void surfacePattern(vec3 V, vec3 N, inout vec3 albedo, inout float metal, inout float gloss, inout float emissive) {
    vec3 p = modelPos / patternScale;
    int pat = pattern;
    if (pat == 24) {
        p = p.yxz;
        pat = 3;
    }
    float px = length(fwidth(p));
    vec2 q = facing(p, modelNormal);
    if (pat == 1) {
        float fine = 1.0 - smoothstep(0.02, 0.25, px);
        float s = noise(vec3(q.x * 26.0, q.y * 0.9, p.z * 3.0)) * 0.6 + noise(vec3(q.x * 61.0, q.y * 2.1, 3.0)) * 0.4;
        float big = fbm(vec3(q * vec2(1.4, 0.25), 5.0));
        albedo *= 0.90 + 0.10 * big + 0.13 * (s - 0.5) * fine;
        gloss = clamp(gloss + (s - 0.5) * 0.20 * fine + (big - 0.5) * 0.10, 0.0, 1.0);
        height = s * 0.004 * fine;
    } else if (pat == 2) {
        vec3 w = p * vec3(0.55, 0.34, 0.55);
        w += 1.7 * vec3(noise(p * 0.45), noise(p * 0.45 + 9.0), 0.0);
        float f = (w.x * 1.6 + w.y * 0.9 + fbm(w * 1.3) * 3.4) * 4.2;
        float line = sin(f * 3.14159);
        float aa = 1.0 - smoothstep(0.25, 1.1, fwidth(f));
        float k = smoothstep(-0.55, 0.65, line);
        k = mix(0.55, k, aa);
        albedo *= mix(0.24, 1.05, k);
        gloss = mix(gloss * 0.58, gloss, k);
        height = k * 0.012 * aa;
    } else if (pat == 3) {
        float r = length(p.xz * vec2(1.0, 0.8) + vec2(noise(p * vec3(0.5, 0.10, 0.5)), noise(p * vec3(0.5, 0.10, 0.5) + 4.0)) * 1.3);
        float ring = sin(r * 13.0 + fbm(p * vec3(1.2, 0.18, 1.2)) * 7.0);
        float pores = smoothstep(0.62, 0.85, noise(vec3(p.x * 15.0, p.y * 1.1, p.z * 15.0)));
        albedo *= 0.80 + 0.22 * ring * 0.5 + 0.16 * fbm(p * vec3(2.5, 0.35, 2.5));
        albedo *= 1.0 - 0.38 * pores;
        height = -pores * 0.02 + ring * 0.006;
    } else if (pat == 4) {
        vec3 c = cells(p * 4.6);
        float edge = smoothstep(0.02, 0.26, c.y - c.x);
        float fine = 1.0 - smoothstep(0.05, 0.30, px);
        albedo *= mix(1.0, 0.70 + 0.34 * edge, fine) * (0.90 + 0.18 * fbm(p * 0.9));
        gloss *= mix(1.0, 0.75 + 0.35 * edge, fine);
        height = edge * 0.018 * fine;
    } else if (pat == 5) {
        vec2 t = q * 6.4;
        float fine = 1.0 - smoothstep(0.03, 0.16, px);
        float over = mod(floor(t.x) + floor(t.y), 2.0);
        vec2 f = abs(fract(t) - 0.5) * 2.0;
        float thread = over > 0.5 ? 1.0 - f.x * f.x : 1.0 - f.y * f.y;
        albedo *= mix(0.93, 0.76 + 0.30 * thread, fine) * (0.92 + 0.16 * fbm(p * 0.7));
        height = thread * 0.035 * fine;
    } else if (pat == 6) {
        vec2 t = q * 2.6;
        vec2 i = floor(t);
        float over = step(mod(i.x + i.y, 4.0), 1.5);
        vec2 f = fract(t) - 0.5;
        float across = over > 0.5 ? f.x : f.y;
        float fine = 1.0 - smoothstep(0.08, 0.45, px);
        float tow = 1.0 - 3.2 * across * across;
        float fibre = 0.86 + 0.14 * sin((over > 0.5 ? t.x : t.y) * 62.0) * (1.0 - smoothstep(0.01, 0.06, px));
        float sheen = pow(clamp(0.5 + 0.5 * dot(N, normalize(over > 0.5 ? lightA + vec3(0.5, 0.0, 0.2) : lightA - vec3(0.5, 0.0, -0.2))), 0.0, 1.0), 3.0);
        albedo *= mix(0.85, (over > 0.5 ? 0.50 : 1.30) * tow * fibre * (0.55 + 0.9 * sheen), fine);
        height = tow * 0.012 * fine;
    } else if (pat == 7) {
        vec3 w = p * 0.34 + 0.9 * vec3(fbm(p * 0.30), fbm(p * 0.30 + 5.0), fbm(p * 0.30 + 11.0));
        float v = 1.0 - abs(2.0 * fbm(w * 2.1) - 1.0);
        float thin = smoothstep(0.92, 0.995, v), wide = smoothstep(0.55, 0.98, v);
        albedo = mix(albedo * (0.72 + 0.35 * wide), vec3(1.0), thin * 0.42 + wide * 0.03);
    } else if (pat == 8) {
        vec2 t = q * 0.30;
        vec2 i = floor(t);
        float line = 1.0, web = 0.0;
        for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) {
            vec2 g = i + vec2(a, b);
            vec2 c = g + 0.5 + 0.42 * (hash3(vec3(g, 3.0)).xy - 0.5);
            vec2 d = t - c;
            float r = length(d), an = atan(d.y, d.x) + hash1(vec3(g, 1.0)) * 6.28;
            float spokes = 9.0, sa = (fract(an / 6.28318 * spokes) - 0.5) / spokes * 6.28318;
            float reach = 1.0 - smoothstep(0.40, 0.66, r);
            float ray = 1.0 - smoothstep(0.008, 0.018, abs(abs(sa) - 3.14159 / spokes) * r);
            float sag = r * (1.0 + 0.16 * cos(sa * spokes));
            float ringd = abs(fract(sag * 8.0) - 0.5) / 8.0;
            float rings = 1.0 - smoothstep(0.007, 0.015, ringd);
            web = max(web, max(ray, rings * step(0.05, r)) * reach);
        }
        albedo = mix(albedo, albedo * 0.03, web * 0.94);
        gloss = mix(gloss, gloss * 0.6, web);
        metal *= 1.0 - web * 0.8;
        albedo *= 0.82 + 0.30 * fbm(p * 0.8);
    } else if (pat == 9) {
        vec3 c = cells(p * 1.15);
        height = -smoothstep(0.75, 0.0, c.x) * 0.075;
        albedo *= 0.93 + 0.09 * c.z;
    } else if (pat == 10) {
        float n = fbm(p * 1.1);
        float fine = 1.0 - smoothstep(0.03, 0.14, px);
        height = (n * 0.22 + fbm(p * 5.0) * 0.05) * (1.0 - smoothstep(0.1, 0.5, px));
        albedo *= 0.93 + 0.09 * n;
        vec3 c = cells(p * 3.4);
        vec3 gl = normalize(hash3(floor(vec3(c.z * 917.0))) - 0.5);
        float tw = pow(max(dot(gl, normalize(V + N)), 0.0), 18.0) * smoothstep(0.16, 0.04, c.x);
        albedo += vec3(0.75, 0.88, 1.0) * tw * 1.4 * fine;
        emissive = max(emissive, tw * 0.8 * fine);
    } else if (pat == 11) {
        vec2 t = q * vec2(1.05, 1.35);
        float row = floor(t.y);
        // three rows overlap: the lowest one that covers this point wins
        float best = 9.0, id = 0.0;
        for (int k = 0; k <= 1; k++) {
            float r = row - float(k);
            vec2 c = vec2(floor(t.x + 0.5 * mod(r, 2.0)) - 0.5 * mod(r, 2.0) + 0.5, r);
            vec2 d = (t - c) * vec2(1.55, 0.68);
            float l = length(d);
            if (l < 1.0 && l < best) {
                best = l;
                id = hash1(vec3(c * 2.0, 1.0));
                break;
            }
        }
        float l = min(best, 1.0);
        float fine = 1.0 - smoothstep(0.12, 0.6, px);
        float rim = smoothstep(0.72, 0.98, l);
        albedo *= mix(1.0, (0.86 + 0.22 * id) * (1.10 - 0.55 * rim) * (0.86 + 0.24 * (1.0 - l)), fine);
        height = (1.0 - l * l) * 0.10 * fine;
        gloss = clamp(gloss + (id - 0.5) * 0.12, 0.0, 1.0);
    } else if (pat == 12) {
        float fine = 1.0 - smoothstep(0.04, 0.30, px);
        vec3 w = p + 0.35 * vec3(noise(p * 1.3), 0.0, noise(p * 1.3 + 8.0));
        float s = noise(w * vec3(9.0, 1.7, 9.0)) * 0.65 + noise(w * vec3(19.0, 3.4, 19.0)) * 0.35;
        albedo *= mix(0.95, 0.74 + 0.48 * s, fine) * (0.92 + 0.16 * fbm(p * 0.6));
        height = s * 0.05 * fine;
    } else if (pat == 13) {
        // Look a little way into the stone: two layers of facets, moving with the eye.
        vec3 into = -V * mat3(ModelViewMat);
        into = normalize(into) * 0.9;
        vec3 a = cells(p * 0.52 + into * 0.35), b = cells(p * 0.95 + into * 0.9 + 5.0);
        float crack = 1.0 - smoothstep(0.0, 0.055, a.y - a.x);
        float crack2 = 1.0 - smoothstep(0.0, 0.05, b.y - b.x);
        float tone = 0.50 + 0.62 * a.z + 0.34 * (b.z - 0.5);
        vec3 deep = albedo * albedo * 0.8;
        albedo = mix(deep, albedo * 1.25, clamp(tone, 0.0, 1.0));
        albedo = mix(albedo, vec3(1.0), crack * 0.40 + crack2 * 0.16);
        float glitter = pow(max(dot(normalize(hash3(vec3(a.z * 91.0)) - 0.5), normalize(V + lightA)), 0.0), 6.0);
        albedo += glitter * 0.22;
        emissive = clamp(emissive + crack * 0.12, 0.0, 1.0);
        height = a.z * 0.0;
    } else if (pat == 14) {
        float a = fbm(p * 0.62), b = fbm(p * 0.62 + 31.0), c = fbm(p * 0.70 + 57.0);
        vec3 base = albedo;
        albedo = mix(albedo, base * 0.42, smoothstep(0.485, 0.505, a));
        albedo = mix(albedo, base * 1.65 + 0.02, smoothstep(0.525, 0.545, b) * 0.85);
        albedo = mix(albedo, base * 0.14, smoothstep(0.565, 0.585, c));
        float worn = smoothstep(0.60, 0.72, fbm(p * vec3(3.4, 1.4, 3.4) + 90.0));
        albedo = mix(albedo, vec3(0.52, 0.54, 0.57), worn * 0.75);
        metal = mix(metal * 0.35, 1.0, worn);
        gloss = mix(gloss * 0.55, 0.72, worn);
    } else if (pat == 15) {
        vec3 w = p * vec3(0.30, 0.20, 0.30);
        w += 1.5 * vec3(fbm(w * 1.2 + 3.0), fbm(w * 1.2 + 8.0), 0.0);
        float s = fbm(w * 1.7 + vec3(fbm(w * 2.0) * 1.6));
        float k = smoothstep(0.33, 0.68, s);
        float wisp = smoothstep(0.60, 0.80, fbm(w * 3.1 + 40.0));
        albedo = mix(albedo * 0.05, albedo * 1.12, k);
        albedo = mix(albedo, albedo * 1.4 + 0.10, wisp * k * 0.6);
    } else if (pat == 16) {
        float n = fbm(p * 1.2), s = noise(p * 6.5), t = noise(p * 13.0);
        albedo *= 0.72 + 0.34 * n + 0.20 * (s - 0.5) + 0.14 * (t - 0.5);
        height = (n * 0.30 + s * 0.06) * (1.0 - smoothstep(0.1, 0.6, px));
    } else if (pat == 17) {
        vec2 t = vec2(q.x + q.y, q.x - q.y) * 2.1;
        vec2 f = abs(fract(t) - 0.5) * 2.0;
        float fine = 1.0 - smoothstep(0.05, 0.28, px);
        float h = 1.0 - max(f.x, f.y);
        float groove = smoothstep(0.0, 0.32, h);
        albedo *= mix(0.86, 0.45 + 0.62 * groove, fine);
        height = groove * 0.04 * fine;
    } else if (pat == 18) {
        float a = fbm(p * 0.42 + 3.0), b = fbm(p * 0.75 + 21.0);
        float t = clamp((a - 0.30) * 2.3 + (b - 0.5) * 0.55, 0.0, 1.0);
        vec3 straw = vec3(0.80, 0.52, 0.13), violet = vec3(0.32, 0.07, 0.44), blue = vec3(0.03, 0.14, 0.62), ice = vec3(0.30, 0.60, 0.82);
        vec3 c = t < 0.34 ? mix(straw, violet, smoothstep(0.10, 0.34, t)) : t < 0.62 ? mix(violet, blue, smoothstep(0.34, 0.50, t)) : mix(blue, ice, smoothstep(0.70, 1.0, t));
        albedo = mix(c, albedo * c * 2.0, 0.25) * (0.86 + 0.28 * b);
    } else if (pat == 19) {
        float nv = clamp(dot(N, V), 0.0, 1.0);
        float t = nv * 1.15 + dot(p, vec3(0.045, 0.032, 0.03)) + 0.35 * fbm(p * 0.35);
        vec3 c = mix(vec3(0.5), hue(t), 0.72);
        albedo = mix(albedo, pow(c, vec3(1.2)) * (0.45 + 0.9 * dot(albedo, vec3(0.333))), 0.46);
    } else if (pat == 20) {
        vec3 c = cells(p * 3.3);
        float bead = smoothstep(0.52, 0.10, c.x);
        float fine = 1.0 - smoothstep(0.06, 0.34, px);
        albedo *= mix(0.88, 0.60 + 0.52 * bead, fine);
        height = bead * 0.07 * fine;
    } else if (pat == 21) {
        vec3 w = p * 0.16 + 1.2 * vec3(fbm(p * 0.13), fbm(p * 0.13 + 6.0), 0.0);
        float n = fbm(w * 2.2);
        vec3 dust = mix(vec3(0.04, 0.05, 0.22), vec3(0.42, 0.10, 0.62), smoothstep(0.35, 0.62, n));
        dust = mix(dust, vec3(0.10, 0.55, 0.85), smoothstep(0.52, 0.75, fbm(w * 2.0 + 20.0)) * 0.7);
        vec3 c = cells(p * 1.5);
        float star = smoothstep(0.11, 0.02, c.x) * step(0.55, c.z);
        float tw = 0.65 + 0.35 * sin(ModelOffset.z * 3.0 + c.z * 60.0);
        albedo = mix(albedo * 0.25, dust, 0.8) + star * tw * 1.3;
        emissive = max(emissive, clamp(star * tw + smoothstep(0.45, 0.75, n) * 0.35, 0.0, 1.0));
    } else if (pat == 22) {
        vec3 w = p + 0.5 * vec3(noise(p * 0.9), noise(p * 0.9 + 4.0), noise(p * 0.9 + 9.0));
        vec3 c = cells(w * 0.62);
        float crack = 1.0 - smoothstep(0.015, 0.10, c.y - c.x);
        float glow = 1.0 - smoothstep(0.02, 0.34, c.y - c.x);
        float beat = 0.75 + 0.25 * sin(ModelOffset.z * 1.7 + c.z * 9.0);
        vec3 rock = vec3(0.022, 0.018, 0.022) * (0.7 + 0.8 * fbm(p * 2.0));
        vec3 hot = albedo;
        albedo = mix(rock, hot * 0.30, glow * 0.45 * beat);
        albedo = mix(albedo, hot * 1.25 + vec3(0.18, 0.09, 0.0), crack * beat);
        emissive = clamp(crack + glow * 0.30, 0.0, 1.0) * beat;
        metal *= 1.0 - crack;
        height = -crack * 0.10 + c.x * 0.05;
    } else if (pat == 23) {
        float f = fract(p.y * 0.07 - ModelOffset.z * 0.55);
        float k = smoothstep(0.55, 0.95, f) * (1.0 - smoothstep(0.95, 1.0, f));
        albedo *= 0.80 + 0.9 * k;
        albedo += k * 0.22;
    }
}

vec3 relief(vec3 N) {
    // Tilt the normal by the slope of the relief across the screen.
    float unit = length(dFdx(viewPos)) / max(length(dFdx(modelPos)), 1e-6);
    vec3 sx = dFdx(viewPos), sy = dFdy(viewPos);
    vec3 r1 = cross(sy, N), r2 = cross(N, sx);
    float det = dot(sx, r1);
    vec2 dh = vec2(dFdx(height), dFdy(height)) * patternScale * unit;
    vec3 grad = sign(det) * (dh.x * r1 + dh.y * r2);
    return normalize(abs(det) * N - grad);
}

vec3 glint(vec3 N) {
    vec2 q = facing(modelPos, modelNormal);
    float t = ModelOffset.z;
    vec2 a = mat2(0.985, 0.174, -0.174, 0.985) * q, b = mat2(0.64, -0.77, 0.77, 0.64) * q;
    float s1 = noise(vec3(a.x * 0.55 + t * 0.9, a.y * 0.10, t * 0.25));
    float s2 = noise(vec3(b.x * 0.42 - t * 0.6, b.y * 0.12, 7.0 + t * 0.2));
    float g = smoothstep(0.50, 0.92, s1) + 0.8 * smoothstep(0.55, 0.95, s2);
    return vec3(0.52, 0.24, 0.92) * g + vec3(0.16, 0.05, 0.30);
}

void main() {
    vec4 base = vertexColor * ColorModulator;
    vec3 V = ortho > 0.5 ? vec3(0.0, 0.0, 1.0) : normalize(-viewPos);
    vec3 N = normalize(viewNormal);
#ifdef MODEL_GLOW
    // Soft additive shells. ModelOffset.y < 0: an outline aura in one colour, strongest at the rim.
    float facingView = abs(dot(N, V));
    if (ModelOffset.y < 0.0) {
        fragColor = vec4(ColorModulator.rgb, ColorModulator.a * pow(1.0 - facingView, 1.3));
        return;
    }
    float pulse = 0.90 + 0.10 * sin(ModelOffset.z * 2.6);
    fragColor = vec4(base.rgb, base.a * pow(facingView, 2.6) * pulse);
    return;
#endif
    vec3 G = cross(dFdx(viewPos), dFdy(viewPos));
    if (dot(G, V) < 0.0) {
        G = -G;
    }
    if (dot(N, G) < 0.0) {
        N = -N;
    }
    float metal = clamp(material.x, 0.0, 1.0);
    float gloss = clamp(material.y, 0.0, 1.0);
    float emissive = clamp(material.z, 0.0, 1.0);
    float rim = clamp(material.w, 0.0, 1.0);
    vec3 albedo = pow(base.rgb, vec3(2.2));
    if (pattern != 0) {
        surfacePattern(V, N, albedo, metal, gloss, emissive);
        if (height != 0.0) {
            N = relief(N);
        }
    }
    // Edges and tight curves shimmer in the distance: roughen them there.
    float curve = length(fwidth(N));
    gloss *= 1.0 - 0.45 * smoothstep(0.25, 1.1, curve);
    float ao = occlusion;

    float a = dot(N, lightA), b = dot(N, lightB);
    float diff = max(a * 0.85 + 0.15, 0.0) * 0.66 + max(b * 0.85 + 0.15, 0.0) * 0.40;
    float hemi = 0.5 + 0.5 * dot(N, upDir);
    vec3 ambient = mix(vec3(0.24, 0.22, 0.24), vec3(0.42, 0.45, 0.51), hemi);
    // Light that bounces between close surfaces keeps some of their colour.
    vec3 aoc = mix(vec3(ao), pow(vec3(ao), 1.35 - 0.6 * albedo), 0.6);
    vec3 lit = albedo * (ambient * aoc + diff * mix(1.0, ao, 0.65));

    float nv = max(dot(N, V), 0.0);
    float fres = pow(1.0 - nv, 5.0);
    float power = exp2(2.0 + gloss * 7.0);
    float spec = pow(max(dot(N, normalize(lightA + V)), 0.0), power) + 0.55 * pow(max(dot(N, normalize(lightB + V)), 0.0), power);
    spec *= gloss * gloss * (0.35 + power * 0.012) * ao;

    vec3 R = reflect(-V, N);
    float so = mix(0.35, 1.0, ao);
    vec3 env = environment(R, V, gloss) * so;
    vec3 coat = lit + (env * mix(0.02, 0.10, gloss) + spec) * (0.35 + 0.65 * gloss) * 0.60 + env * fres * gloss * 0.50;
    vec3 f0 = mix(albedo, vec3(1.0), fres * 0.8);
    vec3 bare = env * f0 * (0.55 + 0.62 * gloss) + albedo * (ambient * 0.25 + diff * 0.26) * ao + spec * mix(f0, vec3(1.0), 0.35);
    vec3 c = mix(coat, bare, metal);

    c += mix(albedo, vec3(1.0), 0.35) * pow(1.0 - nv, 3.0) * rim * (0.35 + 0.65 * hemi) * 0.75 * so;
    c *= ModelOffset.x;
    c = mix(c, albedo * 1.15 + albedo * albedo * 0.35, emissive);
    if (ModelOffset.y > 0.0) {
        vec3 g = glint(N) * ModelOffset.y;
        c += g * (0.25 + 0.75 * dot(c, vec3(0.333))) * 0.9;
    }
    c = c / (1.0 + max(c - 0.75, vec3(0.0)) * 0.55);
    float alpha = base.a;
#ifdef MODEL_TRANSLUCENT
    // Clear things are clearest where you look straight through them.
    alpha = clamp(alpha + (1.0 - alpha) * (pow(1.0 - nv, 2.2) * 0.85 + spec * 0.6), 0.0, 1.0);
#endif
    fragColor = vec4(pow(clamp(c, 0.0, 1.0), vec3(1.0 / 2.2)), alpha);
}
