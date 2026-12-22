#version 330

// Aqua Client - a window standing in the world: its picture (premultiplied) over frosted glass that
// shows the blurred world behind it, cut to rounded corners, with a rim that catches the light.
layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
    mat4 TextureMat;
};

uniform sampler2D Sampler0; // the picture; its first row is the bottom
uniform sampler2D Sampler1; // the blurred world, half the size of the screen

in vec4 tint;
in vec2 uv;
flat in vec2 size;
flat in float radius;
flat in int flags;
flat in vec3 params;

out vec4 fragColor;

float sdRoundBox(vec2 p, vec2 b, float r) {
    vec2 q = abs(p) - b + r;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

float hash(vec2 p) {
    return fract(sin(dot(p, vec2(12.9898, 78.233))) * 43758.5453);
}

// From far away one screen pixel covers many texels: average a grid of them, so text stays readable
// and nothing shimmers. Up close this is a single sample.
vec4 picture(vec2 at) {
    vec2 t = vec2(at.x, 1.0 - at.y);
    vec2 dx = dFdx(t), dy = dFdy(t);
    vec2 texels = vec2(textureSize(Sampler0, 0));
    float cover = max(length(dx * texels), length(dy * texels));
    int n = cover < 1.15 ? 1 : (cover < 2.4 ? 2 : (cover < 4.5 ? 3 : 4));
    if (n == 1) {
        return textureLod(Sampler0, t, 0.0);
    }
    vec4 sum = vec4(0.0);
    for (int i = 0; i < n; i++) {
        for (int j = 0; j < n; j++) {
            vec2 o = (vec2(float(i), float(j)) + 0.5) / float(n) - 0.5;
            sum += textureLod(Sampler0, clamp(t + dx * o.x + dy * o.y, vec2(0.0), vec2(1.0)), 0.0);
        }
    }
    return sum / float(n * n);
}

void main() {
    vec2 p = (uv - 0.5) * size;
    float d = sdRoundBox(p, size * 0.5, radius);
    vec2 slope = vec2(dFdx(d), dFdy(d));
    float aa = max(length(slope), 1.0e-4);
    float shape = clamp(0.5 - d / aa, 0.0, 1.0);
    float opacity = clamp(params.x, 0.0, 1.0);
    if (shape * opacity <= 0.003) {
        discard;
    }
    bool behind = (flags & 1) != 0;
    bool plain = (flags & 2) != 0;
    float glass = clamp(params.z, 0.0, 1.0);
    vec4 pic = behind ? vec4(0.0) : picture(uv);

    vec3 color = pic.rgb;
    float alpha = pic.a;
    if (glass > 0.0) {
        vec2 outward = slope / aa; // on the screen
        float bezel = 16.0;
        float edge = pow(clamp(1.0 + d / bezel, 0.0, 1.0), 2.2);
        vec3 back;
        if (plain) {
            back = tint.rgb;
        } else {
            vec2 screen = vec2(textureSize(Sampler1, 0)) * 2.0;
            vec2 at = clamp((gl_FragCoord.xy - outward * edge * min(28.0, 9.0 / aa)) / screen, vec2(0.002), vec2(0.998));
            vec3 world = texture(Sampler1, at).rgb;
            float l = dot(world, vec3(0.2126, 0.7152, 0.0722));
            world = mix(vec3(l), world, 1.25);
            // Bright sky or snow behind must not wash out light text.
            world *= 1.0 - 0.45 * smoothstep(0.35, 1.0, l);
            back = mix(world, tint.rgb, tint.a);
        }
        // A soft light from above over the whole pane.
        back += (1.0 - uv.y) * 0.035;
        if (behind) {
            back *= 0.82;
        }
        float cover = plain ? max(tint.a, 0.9) : 1.0;
        color += back * cover * (1.0 - alpha) * glass;
        alpha += cover * (1.0 - alpha) * glass;
        // The rim: a bright hairline that is strongest at the top left and bottom right.
        float px = -d / aa;
        vec2 dir = normalize(p / max(size, vec2(1.0)) + vec2(1.0e-5));
        float key = pow(clamp(dot(dir, normalize(vec2(-0.45, -0.9))) * 0.5 + 0.5, 0.0, 1.0), 2.0);
        float back2 = pow(clamp(dot(dir, normalize(vec2(0.45, 0.9))) * 0.5 + 0.5, 0.0, 1.0), 4.0) * 0.55;
        float wide = max(1.6, 1.4 / aa);
        float line = smoothstep(0.0, 0.7, px) * (1.0 - smoothstep(wide * 0.55, wide, px));
        color += line * (0.10 + 0.50 * (key + back2) + 0.45 * params.y) * glass;
        color += edge * edge * (0.05 * (key + back2) + 0.05 * params.y) * glass;
    }
    color += (hash(gl_FragCoord.xy) - 0.5) / 255.0 * alpha;
    float a = shape * opacity;
    fragColor = vec4(clamp(color, vec3(0.0), vec3(1.0)) * a, alpha * a) * ColorModulator;
}
