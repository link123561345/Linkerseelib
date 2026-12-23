#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D LitSampler;
uniform sampler2D NearSampler;
uniform sampler2D WideSampler;

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

void main() {
    vec3 colour = texture(LitSampler, texCoord).rgb;
    vec3 near = texture(NearSampler, texCoord).rgb;
    vec3 wide = texture(WideSampler, texCoord).rgb;
    colour = 1.0 - (1.0 - colour) * (1.0 - clamp(near * 0.7, 0.0, 1.0)) * (1.0 - clamp(wide * 0.95, 0.0, 1.0));
    fragColor = vec4(colour, 1.0);
}
