#version 150

// What a hurt brain makes of the picture. Every effect is off at 0, see Perception.java for who asks for what.

uniform sampler2D Frame;
uniform sampler2D Before;

uniform float Time;
uniform float Aspect;
uniform float Hold;     // keeps the last picture
uniform float Tunnel;   // the edges go dark
uniform float Blur;     // out of focus, more so at the edges
uniform float Twin;     // sees double
uniform float Split;    // colours drift apart
uniform float Drain;    // colour is lost
uniform float Hue;      // colour is wrong, in turns
uniform float Warp;     // straight lines swim
uniform float Lens;     // things are too large (above 0) or too small
uniform float Tilt;     // the horizon turns, in radians
uniform float Neglect;  // half of the world does not exist: left below 0, right above
uniform float Blind;    // patches the eye does not report
uniform float Aura;     // the zigzag crescent of a migraine
uniform float Flash;    // sparks and bloom
uniform float Mosaic;   // detail is lost
uniform float Shatter;  // the picture no longer fits together
uniform float Snow;     // static
uniform float Lids;     // eyes closing
uniform float Beat;     // the pulse in the eyes

// Only on a journey
uniform float Mirror;    // the picture folds into a kaleidoscope
uniform float Swirl;     // it is stirred around the middle
uniform float Melt;      // it runs down
uniform float Dive;      // it is the wall of a tunnel without an end
uniform float Tiles;     // there are many of it
uniform float Fold;      // it is folded into itself, again and again
uniform float Echo;      // it leaves pictures of itself that grow and change colour
uniform float Neon;      // edges glow
uniform float Prism;     // brightness turns into colour
uniform float Mandala;   // patterns lie over it
uniform float Eyes;      // it looks back
uniform float Facet;     // it is seen by a thousand small eyes at once
uniform float Droste;    // it contains itself, in a spiral without a middle
uniform float Fractal;   // it was only ever a pattern
uniform float Seed;      // which journey this is, 0 to 1
uniform float Drift;     // how long the last frame took, in twentieths of a second

in vec2 texCoord;
// The same for every pixel, so the four corners work them out.
flat in vec4 lots[7];
flat in vec3 creases[4];
out vec4 fragColor;

const float TURN = 6.2831853;

float hash(vec2 p) {
    vec3 q = fract(p.xyx * 0.1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}

float noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1, 0)), f.x), mix(hash(i + vec2(0, 1)), hash(i + vec2(1, 1)), f.x), f.y);
}

vec3 pick(vec2 at) {
    // Mirrored at the border, so that warping never shows an edge.
    vec2 m = abs(mod(at + 1.0, 2.0) - 1.0);
    if (Mosaic > 0.01) {
        vec2 cells = vec2(Aspect, 1.0) * mix(420.0, 46.0, sqrt(Mosaic));
        m = (floor(m * cells) + 0.5) / cells;
    }
    return texture(Frame, clamp(m, 0.001, 0.999)).rgb;
}

// A sunflower.
const vec2 TAPS[13] = vec2[13](vec2(0.00000, 0.00000), vec2(-0.20451, 0.18735), vec2(0.03429, -0.39073), vec2(0.29228, 0.38123), vec2(-0.54622, -0.09662), vec2(0.52327, -0.33287), vec2(-0.17637, 0.65607), vec2(-0.33821, -0.65121), vec2(0.73686, 0.26910), vec2(-0.76910, 0.31748), vec2(0.37174, -0.79438), vec2(0.27530, 0.87770), vec2(-0.83127, -0.48173));

vec3 look(vec2 at, float radius) {
    vec2 drift = (at - 0.5) * Split * 0.05;
    vec3 sum = vec3(0.0);
    int taps = radius > 0.0004 ? 13 : 1;
    for (int i = 0; i < taps; i++) {
        vec2 o = vec2(TAPS[i].x / Aspect, TAPS[i].y) * radius;
        if (Split > 0.01) sum += vec3(pick(at + o - drift).r, pick(at + o).g, pick(at + o + drift).b);
        else sum += pick(at + o);
    }
    return sum / float(taps);
}

mat2 turned(float angle) {
    float s = sin(angle), c = cos(angle);
    return mat2(c, s, -s, c);
}

// A number from 0 to 1 that stays the same for a whole wave and is another one in every other.
float lot(int which) {
    return lots[which / 4][which % 4];
}

vec3 rainbow(float t) {
    return 0.5 + 0.5 * cos(TURN * (t * (0.8 + 0.5 * lot(1)) + lot(2) + vec3(0.0, 0.2 + 0.2 * lot(3), 0.52 + 0.26 * lot(4))));
}

// Where in its hexagon a point lies, and which hexagon that is.
vec4 comb(vec2 p) {
    const vec2 s = vec2(1.0, 1.7320508);
    vec2 a = floor(p / s) + 0.5, b = floor((p - s * 0.5) / s) + 1.0;
    vec2 da = p - a * s, db = p - b * s;
    return dot(da, da) < dot(db, db) ? vec4(da, a * 2.0) : vec4(db, b * 2.0 + 0.5);
}

float light(vec2 at) {
    return dot(pick(at), vec3(0.299, 0.587, 0.114));
}

vec3 turnHue(vec3 c, float angle) {
    vec3 k = vec3(0.57735);
    return c * cos(angle) + cross(k, c) * sin(angle) + k * dot(k, c) * (1.0 - cos(angle));
}

void main() {
    vec2 c = texCoord - 0.5;
    vec2 wide = vec2(c.x * Aspect, c.y);
    float far = length(wide);

    // Shape
    float s = sin(Tilt), k = cos(Tilt);
    vec2 p = mat2(k, s, -s, k) * wide;
    p *= 1.0 - Lens * 0.45 * (1.0 - 0.6 * smoothstep(0.0, 0.9, far));
    p += Warp * 0.035 * vec2(sin(p.y * 9.0 + Time * 1.3) + 0.6 * sin(p.y * 21.0 - Time * 0.9), cos(p.x * 8.0 - Time * 1.1));
    p *= 1.0 - Beat * 0.018 * (1.0 - far);
    float tint = 0.0;
    if (Swirl > 0.01) {
        float r = length(p);
        p = turned(Swirl * (2.8 * sin(Time * 0.37) * smoothstep(0.85, 0.0, r) + 0.35 * sin(r * 16.0 - Time * 1.7))) * p;
    }
    if (Tiles > 0.01) {
        // Mirrored from one to the next, so that the first copies come in without a seam. Every row walks off on its own.
        vec2 q = vec2(p.x / Aspect, p.y) * (1.0 + Tiles * 2.6);
        float row = floor(q.y + 0.5);
        q.x += row * 0.16 * sin(Time * 0.31 + row) * Tiles;
        vec2 cell = floor(q + 0.5);
        tint = (cell.x * 0.11 + cell.y * 0.17) * Tiles;
        q = (q - cell) * (1.0 - 2.0 * mod(cell, 2.0));
        p = vec2(q.x * Aspect, q.y);
    }
    if (Mirror > 0.01) {
        float sector = TURN / floor(5.0 + 9.0 * lot(5));
        float a = abs(mod(atan(p.y, p.x) + Time * 0.13, sector) - sector * 0.5);
        p = mix(p, length(p) * (1.0 + 0.2 * sin(Time * 0.5)) * vec2(cos(a - Time * 0.09), sin(a - Time * 0.09)), smoothstep(0.0, 0.6, Mirror));
    }
    if (Fold > 0.01) {
        vec2 q = p;
        for (int i = 0; i < 4; i++) {
            q = abs(q) - creases[i].x;
            q = mat2(creases[i].z, creases[i].y, -creases[i].y, creases[i].z) * q * 1.22;
        }
        p = mix(p, q * 0.75, Fold);
    }
    if (Dive > 0.01) {
        float r = length(p);
        vec2 wall = vec2((atan(p.y, p.x) / TURN + 0.5) * floor(2.0 + 5.0 * lot(8)) + 0.25 * sin(Time * 0.21), 0.17 / max(r, 0.015) + Time * mix(0.42, -0.42, step(0.6, lot(9)))) - 0.5;
        p = mix(p, vec2(wall.x * Aspect, wall.y), smoothstep(0.0, 0.5, Dive));
    }
    if (Melt > 0.01) {
        float run = noise(vec2(p.x * 11.0 + 3.0, Time * 0.13)) * 0.7 + noise(vec2(p.x * 31.0, Time * 0.2)) * 0.3;
        p.y += Melt * 0.75 * run * run * (0.35 + smoothstep(0.5, -0.5, p.y));
        p.x += Melt * 0.05 * sin(p.y * 13.0 + Time * 0.8);
    }
    if (Droste > 0.01) {
        // Around the middle and towards it are the same direction. Mirrored from ring to ring, so that nothing tears.
        float ring = 0.9 + 0.7 * lot(12), arms = floor(1.0 + 3.0 * lot(13)), way = lot(14) < 0.5 ? -1.0 : 1.0;
        float r = log(max(length(p), 0.002)), a = atan(p.y, p.x);
        float u = abs(mod(r + way * a / TURN * 2.0 * ring * arms - Time * (0.25 + 0.2 * lot(15)), 2.0 * ring) - ring);
        a += r * way * (0.3 + 0.5 * lot(16)) + Time * 0.07;
        p = mix(p, exp(u - ring) * 0.62 * vec2(cos(a), sin(a)), smoothstep(0.0, 0.6, Droste));
    }
    float rim = 0.0;
    vec4 cell6 = vec4(0.0);
    if (Facet > 0.01) {
        // The nearer to the edge of the eye, the smaller its lenses, and each looks a little elsewhere.
        float many = 5.0 + 6.0 * lot(17) + 1.5 * sin(Time * 0.17);
        cell6 = comb(turned(Time * 0.05 * (lot(18) - 0.5)) * wide * (1.0 + 0.5 * far) * many);
        vec2 h = abs(cell6.xy);
        float deep = 0.5 - max(h.x, dot(h, vec2(0.5, 0.8660254)));
        rim = smoothstep(0.075, 0.0, deep) * Facet;
        vec2 gaze = vec2(hash(cell6.zw), hash(cell6.zw + 4.1)) - 0.5;
        vec2 bulge = cell6.xy * (0.45 + 0.5 * dot(cell6.xy, cell6.xy));
        p = mix(p, p * 0.45 + turned(gaze.x * 1.2 + 0.4 * sin(Time * 0.3 + gaze.y * 9.0)) * bulge + 0.12 * gaze, smoothstep(0.0, 0.7, Facet));
        tint += (gaze.x * 0.3 + 0.06 * sin(Time * 0.6 + hash(cell6.zw + 8.8) * TURN)) * Facet;
    }
    float seam = 0.0;
    if (Shatter > 0.01) {
        vec2 grid = p * 3.4;
        vec2 cell = floor(grid);
        float first = 9.0, second = 9.0;
        vec2 owner = cell;
        for (int y = -1; y <= 1; y++) for (int x = -1; x <= 1; x++) {
            vec2 n = cell + vec2(x, y);
            float d = distance(grid, n + vec2(hash(n), hash(n + 7.7)));
            if (d < first) { second = first; first = d; owner = n; }
            else second = min(second, d);
        }
        vec2 away = vec2(hash(owner + 3.1), hash(owner + 5.3)) - 0.5;
        p += away * Shatter * 0.24;
        p = mat2(cos(away.x * Shatter), sin(away.x * Shatter), -sin(away.x * Shatter), cos(away.x * Shatter)) * p;
        seam = smoothstep(0.05, 0.0, second - first) * Shatter;
    }
    vec2 at = vec2(p.x / Aspect, p.y) + 0.5;

    // Focus
    float radius = Blur * 0.022 * (0.35 + 1.3 * far) + Tunnel * 0.012 * smoothstep(0.2, 0.7, far);
    vec3 color = look(at, radius);
    if (Twin > 0.01) {
        vec2 apart = vec2(0.05 + 0.012 * sin(Time * 0.7), 0.016 * sin(Time * 0.43)) * Twin;
        color = mix(color, look(at + apart, radius), 0.5);
    }

    // Edges and patterns that nobody else sees
    float brightness = dot(color, vec3(0.299, 0.587, 0.114));
    if (Prism > 0.01) color = mix(color, rainbow(brightness * 1.5 + Time * 0.09 + far * 0.45 + tint) * (0.3 + 0.9 * brightness), Prism * 0.9);
    if (abs(tint) > 0.001) color = max(turnHue(color, tint * TURN), 0.0);
    if (Neon > 0.01) {
        vec2 e = vec2(0.0022 / Aspect, 0.0022);
        vec2 slope = vec2(light(at + vec2(e.x, 0.0)) - light(at - vec2(e.x, 0.0)), light(at + vec2(0.0, e.y)) - light(at - vec2(0.0, e.y)));
        float edge = smoothstep(0.02, 0.3, length(slope));
        color = mix(color, color * 0.4 + rainbow(atan(slope.y, slope.x) / TURN + Time * 0.15 + far) * edge * 1.5, Neon);
    }
    if (Fractal > 0.01) {
        // One rule, six times over: every ring is full of rings. What the world looked like only tints it.
        vec2 z = turned(Time * 0.06 * (lot(19) < 0.5 ? -1.0 : 1.0)) * mix(wide, p, 0.18 + 0.6 * Facet) * (1.5 + 0.5 * sin(Time * 0.11 + 6.0 * lot(20)));
        vec2 rule = vec2(0.62 + 0.3 * lot(21) + 0.07 * sin(Time * 0.19), 0.38 + 0.4 * lot(22) + 0.07 * cos(Time * 0.13));
        mat2 turn = turned(0.35 * lot(23) + 0.1 * sin(Time * 0.09));
        float grown = 1.0, glow = 0.0, thread = 9.0, ring = 9.0, which = 0.0;
        for (int i = 0; i < 6; i++) {
            float d = clamp(dot(z, z), 0.08, 40.0);
            z = turn * (abs(z) / d - rule);
            grown *= max(1.0, 1.0 / d);
            float fine = smoothstep(12.0, 70.0, grown); // Too small for a pixel: without it there would be noise.
            float near = min(abs(z.x), abs(z.y)) / (1.0 + 0.25 * float(i)) + fine * 0.6;
            if (near < thread) { thread = near; which = float(i); }
            ring = min(ring, abs(length(z) - 0.55 - 0.4 * lot(24)) + fine * 0.6);
            glow += exp(-3.0 * length(z)) * (1.0 - fine);
        }
        vec3 pattern = rainbow(which * 0.13 + glow * 0.35 - Time * 0.07 + tint) * (0.18 + 0.82 * smoothstep(0.0, 0.5, ring)) * (0.45 + 0.55 * min(glow, 1.2));
        pattern *= 0.75 + 0.6 * brightness;
        pattern += rainbow(which * 0.13 + 0.45 + Time * 0.1) * smoothstep(0.07, 0.0, thread) * 0.9 + smoothstep(0.05, 0.0, ring) * 0.3;
        color = mix(color, pattern, Fractal * 0.92);
    }
    if (rim > 0.001 || Facet > 0.01) {
        // Like the skin on oil, by how flat one looks at it.
        float sheen = dot(cell6.xy, vec2(cos(Time * 0.4), sin(Time * 0.4))) + far;
        color = mix(color, color * (0.65 + 0.8 * rainbow(sheen * 1.1 + Time * 0.05)), Facet * 0.55);
        color = mix(color, rainbow(sheen + far * 2.0 - Time * 0.12) * 0.75, rim * 0.8);
    }
    if (Mandala > 0.01) {
        float a = atan(wide.y, wide.x);
        for (int i = 0; i < 3; i++) {
            float n = floor(3.0 + 7.0 * lot(10)) + floor(2.0 + 4.0 * lot(11)) * float(i), way = i == 1 ? -1.0 : 1.0;
            float petal = cos(a * n + way * Time * 0.35) * (0.5 + 0.5 * sin(Time * 0.23 + float(i)));
            float w = far * (7.0 + 4.0 * float(i)) + petal * 0.55 - Time * (0.28 + 0.12 * float(i));
            float line = smoothstep(0.16, 0.03, abs(fract(w) - 0.5)) * smoothstep(0.02, 0.14, far);
            color = mix(color, rainbow(far * 1.3 - Time * 0.1 + float(i) * 0.31), line * Mandala * 0.6);
        }
    }
    if (Eyes > 0.01) {
        vec2 q = (wide + 0.03 * vec2(sin(wide.y * 7.0 + Time), cos(wide.x * 6.0 - Time * 0.8))) * 3.4;
        vec2 cell = floor(q);
        float who = hash(cell + 2.3);
        vec2 d = q - cell - 0.5 - 0.16 * (vec2(who, hash(cell + 9.1)) - 0.5);
        d = turned((who - 0.5) * 1.4) * d;
        float open = smoothstep(0.35, 0.7, noise(cell * 3.7 + Time * 0.21)) * smoothstep(0.0, 0.1, abs(sin(Time * 0.5 + who * 40.0)) - 0.02);
        float lid = open * 0.3 * (1.0 - d.x * d.x / 0.17) * min(1.0, Eyes * 1.4);
        float inside = smoothstep(-0.005, 0.02, lid - abs(d.y));
        vec2 gaze = d - 0.09 * turned((who - 0.5) * 1.4) * normalize(-(cell + 0.5) + 0.001) * smoothstep(0.0, 0.5, length(cell + 0.5));
        float iris = length(gaze);
        vec3 eye = mix(vec3(0.93, 0.9, 0.84), rainbow(who + Time * 0.05) * (0.55 + 0.45 * sin(atan(gaze.y, gaze.x) * 26.0)), smoothstep(0.17, 0.15, iris));
        eye = mix(eye, vec3(0.01), smoothstep(0.085, 0.07, iris));
        eye = mix(eye, vec3(1.0), smoothstep(0.03, 0.015, length(gaze - vec2(0.05, 0.05))));
        float rim = smoothstep(0.05, 0.0, abs(lid - abs(d.y))) * step(0.02, open) * step(abs(d.x), 0.42);
        color = mix(mix(color, vec3(0.03, 0.0, 0.04), rim * min(1.0, Eyes * 1.5)), eye, inside * step(abs(d.x), 0.41) * min(1.0, Eyes * 1.5));
    }

    // Colour
    if (abs(Hue) > 0.002) color = max(turnHue(color, Hue * TURN), 0.0);
    float grey = dot(color, vec3(0.299, 0.587, 0.114));
    color = mix(color, vec3(grey) * vec3(0.94, 0.95, 0.9), Drain);
    color *= 1.0 - seam * 0.75;

    // Missing pieces
    if (Blind > 0.01) {
        float blot = noise(wide * 3.1 + vec2(Time * 0.05, 4.0)) * 0.7 + noise(wide * 7.3 - Time * 0.04) * 0.3;
        float gone = smoothstep(0.78 - Blind * 0.42, 0.84 - Blind * 0.36, blot);
        // The brain fills the hole with its surroundings.
        if (gone > 0.002) color = mix(color, look(at + vec2(0.09, 0.05), 0.06) * 0.6 + 0.05 * hash(floor(texCoord * 220.0) + floor(Time * 8.0)), gone);
    }
    if (abs(Neglect) > 0.01) {
        float side = smoothstep(0.02, 0.3, c.x * sign(Neglect) + 0.05 * sin(c.y * 7.0 + Time * 0.4)) * abs(Neglect);
        if (side > 0.002) color = mix(color, vec3(dot(look(vec2(0.5 - sign(Neglect) * 0.02, at.y), 0.05), vec3(0.33))) * 0.5, side);
    }

    // Light that is not there
    if (Aura > 0.01) {
        vec2 q = wide - vec2(0.09, 0.03);
        float angle = atan(q.y, q.x);
        float size = 0.1 + 0.42 * fract(Time * 0.012);
        float zig = abs(fract(angle * 3.6) - 0.5) * 0.07;
        float ring = abs(length(q) + zig - size);
        float crescent = smoothstep(-0.3, 0.7, cos(angle - 0.5));
        float bars = step(0.5, fract(angle * 7.2 + floor(Time * 7.0) * 0.5));
        float band = smoothstep(0.028, 0.012, ring) * crescent * Aura;
        vec3 shimmer = mix(vec3(0.05), mix(vec3(1.0), vec3(0.55, 0.75, 1.0), bars), step(0.45, fract(ring * 60.0 + bars * 0.5)));
        float within = smoothstep(size, size - 0.08, length(q)) * crescent * Aura * 0.8;
        if (within > 0.002) color = mix(color, look(at, 0.04) * 0.7, within);
        color = mix(color, shimmer, band);
    }
    if (Flash > 0.01) {
        vec2 grid = floor(texCoord * vec2(Aspect, 1.0) * 90.0);
        float spark = step(1.0 - 0.012 * Flash, hash(grid + floor(Time * 5.0)));
        color += spark * vec3(0.9, 0.95, 1.0) + Flash * Flash * 0.45 * grey;
    }
    if (Snow > 0.01) color = mix(color, vec3(hash(floor(texCoord * vec2(Aspect, 1.0) * 260.0) + fract(Time) * 91.0)), Snow * 0.35);

    float edge = smoothstep(0.92 - Tunnel * 0.86, 1.05 - Tunnel * 0.62, far + 0.02 * Beat);
    color *= 1.0 - edge * min(1.0, Tunnel * 2.0);

    float vivid = max(Facet, Fractal);
    if (vivid > 0.01) color = clamp(mix(vec3(dot(color, vec3(0.299, 0.587, 0.114))), color, 1.0 + 0.6 * vivid) * (1.0 + 0.3 * vivid), 0.0, 1.0);

    if (Echo > 0.01) {
        // What was there a moment ago comes closer, turns, and is not the colour it was.
        vec2 q = turned(0.02 * Drift * sin(Time * 0.27)) * wide * (1.0 - 0.03 * Drift * (0.6 + 0.4 * sin(Time * 0.19)));
        vec3 old = max(turnHue(texture(Before, clamp(vec2(q.x / Aspect, q.y) + 0.5, 0.001, 0.999)).rgb, 0.16 * Drift), 0.0);
        color = mix(color, old, max(Echo, Hold));
    } else if (Hold > 0.001) color = mix(color, texture(Before, texCoord).rgb, Hold);

    if (Prism > 0.01) { // Echoes wash out. What is colourful already gets no more, or it would run away into flat areas.
        float colourful = max(max(color.r, color.g), color.b) - min(min(color.r, color.g), color.b);
        color = clamp(mix(vec3(dot(color, vec3(0.299, 0.587, 0.114))), color, 1.0 + 0.26 * Prism * max(0.0, 1.0 - 1.45 * colourful)), 0.0, 1.0);
    }

    if (Lids > 0.001) {
        float open = (1.0 - Lids) * 0.75 * (1.0 - c.x * c.x * 1.6);
        color *= smoothstep(open + 0.03, open - 0.05, abs(c.y + 0.02));
    }
    fragColor = vec4(color, 1.0);
}
