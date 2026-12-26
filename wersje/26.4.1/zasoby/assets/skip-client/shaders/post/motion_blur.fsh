#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;
uniform sampler2D PrevSampler;

layout(std140) uniform BlurConfig {
    vec4 Motion; // xy = ruch kamery, z = ruch do przodu, w = ile zostaje z poprzedniej klatki
    vec4 Look;   // x = liczba probek, y = ostry srodek, z = proporcje ekranu
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

void main() {
    vec2 c = texCoord - 0.5;
    float mask = Look.y > 0.001 ? smoothstep(Look.y * 0.5, Look.y, length(c * vec2(Look.z, 1.0))) : 1.0;
    vec2 v = (Motion.xy + c * Motion.z) * mask;
    vec3 col = texture(InSampler, texCoord).rgb;
    if (dot(v, v) > 0.0000005) {
        int n = clamp(int(Look.x), 2, 48);
        // drobne przesuniecie per piksel, zeby nie bylo widac osobnych kopii obrazu
        float jitter = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
        vec3 sum = vec3(0.0);
        for (int i = 0; i < n; i++) {
            float t = (float(i) + jitter) / float(n) - 0.5;
            sum += texture(InSampler, clamp(texCoord + v * t, vec2(0.001), vec2(0.999))).rgb;
        }
        col = sum / float(n);
    }
    float keep = Motion.w * mask;
    if (keep > 0.001) {
        vec3 prev = texture(PrevSampler, texCoord).rgb;
        vec3 mixed = mix(col, prev, keep);
        // koncowka smugi: bez tego 8-bitowe kolory nigdy nie wracaja do ostrego obrazu
        vec3 d = abs(prev - col);
        col = max(d.r, max(d.g, d.b)) < 0.03 ? mix(col, mixed, 0.5) : mixed;
    }
    fragColor = vec4(col, 1.0);
}
