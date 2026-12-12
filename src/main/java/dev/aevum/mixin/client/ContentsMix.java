package dev.aevum.mixin.client;

import dev.aevum.client.AtlasClock;
import com.mojang.blaze3d.platform.NativeImage;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.renderer.texture.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SpriteContents.class)
abstract class ContentsMix implements AtlasClock.Raster {
    @Shadow public NativeImage[] byMipLevel;
    @Shadow abstract void upload(int x,int y,int u,int v,NativeImage[] images);
    @Unique private int aevum$lastTile=-1;
    @Unique private boolean aevum$staging;
    // An optimized atlas can advance the logical ticker while skipping its
    // upload. For non-interpolated frames retain the actual source tile.
    @Inject(method="upload",at=@At("RETURN"))
    private void aevum$observe(int x,int y,int u,int v,NativeImage[] source,CallbackInfo ci){
        if(!aevum$staging)aevum$lastTile=source==byMipLevel && (u|v)>=0 && u<32768 && v<65536?(u<<16)|v:-1;
    }
    @Override public int aevum$tile(){return aevum$lastTile;}
    @Override public void aevum$upload(int x,int y,int tile){
        aevum$staging=true;
        try{upload(x,y,tile>>>16,tile&65535,byMipLevel);}
        finally{aevum$staging=false;}
    }
    @Shadow abstract int getFrameCount();
    @Inject(method="createTicker",at=@At("RETURN"))
    private void aevum$attach(CallbackInfoReturnable<SpriteTicker> ci){
        if(ci.getReturnValue() instanceof AtlasClock.Sink target)target.aevum$length(getFrameCount(),(SpriteContents)(Object)this);
    }
}
