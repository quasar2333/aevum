package dev.aevum.client;

import dev.aevum.Clock;
import java.util.*;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;

/** Frame-wide clocks are intercepted only at presentation boundaries. Network
 * heartbeats, command access, keyboard and camera controls keep real time. */
public final class RenderClock {
    private RenderClock(){}
    private static final Clock C=Clock.CLIENT;
    private static final NavigableMap<Long,Long> glint=new TreeMap<>();
    private static final NavigableMap<Long,Float> iris=new TreeMap<>();
    private static final NavigableMap<Long,Integer> frames=new TreeMap<>();
    private static long millis,origin;
    private static float lastSeconds=Float.NaN;
    private static int lastFrame=-1;
    private static double seconds,frame;
    public static boolean world(){return C.global()&&C.locked();}
    public static boolean eye(){
        if(C.area==null)return false;
        if(LocalPass.active()&&C.rate!=1)return LocalPass.inside();
        var camera=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        return C.area.contains(camera.x,camera.y,camera.z);
    }
    static void clear(){lastSeconds=Float.NaN;lastFrame=-1;AtlasClock.reset();LocalPass.clear();glint.clear();iris.clear();frames.clear();origin=C.ticks;millis=Util.getMillis();}
    static void branch(long t){
        LocalPass.branch(t);glint.tailMap(t,false).clear();iris.tailMap(t,false).clear();frames.tailMap(t,false).clear();
    }
    private static <T> T sample(NavigableMap<Long,T> history,T live){
        long t=C.stillTime();
        if(!C.locked()){
            history.put(t,live);
            while(history.size()>1201)history.pollFirstEntry();
            return live;
        }
        var entry=history.floorEntry(t);
        if(entry==null)entry=history.ceilingEntry(t);
        if(entry==null){history.put(t,live);return live;}
        return entry.getValue();
    }
    public static long glint(){
        if(C.area==null||(!eye()&&!ModelHistory.local()))return Util.getMillis();
        if(C.reversing()&&!glint.isEmpty()){
            double at=EyeHistory.cursor();
            var a=glint.floorEntry((long)Math.floor(at));
            if(a==null)return glint.firstEntry().getValue();
            var b=glint.higherEntry(a.getKey());
            if(b==null||b.getKey()-a.getKey()>2)return a.getValue();
            double f=(at-a.getKey())/(b.getKey()-a.getKey());
            return a.getValue()+Math.round((b.getValue()-a.getValue())*f);
        }
        if(C.locked())return sample(glint,millis+(C.stillTime()-origin)*50L);
        return sample(glint,millis+Math.round((C.ticks-origin+C.remainder+Minecraft.getInstance().getFrameTime()*C.rate)*50));
    }
    // Consume changes in the renderer's own clocks. Rebase on a seek so
    // unlocking cannot jump by the full duration of the hold.
    public static float iris(float raw){
        if(!Float.isFinite(raw))return raw;
        if(!C.global())return LocalPass.seconds(raw);
        if(Float.isNaN(lastSeconds))seconds=raw;
        else if(!C.locked()&&lastSeconds!=raw){
            float d=raw-lastSeconds;
            seconds=(seconds+Math.max(0,d < -1800?d+3600:d)*C.rate)%3600;
        }
        lastSeconds=raw;
        float value=sample(iris,(float)seconds);
        if(C.locked())seconds=value;
        return value;
    }
    public static int counter(int raw){
        if(!C.global())return LocalPass.frame(raw);
        if(lastFrame<0)frame=raw;
        else if(!C.locked()&&lastFrame!=raw){
            int d=raw-lastFrame;
            frame=(frame+Math.max(0,d < -360360?d+720720:d)*C.rate)%720720;
        }
        lastFrame=raw;
        int value=sample(frames,(int)frame);
        if(C.locked())frame=value;
        return value;
    }
}
