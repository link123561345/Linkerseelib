#version 330
#extension GL_ARB_separate_shader_objects : require

// The grade of a cutscene: soft highlights, cool shadows, warm lights, darker corners, a hint of lens fringe.
uniform sampler2D SceneSampler;

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

void main() {
    vec2 px = 1.0 / vec2(textureSize(SceneSampler, 0));
    vec2 from = texCoord - 0.5;
    float edge = dot(from, from);
    vec2 fringe = from * edge * 0.010;
    vec3 colour = vec3(texture(SceneSampler, texCoord + fringe).r, texture(SceneSampler, texCoord).g,
            texture(SceneSampler, texCoord - fringe).b);

    // Bright things bleed into their surroundings, stretched sideways as through a wide-screen lens.
    vec3 glow = vec3(0.0);
    for (int i = -4; i <= 4; i++) {
        float w = 1.0 - abs(float(i)) / 5.0;
        glow += max(texture(SceneSampler, texCoord + vec2(float(i) * 10.0, 0.0) * px).rgb - 0.72, 0.0) * w;
        glow += max(texture(SceneSampler, texCoord + vec2(0.0, float(i) * 4.0) * px).rgb - 0.72, 0.0) * w;
    }
    colour += glow * vec3(0.13, 0.115, 0.158);

    float luma = dot(colour, vec3(0.2126, 0.7152, 0.0722));
    colour = mix(vec3(luma), colour, 1.08);
    colour += mix(vec3(-0.012, 0.008, 0.028), vec3(0.030, 0.008, -0.022), smoothstep(0.1, 0.7, luma));
    colour = mix(colour, colour * colour * (3.0 - 2.0 * colour), 0.28);
    colour *= 1.0 - smoothstep(0.12, 0.55, edge) * 0.55;
    fragColor = vec4(clamp(colour, 0.0, 1.0), 1.0);
}
