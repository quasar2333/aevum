#version 150
uniform sampler2D Scene;
uniform sampler2D Depth;
uniform sampler2D LocalScene;
uniform sampler2D LocalDepth;
uniform sampler2D Fringe;
uniform mat4 InvPV;
uniform vec4 Sphere;
in vec2 uv;
out vec4 fragColor;
void main(){
    float z=min(texture(Depth,uv).r,texture(LocalDepth,uv).r);
    vec4 v=InvPV*vec4(uv*2.-1.,z*2.-1.,1.);
    vec3 p=v.xyz/max(v.w,1e-6);
    vec3 delta=p-Sphere.xyz;
    float coverage=1.-smoothstep(-.018,.018,length(delta)-Sphere.w);
    // Only extend the clock over background behind the field. Closer
    // live objects, and rays missing the sphere entirely, stay live.
    if(dot(delta,p)>0.){
        vec3 ray=normalize(p);
        float nearest=length(ray*max(0.,dot(ray,Sphere.xyz))-Sphere.xyz);
        float guard=smoothstep(.025,.28,texture(Fringe,uv).r);
        coverage=max(coverage,guard*smoothstep(0.,.24,Sphere.w-nearest));
    }
    fragColor=mix(texture(Scene,uv),texture(LocalScene,uv),coverage);
}
