package dev.aevum.mixin.client;

import dev.aevum.Clock;
import java.util.*;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.*;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SoundEngine.class)
abstract class SoundMix {
    @Unique private final Map<SoundInstance,Float> aevum$controlled=new IdentityHashMap<>();
    @Unique private static boolean aevum$spatial(SoundInstance sound){
        var c=Clock.CLIENT;
        return c.area!=null&&!sound.isRelative()&&sound.getAttenuation()!=SoundInstance.Attenuation.NONE
            &&c.area.contains(sound.getX(),sound.getY(),sound.getZ());
    }
    @Inject(method="play",at=@At("HEAD"),cancellable=true)
    private void aevum$start(SoundInstance sound,CallbackInfo ci){
        if(Clock.CLIENT.locked()&&aevum$spatial(sound))ci.cancel();
    }
    @Redirect(method="tickNonPaused",at=@At(value="INVOKE",target="Lnet/minecraft/client/resources/sounds/TickableSoundInstance;tick()V"))
    private void aevum$loop(net.minecraft.client.resources.sounds.TickableSoundInstance sound){
        int n=aevum$spatial(sound)?Clock.CLIENT.steps:1;
        for(int i=0;i<n&&!sound.isStopped();i++)sound.tick();
    }
    @Inject(method="tickNonPaused",at=@At("TAIL"))
    private void aevum$audio(CallbackInfo ci) {
        Clock c=Clock.CLIENT;
        if(c.area==null && aevum$controlled.isEmpty())return;
        var channels=((SoundAccess)this).aevum$channels();
        aevum$controlled.keySet().removeIf(s->!channels.containsKey(s));
        channels.forEach((s,handle)->{
            if(s.isRelative() || s.getAttenuation()==SoundInstance.Attenuation.NONE)return;
            float rate=c.area!=null && c.area.contains(s.getX(),s.getY(),s.getZ()) ? c.rate : 1;
            Float last=aevum$controlled.get(s);
            if(rate==1 && last==null)return;
            boolean resume=last!=null && last<=0;
            float pitch=Mth.clamp(s.getPitch()*rate,.125f,4f);
            handle.execute(ch->{
                if(rate<=0) ch.pause();
                else {if(resume)ch.unpause();ch.setPitch(pitch);}
            });
            if(rate==1)aevum$controlled.remove(s);else aevum$controlled.put(s,rate);
        });
    }
}
