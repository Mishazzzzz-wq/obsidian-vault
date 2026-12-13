#version 330

// Void Visuals - rounded rectangle, fragment stage.
//
// Evaluates the exact signed distance from this pixel to a rounded box and turns it into coverage:
//   * crisp mode (softness == 0): coverage ramps over exactly one screen pixel using the distance
//     field's screen-space derivative, so edges stay smooth at any GUI scale, pose scale or rotation;
//   * soft mode (softness > 0): coverage falls off smoothly across [-softness, +softness], used for
//     drop shadows, glows and vignettes;
//   * border mode (border > 0): the distance is folded into a ring of the given width, giving
//     outlines that share the exact same curve as the filled shape;
//   * checker mode (checker > 0): the color is replaced by a light/dark checkerboard, used behind
//     transparent colors in the color picker.

#moj_import <minecraft:dynamictransforms.glsl>

in vec4 vertexColor;
in vec2 localPos;
flat in vec2 halfSize;
flat in float radius;
flat in float softness;
flat in float border;
flat in float checker;

out vec4 fragColor;

// Signed distance to a box of half size b with corner radius r, centered on the origin.
// Negative inside, positive outside, exact (not an approximation) everywhere.
float sdRoundBox(vec2 p, vec2 b, float r) {
    vec2 q = abs(p) - b + r;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

void main() {
    // A radius larger than the shortest half side would bend the straight edges; clamp it so a
    // "pill" or "circle" request is simply the most-rounded shape that fits.
    float r = clamp(radius, 0.0, min(halfSize.x, halfSize.y));
    float d = sdRoundBox(localPos, halfSize, r);

    if (border > 0.0) {
        // Ring that lies fully inside the shape's outline: distance to the band [-border, 0].
        d = abs(d + border * 0.5) - border * 0.5;
    }

    float coverage;
    if (softness > 0.0) {
        coverage = 1.0 - smoothstep(-softness, softness, d);
    } else {
        // fwidth(d) is how much the distance changes across one screen pixel.
        float pixel = max(fwidth(d), 1e-4);
        coverage = clamp(0.5 - d / pixel, 0.0, 1.0);
    }

    vec4 color = vertexColor;
    if (checker > 0.0) {
        vec2 cell = floor((localPos + halfSize) / checker);
        float odd = mod(cell.x + cell.y, 2.0);
        color = vec4(mix(vec3(0.80), vec3(0.55), odd), color.a);
    }

    color.a *= coverage;
    if (color.a <= 0.0) {
        discard;
    }
    fragColor = color * ColorModulator;
}
