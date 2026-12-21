#version 330

#moj_import <voidvisuals:vvpost.glsl>

// Procedural sky for the Custom Sky module. Drawn as a fullscreen triangle in the sky pass, before
// terrain, so the world covers it normally. The view direction of each pixel is rebuilt from
// InvViewProj (camera rotation and projection only, no translation).
//
// P0: zenith rgb, mode (0 gradient, 1 aurora, 2 galaxy, 3 void, 4 storm)
// P1: horizon rgb, time in seconds
// P2: sunset rgb, sunset strength
// P3: aurora/nebula color A rgb, aurora/nebula intensity
// P4: aurora/nebula color B rgb, aurora/storm speed
// P5: star rgb, star brightness
// P6: sun direction xyz, daylight factor (0 night .. 1 day)
// P7: star amount, twinkle, rain (0..1), star rotation angle (radians)

in vec2 texCoord;
out vec4 fragColor;

float hash13(vec3 p) {
    p = fract(p * 0.1031);
    p += dot(p, p.zyx + 31.32);
    return fract((p.x + p.y) * p.z);
}

vec3 hash33(vec3 p) {
    p = fract(p * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yxz + 33.33);
    return fract((p.xxy + p.yxx) * p.zyx);
}

float noise3(vec3 p) {
    vec3 i = floor(p);
    vec3 f = fract(p);
    vec3 u = f * f * (3.0 - 2.0 * f);
    float n000 = hash13(i);
    float n100 = hash13(i + vec3(1, 0, 0));
    float n010 = hash13(i + vec3(0, 1, 0));
    float n110 = hash13(i + vec3(1, 1, 0));
    float n001 = hash13(i + vec3(0, 0, 1));
    float n101 = hash13(i + vec3(1, 0, 1));
    float n011 = hash13(i + vec3(0, 1, 1));
    float n111 = hash13(i + vec3(1, 1, 1));
    return mix(mix(mix(n000, n100, u.x), mix(n010, n110, u.x), u.y),
               mix(mix(n001, n101, u.x), mix(n011, n111, u.x), u.y), u.z);
}

float fbm3(vec3 p) {
    float sum = 0.0;
    float amp = 0.5;
    for (int i = 0; i < 5; i++) {
        sum += noise3(p) * amp;
        p = p * 2.03 + vec3(1.7, 9.2, 4.1);
        amp *= 0.5;
    }
    return sum;
}

vec3 rotateX(vec3 v, float a) {
    float c = cos(a);
    float s = sin(a);
    return vec3(v.x, v.y * c - v.z * s, v.y * s + v.z * c);
}

// Round, anti-aliased stars on a 3D hash grid. Each grid cell holds at most one star.
float stars(vec3 dir, float amount, float twinkle, float time) {
    const float GRID = 90.0;
    vec3 cell = floor(dir * GRID);
    if (hash13(cell + 17.0) > amount) {
        return 0.0;
    }
    vec3 h = hash33(cell);
    vec3 starDir = normalize(cell + 0.25 + h * 0.5);
    float d = length(dir - starDir) * GRID;
    float pixel = max(fwidth(d), 1e-4);
    float size = mix(0.02, 0.07, h.x);
    float core = 1.0 - smoothstep(size, size + 1.5 * pixel, d);
    float flicker = mix(1.0, 0.55 + 0.45 * sin(time * (1.0 + h.y * 3.0) + h.z * 6.2831), twinkle);
    return core * flicker * (0.45 + 0.55 * h.z);
}

// Aurora curtains: layered noise bands projected onto planes above the camera.
vec3 aurora(vec3 dir, float time, float speed, vec3 colorA, vec3 colorB) {
    if (dir.y <= 0.0) {
        return vec3(0.0);
    }
    vec3 sum = vec3(0.0);
    float t = time * speed * 0.04;
    for (int i = 0; i < 10; i++) {
        float layer = float(i) / 9.0;
        vec2 uv = dir.xz / (dir.y + 0.12) * (1.0 + layer * 0.35);
        float wave = sin(uv.x * 0.8 + t * 3.0 + layer) * 0.35;
        float n = fbm3(vec3(uv.x * 0.55 + t, (uv.y + wave) * 2.2, layer * 0.6 + t * 0.5));
        float curtain = pow(smoothstep(0.45, 0.85, n), 2.0);
        float fade = smoothstep(0.02, 0.3, dir.y) * (1.0 - layer * 0.75);
        sum += mix(colorA, colorB, layer) * curtain * fade * 0.22;
    }
    return sum;
}

// Nebula clouds plus a brighter galactic band along a tilted great circle.
vec3 nebula(vec3 dir, vec3 colorA, vec3 colorB, float time) {
    float n = fbm3(dir * 2.4 + vec3(0.0, 0.0, time * 0.004));
    float n2 = fbm3(dir * 5.0 + vec3(7.3, 1.1, 3.7));
    float band = exp(-pow(dot(dir, normalize(vec3(0.35, 0.8, 0.45))) / 0.3, 2.0));
    vec3 c = mix(colorA, colorB, smoothstep(0.3, 0.75, n2));
    return c * pow(n, 2.4) * (0.4 + 1.8 * band);
}


// Storm: smoky tendrils from a domain-warped noise field. Thin bright veins follow the contour
// lines of the warped field, with a softer haze around them, so the sky looks like glowing smoke.
vec3 storm(vec3 dir, float time, float speed, vec3 colorA, vec3 colorB) {
    float t = time * speed * 0.035;
    vec3 p = dir * 1.3;
    vec3 q = vec3(fbm3(p + vec3(0.0, 0.0, t)),
                  fbm3(p + vec3(5.2, 1.3, -t)),
                  fbm3(p + vec3(2.1, 7.7, t * 0.7)));
    vec3 r = p + 3.2 * (q - 0.5);
    float n = fbm3(r * 1.2 + vec3(t * 0.6, -t * 0.4, 0.0));
    // Two contour levels of the warped field give a few long tendrils instead of a dense web.
    float ridge = 1.0 - abs(fract(n * 3.0) * 2.0 - 1.0);
    float mask = smoothstep(0.22, 0.55, fbm3(r * 0.7 + vec3(9.1, t * 0.3, 4.4)));
    float veins = pow(ridge, 16.0) * (0.3 + 0.7 * mask);
    float haze = pow(ridge, 3.0) * mask;
    float smoke = smoothstep(0.45, 0.8, fbm3(r * 0.9 - vec3(t, 0.0, t * 0.5)));
    vec3 c = mix(colorA, colorB, smoothstep(0.38, 0.62, q.y));
    return c * (veins * 0.9 + haze * 0.22 + smoke * 0.14) + mix(c, vec3(1.0), 0.5) * pow(ridge, 60.0) * mask * 0.6;
}

void main() {
    vec4 far = InvViewProj * vec4(texCoord * 2.0 - 1.0, 1.0, 1.0);
    vec3 dir = normalize(far.xyz / far.w);
    int mode = int(P0.w + 0.5);
    float time = P1.w;
    vec3 sunDir = normalize(P6.xyz);
    float day = P6.w;
    float rain = P7.z;
    float up = dir.y;

    // Zenith-to-horizon gradient; below the horizon it sinks toward a darker horizon color.
    float t = pow(clamp(1.0 - max(up, 0.0), 0.0, 1.0), 2.5);
    vec3 col = mix(P0.rgb, P1.rgb, t);
    if (up < 0.0) {
        col = mix(P1.rgb, P1.rgb * 0.35, smoothstep(0.0, 0.4, -up));
    }

    // Sunset glow: strongest toward the sun while it is near the horizon.
    float toward = max(dot(dir, sunDir), 0.0);
    float lowSun = 1.0 - smoothstep(0.0, 0.45, abs(sunDir.y));
    float nearHorizon = 1.0 - smoothstep(0.0, 0.6, abs(up));
    col = mix(col, P2.rgb, clamp(pow(toward, 3.0) * lowSun * nearHorizon * P2.w, 0.0, 1.0));

    bool followsDay = mode <= 1;
    if (followsDay) {
        col *= mix(0.12, 1.0, day);
    }

    // Stars live on a sphere that turns with the vanilla star angle.
    vec3 starSpace = rotateX(vec3(dir.z, dir.y, -dir.x), -P7.w);
    float starVisibility = P5.w * (followsDay ? (1.0 - day) : 1.0) * (1.0 - rain);
    if (starVisibility > 0.001) {
        col += P5.rgb * stars(starSpace, P7.x, P7.y, time) * starVisibility * smoothstep(-0.05, 0.1, up);
    }

    if (mode == 1) {
        col += aurora(dir, time, P4.w, P3.rgb, P4.rgb) * P3.w * mix(1.0, 0.3, day) * (1.0 - rain * 0.7);
    } else if (mode == 2) {
        col += nebula(starSpace, P3.rgb, P4.rgb, time) * P3.w * (1.0 - rain * 0.6);
    } else if (mode == 3) {
        col += nebula(starSpace, P3.rgb, P4.rgb, time) * P3.w * 0.35 * (1.0 - rain * 0.6);
    } else if (mode == 4) {
        col += storm(dir, time, P4.w, P3.rgb, P4.rgb) * P3.w * (1.0 - rain * 0.5);
    }

    // Rain greys and darkens the whole sky.
    float l = vv_luma(col);
    col = mix(col, vec3(l) * 0.6, rain * 0.6);
    fragColor = vec4(col, 1.0);
}
