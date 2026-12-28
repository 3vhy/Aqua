#version 330

// Aqua Client - players and held things of clear glass (vertex stage)
layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
    mat4 TextureMat;
};
layout(std140) uniform Projection {
    mat4 ProjMat;
};

in vec3 Position; // turned with the camera already
in vec4 Color;    // rgb: colour of the glass, a: how much of it
in vec2 UV0;      // 0..1 over the face
in ivec2 UV2;     // the face's size in pixels of a skin, times 16
in vec3 Normal;

out vec3 at;
out vec3 facing;
out vec2 face;
flat out vec2 size;
flat out vec4 tint;

void main() {
    vec4 p = ModelViewMat * vec4(Position, 1.0);
    gl_Position = ProjMat * p;
    at = p.xyz;
    facing = mat3(ModelViewMat) * Normal;
    face = UV0;
    size = vec2(UV2) / 16.0;
    tint = Color;
}
