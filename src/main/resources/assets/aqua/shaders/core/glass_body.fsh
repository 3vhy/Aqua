#version 330

// Aqua Client - players and held things of clear glass: the world behind, bent and split a little at the
// rims, with light along the edges and a few soft streaks inside.
uniform sampler2D Sampler0; // the picture drawn so far

in vec3 at;
in vec3 facing;
in vec2 face;
flat in vec2 size;
flat in vec4 tint;

out vec4 fragColor;

void main() {
    vec2 px = vec2(textureSize(Sampler0, 0));
    vec2 uv = gl_FragCoord.xy / px;
    vec3 n = normalize(facing), v = normalize(-at);
    if (dot(n, v) < 0.0) {
        n = -n;
    }
    float dist = max(length(at), 0.5);
    // How far from the rim of this face, in pixels of a skin.
    vec2 in2 = min(face, 1.0 - face) * size;
    float rim = min(in2.x, in2.y);
    vec2 toMiddle = (0.5 - face) * 2.0;
    float bend = exp(-rim * 0.9);
    // Thick glass shows what is behind it shifted, the more so towards its rims.
    vec2 off = n.xy * (0.045 + 0.05 * bend) / dist * 2.2 + vec2(toMiddle.x, -toMiddle.y) * bend * 0.012;
    off.x *= px.y / px.x;
    vec2 split = off * 0.10;
    vec3 seen = vec3(texture(Sampler0, clamp(uv + off + split, 0.001, 0.999)).r, texture(Sampler0, clamp(uv + off, 0.001, 0.999)).g,
            texture(Sampler0, clamp(uv + off - split, 0.001, 0.999)).b);
    float fres = pow(1.0 - max(dot(n, v), 0.0), 3.0);
    vec3 c = seen * mix(vec3(1.02), tint.rgb * 1.06, tint.a);
    c = mix(c, vec3(0.96, 0.95, 1.0), 0.05 + 0.42 * fres);
    // Light caught inside.
    float streak = exp(-pow((face.x - 0.22) * 13.0, 2.0)) * 0.13 + exp(-pow((face.x - 0.31) * 30.0, 2.0)) * 0.08;
    c += streak * smoothstep(0.0, 0.25, face.y) * smoothstep(1.0, 0.6, face.y);
    c += vec3(0.95, 0.92, 1.0) * exp(-rim * 2.2) * 0.30;
    fragColor = vec4(c, 1.0);
}
