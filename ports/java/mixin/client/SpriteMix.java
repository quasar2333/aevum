package dev.aevum.mixin.client;
import dev.aevum.Clock;
import dev.aevum.client.SpriteTrack;
import net.minecraft.client.renderer.texture.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(targets="net.minecraft.client.renderer.texture.SpriteContents$AnimationState")
abstract class SpriteMix implements SpriteTrack.Sprite {
    @Shadow private int frame;
    @Shadow private int subFrame;
    @Unique private boolean aevum$internal;
    @Unique private SpriteTrack aevum$track;
    @Override public long aevum$state(){return ((long)frame<<32)|(subFrame&0xffffffffL);}
    @Override public void aevum$state(long state){frame=(int)(state>>>32);subFrame=(int)state;}
    @Shadow private boolean isDirty;
    @Override public void aevum$paint(){isDirty=true;}
    @Override public void aevum$step(){((SpriteContents.AnimationState)(Object)this).tick();}
    @Inject(method="tick",at=@At("HEAD"),cancellable=true)
    private void aevum$before(CallbackInfo ci){
        if(aevum$internal||Clock.CLIENT.area==null)return;
        if(aevum$track==null)aevum$track=new SpriteTrack();
        aevum$internal=true;
        try{if(aevum$track.before(this))ci.cancel();}
        finally{aevum$internal=false;}
    }
    @Inject(method="tick",at=@At("RETURN"))
    private void aevum$after(CallbackInfo ci){
        if(!aevum$internal&&aevum$track!=null)aevum$track.expose(aevum$state());
    }
}
