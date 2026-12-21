#version 330

#moj_import <voidvisuals:vvpost.glsl>

// One direction of a separable 9-tap Gaussian, using bilinear taps so 5 fetches cover 9 texels.
// P0.xy = step between taps in UV units (texel size times direction times spread).
uniform sampler2D InSampler;

in vec2 texCoord;
out vec4 fragColor;

void main() {
    vec2 d = P0.xy;
    vec3 c = texture(InSampler, texCoord).rgb * 0.2270270270;
    c += texture(InSampler, texCoord + d * 1.3846153846).rgb * 0.3162162162;
    c += texture(InSampler, texCoord - d * 1.3846153846).rgb * 0.3162162162;
    c += texture(InSampler, texCoord + d * 3.2307692308).rgb * 0.0702702703;
    c += texture(InSampler, texCoord - d * 3.2307692308).rgb * 0.0702702703;
    fragColor = vec4(c, 1.0);
}
