package dev.aevum.client;

import dev.aevum.*;
import java.lang.reflect.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Client-only, additional scalar animation channels. Never retain level or
 * owner references, edit final fields or touch the server's object graph. */
public final class VisualState {
    private VisualState(){}
    private static final ClassValue<Field[]> CHANNELS=new ClassValue<>(){
        @Override protected Field[] computeValue(Class<?> type){
            var fields=new ArrayList<Field>();
            try{
                for(var c=type;c!=null && c!=Particle.class && c!=BlockEntity.class;c=c.getSuperclass()){
                    for(Field f:c.getDeclaredFields()){
                        int m=f.getModifiers();
                        if(Modifier.isStatic(m)||Modifier.isFinal(m)||Modifier.isVolatile(m)||f.isSynthetic())continue;
                        var t=f.getType();
                        if(t!=int.class&&t!=float.class&&t!=double.class&&t!=boolean.class&&t!=long.class)continue;
                        if(fields.size()<48 && f.trySetAccessible())fields.add(f);
                    }
                }
            }catch(RuntimeException|LinkageError missing){return new Field[0];}
            return fields.toArray(Field[]::new);
        }
    };
    static long[] read(Object o){return read(o,null);}
    static long[] read(Object o,long[] last){
        var fields=CHANNELS.get(o.getClass());
        if(fields.length==0)return null;
        long[] out=last!=null&&last.length==fields.length?last:new long[fields.length];
        try{
            for(int i=0;i<fields.length;i++){
                Field f=fields[i];var t=f.getType();
                long v=t==boolean.class?(f.getBoolean(o)?1:0):t==float.class?Float.floatToRawIntBits(f.getFloat(o)):
                    t==double.class?Double.doubleToRawLongBits(f.getDouble(o)):f.getLong(o);
                if(out[i]!=v){
                    if(out==last)out=last.clone();
                    out[i]=v;
                }
            }
            return out;
        }catch(IllegalAccessException ex){return null;}
    }
    static void apply(Object o,long[] values){
        if(values==null)return;
        var fields=CHANNELS.get(o.getClass());
        if(fields.length!=values.length)return;
        try{
            for(int i=0;i<fields.length;i++){
                var f=fields[i];var t=f.getType();long k=values[i];
                if(t==boolean.class)f.setBoolean(o,k!=0);
                else if(t==float.class)f.setFloat(o,Float.intBitsToFloat((int)k));
                else if(t==double.class)f.setDouble(o,Double.longBitsToDouble(k));
                else if(t==long.class)f.setLong(o,k);
                else f.setInt(o,(int)k);
            }
        }catch(IllegalAccessException ignored){}
    }
    private record Data(Class<?> type,long[] scalars){}
    private static final TreeMap<Long,Map<BlockPos,Data>> track=new TreeMap<>();
    private static int entries;
    static void clear(){track.clear();entries=0;}
    static void branch(long time){
        while(!track.isEmpty()&&track.lastKey()>time)entries-=track.pollLastEntry().getValue().size();
    }
    public static void tick(BlockPos pos,long time,boolean reverse){
        var w=Minecraft.getInstance().level;
        if(w==null||!w.isLoaded(pos))return;
        var block=w.getBlockEntity(pos);
        if(block==null)return;
        if(reverse){
            var frame=track.floorEntry(time);
            if(frame==null||time-frame.getKey()>4)return;
            var sample=frame.getValue().get(pos);
            if(sample!=null&&sample.type==block.getClass())apply(block,sample.scalars);
        }else{
            long[] data=read(block);if(data==null)return;
            if(track.computeIfAbsent(time,k->new HashMap<>()).put(pos.immutable(),new Data(block.getClass(),data))==null)entries++;
            while(!track.isEmpty()&&(entries>96000||time-track.firstKey()>Zone.MAX_FRAMES))
                entries-=track.pollFirstEntry().getValue().size();
        }
    }
}
