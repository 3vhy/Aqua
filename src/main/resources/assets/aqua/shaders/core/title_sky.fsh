#version 330

// Aqua Client - the sky over the title screen's block world: stars, a square moon (or sun) and flat blocky clouds.
#moj_import <aqua:title_scene.glsl>

in vec2 texCoord;
out vec4 fragColor;

vec3 stars(vec3 d) {
    vec3 a = abs(d);
    vec2 p = a.y > max(a.x, a.z) ? d.xz / a.y : a.x > a.z ? vec2(d.y, d.z) / a.x + 7.0 : vec2(d.x, d.y) / a.z + 19.0;
    vec3 sum = vec3(0.0);
    for (int k = 0; k < 2; k++) {
        float scale = k == 0 ? 34.0 : 71.0;
        vec2 g = p * scale + float(k) * 31.0, i = floor(g), f = fract(g) - 0.5;
        float h = hash21(i);
        vec2 at = (vec2(hash21(i + 3.1), hash21(i + 7.7)) - 0.5) * 0.7;
        float size = (k == 0 ? 0.030 : 0.042) * (0.6 + 0.9 * hash21(i + 1.3));
        vec2 q = abs(f - at);
        float s = 1.0 - smoothstep(size, size + 0.035, max(q.x, q.y));
        float twinkle = 0.72 + 0.28 * sin(TIME * (0.7 + 1.9 * hash21(i + 5.5)) + h * 60.0);
        vec3 tone = mix(vec3(0.78, 0.84, 1.0), vec3(1.0, 0.92, 0.96), hash21(i + 9.0));
        sum += tone * s * twinkle * step(k == 0 ? 0.80 : 0.74, h) * (0.35 + 0.75 * hash21(i + 2.2));
    }
    return sum;
}

bool cloud(vec2 cell) {
    return valueNoise(cell * 0.21) + 0.34 * valueNoise(cell * 0.62 + 9.0) > 0.86;
}

void main() {
    vec2 s = texCoord * 2.0 - 1.0;
    vec3 d = normalize(TextureMat[2].xyz + TextureMat[0].xyz * s.x + TextureMat[1].xyz * s.y);
    vec3 c = skyGradient(d);
    float up = smoothstep(0.0, 0.22, d.y);
    c += stars(d) * up * (NIGHT + 0.25 * DUSK);

    // A square moon by night, a square sun by day.
    vec3 m = LIGHT;
    vec3 mx = normalize(cross(vec3(0.0, 1.0, 0.0), m)), my = cross(m, mx);
    float along = dot(d, m);
    vec2 q = vec2(dot(d, mx), dot(d, my)) / max(along, 0.01);
    float size = 0.060;
    if (along > 0.0) {
        float r = length(q);
        vec3 halo = byHour(vec3(1.0, 0.93, 0.72), vec3(1.0, 0.62, 0.34), vec3(0.42, 0.50, 0.95));
        c += halo * (0.20 * exp(-r * 7.0) + 0.16 * exp(-r * 22.0));
        if (max(abs(q.x), abs(q.y)) < size) {
            vec2 cell = floor((q / size * 0.5 + 0.5) * 8.0);
            float rim = max(abs(cell.x - 3.5), abs(cell.y - 3.5));
            vec3 moon = mix(vec3(0.93, 0.95, 1.0), vec3(0.66, 0.71, 0.86), step(0.62, hash21(cell + 4.0))) * (rim > 3.0 ? 0.90 : 1.0);
            // A narrow shadow makes it a waning moon.
            moon *= cell.x < 2.0 ? 0.30 : 1.0;
            vec3 sun = rim > 3.0 ? vec3(1.0, 0.90, 0.55) : vec3(1.0, 0.98, 0.84);
            c = mix(sun, moon, clamp(NIGHT, 0.0, 1.0));
        }
    }

    // Clouds: cells of twelve blocks, four thick, drifting; the underside is darker than the lit side.
    if (d.y > 0.02) {
        float low = 52.0, thick = 5.0;
        vec2 drift = vec2(TIME * 0.55, TIME * 0.08);
        vec3 lit = byHour(vec3(1.0), vec3(1.0, 0.72, 0.66), vec3(0.235, 0.25, 0.44));
        vec3 dark = byHour(vec3(0.80, 0.86, 0.95), vec3(0.62, 0.40, 0.52), vec3(0.135, 0.145, 0.29));
        for (int i = 0; i <= 5; i++) {
            float h = low + thick * float(i) / 5.0;
            vec2 at = d.xz * (h / d.y) + drift;
            if (cloud(floor(at / 12.0))) {
                float far = length(d.xz * (h / d.y));
                float fade = 1.0 - smoothstep(190.0, 420.0, far);
                c = mix(c, i == 0 ? dark : mix(dark, lit, 0.45 + 0.11 * float(i)), 0.80 * fade);
                break;
            }
        }
    }
    fragColor = vec4(c, 1.0);
}
