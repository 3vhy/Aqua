#version 330

// Aqua Client - a window standing in the world (vertex stage)
layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
    mat4 TextureMat;
};
layout(std140) uniform Projection {
    mat4 ProjMat;
};

in vec3 Position;
in vec4 Color;   // glass tint; alpha = how strongly it covers the blur
in vec2 UV0;     // position on the picture, (0, 0) = top left
in ivec2 UV1;    // size in units
in ivec2 UV2;    // corner radius * 8, flags: 1 = seen from behind, 2 = no blur available
in vec3 Normal;  // x: opacity, y: extra light on the rim, z: glass strength (0 = picture only)

out vec4 tint;
out vec2 uv;
flat out vec2 size;
flat out float radius;
flat out int flags;
flat out vec3 params;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    tint = Color;
    uv = UV0;
    size = vec2(UV1);
    radius = float(UV2.x) / 8.0;
    flags = UV2.y;
    params = Normal;
}
