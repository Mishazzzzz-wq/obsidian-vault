#version 330

// Shared uniform block for every Void Visuals fullscreen pass (sky and post effects).
// Each pass documents how it uses the generic P0..P7 slots in its own file.
layout(std140) uniform VVPost {
    mat4 ViewProj;      // camera-relative world -> clip
    mat4 InvViewProj;   // clip -> camera-relative world
    vec4 P0;
    vec4 P1;
    vec4 P2;
    vec4 P3;
    vec4 P4;
    vec4 P5;
    vec4 P6;
    vec4 P7;
    vec4 Rings[4];      // shockwave ripple: xyz center (camera-relative), w radius
    vec4 RingParams[4]; // x thickness, y strength
};

// Camera-relative world position of a pixel, from its depth-buffer value.
vec3 vv_reconstruct(vec2 uv, float depth) {
    vec4 ndc = vec4(uv * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    vec4 p = InvViewProj * ndc;
    return p.xyz / p.w;
}

float vv_luma(vec3 c) {
    return dot(c, vec3(0.2126, 0.7152, 0.0722));
}
