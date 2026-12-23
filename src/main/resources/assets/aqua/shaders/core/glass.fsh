#version 330

// Aqua Client - liquid glass. The frame behind the panel is shown through a signed-distance rounded
// rectangle with a curved bezel: the picture bends (and splits its colours a little) near the edge,
// the rim catches light from the top left and the bottom right, and the middle is as clear or as
// frosted as the player wants.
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

in vec4 vertexColor;
in vec2 localPos;
flat in vec4 rectParams;
flat in vec3 extraParams;

out vec4 fragColor;

float cornerRadius(vec2 p, float r, float mask) {
    int m = int(mask);
    int bit = p.x < 0.0 ? (p.y < 0.0 ? 1 : 8) : (p.y < 0.0 ? 2 : 4);
    return (m & bit) != 0 ? r : 0.0;
}

float sdRoundBox(vec2 p, vec2 b, float r) {
    vec2 q = abs(p) - b + r;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

float hash(vec2 p) {
    return fract(sin(dot(p, vec2(12.9898, 78.233))) * 43758.5453);
}

void main() {
    vec2 halfSize = rectParams.xy;
    float radius = min(cornerRadius(localPos, rectParams.z, extraParams.y), min(halfSize.x, halfSize.y));
    float d = sdRoundBox(localPos, halfSize, radius);
    float aa = max(length(vec2(dFdx(d), dFdy(d))), 1.0e-4);
    float alpha = clamp(0.5 - d / aa, 0.0, 1.0);
    if (alpha <= 0.002) {
        discard;
    }
    vec2 screen = max(ScreenSize, vec2(1.0));
    float refraction = extraParams.x / 64.0;
    float clarity = clamp(extraParams.z, 0.0, 1.0);
    float pxPerUnit = 1.0 / aa;
    // Large panes are pages of text: words behind them must not compete, so they are frosted more.
    float share = 2.0 * min(halfSize.x, halfSize.y) * pxPerUnit / screen.y;
    clarity = mix(clarity, clarity * clarity, smoothstep(0.30, 0.55, share));
    vec2 outward = vec2(dFdx(d), dFdy(d)) / aa; // screen space, y up

    // The bezel: steep at the rim, flat towards the middle.
    float bezel = clamp(min(halfSize.x, halfSize.y) * 0.55, 1.5, 13.0);
    float t = clamp(-d / bezel, 0.0, 1.0);
    float slope = (1.0 - t) * (1.0 - t);
    slope *= slope * 0.45 + 0.55;
    float bend = slope * refraction * bezel * 1.15 * pxPerUnit;
    vec2 uv = gl_FragCoord.xy / screen;
    vec2 off = outward * bend / screen;
    float split = 0.13 * refraction;
    vec2 uvR = clamp(uv - off * (1.0 - split), vec2(0.001), vec2(0.999));
    vec2 uvG = clamp(uv - off, vec2(0.001), vec2(0.999));
    vec2 uvB = clamp(uv - off * (1.0 + split), vec2(0.001), vec2(0.999));
    vec3 frosted = vec3(texture(Sampler0, uvR).r, texture(Sampler0, uvG).g, texture(Sampler0, uvB).b);
    vec3 clear = vec3(texture(Sampler1, uvR).r, texture(Sampler1, uvG).g, texture(Sampler1, uvB).b);
    // The bent rim stays clearer than the middle, so the bending is visible.
    vec3 c = mix(frosted, clear, clamp(clarity + slope * 0.35 * refraction, 0.0, 1.0));

    // Vibrancy: a touch more saturation, as frosted glass does.
    float l = dot(c, vec3(0.2126, 0.7152, 0.0722));
    c = mix(vec3(l), c, 1.0 + rectParams.w);
    // Tame bright backdrops (daylight sky, snow) so light text on the glass stays readable.
    float lf = dot(frosted, vec3(0.2126, 0.7152, 0.0722));
    c *= 1.0 - mix(0.5, 0.26, clarity) * smoothstep(0.22, 0.95, lf);

    // Light on the bezel: a crisp line at the rim and a soft glow inside it.
    vec2 lightDir = normalize(vec2(-0.55, 0.83));
    float facing = dot(outward, lightDir);
    float key = pow(max(facing, 0.0), 1.6);
    float back = pow(max(-facing, 0.0), 2.4) * 0.65;
    float px = -d * pxPerUnit;
    float line = smoothstep(0.0, 0.8, px) * (1.0 - smoothstep(1.1, 2.6, px));
    float glow = slope * slope;
    c += (line * (0.10 + 0.75 * (key + back)) + glow * 0.16 * (key + back)) * refraction * vec3(1.0, 1.0, 1.02);
    // A little shade where the bezel turns away from the light gives it thickness.
    c *= 1.0 - 0.16 * refraction * slope * (1.0 - key - back);

    // Dither so the soft blur never shows bands.
    c += (hash(gl_FragCoord.xy) - 0.5) / 255.0;
    fragColor = vec4(c * vertexColor.rgb, vertexColor.a * alpha) * ColorModulator;
}
