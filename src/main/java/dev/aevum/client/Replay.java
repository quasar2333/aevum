package dev.aevum.client;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import dev.aevum.*;
import java.awt.image.*;
import java.io.*;
import java.nio.ByteBuffer;
import java.util.*;
import java.util.concurrent.*;
import javax.imageio.*;
import javax.imageio.stream.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.event.RegisterShadersEvent;
import org.lwjgl.opengl.*;
import org.lwjgl.system.MemoryUtil;

/**
 * The camera track is independent of authoritative undo. Capture the final game
 * framebuffer AFTER GUI flush, including the hand, tooltips and the contents of
 * workstation menus. Nothing leaves this client. Never capture the OS desktop.
 */
public final class Replay {
    private static final long LIMIT=128L*1024*1024;
    private static final NavigableMap<Double,Shot> frames=new TreeMap<>();
    private static final ThreadPoolExecutor encoder=new ThreadPoolExecutor(1,1,30,TimeUnit.SECONDS,
        new ArrayBlockingQueue<>(3),r->{var t=new Thread(r,"Aevum-frame-encoder");t.setDaemon(true);return t;},
        new ThreadPoolExecutor.DiscardPolicy());
    static {encoder.allowCoreThreadTimeOut(true);}
    private static TextureTarget small,second;
    private static Shot alternate;
    private static final ThreadPoolExecutor decoder=new ThreadPoolExecutor(1,1,10,TimeUnit.SECONDS,
        new ArrayBlockingQueue<>(12),r->{var t=new Thread(r,"Aevum-view-reader");t.setDaemon(true);return t;},
        new ThreadPoolExecutor.CallerRunsPolicy());
    private static final Map<Shot,CompletableFuture<byte[]>> cache=new LinkedHashMap<>(16,.75f,true){
        @Override protected boolean removeEldestEntry(Map.Entry<Shot,CompletableFuture<byte[]>> e){return size()>10;}
    };
    private static void flushPlayback(){decoder.getQueue().clear();cache.clear();alternate=shown=null;}
    private static ByteBuffer pixels;
    private static ShaderInstance shader;
    private static int epoch;
    private static long lastCapture, bytes;
    private static Shot shown;
    private static boolean wasBack,disabled;
    private static double head;

    static int mode=1; // 0 auto, 1 live only, 2 original perspective at any distance
    private record Shot(byte[] jpeg,float mx,float my) {}
    static String label(){return mode==0?"自动":mode==1?"实景":"原视角";}
    static void cycle(){mode=(mode+1)%3;if(mode==1)clear();}
    static void register(RegisterShadersEvent e) throws IOException{
        e.registerShader(new ShaderInstance(e.getResourceProvider(),ResourceLocation.fromNamespaceAndPath("aevum","echo"),
            DefaultVertexFormat.POSITION_TEX),s->shader=s);
    }
    static synchronized void clear(){
        epoch++;frames.clear();encoder.getQueue().clear();bytes=0;shown=null;wasBack=false;
        flushPlayback();
        if(small!=null){small.destroyBuffers();small=null;}
        if(second!=null){second.destroyBuffers();second=null;}
        if(pixels!=null){MemoryUtil.memFree(pixels);pixels=null;}
    }
    static synchronized int count(){return frames.size();}
    private static synchronized void push(int gen,double t,Shot shot){
        if(gen!=epoch || wasBack)return;
        Shot old=frames.put(t,shot);
        if(old!=null)bytes-=old.jpeg.length;
        bytes+=shot.jpeg.length;
        while(!frames.isEmpty() && (t-frames.firstKey()>1201 || bytes>LIMIT || frames.size()>3600))
            bytes-=frames.pollFirstEntry().getValue().jpeg.length;
    }
    private static void encode(int gen,double t,BufferedImage image,float x,float y) {
        var writer=ImageIO.getImageWritersByFormatName("jpeg").next();
        try(var bytes=new ByteArrayOutputStream(32*1024);
            var out=new MemoryCacheImageOutputStream(bytes)){
            writer.setOutput(out);
            var params=writer.getDefaultWriteParam();
            params.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            params.setCompressionQuality(.864f);
            writer.write(null,new IIOImage(image,null,null),params);
            out.flush();
            push(gen,t,new Shot(bytes.toByteArray(),x,y));
        }catch(IOException ex){Aevum.LOG.warn("Could not compress Aevum frame",ex);}
        finally{writer.dispose();}
    }
    private static synchronized void seek(boolean reverse,double time,long now){
        if(reverse && !wasBack){
            epoch++;encoder.getQueue().clear();head=time;flushPlayback();warm(time);
        }else if(!reverse && wasBack){
            while(!frames.isEmpty() && frames.lastKey()>time) bytes-=frames.pollLastEntry().getValue().jpeg.length;
            flushPlayback();
        }
        wasBack=reverse;
    }
    static void sync(boolean reverse,double time){seek(reverse,time,System.nanoTime());}
    private static void capture(Minecraft mc,double time,long now) {
        if(now-lastCapture<15_500_000L || encoder.getQueue().remainingCapacity()==0)return;
        lastCapture=now;
        var main=mc.getMainRenderTarget();
        int mw=main.width,mh=main.height;
        double factor=Math.min(1, Math.min(1152.0/mw,648.0/mh));
        int w=Math.max(4,((int)(mw*factor))&~3);
        int h=Math.max(2,((int)(mh*factor))&~1);
        if(small==null || small.width!=w || small.height!=h){
            clear();
            small=new TextureTarget(w,h,false,Minecraft.ON_OSX);
            small.setFilterMode(GL11.GL_LINEAR);
            pixels=MemoryUtil.memAlloc(w*h*3);
        }
        try{
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER,main.frameBufferId);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER,small.frameBufferId);
            GL30.glBlitFramebuffer(0,0,mw,mh,0,0,w,h,GL30.GL_COLOR_BUFFER_BIT,GL30.GL_LINEAR);
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER,small.frameBufferId);
            GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT,1);
            GL11.glPixelStorei(GL11.GL_PACK_ROW_LENGTH,0);
            GL11.glReadPixels(0,0,w,h,GL12.GL_BGR,GL11.GL_UNSIGNED_BYTE,pixels.clear());
        } finally {main.bindWrite(true);}
        BufferedImage img=new BufferedImage(w,h,BufferedImage.TYPE_3BYTE_BGR);
        pixels.rewind().get(((DataBufferByte)img.getRaster().getDataBuffer()).getData());
        boolean cursor=mc.screen instanceof AbstractContainerScreen<?>;
        float x=cursor?(float)(mc.mouseHandler.xpos()/mc.getWindow().getScreenWidth()):-1;
        float y=cursor?(float)(1-mc.mouseHandler.ypos()/mc.getWindow().getScreenHeight()):-1;
        int gen=epoch;
        encoder.execute(()->encode(gen,time,img,x,y));
    }
    private static CompletableFuture<byte[]> decode(Shot shot){
        return cache.computeIfAbsent(shot,key->CompletableFuture.supplyAsync(()->{
            try(var input=new MemoryCacheImageInputStream(new ByteArrayInputStream(key.jpeg))){
                var reader=ImageIO.getImageReadersByFormatName("jpeg").next();
                try{
                    reader.setInput(input);
                    return ((DataBufferByte)reader.read(0).getRaster().getDataBuffer()).getData();
                }finally{reader.dispose();}
            }catch(IOException ex){throw new UncheckedIOException(ex);}
        },decoder));
    }
    private static void warm(double at){
        var x=frames.floorEntry(at);
        for(int i=0;i<5&&x!=null;i++){
            decode(x.getValue());x=frames.lowerEntry(x.getKey());
        }
    }
    private static void upload(Shot frame,TextureTarget slot){
        byte[] rgb=decode(frame).join();
        if(rgb.length!=slot.width*slot.height*3)throw new IllegalStateException("Playback frame dimensions changed");
        pixels.clear().put(rgb).flip();
        RenderSystem.activeTexture(GL13.GL_TEXTURE0);
        RenderSystem.bindTexture(slot.getColorTextureId());
        GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT,1);
        GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH,0);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS,0);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS,0);
        GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D,0,0,0,slot.width,slot.height,GL12.GL_BGR,GL11.GL_UNSIGNED_BYTE,pixels);
    }
    private static void play(Minecraft mc) {
        if(frames.isEmpty())return;
        head=EyeHistory.cursor();
        if(head<frames.firstKey()-1){shown=null;return;}
        // Never switch to the live camera for a missing interior exposure.
        // If a hold left a gap, preserve the last picture before that hold.
        var left=frames.floorEntry(head);var right=frames.ceilingEntry(head);
        if(left==null)left=right;if(right==null)right=left;
        Shot a=left.getValue(),b=right.getValue();
        double gap=right.getKey()-left.getKey();
        float blend=gap<=0||gap>1.75?0:(float)((head-left.getKey())/gap);
        if(a.mx>=0||b.mx>=0)blend=blend<.5?0:1;
        if(second==null){
            second=new TextureTarget(small.width,small.height,false,Minecraft.ON_OSX);
            second.setFilterMode(GL11.GL_LINEAR);mc.getMainRenderTarget().bindWrite(true);
        }
        if(shown==b&&shown!=a||alternate==a){
            var t=small;small=second;second=t;var tmp=shown;shown=alternate;alternate=tmp;
        }
        if(shown!=a){upload(a,small);shown=a;}
        if(b!=a&&alternate!=b){upload(b,second);alternate=b;}
        warm(head);
        Shot frame=blend<.5?a:b;
        shader.setSampler("Film",small.getColorTextureId());
        shader.setSampler("Adjacent",b==a?small.getColorTextureId():second.getColorTextureId());
        shader.safeGetUniform("Fraction").set(blend);
        shader.safeGetUniform("Playback").set((float)(head%12000)/20f,frame.mx,frame.my,ClientTime.visibleFX()&&ClientTime.style.style()!=dev.aevum.api.Visuals.Style.SHELL?ClientTime.style.intensity():0f);
        shader.safeGetUniform("Size").set((float)small.width,(float)small.height);
        FieldRender.compose(shader,mc.getFrameTime(),true,true,frame.mx>=0);
    }
    static boolean showing(){
        var c=Clock.CLIENT;var mc=Minecraft.getInstance();
        return c.reversing() && small!=null && !disabled && mode!=1 && shown!=null && mc.screen==null
            && (mode==2 || (mc.player!=null && !c.observer(mc.player) && c.area.contains(mc.player)));
    }
    public static void render(float partial){
        var c=Clock.CLIENT;var mc=Minecraft.getInstance();
        if(Hologram.active!=null || disabled || mode==1 || shader==null || mc.level==null || mc.player==null ||
            c.area==null || mc.getOverlay()!=null || mc.isPaused())return;
        if(mc.screen!=null && !(mc.screen instanceof AbstractContainerScreen<?>))return;
        if(mode==0 && (!c.area.contains(mc.player)||c.observer(mc.player)))return;
        long now=System.nanoTime();
        try{
            if(c.rate>0)capture(mc,c.ticks+c.remainder+partial*c.rate,now);
            else if(c.reversing() && small!=null)play(mc);
        }catch(Exception ex){
            Aevum.LOG.warn("Aevum switched to live playback",ex);disabled=true;clear();
        }
    }
}
