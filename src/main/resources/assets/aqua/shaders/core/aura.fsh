#version 330

// Aqua Client - soft light: closed shapes drawn additively that fade out towards their silhouette, so a
// tube looks like a beam of light and a ball like a glow. With material.x = 1 only the silhouette shines
// (bubbles, shields). material.y sets how tight the falloff is.
layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
    mat4 TextureMat;
};

in vec4 vertexColor;
in vec3 viewPos;
in vec3 viewNormal;
in vec4 material;
in float worldLight;
flat in vec3 lightA;
flat in vec3 lightB;
flat in vec3 upDir;
flat in float ortho;

out vec4 fragColor;

void main() {
    vec4 base = vertexColor * ColorModulator;
    vec3 V = ortho > 0.5 ? vec3(0.0, 0.0, 1.0) : normalize(-viewPos);
    float nv = clamp(abs(dot(normalize(viewNormal), V)), 0.0, 1.0);
    float power = mix(1.0, 7.0, clamp(material.y, 0.0, 1.0));
    float a = base.a * mix(pow(nv, power), pow(1.0 - nv, power), clamp(material.x, 0.0, 1.0));
    if (a < 0.003) {
        discard;
    }
    fragColor = vec4(base.rgb, a);
}
