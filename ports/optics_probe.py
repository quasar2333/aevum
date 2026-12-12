"""Run a single-player optics probe in a new, disposable Forge directory."""
import json, os, platform, re, shutil, subprocess, sys, tempfile, zipfile
from pathlib import Path
from sdk import cache,java,root,versions
from gametest import runtime
from resources import release
v=sys.argv[1];d=cache/v
f=int(versions[v]['forge'].split('.')[0])
if v not in ('1.21.4','1.21.11','26.4'):
    raise ValueError('This probe targets 1.21.4, 1.21.11 or 26.4')
sandbox=tempfile.TemporaryDirectory(prefix='optics-',dir=d)
game=Path(sandbox.name)
assets=Path(os.environ['AEVUM_ASSETS']).resolve()
index=os.environ.get('AEVUM_ASSET_INDEX','5')
if not (assets/'indexes'/(index+'.json')).is_file():raise FileNotFoundError('Missing Minecraft assets index')
classpath=runtime(v)
(game/'mods').mkdir(exist_ok=True,parents=True)
mod=root/'build/libs'/f'aevum-forge-{v}-{release}.jar'
shutil.copyfile(mod,game/'mods/aevum.jar')
code='''package dev.aetest.mixin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.client.Screenshot;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.aevum.client.Dial;
import dev.aevum.Clock;
@Mixin(Minecraft.class)
public abstract class AevumSmokeProbe {
    @Unique int aevum$frames,aevum$play;
    @Unique boolean aevum$opened;
    @Unique private static void aevum$shot(String name){
        var mc=Minecraft.getInstance();
        Screenshot.takeScreenshot(mc.getMainRenderTarget(), img->{
            try(img){img.writeToFile(java.nio.file.Path.of(name+".png"));}
            catch(Exception ex){ex.printStackTrace();}
        });
        System.out.println("AEVUM SHOT "+name+" "+Clock.CLIENT.rate+" "+Clock.CLIENT.ticks);
    }
    @Inject(method="runTick",at=@At("RETURN"))
    private void aevum$verify(CallbackInfo ci){
        var mc=(Minecraft)(Object)this;
        if(!mc.isGameLoadFinished())return;
        int tick=++aevum$frames;
        if(tick%120==0)System.out.println("AEVUM SCREEN "+mc.screen+" "+tick);
        if(tick>1300){mc.stop();return;}
        if(tick==26){
            System.out.println("AEVUM STARTED "+dev.aevum.Aevum.DIAL.get());
            var config=WorldDataConfiguration.DEFAULT;
            var settings=new LevelSettings("AevumOptics",GameType.CREATIVE,false,net.minecraft.world.Difficulty.PEACEFUL,true,
                new net.minecraft.world.level.gamerules.GameRules(config.enabledFeatures()),config);
            mc.createWorldOpenFlows().createFreshLevel("AevumOptics",settings,new WorldOptions(20112L,false,false),WorldPresets::createFlatWorldDimensions,mc.screen);
        }
        if(mc.player==null||mc.level==null||mc.screen!=null)return;
        var p=mc.player;
        int frame=++aevum$play;
        var con=p.connection;
        if(frame>=375&&frame<492){p.setSharedFlagOnFire(true);p.setRemainingFireTicks(180);}
        switch(frame){
            case 10 -> {con.sendCommand("aevum give");con.sendCommand("time set 6000");}
            case 16 -> con.sendCommand("fill ~-8 ~-1 ~2 ~8 ~-1 ~6 minecraft:water");
            case 19 -> con.sendCommand("setblock ~2 ~ ~5 minecraft:campfire");
            case 21 -> con.sendCommand("setblock ~-5 ~ ~5 minecraft:campfire");
            case 23 -> con.sendCommand("summon minecraft:sheep ~ ~ ~7 {NoAI:1b}");
            case 25 -> {p.setYRot(0);p.setXRot(14);con.sendCommand("aevum field full 5 ~2 ~ ~5");}
            case 32 -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
            case 38 -> {aevum$shot("third");mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);}
            case 43 -> aevum$shot("hand");
            case 47 -> Dial.key(86);
            case 84 -> aevum$shot("dial");
            case 90 -> {try{var c=Class.forName("dev.aevum.client.Replay");var m=c.getDeclaredMethod("cycle");m.setAccessible(true);m.invoke(null);}catch(Exception e){e.printStackTrace();}Dial.key(256);}
            case 100 -> con.sendCommand("aevum free true");
            case 124 -> con.sendCommand("setblock ~3 ~ ~6 minecraft:diamond_block");
            case 147 -> con.sendCommand("aevum stop");
            case 190 -> aevum$shot("stop");
            case 192 -> con.sendCommand("aevum effects none");
            case 194 -> con.sendCommand("clear @s aevum:chronometer");
            case 210 -> {
                aevum$shot("hold1");
                try{
                    var model=Class.forName("dev.aevum.client.ModelHistory").getDeclaredMethod("size");
                    model.setAccessible(true);System.out.println("AEVUM POSES "+model.invoke(null));
                }catch(Exception ex){ex.printStackTrace();}
            }
            case 227 -> {aevum$shot("hold2");p.setYRot(16);}
            case 235 -> aevum$shot("moved");
            case 239 -> p.setYRot(0);
            case 249 -> aevum$shot("again");
            case 252 -> con.sendCommand("aevum effects full");
            case 258 -> con.sendCommand("aevum rewind 3 1");
            case 285 -> aevum$shot("film");
            case 350 -> {con.sendCommand("aevum clear");aevum$shot("post");}
            case 362 -> {con.sendCommand("aevum field full 10 ~ ~ ~");con.sendCommand("aevum effects none");}
            case 372 -> con.sendCommand("aevum free false");
            case 385 -> aevum$shot("wear1");
            case 401 -> aevum$shot("wear2");
            case 404 -> con.sendCommand("aevum stop");
            case 452 -> aevum$shot("fire1");
            case 473 -> aevum$shot("fire2");
            case 494 -> {p.setSharedFlagOnFire(false);p.setRemainingFireTicks(0);con.sendCommand("aevum clear");}
            case 510 -> {System.out.println("AEVUM CLIENT PASS"); mc.stop();}
        }
    }
}
'''
if f>=65:
 code=code.replace('mc.screen','mc.gui.screen()').replace('mc.getMainRenderTarget()','mc.gameRenderer.mainRenderTarget()')
if f>=62:
 code=code.replace('WorldPresets::createFlatWorldDimensions','registry->registry.lookupOrThrow(net.minecraft.core.registries.Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).value().createWorldDimensions()')
if f>=67:
 code=re.sub('GameType.CREATIVE,false,net.minecraft.world.Difficulty.PEACEFUL,true,.*?config\);','GameType.CREATIVE,LevelSettings.DifficultySettings.DEFAULT,true,config);',code,flags=re.S)
if f<=54:
 code=code.replace('new net.minecraft.world.level.gamerules.GameRules(config.enabledFeatures())','new GameRules(config.enabledFeatures())').replace('Screenshot.takeScreenshot(mc.getMainRenderTarget(), img->{','var img=Screenshot.takeScreenshot(mc.getMainRenderTarget());{').replace('        });\n        System.out','        }\n        System.out')
file=game/'AevumSmokeProbe.java'
file.write_text(code)
subprocess.run([java.parent/'javac','-proc:none','--release','21' if f<=61 else '25','-cp',str(mod)+os.pathsep+(d/'classpath').read_text(),'-d',game,file],check=True)
with zipfile.ZipFile(game/'mods/probe.jar','w') as out:
 out.writestr('META-INF/MANIFEST.MF','Manifest-Version: 1.0\r\nMixinConfigs: testonly.mixins.json\r\n\r\n')
 out.writestr('META-INF/mods.toml','modLoader="lowcodefml"\nloaderVersion="[1,)"\nlicense="MIT"\n[[mods]]\nmodId="aetest"\nversion="1"\ndisplayName="Aevum smoke test"\n')
 out.writestr('testonly.mixins.json',json.dumps({'package':'dev.aetest.mixin','required':True,'minVersion':'0.8.5','client':['AevumSmokeProbe']}))
 out.write(game/'dev/aetest/mixin/AevumSmokeProbe.class','dev/aetest/mixin/AevumSmokeProbe.class')
 out.writestr('pack.mcmeta',zipfile.ZipFile(mod).read('pack.mcmeta'))
(game/'options.txt').write_text('tutorialStep:none\nlang:en_us\nrenderDistance:3\nsimulationDistance:5\nmaxFps:30\nenableVsync:false\nonboardAccessibility:false\npauseOnLostFocus:false\nguiScale:2\n')
rt=java if f>=62 else Path(os.environ['JAVA21_HOME'])/'bin/java'
with (d/'world.log').open('w') as out:
 r=subprocess.run([rt,*(['-XstartOnFirstThread'] if platform.system()=='Darwin' else []),'-Xmx1600m','-XX:ActiveProcessorCount=4','-Djava.net.preferIPv6Addresses=system','-cp',classpath,'net.minecraftforge.bootstrap.ForgeBootstrap','--launchTarget','forge_userdev_client','--gameDir','.','--assetsDir',str(assets),'--assetIndex',index,'--version','AevumDev','--width','650','--height','392','--username','AevumTest'],cwd=game,stdout=out,stderr=out,timeout=160)
log=(d/'world.log').read_text(errors='replace')
if r.returncode or 'AEVUM CLIENT PASS' not in log or not re.search(r'AEVUM POSES [1-9]',log) or 'Aevum post effect failed' in log or 'Aevum local render pass failed' in log:
    raise RuntimeError(f'Check {d}/world.log')
out=d/'worldprobe'
out.mkdir(exist_ok=True)
for shot in 'hand third dial stop hold1 hold2 moved again film post wear1 wear2 fire1 fire2'.split():
    shutil.copyfile(game/(shot+'.png'),out/(shot+'.png'))
sandbox.cleanup()
print(v,'in-world probe complete. Review',out)
