#version 330

// Aqua Client - the blocks of the title screen's world (vertex stage).
#moj_import <aqua:title_scene.glsl>

in vec3 Position;
in vec4 Color;   // tint, a: shade in corners
in vec2 UV0;     // block atlas, or the corner of a speck
in ivec2 UV2;    // x: kind + 16 * sway or size, y: lamp light (0..127) + 128 when the moon reaches it
in vec3 Normal;

out vec4 tint;
out vec2 uv;
out vec3 world;
out vec3 normal;
out vec2 light;  // lamp, moon
flat out int kind;

const int SWAY = 1, LEAF = 2, WATER = 3, GLOW = 4, DRIFT = 5, FLY = 7;

void main() {
    kind = UV2.x & 15;
    int extra = UV2.x >> 4;
    vec3 p = Position;
    float seed = float(UV2.y & 127) / 127.0;
    light = vec2(seed, float(UV2.y >> 7));
    float speck = kind == DRIFT || kind == FLY || (kind == GLOW && extra > 0) ? float(extra) : 0.0;
    if (kind == SWAY && extra > 0) {
        p.xz += vec2(sin(TIME * 1.3 + p.x * 0.7 + p.z * 0.4), cos(TIME * 1.1 + p.z * 0.6)) * 0.055;
    } else if (kind == LEAF) {
        p += vec3(sin(TIME * 0.9 + p.y + p.z * 0.5), sin(TIME * 0.7 + p.x * 0.6), cos(TIME * 0.8 + p.x * 0.5 + p.y)) * 0.022;
    }
    tint = Color;
    if (speck > 0.0) {
        float size = 0.032 * speck;
        if (kind == DRIFT) {
            // Down through a box of twelve blocks, swinging.
            float fall = mix(0.55, 0.95, seed);
            p.y = mod(p.y - TIME * fall, 12.0) - 0.2;
            p.x += sin(TIME * 0.6 + seed * 40.0) * 0.9 + mod(TIME * 0.35, 74.0);
            p.x = mod(p.x + 34.0, 74.0) - 34.0;
            p.z += cos(TIME * 0.5 + seed * 70.0) * 0.7;
        } else if (kind == FLY) {
            p += vec3(sin(TIME * 0.5 + seed * 50.0) * 1.6, sin(TIME * 0.8 + seed * 90.0) * 0.5, cos(TIME * 0.4 + seed * 70.0) * 1.6);
            tint.a = NIGHT * smoothstep(0.1, 0.9, sin(TIME * 1.4 + seed * 80.0) * 0.5 + 0.5);
            size *= step(0.02, tint.a) * 1.2;
        } else {
            tint.rgb *= 0.70 + 0.30 * sin(TIME * 2.2 + seed * 40.0);
        }
        p += normalize(TextureMat[0].xyz) * UV0.x * size + normalize(TextureMat[1].xyz) * UV0.y * size;
    }
    // The land rises out of the mist, nearest first.
    float away = length(Position.xz);
    float up = smoothstep(0.0, 1.0, RISEN * 2.4 - away / 95.0);
    p.y -= (1.0 - up) * (4.0 + away * 0.18);
    world = p;
    uv = UV0;
    normal = Normal;
    gl_Position = ModelViewMat * vec4(p, 1.0);
    if (speck > 0.0) {
        kind = kind + 8;
    }
}
