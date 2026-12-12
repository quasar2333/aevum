package dev.aevum;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.core.BlockPos;
import java.util.UUID;

/** Same accumulator for simulation and presentation, with no wall-clock catch-up. */
public final class Clock {
    public static Thread viewThread;
    public static long viewDay,viewTick;
    public static float viewRain,viewThunder;
    public static final int WAVE=18;
    public int wave=-1;
    public boolean spreading(){return wave>=0&&wave<WAVE;}
    public long stillTime(){return rate==0&&wave>=0?ticks-wave:ticks;}
    public Sphere area;
    public float rate=1f;
    public long ticks;
    public int steps=1;
    public double remainder;
    public UUID free;
    public boolean reversing() {return rate<0;}
    public boolean locked(){return rate<=0;}
    public boolean global(){return area!=null&&area.global();}
    public boolean observer(Entity e){return e.getUUID().equals(free);}
    public boolean includes(Entity entity) {
        return area!=null && area.contains(entity) && !observer(entity);
    }
    public boolean skip(BlockPos p) {return (steps==0 || rate<=0) && area!=null && area.contains(p);}
    public int advance(){
        if(rate<=0) return steps=0;
        remainder+=rate;
        steps=(int)remainder;
        remainder-=steps;
        return steps;
    }
    public interface VisualTick{void tick(BlockPos pos,long time,boolean reverse);}
    public static VisualTick animations=(pos,time,reverse)->{};
    public static final Clock CLIENT=new Clock();
    public static Clock get(Level w) {
        if(w.isClientSide) return CLIENT.area==null?null:CLIENT;
        Zone z=Zone.get(w);
        return z==null?null:z.clock;
    }
}
