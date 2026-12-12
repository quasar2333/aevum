#version 150
uniform sampler2D Scene;
uniform sampler2D Depth;
uniform mat4 InvPV;
uniform vec4 Sphere;
uniform vec4 Phase;
uniform float Style;
uniform vec4 Motion;
uniform vec2 Pixels;
in vec2 uv;
out vec4 fragColor;
const float PI=3.14159265;
const float TAU=6.2831853;
float square(float x){return x*x;}
float rim(float x,float w){return 1.-smoothstep(w,w+max(.0006,fwidth(x)),abs(x));}
float hash(vec2 p){
    vec3 q=fract(p.xyx*vec3(.1031,.1030,.0973));
    q+=dot(q,q.yzx+33.33);
    return fract((q.x+q.y)*q.z);
}
float noise(vec2 p){
    vec2 i=floor(p),u=fract(p);u=u*u*(3.-2.*u);
    return mix(mix(hash(i),hash(i+vec2(1,0)),u.x),mix(hash(i+vec2(0,1)),hash(i+1.),u.x),u.y);
}
float silk(vec2 p){
    mat2 r=mat2(1.62,1.2,-1.2,1.62);
    float v=noise(p)*.55;
    p=r*p+8.;v+=noise(p)*.27;
    p=r*p+9.;v+=noise(p)*.13;
    return v+.05*noise(r*p);
}
float stars(vec2 p){
    vec2 i=floor(p);
    float seed=hash(i);
    vec2 v=fract(p)-.18-.64*vec2(hash(i+2.),hash(i-3.));
    float glint=exp(-90.*(abs(v.x)+abs(v.y)*.115))+exp(-90.*(abs(v.y)+abs(v.x)*.115));
    return smoothstep(.70,1.,seed)*(exp(-dot(v,v)*235.)+.64*glint);
}
float ticks(float u,float count,float w) {
    float d=abs(fract(u*count+.5)-.5);
    return 1.-smoothstep(w,w+min(.21,fwidth(u)*count),d);
}
// Bevelled index, paired rails, diamond apertures and moving pinpoints.
float zodiac(vec3 n,float phi){
    vec3 axis=normalize(vec3(.29,1.,.22));
    vec3 east=normalize(cross(vec3(.0,.0,1.),axis));
    vec3 north=cross(axis,east);
    float lat=dot(n,axis)+.074;
    float lon=atan(dot(n,north),dot(n,east))/TAU+phi;
    float dx=abs(fract(lon*12.+.5)-.5)*TAU/12.;
    float band=abs(lat);
    float engraved=rim(band-.045,.0009)*.53+rim(band-.055,.00042)*.36;
    float minor=ticks(lon,120.,.023)*rim(band-.037,.005)*.43;
    float major=ticks(lon,60.,.013)*rim(band-.030,.012)*.86;
    float diamond=rim(dx*1.55+band-.064,.0031);
    float inset=rim(dx*1.55+band-.027,.0046);
    float pin=exp(-90.*length(vec2(dx,lat)));
    float gate=smoothstep(.035,.056,dx);
    return gate*(engraved+minor+major)+diamond+inset+.96*pin+rim(lat,.0005)*.15;
}
vec3 palette(float y,vec3 shade,vec3 mid,vec3 tip){
    vec3 base=mix(shade,mid,smoothstep(.01,.55,y));
    return mix(base,tip,smoothstep(.45,.95,y));
}
vec3 grade(vec3 c,float mode) {
    float y=dot(c,vec3(.2126,.7152,.0722));
    if(mode<0.)return mix(c.bgr,palette(y,vec3(.034,.019,.117),vec3(.41,.274,.69),vec3(.61,1.,1.)),.76);
    if(mode==0.)return mix(c,palette(y,vec3(.018,.024,.072),vec3(.326,.38,.51),vec3(1.,.87,.57)),.93);
    if(mode<1.)return mix(c,palette(y,vec3(.014,.06,.115),vec3(.09,.55,.63),vec3(.82,1.,.93)),.7);
    if(mode>1.)return mix(c,palette(y,vec3(.102,.015,.06),vec3(.83,.28,.105),vec3(1.,.93,.65)),.64);
    return c;
}
void main(){
    vec3 src=texture(Scene,uv).rgb;
    vec2 screen=uv*2.-1.;
    float depth=texture(Depth,uv).r;
    vec4 hp=InvPV*vec4(screen,depth*2.-1.,1.);
    vec3 p=hp.xyz/max(hp.w,.000001);
    float dist=length(p);
    vec3 rd=p/max(dist,.0001);
    vec3 center=Sphere.xyz;
    // The etched interface has one lifetime. Switching clocks can only
    // change its light and the colour wave inside it.
    bool wide=Sphere.w>=80.&&Sphere.w<4096.;
    float launch=smoothstep(.0,wide?1.65:.86,Motion.x);
    float r=Sphere.w;
    if(length(center)>=r)r*=mix(.002,1.,launch);
    float mode=Phase.z;
    float idle=wide?.65:.125;
    vec2 aspect=vec2(Pixels.x/Pixels.y,1.);
    float radial=length(screen*aspect)/length(aspect);
    float b=dot(center,rd),q=dot(center,center)-r*r;
    float discriminant=b*b-q;
    float root=sqrt(max(discriminant,0.));
    float near=b-root,far=b+root;
    bool eye=q<0.;
    if(discriminant<=0. || far<0. || near>dist+.01){fragColor=vec4(src,0.);return;}
    float hit=eye?far:near;
    vec3 n=(rd*hit-center)/r;
    float facing=clamp(abs(dot(n,rd)),0.,1.);
    float shell=(1.-smoothstep(dist-.08,dist+.01,hit))*step(0.,hit);
    float sdf=length(p-center)-r;
    float material=1.-smoothstep(-.08,.08,sdf);
    // Relief starts at the circumference, leaving a shrinking core in
    // the previous palette. Other rate changes travel from the centre.
    bool release=mode==1.&&Motion.y!=1.;
    float wave=smoothstep(.0,.94,Phase.y);
    float coord=eye?radial+.035*min(1.,dist/r):clamp(length(center-rd*b)/r,0.,1.);
    float front=release?1.14-1.29*wave:1.29*wave-.14;
    float signedWave=coord-front;
    if(!eye&&mode==0.&&Motion.z>=0.){
        // For material actually in the volume use the server wave front.
        coord=mix(coord,clamp(length(p-center)/r,0.,1.),material);
        front=Motion.z/Sphere.w;
        signedWave=coord-front;
    }
    float change=smoothstep(-.069,.069,release?signedWave:-signedWave);
    if(mode==Motion.y||(mode==0.&&Motion.z>=Sphere.w-.001&&!eye))change=1.;
    float shock=(mode!=Motion.y?1.:0.)*exp(-square(signedWave*15.))*smoothstep(.0,.12,Phase.y)*(1.-smoothstep(.78,1.03,Phase.y));
    // The tint preset only grades pixels, with no lens or afterimage.
    if(Style>1.5){
        vec3 paint=mix(grade(src,Motion.y),grade(src,mode),change);
        float weight=Phase.x*(eye?1.:material);
        fragColor=vec4(mix(src,paint,weight),1.);
        return;
    }
    bool shellOnly=Style>.5;
    if(shellOnly&&shell<.001){fragColor=vec4(src,1.);return;}
    if(shellOnly)shock=0.;
    float shockTail=shock*.52;
    float phase=shock;
    float swept=smoothstep(0.,.22,Motion.x);
    float strength=mix(Motion.y==1.?idle:1.,mode==1.?idle:1.,change);
    float t=Motion.w;
    float stasis=mix(Motion.y==0.?1.:0.,mode==0.?1.:0.,change);
    float normal=mix(Motion.y==1.?1.:0.,mode==1.?1.:0.,change);
    float rewind=mix(Motion.y<0.?1.:0.,mode<0.?1.:0.,change);
    vec3 primary=mode<0.?vec3(.69,.30,1.):mode==0.?vec3(1.,.66,.20):mode>1.?vec3(1.,.23,.075):vec3(.085,.86,.94);
    vec3 pearl=mode<0.?vec3(.16,1.,.96):mode==0.?vec3(.57,.79,1.):mode>1.?vec3(1.,.81,.25):vec3(.55,1.,.74);
    vec3 ink=mode<0.?vec3(.054,.009,.126):vec3(.009,.03,.091);
    if(change<1.){
        float k=Motion.y;
        vec3 prev=k<0.?vec3(.69,.30,1.):k==0.?vec3(1.,.66,.20):k>1.?vec3(1.,.23,.075):vec3(.085,.86,.94);
        vec3 prevLight=k<0.?vec3(.16,1.,.96):k==0.?vec3(.57,.79,1.):k>1.?vec3(1.,.81,.25):vec3(.55,1.,.74);
        primary=mix(prev,primary,change);
        pearl=mix(prevLight,pearl,change);
    }
    float limb=pow(1.-facing,1.9);
    vec2 flow=vec2(atan(n.z,n.x)*1.35,asin(clamp(n.y,-1.,1.))*2.2);
    // No fragment of the distant dome contributes below the fog onset.
    // Avoid evaluating eight octaves of noise and the engraved dial there.
    float fogLevel=eye?smoothstep(.54,1.35,dist/r):1.;
    bool glass=!eye||fogLevel>0.||depth>=.99998;
    float m=glass?silk(flow*1.61+vec2(.037*t,-.054*t)):.5;
    float frost=glass?silk(flow*vec2(3.6,5.)+m*3.2-vec2(.037*t,.021*t)):.5;
    float corona=exp(-facing*(4.3+frost*4.8));
    float flare=exp(-15.*abs(frost-.54))*(1.-smoothstep(.0,.36,facing));
    float horizon=exp(-square(sdf*3.4))*.24+exp(-abs(sdf)*26.)*.86;
    float heat=shock*.56;
    vec2 grad=vec2(dFdx(facing),dFdy(facing));
    vec2 outward=-grad/max(.00002,length(grad));
    vec2 caustic=vec2(m-.5,frost-.5);
    float lensForce=(.062*shock-.023*shockTail)*(.37+.63*min(dist/6.,1.));
    vec2 eyeWarp=screen*(lensForce+dot(screen,screen)*.003*swept);
    eyeWarp+=vec2(-screen.y,screen.x)*(.014*shockTail-.009*shock);
    float shellImpulse=(1.-launch)*exp(-square(facing*2.));
    vec2 bend=eye?eyeWarp:outward*(limb*.015+corona*.016+shellImpulse*.034)+caustic*(.0011+limb*.007);
    vec2 st=clamp(uv+strength*(bend*(eye?1.:shell)+screen*heat*.003),.001,.999);
    vec2 dispersion=(eye?screen:outward)*(.64+3.7*limb+heat*5.+(eye?8.*shock:0.))*strength/Pixels;
    vec3 c=vec3(texture(Scene,st+dispersion).r,texture(Scene,st).g,texture(Scene,st-dispersion).b);
    float extent=clamp((min(dist,far)-max(0.,near))/r,0.,1.);
    float lens=eye?1.:max(material,.36*extent);
    vec3 toned=grade(c,mode);
    if(change<1.)toned=mix(grade(c,Motion.y),toned,change);
    if(wide&&!eye)toned=mix(toned,c,.22*rewind);
    c=mix(c,toned,lens);
    float y=dot(src,vec3(.2126,.7152,.0722));
    vec2 texel=1./Pixels;
    vec3 right=texture(Scene,uv+texel*vec2(2.,0.)).rgb;
    vec3 above=texture(Scene,uv+texel*vec2(0.,2.)).rgb;
    float contour=smoothstep(.10,.48,max(length(right-src),length(above-src)));
    if(shellOnly&&eye){
        float arc=zodiac(n,.014*t+.092*(1.-launch));
        vec3 tint=mix(primary,pearl,clamp(.32+.6*m,0.,1.));
        fragColor=vec4(mix(src,src*.94+tint*(.045+.48*arc+.055*frost),Phase.x*shell*swept),1.);
        return;
    }
    if(shellOnly){c=src;toned=src;}
    if(eye){
        // Sky seen through the field takes its tint from the interior glass.
        float distanceFog=smoothstep(.54,1.35,dist/r);
        if(r>70.)distanceFog=max(distanceFog,.74*step(.99998,depth));
        vec3 sky=mix(ink,primary*.51,clamp(.59-rd.y*.90,0.,1.));
        float dome=step(.99998,depth);
        if(stasis>0.){
            vec3 fromSky=sky;
            float lat=clamp(.7-rd.y*1.95,0.,1.);
            sky=mix(vec3(.012,.023,.125),vec3(.123,.384,.62),lat);
            float glow=exp(-abs(rd.y-.065-.144*m-.05*sin(n.x*4.))*15.);
            sky+=vec3(.09,.36,.39)*glow*pow(max(.0,frost),1.45);
            sky+=vec3(.69,.305,.105)*exp(-max(0.,rd.y)*17.);
            sky=mix(fromSky,sky,stasis);
        }
        // Additive and translucent particle renderers may leave sky depth.
        // Preserve their light through the glass instead of painting over it.
        float luminous=smoothstep(.38,.81,y);
        float transmission=1.-.97*luminous;
        c=mix(c,sky,strength*distanceFog*(.16+mix(.43,.78,stasis)*dome)*transmission);
        c=mix(c,src,stasis*luminous*.27);
        dome*=transmission;
        c+=strength*(.085+phase*.16)*contour*mix(primary,pearl,y);
        // In an island-scale field the glass often lies behind the far plane.
        // Keep the celestial meridian on its true world-space direction.
        if(r>70.&&r<4096.&&depth>=.99998){
            float sea=exp(-abs(rd.y-.078+.18*n.x-.13*m)*6.8);
            float thread=exp(-abs(rd.y-.078+.18*n.x-.13*m)*25.);
            float fleck=stars(flow*39.+t*.012);
            vec3 twilight=mix(vec3(.13,.08,.32),vec3(.18,.42,.51),m*.83);
            vec3 vapor=(.30+.53*m)*sea*twilight + vec3(.49,.225,.092)*thread*frost;
            vapor+=.29*(.42*fleck+stars(flow*21.-t*.012))*vec3(.77,.8,1.);
            float level=.48+.52*normal-.24*stasis;
            c+=dome*level*(vapor+.052*vec3(.45,.42,.96));
        }
        if(r>70.&&r<4096.){
            if(normal>0.){
                float edgeLight=smoothstep(.024,.3,max(length(right-src),length(above-src)));
                c+=normal*(vec3(.058,.053,.079)*(1.-.68*y)+edgeLight*vec3(.025,.062,.072));
            }
            if(rewind>0.){
                c+=rewind*vec3(.046,.042,.09)*(1.-smoothstep(.01,.35,y));
                c=mix(c,src*.84+.06*pearl,.15*rewind*smoothstep(.18,.64,y));
            }
        }
        float gas=smoothstep(.32,.82,m)*(.21+.36*frost);
        c+=mix(primary,pearl,m)*gas*strength*distanceFog*.24;
        if(r>70.&&r<4096.&&dome>0.){
            float dial=zodiac(n,.006*t+.073*(1.-launch));
            float meridian=dot(n,normalize(vec3(-.5,.61,.79)))-.23;
            float rails=rim(abs(meridian)-.019,.00054)+.32*exp(-63.*abs(meridian));
            float halo=exp(-21.*abs(n.y-.1));
            c+=strength*dome*(mix(primary,pearl,m)*(.55*dial+.24*rails)+halo*.14*primary);
        }
        if(distanceFog>0.)c+=stars(flow*13.+t*.14)*pearl*distanceFog*strength*.84;
    }else{
        // Two layers of iridescent glass with a dark core behind the light.
        float film=clamp(.12+.63*limb+.37*smoothstep(.57,1.,n.y)+.063*(m-.5),0.,.91);
        vec2 mirror=clamp(uv-vec2(n.x,-n.y)*.17+caustic*.009,.003,.997);
        vec3 reflection=texture(Scene,mirror).rgb;
        float polished=pow(1.-facing,3.);
        c=mix(c,reflection,(.023+.18*polished)*shell*strength);
        c=mix(c,ink,film*shell*strength);
        float ribbon=dot(n,normalize(vec3(-.26,.91,-.46)))+.13*sin(n.z*3.+.16*t);
        float band=dot(n,normalize(vec3(.61,.79,.38)))-.12;
        float trail=rim(ribbon,.0015)*.68+exp(-abs(ribbon)*29.)*.17+rim(band,.0011)*.56;
        float arc=zodiac(n,.014*t+.092*(1.-launch));
        float vein=abs(sin((frost*.38+m*.46+facing)*16.));
        vec3 reflected=reflect(rd,n);
        float glint=pow(max(0.,dot(reflected,normalize(vec3(.54,.77,-.31)))),80.);
        float lip=exp(-square((facing-.122-.04*(m-.5))*58.));
        float caustics=exp(-square((facing-.256-.11*(m-.5))*49.));
        vec3 iridescent=.66+.34*cos(vec3(.1,1.94,3.83)+12.6*facing+1.63*m);
        vec3 spectral=mix(primary,pearl,clamp(.53+1.46*(m-.5)+.39*sin(6.*n.y+frost*3.),.0,1.));
        vec3 glow=spectral*(limb*(.46+.25*vein)+corona*.16+flare*.14);
        glow+=mix(primary,pearl,frost)*(.21*pow(max(0.,1.-vein),10.)+.08)*smoothstep(.1,.68,limb);
        glow+=mix(pearl,primary,.72)*arc*.63+pearl*trail*mix(.28,.51,m);
        glow+=iridescent*(.41*polished+.37*lip+.24*caustics)+vec3(.78,.92,1.)*glint*.27;
        glow+=stars(flow*15.+t*.12)*mix(primary,vec3(1.),m)*(.18+.42*limb);
        glow+=stars(flow*31.-t*.2)*spectral*.23;
        if(wide){
            // Tangent-space interference along the actual silhouette.
            // Integrate the bright edge over its projected pixel footprint.
            float aa=clamp(fwidth(discriminant)/max(r*r,.1),.00004,.14);
            float edge=discriminant/max(r*r,.1);
            float silver=1.-smoothstep(.0,aa*1.8,edge);
            float roll=.5+.5*cos(5.*n.y-2.1*n.x+2.*n.z+.72*Motion.w+.72*m);
            float limbGlow=(.48+.52*roll)*exp(-edge*12.);
            vec3 china=mix(pearl,vec3(.94,.965,1.),.58);
            glow*=.82;
            glow+=limbGlow*(.68*china+.56*primary)*(.5+.5*frost)+silver*china*.95;
            glow+=.25*mix(primary,pearl,roll)*exp(-abs(facing-.325-.058*(frost-.5))*35.);
            float haze=smoothstep(.1,.94,limb)*(.18+.36*roll);
            glow+=spectral*haze*pow(m+.16,2.);
            // A clear optical axis for a distant subject, no painted HUD.
            float aperture=smoothstep(.18,.72,1.-facing);
            c=mix(mix(src,toned,.67*(1.-normal)),c,.19+.81*aperture);
            glow*=.15+.85*smoothstep(.0,.39,1.-facing);
            glow+=.24*arc*mix(china,primary,.28)*(.25+.75*aperture);
        }
        // The physical rim remains readable even while the interior has
        // completely returned to its ordinary palette.
        c+=shell*max(strength,.36)*glow;
    }
    float vein=1.-smoothstep(.0,.075,abs(sin(65.*sdf)));
    if(!shellOnly)c+=strength*primary*horizon*(.68+.21*vein);
    c+=strength*(primary+pearl)*heat*.28;
    c=mix(c,vec3(1.)-c.gbr,phase*heat*.55*strength);
    float mask=eye?1.:clamp(shell+.85*material,0.,1.);
    if(eye){
        c=mix(src,c,swept);
        c+=strength*(shock*(.084*pearl+.09*primary)+.135*primary*shock*exp(-abs(signedWave)*78.));
    } else {
        c=mix(src,c,swept);
        if(wide){
            float coverage=smoothstep(0.,max(1e-3,fwidth(discriminant)*.82),discriminant);
            mask*=coverage;
            c=mix(src,c,coverage);
        }
    }
    fragColor=vec4(mix(src,clamp(c,0.,1.),Phase.x),mask*swept*Phase.x);
}
