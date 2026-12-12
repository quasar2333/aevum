package dev.aevum;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.ServerLevelData;

/** Absolute gameTime stays monotonic for the scheduler. The day and weather
 * belong to the overworld save, including when several dimensions share it. */
record Sky(long day,float rain,float thunder,int clear,int wet,int storm,boolean raining,boolean thundering){
    static Sky read(ServerLevel w){
        var d=(ServerLevelData)w.getLevelData();
        return new Sky(w.getDayTime(),w.getRainLevel(1),w.getThunderLevel(1),d.getClearWeatherTime(),
            d.getRainTime(),d.getThunderTime(),d.isRaining(),d.isThundering());
    }
    void restore(ServerLevel w){
        var d=(ServerLevelData)w.getLevelData();
        if(w==w.getServer().overworld()){
            w.setDayTime(day);d.setClearWeatherTime(clear);d.setRainTime(wet);d.setThunderTime(storm);
            d.setRaining(raining);d.setThundering(thundering);
        }
        w.setRainLevel(rain);w.setThunderLevel(rain>0?thunder/rain:0);
    }
}
