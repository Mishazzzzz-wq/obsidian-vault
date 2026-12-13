#version 330

#moj_import <minecraft:dynamictransforms.glsl>

in vec2 uv;
in vec4 vertexColor;

out vec4 fragColor;

void main() {
    float d = length(uv * 2.0 - 1.0);
    float core = 1.0 - smoothstep(0.0, 0.32, d);
    float halo = pow(1.0 - clamp(d, 0.0, 1.0), 2.2);
    float a = clamp(core * 0.85 + halo * 0.6, 0.0, 1.0) * vertexColor.a;
    if (a <= 0.003) {
        discard;
    }
    fragColor = vec4(vertexColor.rgb, a) * ColorModulator;
}
