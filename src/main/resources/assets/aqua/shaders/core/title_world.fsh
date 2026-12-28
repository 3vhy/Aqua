#version 330

// Aqua Client - the blocks of the title screen's world (fragment stage).
#moj_import <aqua:title_scene.glsl>

uniform sampler2D Sampler0;

in vec4 tint;
in vec2 uv;
in vec3 world;
in vec3 normal;
in vec2 light;
flat in int kind;

out vec4 fragColor;

const int SWAY = 1, LEAF = 2, WATER = 3, GLOW = 4, ICE = 6;

vec3 fog(vec3 c, vec3 d, float dist) {
    float f = 1.0 - exp(-pow(dist / 92.0, 2.0));
    return mix(c, mix(horizon(), skyGradient(d), 0.35), clamp(f, 0.0, 0.97));
}

void main() {
    vec3 ray = world - EYE;
    float dist = length(ray);
    vec3 d = ray / dist;
    if (kind >= 8) {
        // Petals, flakes, fireflies and lights.
        vec3 c = tint.rgb;
        if (kind == 8 + 5) {
            c *= byHour(vec3(0.95), vec3(0.95, 0.75, 0.75), vec3(0.42, 0.45, 0.66));
        } else {
            c *= 1.0 + 0.4 * tint.a;
        }
        fragColor = vec4(kind == 8 + 5 ? fog(c, d, dist) : c, 1.0);
        return;
    }
    vec4 tex = texture(Sampler0, uv);
    vec3 n = normalize(normal);
    vec3 ambient = byHour(vec3(0.52, 0.58, 0.70), vec3(0.42, 0.33, 0.46), vec3(0.115, 0.130, 0.260));
    vec3 beam = byHour(vec3(0.72, 0.66, 0.52), vec3(0.95, 0.50, 0.30), vec3(0.230, 0.285, 0.560));
    vec3 lamp = vec3(1.0, 0.60, 0.26) * light.x * 1.25 * (0.35 + 0.65 * NIGHT + 0.3 * DUSK);
    if (kind == WATER || kind == ICE) {
        // Ripples in steps of a sixteenth of a block, like the game's own textures.
        vec2 g = floor(world.xz * 16.0) / 16.0;
        float a = sin(g.x * 1.9 + TIME * 0.9) + sin(g.y * 2.6 - TIME * 0.7) + sin((g.x + g.y) * 3.7 + TIME * 1.3) * 0.6;
        float b = cos(g.x * 2.3 - TIME * 0.8) + cos(g.y * 1.7 + TIME * 0.6) + cos((g.x - g.y) * 3.1 - TIME * 1.1) * 0.6;
        float wave = kind == ICE ? 0.004 : 0.026;
        vec3 w = normalize(vec3(a * wave, 1.0, b * wave));
        vec3 r = reflect(d, w);
        r.y = abs(r.y) + 0.02;
        float fresnel = 0.06 + 0.94 * pow(1.0 - max(dot(-d, w), 0.0), 4.0);
        vec3 deep = byHour(vec3(0.16, 0.40, 0.72), vec3(0.24, 0.20, 0.46), vec3(0.052, 0.085, 0.300));
        deep *= 0.92 + 0.10 * hash21(g * 3.0 + floor(TIME * 2.0) * 0.13);
        if (kind == ICE) {
            deep = mix(deep, tex.rgb * (ambient * 1.5 + beam * 0.8 * light.y), 0.75);
        }
        vec3 c = mix(deep, skyGradient(normalize(r)), clamp(fresnel * (kind == ICE ? 0.7 : 0.9), 0.0, 1.0));
        float glint = pow(max(dot(normalize(r), LIGHT), 0.0), kind == ICE ? 60.0 : 130.0);
        c += beam * glint * 2.4 * light.y + lamp * 0.35;
        fragColor = vec4(fog(c, d, dist), 1.0);
        return;
    }
    if (tex.a < 0.5) {
        discard;
    }
    vec3 albedo = tex.rgb * tint.rgb;
    float facing = max(dot(n, LIGHT), 0.0);
    if (kind == SWAY) {
        facing = 0.62;
    } else if (kind == LEAF) {
        // Light shines through leaves.
        facing = 0.35 + 0.65 * abs(dot(n, LIGHT));
    }
    float dome = 0.72 + 0.28 * n.y + 0.10 * abs(n.x);
    vec3 c = albedo * (ambient * dome * tint.a + beam * facing * light.y * (0.55 + 0.45 * tint.a) + lamp * tint.a);
    if (kind == GLOW) {
        c = tex.rgb * mix(vec3(1.0), vec3(1.25, 1.05, 0.8), NIGHT);
    }
    fragColor = vec4(fog(c, d, dist), 1.0);
}
