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

layout(std140) uniform VhsConfig {
    float Vhs;
};

float hash(vec2 p) {
    return fract(sin(dot(p, vec2(12.9898, 78.233))) * 43758.5453);
}

// Worn tape: line jitter, color bleed, scanlines, a rolling band and darkness.
void main() {
    float time = GameTime * 1200.0;
    float line = floor(gl_FragCoord.y / 6.0);
    float band = smoothstep(0.06, 0.0, abs(texCoord.y - fract(time * 0.13)));
    float jitter = (hash(vec2(line, floor(time * 12.0))) - 0.5) * (0.0025 + band * 0.02) * Vhs;
    vec2 uv = texCoord + vec2(jitter, 0.0);
    vec2 bleed = vec2(0.004 * Vhs, 0.0);
    vec3 color = vec3(texture(InSampler, uv + bleed).r, texture(InSampler, uv).g, texture(InSampler, uv - bleed).b);
    color *= 1.0 - 0.18 * Vhs * step(4.0, mod(gl_FragCoord.y, 8.0));
    color += (hash(floor(gl_FragCoord.xy / 4.0) + floor(time * 12.0) * 0.53) - 0.5) * (0.12 + band * 0.25) * Vhs;
    vec2 cell = (floor(gl_FragCoord.xy / 16.0) + 0.5) * 16.0 / ScreenSize;
    float vignette = floor(smoothstep(0.15, 0.75, length(cell - 0.5)) * 5.0) / 5.0;
    color *= 1.0 - Vhs * (0.3 + 0.5 * vignette);
    fragColor = vec4(color, 1.0);
}
