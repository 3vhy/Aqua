#version 330

// Aqua Client - still 3D models kept on the graphics card (vertex stage).
// DynamicTransforms is used for: ModelViewMat = model to view, TextureMat = world to view (for the
// lights), ModelOffset = (world light, enchantment glint, time), ColorModulator = tint and opacity.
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
in vec2 UV0;     // normal, octahedral
in ivec2 UV1;    // rim, occlusion (0..255)
in ivec2 UV2;    // pattern size (x100), pattern
in vec3 Normal;  // metal, gloss, emissive (0..1)

out vec4 vertexColor;
out vec3 viewPos;
out vec3 viewNormal;
out vec3 modelPos;
out vec3 modelNormal;
out vec4 material;
out float occlusion;
flat out float patternScale;
flat out int pattern;
flat out vec3 lightA;
flat out vec3 lightB;
flat out vec3 upDir;
flat out float ortho;

vec3 fromOct(vec2 e) {
    vec3 v = vec3(e, 1.0 - abs(e.x) - abs(e.y));
    if (v.z < 0.0) {
        v.xy = (1.0 - abs(v.yx)) * vec2(v.x >= 0.0 ? 1.0 : -1.0, v.y >= 0.0 ? 1.0 : -1.0);
    }
    return normalize(v);
}

void main() {
    vec4 vp = ModelViewMat * vec4(Position, 1.0);
    gl_Position = ProjMat * vp;
    viewPos = vp.xyz;
    modelPos = Position;
    modelNormal = fromOct(UV0);
    mat3 m = mat3(ModelViewMat);
    // Cofactors: right for uneven scaling and mirroring too.
    viewNormal = normalize(mat3(cross(m[1], m[2]), cross(m[2], m[0]), cross(m[0], m[1])) * modelNormal);
    vertexColor = Color;
    material = vec4(Normal, float(UV1.x) / 255.0);
    occlusion = float(UV1.y) / 255.0;
    patternScale = max(float(UV2.x) / 100.0, 0.05);
    pattern = UV2.y;
    mat3 world = mat3(TextureMat);
    lightA = normalize(world * Light0_Direction);
    lightB = normalize(world * Light1_Direction);
    upDir = normalize(lightA + lightB);
    ortho = ProjMat[3][3] > 0.5 ? 1.0 : 0.0;
}
