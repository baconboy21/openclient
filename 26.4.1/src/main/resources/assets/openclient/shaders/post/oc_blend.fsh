#version 330
#extension GL_ARB_separate_shader_objects : require

// OpenClient Motion Blur: mixes the new picture with the last one
uniform sampler2D InSampler;
uniform sampler2D PrevSampler;

layout(std140) uniform OcBlurConfig {
    float Blur;
};

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

void main() {
    vec3 now = texture(InSampler, texCoord).rgb;
    vec3 last = texture(PrevSampler, texCoord).rgb;
    fragColor = vec4(mix(now, last, Blur), 1.0);
}
