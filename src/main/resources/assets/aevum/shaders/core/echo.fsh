#version 150
uniform sampler2D Film;
uniform sampler2D Adjacent;
uniform float Fraction;
vec4 exposure(vec2 p){
    return mix(texture(Film,p),texture(Adjacent,p),Fraction);
}
uniform vec4 Playback;
uniform vec2 Size;
uniform vec4 Phase;
uniform vec2 Pixels;
in vec2 uv;
out vec4 fragColor;
void main(){
    vec2 axis=uv-.5;
    float s=length(axis*Pixels)*2./length(Pixels);
    float wave=s-1.33*smoothstep(.0,.93,Phase.y)+.12;
    float phase=1.-smoothstep(-.09,.1,wave);
    float fx=Playback.w*phase,menu=step(0.,Playback.y);
    float fringe=smoothstep(.13,.70,length(axis));
    vec2 split=axis*(.65+fringe*4.6)*fx/Size;
    vec2 q=clamp(uv+axis*exp(-wave*wave*143.)*.074*fx*(1.-menu),.001,.999);
    vec3 c=exposure(q).rgb;
    c.r=exposure(q+split).r;
    c.b=exposure(q-split).b;
    float v=dot(c,vec3(.21,.72,.07));
    float rim=length(c-exposure(uv+vec2(2.,-1.)/Pixels).rgb);
    vec3 wash=mix(vec3(.018,.006,.102),vec3(.49,.24,.75),smoothstep(.0,.61,v));
    wash=mix(wash,vec3(.45,1.,.98),smoothstep(.42,.99,v));
    float effect=fx*(1.-menu*.79);
    c=mix(c,wash,(.61+.17*fringe)*effect);
    c+=effect*vec3(.068,.21,.26)*rim*(.8+.2*cos(Phase.w*2.));
    vec2 mouse=(uv-Playback.yz)*Size;
    if(menu>.5){
        float r=length(mouse);
        c=mix(c,vec3(.08,.024,.16),1.-smoothstep(2.5,4.,r));
        c=mix(c,vec3(.94,1.,1.),1.-smoothstep(1.1,2.7,r));
        c+=vec3(.32,.91,.97)*(1.-smoothstep(.4,1.4,abs(r-6.)));
    }
    fragColor=vec4(c,1.);
}
