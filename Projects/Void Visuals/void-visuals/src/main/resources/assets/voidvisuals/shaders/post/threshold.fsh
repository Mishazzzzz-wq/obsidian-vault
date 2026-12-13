#version 330

#moj_import <voidvisuals:vvpost.glsl>

// Bloom bright-pass with a soft knee, written into a half-size target.
// P0.x threshold, P0.y knee width, P0.z 1 = sky pixels only (depth == 1).
uniform sampler2D InSampler;
uniform sampler2D DepthSampler;

in vec2 texCoord;
out vec4 fragColor;

void main() {
    vec2 texel = 1.0 / vec2(textureSize(InSampler, 0));
    // 4 bilinear taps = a 4x4 box average, which keeps the half-size image from shimmering.
    vec3 c = texture(InSampler, texCoord + texel * vec2(-1.0, -1.0)).rgb;
    c += texture(InSampler, texCoord + texel * vec2(1.0, -1.0)).rgb;
    c += texture(InSampler, texCoord + texel * vec2(-1.0, 1.0)).rgb;
    c += texture(InSampler, texCoord + texel * vec2(1.0, 1.0)).rgb;
    c *= 0.25;

    float luma = vv_luma(c);
    float knee = max(P0.y, 1e-4);
    float soft = clamp(luma - P0.x + knee, 0.0, 2.0 * knee);
    soft = soft * soft / (4.0 * knee);
    float weight = max(soft, luma - P0.x) / max(luma, 1e-4);

    if (P0.z > 0.5 && texture(DepthSampler, texCoord).r < 0.99999) {
        weight = 0.0;
    }
    fragColor = vec4(c * clamp(weight, 0.0, 1.0), 1.0);
}
