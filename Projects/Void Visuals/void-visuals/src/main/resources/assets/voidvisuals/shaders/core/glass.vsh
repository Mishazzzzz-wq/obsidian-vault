#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

// Glass hands. Color = tint and opacity; UV1.x = rim strength in thousandths.
in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in vec3 Normal;

out vec4 vertexColor;
out vec2 texCoord0;
out float rim;

void main() {
    vec4 viewPos = ModelViewMat * vec4(Position, 1.0);
    gl_Position = ProjMat * viewPos;
    vec3 n = normalize(mat3(ModelViewMat) * Normal);
    vec3 toEye = normalize(-viewPos.xyz);
    rim = pow(1.0 - abs(dot(n, toEye)), 2.0) * float(UV1.x) / 1000.0;
    vertexColor = Color;
    texCoord0 = UV0;
}
