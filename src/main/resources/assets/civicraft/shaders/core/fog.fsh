#version 150

// Niebla de guerra. Averigua a que casilla pertenece cada pixel a partir de su profundidad: asi cubre el
// relieve y las unidades sin dibujar nada en el mundo.

uniform sampler2D Scene;
uniform sampler2D Depth;
// Un pixel por casilla: 0 sin explorar, 0.5 explorada, 1 a la vista.
uniform sampler2D Tiles;
uniform sampler2D Paper;

uniform mat4 ViewProj;
uniform mat4 InvViewProj;
uniform vec3 Eye;
uniform float PaperX; // X del ojo para el dibujo del papel, que no se repite con el tablero
uniform vec2 Levels;  // Y del suelo y Y por debajo de la cual aun no hay bloques

in vec2 texCoord;

out vec4 fragColor;

// Medidas de HexGrid.
const float TILE_WIDTH = 16.0;
const float ROW_SPACING = 14.0;
// Con menos, el borde entre casillas es mas difuso.
const float SHARPNESS = 0.035;

float tile(int col, int row) {
    ivec2 size = textureSize(Tiles, 0);
    return texelFetch(Tiles, ivec2(((col % size.x) + size.x) % size.x, clamp(row, 0, size.y - 1)), 0).r * 2.0;
}

float knownAt(vec2 at) {
    int guess = int(floor(at.y / ROW_SPACING));
    float sum = 0.0;
    float total = 0.0;
    for (int row = guess - 1; row <= guess + 1; row++) {
        float shift = (row & 1) == 0 ? 0.5 : 1.0;
        int west = int(floor(at.x / TILE_WIDTH - shift));
        for (int col = west; col <= west + 1; col++) {
            vec2 d = at - vec2((float(col) + shift) * TILE_WIDTH, (float(row) + 0.5) * ROW_SPACING);
            float weight = exp(-dot(d, d) * SHARPNESS);
            sum += weight * tile(col, row);
            total += weight;
        }
    }
    return sum / total;
}

void main() {
    float depth = texture(Depth, texCoord).r;
    vec4 point = InvViewProj * vec4(texCoord * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    vec3 ray = point.xyz / point.w;
    vec3 ground = ray * ((Levels.x - Eye.y) / ray.y);
    vec3 hit = Eye.y + ray.y < Levels.y ? ground : ray;

    float known = knownAt(Eye.xz + hit.xz);
    float explored = min(known, 1.0);
    float visible = clamp(known - 1.0, 0.0, 1.0);

    vec3 color = texture(Scene, texCoord).rgb;
    float grey = dot(color, vec3(0.30, 0.59, 0.11));
    color = mix(mix(vec3(grey), color, 0.35) * vec3(0.60, 0.64, 0.74), color, smoothstep(0.1, 0.9, visible));

    // El papel de los mapas del juego, sin sus bordes, en espejo para que no se noten las juntas.
    vec2 sheet = (vec2(PaperX, Eye.z) + ground.xz) / 192.0;
    vec3 paper = texture(Paper, abs(fract(sheet) * 2.0 - 1.0) * 0.75 + 0.125).rgb;
    paper *= mix(vec3(0.90), vec3(0.42, 0.30, 0.20), smoothstep(0.0, 0.5, explored));

    float uncovered = smoothstep(0.47, 0.53, explored);
    fragColor = vec4(mix(paper, color, uncovered), 1.0);

    // Lo que se dibuje despues debe ver el papel como un suelo liso, no el relieve que esconde.
    vec4 floorAt = ViewProj * vec4(ground, 1.0);
    gl_FragDepth = uncovered < 0.5 ? floorAt.z / floorAt.w * 0.5 + 0.5 : depth;
}
