#version 330

// Plain copy. Used to snapshot the frame before a pass that reads and writes the same image,
// and to downsample (the target is smaller, linear filtering averages the pixels).
uniform sampler2D InSampler;

in vec2 texCoord;
out vec4 fragColor;

void main() {
    fragColor = vec4(texture(InSampler, texCoord).rgb, 1.0);
}
