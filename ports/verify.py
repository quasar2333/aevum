"""Check release payloads without starting a game. glslangValidator is optional."""
import hashlib, json, re, shutil, subprocess, zipfile
from pathlib import Path

def check(out):
    rows=json.loads((out/'matrix.json').read_text())
    shaders=set()
    validator=shutil.which('glslangValidator')
    for row in rows:
        jar=out/row['jar']
        assert hashlib.sha256(jar.read_bytes()).hexdigest()==row['sha256'], jar
        with zipfile.ZipFile(jar) as z:
            assert z.testzip() is None, jar
            names=z.namelist()
            assert len(names)==len(set(names))
            meta=z.read('META-INF/mods.toml').decode()
            assert 'versionRange="['+row['mc']+']"' in meta
            assert 'dev/aevum/api/AevumApi.class' in names and 'dev/aevum/TimeAccess.class' in names
            mix=json.loads(z.read('aevum.mixins.json'))
            for name in mix['mixins']+mix['client']:
                assert (mix['package']+'.'+name).replace('.','/')+'.class' in names
            assert len(mix['mixins'])==row['mixins'] and len(mix['client'])==row['clientMixins']
            assert any(re.fullmatch('data/aevum/recipes?/chronometer.json',k) for k in names)
            for path in names:
                if path.endswith('.class'):
                    assert path.startswith('dev/aevum/') and 'TimeTests' not in path
                    assert int.from_bytes(z.read(path)[6:8],'big')==44+row['java']
                elif path.endswith(('.json','.mcmeta')):json.loads(z.read(path))
                elif path.endswith(('.vsh','.fsh')):
                    data=z.read(path)
                    if data in shaders:continue
                    shaders.add(data)
                    if validator:
                        result=subprocess.run([validator,'--stdin','-S','frag' if path.endswith('.fsh') else 'vert'],input=data)
                        if result.returncode:raise RuntimeError(path)
    print(f'{len(rows)} artifacts, {sum(r["linkChecks"] for r in rows)} link checks, {len(shaders)} unique shaders',
          'validated' if validator else '(GLSL check skipped)')

if __name__=='__main__':
    check(Path(__file__).resolve().parent/'build/libs')
