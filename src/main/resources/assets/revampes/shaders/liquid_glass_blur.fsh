#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D DiffuseSampler;
layout(std140) uniform SamplerInfo { vec2 OutSize; vec2 InSize; };
layout(std140) uniform BlurConfig { vec4 Params; float Weights[65]; };

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

// Maximum number of taps per direction. Matches MAX_RADIUS in GlassRenderer and the
// Weights array size (MAX_RADIUS + 1). The loop below is *constant-bounded* on purpose:
// GLSL forbids (and strict drivers reject) loops whose bound is derived from a uniform.
// Weights past the active radius are zero-filled by the CPU side, so iterating the full
// range costs a few extra texture fetches but is numerically identical and portable.
const int MAX_RADIUS = 64;

void main() {
    vec2 delta = Params.xy / OutSize;
    vec4 color = texture(DiffuseSampler, texCoord) * Weights[0];
    for (int index = 1; index <= MAX_RADIUS; index++) {
        float weight = Weights[index];
        vec2 offset = delta * float(index);
        color += texture(DiffuseSampler, texCoord + offset) * weight;
        color += texture(DiffuseSampler, texCoord - offset) * weight;
    }
    fragColor = color;
}
