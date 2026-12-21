#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

// Inverted-hull outline. Every vertex moves outward along its normal by the outline width, which
// arrives in the overlay coordinate (UV1.x, thousandths of a block) because that channel is unused here.
in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in vec3 Normal;

out vec4 vertexColor;
out vec2 texCoord0;

void main() {
    float width = float(UV1.x) / 1000.0;
    vec3 n = length(Normal) > 0.01 ? normalize(Normal) : vec3(0.0);
    gl_Position = ProjMat * ModelViewMat * vec4(Position + n * width, 1.0);
    vertexColor = Color;
    texCoord0 = UV0;
}
