#version 330
#extension GL_ARB_separate_shader_objects : require

// Lays the small picture of the fire over the sharp one: shimmering air and the light the jets throw around.
uniform sampler2D SceneSampler;
uniform sampler2D DepthSampler;
uniform sampler2D DataSampler;
uniform sampler2D FireSampler;

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

const int JETS_AT = 20;
const int PER_JET = 9;

float value(int i) {
    uvec4 b = uvec4(texelFetch(DataSampler, ivec2(i, 0), 0) * 255.0 + 0.5);
    return uintBitsToFloat((b.r << 24) | (b.g << 16) | (b.b << 8) | b.a);
}

vec3 unproject(mat4 inv, vec2 ndc, float z) {
    vec4 q = inv * vec4(ndc, z, 1.0);
    return q.xyz / q.w;
}

void main() {
    mat4 inv;
    for (int column = 0; column < 4; column++) {
        for (int row = 0; row < 4; row++) inv[column][row] = value(column * 4 + row);
    }
    float time = value(16);
    bool zeroToOne = value(17) > 0.5;
    int count = int(value(18) + 0.5);
    vec4 flames = texture(FireSampler, texCoord);

    vec3 lamp = vec3(0.0);
    float depth = texture(DepthSampler, texCoord).r;
    if (depth > 0.0 && depth < 1.0) {
        vec4 q = inv * vec4(texCoord * 2.0 - 1.0, zeroToOne ? depth : depth * 2.0 - 1.0, 1.0);
        if (q.w > 1.0e-7) {
            vec3 surface = q.xyz / q.w;
            if (dot(surface, surface) < 4096.0) {
                for (int n = 0; n < count; n++) {
                    int at = JETS_AT + n * PER_JET;
                    vec3 start = vec3(value(at), value(at + 1), value(at + 2));
                    vec3 way = vec3(value(at + 3), value(at + 4), value(at + 5));
                    float len = value(at + 6);
                    vec3 to = surface - (start + way * len * 0.6);
                    float flicker = 0.85 + 0.18 * sin(time * 23.0 + value(at + 8)) * sin(time * 9.0);
                    lamp += vec3(1.0, 0.46, 0.13) * value(at + 7) * flicker * len * 0.22 / (1.0 + dot(to, to) * 0.55);
                }
            }
        }
    }

    // Hot air bends what is seen through it.
    float haze = 1.0 - flames.a;
    vec2 uv = texCoord;
    if (haze > 0.01) {
        vec2 wobble = vec2(sin(texCoord.y * 140.0 - time * 31.0) + sin(texCoord.x * 63.0 + time * 17.0),
                sin(texCoord.x * 118.0 + time * 27.0) + sin(texCoord.y * 71.0 - time * 19.0));
        uv = clamp(texCoord + wobble * haze * 0.0045, 0.0, 1.0);
    }
    vec3 behind = texture(SceneSampler, uv).rgb * (1.0 + min(lamp, vec3(1.3))) * flames.a;
    fragColor = vec4(behind + flames.rgb * (1.0 - behind * 0.6), 1.0);
}
