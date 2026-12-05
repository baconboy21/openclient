#version 330

// OpenClient menu backgrounds: one quad that covers the whole picture.
in vec3 Position;

void main() {
    gl_Position = vec4(Position.xy, 0.0, 1.0);
}
