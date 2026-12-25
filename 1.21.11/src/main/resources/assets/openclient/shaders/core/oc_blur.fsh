#version 330

uniform sampler2D InSampler;

in vec2 texCoord;

out vec4 fragColor;

// one step of the glass blur: four spots around this one, mixed together
void main() {
    vec2 d = SPREAD / vec2(textureSize(InSampler, 0));
    vec4 c = texture(InSampler, texCoord + vec2(-d.x, -d.y)) + texture(InSampler, texCoord + vec2(d.x, -d.y))
           + texture(InSampler, texCoord + vec2(-d.x, d.y)) + texture(InSampler, texCoord + vec2(d.x, d.y));
    fragColor = vec4(c.rgb * 0.25, 1.0);
}
