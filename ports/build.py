#!/usr/bin/env python3
"""JDK 25 + Python 3.9+ + curl. Run with a Minecraft release or --all."""
import argparse,hashlib,json,os,shutil,subprocess,zipfile
from sdk import root,cache,fetch,versions,java,cp,prepare
from pathlib import Path
from adapt import adapt
from resources import resources,release

def compile_tools():
    tools=json.loads((root/'tools.json').read_text())
    files=[fetch(a['url'],cache/'lib'/a['path'],a['sha1']) for a in tools]
    build=cache/'tools'
    build.mkdir(exist_ok=True)
    subprocess.run([java.parent/'javac','-encoding','UTF-8','-d',build,'-cp',cp(files),root/'Names.java',root/'Link.java'],check=True)
    return [java,'-Xmx1100m','-XX:ActiveProcessorCount=4','-cp',cp([build]+files)]

def build(v,tools,out):
    print('Building '+v,flush=True)
    classpath=prepare(v)
    d=cache/v
    if (d/'merged.tsrg').exists():
        if not (d/'named.jar').exists():
            subprocess.run(tools+['Names',d],check=True)
        classpath=str(d/'named.jar')+os.pathsep+classpath
    src=d/'dev/aevum'
    for path in [src,d/'bin',d/'linked']:
        if path.exists():shutil.rmtree(path)
    shutil.copytree(root.parent/'src/main/java/dev/aevum',src)
    adapt(v,src)
    jdk=json.loads((d/'mc.json').read_text())['javaVersion']['majorVersion']
    paths=[i.relative_to(d).as_posix() for i in sorted(src.rglob('*.java'))]
    (d/'sources.txt').write_text('\n'.join(paths)+'\n')
    subprocess.run([java.parent/'javac','-J-XX:ActiveProcessorCount=4','-encoding','UTF-8','-proc:none',
                    '--release',str(jdk),'-classpath',classpath,'-d','bin','@sources.txt'],check=True,cwd=d)
    result=subprocess.run(tools+['Link',d],check=True,stdout=subprocess.PIPE,text=True)
    print(result.stdout.strip(),flush=True)
    files=resources(v,src)
    for item in (d/'linked').rglob('*.class'):
        name=item.relative_to(d/'linked').as_posix()
        if not name.startswith('dev/aevum/') or 'TimeTests' in name:raise ValueError(name)
        files[name]=item.read_bytes()
    for group in ('mixins','client'):
        for cls in files['aevum.mixins.json'][group]:
            if 'dev/aevum/mixin/'+cls.replace('.','/')+'.class' not in files:raise ValueError(cls)
    dest=out/('aevum-forge-'+v+'-'+release+'.jar')
    with zipfile.ZipFile(dest.with_suffix('.tmp'),'w') as jar:
        for k in sorted(files):
            data=files[k]
            if isinstance(data,dict):data=json.dumps(data,ensure_ascii=False,indent=2)+'\n'
            if k.endswith(('.json','.mcmeta')):json.loads(data)
            jar.writestr(zipfile.ZipInfo(k),data,compress_type=zipfile.ZIP_DEFLATED)
    dest.with_suffix('.tmp').replace(dest)
    return {'mc':v,'forge':versions[v]['forge'],'java':jdk,'jar':dest.name,'sha256':hashlib.sha256(dest.read_bytes()).hexdigest(),
            'linkChecks':int(result.stdout.split('verified ')[1].split()[0]),'mixins':len(files['aevum.mixins.json']['mixins']),'clientMixins':len(files['aevum.mixins.json']['client'])}

if __name__=='__main__':
    parser=argparse.ArgumentParser()
    parser.add_argument('targets',nargs='*')
    parser.add_argument('--all',action='store_true')
    parser.add_argument('--out',type=Path,default=root/'build/libs')
    args=parser.parse_args()
    targets=list(versions) if args.all else args.targets
    if not targets or any(v not in versions for v in targets):parser.error('Choose --all or versions from versions.json')
    args.out.mkdir(parents=True,exist_ok=True)
    tools=compile_tools()
    report=[]
    for v in targets:
        try:report.append(build(v,tools,args.out))
        except subprocess.CalledProcessError as ex:
            if ex.stdout:print(ex.stdout)
            raise
    (args.out/'matrix.json').write_text(json.dumps(report,indent=2)+'\n')
