#version 330
#extension GL_ARB_separate_shader_objects : require

// Matches the vanilla Globals block.
layout(std140) uniform Globals {
    ivec3 CameraBlockPos;
    float GlintAlpha;
    vec3 CameraOffset;
    float GameTime;
    vec2 ScreenSize;
    int MenuBlurRadius;
    int UseRgss;
};

uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

layout(std140) uniform PulseConfig {
    float Pulse;
};

// One musical beat: a slight push towards the centre with richer color.
void main() {
    vec2 offset = texCoord - 0.5;
    vec3 color = texture(InSampler, 0.5 + offset * (1.0 - 0.025 * Pulse)).rgb;
    float luma = dot(color, vec3(0.2126, 0.7152, 0.0722));
    color = mix(vec3(luma), color, 1.0 + 0.5 * Pulse) * (1.0 + 0.1 * Pulse);
    color *= 1.0 - 0.3 * Pulse * smoothstep(0.35, 0.75, length(offset));
    fragColor = vec4(color, 1.0);
}
