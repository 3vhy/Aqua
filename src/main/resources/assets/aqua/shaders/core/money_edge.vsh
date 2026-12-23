#version 330

// Aqua Client - the frame of light around the screen when money arrives (vertex stage)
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
in vec4 Color;   // alpha: strength
in vec2 UV0;     // position on the screen in screen heights, from the top left
in ivec2 UV1;    // look, aspect ratio * 1000
in ivec2 UV2;    // seconds * 100, growth * 1000
in vec3 Normal;  // x: seed

out vec4 vertexColor;
out vec2 pos;
flat out int look;
flat out vec4 info; // aspect, seconds, growth, seed

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    vertexColor = Color;
    pos = UV0;
    look = UV1.x;
    info = vec4(float(UV1.y) / 1000.0, float(UV2.x) / 100.0, float(UV2.y) / 1000.0, Normal.x);
}
