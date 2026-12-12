#version 150
uniform sampler2D Source;
uniform sampler2D Light;
uniform sampler2D Previous;
uniform vec4 Phase;
uniform vec4 Look;
uniform vec2 Pixels;
in vec2 uv;
out vec4 fragColor;
float lum(vec3 c){return dot(c,vec3(.21,.72,.07));}
void main(){
    vec4 src=texture(Source,uv);
    vec3 bloom=texture(Light,uv).rgb;
    float mask=src.a, mode=Phase.z,t=Phase.w;
    float intro=1.-smoothstep(.0,.76,Phase.y);
    float amount=Look.z,eye=Look.x*amount,menu=Look.y;
    vec2 v=uv*2.-1.,aspect=vec2(Pixels.x/Pixels.y,1.),p=aspect*v;
    float len=length(p);
    float edge=smoothstep(.38,1.36,length(v));
    float spread=smoothstep(.25,.97,max(abs(v.x),abs(v.y)));
    vec3 warm=mode<0.?vec3(.86,.39,1.):mode==0.?vec3(1.,.67,.24):mode>1.?vec3(1.,.41,.085):vec3(.09,.90,.93);
    vec3 cool=mode<0.?vec3(.21,1.,.99):mode==0.?vec3(.55,.81,1.):mode>1.?vec3(1.,.93,.46):vec3(.53,1.,.8);
    vec3 c=src.rgb;
    float sweep=length(p)/length(aspect);
    float wave=smoothstep(.0,.94,Phase.y);
    bool returning=mode==1.&&Phase.x!=1.;
    float u=returning?sweep-(1.14-1.29*wave):1.29*wave-.14-sweep;
    float f=smoothstep(-.069,.069,u);
    float gate=mix(Phase.x==1.?.12:1.,mode==1.?.12:1.,f);
    float film=eye*(1.-.84*menu)*gate;
    float before=Phase.x>1.?min(1.,.22*Phase.x):Phase.x<0.?.64:0.;
    float speed=mix(before,mode>1.?min(1.,.22*mode):mode<0.?.64:0.,f);
    if(Look.w>.5){
        float tail=amount*(.08+.125*speed+.17*intro);
        vec2 dir=mode<0.?vec2(.026,-.009):vec2(-.021,.007);
        vec3 old=texture(Previous,uv+dir*v*mask).rgb;
        float moving=smoothstep(.035,.51,length(old-c));
        c=mix(c,old,tail*mask*moving);
        c+=warm*max(0.,lum(old)-lum(c))*.27*moving*mask;
    }
    c+=amount*(.25+.12*eye)*bloom*(1.-.7*menu)*(1.-.43*smoothstep(.49,.98,lum(c)));
    if(film>0.){
        float lens=exp(-u*u*97.);
        float zoom=(.008+speed*.044+intro*.082)*spread*film;
        if((speed>0.||Phase.y<.7)&&spread>0.){
        vec3 radial=vec3(0.);
        for(int i=0;i<6;i++)radial+=texture(Source,uv-v*zoom*(float(i)/5.)).rgb;
        c=mix(c,radial/6.,film*(speed*.35+.43*lens)*spread);
        }
        float vignet=smoothstep(.4,1.44,length(v));
        c*=1.-film*(vignet*.41+.038);
        c+=film*(warm*.024+cool*.041)*edge*edge;
    }
    vec3 safe=1.-.18*exp(-(max(c,vec3(.82))-.82)*5.55);
    c=mix(c,min(c,safe),min(1.,mask*amount));
    fragColor=vec4(clamp(c,0.,1.),1.);
}
