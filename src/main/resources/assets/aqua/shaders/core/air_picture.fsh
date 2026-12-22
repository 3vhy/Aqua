#version 330

// Aqua Client - a picture (premultiplied, first row at the bottom) standing in the world, averaged
// when it is far away so small text and icons stay clean.
layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
    mat4 TextureMat;
};

uniform sampler2D Sampler0;

in vec4 tint;
in vec2 uv;
flat in vec2 size;
flat in float radius;
flat in int flags;
flat in vec3 params;

out vec4 fragColor;

void main() {
    vec2 t = vec2(uv.x, 1.0 - uv.y);
    vec2 dx = dFdx(t), dy = dFdy(t);
    vec2 texels = vec2(textureSize(Sampler0, 0));
    float cover = max(length(dx * texels), length(dy * texels));
    int n = cover < 1.15 ? 1 : (cover < 2.4 ? 2 : (cover < 4.5 ? 3 : 4));
    vec4 sum = vec4(0.0);
    for (int i = 0; i < n; i++) {
        for (int j = 0; j < n; j++) {
            vec2 o = (vec2(float(i), float(j)) + 0.5) / float(n) - 0.5;
            sum += textureLod(Sampler0, clamp(t + dx * o.x + dy * o.y, vec2(0.0), vec2(1.0)), 0.0);
        }
    }
    sum /= float(n * n);
    vec4 c = vec4(sum.rgb * tint.rgb, sum.a) * tint.a;
    if (c.a <= 0.003) {
        discard;
    }
    fragColor = c * ColorModulator;
}
