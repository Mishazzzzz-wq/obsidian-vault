#version 330

#moj_import <voidvisuals:vvpost.glsl>

// Shockwave heat-ripple. Each ring bends the image along a thin band where the world surface
// (reconstructed from depth) crosses the expanding ring. P0.x = number of rings (0..4).
uniform sampler2D SceneSampler;
uniform sampler2D DepthSampler;

in vec2 texCoord;
out vec4 fragColor;

void main() {
    float depth = texture(DepthSampler, texCoord).r;
    vec2 offset = vec2(0.0);
    if (depth < 1.0) {
        vec3 p = vv_reconstruct(texCoord, depth);
        int count = int(P0.x + 0.5);
        for (int i = 0; i < 4; i++) {
            if (i >= count) {
                break;
            }
            vec3 center = Rings[i].xyz;
            float radius = Rings[i].w;
            float thickness = max(RingParams[i].x, 0.05);
            float horizontal = length(p.xz - center.xz);
            float band = 1.0 - smoothstep(0.0, thickness, abs(horizontal - radius));
            band *= 1.0 - smoothstep(1.5, 4.0, abs(p.y - center.y));
            vec4 clip = ViewProj * vec4(center, 1.0);
            vec2 screenCenter = clip.w > 0.0 ? clip.xy / clip.w * 0.5 + 0.5 : vec2(0.5);
            vec2 dir = texCoord - screenCenter;
            float len = length(dir);
            dir = len > 1e-4 ? dir / len : vec2(0.0);
            float wave = sin((horizontal - radius) / thickness * 3.14159);
            offset += dir * wave * band * RingParams[i].y;
        }
    }
    fragColor = vec4(texture(SceneSampler, texCoord + offset).rgb, 1.0);
}
