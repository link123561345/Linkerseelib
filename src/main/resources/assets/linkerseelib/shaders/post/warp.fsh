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

layout(std140) uniform WarpConfig {
    float Warp;
};

// Space twisting around the centre of view, with waves running inwards.
void main() {
    float time = GameTime * 1200.0;
    vec2 offset = texCoord - 0.5;
    float distance = length(offset);
    float twist = 0.35 * Warp * smoothstep(0.75, 0.0, distance) * (0.7 + 0.3 * sin(time * 1.7));
    mat2 turn = mat2(cos(twist), -sin(twist), sin(twist), cos(twist));
    float wave = sin(distance * 38.0 + time * 6.0) * 0.006 * Warp;
    vec2 uv = 0.5 + turn * offset * (1.0 + wave / max(distance, 0.05));
    vec3 color = texture(InSampler, uv).rgb;
    fragColor = vec4(color * (1.0 - 0.45 * Warp * smoothstep(0.25, 0.75, distance)), 1.0);
}
