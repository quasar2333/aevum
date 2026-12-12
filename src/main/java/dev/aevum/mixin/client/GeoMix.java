package dev.aevum.mixin.client;

import dev.aevum.client.ModelHistory;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="software.bernie.geckolib.cache.object.GeoBone",remap=false)
abstract class GeoMix {
    @Inject(method="getRotX()F",at=@At("RETURN"),cancellable=true,require=0,remap=false)
    private void aevum$getRotX(CallbackInfoReturnable<Float> ci){
        ci.setReturnValue(ModelHistory.channel(this,0,ci.getReturnValueF()));
    }
    @Inject(method="getRotY()F",at=@At("RETURN"),cancellable=true,require=0,remap=false)
    private void aevum$getRotY(CallbackInfoReturnable<Float> ci){
        ci.setReturnValue(ModelHistory.channel(this,1,ci.getReturnValueF()));
    }
    @Inject(method="getRotZ()F",at=@At("RETURN"),cancellable=true,require=0,remap=false)
    private void aevum$getRotZ(CallbackInfoReturnable<Float> ci){
        ci.setReturnValue(ModelHistory.channel(this,2,ci.getReturnValueF()));
    }
    @Inject(method="getPosX()F",at=@At("RETURN"),cancellable=true,require=0,remap=false)
    private void aevum$getPosX(CallbackInfoReturnable<Float> ci){
        ci.setReturnValue(ModelHistory.channel(this,3,ci.getReturnValueF()));
    }
    @Inject(method="getPosY()F",at=@At("RETURN"),cancellable=true,require=0,remap=false)
    private void aevum$getPosY(CallbackInfoReturnable<Float> ci){
        ci.setReturnValue(ModelHistory.channel(this,4,ci.getReturnValueF()));
    }
    @Inject(method="getPosZ()F",at=@At("RETURN"),cancellable=true,require=0,remap=false)
    private void aevum$getPosZ(CallbackInfoReturnable<Float> ci){
        ci.setReturnValue(ModelHistory.channel(this,5,ci.getReturnValueF()));
    }
    @Inject(method="getScaleX()F",at=@At("RETURN"),cancellable=true,require=0,remap=false)
    private void aevum$getScaleX(CallbackInfoReturnable<Float> ci){
        ci.setReturnValue(ModelHistory.channel(this,6,ci.getReturnValueF()));
    }
    @Inject(method="getScaleY()F",at=@At("RETURN"),cancellable=true,require=0,remap=false)
    private void aevum$getScaleY(CallbackInfoReturnable<Float> ci){
        ci.setReturnValue(ModelHistory.channel(this,7,ci.getReturnValueF()));
    }
    @Inject(method="getScaleZ()F",at=@At("RETURN"),cancellable=true,require=0,remap=false)
    private void aevum$getScaleZ(CallbackInfoReturnable<Float> ci){
        ci.setReturnValue(ModelHistory.channel(this,8,ci.getReturnValueF()));
    }
    @Inject(method="getPivotX()F",at=@At("RETURN"),cancellable=true,require=0,remap=false)
    private void aevum$getPivotX(CallbackInfoReturnable<Float> ci){
        ci.setReturnValue(ModelHistory.channel(this,9,ci.getReturnValueF()));
    }
    @Inject(method="getPivotY()F",at=@At("RETURN"),cancellable=true,require=0,remap=false)
    private void aevum$getPivotY(CallbackInfoReturnable<Float> ci){
        ci.setReturnValue(ModelHistory.channel(this,10,ci.getReturnValueF()));
    }
    @Inject(method="getPivotZ()F",at=@At("RETURN"),cancellable=true,require=0,remap=false)
    private void aevum$getPivotZ(CallbackInfoReturnable<Float> ci){
        ci.setReturnValue(ModelHistory.channel(this,11,ci.getReturnValueF()));
    }
    @Inject(method="isHidden()Z",at=@At("RETURN"),cancellable=true,require=0,remap=false)
    private void aevum$isHidden(CallbackInfoReturnable<Boolean> ci){
        ci.setReturnValue(ModelHistory.channel(this,12,ci.getReturnValueZ()?1f:0f)>.5f);
    }
    @Inject(method="isHidingChildren()Z",at=@At("RETURN"),cancellable=true,require=0,remap=false)
    private void aevum$isHidingChildren(CallbackInfoReturnable<Boolean> ci){
        ci.setReturnValue(ModelHistory.channel(this,13,ci.getReturnValueZ()?1f:0f)>.5f);
    }
}
