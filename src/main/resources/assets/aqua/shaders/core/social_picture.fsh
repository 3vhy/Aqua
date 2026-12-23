#version 330

// Aqua Client - a picture with rounded corners (vertex stage: core/rounded)
layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
    mat4 TextureMat;
};

uniform sampler2D Sampler0;

in vec4 vertexColor;
in vec2 localPos;
flat in vec4 rectParams;   // half size, radius, crop (0..1 of the longer side)
flat in vec3 extraParams;  // x: 64 = region of the texture given by the colour, z: > 0 crop sides, < 0 crop top and bottom; |z| < 0.7 = flip

out vec4 fragColor;

void main() {
    vec2 halfSize = rectParams.xy;
    float radius = min(rectParams.z, min(halfSize.x, halfSize.y));
    vec2 q = abs(localPos) - halfSize + radius;
    float d = length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - radius;
    float aa = max(length(vec2(dFdx(d), dFdy(d))), 1.0e-4);
    float alpha = clamp(0.5 - d / aa, 0.0, 1.0);
    if (alpha <= 0.002) {
        discard;
    }
    vec2 uv = clamp(localPos / (halfSize * 2.0) + 0.5, 0.0, 1.0);
    vec4 c;
    if (extraParams.x > 32.0) {
        // A square region: colour = (u, v, size) in 1/255 of the texture's 64ths.
        vec3 region = floor(vertexColor.rgb * 255.0 + 0.5) / 64.0;
        ivec2 size = textureSize(Sampler0, 0);
        c = texelFetch(Sampler0, ivec2((region.xy + uv * region.z * 0.9999) * vec2(size.x)), 0);
        if (vertexColor.r * 255.0 > 32.0 && c.a < 0.1) {
            discard;
        }
        fragColor = vec4(c.rgb, c.a * vertexColor.a * alpha) * ColorModulator;
        return;
    }
    float crop = clamp(rectParams.w / 1000.0, 0.0, 1.0);
    vec2 keep = extraParams.z > 0.0 ? vec2(1.0 - crop, 1.0) : vec2(1.0, 1.0 - crop);
    uv = (uv - 0.5) * keep + 0.5;
    if (abs(extraParams.z) < 0.7) {
        uv.y = 1.0 - uv.y;
    }
    c = texture(Sampler0, uv);
    fragColor = vec4(c.rgb * vertexColor.rgb, vertexColor.a * alpha) * ColorModulator;
}
