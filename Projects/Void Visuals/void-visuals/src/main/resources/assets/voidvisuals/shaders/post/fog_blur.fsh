#version 330

#moj_import <voidvisuals:vvpost.glsl>

// Distance blur: blends the sharp frame toward a blurred copy by how far each pixel is.
// P0.x start distance, P0.y end distance (blocks), P0.z max blend.
uniform sampler2D SceneSampler;
uniform sampler2D BlurSampler;
uniform sampler2D DepthSampler;

in vec2 texCoord;
out vec4 fragColor;

void main() {
    float depth = texture(DepthSampler, texCoord).r;
    vec3 sharp = texture(SceneSampler, texCoord).rgb;
    vec3 blurred = texture(BlurSampler, texCoord).rgb;
    float dist = depth >= 1.0 ? 1.0e6 : length(vv_reconstruct(texCoord, depth));
    float k = smoothstep(P0.x, max(P0.y, P0.x + 0.01), dist) * P0.z;
    fragColor = vec4(mix(sharp, blurred, k), 1.0);
}
