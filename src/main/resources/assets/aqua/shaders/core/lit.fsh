#version 330

// Aqua Client - lit 3D cosmetics: wrapped diffuse from the game's two lights, a glossy highlight,
// a small procedural studio environment for metals and a fresnel rim.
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
#ifdef TEXTURED
uniform sampler2D Sampler0;
in vec2 texCoord;
#endif

out vec4 fragColor;

// What a reflection sees: bright sky above, a dark band at the horizon, soft ground bounce and two
// studio strip lights. Rougher surfaces see a softer version.
vec3 environment(vec3 r, float gloss) {
    float h = dot(r, upDir);
    float soft = mix(0.55, 0.06, gloss);
    vec3 sky = mix(vec3(0.62, 0.68, 0.76), vec3(0.26, 0.32, 0.42), smoothstep(0.0, 0.95, h));
    vec3 ground = mix(vec3(0.07, 0.07, 0.08), vec3(0.30, 0.28, 0.27), smoothstep(0.0, -0.9, h));
    vec3 c = mix(ground, sky, smoothstep(-soft, soft, h));
    float strip = smoothstep(0.80 - soft * 0.6, 0.93, dot(r, lightA)) + 0.6 * smoothstep(0.84 - soft * 0.6, 0.95, dot(r, lightB));
    return c + strip * vec3(1.15, 1.12, 1.05) * mix(0.35, 1.0, gloss);
}

void main() {
    vec4 base = vertexColor * ColorModulator;
    float glowMap = 0.0;
#ifdef TEXTURED
    vec4 texel = texture(Sampler0, texCoord);
#ifdef GLOW_MAP
    // The texture's alpha says how much each point glows (opaque = not at all).
    glowMap = clamp((1.0 - texel.a) * 1.25, 0.0, 1.0);
    texel.a = 1.0;
#endif
#ifdef CUTOUT
    if (texel.a < 0.35) {
        discard;
    }
    texel.a = 1.0;
#endif
    base *= texel;
#endif
    if (base.a < 0.004) {
        discard;
    }
    vec3 V = ortho > 0.5 ? vec3(0.0, 0.0, 1.0) : normalize(-viewPos);
    vec3 N = normalize(viewNormal);
    // Nothing is culled and winding is free, so make the normal agree with the side being seen.
    vec3 G = cross(dFdx(viewPos), dFdy(viewPos));
    if (dot(G, V) < 0.0) {
        G = -G;
    }
    if (dot(N, G) < 0.0) {
        N = -N;
    }
    float metal = clamp(material.x, 0.0, 1.0);
    float gloss = clamp(material.y, 0.0, 1.0);
    float emissive = max(clamp(material.z, 0.0, 1.0), glowMap);
    float rim = clamp(material.w, 0.0, 1.0);
    vec3 albedo = pow(base.rgb, vec3(2.2));

    float a = dot(N, lightA), b = dot(N, lightB);
    float diff = max(a * 0.85 + 0.15, 0.0) * 0.62 + max(b * 0.85 + 0.15, 0.0) * 0.42;
    float hemi = 0.5 + 0.5 * dot(N, upDir);
    vec3 ambient = mix(vec3(0.22, 0.21, 0.23), vec3(0.42, 0.45, 0.50), hemi);
    vec3 lit = albedo * (ambient + diff);

    float nv = max(dot(N, V), 0.0);
    float fres = pow(1.0 - nv, 5.0);
    float power = exp2(2.0 + gloss * 7.0);
    float spec = pow(max(dot(N, normalize(lightA + V)), 0.0), power) + 0.55 * pow(max(dot(N, normalize(lightB + V)), 0.0), power);
    spec *= gloss * gloss * (0.35 + power * 0.012);

    vec3 R = reflect(-V, N);
    vec3 env = environment(R, gloss);
    // Plastic and lacquer: a clear coat over the colour. Metal: reflections in the metal's colour.
    vec3 coat = lit + (env * mix(0.02, 0.10, gloss) + spec) * (0.35 + 0.65 * gloss) * 0.55 + env * fres * gloss * 0.45;
    vec3 f0 = mix(albedo, vec3(1.0), fres * 0.8);
    vec3 bare = env * f0 * (0.45 + 0.62 * gloss) + albedo * (ambient * 0.35 + diff * 0.35) + spec * mix(f0, vec3(1.0), 0.35);
    vec3 c = mix(coat, bare, metal);

    c += mix(albedo, vec3(1.0), 0.35) * pow(1.0 - nv, 3.0) * rim * (0.35 + 0.65 * hemi) * 0.7;
    c *= worldLight;
    c = mix(c, albedo * 1.15 + albedo * albedo * 0.35, emissive);
    // Soft shoulder so highlights roll off instead of clipping.
    c = c / (1.0 + max(c - 0.75, vec3(0.0)) * 0.55);
    fragColor = vec4(pow(clamp(c, 0.0, 1.0), vec3(1.0 / 2.2)), base.a);
}
