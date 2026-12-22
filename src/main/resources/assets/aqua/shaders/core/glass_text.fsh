#version 330

// Aqua Client - liquid glass letters. Sampler2 holds the letters: red is the crisp shape, green a
// soft hill that rises from the edge to the middle of each stroke. Its slope bends the picture
// behind the letters and catches the light.
layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
    mat4 TextureMat;
};

layout(std140) uniform Globals {
    ivec3 CameraBlockPos;
    vec3 CameraOffset;
    vec2 ScreenSize;
    float GlintAlpha;
    float GameTime;
    int MenuBlurRadius;
    int UseRgss;
};

uniform sampler2D Sampler0; // frosted
uniform sampler2D Sampler1; // nearly clear
uniform sampler2D Sampler2; // letters

in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

void main() {
    float shape = texture(Sampler2, texCoord0).r;
    if (shape <= 0.004) {
        discard;
    }
    vec2 texel = 1.0 / vec2(textureSize(Sampler2, 0));
    float hx = texture(Sampler2, texCoord0 + vec2(texel.x * 1.5, 0.0)).g - texture(Sampler2, texCoord0 - vec2(texel.x * 1.5, 0.0)).g;
    float hy = texture(Sampler2, texCoord0 + vec2(0.0, texel.y * 1.5)).g - texture(Sampler2, texCoord0 - vec2(0.0, texel.y * 1.5)).g;
    float hill = texture(Sampler2, texCoord0).g;
    vec2 n = vec2(-hx, hy); // outward, screen space (y up)
    float steep = length(n);
    vec2 dir = steep > 1.0e-4 ? n / steep : vec2(0.0);
    float slope = clamp(steep * 9.0, 0.0, 1.0);

    vec2 screen = max(ScreenSize, vec2(1.0));
    vec2 uv = gl_FragCoord.xy / screen;
    vec2 off = dir * slope * 26.0 / 1080.0 * vec2(screen.y / screen.x, 1.0);
    vec3 frosted = texture(Sampler0, clamp(uv - off, 0.001, 0.999)).rgb;
    vec3 clear = vec3(texture(Sampler1, clamp(uv - off * 0.85, 0.001, 0.999)).r,
            texture(Sampler1, clamp(uv - off, 0.001, 0.999)).g,
            texture(Sampler1, clamp(uv - off * 1.15, 0.001, 0.999)).b);
    vec3 c = mix(frosted, clear, 0.10 + 0.35 * slope);
    // Milky glass: always lighter than what is behind it, so the word reads on any wallpaper.
    c = mix(c, vec3(1.0), 0.50 + 0.14 * hill);

    vec2 light = normalize(vec2(-0.5, 0.86));
    float facing = dot(dir, light);
    float key = pow(max(facing, 0.0), 1.5);
    float back = pow(max(-facing, 0.0), 2.2) * 0.55;
    float rim = slope * (1.0 - smoothstep(0.30, 0.75, hill));
    c += rim * (key * 0.75 + back * 0.55);
    c *= 1.0 - 0.20 * rim * (1.0 - key - back);
    fragColor = vec4(clamp(c, 0.0, 1.0) * vertexColor.rgb, vertexColor.a * shape) * ColorModulator;
}
