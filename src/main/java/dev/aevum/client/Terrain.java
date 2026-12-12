package dev.aevum.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.aevum.*;
import dev.aevum.mixin.client.LightAccess;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;

/**
 * Render a second animation clock without modifying the shared atlas. The
 * classification map and sprite timelines are built from the active resource
 * pack on reload, not from hard-coded UV coordinates or a screenshot.
 */
public final class Terrain {
    static ShaderInstance shader;
    static boolean drawn;
    private static DynamicTexture local, mask, insideLight;
    private static final NavigableMap<Long,int[]> lightFrames=new TreeMap<>();
    private static long lightTick=Long.MIN_VALUE;
    public static void clearLighting() {
        lightFrames.clear();stamp=overlayTick=Long.MIN_VALUE;
        lightTick=Long.MIN_VALUE;
    }
    // The vanilla lightmap flickers every tick even when the block and
    // its sprite are unchanged. Cache the table once per local step.
    public static void bindLocalLight(){
        var c=Clock.CLIENT;
        if(!c.locked()||!RenderClock.eye()||disabled||shader==null)return;
        updateLights(c);
        RenderSystem.setShaderTexture(2,insideLight.getId());
    }
    static void recordLight(Clock c){if(!disabled)updateLights(c);}
    private static void updateLights(Clock c) {
        if(lightTick==c.stillTime())return;
        long tick=c.stillTime();
        int[] table;
        if(c.locked() && !lightFrames.isEmpty()) {
            var sample=lightFrames.floorEntry(tick);
            table=(sample!=null?sample:lightFrames.firstEntry()).getValue();
        } else {
            lightFrames.tailMap(tick,true).clear();
            NativeImage pixels=((LightAccess)Minecraft.getInstance().gameRenderer.lightTexture()).aevum$lightPixels();
            table=new int[256];
            for(int i=0;i<256;i++)table[i]=pixels.getPixelRGBA(i&15,i>>4);
            lightFrames.put(tick,table);
            while(lightFrames.size()>Zone.MAX_FRAMES)lightFrames.pollFirstEntry();
        }
        if(insideLight==null)insideLight=new DynamicTexture(16,16,false);
        NativeImage dest=insideLight.getPixels();
        for(int i=0;i<256;i++)dest.setPixelRGBA(i&15,i>>4,table[i]);
        insideLight.upload();
        lightTick=tick;
    }
    private static final List<Clip> animated=new ArrayList<>();
    private static long last=Long.MIN_VALUE;
    private static boolean disabled;
    record Frame(int index,int length){}
    record Clip(TextureAtlasSprite sprite,List<Frame> sequence,int cycle,boolean blend) {
        void upload(long tick) {
            int t=Math.floorMod(tick,cycle),f=0;
            while(t>=sequence.get(f).length())t-=sequence.get(f++).length();
            Frame step=sequence.get(f);
            SpriteContents c=sprite.contents();
            var source=c.getOriginalImage();
            int w=c.width(),h=c.height(),cols=source.getWidth()/w;
            int ax=step.index()%cols*w, ay=step.index()/cols*h;
            int x=sprite.getX(), y=sprite.getY();
            if(!blend || t==0){
                source.upload(0,x,y,ax,ay,w,h,false,false,false,false);
                return;
            }
            int b=sequence.get((f+1)%sequence.size()).index(),bx=b%cols*w,by=b/cols*h;
            NativeImage dest=local.getPixels();
            int k=t*256/step.length(), j=256-k;
            for(int v=0;v<h;v++) for(int u=0;u<w;u++){
                int a0=source.getPixelRGBA(ax+u,ay+v),b0=source.getPixelRGBA(bx+u,by+v);
                int rb=(((a0&0xff00ff)*j+(b0&0xff00ff)*k)>>>8)&0xff00ff;
                int g=(((a0&0xff00)*j+(b0&0xff00)*k)>>>8)&0xff00;
                dest.setPixelRGBA(x+u,y+v,(a0&0xff000000)|rb|g);
            }
            dest.upload(0,x,y,x,y,w,h,false,false,false,false);
        }
    }
    private static Clip overlayClip;
    private static long overlayTick=Long.MIN_VALUE;
    private static long stamp=Long.MIN_VALUE;
    public static boolean overlay(int slot,TextureAtlasSprite sprite){
        var c=Clock.CLIENT;var mc=Minecraft.getInstance();
        if(c.area==null||mc.player==null||!c.area.contains(mc.player)||disabled)return false;
        if(local==null)build();
        if(disabled||local==null)return false;
        if(overlayClip==null||overlayClip.sprite()!=sprite){
            overlayClip=read(sprite);overlayTick=Long.MIN_VALUE;
        }
        if(overlayClip==null)return false;
        // During a hold, use the very last frame the wearer saw. Once time
        // runs again the field's own clock continues from the held phase.
        long t=c.stillTime()+ClientTime.atlasOffset;
        if(c.rate!=0||stamp==Long.MIN_VALUE)stamp=t;
        if(last!=stamp&&overlayTick!=stamp){
            RenderSystem.activeTexture(33984);
            local.bind();overlayClip.upload(stamp);
        }
        overlayTick=stamp;
        RenderSystem.setShaderTexture(slot,local.getId());
        return true;
    }
    public static void reset() {
        if(local!=null)local.close();
        if(mask!=null)mask.close();
        if(insideLight!=null)insideLight.close();
        clearLighting();overlayClip=null;stamp=overlayTick=Long.MIN_VALUE;
        local=mask=insideLight=null;disabled=false;animated.clear();last=Long.MIN_VALUE;
    }
    private static Clip read(TextureAtlasSprite s) {
        var c=s.contents();
        int count=c.getOriginalImage().getWidth()/c.width()*(c.getOriginalImage().getHeight()/c.height());
        if(count<=1 || c.getOriginalImage().format()!=NativeImage.Format.RGBA)return null;
        ResourceLocation id=c.name();
        var image=ResourceLocation.fromNamespaceAndPath(id.getNamespace(),"textures/"+id.getPath()+".png");
        var resource=Minecraft.getInstance().getResourceManager().getResource(image);
        List<Frame> list=new ArrayList<>();
        int frameTime=1;boolean blend=false;
        if(resource.isPresent())try{
            var opt=resource.get().metadata().getSection(AnimationMetadataSection.SERIALIZER);
            if(opt.isPresent()){
                var m=opt.get();frameTime=Math.max(1,m.getDefaultFrameTime());blend=m.isInterpolatedFrames();
                m.forEachFrame((i,t)->{if(i>=0&&i<count&&t>0)list.add(new Frame(i,t));});
            }
        }catch(java.io.IOException ex){Aevum.LOG.debug("Unreadable animation metadata for {}",id);}
        if(list.isEmpty())for(int i=0;i<count;i++)list.add(new Frame(i,frameTime));
        int length=list.stream().mapToInt(Frame::length).sum();
        return length>0?new Clip(s,list,length,blend):null;
    }
    private static void build(){
        TextureAtlas atlas=Minecraft.getInstance().getModelManager().getAtlas(InventoryMenu.BLOCK_ATLAS);
        var sample=atlas.getSprite(MissingTextureAtlasSprite.getLocation());
        int width=Math.round(sample.contents().width()/(sample.getU1()-sample.getU0()));
        int height=Math.round(sample.contents().height()/(sample.getV1()-sample.getV0()));
        // Labels are constant within one sprite. Downsample only the
        // classification map when the grid aligns, never the sprite data.
        int grid=4;
        for(ResourceLocation id:atlas.getTextureLocations()){
            var s=atlas.getSprite(id);var c=s.contents();
            String path=id.getPath();
            if(!path.endsWith("_leaves")&&!path.endsWith("/leaves")&&!path.endsWith("/vine")
                &&!path.endsWith("water_still")&&!path.endsWith("water_flow")
                &&c.getOriginalImage().getWidth()==c.width()&&c.getOriginalImage().getHeight()==c.height())continue;
            while(grid>1&&((s.getX()|s.getY()|c.width()|c.height())&(grid-1))!=0)grid>>=1;
        }
        long texels=(long)width*height;
        if(texels+texels/(grid*grid)>67_108_864L) {disabled=true;Aevum.LOG.warn("Large block atlas, skipping Aevum terrain pass");return;}
        local=new DynamicTexture(width,height,true);
        mask=new DynamicTexture(width/grid,height/grid,true);
        var labels=mask.getPixels();
        for(ResourceLocation id:atlas.getTextureLocations()){
            TextureAtlasSprite s=atlas.getSprite(id);
            var c=s.contents();
            Clip clip=read(s);
            String path=id.getPath();
            boolean leaves=path.endsWith("_leaves") || path.endsWith("/leaves") || path.endsWith("/vine");
            boolean water=path.endsWith("water_still")||path.endsWith("water_flow");
            if(clip!=null)animated.add(clip);
            if(clip!=null || leaves || water)
                labels.fillRect(s.getX()/grid,s.getY()/grid,c.width()/grid,c.height()/grid,
                    0xff000000 | (clip!=null?255:0) | (leaves?0xff00:0) | (water?0xff0000:0));
        }
        mask.upload();
        Aevum.LOG.info("Aevum local atlas ready: {}x{}, {} animated sprites, label grid {}",width,height,animated.size(),grid);
    }
    public static ShaderInstance select(ShaderInstance original,RenderType layer,double x,double y,double z) {
        Clock c=Clock.CLIENT;
        if(c.area==null || disabled || shader==null || original==null || original.getClass()!=ShaderInstance.class) return original;
        if(layer!=RenderType.cutoutMipped() && layer!=RenderType.cutout() &&
           layer!=RenderType.solid() && layer!=RenderType.translucent())return original;
        if(local==null)build();
        if(disabled)return original;
        float partial=Minecraft.getInstance().getFrameTime();
        long frame=c.stillTime()+ClientTime.atlasOffset;
        if(frame!=last){
            RenderSystem.activeTexture(33984);
            local.bind();
            for(var clip:animated)clip.upload(frame);
            last=frame;overlayTick=frame;
        }
        updateLights(c);
        shader.setSampler("LocalLight",insideLight.getId());
        if(c.locked()&&!c.global())
            RenderSystem.setShaderTexture(2,((LightAccess)Minecraft.getInstance().gameRenderer.lightTexture()).aevum$light().getId());
        var pos=c.global()?new net.minecraft.world.phys.Vec3(x,y,z):c.area.origin();
        shader.safeGetUniform("Sphere").set((float)(pos.x-x),(float)(pos.y-y),(float)(pos.z-z),c.global()?65536f:FieldMotion.radius(c,net.minecraft.Util.getMillis()));
        shader.safeGetUniform("Origin").set((float)(x%4096),(float)(y%4096),(float)(z%4096));
        shader.safeGetUniform("Times").set((float)((ClientTime.atlasTime+partial)%240000)/20f,
            (float)(ClientTime.visualTicks(partial)%240000)/20f);
        shader.safeGetUniform("Threshold").set(layer==RenderType.cutoutMipped()?.5f:layer==RenderType.cutout()?.1f:0f);
        shader.setSampler("Labels",mask.getId());shader.setSampler("Inside",local.getId());
        drawn=true;
        return shader;
    }
}
