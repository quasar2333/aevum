"""Run a Forge userdev GameTest in an isolated working directory, never a real save."""
import os, platform, shutil, subprocess, sys, tempfile, zipfile
from pathlib import Path
from concurrent.futures import ThreadPoolExecutor
from sdk import cache, cp, fetch, fetcher, java, manifest, versions
from fixture import fixture

def runtime(v):
    mc,prof,forge=manifest(v)
    d=cache/v
    arts,get=fetcher(mc,prof,forge)
    system={'Darwin':'macos','Linux':'linux','Windows':'windows'}[platform.system()]
    arch='-arm64' if platform.machine().lower() in ['arm64','aarch64'] else ''
    chosen={}
    for lib in mc['libraries']+forge['libraries']:
        name=lib['name']
        if name not in arts or name.startswith('net.minecraftforge:forge:'):continue
        if 'natives-' in name and not name.endswith('natives-'+system+arch):continue
        if any(other in name for other in ['linux','windows','macos'] if other!=system):continue
        parts=name.split(':')
        chosen[tuple(parts[:2]+parts[3:])]=name
    with ThreadPoolExecutor(7) as pool:
        jars=list(pool.map(get,chosen.values()))
    full=v+'-'+versions[v]['forge']
    game=d/('forge-'+full+'-mapped.jar')
    universal=d/'forge-universal.jar'
    shutil.copyfile(get('net.minecraftforge:forge:'+full+':universal'),universal)
    shutil.copyfile(d/'patched.jar',game)
    extra=d/'client-extra.jar'
    if not extra.exists():
        art=mc['downloads']['client']
        with tempfile.TemporaryDirectory(dir=d) as temp:
            original=fetch(art['url'],Path(temp)/'client.jar',art['sha1'])
            with zipfile.ZipFile(original) as z,zipfile.ZipFile(Path(temp)/'extra.jar','w',zipfile.ZIP_DEFLATED) as w:
                for name in z.namelist():
                    if not name.endswith('.class') and not name.startswith('META-INF/'):w.writestr(name,z.read(name))
            (Path(temp)/'extra.jar').replace(extra)
    return cp(jars+[game,extra,universal])

def run(v):
    d=cache/v
    jvm=java if not v.startswith('1.') else Path(os.environ['JAVA21_HOME'])/'bin/java'
    fixture(v)
    classpath=runtime(v)
    log=d/'test.log'
    with tempfile.TemporaryDirectory(prefix='test-',dir=d) as temp,log.open('w') as out:
        (Path(temp)/'server.properties').touch()
        (Path(temp)/'mods').mkdir()
        shutil.copyfile(d/'test/mods/aevum.jar',Path(temp)/'mods/aevum.jar')
        result=subprocess.run([jvm,'-Xmx1200m','-XX:ActiveProcessorCount=4','-Djava.awt.headless=true',
            '-Djava.net.preferIPv6Addresses=system','-cp',classpath,'net.minecraftforge.bootstrap.ForgeBootstrap',
            '--launchTarget','forge_userdev_server_gametest','--gameDir','.'],cwd=temp,stdout=out,stderr=out,timeout=120)
    text=log.read_text(errors='replace')
    if result.returncode or 'All 1 required tests passed' not in text or '/ERROR]' in text:
        raise RuntimeError(f'{v} GameTest failed. Inspect {log}')
    print(v,'timeline + components + global API + player transactions passed',flush=True)

if __name__=='__main__':
    for v in sys.argv[1:] or ['1.21.4','1.21.11','26.4']:run(v)
