#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform FocusConfig {
    float Strength;
};

// Blur and chromatic aberration that grow towards the edges; the centre stays sharp.
void main() {
    vec2 offset = texCoord - 0.5;
    float edge = smoothstep(0.08, 0.62, length(offset)) * Strength;
    vec2 shift = offset * edge * 0.012;
    // A little blur reaches the centre too, as when eyes lose focus.
    vec2 blur = (edge * 13.0 + Strength * 2.0) / InSize;

    vec3 color = vec3(0.0);
    for (int i = 0; i < 16; i++) {
        float angle = float(i) * 0.3926991;
        float ring = (i % 2 == 0) ? 1.0 : 0.5;
        vec2 at = texCoord + vec2(cos(angle), sin(angle)) * blur * ring;
        color.r += texture(InSampler, at + shift).r;
        color.g += texture(InSampler, at).g;
        color.b += texture(InSampler, at - shift).b;
    }
    fragColor = vec4(color / 16.0 * (1.0 - edge * 0.25), 1.0);
}
