package dev.aevum.client;

import dev.aevum.Clock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Extends the default distance check for tracked objects for a remote
 * observer. A custom renderer's shouldRender decision is always respected. */
public final class ObserverRange {
    private static final ClassValue<Boolean> basic=new ClassValue<>(){
        @Override protected Boolean computeValue(Class<?> type){
            try{
                for(var m:type.getMethods())if(m.getReturnType()==boolean.class&&m.getParameterCount()==2
                        &&m.getParameterTypes()[0]==BlockEntity.class&&m.getParameterTypes()[1]==Vec3.class)
                    return m.getDeclaringClass()==BlockEntityRenderer.class;
            }catch(RuntimeException|LinkageError ignored){}
            return false;
        }
    };
    public static double radius(double normal,double x,double y,double z){
        var c=Clock.CLIENT;
        if(c.area==null||c.global()||c.area.radius()<=48||c.free==null)return normal;
        var mc=Minecraft.getInstance();
        if(mc.player==null||!c.observer(mc.player)||c.area.contains(mc.player)||!c.area.contains(x,y,z))return normal;
        double far=Math.min(320,mc.options.getEffectiveRenderDistance()*16.);
        return Math.max(normal,far*far);
    }
    public static <T extends BlockEntity> boolean draw(BlockEntityRenderer<T> r,T obj,Vec3 eye){
        if(r.shouldRender(obj,eye))return true;
        var p=obj.getBlockPos();
        double max=radius(0,p.getX()+.5,p.getY()+.5,p.getZ()+.5);
        return max>0&&p.distToCenterSqr(eye)<max&&r.getViewDistance()==64&&basic.get(r.getClass());
    }
}
