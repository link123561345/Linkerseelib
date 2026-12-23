#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

layout(std140) uniform GlowConfig {
    vec2 Dir;
};

void main() {
    vec2 step = Dir / vec2(textureSize(InSampler, 0));
    vec3 sum = vec3(0.0);
    float total = 0.0;
    for (int i = -6; i <= 6; i++) {
        float weight = exp(-float(i * i) / 14.0);
        sum += texture(InSampler, texCoord + step * float(i)).rgb * weight;
        total += weight;
    }
    fragColor = vec4(sum / total, 1.0);
}
