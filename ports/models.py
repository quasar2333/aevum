"""Carry model identity across both immediate and deferred rendering."""
from sdk import root

def attach(p,f,edit,patch,template):
    old=root.parent/'src/main/java/dev/aevum'
    for item in ('client/ModelHistory','client/EffectTrack','mixin/client/GeoMix',
                 'mixin/client/NtEngineMix','mixin/client/NtRenderMix','mixin/client/ModelPartMix','mixin/client/GlintMix'):
        path=item+'.java'
        (p/path).write_text((old/path).read_text())
    edit('mixin/client/ModelPartMix',';IIFFFF)V',';III)V')
    edit('client/ClientTime',
         'RenderClock.clear();','RenderClock.clear();ModelHistory.clear();EffectTrack.clear();',
         'RenderClock.branch(s.time());','RenderClock.branch(s.time());ModelHistory.branch(s.time());EffectTrack.branch(s.time());',
         'Replay.sync(s.rate()<0,s.time());','if(s.rate()<0&&!C.reversing())EffectTrack.startReverse(s.time());\n        Replay.sync(s.rate()<0,s.time());')
    edit('client/EffectTrack','ClientTime.partial(original)','EyeHistory.partial(original)')
    edit('client/EyeHistory','    static double cursor()', '''    public static float progress(){
        return c.reversing()?Math.clamp((float)(1-(cursor()-c.ticks)/-c.rate),0f,1f):1f;
    }
    static double cursor()''')
    if f>=61:
        edit('mixin/client/GlintMix','renderer.RenderStateShard','renderer.rendertype.TextureTransform',
             '@Mixin(RenderStateShard.class)','@Mixin(TextureTransform.class)','net/minecraft/Util;', 'net/minecraft/util/Util;')
    # Keep only the UUID in the submit. The same model instance is reused
    # for many entities. The state may also be recycled between frames.
    if f<59:
        template('mixin/client/ImmediateModel')
        return
    template('mixin/client/ModelKey')
    template('mixin/client/DeferredModel')
    edit('client/ModelHistory','    private static void beginKey(Object id) {','''    public interface Key {
        java.util.UUID aevum$model();
        void aevum$model(java.util.UUID key);
    }
    public static void submit(Object state) {
        if(state instanceof Key k && k.aevum$model()!=null)beginKey(k.aevum$model());
        else end();
    }
    private static void beginKey(Object id) {''')
    patch('mixin/client/EntityClock',r'\n}\s*$', '''
    @Inject(method="createRenderState(Lnet/minecraft/world/entity/Entity;F)Lnet/minecraft/client/renderer/entity/state/EntityRenderState;",at=@At("RETURN"))
    private void aevum$bind(Entity entity,float part,org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<net.minecraft.client.renderer.entity.state.EntityRenderState> ci){
        var state=(dev.aevum.client.ModelHistory.Key)(Object)ci.getReturnValue();
        boolean tracked=Clock.CLIENT.includes(entity)&&!(entity instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon);
        state.aevum$model(tracked?entity.getUUID():null);
    }
}
''')
    if f>=61:
        edit('mixin/client/DeferredModel','RenderType type','net.minecraft.client.renderer.rendertype.RenderType type')
    if f>=65:
        patch('mixin/client/DeferredModel',r'SubmitNodeStorage.ModelSubmit<\?> submit,.*?CallbackInfo ci','ModelFeatureRenderer.Submit<?> submit,CallbackInfo ci')
        edit('mixin/client/DeferredModel','renderModel','prepareModel')

def observers(p,f,edit,patch,template):
    old=root.parent/'src/main/java/dev/aevum'
    for name in ('client/ObserverRange.java','mixin/client/BlockRenderMix.java'):
        (p/name).write_text((old/name).read_text())
    n='mixin/client/BlockRenderMix'
    if f<59:
        edit(n,'ClientTime.partial(old)','dev.aevum.client.EyeHistory.partial(old)')
    else:
        edit('client/ObserverRange','BlockEntityRenderer<T> r','BlockEntityRenderer<T,?> r')
        edit(n,'import net.minecraft.client.renderer.MultiBufferSource;','','BlockEntityRenderer<BlockEntity> renderer','BlockEntityRenderer<BlockEntity,?> renderer','method="render"','method="tryExtractRenderState"')
        extra=',boolean outline' if f>=65 else ''
        patch(n,r'    @Inject\(method="tryExtractRenderState".*','''    @ModifyVariable(method="tryExtractRenderState",at=@At("HEAD"),argsOnly=true,ordinal=0)
    private float aevum$phase(float old,BlockEntity block,float part,
        net.minecraft.client.renderer.feature.ModelFeatureRenderer.CrumblingOverlay overlay'''+extra+'''){
        var c=Clock.CLIENT;
        return c.area!=null&&c.area.contains(block.getBlockPos())?dev.aevum.client.EyeHistory.partial(old):old;
    }
}
''')
        edit('client/ModelHistory','if(state instanceof Key k', '''if(state instanceof net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState block
              &&block.blockPos!=null&&C.area!=null&&C.area.contains(block.blockPos))beginKey(block.blockPos.immutable());
        else if(state instanceof Key k''')
    original=(old/'mixin/client/SceneMix.java').read_text()
    injection=original[original.index('    @ModifyConstant'):original.index('    @ModifyArg')]
    target='net.minecraft.client.renderer.LevelRenderer'
    if f>=59:
        target='net.minecraft.client.multiplayer.ClientLevel'
        injection=injection.replace('addParticleInternal','doAddParticle').replace(')Lnet/minecraft/client/particle/Particle;',')V')
    (p/'mixin/client/DistantParticles.java').write_text('''package dev.aevum.mixin.client;
import dev.aevum.client.ObserverRange;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
@Mixin('''+target+'''.class)
abstract class DistantParticles {
'''+injection+'}\n')
