#version 150
uniform sampler2D Scene;
uniform sampler2D Depth;
uniform sampler2D Past;
uniform mat4 InvPV;
uniform mat4 OldPV;
uniform mat4 OldInv;
uniform vec4 Sphere;
uniform vec4 Offset;
in vec2 uv;
out vec4 fragColor;
void main(){
    vec3 live=texture(Scene,uv).rgb;
    fragColor=vec4(live,1.);
    float depth=texture(Depth,uv).r;
    vec4 h=InvPV*vec4(uv*2.-1.,depth*2.-1.,1.);
    vec3 p=h.xyz/max(h.w,.000001);
    vec3 d=normalize(p);
    float b=dot(Sphere.xyz,d),det=b*b-dot(Sphere.xyz,Sphere.xyz)+Sphere.w*Sphere.w;
    if(det<=0.)return;
    float halfChord=sqrt(det);
    if(b+halfChord<=0. || length(p)<b-halfChord-.001)return;
    float guess=clamp(length(p),max(b-halfChord,.01),b+halfChord);
    float radius=Sphere.w;
    vec3 oldCenter=Sphere.xyz+Offset.xyz;
    vec3 pt=vec3(0.);
    vec4 save=vec4(0.);
    vec2 q=uv;
    // Reconstruct a point on the old depth layer. A small number of
    // fixed-point iterations supports translations as well as free look.
    for(int i=0;i<3;i++){
        vec4 clip=OldPV*vec4(d*guess+Offset.xyz,1.);
        if(clip.w<=0.)return;
        q=clip.xy/clip.w*.5+.5;
        if(any(lessThan(q,vec2(0.))) || any(greaterThanEqual(q,vec2(1.))))return;
        save=texelFetch(Past,ivec2(q*textureSize(Past,0)),0);
        if(save.a<.001)return;
        float dist=length(oldCenter)+((save.a*255.-1.)/127.-1.)*radius;
        vec4 ray=OldInv*vec4(q*2.-1.,0.,1.);
        pt=normalize(ray.xyz)*dist-Offset.xyz;
        guess=dot(d,pt);
        if(guess<.01)return;
        if(length(Offset.xyz)<.002)break;
    }
    float error=length(pt-d*guess);
    float slack=.01+radius*.006+guess*.003;
    if(error>slack||length(pt-Sphere.xyz)>radius+slack)return;
    // Respect newly visible foreground. A disocclusion without historical
    // pixels falls back to the joint, particle and simulation tracks.
    vec4 filtered=texture(Past,q);
    vec3 past=filtered.a>.001&&abs(filtered.a-save.a)<.018?filtered.rgb:save.rgb;
    float alpha=1.-smoothstep(slack*.3,slack,error);
    if(Offset.w>.5 && length(p)<guess-slack)alpha=0.;
    fragColor=vec4(mix(live,past,alpha),1.);
}
