#version 150
uniform sampler2D Sampler0;
uniform sampler2D Inside;
uniform sampler2D Labels;
uniform vec4 Sphere;
uniform vec4 ColorModulator;
uniform vec4 FogColor;
uniform float FogStart;
uniform float FogEnd;
uniform float Threshold;
in vec2 uv;
in vec4 tint;
in vec3 relative;
in float fogDistance;
in float crest;
in float leafLight;
out vec4 fragColor;
void main() {
    vec4 surface = texture(Sampler0,uv);
    vec3 tag = textureLod(Labels,uv,0.0).rgb;
    if (length(relative) <= Sphere.w && tag.r>0.5) surface=textureLod(Inside,uv,0.0);
    if(surface.a < Threshold) discard;
    vec4 c=surface * tint * ColorModulator;
    c.rgb *= leafLight;
    c.rgb += vec3(0.11,0.17,0.19) * tag.b * smoothstep(0.45,1.48,crest);
    c.rgb = mix(c.rgb,FogColor.rgb,smoothstep(FogStart,max(FogStart+0.01,FogEnd),fogDistance)*FogColor.a);
    fragColor=c;
}
