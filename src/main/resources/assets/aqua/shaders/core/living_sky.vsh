#version 330

// Aqua Client - the living skies (vertex stage): a box round the camera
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
in vec4 Color;    // r: turn round the colour wheel, g: strength of colour, b: brightness, a: opacity
in vec2 UV0;      // x: time in seconds, y: which sky
in vec3 Normal;

out vec3 ray;
flat out vec4 look;
flat out float time;
flat out int kind;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    ray = Position;
    look = Color;
    time = UV0.x;
    kind = int(UV0.y + 0.5);
}
