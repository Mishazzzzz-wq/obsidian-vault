#version 330

#moj_import <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;

in vec4 vertexColor;
in vec2 texCoord0;
in float rim;

out vec4 fragColor;

void main() {
    vec4 tex = texture(Sampler0, texCoord0);
    if (tex.a < 0.1) {
        discard;
    }
    vec3 body = tex.rgb * vertexColor.rgb;
    vec3 color = mix(body, vec3(1.0), clamp(rim, 0.0, 1.0));
    float alpha = clamp(max(vertexColor.a, rim), 0.0, 1.0);
    fragColor = vec4(color, alpha) * ColorModulator;
}
