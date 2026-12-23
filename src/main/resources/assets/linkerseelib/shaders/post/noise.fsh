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

layout(std140) uniform NoiseConfig {
    float Noise;
};

float hash(vec2 p) {
    return fract(sin(dot(p, vec2(12.9898, 78.233))) * 43758.5453);
}

// Concussion: doubled vision, washed-out color and grain.
void main() {
    float time = GameTime * 1200.0;
    vec2 sway = vec2(sin(time * 3.1), cos(time * 2.3)) * 0.006 * Noise;
    vec3 color = mix(texture(InSampler, texCoord).rgb, texture(InSampler, texCoord + sway).rgb, 0.45 * Noise);
    float luma = dot(color, vec3(0.2126, 0.7152, 0.0722));
    color = mix(color, vec3(luma * 0.9), Noise * 0.8);
    color += (hash(floor(gl_FragCoord.xy / 6.0) + floor(time * 10.0) * 0.37) - 0.5) * 0.26 * Noise;
    fragColor = vec4(color, 1.0);
}
