#version 330
#extension GL_ARB_separate_shader_objects : require

// Jets of burning gas, marched through their volume. Positions are in blocks, relative to the camera.
uniform sampler2D SceneSampler;
uniform sampler2D DepthSampler;
uniform sampler2D DataSampler;

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

const int JETS_AT = 20;
const int PER_JET = 9;
const float FAR = 1.0e7;
const int STEPS = 44;

float value(int i) {
    uvec4 b = uvec4(texelFetch(DataSampler, ivec2(i, 0), 0) * 255.0 + 0.5);
    return uintBitsToFloat((b.r << 24) | (b.g << 16) | (b.b << 8) | b.a);
}

vec3 unproject(mat4 inv, vec2 ndc, float z) {
    vec4 q = inv * vec4(ndc, z, 1.0);
    return q.xyz / q.w;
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

float turbulence(vec3 p) {
    return noise(p) * 0.55 + noise(p * 2.13 + 7.1) * 0.3 + noise(p * 4.37 + 3.3) * 0.15;
}

// White-yellow in the heart, then orange, deep red and finally soot.
vec3 fire(float heat) {
    vec3 c = mix(vec3(0.05, 0.035, 0.03), vec3(0.62, 0.07, 0.0), smoothstep(0.08, 0.3, heat));
    c = mix(c, vec3(1.0, 0.36, 0.02), smoothstep(0.28, 0.52, heat));
    c = mix(c, vec3(1.0, 0.72, 0.16), smoothstep(0.5, 0.74, heat));
    return mix(c, vec3(1.0, 0.97, 0.82), smoothstep(0.74, 1.0, heat));
}

void main() {
    mat4 inv;
    for (int column = 0; column < 4; column++) {
        for (int row = 0; row < 4; row++) inv[column][row] = value(column * 4 + row);
    }
    float time = value(16);
    bool zeroToOne = value(17) > 0.5;
    int count = int(value(18) + 0.5);

    vec2 ndc = texCoord * 2.0 - 1.0;
    vec3 a = unproject(inv, ndc, 0.7);
    vec3 b = unproject(inv, ndc, 0.3);
    if (dot(b, b) < dot(a, a)) {
        vec3 swap = a;
        a = b;
        b = swap;
    }
    vec3 dir = normalize(b - a);
    vec3 origin = a - dir * dot(a, dir);

    float scene = FAR;
    float depth = texture(DepthSampler, texCoord).r;
    if (depth > 0.0 && depth < 1.0) {
        vec4 q = inv * vec4(ndc, zeroToOne ? depth : depth * 2.0 - 1.0, 1.0);
        if (q.w > 1.0e-7) scene = length(q.xyz / q.w - origin);
    }

    vec3 emitted = vec3(0.0);
    float through = 1.0;
    float haze = 0.0;
    vec3 lamp = vec3(0.0);
    float jitter = hash(vec3(gl_FragCoord.xy, fract(time) * 60.0));

    for (int n = 0; n < count; n++) {
        int at = JETS_AT + n * PER_JET;
        vec3 start = vec3(value(at), value(at + 1), value(at + 2));
        vec3 way = vec3(value(at + 3), value(at + 4), value(at + 5));
        float len = value(at + 6);
        float power = value(at + 7);
        float seed = value(at + 8);

        // Light on whatever stands near the fire.
        if (scene < 64.0) {
            vec3 to = origin + dir * scene - (start + way * len * 0.6);
            float flicker = 0.85 + 0.3 * noise(vec3(time * 13.0, seed, 0.0));
            lamp += vec3(1.0, 0.46, 0.13) * power * flicker * len * 0.22 / (1.0 + dot(to, to) * 0.55);
        }

        float reach = len * 0.22 + 0.45;
        vec3 middle = start + way * len * 0.5;
        float bound = len * 0.5 + reach;
        vec3 oc = origin - middle;
        float half_b = dot(oc, dir);
        float disc = half_b * half_b - dot(oc, oc) + bound * bound;
        if (disc <= 0.0) continue;
        float t0 = max(-half_b - sqrt(disc), 0.0);
        float t1 = min(-half_b + sqrt(disc), scene);
        if (t1 <= t0) continue;

        float step = (t1 - t0) / float(STEPS);
        for (int i = 0; i < STEPS; i++) {
            vec3 p = origin + dir * (t0 + step * (float(i) + jitter));
            vec3 rel = p - start;
            float along = dot(rel, way);
            float u = along / len;
            if (u < 0.0 || u > 1.25) continue;
            vec3 across = rel - way * along;
            // The tail lifts: hot gas rises once it has lost its speed.
            across.y -= u * u * len * 0.07;
            float wide = 0.045 + len * 0.2 * pow(u, 0.85);
            if (length(across) > wide * 2.0) continue;

            vec3 flow = across * (5.0 / (0.4 + u * 1.6)) + way * (along * 2.6 - time * 17.0) + seed;
            float n1 = turbulence(flow);
            float n2 = noise(flow * 1.7 + vec3(0.0, -time * 6.0, 0.0));
            float r = length(across + (vec3(n1, n2, noise(flow.zxy)) - 0.5) * wide * 1.5 * min(1.0, u * 3.0)) / wide;
            float body = smoothstep(1.05, 0.25, r) * smoothstep(0.0, 0.035, u)
                    * (1.0 - smoothstep(0.7, 1.15, u + (n1 - 0.5) * 0.8));
            // Gaps open towards the end, breaking the jet into tongues.
            body *= smoothstep(u * 0.55 - 0.12, u * 0.55 + 0.2, n1);
            float density = body * power;
            // Watched from outside, fire right against the lens is thinned so it does not wipe out the picture.
            if (length(start) > 1.6) density *= smoothstep(0.4, 3.0, t0 + step * float(i));
            if (density <= 0.002) continue;

            float heat = clamp((1.0 - u * 0.9) * (1.15 - r * 0.6) + (n2 - 0.5) * 0.55, 0.0, 1.0);
            vec3 colour = fire(heat);
            // Unburnt gas is blue right at the nozzle.
            colour = mix(colour, vec3(0.25, 0.55, 1.0), smoothstep(0.13, 0.0, u) * smoothstep(0.2, 0.7, r));
            float soot = smoothstep(0.62, 1.0, u) * (1.0 - heat);
            float alpha = 1.0 - exp(-density * step * mix(5.0, 3.0, soot));
            emitted += through * alpha * colour * mix(1.75, 0.5, soot);
            through *= 1.0 - alpha * mix(0.55, 0.85, soot);
            haze += density * step;
            if (through < 0.03) break;
        }
    }

    // Hot air bends what is seen through it.
    vec2 wobble = vec2(noise(vec3(texCoord * 38.0, time * 9.0)), noise(vec3(texCoord * 38.0 + 17.0, time * 9.0))) - 0.5;
    vec2 uv = clamp(texCoord + wobble * min(haze, 1.2) * 0.018, 0.0, 1.0);
    vec3 behind = texture(SceneSampler, uv).rgb;
    behind *= 1.0 + min(lamp, vec3(1.3));
    vec3 shine = 1.0 - exp(-emitted * 1.35);
    fragColor = vec4(behind * through + shine * (1.0 - behind * through * 0.6), 1.0);
}
