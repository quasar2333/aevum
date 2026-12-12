#version 150
uniform sampler2D Scene;
uniform sampler2D Face;
uniform vec2 Pixels;
uniform vec4 Hand; // projected optical axis and outer radius
uniform vec4 Motion; // mouse, time, aperture
uniform vec4 Design; // radius, speed, rewind duration, clock rate
in vec2 uv;
out vec4 fragColor;
const float tau=6.283185307;
const vec3 brass=vec3(.86,.94,1.);
const vec3 silver=vec3(.62,.837,.998);
const vec3 ivory=vec3(.99,1.,1.);
const vec3 ink=vec3(.012,.037,.074);
mat2 rot(float a){float c=cos(a),s=sin(a);return mat2(c,s,-s,c);}
float hash(vec2 p){
    vec3 q=fract(p.xyx*vec3(.1031,.1030,.0973));
    q+=dot(q,q.yzx+33.33);return fract((q.x+q.y)*q.z);
}
float noise(vec2 p){
    vec2 i=floor(p),u=fract(p);u=u*u*(3.-2.*u);
    return mix(mix(hash(i),hash(i+vec2(1.,0.)),u.x),mix(hash(i+vec2(0.,1.)),hash(i+1.),u.x),u.y);
}
float haze(vec2 p){
    mat2 r=mat2(1.6,-1.21,1.21,1.6);
    float a=.53*noise(p);p=r*p+7.;a+=.26*noise(p);
    p=r*p+9.;a+=.13*noise(p);return a+.08*noise(r*p);
}
float line(float x,float w){return 1.-smoothstep(w,w+max(.0019,fwidth(x)),abs(x));}
float rule(float f,float n,float w){
    float d=abs(fract(n*f+.5)-.5);
    return 1.-smoothstep(w,w+clamp(fwidth(f)*n,.008,.3),d);
}
float spark(vec2 p) {
    return exp(-dot(p,p)*6500.)+exp(-500.*abs(p.y)-22.*abs(p.x))+.73*exp(-470.*abs(p.x)-35.*abs(p.y));
}
float stars(vec2 p){
    vec2 i=floor(p),u=fract(p)-.2-.60*vec2(hash(i+3.),hash(i-6.));
    float seed=hash(i);
    return smoothstep(.56,1.,seed)*(exp(-dot(u,u)*365.)+.86*spark(u*.43));
}
vec3 tone(){
    return Design.w<0.?vec3(.73,.47,1.):Design.w==0.?vec3(1.,.68,.22):Design.w>1.?vec3(1.,.38,.16):vec3(.38,.82,1.);
}
// Environment seen in the turned brass bevels. The long linear key,
// fill and rim reflections remain in studio space as the dial tilts.
vec3 metal(vec3 r,vec3 base, vec3 n){
    float key=smoothstep(.36,.98,dot(r,normalize(vec3(-.68,.6,.42))));
    float edge=exp(-abs(dot(r,vec3(.72,.48,-.21)))*17.);
    float rail=exp(-abs(dot(r,vec3(-.48,.71,.27))+.42)*28.);
    float hot=pow(max(dot(r,normalize(vec3(.66,-.65,.41))),0.),24.);
    float lit=.16+.33*max(0.,dot(n,vec3(-.4,.8,.48)));
    return base*(lit+1.55*key+.88*edge+hot+.45*rail)+ivory*(key*key*.49+.31*rail+hot*.48);
}
// Analytic intersections with annuli at independent orientations. Choose
// the closest surface in camera space, including the glass globe.
void wheel(vec3 o,vec3 d,vec3 axis,float radius,float width,float spin,float kind,
           inout float z, inout vec3 color){
    vec3 n=normalize(axis);
    float hit=-dot(o,n)/dot(d,n);
    vec3 v=o+hit*d;
    vec3 right=normalize(cross(vec3(0.,1.,0.),n)), up=cross(n,right);
    float h=length(v);
    float u=atan(dot(v,right),dot(v,up))/tau+spin;
    float f=(h-radius)/width;
    float edge=1.-smoothstep(1.,1.+min(.5,fwidth(f)),abs(f));
    float bevel=smoothstep(.67,1.,abs(f))*sign(f);
    float incise=rule(u,kind==0.?180.:96.,.073)*line(f-.36,.23);
    float mark=rule(u,kind==0.?60.:24.,.053)*line(f-.22,.41);
    float crown=rule(u,12.,.021);
    float groove=line(abs(f)-.67,.02);
    float fillet=line(abs(f)-.84,.024);
    float diamond=abs(fract(u*12.+.5)-.5)*26.+abs(f)*1.5;
    if(edge<=0. || hit>z || hit<=0. || abs(dot(d,n))<.025)return;
    vec3 t=v/max(h,.01);
    vec3 normal=normalize(n+t*(.96*bevel+.10*sin(f*5.)+.043*sin(h*460.)));
    vec3 mat=kind==2.?silver:brass;
    if(Hand.w>.5)mat=mix(mat,ivory,.32);
    vec3 gold=metal(reflect(d,normal),mat,normal);
    float stripe=.5+.5*sin((h+noise(v.xz*73.)*.0003)*1500.);
    vec3 c=gold*(.9+.076*stripe);
    if(kind<1.5){
        c=mix(c,ink*1.08+mat*.048,(1.-smoothstep(.58,.79,abs(f)))*.94);
        c+=mat*(.59*incise+.82*mark)*(.69+.38*cos(u*10.));
        if(kind==0.){
            c=mix(c,gold+ivory*.21,1.-smoothstep(.83,.99,diamond));
            c=mix(c,ink,1.-smoothstep(.52,.65,diamond));
            c+=ivory*(1.-smoothstep(.18,.35,diamond));
        }else c+=mat*.5*crown;
    }
    c+=gold*.34*groove+mat*.32*fillet;
    if(Hand.w>.5){
        float f0=1.-abs(dot(d,normal));
        if(kind<1.5)c+=color*.25*(1.-abs(f));
        c+=silver*(.14+.36*f0)*(.45+.55*abs(f));
        c+=ivory*pow(.5+.5*cos(u*tau*3.2+spin*9.+Motion.z*.42),21.)*.24;
    }
    color=mix(color,c,edge);z=hit;
}
float shineDetail(vec2 p){return exp(-48.*dot(p,p))+.61*exp(-abs(p.x)*8.-abs(p.y)*131.)+exp(-abs(p.y)*9.-abs(p.x)*104.);}
vec3 globe(vec3 n,vec3 d,float time){
    vec3 r=reflect(d,n);
    float face=clamp(-dot(n,d),0.,1.);
    float fresnel=pow(1.-face,2.2);
    vec3 inner=n+refract(d,n,.73)*1.33;
    inner.xz=rot(time*.087+Design.x*1.61)*inner.xz;
    vec2 q=vec2(atan(inner.z,inner.x),inner.y*2.);
    float cloud=haze(q*2.2+time*.035);
    float veins=haze(vec2(q.x*2.7,q.y*4.)-cloud*4.6+time*.046);
    float band=exp(-abs(inner.y-.26*sin(q.x*2.)+.11+.43*(cloud-.5))*4.8);
    vec3 mood=tone();
    vec3 c=mix(vec3(.006,.027,.077),mood*.37,band*cloud);
    c+=mood*(.089+1.03*band)*pow(veins,2.2)+mood*pow(veins,6.)*1.1;
    c+=ivory*pow(max(0.,veins-.56)*3.,2.)*band*.67;
    c+=silver*stars(q*15.)*(.18+.7*band);
    c+=.12*brass*line(sin(q.y*11.),.02)*cloud;
    c+=.14*silver*line(sin(12.*q.x),.016)*veins;
    vec3 refl=metal(r,silver,n);
    c+=refl*(.12+.85*fresnel)+mood*(.41*fresnel+.18*exp(-abs(face-.32)*23.));
    c+=ivory*pow(max(0.,dot(r,normalize(vec3(-.58,.61,.57)))),106.)*.95;
    c+=ivory*.52*exp(-abs(r.y-.81)*53.)*smoothstep(.12,.8,-r.x);
    // Refraction through curved quartz. Sample the world along the
    // transmitted ray, including its internal reflection and dispersion.
    vec3 refracted=refract(d,n,.682);
    float scale=Hand.w>.5?Hand.z:Pixels.y*.2;
    vec2 center=Hand.w>.5?Hand.xy:uv-n.xy*.12;
    vec2 delta=(n.xy*.24+refracted.xy*.82)*scale/Pixels;
    vec2 offset=normalize(n.xy+vec2(.00001))*(1.3+fresnel*4.)/Pixels;
    vec2 look=clamp(center+delta,.005,.995);
    vec3 world=vec3(texture(Scene,look+offset).r,texture(Scene,look).g,texture(Scene,look-offset).b);
    vec3 transmitted=mix(world,vec3(dot(world,vec3(.24,.66,.10))),.69)*vec3(.72,.89,1.04);
    float current=exp(-abs(veins-.48)*26.)*band;
    vec3 gleam=ivory*(.34*current+fresnel*.41+.09*band);
    gleam+=vec3(.82,.954,1.)*exp(-abs(face-.22)*34.)*.62;
    gleam+=vec3(.99,1.,1.)*exp(-abs(face-.69)*42.)*.18*max(.0,-n.y);
    gleam+=vec3(.92,.98,1.)*pow(.5+.5*sin(dot(inner,vec3(3.2,1.,.58))*3.+time*.62),19.)*.16;
    c=mix(c,c*.72+transmitted*.72,Hand.w>.5?.94:.58)+gleam;
    c+=ivory*shineDetail(n.xy+vec2(.31,-.31))*.96;
    return c;
}
void main(){
    float H=min(Pixels.y,Pixels.x*.5625);
    vec2 ray=(uv-.5)*Pixels/H+vec2(.091,0.);
    // The two leaves are canted inwards. Intersect each camera ray with
    // its corresponding plane. Hit tests use this same inverse projection.
    float scale=(.32+.39*Motion.w)*(1.+.16*abs(ray.x));
    vec2 ui=(ray-vec2(0.,.064+.004*sin(Motion.z*1.48)))/scale+vec2(.88888889,.5);
    vec2 cursor=Motion.xy;
    float t=Motion.z,open=Motion.w;
    vec2 p=(ui-vec2(.478,.504))*3.47;
    bool hand=Hand.w>.5;
    if(hand)p=(uv-Hand.xy)*Pixels/Hand.z;
    float l=length(p);
    if(hand && l>1.62){fragColor=texture(Scene,uv);return;}
    vec3 mood=tone();
    float fade=smoothstep(.69,1.22,ui.x);
    // The defocused game scene is visible behind the blue enamel.
    vec3 bg=texture(Scene,uv).rgb;
    vec2 pt=ui*900.;
    vec2 delta=pt-vec2(1174.,450.);
    vec2 box=abs(delta)-vec2(335.,393.);
    float sd=length(max(box,vec2(.0)))+min(max(box.x,box.y),.0)-29.;
    float rightGlass=1.-smoothstep(-.5,1.28,sd);
    float leftGlass=1.-smoothstep(1.12,1.72,l);
    float header=1.-smoothstep(.24,1.15,length((pt-vec2(310.,800.))/vec2(445.,174.)));
    float footer=1.-smoothstep(.32,1.14,length((pt-vec2(434.,82.))/vec2(367.,146.)));
    float glass=max(max(footer,header),max(leftGlass,rightGlass));
    vec2 normal=normalize(delta+vec2(.001));
    vec2 shift=normal*(.021*exp(-abs(sd)*.123)+.002*rightGlass);
    vec3 blur=texture(Scene,uv+shift).rgb;
    for(int j=0;j<12;j++){
        float a=float(j)*2.4;
        vec2 sampleRay=uv+shift+vec2(cos(a),sin(a))*sqrt(float(j)+1.)*5./Pixels;
        blur+=texture(Scene,sampleRay).rgb;
    }
    blur/=13.;
    vec3 c=vec3(.012,.025,.055)+vec3(.027,.052,.081)*exp(-l*.58);
    c+=blur*vec3(.035,.06,.09)*(1.-fade*.53);
    vec2 st=p+cursor*.054;
    float mist=haze(st*1.32+t*.005);
    float thread=haze(1.64*st-mist*1.84);
    c+=vec3(.03,.109,.164)*pow(thread*1.51,3.)*(1.-fade)*exp(-abs(l-.9)*2.);
    c+=mood*.052*exp(-abs(l-.88)*5.);
    c+=silver*stars(st*9.)*.38*(1.-fade);
    c+=brass*stars((p+cursor*.106)*4.-vec2(t*.019,.0))*.55*(1.-fade);
    c+=brass*.09*exp(-abs(length(p-vec2(.7,.4))-1.87)*310.);
    c+=silver*.064*exp(-abs(length(p+vec2(.1,1.))-2.19)*370.);
    c*=1.-.52*fade;
    if(hand){
        vec3 tint=mix(ivory,tone(),.32);
        vec2 v=rot(.38*sin(t*.56))*p;
        float lens=exp(-l*l*1.43);
        c=bg*(1.-.52*lens)+tint*(.115*lens+.061*exp(-abs(l-1.)*11.));
        c+=ivory*stars(v*4.21-t*.042)*(.36+.36*lens)*(1.-smoothstep(1.04,1.46,l));
        c+=ivory*stars(v*12.+t*.093)*.47*(1.-smoothstep(.8,1.34,l));
    }
    if(l<1.34){
        float ang=atan(p.x,p.y)/tau;
        vec2 f=rot(.2)*p;
        c+=brass*.28*line(l-1.143,.00035)*(.14+.86*rule(ang,4.,.052));
        c+=silver*.29*line(l-1.125,.0004)*(.47+.53*cos(ang*tau*5.+t*.18));
        c+=brass*.44*line(l-1.183,.006)*rule(ang,120.,.021);
        c+=brass*.65*line(l-1.185,.017)*rule(ang,12.,.011);
        c+=brass*.18*line(l-.769,.0006);
        float trail=fract(ang+t*.009+Design.z*.75);
        c+=mood*line(l-1.094,.001)*pow(trail,6.);
        c+=silver*spark(p-rot((t*.009+Design.z*.75)*tau)*vec2(.0,1.094));
        // Orbital cast shadows and indirect light in the empty space.
        float r=(hand?.474:.426)+.078*Design.x;
        c+=mood*(.235*exp(-abs(l-r)*10.)+.067*exp(-l*1.4));
        vec3 o=vec3(0.,0.,4.4);
        vec3 d=normalize(vec3(p*(1.+.2*(1.-open)),-4.4));
        float z=1.e4;
        float b=dot(o,d),disc=b*b-dot(o,o)+r*r;
        if(disc>0.){
            z=-b-sqrt(disc);
            vec3 n=normalize(o+z*d);
            n.xy+=cursor*.029;
            c=globe(normalize(n),d,t);
        }
        float theta=t*(.092+Design.y*.03)+Design.x*1.14+(.8-open)*1.8;
        vec2 tilt=cursor*.224+vec2(-.045,.071);
        if(hand)tilt+=vec2(sin(t*.57),cos(t*.39))*.135;
        wheel(o,d,vec3(tilt,1.),1.005,.051,-t*.003,.0,z,c);
        wheel(o,d,vec3(tilt,1.),.928,.008,t*.012,2.,z,c);
        wheel(o,d,vec3(tilt+vec2(.23,.26),1.),.847,.026,t*.014,1.,z,c);
        wheel(o,d,vec3(-.47+tilt.x,.83+tilt.y,.395+.19*sin(theta)),.913,.019,-theta*.12,2.,z,c);
        wheel(o,d,vec3(.69+tilt.x,.42+tilt.y,.37+.25*cos(theta)),.787,.017,theta*.25,2.,z,c);
        wheel(o,d,vec3(tilt+vec2(.53*cos(theta),.63*sin(theta)),.39),.683,.038,theta*.18,1.,z,c);
        wheel(o,d,vec3(.21+tilt.x,-.73+tilt.y,.34),.57,.010,theta*.2,2.,z,c);
        vec2 moon=rot(t*.148+Design.x*4.)*vec2(.0,.776);
        vec2 a=p-moon;
        c+=.36*brass*exp(-length(a)*22.);
        if(length(a)<.032){
            vec3 n=normalize(vec3(a,sqrt(max(0.,.032*.032-dot(a,a)))));
            c=metal(reflect(d,n),brass,n)+.14*brass;
        }
        vec2 gl=p-rot(-.79+cursor.x*.25)*vec2(0.,1.02);
        c+=ivory*.83*spark(gl)+vec3(.97,.61,.28)*.2*exp(-length(gl)*13.);
    }
    c+=vec3((hash(gl_FragCoord.xy)-.5)*.012);
    if(hand){
        // Tiny, moving reflections belong to particular points of the ring.
        vec2 j=rot(t*.282)*vec2(0.,1.045);
        c+=ivory*shineDetail(p-j)*.93+silver*shineDetail(p+j*.91)*.89;
        c+=vec3(.61,.82,1.)*exp(-abs(l-.51)*31.)*.19;
        c+=ivory*.031*exp(-l*l*1.2);
        fragColor=vec4(mix(c,bg,smoothstep(1.28,1.58,l)),1.);
        return;
    }
    vec2 loc=(ui-vec2(.88888889,.5))*vec2(.5625,-1.)+.5;
    vec4 face=texture(Face,clamp(loc,0.,1.));
    if(min(loc.x,loc.y)<0. || max(loc.x,loc.y)>1.)face.a=0.;
    vec3 real=bg*(1.-open*.25);
    vec3 backdrop=mix(real,blur,.73*glass);
    vec3 crystal=vec3(.58,.97,1.);
    float bevel=exp(-abs(sd)*.59);
    float halo=exp(-abs(sd)*.115);
    float luminance=dot(blur,vec3(.21,.72,.07));
    float op=mix(.55+.22*luminance,.64+.23*luminance,rightGlass);
    c+=vec3(.042,.077,.103)*rightGlass*pow(clamp(ui.y,0.,1.),4.);
    float sheen=exp(-abs(.58*ui.x+ui.y-1.36-.092*cursor.x)*8.);
    c+=silver*.037*sheen;
    vec3 lit=mix(backdrop,c,op*glass);
    vec3 emission=max(c-vec3(.08,.135,.176),0.);
    lit+=emission*(1.-op)*glass;
    float spec=pow(.5+.5*cos(sd*.063+pt.y*.008+pt.x*.004+t*.48),3.);
    lit+=crystal*(.18+.66*spec)*bevel+silver*.073*halo;
    lit+=crystal*exp(-abs(sd+6.)*.8)*(.07+.15*spec);
    lit=mix(lit,face.rgb,face.a);
    fragColor=vec4(mix(bg,lit,smoothstep(0.,.91,open)),1.);
}
