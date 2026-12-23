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
    // Square cells and a few hard steps instead of a smooth gradient.
    vec2 cell = floor(gl_FragCoord.xy / 16.0);
    vec2 centre = (cell + 0.5) * 16.0 / vec2(textureSize(InSampler, 0));
    float dither = mod(cell.x + cell.y, 2.0) * 0.5;
    float edge = floor(smoothstep(0.2, 0.75, length(centre - 0.5)) * 4.0 + dither) / 4.0;
    float amount = Redness * (0.55 + 0.45 * edge);
    fragColor = vec4(color * mix(vec3(1.0), vec3(1.08, 0.7, 0.68), amount), 1.0);
}
