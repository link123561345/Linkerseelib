#version 330
#extension GL_ARB_separate_shader_objects : require

// A Schwarzschild black hole: rays are bent step by step, and the thin disk is lit where they cross its plane.
// Inside trace() lengths are measured in horizon radii.

uniform sampler2D SceneSampler;
uniform sampler2D DepthSampler;
uniform sampler2D DataSampler;

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

const float INNER = 2.25;
const float WIND = 14.0;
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

float hash(vec3 p) {
    p = fract(p * 0.3183099 + vec3(0.11, 0.23, 0.37));
    p *= 17.0;
    return fract(p.x * p.y * p.z * (p.x + p.y + p.z));
}

float noise(vec3 x) {
    vec3 i = floor(x);
    vec3 f = fract(x);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(mix(hash(i), hash(i + vec3(1, 0, 0)), f.x), mix(hash(i + vec3(0, 1, 0)), hash(i + vec3(1, 1, 0)), f.x), f.y),
            mix(mix(hash(i + vec3(0, 0, 1)), hash(i + vec3(1, 0, 1)), f.x), mix(hash(i + vec3(0, 1, 1)), hash(i + vec3(1, 1, 1)), f.x), f.y),
            f.z);
}

vec3 temperature(float t, float heat) {
    vec3 colour = mix(vec3(1.0, 0.74, 0.36), vec3(1.0, 0.36, 0.035), smoothstep(0.0, 0.2, t));
    colour = mix(colour, vec3(0.88, 0.14, 0.008), smoothstep(0.2, 0.6, t));
    colour = mix(colour, vec3(0.42, 0.025, 0.002), smoothstep(0.6, 1.0, t));
    return mix(colour, vec3(0.55, 0.74, 1.0), heat * (1.0 - 0.55 * t));
}

// rgb is the light given off, a is how much of what lies behind it hides.
vec4 disk(vec3 at, vec3 ray, Hole h) {
    float r = length(at);
    if (r < INNER || r > h.outer) return vec4(0.0);
    float t = (r - INNER) / (h.outer - INNER);

    vec3 side = normalize(cross(h.normal, vec3(0.0, 0.0, 1.0)));
    vec3 ahead = cross(h.normal, side);
    float phi = atan(dot(at, ahead), dot(at, side));
    float omega = 6.0 * pow(r, -1.5);

    // Inner gas orbits faster and would wind the pattern up for ever, so two copies take turns.
    float streaks = 0.0;
    for (int k = 0; k < 2; k++) {
        float phase = fract(h.spin / WIND + 0.5 * float(k));
        float angle = phi - (phase - 0.5) * WIND * omega - h.spin * 0.22;
        vec3 p = vec3(cos(angle) * 2.0, sin(angle) * 2.0, r * 2.3 + float(k) * 17.0 + h.seed);
        float n = noise(p) * 0.5 + noise(p * vec3(2.0, 2.0, 2.3)) * 0.3 + noise(p * vec3(3.7, 3.7, 5.1)) * 0.2;
        streaks += n * (1.0 - abs(2.0 * phase - 1.0));
    }
    float rings = noise(vec3(r * 5.5 + h.seed, 0.5, 0.5));
    float density = (0.12 + smoothstep(0.28, 0.72, streaks)) * (0.45 + 1.0 * rings);
    float edge = smoothstep(INNER, INNER + 0.3, r) * (1.0 - smoothstep(0.68, 1.0, t));

    // The side coming towards the viewer is brighter.
    float beta = 0.48 * sqrt(INNER / r);
    float doppler = sqrt(1.0 - beta * beta) / (1.0 - beta * dot(normalize(cross(h.normal, at)), -ray));
    float boost = clamp(doppler * doppler * doppler, 0.35, 3.2);

    float power = 2.5 * pow(INNER / r, 0.85) * boost * density * edge * h.bright;
    vec3 colour = temperature(t, h.heat);
    colour = mix(colour, vec3(1.0, 0.93, 0.80), clamp((boost - 1.4) * 0.3, 0.0, 0.45) * (1.0 - t));
    return vec4(colour * power, clamp(edge * density * 1.3, 0.0, 0.97) * clamp(h.bright, 0.0, 1.0));
}

void trace(Hole h, vec3 origin, vec3 dir, float sceneDist, inout vec3 light, inout float through,
        inout vec3 bentDir, inout float bentAt) {
    if (h.rs <= 0.001) return;
    float reach = max(h.outer * 1.25, 15.0);
    vec3 p = (origin - h.centre) / h.rs;
    float b = dot(p, dir);
    float disc = b * b - dot(p, p) + reach * reach;
    if (disc <= 0.0 || -b + sqrt(disc) <= 0.0) return;
    float enter = max(-b - sqrt(disc), 0.0);
    float walked = enter * h.rs;
    if (walked > sceneDist) return;
    p += dir * enter;

    vec3 v = dir;
    vec3 momentum = cross(p, v);
    float h2 = dot(momentum, momentum);
    vec3 own = vec3(0.0);
    float clear = 1.0;
    bool escaped = false;
    vec3 warm = mix(vec3(1.0, 0.50, 0.16), vec3(0.5, 0.7, 1.0), h.heat);

    for (int i = 0; i < 220; i++) {
        float r2 = dot(p, p);
        float r = sqrt(r2);
        if (r < 1.0) break;
        if (r > reach && dot(p, v) > 0.0) {
            escaped = true;
            break;
        }
        float dt = clamp(r * 0.085, 0.045, 2.0);
        // Past a block nothing is lit any more; the ray is only followed to see where it ends up.
        float open = step(walked, sceneDist);
        v -= 1.5 * h2 * p / (r2 * r2 * r) * dt;
        vec3 q = p + v * dt;

        float s0 = dot(p, h.normal);
        float s1 = dot(q, h.normal);
        if (s0 * s1 < 0.0 && h.outer > INNER && walked + dt * h.rs * s0 / (s0 - s1) < sceneDist) {
            vec4 gas = disk(mix(p, q, s0 / (s0 - s1)), normalize(v), h);
            own += clear * gas.rgb;
            clear *= 1.0 - gas.a;
        }

        // Glow: the photon sphere, a faint corona and the haze that hugs the disk.
        float ring = exp(-(r - 1.55) * (r - 1.55) * 3.0);
        own += open * clear * warm * (ring * 0.07 + 0.0022 * exp(-r * 0.22)) * dt * min(h.bright + 0.25, 1.6);
        float radial = sqrt(max(r2 - s0 * s0, 0.0));
        if (radial > INNER && radial < h.outer) {
            float t = (radial - INNER) / (h.outer - INNER);
            own += open * clear * temperature(t, h.heat) * exp(-s0 * s0 * 3.0) * (1.0 - t * 0.7) * dt * 0.085 * h.bright;
        }
        if (h.jet > 0.01) {
            float axial = abs(s0);
            float width = 0.22 + axial * 0.07;
            float core = exp(-max(r2 - s0 * s0, 0.0) / (width * width));
            if (core > 0.002) {
                float flow = 0.35 + 1.3 * noise(vec3(axial * 0.9 - h.spin * 7.0, p.x * 1.7, p.z * 1.7));
                own += open * clear * vec3(0.42, 0.62, 1.0) * core * flow * smoothstep(1.0, 2.2, axial) * exp(-axial * 0.11)
                        * h.jet * dt * 0.55;
            }
        }

        p = q;
        walked += dt * h.rs;
    }
    // Whatever neither got away nor hit a block first fell in.
    if (!escaped && walked < sceneDist) clear = 0.0;

    light = own + clear * light;
    through *= clear;
    if (escaped) {
        float keep = smoothstep(reach * 0.22, reach * 0.72, sqrt(h2));
        bentDir = normalize(mix(normalize(v), dir, keep));
        bentAt = length(h.centre);
    }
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

// The shock wave, the sparks and the afterglow; all of it is light added on top.
void blast(Hole h, mat4 viewProjection, vec3 origin, vec3 dir, float sceneDist, float aspect,
        inout vec3 light, inout vec2 uv) {
    vec3 c = h.centre - origin;
    float along = dot(c, dir);
    float away = length(cross(c, dir));
    vec4 clip = viewProjection * vec4(h.centre, 1.0);

    if (h.wave >= 0.0) {
        bool burst = h.burst >= 0.0;
        float strength = burst ? 1.0 : 0.55;
        float size = h.radius * (burst ? 0.8 + 9.0 * (1.0 - exp(-h.wave * 1.4)) : 0.4 + 7.0 * (1.0 - exp(-h.wave * 2.0)));
        float fade = exp(-h.wave * (burst ? 1.15 : 1.9)) * strength;
        if (along > 0.0) {
            float band = (away - size) / (0.07 * size + 0.12);
            float shell = exp(-band * band) + 0.22 * pow(min(away / size, 1.0), 6.0) * step(away, size);
            float depth = along - sqrt(max(size * size - away * away, 0.0));
            if (depth < sceneDist) {
                vec3 colour = mix(vec3(0.62, 0.80, 1.0), vec3(1.0, 0.38, 0.08), smoothstep(0.05, 0.8, h.wave));
                light += colour * shell * fade * 2.4;
            }
            if (clip.w > 0.0) {
                vec2 centreUv = clip.xy / clip.w * 0.5 + 0.5;
                float bend = exp(-pow((away - size) / (0.16 * size + 0.4), 2.0));
                uv -= normalize(texCoord - centreUv + 1.0e-5) * bend * 0.035 * fade;
            }
        }
        float denom = dot(dir, h.normal);
        if (abs(denom) > 0.001) {
            float t = dot(c, h.normal) / denom;
            if (t > 0.0 && t < sceneDist) {
                float radial = length(dir * t - c);
                float reach = size * 1.45;
                float ring = exp(-pow((radial - reach) / (0.06 * reach + 0.15), 2.0))
                        + 0.18 * exp(-pow((radial - reach * 0.8) / (0.2 * reach + 0.2), 2.0));
                light += vec3(1.0, 0.62, 0.28) * ring * fade * 1.6;
            }
        }
    }

    if (h.burst >= 0.0 && along > -h.radius * 4.0) {
        float since = h.burst;
        float spread = 1.0 - exp(-since * 1.5);
        if (away < h.radius * (2.0 + 15.0 * spread)) {
            float size = h.radius * 0.085 * max(1.0 - since / 3.4, 0.0);
            for (int i = 0; i < 88; i++) {
                vec3 way = normalize(vec3(hash(vec3(i, h.seed, 1.0)), hash(vec3(i, h.seed, 2.0)),
                        hash(vec3(i, h.seed, 3.0))) * 2.0 - 1.0 + 1.0e-4);
                float speed = h.radius * (3.0 + 11.0 * hash(vec3(i, h.seed, 4.0)));
                vec3 spark = c + way * speed * spread;
                // Each spark drags a short trail behind it.
                vec3 tail = way * speed * spread * 0.14 * exp(-since * 0.9);
                for (int k = 0; k < 3; k++) {
                    vec3 point = spark - tail * float(k) * 0.5;
                    float s = dot(point, dir);
                    if (s <= 0.0 || s > sceneDist) continue;
                    float miss = dot(point - dir * s, point - dir * s);
                    float part = size * (1.0 - 0.28 * float(k));
                    vec3 colour = mix(vec3(0.75, 0.88, 1.0), vec3(1.0, 0.50, 0.12), smoothstep(0.1, 1.2, since + 0.2 * float(k)));
                    light += colour * part * part / (miss + part * part * 0.3) * 0.55 * exp(-miss / (part * part * 30.0));
                }
            }
        }
        if (along > 0.0 && along - h.radius < sceneDist) {
            float wide = h.radius * (0.5 + 2.8 * spread);
            vec3 q = dir * along / h.radius * 1.8 + h.seed;
            float cloud = 0.15 + 1.9 * pow(noise(q + since * 0.4) * 0.65 + noise(q * 2.7 - since * 0.7) * 0.35, 2.0);
            light += mix(vec3(1.0, 0.88, 0.70), vec3(0.75, 0.20, 0.55), smoothstep(0.1, 1.4, since))
                    * exp(-away * away / (wide * wide)) * cloud * exp(-since * 1.1) * 2.8
                    + vec3(0.8, 0.9, 1.0) * exp(-away * away / (h.radius * h.radius * 0.015)) * exp(-since * 1.3) * 2.0;
        }
    }

    if (h.flare > 0.002 && clip.w > 0.0) {
        vec2 centreUv = clip.xy / clip.w * 0.5 + 0.5;
        vec2 off = (texCoord - centreUv) * vec2(aspect, 1.0);
        float apparent = clamp(h.radius / max(length(c), 1.0), 0.02, 0.4);
        float d = length(off);
        float core = exp(-d * d / (apparent * apparent * 0.02)) * 3.0 + apparent * 0.035 / (d + 0.012) * exp(-d / (apparent * 2.5));
        float spikes = exp(-abs(off.y) * 420.0) * exp(-abs(off.x) / (apparent * 2.2))
                + exp(-abs(off.x) * 420.0) * exp(-abs(off.y) / (apparent * 1.1));
        // Dimmed, not hidden, when something stands in front of it.
        float seen = along - h.radius < sceneDist ? 1.0 : 0.15;
        light += vec3(0.75, 0.85, 1.0) * (core + spikes * 0.9) * h.flare * seen;
    }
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

void main() {
    mat4 inverseViewProjection = matrix(0);
    mat4 viewProjection = matrix(16);
    bool zeroToOne = value(33) > 0.5;
    int count = int(value(34) + 0.5);
    float flash = value(35);
    vec2 size = vec2(textureSize(SceneSampler, 0));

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

    vec3 light = vec3(0.0);
    float through = 1.0;
    vec3 bentDir = dir;
    float bentAt = -1.0;
    Hole holes[4];
    for (int i = 0; i < count; i++) {
        holes[i] = hole(i);
        trace(holes[i], origin, dir, sceneDist, light, through, bentDir, bentAt);
    }

    vec2 uv = texCoord;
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
    float dim = 1.0;
    for (int i = 0; i < count; i++) {
        blast(holes[i], viewProjection, origin, dir, sceneDist, size.x / size.y, light, uv);
        dim *= darkness(holes[i], origin, dir, sceneDist);
    }

    // The shock wave has moved uv by now; the lens moves it too.
    vec2 shock = uv - texCoord;
    vec3 behind = mix(texture(SceneSampler, clamp(texCoord + shock, 0.0, 1.0)).rgb,
            texture(SceneSampler, clamp(lensed + shock, 0.0, 1.0)).rgb, lens) * through * dim;
    vec3 shine = 1.0 - exp(-light * 1.15);
    vec3 colour = behind + shine * (1.0 - behind);
    float mask = max(shine.r, max(shine.g, shine.b));
    colour = mix(colour, vec3(1.0, 0.94, 0.88), clamp(flash, 0.0, 0.92));
    fragColor = vec4(colour, mask);
}
