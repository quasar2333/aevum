#version 150
uniform sampler2D Scene;
uniform sampler2D Depth;
uniform mat4 InvPV;
uniform vec4 Sphere;
in vec2 uv;
out vec4 fragColor;
void main(){
    float z=texture(Depth,uv).r;
    vec4 hp=InvPV*vec4(uv*2.-1.,z*2.-1.,1.);
    vec3 p=hp.xyz/max(hp.w,.000001);
    if(z>=1. || length(p-Sphere.xyz)>Sphere.w){fragColor=vec4(0.);return;}
    float t=clamp(.5+.5*(length(p)-length(Sphere.xyz))/Sphere.w,0.,1.);
    fragColor=vec4(texture(Scene,uv).rgb,(1.+254.*t)/255.);
}
