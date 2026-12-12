package dev.aevum.mixin.client;
import dev.aevum.*;
import dev.aevum.client.*;
import java.util.TreeMap;
import net.minecraft.client.renderer.Lightmap;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(Lightmap.class)
abstract class LightmapMix {
    @Unique private final TreeMap<Long,LightmapRenderState> aevum$values=new TreeMap<>();
    @Unique private int aevum$epoch;
    @Unique private boolean aevum$nested;
    @Unique private LightmapRenderState aevum$copy(LightmapRenderState s){
        var r=new LightmapRenderState();
        r.needsUpdate=true;r.blockFactor=s.blockFactor;r.skyFactor=s.skyFactor;
        r.skyLightColor=new org.joml.Vector3f(s.skyLightColor);r.blockLightTint=new org.joml.Vector3f(s.blockLightTint);
        r.ambientColor=new org.joml.Vector3f(s.ambientColor);r.brightness=s.brightness;r.darknessEffectScale=s.darknessEffectScale;
        r.nightVisionEffectIntensity=s.nightVisionEffectIntensity;r.nightVisionColor=new org.joml.Vector3f(s.nightVisionColor);
        r.bossOverlayWorldDarkening=s.bossOverlayWorldDarkening;return r;
    }
    @Unique private void aevum$light(LightmapRenderState s){
        aevum$nested=true;
        try{s.needsUpdate=true;((Lightmap)(Object)this).render(s);}
        finally{aevum$nested=false;}
    }
    @Inject(method="render",at=@At("HEAD"),cancellable=true)
    private void aevum$record(LightmapRenderState s,CallbackInfo ci){
        var c=Clock.CLIENT;
        if(aevum$nested||c.area==null)return;
        if(aevum$epoch!=LocalPass.generation()){aevum$values.clear();aevum$epoch=LocalPass.generation();}
        long t=c.stillTime();
        if(!c.locked()||aevum$values.isEmpty())aevum$values.put(t,aevum$copy(s));
        while(aevum$values.size()>Zone.MAX_FRAMES+1)aevum$values.pollFirstEntry();
        var at=aevum$values.floorEntry(t);
        var chosen=at==null?aevum$values.firstEntry().getValue():at.getValue();
        if(c.global()&&c.locked()){aevum$light(chosen);ci.cancel();}
        else if(c.rate!=1)LocalPass.lights(()->aevum$light(chosen),()->aevum$light(s));
    }
}
