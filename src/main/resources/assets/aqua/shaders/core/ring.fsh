#version 330

// Aqua Client - anti-aliased ellipse ring (the orbit ring of the menu) with optional soft glow.
// The front half of the ellipse (towards the viewer, +y) is drawn at full strength and the back
// half fades, which sells the tilt. Colour comes from the vertices (an accent gradient).
layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
    mat4 TextureMat;
};

in vec4 vertexColor;
in vec2 localPos;
flat in vec4 rectParams;   // x, y: radii; z: line width
flat in vec2 extraParams;  // x: glow softness (0 = crisp line); y: back-half strength * 127

out vec4 fragColor;

void main() {
    vec2 r = max(rectParams.xy, vec2(0.001));
    float width = rectParams.z;
    float soft = extraParams.x;
    float back = extraParams.y / 127.0;

    // Distance to the ellipse, first order: f / |grad f| with f = |p / r| - 1.
    vec2 q = localPos / r;
    float k = max(length(q), 1.0e-4);
    vec2 grad = localPos / (r * r) / k;
    float d = (k - 1.0) / max(length(grad), 1.0e-4);
    float dist = abs(d) - width * 0.5;

    float alpha;
    if (soft > 0.0) {
        float t = clamp(dist / soft, 0.0, 1.0);
        alpha = (1.0 - t) * (1.0 - t);
    } else {
        float aa = max(length(vec2(dFdx(dist), dFdy(dist))), 1.0e-4);
        alpha = clamp(0.5 - dist / aa, 0.0, 1.0);
    }
    float depth = mix(back, 1.0, smoothstep(-0.85, 0.85, q.y / k));
    vec4 color = vertexColor;
    color.a *= alpha * depth;
    if (color.a <= 0.002) {
        discard;
    }
    fragColor = color * ColorModulator;
}
