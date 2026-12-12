"""Select the native level renderer descriptor and the atlas driver for each release."""
import re, subprocess
from sdk import root,java

def add(p,f,edit,patch,template):
    d=p.parents[1]
    cp=(d/'classpath').read_text()
    output=subprocess.check_output([java.parent/'javap','-p','-c','-classpath',cp,'net.minecraft.client.renderer.GameRenderer'],text=True)
    name,args=re.search(r'// Method net/minecraft/client/renderer/LevelRenderer\.(render(?:Level)?):\(([^)]*)\)V',output).groups()
    parts=re.findall(r'L[^;]+;|Z',args)
    if ''.join(parts)!=args:raise ValueError(args)
    types=['boolean' if t=='Z' else t[1:-1].replace('/','.').replace('$','.') for t in parts]
    signature=','.join(t+' x'+str(i) for i,t in enumerate(types))
    call=','.join('x'+str(i) for i,t in enumerate(types))
    (p/'mixin/client/LocalScene.java').write_text('''package dev.aevum.mixin.client;
import dev.aevum.client.LocalPass;
import net.minecraft.client.renderer.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
@Mixin(GameRenderer.class)
abstract class LocalScene {
    @Redirect(method="renderLevel",at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/LevelRenderer;'''+name+'('+args+''')V"))
    private void aevum$draw(LevelRenderer renderer,'''+signature+'''){
        LocalPass.draw(renderer,()->renderer.'''+name+'('+call+'''));
        dev.aevum.client.Lens.render();
        LocalPass.beginEye();
    }
}
''')
    for name in ('client/LocalPass','client/SpriteTrack','mixin/client/SpriteMix',
                 'mixin/client/LightMix' if f<62 else 'mixin/client/LightmapMix'):
        template(name)
    orig=root.parent/'src/main/java/dev/aevum'
    for name in ('IrisCameraMix','IrisFrameMix','IrisTimerMix','IrisMatrixMix','IrisPassMix','IrisUniformMix'):
        path='mixin/client/'+name+'.java'
        (p/path).write_text((orig/path).read_text())
    if f<62:
        (p/'mixin/client/SolarMix.java').write_text((orig/'mixin/client/SolarMix.java').read_text())
    a='client/RenderClock'
    (p/(a+'.java')).write_text((orig/(a+'.java')).read_text())
    edit(a,'import net.minecraft.Util;','','Util.getMillis()','(System.nanoTime()/1000000L)','AtlasClock.reset();','','return LocalPass.inside();','return LocalPass.inside()||LocalPass.eyePass();','.getFrameTime()', '.getDeltaTracker().getGameTimeDeltaPartialTick(false)')
    edit('client/ClientTime','EyeHistory.clear();','EyeHistory.clear();RenderClock.clear();','EyeHistory.branch(s.time());','EyeHistory.branch(s.time());RenderClock.branch(s.time());')
    if f<=54:
        patch('client/LocalPass',r'        if\(depth\)to.copyDepthFrom\(from\);.*?var encoder=.*?from.width,from.height\);','''        org.lwjgl.opengl.GL30.glBindFramebuffer(36008,from.frameBufferId);
        org.lwjgl.opengl.GL30.glBindFramebuffer(36009,to.frameBufferId);
        org.lwjgl.opengl.GL30.glBlitFramebuffer(0,0,from.width,from.height,0,0,to.width,to.height,depth?16640:16384,9728);
        from.bindWrite(true);''')
    if f>=61:
        for cls in ('client/LocalPass','client/RenderClock'):edit(cls,'.getPosition()', '.position()')
    if f>=62:edit('client/LocalPass','w.getDayTime()', 'w.getOverworldClockTime()')
    if f>=65:
        for cls in ('client/LocalPass','client/RenderClock'):edit(cls,'.getMainCamera()', '.mainCamera()')
        edit('client/LocalPass','from.width,from.height);','from.width,from.height);encoder.submit();')
    if f<61:
        template('mixin/client/AnimationLength')
        s='mixin/client/SpriteMix'
        edit(s,'SpriteContents$AnimationState','SpriteContents$Ticker','method="tick"','method="tickAndUpload"')
        patch(s,r'    @Shadow private boolean isDirty;.*?    @Inject', '''    @Unique private int aevum$x,aevum$y,aevum$count;
    @Override public void aevum$length(int n){aevum$count=n;}
    @Override public void aevum$paint(){
        int original=frame,part=subFrame;
        if(aevum$count<1)return;
        frame=Math.floorMod(original-1,aevum$count);subFrame=Integer.MAX_VALUE-1;
        aevum$step();
        frame=original;
        if(part>0){subFrame=part-1;aevum$step();}
        subFrame=part;
    }
    @Override public void aevum$step(){((SpriteTicker)(Object)this).tickAndUpload(aevum$x,aevum$y);}
    @Inject''')
        edit(s,'aevum$before(CallbackInfo ci)','aevum$before(int x,int y,CallbackInfo ci)','if(aevum$track==null)','aevum$x=x;aevum$y=y;\n        if(aevum$track==null)')
        if f>=55:
            gpu='com.mojang.blaze3d.textures.GpuTexture'
            edit(s,'    @Unique private int aevum$x',f'    @Unique private {gpu} aevum$gpu;\n    @Unique private int aevum$x','int y,CallbackInfo ci','int y,'+gpu+' gpu,CallbackInfo ci','aevum$x=x;','aevum$gpu=gpu;aevum$x=x;','tickAndUpload(aevum$x,aevum$y);','tickAndUpload(aevum$x,aevum$y,aevum$gpu);')
    lens=p/'client/Lens.java'
    code=lens.read_text()
    camera=code[code.index('        var camera='):code.index('        FieldMotion.view')]
    code=code.replace('    private static void draw(){','''    static Matrix4f projection(){
        var mc=Minecraft.getInstance();
        var renderer=mc.gameRenderer;
        var access=(RenderAccess)renderer;
        float part=mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
'''+camera+'''        return pv;
    }
    private static void draw(){''')
    lens.write_text(code)
    if f<=54:
        # The GL lightmap pass unbinds its draw target. The level clear
        # expects the main target and the current viewport already bound.
        edit('client/LocalPass','if(relight!=null)relight.run();',
             'if(relight!=null)relight.run();\n            screen.bindWrite(true);',
             'if(restore!=null)restore.run();','if(restore!=null)restore.run();screen.bindWrite(true);')
    old=root.parent/'src/main/java/dev/aevum/mixin/client'
    (p/'mixin/client/GuiMix.java').write_text((old/'GuiMix.java').read_text())
    if f>=65:
        edit('mixin/client/GuiMix','gui.Gui;', 'gui.Hud;', '@Mixin(Gui.class)','@Mixin(Hud.class)')
    edit('mixin/client/GuiMix','RenderClock.eye()', '(RenderClock.eye()||ClientTime.frozen())','import dev.aevum.Clock;', 'import dev.aevum.Clock;\nimport dev.aevum.client.ClientTime;')
    if f<=55:(p/'mixin/client/UniformMix.java').write_text((old/'UniformMix.java').read_text())
    if f<65:template('mixin/client/SkyClock')
    from skies import skies
    skies(p,f,edit,patch,template)
