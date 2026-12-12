"""Check release payloads without starting a game. glslangValidator is optional."""
import hashlib, json, re, shutil, subprocess, zipfile
from pathlib import Path

def check_optics(z,mix,row):
    """Fail the build if a rendering adapter silently drops a feature."""
    parts='Hologram Engraving Replay EyeHistory ModelHistory EffectTrack RenderClock VisualState ParticleMemory LocalPass'.split()
    common='GeoMix NtEngineMix NtRenderMix ModelPartMix ParticleMix BlockRenderMix GlintMix BookMix SoundMix ViewMix IrisTimerMix IrisFrameMix IrisPassMix IrisUniformMix'.split()
    modern=int(row['forge'].split('.')[0])>=53
    if modern:
        parts.extend('Optics HandHistory Glass SpriteTrack SkyHistory'.split() if int(row['forge'].split('.')[0])>=59 else 'Optics HandHistory Glass SpriteTrack'.split())
        common.extend('LocalScene HandMix CameraEffects Projection SpriteMix AtlasGate Keyboard MouseMix DistantParticles'.split())
        shaders=['time','local','dial','hand','film','radiance','badge']
        for name in shaders:
            chain=json.loads(z.read('assets/aevum/post_effect/'+name+'.json'))
            assert chain['passes'][-1]['output']=='minecraft:main',(row['mc'],name)
            for stage in chain['passes']:
                shader=stage.get('fragment_shader',stage.get('program'))
                if shader.startswith('aevum:'):
                    assert 'assets/aevum/shaders/'+shader[6:]+'.fsh' in z.namelist(),shader
        field=json.loads(z.read('assets/aevum/post_effect/local.json'))['passes'][0]
        assert {s['sampler_name'] for s in field['inputs'] if s.get('use_depth_buffer')}=={'Depth','LocalDepth'}
        assert len(json.loads(z.read('assets/aevum/post_effect/radiance.json'))['passes'])==4
        assert any('client.'+key in mix['client'] for key in ('ImmediateModel','DeferredModel'))
        assert any('client.'+key in mix['client'] for key in ('ItemProjection','DirectCrystal'))
        assert any('client.'+key in mix['client'] for key in ('LightMix','LightmapMix'))
    for key in parts:
        assert 'dev/aevum/client/'+key+'.class' in z.namelist(),(row['mc'],key)
    for key in common:
        assert 'client.'+key in mix['client'],(row['mc'],key)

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
            check_optics(z,mix,row)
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
