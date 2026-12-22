#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

layout(std140) uniform RedConfig {
    float Redness;
};

// A mild tint everywhere, stronger towards the edges.
void main() {
    vec3 color = texture(InSampler, texCoord).rgb;
    float amount = Redness * (0.55 + 0.45 * smoothstep(0.2, 0.75, length(texCoord - 0.5)));
    fragColor = vec4(color * mix(vec3(1.0), vec3(1.08, 0.7, 0.68), amount), 1.0);
}
