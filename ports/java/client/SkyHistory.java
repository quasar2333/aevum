package dev.aevum.client;

import dev.aevum.*;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import java.util.TreeMap;

record SkyHistory(long gameTime,float sun,float moon,float star,float light,float rain,float flash,float x,float y) {
    private static final TreeMap<Long,SkyHistory> samples=new TreeMap<>();
    static void clear(){samples.clear();}
    static void branch(long tick){samples.tailMap(tick,false).clear();}
    static SkyHistory capture(LevelRenderState state){
        var c=Clock.CLIENT;
        var s=state.skyRenderState;
        var frame=new SkyHistory(state.gameTime,s.sunAngle,s.moonAngle,s.starAngle,s.starBrightness,
            s.rainBrightness,s.endFlashIntensity,s.endFlashXAngle,s.endFlashYAngle);
        if(!c.locked()||samples.isEmpty())samples.putIfAbsent(c.stillTime(),frame);
        while(samples.size()>Zone.MAX_FRAMES+1)samples.pollFirstEntry();
        return frame;
    }
    static void apply(LevelRenderState state){
        var entry=samples.floorEntry(Clock.CLIENT.stillTime());
        (entry==null?samples.firstEntry():entry).getValue().write(state);
    }
    void write(LevelRenderState state){
        var s=state.skyRenderState;
        state.gameTime=gameTime;
        s.sunAngle=sun;s.moonAngle=moon;s.starAngle=star;
        s.starBrightness=light;s.rainBrightness=rain;
        s.endFlashIntensity=flash;s.endFlashXAngle=x;s.endFlashYAngle=y;
    }
}
