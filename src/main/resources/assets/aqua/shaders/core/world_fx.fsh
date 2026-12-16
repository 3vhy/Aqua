#version 330

// Aqua Client - world effects that need the depth buffer, in one full-screen pass over the game
// image (before Color Grading and the interface):
//   Glass Ground  - flat ground reflects the world like wet glass (screen-space reflections)
//   Cyberspace    - the world becomes dark glass with glowing block edges and a grid dome for a sky
//   Chroma        - the world turns grey, colour stays around you and where you walked
// Each pixel's position is rebuilt from depth, relative to the camera.
uniform sampler2D InSampler;
uniform sampler2D DepthSampler;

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
        vec3 refl;
        float conf;
        if (found) {
            refl = texture(InSampler, hit.xy).rgb;
            vec2 e = smoothstep(vec2(0.0), vec2(0.08), hit.xy) * smoothstep(vec2(0.0), vec2(0.08), 1.0 - hit.xy);
            conf = e.x * e.y;
        } else {
            // The ray left the picture: reflect the sky in that direction where it is on screen, or the
            // top of the screen (soft, three taps) where it is not.
            vec3 far = project(ray * 4000.0);
            bool inside = far.x > 0.0 && far.x < 1.0 && far.y > 0.0 && far.y < 1.0;
            vec2 skyUv = inside ? far.xy : vec2(clamp(far.x, 0.05, 0.95), 0.97);
            float spread = inside ? 0.01 : 0.12;
            refl = vec3(0.0);
            for (int k = -2; k <= 2; k++) {
                refl += texture(InSampler, clamp(skyUv + vec2(float(k) * spread, 0.0), vec2(0.002), vec2(0.998))).rgb;
            }
            refl *= 0.2;
            float sd = texture(DepthSampler, skyUv).r;
            conf = (sd >= 0.999999 ? 0.85 : 0.3) * (inside ? 1.0 : 0.55);
        }
        float fres = 0.22 + 0.78 * pow(1.0 - max(0.0, dot(-normalize(rel), nn)), 3.0);
        float fade = 1.0 - smoothstep(Glass.z * 0.65, Glass.z, dist);
        float k = Glass.x * conf * fres * fade * (0.45 + 0.55 * Glass.y);
        // Darken the ground a little first, as wet ground is darker.
        c = mix(c, c * 0.62, Glass.x * 0.55 * fade);
        c = mix(c, refl, clamp(k, 0.0, 0.92));
    }

    // ---------------------------------------------------------------- Cyberspace
    if (Cyber.x > 0.0) {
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
            vec3 fw = fwidth(wp) * 1.2 + vec3(Cyber.y);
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
            float outline = smoothstep(0.02, 0.08, jump);
            // Fade block edges where a block is only a few pixels across (no shimmering band at the horizon).
            float tiny = 1.0 - smoothstep(0.12, 0.35, max(max(fw.x, fw.y), fw.z) - Cyber.y);
            float lines = max(edge * tiny, outline);
            float fog = 1.0 - smoothstep(40.0, 140.0, dist);
            float l = luma(c);
            vec3 base = mix(vec3(0.02, 0.015, 0.05), lineCol * 0.25, 0.25 + 0.4 * l) * (1.0 - Cyber.w * 0.6);
            vec3 glow = lineCol * (0.6 + 0.8 * CyberColor.a) * lines * fog;
            o = base + glow + lineCol * l * 0.08;
            // Close to the camera (your hand) keep a hint of the real colours.
            o = mix(c, o, smoothstep(0.4, 1.4, dist));
        }
        c = mix(c, o, Cyber.x);
    }

    // ---------------------------------------------------------------- Chroma
    if (Chroma.x > 0.0) {
        float keep = 0.0;
        if (!sky) {
            keep = 1.0 - smoothstep(1.2, 2.2, dist); // your hand and what is right in front of you
            int count = int(Chroma.w);
            for (int i = 0; i < 8; i++) {
                if (i >= count) {
                    break;
                }
                float r = Trail[i].w;
                if (r > 0.01) {
                    keep = max(keep, 1.0 - smoothstep(r * 0.55, r, length(rel - Trail[i].xyz)));
                }
            }
        }
        float l = luma(c);
        vec3 grey = mix(vec3(l), vec3(l) * vec3(0.94, 0.92, 1.04), Chroma.z);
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
