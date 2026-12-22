#version 330

// Aqua Client - lit 3D cosmetics (vertex stage)
layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
    mat4 TextureMat;
};
layout(std140) uniform Projection {
    mat4 ProjMat;
};
layout(std140) uniform Lighting {
    vec3 Light0_Direction;
    vec3 Light1_Direction;
};

in vec3 Position;
in vec4 Color;
in vec2 UV0;     // metal, gloss
in ivec2 UV1;    // emissive, rim (0..255)
in ivec2 UV2;    // world light (0..255), unused
in vec3 Normal;

out vec4 vertexColor;
out vec3 viewPos;
out vec3 viewNormal;
out vec4 material;
out float worldLight;
flat out vec3 lightA;
flat out vec3 lightB;
flat out vec3 upDir;
flat out float ortho;

void main() {
    vec4 vp = ModelViewMat * vec4(Position, 1.0);
    gl_Position = ProjMat * vp;
    mat3 mv = mat3(ModelViewMat);
    viewPos = vp.xyz;
    viewNormal = mv * Normal;
    vertexColor = Color;
    material = vec4(UV0, vec2(UV1) / 255.0);
    worldLight = float(UV2.x) / 255.0;
    // The game's two lights are given in the same space as the normals.
    lightA = normalize(mv * Light0_Direction);
    lightB = normalize(mv * Light1_Direction);
    upDir = normalize(lightA + lightB);
    ortho = ProjMat[3][3] > 0.5 ? 1.0 : 0.0;
}
