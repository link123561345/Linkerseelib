#version 330
#extension GL_ARB_separate_shader_objects : require

// Jets of burning gas, marched through their volume into a small target: rgb is the light, a is what shows
// through. Positions are in blocks, relative to the camera.
uniform sampler2D DepthSampler;
uniform sampler2D DataSampler;
uniform sampler2D NoiseSampler;

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

const int JETS_AT = 20;
const int PER_JET = 9;
const float FAR = 1.0e7;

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

// Value noise read from a texture: red and green hold two neighbouring slices of the volume.
float noise(vec3 x) {
    vec3 i = floor(x);
    vec3 f = fract(x);
    f = f * f * (3.0 - 2.0 * f);
    vec2 at = i.xy + vec2(37.0, 17.0) * i.z + f.xy;
    vec2 rg = textureLod(NoiseSampler, fract((at + 0.5) / 256.0), 0.0).rg;
    return mix(rg.x, rg.y, f.z);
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
    // An even dither: smoother than random grain once the picture is scaled up.
    float jitter = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))) + time * 7.0);

    for (int n = 0; n < count; n++) {
        int at = JETS_AT + n * PER_JET;
        vec3 start = vec3(value(at), value(at + 1), value(at + 2));
        vec3 way = vec3(value(at + 3), value(at + 4), value(at + 5));
        float len = value(at + 6);
        float power = value(at + 7);
        float seed = value(at + 8);

        // Only the stretch of the ray inside a cylinder around the jet is walked.
        float radius = len * 0.36 + 0.15;
        vec3 from = origin - start;
        float axisAt = dot(from, way);
        float axisStep = dot(dir, way);
        vec3 ro = from - way * axisAt;
        vec3 rd = dir - way * axisStep;
        float qa = dot(rd, rd);
        float qb = dot(ro, rd);
        float qc = dot(ro, ro) - radius * radius;
        float t0 = 0.0;
        float t1 = scene;
        if (qa > 1.0e-5) {
            float disc = qb * qb - qa * qc;
            if (disc <= 0.0) continue;
            t0 = max(t0, (-qb - sqrt(disc)) / qa);
            t1 = min(t1, (-qb + sqrt(disc)) / qa);
        } else if (qc > 0.0) {
            continue;
        }
        if (abs(axisStep) > 1.0e-5) {
            float s0 = -axisAt / axisStep;
            float s1 = (len * 1.15 - axisAt) / axisStep;
            t0 = max(t0, min(s0, s1));
            t1 = min(t1, max(s0, s1));
        }
        if (t1 <= t0) continue;

        int steps = clamp(int((t1 - t0) / 0.11) + 1, 8, 32);
        float step = (t1 - t0) / float(steps);
        for (int i = 0; i < steps; i++) {
            vec3 p = origin + dir * (t0 + step * (float(i) + jitter));
            vec3 rel = p - start;
            float along = dot(rel, way);
            float u = along / len;
            if (u < 0.0 || u > 1.15) continue;
            vec3 across = rel - way * along;
            // The tail lifts: hot gas rises once it has lost its speed.
            across.y -= u * u * len * 0.07;
            float wide = 0.045 + len * 0.2 * pow(u, 0.85);
            if (dot(across, across) > wide * wide * 3.3) continue;

            vec3 flow = across * (5.0 / (0.4 + u * 1.6)) + way * (along * 2.6 - time * 17.0) + seed;
            float n1 = noise(flow) * 0.65 + noise(flow * 2.4 + 7.1) * 0.35;
            float n2 = noise(flow * 1.7 + vec3(0.0, -time * 6.0, 0.0));
            float r = length(across + (vec3(n1, n2, 0.5 + n1 - n2) - 0.5) * wide * 1.5 * min(1.0, u * 3.0)) / wide;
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
            if (through < 0.04) break;
        }
    }
    fragColor = vec4(1.0 - exp(-emitted * 1.35), through);
}
