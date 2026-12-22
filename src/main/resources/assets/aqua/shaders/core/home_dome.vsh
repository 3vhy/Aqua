#version 330

// Aqua Client - the surroundings of the VR home (vertex stage): a box round the camera
layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
    mat4 TextureMat;
};
layout(std140) uniform Projection {
    mat4 ProjMat;
};

in vec3 Position; // relative to the camera
in vec4 Color;    // r: how far it has opened, a: opacity
in vec2 UV0;      // camera position on the floor, in blocks from the middle of the home
in ivec2 UV1;     // x: camera height over the floor * 1000, y: which place
in ivec2 UV2;     // x: time in 1/20 s
in vec3 Normal;   // x, z: heading of the home

out vec3 ray;
flat out vec4 state;
flat out vec2 stand;
flat out float height;
flat out int place;
flat out float time;
flat out vec2 heading;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    ray = Position;
    state = Color;
    stand = UV0;
    height = float(UV1.x) / 1000.0;
    place = UV1.y;
    time = float(UV2.x) / 20.0;
    heading = normalize(Normal.xz + vec2(0.0, 1.0e-5));
}
