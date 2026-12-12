package dev.aevum.mixin.client;

import dev.aevum.Clock;
import dev.aevum.client.AtlasClock;
import net.minecraft.client.renderer.texture.SpriteTicker;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Let the active ticker perform its own upload, including interpolation,
 * mipmap levels and renderer hooks, even if the terrain shader is replaced. */
@Mixin(targets="net.minecraft.client.renderer.texture.SpriteContents$Ticker")
abstract class TickerMix implements AtlasClock.Sink {
    @Shadow int frame;
    @Shadow int subFrame;
    @Unique private net.minecraft.client.renderer.texture.SpriteContents aevum$owner;
    @Unique private int aevum$count;
    @Unique private boolean aevum$internal;
    @Unique private AtlasClock aevum$timeline;

    @Unique private int aevum$x,aevum$y;
    @Unique private long aevum$undo=-1;
    @Unique private long aevum$phase=-1,aevum$when=Long.MIN_VALUE;
    @Unique private void aevum$advance(Clock c){
        if(aevum$phase<0||aevum$when>c.ticks){
            aevum$phase=((long)frame<<32)|(subFrame&0xffffffffL);
            aevum$when=c.ticks-c.steps;
            aevum$timeline.record(aevum$when,frame,subFrame);
        }
        if(aevum$when==c.ticks)return;
        var ticker=(SpriteTicker)(Object)this;
        int fi=frame,sub=subFrame;
        aevum$internal=true;
        try{
            frame=(int)(aevum$phase>>>32);subFrame=(int)aevum$phase;
            aevum$when=Math.max(c.ticks-8,aevum$when);
            while(aevum$when<c.ticks){
                ticker.tickAndUpload(aevum$x,aevum$y);
                aevum$timeline.record(++aevum$when,frame,subFrame);
            }
            aevum$phase=((long)frame<<32)|(subFrame&0xffffffffL);
        }finally{
            aevum$internal=false;
            aevum$undo=((long)fi<<32)|(sub&0xffffffffL);
            aevum$present(false);
        }
    }
    @Override public void aevum$expose(long key){
        if(aevum$timeline==null||aevum$timeline.stale())return;
        int tile=((AtlasClock.Raster)(Object)aevum$owner).aevum$tile();
        if(tile>=0)aevum$timeline.record(key,tile,-1);
        else aevum$timeline.record(key,frame,subFrame);
    }
    @Override public void aevum$present(boolean local){
        if(aevum$timeline==null||aevum$timeline.stale())return;
        long value=local?aevum$timeline.at(Clock.CLIENT.stillTime()):aevum$undo;
        if(value<0)return;
        int i=(int)(value>>>32),s=(int)value;
        var image=(AtlasClock.Raster)(Object)aevum$owner;
        if(local){
            int tile=image.aevum$tile();
            if(s==-1){
                if(tile==i)return;
                aevum$undo=tile<0?((long)frame<<32)|(subFrame&0xffffffffL):((long)tile<<32)|0xffffffffL;
                image.aevum$upload(aevum$x,aevum$y,i);
                return;
            }
            if(frame==i&&subFrame==s)return;
            aevum$undo=((long)frame<<32)|(subFrame&0xffffffffL);
        }else{
            aevum$undo=-1;
            if(s==-1){image.aevum$upload(aevum$x,aevum$y,i);return;}
        }
        aevum$internal=true;
        try{
            var ticker=(SpriteTicker)(Object)this;
            frame=Math.floorMod(i-1,aevum$count);subFrame=Integer.MAX_VALUE-1;
            AtlasClock.visible(aevum$owner);ticker.tickAndUpload(aevum$x,aevum$y);
            frame=i;
            if(s>0){subFrame=s-1;AtlasClock.visible(aevum$owner);ticker.tickAndUpload(aevum$x,aevum$y);}
            subFrame=s;
        }finally{aevum$internal=false;}
    }
    @Override public void aevum$length(int size,net.minecraft.client.renderer.texture.SpriteContents owner){aevum$count=size;aevum$owner=owner;}
    @Inject(method="tickAndUpload",at=@At("HEAD"),cancellable=true)
    private void aevum$seek(int x,int y,CallbackInfo ci){
        if(aevum$internal)return;
        var c=Clock.CLIENT;
        if(AtlasClock.block && dev.aevum.client.LocalPass.active() && aevum$count>=2){
            if(aevum$timeline==null||aevum$timeline.stale()){
                aevum$timeline=new AtlasClock();aevum$phase=-1;AtlasClock.track(this);
            }
            aevum$x=x;aevum$y=y;
            if(c.locked()&&aevum$phase<0){
                aevum$timeline.record(c.stillTime(),frame,subFrame);aevum$when=c.stillTime();
                aevum$phase=((long)frame<<32)|(subFrame&0xffffffffL);
            }
            return;
        }
        if(!c.global()||aevum$count<2){aevum$timeline=null;return;}
        if(aevum$timeline==null||aevum$timeline.stale())aevum$timeline=new AtlasClock();
        var ticker=(SpriteTicker)(Object)this;
        aevum$internal=true;
        try{
            if(c.locked()){
                ci.cancel();
                long saved=aevum$timeline.at(c.ticks);
                if(saved<0)return;
                int index=(int)(saved>>>32),sub=(int)saved;
                if(frame!=index||sub==0){
                    frame=Math.floorMod(index-1,aevum$count);subFrame=Integer.MAX_VALUE-1;
                    ticker.tickAndUpload(x,y);
                }
                frame=index;
                if(sub>0){subFrame=sub-1;ticker.tickAndUpload(x,y);}
                subFrame=sub;
            }else for(int i=c.steps;i>1;i--){
                ticker.tickAndUpload(x,y);
                aevum$timeline.record(c.ticks-i+1,frame,subFrame);
            }
        }finally{aevum$internal=false;}
    }
    @Inject(method="tickAndUpload",at=@At("RETURN"))
    private void aevum$remember(int x,int y,CallbackInfo ci){
        var c=Clock.CLIENT;
        if(aevum$internal||aevum$timeline==null||c.locked())return;
        if(c.global())aevum$timeline.record(c.ticks,frame,subFrame);
        else if(AtlasClock.block&&dev.aevum.client.LocalPass.active()){
            if(c.rate==1){
                aevum$when=c.ticks;aevum$phase=((long)frame<<32)|(subFrame&0xffffffffL);
            }else aevum$advance(c);
        }
    }
}
