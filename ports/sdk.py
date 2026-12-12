"""Small, isolated build cache using the dependencies and processors in the pinned Forge manifests."""
import os, json, sys, subprocess, zipfile, hashlib, shutil, tempfile, re
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

root=Path(__file__).resolve().parent
cache=Path(os.environ.get('AEVUM_CACHE',root/'build/cache')).resolve()
cache.mkdir(exist_ok=True,parents=True)
versions=json.loads((root/'versions.json').read_text())
java=Path(os.environ['JAVA_HOME'])/'bin/java'
def fetch(url,path,digest=None):
    path.parent.mkdir(parents=True,exist_ok=True)
    def valid(p):
        return p.is_file() and (not digest or hashlib.sha1(p.read_bytes()).hexdigest()==digest)
    if not valid(path):
        if not url.startswith('https://'): raise ValueError(url)
        with tempfile.TemporaryDirectory(dir=path.parent) as folder:
            part=Path(folder)/'download'
            subprocess.run(['curl','--retry','3','-fsSL','--connect-timeout','15','--max-time','240',url,'-o',str(part)],check=True)
            if not valid(part): raise ValueError('checksum mismatch: '+url)
            part.replace(path)
    return path
def manifest(v):
    desc=versions[v]
    mc=json.loads(fetch(desc['meta'],cache/v/'mc.json',desc['sha1']).read_text())
    full=v+'-'+desc['forge']
    file=full+'-installer.jar'
    base='https://maven.minecraftforge.net/net/minecraftforge/forge/'+full+'/'
    sha=desc['installer']
    with zipfile.ZipFile(fetch(base+'forge-'+file,cache/file,sha)) as z:
        prof=json.loads(z.read('install_profile.json'))
        ver=json.loads(z.read('version.json'))
        for name in z.namelist():
            if name.startswith('maven/') and name.endswith('.jar'):
                p=cache/'lib'/name[6:]
                p.parent.mkdir(exist_ok=True,parents=True)
                if not p.exists(): p.write_bytes(z.read(name))
    return mc,prof,ver
def fetcher(mc,prof,ver):
    arts={a['name']:a['downloads']['artifact'] for doc in [mc,prof,ver] for a in doc['libraries'] if 'artifact' in a['downloads']}
    def get(name):
        a=arts[name]
        p=cache/'lib'/a['path']
        return fetch(a['url'],p,a['sha1'])
    return arts,get
def mainclass(jar):
    with zipfile.ZipFile(jar) as z:
        return re.search('Main-Class: ([^\\r\\n]+)',z.read('META-INF/MANIFEST.MF').decode()).group(1)
def cp(files):return os.pathsep.join(map(str,files))
def prepare(v):
    folder=cache/v
    cpfile=folder/'classpath'
    if cpfile.exists() and (folder/'patched.jar').is_file() and all(Path(f).exists() for f in cpfile.read_text().split(os.pathsep)):return cpfile.read_text()
    print(v,'preparing',flush=True)
    mc,prof,ver=manifest(v)
    arts,get=fetcher(mc,prof,ver)
    needed=[n for n in arts if re.match(r'^(com.mojang:(?:datafixerupper|logging|authlib|brigadier)|net.minecraftforge:(?:forge|fmlcore|fmlloader|eventbus|javafmllanguage|forgespi|mergetool-api)|org.spongepowered:mixin|org.lwjgl:lwjgl(?:-glfw|-opengl)?|org.joml:joml|org.slf4j:slf4j-api|it.unimi.dsi:fastutil|io.netty:netty-(?:buffer|common|transport)|com.google.guava:guava|com.google.code.gson:gson|org.apache.commons:commons-lang3|org.ow2.asm:asm(?:-tree|-commons)?):',n) and 'natives' not in n and (not n.startswith('net.minecraftforge:forge:') or n.endswith(':universal'))]
    with ThreadPoolExecutor(7) as pool:
        jars=list(pool.map(get,needed))
    client=folder/'patched.jar'
    if not client.exists():
        with tempfile.TemporaryDirectory(dir=folder) as t, open(folder/'patch.log','w') as out:
            tmp=Path(t)
            data={k:tmp/(k+'.jar') for k in prof['data']}
            def game(k):
                a=mc['downloads'][k]
                return fetch(a['url'],tmp/(k+'.jar'),a['sha1'])
            data['MINECRAFT_JAR']=game('client')
            data['SIDE']='client'
            with zipfile.ZipFile(cache/(v+'-'+versions[v]['forge']+'-installer.jar')) as z:
                data['BINPATCH'].write_bytes(z.read(prof['data']['BINPATCH']['client'].lstrip('/')))
            if 'client_mappings' in mc['downloads']:
                data['MOJMAPS']=game('client_mappings').rename(tmp/'moj.txt')
            def arg(x):
                if x.startswith('['):return str(get(x[1:-1]))
                if x.startswith('{'):return str(data[x[1:-1]])
                return x
            for i in prof['processors']:
                if 'client' not in i.get('sides',['client']) or 'DOWNLOAD_MOJMAPS' in i['args']: continue
                if 'MCP_DATA' in i['args']:
                    data['MAPPINGS']=tmp/'mcp.tsrg'
                    data['MERGED_MAPPINGS']=tmp/'merged.tsrg'
                with ThreadPoolExecutor(5) as pool:
                    jars2=list(pool.map(get,[i['jar']]+i['classpath']))
                cmd=[java,'-Xmx1000m','-XX:ActiveProcessorCount=4','-cp',cp(jars2),mainclass(jars2[0])]+[arg(x) for x in i['args']]
                print(cmd,file=out,flush=True)
                subprocess.run(cmd,check=True,cwd=t,stdout=out,stderr=out)
            if 'MC_SRG' in data:
                shutil.copyfile(data['MOJMAPS'],folder/'official.txt')
                shutil.copyfile(data['MERGED_MAPPINGS'],folder/'merged.tsrg')
            # Store only class files and pack version information on the compile path.
            with zipfile.ZipFile(data['PATCHED']) as src,zipfile.ZipFile(tmp/'small.jar','w',zipfile.ZIP_DEFLATED,compresslevel=2) as dest:
                for name in src.namelist():
                    if name.endswith('.class') or name=='version.json':dest.writestr(name,src.read(name))
                if 'MC_SLIM' in data:
                    with zipfile.ZipFile(data['MC_SRG']) as unpatched:
                        for name in set(unpatched.namelist())-set(src.namelist()):
                            if name.endswith('.class'):dest.writestr(name,unpatched.read(name))
            (tmp/'small.jar').replace(client)
    result=cp([client]+jars)
    cpfile.write_text(result)
    print(v,'ready',flush=True)
    return result
if __name__=='__main__':
    for v in sys.argv[1:]:prepare(v)
