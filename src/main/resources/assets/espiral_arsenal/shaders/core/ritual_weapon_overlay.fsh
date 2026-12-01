#version 150

#moj_import <fog.glsl>

uniform sampler2D Sampler0;
uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;

in float vertexDistance;
in vec2 texCoord0;

out vec4 fragColor;

void main() {
    vec4 color = texture(Sampler0, texCoord0) * ColorModulator;
    float alpha = color.a * 0.55 * linear_fog_fade(vertexDistance, FogStart, FogEnd);
    if (alpha < 0.01) discard;
    fragColor = vec4(color.rgb, alpha);
}
