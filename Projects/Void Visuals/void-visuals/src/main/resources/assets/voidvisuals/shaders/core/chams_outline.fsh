#version 330

#moj_import <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;

in vec4 vertexColor;
in vec2 texCoord0;

out vec4 fragColor;

void main() {
    // Only the back faces of the inflated model survive; the model itself hides them except at
    // the silhouette, which leaves a clean outline. The depth test still applies, so walls hide it.
    if (gl_FrontFacing) {
        discard;
    }
    if (texture(Sampler0, texCoord0).a < 0.1) {
        discard;
    }
    fragColor = vertexColor * ColorModulator;
}
