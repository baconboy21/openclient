#version 330

// OpenClient Motion Blur: mixes the new picture with the last one
uniform sampler2D InSampler;
uniform sampler2D PrevSampler;

layout(std140) uniform OcBlurConfig {
    float Blur;
};

in vec2 texCoord;

out vec4 fragColor;

void main() {
    vec3 now = texture(InSampler, texCoord).rgb;
    vec3 last = texture(PrevSampler, texCoord).rgb;
    fragColor = vec4(mix(now, last, Blur), 1.0);
}
