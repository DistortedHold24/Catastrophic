#version 150

in vec3 Position;
in vec2 UV0;

uniform float Time;
uniform float Seed;

out vec2 texCoord;
flat out vec4 lots[7];
flat out vec3 creases[4];

float lot(float which) {
    return fract(sin(Seed * 91.7 + which * 37.31) * 4375.85);
}

void main() {
    gl_Position = vec4(Position.xy, 0.0, 1.0);
    texCoord = UV0;
    for (int i = 0; i < 7; i++) {
        float n = float(i) * 4.0;
        lots[i] = vec4(lot(n), lot(n + 1.0), lot(n + 2.0), lot(n + 3.0));
    }
    // How far, and by which angle, each fold goes.
    for (int i = 0; i < 4; i++) {
        float angle = 0.25 + 0.6 * lot(7.0) + 0.12 * sin(Time * 0.11 + float(i));
        creases[i] = vec3(0.13 + 0.14 * lot(6.0) + 0.07 * sin(Time * 0.23 + float(i) * 1.7), sin(angle), cos(angle));
    }
}
