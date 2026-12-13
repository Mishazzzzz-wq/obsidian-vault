#version 330

#moj_import <voidvisuals:vvpost.glsl>

// Shader Skies: grades only sky pixels (depth == 1) and adds a soft glow from the sky's bright parts.
// P0: tint rgb, tint amount. P1: bloom strength, saturation, brightness, unused.
uniform sampler2D SceneSampler;
uniform sampler2D BloomSampler;
uniform sampler2D DepthSampler;

in vec2 texCoord;
out vec4 fragColor;

void main() {
    float depth = texture(DepthSampler, texCoord).r;
    vec3 c = texture(SceneSampler, texCoord).rgb;
    if (depth >= 0.99999) {
        float l = vv_luma(c);
        c = mix(vec3(l), c, P1.y);
        c *= P1.z;
        c = mix(c, c * (P0.rgb * 1.5 + 0.25), P0.a);
    }
    c += texture(BloomSampler, texCoord).rgb * P1.x;
    fragColor = vec4(clamp(c, 0.0, 1.0), 1.0);
}
