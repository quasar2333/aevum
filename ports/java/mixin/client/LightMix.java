package dev.aevum.mixin.client;
import dev.aevum.*;
import dev.aevum.client.*;
import java.util.TreeMap;
import net.minecraft.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(LightTexture.class)
abstract class LightMix {
    @Shadow private float blockLightRedFlicker;
    @Shadow private boolean updateLightTexture;
    @Unique private final TreeMap<Long,Float> aevum$values=new TreeMap<>();
    @Unique private int aevum$epoch;
    @Unique private boolean aevum$nested;
    @Unique private void aevum$light(float v,float part){
        aevum$nested=true;
        try{
            updateLightTexture=true;blockLightRedFlicker=v;
            ((LightTexture)(Object)this).updateLightTexture(part);
        }finally{aevum$nested=false;}
    }
    @Inject(method="updateLightTexture",at=@At("HEAD"))
    private void aevum$record(float part,CallbackInfo ci){
        var c=Clock.CLIENT;
        if(aevum$nested||c.area==null)return;
        if(aevum$epoch!=LocalPass.generation()){aevum$values.clear();aevum$epoch=LocalPass.generation();}
        long t=c.stillTime();
        float now=blockLightRedFlicker;
        if(!c.locked()||aevum$values.isEmpty())aevum$values.put(t,now);
        while(aevum$values.size()>Zone.MAX_FRAMES+1)aevum$values.pollFirstEntry();
        var at=aevum$values.floorEntry(t);
        float chosen=at==null?aevum$values.firstEntry().getValue():at.getValue();
        if(c.global()&&c.locked()){blockLightRedFlicker=chosen;updateLightTexture=true;}
        else if(c.rate!=1)LocalPass.lights(()->aevum$light(chosen,part),()->aevum$light(now,part));
    }
}
