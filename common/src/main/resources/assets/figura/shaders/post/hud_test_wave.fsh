#version 330
#extension GL_ARB_separate_shader_objects : require

// Figura HUD post effect test (figura:hud_test_wave): wave distortion + color split. Progress 0 = untouched, 1 = strongest
// (ASCII only - some GL drivers reject non-ASCII shader source, even in comments)

#include <minecraft:globals.glsl>

uniform sampler2D InSampler;

layout(std140) uniform HudWaveConfig {
    float Progress;
    float Amplitude;
    float Frequency;
    float Speed;
};

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

void main() {
    // GameTime counts one day (24000 ticks = 1200 s) as 0..1 -> seconds
    float t = GameTime * 1200.0 * Speed;
    float amp = Amplitude * clamp(Progress, 0.0, 1.0);

    vec2 uv = texCoord;
    uv.x += sin(texCoord.y * Frequency + t * 6.2831853) * amp;
    uv.y += cos(texCoord.x * Frequency * 0.5 + t * 4.0) * amp * 0.5;
    uv = clamp(uv, vec2(0.0), vec2(1.0));

    float split = amp * 0.3;
    vec3 color;
    color.r = texture(InSampler, clamp(uv + vec2(split, 0.0), vec2(0.0), vec2(1.0))).r;
    color.g = texture(InSampler, uv).g;
    color.b = texture(InSampler, clamp(uv - vec2(split, 0.0), vec2(0.0), vec2(1.0))).b;
    fragColor = vec4(color, 1.0);
}
