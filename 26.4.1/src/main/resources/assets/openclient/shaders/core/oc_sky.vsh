#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

// OpenClient Game Sky: a big box around the camera; the fragment shader colors each direction.
layout(location = 0) in vec3 Position;

layout(location = 0) out vec3 skyDir;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    skyDir = Position;
}
