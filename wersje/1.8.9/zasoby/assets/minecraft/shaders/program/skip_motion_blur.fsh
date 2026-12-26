#version 120

uniform sampler2D DiffuseSampler;
uniform sampler2D PrevSampler;

uniform vec4 Motion; // xy = ruch kamery, z = ruch do przodu, w = ile zostaje z poprzedniej klatki
uniform vec4 Look;   // x = liczba probek, y = ostry srodek, z = proporcje ekranu

varying vec2 texCoord;

void main() {
    vec2 c = texCoord - 0.5;
    float mask = Look.y > 0.001 ? smoothstep(Look.y * 0.5, Look.y, length(c * vec2(Look.z, 1.0))) : 1.0;
    vec2 v = (Motion.xy + c * Motion.z) * mask;
    vec3 col = texture2D(DiffuseSampler, texCoord).rgb;
    if (dot(v, v) > 0.0000005) {
        int n = int(clamp(Look.x, 2.0, 48.0));
        // drobne przesuniecie per piksel, zeby nie bylo widac osobnych kopii obrazu
        float jitter = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
        vec3 sum = vec3(0.0);
        for (int i = 0; i < 48; i++) {
            if (i >= n) break;
            float t = (float(i) + jitter) / float(n) - 0.5;
            sum += texture2D(DiffuseSampler, clamp(texCoord + v * t, vec2(0.001), vec2(0.999))).rgb;
        }
        col = sum / float(n);
    }
    float keep = Motion.w * mask;
    if (keep > 0.001) {
        vec3 prev = texture2D(PrevSampler, texCoord).rgb;
        vec3 blend = mix(col, prev, keep);
        // koncowka smugi: bez tego 8-bitowe kolory nigdy nie wracaja do ostrego obrazu
        vec3 d = abs(prev - col);
        col = max(d.r, max(d.g, d.b)) < 0.03 ? mix(col, blend, 0.5) : blend;
    }
    gl_FragColor = vec4(col, 1.0);
}
