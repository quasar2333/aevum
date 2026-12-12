package dev.aevum;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.chunk.LevelChunk;

/** Immutable after publication. Reuse an entire chunk at a time. All block
 * entities still produce a full save every step, including mods which never
 * call setChanged. The retained-byte budget follows the last reference. */
final class MachineTable {
    final Map<BlockPos,byte[]> entries=new HashMap<>();
    long bytes=96;
    private int users;
    private void add(BlockPos p,byte[] b){entries.put(p,b);bytes+=96L+b.length;}
    long retain(){return ++users==1?bytes:0;}
    long release(){return --users==0?bytes:0;}

    static MachineTable capture(LevelChunk chunk,Sphere area,MachineTable previous){
        MachineTable next=null;
        int matches=0;
        for(var be:chunk.getBlockEntities().values()){
            BlockPos p=be.getBlockPos();
            if(be.isRemoved()||!area.contains(p))continue;
            byte[] old=previous==null?null:previous.entries.get(p);
            byte[] current=Binary.share(be.saveWithFullMetadata(),old);
            if(current==old)matches++;
            if(next==null && current==old)continue;
            if(next==null){
                next=new MachineTable();
                if(matches>0)copyPrefix(chunk,area,previous,next,p);
            }
            next.add(p.immutable(),current);
        }
        if(next!=null)return next;
        if(matches==0)return null;
        if(matches==previous.entries.size())return previous;
        next=new MachineTable();
        copyPrefix(chunk,area,previous,next,null);
        return next;
    }
    private static void copyPrefix(LevelChunk chunk,Sphere area,MachineTable from,MachineTable to,BlockPos stop){
        for(var be:chunk.getBlockEntities().values()){
            BlockPos p=be.getBlockPos();
            if(p.equals(stop))break;
            if(!be.isRemoved()&&area.contains(p))to.add(p.immutable(),from.entries.get(p));
        }
    }
}
