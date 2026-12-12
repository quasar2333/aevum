"""Bind the original GLSL to the release-specific post chain API."""
from copy import deepcopy
from pathlib import Path
src=Path(__file__).resolve().parent.parent/'src/main/resources/assets/aevum/shaders/core'

def add(f,files):
    base='assets/aevum/'
    fx=base+'post_effect/'
    shader=base+'shaders/post/'
    time=files[fx+'time.json']
    def stage(key,text,inputs):
        p=deepcopy(time['passes'][0])
        p['inputs']=[]
        samplers=''
        for name,value in inputs.items():
            target={'sampler_name':name,'target':value}
            if name in ('Depth','LocalDepth'):target['use_depth_buffer']=True
            if name in ('Face','Film','Adjacent','Light','InputTex'):target['bilinear']=True
            p['inputs'].append(target)
            samplers+=f'uniform sampler2D {name}Sampler;\n#define {name} {name}Sampler\n'
        txt=files[shader+'time.fsh']
        header=txt[:txt.index('uniform sampler2D SceneSampler;')]+samplers+txt[txt.index('layout(location = 0) in' if f>=66 else 'in vec2 texCoord;'):txt.index('#define Scene')]
        files[shader+key+'.fsh']=header+'#define uv texCoord\n#define Pixels Info.xy\n'+text
        if f<=54:
            item=deepcopy(files[shader+'time.json'])
            item['fragment']=p['program']='aevum:post/'+key
            item['samplers']=[dict(name=name+'Sampler') for name in inputs]
            item['uniforms']=[d for d in item['uniforms'] if d['name'] not in ('SceneSize','DepthSize')]
            files[shader+key+'.json']=item
        else:p['fragment_shader']='aevum:post/'+key
        return p
    def post(key,text,inputs):
        p=stage(key,text,inputs)
        files[fx+key+'.json']={'targets':{'swap':{}},'passes':[p,deepcopy(time['passes'][-1])]}
    body=(src/'orrery.fsh').read_text().replace('metal(', 'aevumMetal(').replace('thread','aevumThread')
    body='#define Hand Sphere\n#define Design Phase\n'+body[body.index('const float tau'):]
    post('dial',body,dict(Scene='minecraft:main',Face='aevum:face'))
    post('hand',body.replace('texture(Face,','texture(Scene,'),dict(Scene='minecraft:main'))
    echo=(src/'echo.fsh').read_text()
    echo='#define Playback Sphere\n#define Size Motion.yz\n#define Fraction Motion.x\n'+echo[echo.index('vec4 exposure'):echo.index('uniform vec4 Playback')]+echo[echo.index('void main'):]
    echo=echo.replace("fragColor=vec4(c,1.);","fragColor=Info.x>0.?vec4(c,1.):texture(Scene,uv);")
    post('film',echo,dict(Scene='minecraft:main',Film='aevum:face',Adjacent='aevum:adjacent'))
    local='''
void main(){
    float z=min(texture(Depth,uv).r,texture(LocalDepth,uv).r);
    vec4 v=InvPV*vec4(uv*2.-1.,z*2.-1.,1.);
    vec3 pos=v.xyz/max(v.w,1e-6);
    float dist=Sphere.w-length(pos-Sphere.xyz);
    float aa=clamp(fwidth(dist)*.64,.015,.24);
    float mask=smoothstep(-aa,aa,dist);
    // A cutout or translucent flame can leave only background depth.
    // Extend local coverage into the gap, never over a nearer live object.
    if(mask<1. && dot(pos-Sphere.xyz,pos)>0.){
        vec3 ray=normalize(pos);
        float gap=Sphere.w-length(ray*max(0.,dot(ray,Sphere.xyz))-Sphere.xyz);
        if(gap>0.){
            float guard=0.;
            for(int i=0;i<8;i++){
                vec2 dir=vec2(cos(.78539816*float(i)),sin(.78539816*float(i)));
                vec2 at=clamp(uv+dir*(.016*Pixels.y)/Pixels,vec2(0.),vec2(1.));
                float z=texture(LocalDepth,at).r;
                vec4 nearPoint=InvPV*vec4(at*2.-1.,z*2.-1.,1.);
                vec3 p=nearPoint.xyz/max(nearPoint.w,1e-6);
                guard=max(guard,smoothstep(.04,.32,Sphere.w-length(p-Sphere.xyz)));
            }
            mask=max(mask,guard*smoothstep(0.,.24,gap));
        }
    }
    fragColor=mix(texture(Scene,uv),texture(LocalScene,uv),mask);
}
'''
    if f>=65:
        local=local.replace('z*2.-1.', 'AevumDepth(z)')
        local='''#if defined(RENDERPEARL_DEPTH_IS_ZERO_TO_ONE) || defined(DEPTH_IS_ZERO_TO_ONE)
#define AevumDepth(d) d
#else
#define AevumDepth(d) (d*2.-1.)
#endif
'''+local
    post('local',local,dict(Scene='minecraft:main',Depth='minecraft:main',LocalScene='aevum:face',LocalDepth='aevum:face'))
    post('badge','''
void main(){
    vec2 pt=vec2(uv.x,1.-uv.y)*Pixels/Info.z;
    vec2 q=(pt-vec2(7.))/vec2(134.,29.);
    vec4 art=texture(Face,clamp(q,0.,1.));
    float cover=all(greaterThanEqual(q,vec2(0.)))&&all(lessThanEqual(q,vec2(1.)))?art.a:0.;
    fragColor=vec4(mix(texture(Scene,uv).rgb,art.rgb,cover),1.);
}
''',dict(Scene='minecraft:main',Face='aevum:face'))
    # The intermediate alpha is the field mask. Keep it until composition.
    passes=[deepcopy(time['passes'][0])]
    diffusion=(src/'diffusion.fsh').read_text()
    for axis,source,step in [('x','swap','vec2(2.5/Pixels.x,0.)'),('y','glow_x','vec2(0.,2.5/Pixels.y)')]:
        fragment='#define Direction '+step+'\n'+diffusion[diffusion.index('vec3 source'):]
        p=stage('glow_'+axis,fragment,dict(InputTex=source))
        p['output']='glow_'+axis
        passes.append(p)
    finish=(src/'finish.fsh').read_text()
    finish='#define Look vec4(mod(Info.w,2.),mod(floor(Info.w*.5),2.),Phase.x,step(4.,Info.w))\n'+finish[finish.index('float lum'):].replace('Phase.x','Motion.y')
    color=stage('resolve',finish,dict(Source='swap',Light='glow_y',Previous='aevum:face'))
    color['output']='minecraft:main'
    files[fx+'radiance.json']={'targets':{'swap':{},'glow_x':{},'glow_y':{}},'passes':passes+[color]}
