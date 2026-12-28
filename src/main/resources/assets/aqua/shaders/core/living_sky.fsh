#version 330
#moj_import <aqua:living_sky.glsl>

// Aqua Client - the living skies
in vec3 ray;
flat in vec4 look;
flat in float time;
flat in int kind;

out vec4 fragColor;

void main() {
    vec3 c = skyTurn(livingSky(normalize(ray), time, kind), look.r, look.g * 2.0) * look.b;
    // A little noise keeps the soft fades free of steps.
    c += (skyHash(vec3(gl_FragCoord.xy, 3.0)) - 0.5) / 255.0;
    fragColor = vec4(clamp(c, 0.0, 1.0), look.a);
}
