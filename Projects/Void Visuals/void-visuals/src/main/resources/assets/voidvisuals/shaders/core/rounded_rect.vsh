#version 330

// Void Visuals - rounded rectangle, vertex stage.
//
// Every UI shape (panels, cards, pills, circles, rings, shadows, icon strokes) is one quad that is
// shaded by an exact signed distance field in the fragment stage. The CPU expands each quad by the
// anti-aliasing / softness margin and sends the shape parameters per vertex, so thousands of shapes
// batch into a single draw inside the vanilla GUI renderer.
//
// Vertex layout (vanilla POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, fields repurposed):
//   Position  vec3   GUI-space position, already multiplied by the GUI pose on the CPU
//   Color     vec4   straight-alpha color; a different color per corner makes gradients
//   UV0       vec2   this vertex relative to the shape's center, in the shape's own units
//   UV1       ivec2  half width, half height, times 4 (quarter-unit precision)
//   UV2       ivec2  corner radius * 4, edge softness * 4 (softness 0 = crisp 1px anti-aliased edge)
//   Normal    vec3   x: border width / 16 (0 = filled), y: checkerboard cell / 16 (0 = none)

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;
in vec3 Normal;

out vec4 vertexColor;
out vec2 localPos;
flat out vec2 halfSize;
flat out float radius;
flat out float softness;
flat out float border;
flat out float checker;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);

    vertexColor = Color;
    // Interpolated across the quad: the fragment's offset from the shape center.
    localPos = UV0;
    // Shape parameters are identical on all four vertices, so they are passed flat.
    halfSize = vec2(UV1) * 0.25;
    radius = float(UV2.x) * 0.25;
    softness = float(UV2.y) * 0.25;
    border = Normal.x * 16.0;
    checker = Normal.y * 16.0;
}
