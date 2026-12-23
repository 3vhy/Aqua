#version 330

// Aqua Client - one pass over the finished world, under the HUD: Bokeh, Color Grading, Haze, Motion Blur.
uniform sampler2D InSampler;
uniform sampler2D PrevSampler; // the previous frame as it was shown
layout(std140) uniform AquaGrade {
    vec4 GradeA; // saturation, contrast, brightness, vignette
    vec4 GradeB; // tint rgb, strength (0 = no grading)
    vec4 Optics; // bokeh radius in pixels at 1080p (0 = off), sharp centre, highlights; motion blur trail
    vec4 Haze;   // colour, strength
};

in vec2 texCoord;
out vec4 fragColor;

// Interleaved gradient noise: breaks up the bands a vignette or haze would leave in smooth skies.
float grain(vec2 p) {
    return fract(52.9829189 * fract(dot(p, vec2(0.06711056, 0.00583715)))) - 0.5;
}

void main() {
    vec3 c = texture(InSampler, texCoord).rgb;
    if (Optics.x > 0.0) {
        vec2 dims = vec2(textureSize(InSampler, 0));
        float dist = length((texCoord - 0.5) * dims / dims.y);
        float defocus = smoothstep(Optics.y, Optics.y + 0.32, dist);
        if (defocus > 0.001) {
            vec2 scale = defocus * Optics.x * (dims.y / 1080.0) / dims;
            vec2 ray = vec2(1.0, 0.0);
            vec3 sum = c;
            float weight = 1.0;
            for (int i=0; i<24; ++i) {
                ray = mat2(-0.737369, 0.67549, -0.67549, -0.737369) * ray;
                vec2 offset = ray * sqrt((float(i)+0.5)/24.0) * scale;
                vec3 tap = textureLod(InSampler,texCoord+offset,0.0).rgb;
                float highlight = max(tap.r,max(tap.g,tap.b));
                float gain = 1.0 + Optics.z * 9.0 * pow(highlight,6.0);
                sum += tap * gain;
                weight += gain;
            }
            c = mix(c,sum / weight,smoothstep(0.0,0.45,defocus));
        }
    }
    if (GradeB.a > 0.0) {
        vec3 o = c;
        float l = dot(c, vec3(0.2126, 0.7152, 0.0722));
        c = mix(vec3(l), c, GradeA.x);
        c = (c - 0.5) * GradeA.y + 0.5;
        c += GradeA.z;
        c *= GradeB.rgb;
        vec2 d = texCoord - 0.5;
        float v = 1.0 - smoothstep(0.2, 0.85, length(d * vec2(1.0, 0.9)) * 1.25);
        c *= mix(1.0, v, GradeA.w);
        c = mix(o, clamp(c, 0.0, 1.0), GradeB.a);
    }
    c = mix(c, Haze.rgb, Haze.a);
    c += grain(gl_FragCoord.xy) / 255.0;
    if (Optics.w > 0.0) {
        c = mix(c, texture(PrevSampler, texCoord).rgb, Optics.w);
    }
    fragColor = vec4(c, 1.0);
}
