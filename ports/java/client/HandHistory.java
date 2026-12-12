package dev.aevum.client;

import dev.aevum.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/** Per-draw samples for first-person motion. Inventory ownership never changes
 * during rendering. Reuse copies of unchanged stacks within a hand's track. */
public final class HandHistory {
    public record Sample(float pitch,float swing,float equip,ItemStack item){}
    private static final EnumMap<InteractionHand,TreeMap<Double,Sample>> hands=new EnumMap<>(InteractionHand.class);
    static void clear(){hands.clear();}
    static void branch(long tick){for(var track:hands.values())track.tailMap(tick+1.,true).clear();}
    public static Sample sample(InteractionHand side,float part,float pitch,float swing,float equip,ItemStack item){
        var c=Clock.CLIENT;
        var player=Minecraft.getInstance().player;
        if(player==null||!c.includes(player))return null;
        var track=hands.computeIfAbsent(side,k->new TreeMap<>());
        if(!c.locked()){
            double key=c.ticks+c.remainder+part*c.rate;
            if(!track.isEmpty()&&key<track.lastKey())return null;
            var old=track.isEmpty()?null:track.lastEntry().getValue();
            var stack=old!=null&&ItemStack.matches(old.item,item)?old.item:item.copy();
            track.put(key,new Sample(pitch,swing,equip,stack));
            while(track.size()>18000||key-track.firstKey()>Zone.MAX_FRAMES+2)track.pollFirstEntry();
            return null;
        }
        if(track.isEmpty())return null;
        double key=c.reversing()?EyeHistory.cursor():c.stillTime()+.999;
        var a=track.floorEntry(key);var b=track.ceilingEntry(key);
        if(a==null)return b.getKey()-key<=2?b.getValue():null;
        if(b==null)return key-a.getKey()<=Clock.WAVE+3?a.getValue():null;
        double gap=b.getKey()-a.getKey();
        if(gap<=0)return a.getValue();
        float blend=(float)((key-a.getKey())/gap);
        var left=a.getValue();var right=b.getValue();
        var snap=blend<.5f?left:right;
        if(gap>3||left.item!=right.item)return snap;
        return new Sample(Mth.lerp(blend,left.pitch,right.pitch),
            Math.abs(left.swing-right.swing)>.6f?snap.swing:Mth.lerp(blend,left.swing,right.swing),
            Mth.lerp(blend,left.equip,right.equip),snap.item);
    }
}
