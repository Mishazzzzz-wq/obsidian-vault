#version 330

#moj_import <voidvisuals:vvpost.glsl>

// Final color grade (Vibrant / Pale) plus vignettes and bloom.
// P0: saturation, contrast, brightness, bloom strength
// P1: red, green, blue multipliers, white lift
// P2: tint rgb, tint amount
// P3: vignette strength, radius, softness, unused
// P4: vignette rgb, unused
// P5: damage vignette rgb, damage vignette strength
// P6: damage radius, damage softness, unused, unused
uniform sampler2D SceneSampler;
uniform sampler2D BloomSampler;

in vec2 texCoord;
out vec4 fragColor;

float vignette(vec2 uv, float radius, float softness) {
    vec2 p = (uv - 0.5) * vec2(1.0, 0.82);
    float d = length(p) * 1.41421;
    return smoothstep(radius, radius + max(softness, 1e-3), d);
}

void main() {
    vec3 c = texture(SceneSampler, texCoord).rgb;
    c += texture(BloomSampler, texCoord).rgb * P0.w;

    // Saturation around luma, then contrast around mid grey, then brightness.
    float l = vv_luma(c);
    c = mix(vec3(l), c, P0.x);
    c = (c - 0.5) * P0.y + 0.5;
    c *= P0.z;
    c *= P1.rgb;

    // White lift: raise the black point toward white (washed, misty look).
    c = mix(c, vec3(1.0), P1.w * (1.0 - clamp(c, 0.0, 1.0)));

    // Color tint, keeping luminance.
    float l2 = vv_luma(c);
    c = mix(c, P2.rgb * l2 * 1.6, P2.a);

    // Mood vignette, then the red damage vignette on top.
    c = mix(c, P4.rgb, vignette(texCoord, P3.y, P3.z) * P3.x);
    c = mix(c, P5.rgb, vignette(texCoord, P6.x, P6.y) * P5.a);

    fragColor = vec4(clamp(c, 0.0, 1.0), 1.0);
}
