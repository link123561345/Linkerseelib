#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

// The alpha of the input says how much of a pixel is the hole's own light; only that glows.
void main() {
    vec2 step = 1.0 / vec2(textureSize(InSampler, 0));
    vec3 sum = vec3(0.0);
    for (int x = -1; x <= 1; x += 2) {
        for (int y = -1; y <= 1; y += 2) {
            vec4 colour = texture(InSampler, texCoord + vec2(x, y) * step);
            sum += colour.rgb * colour.a * colour.a;
        }
    }
    fragColor = vec4(sum * 0.25, 1.0);
}
