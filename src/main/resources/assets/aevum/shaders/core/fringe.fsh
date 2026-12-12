#version 150
uniform sampler2D LocalDepth;
uniform mat4 InvPV;
uniform vec4 Sphere;
in vec2 uv;
out vec4 fragColor;
// A small coverage pyramid for the temporal filter's support. Compute it
// from local geometry, never from the changing alpha test of the live pass.
void main(){
    vec2 stepUV=1./vec2(textureSize(LocalDepth,0));
    float weight=0.;
    for(int i=-3;i<=3;i++)for(int j=-3;j<=3;j++){
        vec2 offset=vec2(i,j);
        vec2 q=clamp(uv+offset*5.0*stepUV,stepUV,vec2(1.)-stepUV);
        float z=texture(LocalDepth,q).r;
        vec4 v=InvPV*vec4(q*2.-1.,z*2.-1.,1.);
        float depth=Sphere.w-length(v.xyz/max(v.w,1e-6)-Sphere.xyz);
        weight=max(weight,smoothstep(.04,.32,depth)*(1.-.12*length(offset)));
    }
    fragColor=vec4(weight,0.,0.,1.);
}
