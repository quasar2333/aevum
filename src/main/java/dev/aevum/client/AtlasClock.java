package dev.aevum.client;

import java.util.*;
import java.lang.invoke.*;
import net.minecraft.client.renderer.texture.SpriteContents;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.world.inventory.InventoryMenu;
import org.lwjgl.opengl.GL30;
import dev.aevum.Zone;

/** A timeline of actual ticker states, including variable frame durations.
 * Preserve vanilla interpolation and mip levels for both world passes. */
public final class AtlasClock {
    public interface Raster{
        int aevum$tile();
        void aevum$upload(int x,int y,int tile);
    }
    public interface Sink {
        void aevum$length(int size,SpriteContents owner);
        void aevum$present(boolean local);
        void aevum$expose(long time);
    }
    private static final Set<Sink> sources=Collections.newSetFromMap(new IdentityHashMap<>());
    // Embeddium can cull an upload after the first pass. Use its optional
    // public marker on the sprite, never change the user's optimization.
    private static MethodHandle marker=visibility();
    private static MethodHandle visibility(){
        try{
            var type=Class.forName("me.jellysquid.mods.sodium.client.render.texture.SpriteContentsExtended");
            return MethodHandles.publicLookup().findVirtual(type,"sodium$setActive",MethodType.methodType(void.class,boolean.class));
        }catch(ReflectiveOperationException|LinkageError e){return null;}
    }
    public static void visible(SpriteContents owner){
        if(marker!=null)try{marker.invoke(owner,true);}catch(Throwable ignored){marker=null;}
    }
    public static boolean block;
    public static void track(Sink source){sources.add(source);}
    // The client may receive a corrected clock between the texture tick
    // and the presented frame. Store the exact atlas used by that draw.
    static void expose(long key){for(var source:sources)source.aevum$expose(key);}
    static int count(){return sources.size();}
    static void present(boolean local){
        if(sources.isEmpty())return;
        RenderSystem.activeTexture(GL30.GL_TEXTURE0);
        var atlas=Minecraft.getInstance().getModelManager().getAtlas(InventoryMenu.BLOCK_ATLAS);
        atlas.bind();
        for(var source:sources)source.aevum$present(local);
    }
    private static final int WIDTH=Zone.MAX_FRAMES+1;
    private static int generation;
    private final int epoch=generation;
    private final long[] stamp=new long[WIDTH],value=new long[WIDTH];
    public AtlasClock(){Arrays.fill(stamp,Long.MIN_VALUE);}
    public static void reset(){generation++;sources.clear();block=false;}
    public boolean stale(){return epoch!=generation;}
    public void record(long t,int frame,int sub){
        int i=Math.floorMod(t,WIDTH);
        value[i]=((long)frame<<32)|(sub&0xffffffffL);stamp[i]=t;
    }
    public long at(long t){
        for(int back=0;back<=12;back++){
            int i=Math.floorMod(t-back,WIDTH);
            if(stamp[i]==t-back)return value[i];
        }
        return -1;
    }
}
