#version 150
in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV2;
in vec3 Normal;
uniform sampler2D Sampler2;
uniform sampler2D LocalLight;
uniform sampler2D Labels;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec3 ChunkOffset;
uniform vec3 Origin;
uniform vec4 Sphere;
uniform vec2 Times;
uniform int FogShape;
out vec2 uv;
out vec4 tint;
out vec3 relative;
out float fogDistance;
out float crest;
out float leafLight;

void main() {
    vec3 p = Position + ChunkOffset;
    relative = p - Sphere.xyz;
    vec3 world = Origin + p;
    vec3 tag = textureLod(Labels, UV0, 0.0).rgb;
    float local = 1.0 - step(Sphere.w, length(relative));
    float t = mix(Times.x, Times.y, local);
    float wave = sin(world.x * 0.64 + world.z * 1.12 + t * 1.82)
               + 0.53 * sin(world.z * 1.71 - world.x * 1.3 - t * 1.17);
    float wind = sin(t * 1.83 + dot(world,vec3(0.53,0.42,0.56))) +
                 0.4*sin(2.36*t + world.z*1.05 + world.y);
    p.xz += vec2(0.030,0.019) * wind * tag.g;
    p.y += wave * tag.b * 0.025 * max(Normal.y,0.0);
    crest = wave * tag.b;
    leafLight = 1.0+0.025*tag.g*wind;
    vec4 eye = ModelViewMat*vec4(p,1.0);
    gl_Position = ProjMat*eye;
    fogDistance = FogShape == 0 ? length(eye.xyz) : max(length(p.xz),abs(p.y));
    tint = Color * mix(texelFetch(Sampler2, UV2 / 16, 0), texelFetch(LocalLight, UV2 / 16, 0), local);
    uv = UV0;
}
