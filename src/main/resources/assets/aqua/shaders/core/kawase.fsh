#version 330

// Aqua Client - dual-filter (Kawase) blur, one pass of the chain.
// DOWN: the frame (or the previous level) shrunk to half size with a 5-tap tent.
// UP:   a level grown back to twice its size with an 8-tap tent.
// A chain of N down passes and N up passes gives a wide, smooth blur for very little work.
uniform sampler2D InSampler;

in vec2 texCoord;

out vec4 fragColor;

void main() {
    vec2 texel = 1.0 / vec2(textureSize(InSampler, 0));
#ifdef DOWN
    vec2 o = texel * OFFSET;
    vec3 c = texture(InSampler, texCoord).rgb * 4.0;
    c += texture(InSampler, texCoord - o).rgb;
    c += texture(InSampler, texCoord + o).rgb;
    c += texture(InSampler, texCoord + vec2(o.x, -o.y)).rgb;
    c += texture(InSampler, texCoord - vec2(o.x, -o.y)).rgb;
    fragColor = vec4(c * 0.125, 1.0);
#else
    vec2 o = texel * (0.5 * OFFSET);
    vec3 c = texture(InSampler, texCoord + vec2(-o.x * 2.0, 0.0)).rgb;
    c += texture(InSampler, texCoord + vec2(-o.x, o.y)).rgb * 2.0;
    c += texture(InSampler, texCoord + vec2(0.0, o.y * 2.0)).rgb;
    c += texture(InSampler, texCoord + vec2(o.x, o.y)).rgb * 2.0;
    c += texture(InSampler, texCoord + vec2(o.x * 2.0, 0.0)).rgb;
    c += texture(InSampler, texCoord + vec2(o.x, -o.y)).rgb * 2.0;
    c += texture(InSampler, texCoord + vec2(0.0, -o.y * 2.0)).rgb;
    c += texture(InSampler, texCoord + vec2(-o.x, -o.y)).rgb * 2.0;
    fragColor = vec4(c / 12.0, 1.0);
#endif
}
