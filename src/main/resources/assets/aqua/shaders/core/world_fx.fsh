#version 330

// Aqua Client - world effects that need the depth buffer, in one full-screen pass over the game
// image (before Color Grading and the interface):
//   Glass Ground  - flat ground reflects the world like wet glass (screen-space reflections)
//   Cyberspace    - the world becomes dark glass with glowing block edges and a grid dome for a sky
//   Chroma        - the world turns grey, colour stays around you and where you walked
//   Weather       - puddles that mirror the world, snow that settles, glowing cracks in the ground
//   Mist, Haze    - soft mist that hangs low, and a haze of colour in the distance
// Each pixel's position is rebuilt from depth, relative to the camera.
uniform sampler2D InSampler;
uniform sampler2D DepthSampler;
uniform sampler2D GroundSampler; // the highest block of every column round the camera (r: its top, modulo 256)

layout(std140) uniform AquaWorld {
    mat4 InvViewProj;   // clip space -> world space relative to the camera
    mat4 ViewProj;      // world space relative to the camera -> clip space
    vec4 CamFract;      // xyz: camera position (mod 256), w: time in seconds
    vec4 Chroma;        // x: amount, y: radius around you, z: grey tint strength, w: trail points in use
    vec4 Cyber;         // x: amount, y: edge width, z: grid dome, w: darkness
    vec4 CyberColor;    // rgb: line colour, a: glow
    vec4 Glass;         // x: amount, y: clarity (1 = mirror), z: max distance, w: wetness ripples
    vec4 Pastel;        // Cute World's pastel light: rgb tint, a: strength
    vec4 Trail[8];      // Chroma trail: xyz relative to the camera, w: radius
    vec4 Cyber2;        // x: how far it has spread from you, y: circuits on the ground
    vec4 Weather;       // x: 1 rain, 2 snow, 3 embers, y: how much is covered, z: daylight, w: strength
    vec4 Mist;          // x: density, y: height of its floor relative to the camera, z: thickness, w: wisps
    vec4 MistColor;     // rgb, a: light falling through it
    vec4 Haze;          // x: strength, y: where it begins, z: reach
    vec4 HazeNear;      // rgb
    vec4 HazeFar;       // rgb
    vec4 Sun;           // xyz: towards the sun or moon
};

in vec2 texCoord;
out vec4 fragColor;

vec3 rebuild(vec2 uv, float d) {
    vec4 p = InvViewProj * vec4(uv * 2.0 - 1.0, d * 2.0 - 1.0, 1.0);
    return p.xyz / p.w;
}

vec3 project(vec3 rel) {
    vec4 c = ViewProj * vec4(rel, 1.0);
    return vec3(c.xy / c.w * 0.5 + 0.5, c.z / c.w * 0.5 + 0.5);
}

float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

float luma(vec3 c) {
    return dot(c, vec3(0.2126, 0.7152, 0.0722));
}

// Smooth noise that repeats every 256 blocks, as the camera position does. f: cells per block.
float pnoise(vec2 p, float f) {
    p *= f;
    float per = 256.0 * f;
    vec2 i = floor(p), u = fract(p);
    u = u * u * (3.0 - 2.0 * u);
    vec2 a = mod(i, per), b = mod(i + 1.0, per);
    return mix(mix(hash12(a), hash12(vec2(b.x, a.y)), u.x), mix(hash12(vec2(a.x, b.y)), hash12(b), u.x), u.y);
}

// How much of this point is the top of an open column (nothing above it): 1 under the sky, 0 in houses.
float open(vec3 wp) {
    float top = texelFetch(GroundSampler, ivec2(mod(floor(wp.xz), 128.0)), 0).r * 255.0;
    float off = abs(mod(wp.y - top + 128.0, 256.0) - 128.0);
    return 1.0 - smoothstep(0.05, 0.09, off);
}

// What the world looks like in a mirror at this point: rgb, and how sure that is.
vec4 mirror(vec3 rel, vec3 nn, float dist) {
    vec3 ray = reflect(normalize(rel), nn);
    vec3 hit = vec3(0.0);
    bool found = false;
    float stepLen = 0.35 + dist * 0.035;
    vec3 pos = rel;
    for (int i = 0; i < 40; i++) {
        pos += ray * stepLen;
        stepLen *= 1.07;
        vec3 sp = project(pos);
        if (sp.x < 0.0 || sp.x > 1.0 || sp.y < 0.0 || sp.y > 1.0 || sp.z > 1.0) {
            break;
        }
        float sd = texture(DepthSampler, sp.xy).r;
        if (sd < sp.z && sd < 0.999999) {
            vec3 surf = rebuild(sp.xy, sd);
            if (length(surf) < length(pos) && length(surf - pos) < stepLen * 3.0) {
                // Refine between the last two points.
                vec3 a = pos - ray * stepLen, b = pos;
                for (int k = 0; k < 5; k++) {
                    vec3 m = (a + b) * 0.5;
                    vec3 mp = project(m);
                    if (texture(DepthSampler, mp.xy).r < mp.z) {
                        b = m;
                    } else {
                        a = m;
                    }
                }
                hit = project(b);
                found = true;
                break;
            }
        }
    }
    if (found) {
        vec2 e = smoothstep(vec2(0.0), vec2(0.08), hit.xy) * smoothstep(vec2(0.0), vec2(0.08), 1.0 - hit.xy);
        return vec4(texture(InSampler, hit.xy).rgb, e.x * e.y);
    }
    // The ray left the picture: reflect the sky in that direction where it is on screen, or the
    // top of the screen (soft, a few taps) where it is not.
    vec3 far = project(ray * 4000.0);
    bool inside = far.x > 0.0 && far.x < 1.0 && far.y > 0.0 && far.y < 1.0;
    vec2 skyUv = inside ? far.xy : vec2(clamp(far.x, 0.05, 0.95), 0.97);
    float spread = inside ? 0.01 : 0.12;
    vec3 refl = vec3(0.0);
    for (int k = -2; k <= 2; k++) {
        refl += texture(InSampler, clamp(skyUv + vec2(float(k) * spread, 0.0), vec2(0.002), vec2(0.998))).rgb;
    }
    float sd = texture(DepthSampler, skyUv).r;
    return vec4(refl * 0.2, (sd >= 0.999999 ? 0.85 : 0.3) * (inside ? 1.0 : 0.55));
}

// Rings where drops land: how the water leans (xz) and how bright the ring is.
vec3 rings(vec2 p, float t) {
    vec3 o = vec3(0.0);
    for (int k = 0; k < 3; k++) {
        float f = k == 0 ? 1.0 : k == 1 ? 2.0 : 4.0;
        vec2 q = p * f + float(k) * 0.37, cell = floor(q);
        float per = 256.0 * f, h = hash12(mod(cell, per) + float(k) * 19.0);
        float beat = t * (0.55 + 0.35 * h) + h * 17.0;
        float age = fract(beat), turn = floor(beat);
        vec2 at = cell + 0.5 + (vec2(hash12(vec2(turn, h * 91.0)), hash12(vec2(h * 57.0, turn))) - 0.5) * 0.4;
        vec2 d = q - at;
        float r = length(d), w = (r - age * 0.46) * 26.0;
        float amp = exp(-w * w * 0.5) * (1.0 - age) * (1.0 - age);
        o.xy += d / max(r, 0.02) * amp * -w * 0.11;
        o.z += amp * (1.0 - age);
    }
    return o;
}

// Distance to the nearest edge between the cells of a cracked surface.
float cracks(vec2 p, float f) {
    p *= f;
    float per = 256.0 * f;
    vec2 i = floor(p), u = fract(p), best = vec2(0.0);
    float near = 9.0;
    for (int y = -1; y <= 1; y++) {
        for (int x = -1; x <= 1; x++) {
            vec2 g = vec2(x, y), c = mod(i + g, per);
            vec2 q = g + vec2(hash12(c), hash12(c + 47.0)) - u;
            float d = dot(q, q);
            if (d < near) {
                near = d;
                best = q;
            }
        }
    }
    float edge = 9.0;
    for (int y = -2; y <= 2; y++) {
        for (int x = -2; x <= 2; x++) {
            vec2 g = vec2(x, y), c = mod(i + g, per);
            vec2 q = g + vec2(hash12(c), hash12(c + 47.0)) - u;
            if (dot(q - best, q - best) > 1.0e-4) {
                edge = min(edge, dot(0.5 * (q + best), normalize(q - best)));
            }
        }
    }
    return edge;
}

// Lines of a circuit board: x how much line, y how much node.
vec2 circuit(vec2 p, float t) {
    vec2 q = p * 4.0, i = floor(q), u = fract(q) - 0.5;
    float h = hash12(mod(i, 1024.0)), w = 0.035 + fwidth(q.x) * 0.5;
    float o = 0.0, node = 0.0;
    float across = 1.0 - smoothstep(w, w * 1.8, abs(u.y)), along = 1.0 - smoothstep(w, w * 1.8, abs(u.x));
    float slant = 1.0 - smoothstep(w, w * 1.8, abs(u.x + u.y) * 0.7071);
    if (h < 0.26) {
        o = across;
    } else if (h < 0.52) {
        o = along;
    } else if (h < 0.64) {
        o = slant;
    } else if (h < 0.76) {
        float r = length(u);
        node = 1.0 - smoothstep(w, w * 2.0, abs(r - 0.20));
        o = max(node, across * step(0.20, u.x));
    }
    float row = h < 0.26 ? hash12(vec2(mod(i.y, 1024.0), 3.0)) + q.x * 0.10 : hash12(vec2(mod(i.x, 1024.0), 7.0)) + q.y * 0.10;
    float pulse = pow(1.0 - abs(fract(row - t * 0.35) * 2.0 - 1.0), 14.0);
    return vec2(o * (0.35 + 1.3 * pulse), node);
}

void main() {
    vec2 uv = texCoord;
    vec3 c = texture(InSampler, uv).rgb;
    float d = texture(DepthSampler, uv).r;
    bool sky = d >= 0.999999;
    vec3 rel = rebuild(uv, sky ? 0.9999 : d);
    float dist = sky ? 1.0e6 : length(rel);
    vec3 viewDir = normalize(rebuild(uv, 0.9999));
    vec3 n = sky ? vec3(0.0) : normalize(cross(dFdx(rel), dFdy(rel)));
    if (dot(n, rel) > 0.0) {
        n = -n;
    }

    // ---------------------------------------------------------------- Glass Ground
    if (Glass.x > 0.0 && !sky && n.y > 0.92 && dist > 0.6 && dist < Glass.z) {
        vec3 wp = rel + CamFract.xyz;
        vec3 nn = vec3(0.0, 1.0, 0.0);
        if (Glass.w > 0.0) {
            // Tiny ripples from the rain.
            float t = CamFract.w;
            vec2 cell = floor(wp.xz * 2.0);
            float h = hash12(cell);
            vec2 centre = (cell + 0.5) / 2.0;
            float age = fract(t * 0.6 + h);
            float r = length(wp.xz - centre) - age * 0.45;
            float ring = exp(-r * r * 900.0) * (1.0 - age);
            nn = normalize(vec3(ring * 0.12 * Glass.w, 1.0, ring * 0.12 * Glass.w));
        }
        vec4 seen = mirror(rel, nn, dist);
        vec3 refl = seen.rgb;
        float conf = seen.a;
        float fres = 0.22 + 0.78 * pow(1.0 - max(0.0, dot(-normalize(rel), nn)), 3.0);
        float fade = 1.0 - smoothstep(Glass.z * 0.65, Glass.z, dist);
        float k = Glass.x * conf * fres * fade * (0.45 + 0.55 * Glass.y);
        // Darken the ground a little first, as wet ground is darker.
        c = mix(c, c * 0.62, Glass.x * 0.55 * fade);
        c = mix(c, refl, clamp(k, 0.0, 0.92));
    }

    // ---------------------------------------------------------------- Weather on the ground
    if (Weather.w > 0.0 && !sky && n.y > 0.92 && dist > 0.6 && dist < 60.0) {
        vec3 wp = rel + CamFract.xyz;
        float cover = open(wp) * (1.0 - smoothstep(44.0, 60.0, dist)) * Weather.w;
        if (cover > 0.0 && Weather.x < 1.5) {
            // Rain: wet ground, and puddles where it lies lower.
            float low = pnoise(wp.xz, 0.125) * 0.60 + pnoise(wp.xz, 0.25) * 0.28 + pnoise(wp.xz, 1.0) * 0.12;
            float line = 1.0 - Weather.y;
            float water = smoothstep(line - 0.02, line + 0.025, low) * cover;
            float wet = smoothstep(line - 0.24, line, low) * cover;
            c *= 1.0 - 0.34 * wet;
            if (water > 0.0) {
                vec3 ring = rings(wp.xz, CamFract.w) * (1.0 - smoothstep(14.0, 34.0, dist));
                vec2 sway = vec2(pnoise(wp.xz + CamFract.w * 0.4, 2.0), pnoise(wp.zx - CamFract.w * 0.3, 2.0)) - 0.5;
                vec3 nn = normalize(vec3(ring.x + sway.x * 0.018, 1.0, ring.y + sway.y * 0.018));
                vec4 seen = mirror(rel, nn, dist);
                float look = max(0.0, dot(-normalize(rel), nn));
                float fres = 0.30 + 0.70 * pow(1.0 - look, 2.4);
                vec3 deep = c * vec3(0.52, 0.56, 0.60);
                vec3 pool = mix(deep, seen.rgb, clamp(fres * (0.25 + 0.75 * seen.a), 0.0, 0.96));
                // The rim of a ring catches the light.
                pool += (0.10 + 0.55 * luma(seen.rgb)) * ring.z * 0.30;
                c = mix(c, pool, water);
            }
        } else if (cover > 0.0 && Weather.x < 2.5) {
            // Snow: it settles in small flakes, first in patches, then everywhere.
            vec2 dot16 = (floor(wp.xz * 16.0) + 0.5) / 16.0;
            float lie = pnoise(dot16, 0.125) * 0.42 + pnoise(dot16, 0.5) * 0.26 + pnoise(dot16, 2.0) * 0.12 + hash12(mod(floor(wp.xz * 16.0), 4096.0)) * 0.20;
            float white = smoothstep(1.0 - Weather.y - 0.02, 1.0 - Weather.y + 0.02, lie) * cover;
            float light = clamp(0.30 + 0.70 * Weather.z, 0.0, 1.0);
            float grain = hash12(mod(floor(wp.xz * 16.0), 4096.0) + 31.0);
            vec3 snow = vec3(0.90, 0.94, 0.99) * light * (0.90 + 0.10 * grain) * (0.82 + 0.40 * clamp(luma(c) * 1.6, 0.0, 0.5));
            c = mix(c, snow, white * 0.95);
        } else if (cover > 0.0) {
            // Embers: the ground cracks open here and there and glows from below.
            float hot = pnoise(wp.xz, 0.125) * 0.68 + pnoise(wp.xz, 0.5) * 0.32;
            float here = smoothstep(1.0 - Weather.y, 1.0 - Weather.y + 0.10, hot) * cover;
            if (here > 0.0) {
                vec2 bend = vec2(pnoise(wp.xz, 1.0), pnoise(wp.zx + 9.0, 1.0)) * 0.7;
                float e = cracks(wp.xz + bend, 0.5);
                float breath = 0.75 + 0.35 * sin(CamFract.w * 1.3 + hot * 21.0);
                float line = (1.0 - smoothstep(0.02, 0.10 + 0.05 * here, e)) * here;
                float glow = exp(-e * 7.0) * here;
                c = mix(c, c * vec3(0.20, 0.13, 0.11), here * 0.85);
                c += vec3(1.00, 0.30, 0.03) * glow * 0.55 * breath;
                c = mix(c, mix(vec3(1.0, 0.36, 0.03), vec3(1.0, 0.80, 0.30), smoothstep(0.35, 1.0, line)), line * breath);
            }
        }
    }

    // ---------------------------------------------------------------- Haze: colour in the distance
    if (Haze.x > 0.0) {
        float far = sky ? 0.0 : 1.0 - exp(-pow(max(dist - Haze.y, 0.0) / Haze.z, 1.25));
        // Under the horizon there is no ground any more, only haze.
        if (sky) {
            far = smoothstep(0.015, -0.03, viewDir.y);
        }
        c = mix(c, mix(HazeNear.rgb, HazeFar.rgb, far), far * Haze.x);
    }

    // ---------------------------------------------------------------- Mist: thick near its floor, thin above
    if (Mist.x > 0.0) {
        vec3 dir = sky ? viewDir : rel / max(dist, 1.0e-3);
        float len = sky ? 260.0 : dist;
        // How much mist lies along the way, worked out exactly for a density that falls with height.
        float start = exp(clamp(Mist.y / Mist.z, -6.0, 3.0));
        float rise = dir.y * len / Mist.z;
        float through = abs(rise) < 1.0e-3 ? 1.0 : (1.0 - exp(-clamp(rise, -8.0, 60.0))) / rise;
        float depth = Mist.x * 2.4 * start * len * through;
        // Wisps that drift with the wind, at two distances along the way.
        vec3 there = rel + CamFract.xyz, half1 = CamFract.xyz + dir * min(len, 22.0);
        vec2 wind = vec2(CamFract.w * 0.55, CamFract.w * 0.22);
        float w1 = pnoise(half1.xz + wind + half1.y * 0.7, 0.125), w2 = pnoise((sky ? half1 : there).xz - wind * 0.6 + there.y * 0.5, 0.25);
        depth *= 1.0 + Mist.w * ((w1 + w2) - 1.0) * 1.3;
        float f = 1.0 - exp(-max(depth, 0.0));
        float lit = pow(max(dot(dir, Sun.xyz), 0.0), 7.0) * MistColor.a;
        vec3 tone = MistColor.rgb * (0.90 + 0.16 * w1) + vec3(1.0, 0.90, 0.80) * lit * 0.40;
        c = mix(c, tone, f * (sky ? 0.92 : 0.98));
    }

    // ---------------------------------------------------------------- Cyberspace
    float spread = sky ? step(180.0, Cyber2.x) : 1.0 - smoothstep(Cyber2.x - 0.5, Cyber2.x, dist);
    if (Cyber.x > 0.0 && spread > 0.0) {
        vec3 lineCol = CyberColor.rgb;
        vec3 o;
        if (sky) {
            // A dome of glowing grid lines over a dark sky.
            vec3 dir = viewDir;
            float az = atan(dir.z, dir.x) / 6.2831853;
            float el = asin(clamp(dir.y, -1.0, 1.0)) / 1.5707963;
            float gx = abs(fract(az * 24.0) - 0.5);
            float gy = abs(fract(el * 9.0) - 0.5);
            float wx = fwidth(az * 24.0), wy = fwidth(el * 9.0);
            float grid = max(1.0 - smoothstep(0.0, wx * 1.5, 0.5 - gx), 1.0 - smoothstep(0.0, wy * 1.5, 0.5 - gy));
            float horizon = exp(-abs(dir.y) * 9.0);
            vec3 base = mix(vec3(0.015, 0.01, 0.04), lineCol * 0.18, horizon * 0.8 + max(0.0, dir.y) * 0.15);
            o = base + lineCol * grid * Cyber.z * (0.35 + 0.65 * (1.0 - abs(dir.y)));
            o += lineCol * horizon * 0.25;
        } else {
            vec3 wp = rel + CamFract.xyz;
            vec3 an = abs(n);
            vec3 f = abs(fract(wp) - 0.5);       // 0.5 at block edges, 0 at block middles
            vec3 fw = fwidth(wp) * 0.75 + vec3(Cyber.y);
            vec3 e = smoothstep(0.5 - fw * 1.5, 0.5 - fw * 0.2, f);
            // Edges along the two axes that lie in the surface.
            float edge;
            if (an.y >= an.x && an.y >= an.z) {
                edge = max(e.x, e.z);
            } else if (an.x >= an.z) {
                edge = max(e.y, e.z);
            } else {
                edge = max(e.x, e.y);
            }
            // Outlines where depth jumps (the shapes of plants, mobs and players).
            vec2 px = 1.0 / vec2(textureSize(DepthSampler, 0));
            float dl = length(rebuild(uv + vec2(px.x, 0.0), texture(DepthSampler, uv + vec2(px.x, 0.0)).r));
            float dr = length(rebuild(uv - vec2(px.x, 0.0), texture(DepthSampler, uv - vec2(px.x, 0.0)).r));
            float du = length(rebuild(uv + vec2(0.0, px.y), texture(DepthSampler, uv + vec2(0.0, px.y)).r));
            float dd = length(rebuild(uv - vec2(0.0, px.y), texture(DepthSampler, uv - vec2(0.0, px.y)).r));
            float jump = max(abs(dl + dr - 2.0 * dist), abs(du + dd - 2.0 * dist)) / max(dist, 1.0);
            float outline = smoothstep(0.02, 0.08, jump) * 0.55;
            // Fade block edges where a block is only a few pixels across (no shimmering band at the horizon).
            float tiny = 1.0 - smoothstep(0.12, 0.35, max(max(fw.x, fw.y), fw.z) - Cyber.y);
            float lines = max(edge * tiny * (an.y > 0.9 ? 1.0 : 0.62), outline);
            float fog = 1.0 - smoothstep(40.0, 140.0, dist);
            float l = luma(c);
            vec3 base = mix(vec3(0.02, 0.015, 0.05), lineCol * 0.25, 0.25 + 0.4 * l) * (1.0 - Cyber.w * 0.6);
            vec3 glow = mix(lineCol, vec3(1.0), 0.45 * lines * lines) * (0.40 + 0.75 * CyberColor.a) * lines * fog;
            o = base + glow + lineCol * l * 0.08;
            if (Cyber2.y > 0.0 && an.y > 0.9) {
                // Circuits run through the ground, with light travelling along them.
                vec2 wire = circuit(wp.xz, CamFract.w);
                o += mix(lineCol, vec3(1.0), 0.3) * wire.x * 0.75 * Cyber2.y * (1.0 - smoothstep(10.0, 26.0, dist));
            }
            // The edge of the new world as it spreads.
            o += lineCol * 1.6 * exp(-pow((dist - Cyber2.x + 0.9) * 1.6, 2.0));
            // Close to the camera (your hand) keep a hint of the real colours.
            o = mix(c, o, smoothstep(0.4, 1.4, dist));
        }
        c = mix(c, o, Cyber.x * spread);
    }

    // ---------------------------------------------------------------- Chroma
    if (Chroma.x > 0.0) {
        float keep = 0.0;
        if (!sky) {
            keep = 1.0 - smoothstep(1.2, 2.2, dist); // your hand and what is right in front of you
            // The edge crumbles in small square pieces, like the blocks' own pixels.
            vec3 at = floor((rel + CamFract.xyz) * 16.0 - n * 0.5);
            float bits = pnoise(at.xz / 16.0 + at.y * 0.09, 0.5) * 0.55 + pnoise(at.xz / 16.0 + at.y * 0.13, 2.0) * 0.25 + hash12(mod(at.xz + at.y * 7.0, 4096.0)) * 0.20;
            int count = int(Chroma.w);
            for (int i = 0; i < 8; i++) {
                if (i >= count) {
                    break;
                }
                float r = Trail[i].w;
                if (r > 0.01) {
                    float reach = length(rel - Trail[i].xyz) / r;
                    keep = max(keep, step(reach + (bits - 0.5) * 0.55, 0.80));
                }
            }
        }
        float l = luma(c);
        vec3 grey = mix(vec3(l), vec3(l) * vec3(0.95, 0.92, 1.10), Chroma.z);
        // Slightly brighter colour where it blooms, so it reads as colour coming back.
        vec3 bloom = mix(vec3(l), c, 1.12);
        c = mix(grey, clamp(bloom, 0.0, 1.0), max(keep, 1.0 - Chroma.x));
    }

    // ---------------------------------------------------------------- Cute World pastel light
    if (Pastel.a > 0.0) {
        vec3 soft = c * 0.78 + Pastel.rgb * 0.30 + vec3(0.05);
        soft = mix(vec3(luma(soft)), soft, 0.85);
        c = mix(c, soft, Pastel.a);
    }

    fragColor = vec4(c, 1.0);
}
