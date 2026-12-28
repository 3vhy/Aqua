#version 330

// Aqua Client - Bokeh: a lens focused on what you look at. Each pixel's distance decides how far its light
// spreads, and small bright spots open into soft discs with a slightly brighter rim.
uniform sampler2D InSampler;
uniform sampler2D DepthSampler;

layout(std140) uniform AquaBokeh {
    vec4 Lens;  // x: focus distance, y: blur radius in pixels at 1080p, z: highlights, w: sharp range around the focus
    vec4 Proj;  // x, y: turn depth into distance, z: how many samples, 0..1
};

in vec2 texCoord;
out vec4 fragColor;

float dist(vec2 uv) {
    return Proj.y / (textureLod(DepthSampler, uv, 0.0).r * 2.0 - 1.0 + Proj.x);
}

// How far light from this distance spreads, 0..1; negative in front of the focus.
float spread(float d) {
    float f = Lens.x, r = f * Lens.w + 0.6;
    float away = d - f;
    float s = max(0.0, abs(away) - r) / (away > 0.0 ? f * 1.1 + 3.0 : f * 0.9);
    s = 1.0 - exp(-s * 2.2);
    return away > 0.0 ? s : -s * 0.7;
}

void main() {
    vec3 c = texture(InSampler, texCoord).rgb;
    vec2 dims = vec2(textureSize(InSampler, 0));
    float own = spread(dist(texCoord));
    float most = Lens.y * dims.y / 1080.0;
    // Sharp places only look for blurred light in front of them, which takes few samples; wide discs take more.
    float wide = max(abs(own), 0.7);
    int taps = int(mix(20.0, 64.0, smoothstep(0.05, 0.75, abs(own))) * Proj.z);
    vec3 sum = vec3(0.0);
    float weight = 0.0;
    vec2 ray = vec2(1.0, 0.0);
    for (int i = 0; i < taps; i++) {
        ray = mat2(-0.737369, 0.67549, -0.67549, -0.737369) * ray;
        float at = sqrt((float(i) + 0.5) / float(taps)) * wide;
        vec2 uv = texCoord + ray * at * most / dims;
        if (uv.x < 0.0 || uv.y < 0.0 || uv.x > 1.0 || uv.y > 1.0) {
            continue;
        }
        float s = spread(dist(uv));
        // Light from behind may not cover something sharper in front of it.
        float reach = s > own + 0.02 ? min(abs(s), abs(own)) : abs(s);
        if (own <= 0.0 && s > 0.0) {
            reach = own < -0.02 ? abs(own) : 0.0;
        }
        float in_ = smoothstep(-1.5, 0.5, (reach - at) * most);
        if (in_ <= 0.0) {
            continue;
        }
        vec3 tap = textureLod(InSampler, uv, 0.0).rgb;
        float bright = max(tap.r, max(tap.g, tap.b)), pale = min(tap.r, min(tap.g, tap.b));
        // Petals, lamps, snow and stars shine; a plain blue sky does not.
        float shine = smoothstep(0.62, 1.0, bright) * smoothstep(0.30, 0.85, pale);
        float rim = 1.0 + 0.55 * smoothstep(0.72, 1.0, at / max(reach, 0.01));
        float g = in_ * (1.0 + Lens.z * shine * 14.0 * rim) / (0.35 + abs(s));
        sum += tap * g;
        weight += g;
    }
    if (weight > 0.0) {
        float k = smoothstep(0.0, 1.5, abs(own) * most);
        vec3 soft = sum / weight;
        c = mix(c, soft, own < 0.0 || k > 0.0 ? k : 0.0);
    }
    fragColor = vec4(c, 1.0);
}
