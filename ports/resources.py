"""Pack formats and graphics backends are keyed to the exact Forge target."""
import json, zipfile
from sdk import root,versions,cache
res=root.parent/'src/main/resources'
release='0.15.0-alpha.2'

def crystal():
    # Two quartz hoops with an inset eight-facet lens and suspension crown.
    elements=[]
    def rect(x,y,z,w,h,d,tex,angle=0):
        el={'from':[x,y,z],'to':[x+w,y+h,z+d],'shade':tex!='light',
            'faces':{face:{'texture':'#'+tex} for face in ('up','down','east','west','south','north')}}
        if angle:el['rotation']={'axis':'z','angle':angle,'origin':[8,8,8]}
        elements.append(el)
    for a in (0,45):
        for offset in (1,14.2):
            rect(5.2,offset,7,5.6,.8,2,'quartz',a)
            rect(offset,5.2,7,.8,5.6,2,'quartz',a)
        for offset in (2,13.6):
            rect(5.6,offset,7.35,4.8,.4,1.3,'light',a)
            rect(offset,5.6,7.35,.4,4.8,1.3,'light',a)
        for side in (2.3,12.8):
            rect(7.55,side,7.15,.9,.9,1.7,'cap',a)
            rect(side,7.55,7.15,.9,.9,1.7,'cap',a)
    rect(5.1,5.1,6.8,5.8,5.8,2.4,'light',45)
    rect(5.6,5.6,6.1,4.8,4.8,3.8,'glass',0)
    rect(6.4,6.4,5.9,3.2,3.2,4.2,'facet',45)
    rect(7.45,7.45,5.6,1.1,1.1,4.8,'light',45)
    rect(7,15,7,2,.85,2,'cap')
    views={'gui':([9,-22,0],[0,0,0],.95),'ground':([0,0,0],[0,2,0],.44),
           'fixed':([0,0,0],[0,0,0],.82),'firstperson_righthand':([5,-18,6],[.5,3.7,1.2],.62),
           'thirdperson_righthand':([0,82,-15],[0,3,1.5],.56)}
    for k in ('firstperson','thirdperson'):views[k+'_lefthand']=views[k+'_righthand']
    tex={'quartz':'quartz_block_side','cap':'gold_block','light':'sea_lantern','glass':'light_blue_stained_glass','facet':'amethyst_block','particle':'calcite'}
    return {'ambientocclusion':False,'gui_light':'front','textures':{k:'minecraft:block/'+v for k,v in tex.items()},
            'display':{k:{'rotation':a,'translation':b,'scale':[c,c,c]} for k,(a,b,c) in views.items()},'elements':elements}

def lens(f,files):
    # The same signed-distance field, refraction, dispersion and radial wave
    # as the legacy world shader. Only the post-processing interface changes.
    source=(res/'assets/aevum/shaders/core/veil.fsh').read_text()
    body=source[source.index('const float PI'):]
    header='#version '+('330' if f>=59 else '150')+'\n'
    if f>=66:header+='#extension GL_ARB_separate_shader_objects : require\n'
    loc='layout(location = 0) ' if f>=66 else ''
    header+='uniform sampler2D SceneSampler;\nuniform sampler2D DepthSampler;\n'+loc+'in vec2 texCoord;\n'+loc+'out vec4 fragColor;\n'
    args=['InvPV','Sphere','Phase','Motion','Info']
    if f>=56:
        header+='layout(std140) uniform Field { mat4 InvPV; vec4 Sphere; vec4 Phase; vec4 Motion; vec4 Info; };\n'
    else:
        header+='uniform mat4 InvPV; uniform vec4 Sphere; uniform vec4 Phase; uniform vec4 Motion; uniform vec4 Info;\n'
    header+='#define Scene SceneSampler\n#define Depth DepthSampler\n#define uv texCoord\n#define Pixels Info.xy\n#define Style Info.z\n'
    if f>=65:
        header+='''#if defined(RENDERPEARL_DEPTH_IS_ZERO_TO_ONE) || defined(DEPTH_IS_ZERO_TO_ONE)
#define AE_DEPTH(d) d
#else
#define AE_DEPTH(d) (d*2.-1.)
#endif
'''
        body=body.replace('depth*2.-1.', 'AE_DEPTH(depth)')
    files['assets/aevum/shaders/post/time.fsh']=header+body
    vertex='minecraft:'+('post/blit' if f<59 else 'core/screenquad' if f<67 else 'core/screentriangle')
    first={'inputs':[{'sampler_name':'Scene','target':'minecraft:main'},
                      {'sampler_name':'Depth','target':'minecraft:main','use_depth_buffer':True}], 'output':'swap'}
    copy={'inputs':[{'sampler_name':'In','target':'swap'}],'output':'minecraft:main'}
    if f<=54:
        first['program']='aevum:post/time'
        copy['program']='minecraft:post/blit'
        def field(n,k=4):
            return dict(name=n,type='matrix4x4' if k==16 else 'float',count=k,values=[float(j%5==0) if k==16 else 1.0 for j in range(k)])
        files['assets/aevum/shaders/post/time.json']={'vertex':vertex,'fragment':'aevum:post/time',
            'samplers':[{'name':n+'Sampler'} for n in ['Scene','Depth']],
            'uniforms':[field('ProjMat',16),field('OutSize',2),field('SceneSize',2),field('DepthSize',2)]+[field(n,16 if n=='InvPV' else 4) for n in args]}
    else:
        first.update(vertex_shader=vertex,fragment_shader='aevum:post/time')
        copy.update(vertex_shader=vertex,fragment_shader='minecraft:post/blit')
        if f==55:
            first['uniforms']=[dict(name=n,type='matrix4x4' if n=='InvPV' else 'vec4',values=[0.]*(16 if n=='InvPV' else 4)) for n in args]
            copy['uniforms']=[dict(name='ColorModulate',type='vec4',values=[1.]*4)]
        else:
            # Eight std140 columns match the 128-byte buffer populated by Lens.
            first['uniforms']={'Field':[dict(name='Column'+str(i),type='vec4',value=[0.]*4) for i in range(8)]}
            copy['uniforms']={'BlitConfig':[dict(name='ColorModulate',type='vec4',value=[1.]*4)]}
    files['assets/aevum/post_effect/time.json']={'targets':{'swap':{}},'passes':[first,copy]}

def resources(v,src):
    version=versions[v]['forge']
    f=int(version.split('.')[0])
    files={'LICENSE':(root.parent/'LICENSE').read_bytes()}
    files['META-INF/MANIFEST.MF']='Manifest-Version: 1.0\r\nMixinConfigs: aevum.mixins.json\r\nImplementation-Version: '+release+'\r\n\r\n'
    toml=(res/'META-INF/mods.toml').read_text()
    files['META-INF/mods.toml']=toml.replace('[47,48)',f'[{f},{f+1})').replace('0.14.0',release).replace('[47.4.10,48)',f'[{version},{f+1})').replace('[1.20.1,1.20.2)',f'[{v}]')
    with zipfile.ZipFile(cache/v/'patched.jar') as z:
        pack=json.loads(z.read('version.json'))['pack_version'] if 'version.json' in z.namelist() else versions[v]['pack']
    meta={'description':'Aevum · 时域'}
    if 'resource_major' in pack:
        # Match Forge's mod pack. Client resources are automatically collected
        # in the Forge resource pack. The mod itself advertises its data version.
        major=pack['data_major']
        minor=pack['data_minor']
        meta.update(min_format=[major,minor] if minor else major,max_format=major)
    else:
        meta['pack_format']=pack['resource']
        if f>=49:meta['supported_formats']=[pack['resource'],pack['data']]
    files['pack.mcmeta']={'pack':meta}
    mix=json.loads((res/'aevum.mixins.json').read_text())
    mix.pop('refmap')
    for group,folder,prefix in [('mixins','mixin',''),('client','mixin/client','client.')]:
        present={prefix+k.stem for k in (src/folder).glob('*.java')}
        keep=[s for s in mix[group] if s in present]
        mix[group]=keep+sorted(present-set(keep))
    files['aevum.mixins.json']=mix
    files['aevum.png']=(res/'aevum.png').read_bytes()
    recipe=json.loads((res/'data/aevum/recipes/chronometer.json').read_text())
    if f>=50:recipe['result']={'id':'aevum:chronometer','count':1}
    if f>=53:recipe['key']={k:val['item'] for k,val in recipe['key'].items()}
    files['data/aevum/'+('recipe' if f>=51 else 'recipes')+'/chronometer.json']=recipe
    for file in (res/'assets').rglob('*'):
        if file.is_file() and (f<=52 or 'lang' in file.parts):
            files[file.relative_to(res).as_posix()]=file.read_bytes()
    if f>=53:
        # A 2x2 opaque white texel source for emissive vertex colours.
        files['assets/aevum/textures/misc/light.png']=bytes.fromhex('89504e470d0a1a0a0000000d494844520000000200000002080600000072b60d240000000e49444154789c63f80f050c3006008f820ff13ca556510000000049454e44ae426082')
        files['assets/aevum/models/item/chronometer.json']=crystal()
        if f>=54:
            files['assets/aevum/items/chronometer.json']={'model':{'type':'minecraft:model','model':'aevum:item/chronometer'}}
        lens(f,files)
        from optical_resources import add
        add(f,files)
    return files
