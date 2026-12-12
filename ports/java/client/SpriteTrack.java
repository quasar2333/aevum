package dev.aevum.client;

import dev.aevum.*;
import java.util.Arrays;

/** Keep native animation indices and sub-frame times. Re-evaluate the
 * original ticker to retain interpolation, resource-pack durations and mips. */
public final class SpriteTrack {
    public interface Sprite {
        long aevum$state();
        void aevum$state(long state);
        void aevum$paint();
        void aevum$step();
        default void aevum$length(int length){}
    }
    private static final int WIDTH=Zone.MAX_FRAMES+1;
    private final long[] stamps=new long[WIDTH],states=new long[WIDTH];
    private long at=Long.MIN_VALUE,local,live;
    private int generation=-1;
    private boolean swapped;
    public SpriteTrack(){Arrays.fill(stamps,Long.MIN_VALUE);}
    private void remember(long key,long value){
        int i=Math.floorMod(key,WIDTH);stamps[i]=key;states[i]=value;at=key;local=value;
    }
    public void expose(long value){
        var c=Clock.CLIENT;
        if(c.area!=null&&c.rate==1&&LocalPass.mode()==0)remember(c.ticks,value);
    }
    public boolean before(Sprite sprite){
        var c=Clock.CLIENT;
        int mode=LocalPass.mode();
        if(mode==2){
            if(swapped){sprite.aevum$state(live);sprite.aevum$paint();swapped=false;}
            return true;
        }
        if(c.area==null)return false;
        long now=c.stillTime();
        if(generation!=LocalPass.generation()){
            Arrays.fill(stamps,Long.MIN_VALUE);
            generation=LocalPass.generation();
            remember(now,sprite.aevum$state());
        }
        if(mode==0&&(!c.global()||c.rate==1))return false;
        if(mode==1){live=sprite.aevum$state();swapped=true;}
        if(c.locked()){
            for(int j=0;j<=20;j++){
                int i=Math.floorMod(now-j,WIDTH);
                if(stamps[i]==now-j){local=states[i];break;}
            }
            at=now;
        }else if(now>at){
            sprite.aevum$state(local);
            for(long t=Math.max(at,now-16)+1;t<=now;t++){
                sprite.aevum$step();
                remember(t,sprite.aevum$state());
            }
        }
        sprite.aevum$state(local);
        sprite.aevum$paint();
        return true;
    }
}
