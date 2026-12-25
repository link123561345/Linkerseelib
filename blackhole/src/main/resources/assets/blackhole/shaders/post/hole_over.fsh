#version 330
#extension GL_ARB_separate_shader_objects : require

// The sharp half of a black hole: the background seen through bent space, the dark around the hole, the flash,
// and on top of it the light that hole.fsh traced.
uniform sampler2D SceneSampler;
uniform sampler2D DepthSampler;
uniform sampler2D DataSampler;
uniform sampler2D TraceSampler;

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

const float FAR = 1.0e7;
const int HOLES_AT = 36;
const int PER_HOLE = 17;

struct Hole {
    vec3 centre;
    float rs, outer, bright, heat, spin, jet, flare, wave, burst, radius, seed;
    vec3 normal;
};

float value(int i) {
    uvec4 b = uvec4(texelFetch(DataSampler, ivec2(i, 0), 0) * 255.0 + 0.5);
    return uintBitsToFloat((b.r << 24) | (b.g << 16) | (b.b << 8) | b.a);
}

mat4 matrix(int at) {
    mat4 m;
    for (int column = 0; column < 4; column++) {
        for (int row = 0; row < 4; row++) m[column][row] = value(at + column * 4 + row);
    }
    return m;
}

Hole hole(int i) {
    int at = HOLES_AT + i * PER_HOLE;
    return Hole(vec3(value(at), value(at + 1), value(at + 2)), value(at + 3), value(at + 4), value(at + 5),
            value(at + 6), value(at + 7), value(at + 8), value(at + 9), value(at + 10), value(at + 11),
            value(at + 12), value(at + 13), vec3(value(at + 14), value(at + 15), value(at + 16)));
}

vec3 unproject(mat4 inverseViewProjection, vec2 ndc, float z) {
    vec4 q = inverseViewProjection * vec4(ndc, z, 1.0);
    return q.xyz / q.w;
}

float distanceAt(mat4 inverseViewProjection, vec2 uv, bool zeroToOne, vec3 origin, vec3 dir) {
    float depth = texture(DepthSampler, uv).r;
    if (depth <= 0.0 || depth >= 1.0) return FAR;
    vec4 q = inverseViewProjection * vec4(uv * 2.0 - 1.0, zeroToOne ? depth : depth * 2.0 - 1.0, 1.0);
    if (q.w <= 1.0e-7) return FAR;
    return length(q.xyz / q.w - origin);
}

// Space around a hole goes dark, which lets the disk stand out against any sky.
float darkness(Hole h, vec3 origin, vec3 dir, float sceneDist) {
    if (h.rs <= 0.001) return 1.0;
    vec3 c = h.centre - origin;
    float along = dot(c, dir);
    if (along <= 0.0) return 1.0;
    float impact = length(cross(c, dir)) / h.rs;
    float behind = smoothstep(along * 0.75, along * 1.05, sceneDist);
    float strength = 0.9 * clamp(h.bright, 0.0, 1.0);
    return 1.0 - strength * behind * (1.0 - smoothstep(2.6, max(h.outer * 1.35, 9.0), impact));
}

float mirror(float x) {
    return 1.0 - abs(1.0 - mod(x, 2.0));
}

// The angle a ray is turned by when it passes a hole at this distance, in horizon radii: the weak-field series
// far out, the logarithmic limit near the photon sphere.
float deflection(float impact) {
    float far = 2.0 / impact + 2.95 / (impact * impact);
    float near = -log(max(impact / 2.598 - 1.0, 1.0e-3)) - 0.40;
    return min(max(far, impact < 5.2 ? near : 0.0), 3.0);
}

void main() {
    mat4 inverseViewProjection = matrix(0);
    mat4 viewProjection = matrix(16);
    bool zeroToOne = value(33) > 0.5;
    int count = int(value(34) + 0.5);
    float flash = value(35);

    vec2 ndc = texCoord * 2.0 - 1.0;
    vec3 a = unproject(inverseViewProjection, ndc, 0.7);
    vec3 b = unproject(inverseViewProjection, ndc, 0.3);
    if (dot(b, b) < dot(a, a)) {
        vec3 swap = a;
        a = b;
        b = swap;
    }
    vec3 dir = normalize(b - a);
    vec3 origin = a - dir * dot(a, dir);
    float sceneDist = distanceAt(inverseViewProjection, texCoord, zeroToOne, origin, dir);

    vec3 bentDir = dir;
    float bentAt = -1.0;
    vec2 shock = vec2(0.0);
    float dim = 1.0;
    for (int i = 0; i < count; i++) {
        Hole h = hole(i);
        vec3 c = h.centre - origin;
        float along = dot(c, dir);
        if (h.rs > 0.001 && along > 0.0 && along < sceneDist) {
            vec3 inward = c - dir * along;
            float impact = max(length(inward) / h.rs, 2.6);
            float reach = max(h.outer * 1.25, 15.0);
            float keep = smoothstep(reach * 0.22, reach * 0.72, impact);
            float angle = deflection(impact) * (1.0 - keep);
            if (angle > 0.001) {
                bentDir = normalize(bentDir * cos(angle) + normalize(inward + 1.0e-5) * sin(angle));
                bentAt = length(h.centre);
            }
        }
        if (h.wave >= 0.0 && along > 0.0) {
            vec4 clip = viewProjection * vec4(h.centre, 1.0);
            if (clip.w > 0.0) {
                bool burst = h.burst >= 0.0;
                float size = h.radius * (burst ? 0.8 + 9.0 * (1.0 - exp(-h.wave * 1.4)) : 0.4 + 7.0 * (1.0 - exp(-h.wave * 2.0)));
                float fade = exp(-h.wave * (burst ? 1.15 : 1.9)) * (burst ? 1.0 : 0.55);
                float away = length(cross(c, dir));
                float bend = exp(-pow((away - size) / (0.16 * size + 0.4), 2.0));
                shock -= normalize(texCoord - (clip.xy / clip.w * 0.5 + 0.5) + 1.0e-5) * bend * 0.035 * fade;
            }
        }
        dim *= darkness(h, origin, dir, sceneDist);
    }

    vec2 lensed = texCoord;
    float lens = 0.0;
    if (bentAt >= 0.0) {
        vec4 clip = viewProjection * vec4(bentDir, 0.0);
        if (clip.w > 1.0e-5) {
            vec2 target = clip.xy / clip.w * 0.5 + 0.5;
            target = vec2(mirror(target.x), mirror(target.y));
            // Something standing in front of the hole must not show up inside the lens.
            float depth = distanceAt(inverseViewProjection, target, zeroToOne, origin, dir);
            lensed = target;
            lens = smoothstep(bentAt * 0.7, bentAt * 0.95, depth) * smoothstep(bentAt * 0.85, bentAt * 1.15, sceneDist);
        }
    }

    vec4 traced = texture(TraceSampler, texCoord);
    vec3 behind = mix(texture(SceneSampler, clamp(texCoord + shock, 0.0, 1.0)).rgb,
            texture(SceneSampler, clamp(lensed + shock, 0.0, 1.0)).rgb, lens) * traced.a * dim;
    vec3 colour = behind + traced.rgb * (1.0 - behind);
    float mask = max(traced.r, max(traced.g, traced.b));
    colour = mix(colour, vec3(1.0, 0.94, 0.88), clamp(flash, 0.0, 0.92));
    fragColor = vec4(colour, mask);
}
