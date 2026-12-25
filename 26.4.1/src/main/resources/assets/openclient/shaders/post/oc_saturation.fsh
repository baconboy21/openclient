#version 330
#extension GL_ARB_separate_shader_objects : require

// OpenClient Color Saturation: 1 = normal, 0 = black and white, 2 = very colorful
uniform sampler2D InSampler;

layout(std140) uniform OcSatConfig {
    float Saturation;
};

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

void main() {
    vec3 c = texture(InSampler, texCoord).rgb;
    float luma = dot(c, vec3(0.299, 0.587, 0.114));
    fragColor = vec4(clamp(mix(vec3(luma), c, Saturation), 0.0, 1.0), 1.0);
}
