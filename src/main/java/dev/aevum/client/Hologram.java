package dev.aevum.client;

import com.mojang.blaze3d.pipeline.TextureTarget;
import dev.aevum.Clock;
import dev.aevum.Sphere;
import dev.aevum.Zone;
import java.util.*;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.client.event.*;
import dev.aevum.Aevum;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.*;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL11;
import static dev.aevum.client.Engraving.*;

/** A hand projector with two camera-space glass surfaces. Never opens a Screen. */
public final class Hologram {
    static Hologram active;
    private final Minecraft minecraft=Minecraft.getInstance();
    private int width,height;
    static boolean held(){
        var player=Minecraft.getInstance().player;
        return player!=null&&player.isHolding(Aevum.DIAL.get());
    }
    static float openAmount(){
        return active==null?0:active.open();
    }
    float time(){return (Util.getMillis()-birth)*.001f;}
    float open(){return 1-(float)Math.exp(-7*time());}
    static void toggle(){
        if(active!=null){active.onClose();return;}
        var mc=Minecraft.getInstance();
        if(mc.player==null||mc.screen!=null)return;
        if(!held()){
            mc.player.displayClientMessage(Component.literal("手持水晶时计后右键展开   /aevum give"),true);return;
        }
        active=new Hologram();
        mc.mouseHandler.releaseMouse();
        active.chime(.65f,.72f);
    }
    static void hide(){
        if(active!=null)active.onClose();
    }
    private void onClose(){
        active=null;
        if(minecraft.screen==null && minecraft.player!=null)minecraft.mouseHandler.grabMouse();
        removed();
    }
    static void project(GuiGraphics g,float part){
        if(active==null)return;
        var mc=Minecraft.getInstance();
        if(!held()||mc.screen!=null||mc.level==null){hide();return;}
        active.render(g,(int)mc.mouseHandler.xpos(),(int)mc.mouseHandler.ypos(),part);
    }
    static void input(InputEvent.MouseButton.Pre e){
        var mc=Minecraft.getInstance();
        if(active==null){
            // Consume the press before vanilla records a held use key.
            // Otherwise cancelling the release can make the item reopen.
            if(e.getAction()==GLFW.GLFW_PRESS && mc.screen==null && mc.getOverlay()==null &&
                mc.options.keyUse.matchesMouse(e.getButton()) && held() && mc.mouseHandler.isMouseGrabbed()){
                e.setCanceled(true);
                toggle();
            }
            return;
        }
        e.setCanceled(true);
        if(e.getAction()==GLFW.GLFW_PRESS){
            if(e.getButton()==1){hide();return;}
            var m=Minecraft.getInstance().mouseHandler;
            active.mouseClicked(m.xpos(),m.ypos(),e.getButton());
        } else if(e.getAction()==GLFW.GLFW_RELEASE)active.drag=-1;
    }
    static void scroll(InputEvent.MouseScrollingEvent e){
        if(active==null)return;
        var m=Minecraft.getInstance().mouseHandler;
        active.mouseScrolled(m.xpos(),m.ypos(),e.getScrollDelta());e.setCanceled(true);
    }
    static final Clock C=Clock.CLIENT;
    static int radius=12,seconds=5,speed=1;
    static final int X=851,R=1492,W=R-X;
    static final float[] rates={0,.125f,.5f,1,2,4,8};
    static final String[] captions={"Ⅱ","⅛×","½×","1×","2×","4×","8×"};
    final long birth=Util.getMillis();
    final BlockPos target;
    private TextureTarget blur;
    private Engraving art;
    private float yaw,pitch,aperture,timer;
    private int hover=-1,drag=-1;
    private String stamp="";
    private long last;
    private Hologram(){
        resize();
        HitResult hit=Minecraft.getInstance().player.pick(96,1,false);
        target=hit instanceof BlockHitResult b && b.getType()==HitResult.Type.BLOCK?b.getBlockPos():null;
        if(C.area!=null&&!C.global())radius=C.area.radius();
        aperture=Math.min(1,radius/48f);timer=seconds/60f;
    }
    private void resize(){
        width=minecraft.getWindow().getScreenWidth();height=minecraft.getWindow().getScreenHeight();
    }
    public void removed(){
        if(blur!=null){blur.destroyBuffers();blur=null;}
        if(art!=null){art.close();art=null;}
    }
    private void send(String s){ClientTime.command(s);onClose();}
    private float scale(){return Math.min(width/1600f,height/900f);}
    private float lastX;
    private float lens(){return (.32f+.39f*open())*(1+.16f*Math.abs(lastX));}
    private int fx(double x){
        lastX=((float)x-width*.5f)/scale()/900f+.091f;
        return Math.round(800+900*lastX/lens());
    }
    private int fy(double y){
        float y0=((float)y-height*.5f)/scale()/900f+.064f+.004f*(float)Math.sin(time()*1.48f);
        return Math.round(450+900*y0/lens());
    }
    private int hit(int x,int y){
        if(x>1430&&x<1520&&y>40&&y<114)return 30;
        if(x>303&&x<561&&y>770&&y<855 && C.area!=null)return 31;
        if(Math.hypot(x-430,y-446)<308)return 32;
        if(x<X-10||x>R+10)return -1;
        if(y>=195&&y<251)return 0;
        if(y>=264&&y<=322)return x<X+161?1:x<X+322?2:x<X+483?16:17;
        if(y>=397&&y<=466)return 3+Math.max(0,Math.min(6,(x-X)/93));
        if(y>=543&&y<=602)return 10;
        if(y>=613&&y<=681)return x<X+172?11:12;
        if(y>=729&&y<=784)return 13+Math.max(0,Math.min(2,(x-X)/218));
        return -1;
    }
    private void slide(int x,int y) {
        int a=radius,b=seconds;
        if(drag==32)radius=Math.max(2,Math.min(48,(int)Math.round(Math.hypot(x-430,y-446)/6.35)));
        if(drag==0)radius=Math.max(2,Math.min(48,2+Math.round(46f*(x-X)/W)));
        if(drag==10)seconds=Math.max(1,Math.min(60,1+Math.round(59f*(x-X)/W)));
        if(a!=radius||b!=seconds)chime(.22f,1.15f+radius/80f+seconds/170f);
    }
    private void chime(float gain,float pitch){
        if(minecraft.player!=null)minecraft.player.playSound(SoundEvents.AMETHYST_BLOCK_HIT,gain,pitch);
    }
    public boolean mouseClicked(double mouseX,double mouseY,int button){
        if(button!=0)return false;
        int x=fx(mouseX),y=fy(mouseY),k=hit(x,y);
        if(k==-1)return false;
        chime(.46f,1.21f);
        if(k==0||k==10||k==32){drag=k;slide(x,y);return true;}
        if(k==30)onClose();
        else if(k==1)send("anchor "+radius);
        else if(k==2&&target!=null)send("anchor "+radius+" "+target.getX()+" "+target.getY()+" "+target.getZ());
        else if(k==16&&minecraft.level.dimension()==net.minecraft.world.level.Level.END)send("island");
        else if(k==17)send("global");
        else if(k==13)Replay.cycle();
        else if(k==15)ClientTime.effects=!ClientTime.effects;
        else if(k==11)speed=speed==8?1:speed*2;
        else if(C.area!=null){
            if(k==31)send("clear");
            else if(k>=3&&k<=9)send(k==3?"stop":k==6?"play":"speed "+rates[k-3]);
            else if(k==12&&ClientTime.frames>0)send("rewind "+seconds+" "+speed);
            else if(k==14)send("free "+(C.free==null));
        }
        return true;
    }
    public boolean mouseReleased(double x,double y,int button){drag=-1;return true;}
    public boolean mouseDragged(double x,double y,int button,double dx,double dy){
        if(drag<0)return false;
        slide(fx(x),fy(y));return true;
    }
    public boolean keyPressed(int key,int scan,int mods){
        if(ClientTime.PANEL.matches(key,scan)){onClose();return true;}
        if(key==GLFW.GLFW_KEY_LEFT||key==GLFW.GLFW_KEY_RIGHT){
            radius=Math.max(2,Math.min(Zone.MAX_RADIUS,radius+(key==GLFW.GLFW_KEY_LEFT?-1:1)));return true;
        }
        if(key==GLFW.GLFW_KEY_ENTER){send("anchor "+radius);return true;}
        return false;
    }
    public boolean mouseScrolled(double x,double y,double amount){
        int sign=(int)Math.signum(amount);
        if(fx(x)>X && fy(y)>=489)seconds=Math.max(1,Math.min(60,seconds+sign));
        else radius=Math.max(2,Math.min(48,radius+sign));
        return true;
    }
    private void section(int y,String num,String title,String en,String val){
        art.text(num,SERIF,21,X,y,GOLD,0);
        art.label(tr(title,en),26,X+48,y,WHITE);
        if(han)art.detail(en,X+198,y-1,GRAY);
        art.text(val,SERIF,35,R,y+1,PALE,1);
    }
    private void button(int id,int x,int y,int w,int h,String s,boolean active,boolean enabled){
        boolean hi=enabled&&hover==id;
        int col=!enabled?0x59707d:hi?PALE:active?GOLD:WHITE;
        int rim=!enabled?0x223342:hi?PALE:active?0xd7ad66:0x708998;
        art.rect(x,y,w,h,hi?0x98766543:active?0x99604a30:0x7014293a,0);
        art.rect(x,y,w,h,rim,hi?2:1.45f);
        if(active||hi){
            art.line(x+w*.35,y,x+w*.65,y,1.9f,col);
            art.diamond(x+w/2,y,5,4,col,true);
        }
        if(id==3){
            art.line(x+w/2-5,y+22,x+w/2-5,y+h-22,4,col);
            art.line(x+w/2+5,y+22,x+w/2+5,y+h-22,4,col);
        }else if(id>=4&&id<=9)art.text(s,SERIF,31,x+w/2,y+h/2+10,col,.5f);
        else if(id==12){
            int u=x+w/2-(han?86:98),v=y+h/2;
            for(int j=0;j<2;j++,u+=14){
                art.line(u+10,v-9,u,v,2.2f,col);art.line(u,v,u+10,v+9,2.2f,col);
            }
            art.center(s,25,x+w/2+17,v+9,col);
        }else art.center(s,han?21:18,x+w/2,y+h/2+7,col);
    }
    private void ruler(int y,int num,float f,int id,int col){
        int px=X+Math.round(f*W);
        art.line(X,y,R,y,1.3f,LINE);
        art.line(X,y,px,y,1.8f,col);
        for(int i=0;i<=num;i++){
            double u=X+i*(double)W/num;
            int tick=i%10==0?13:i%5==0?9:5;
            art.line(u,y+6,u,y+6+tick,1.25f,u<=px?col:0x506574);
        }
        boolean focus=hover==id||drag==id;
        art.diamond(px,y,10,15,col,true);art.diamond(px,y,focus?15:13,focus?23:20,col,false);
        art.diamond(px,y,5,8,0x182636,true);
    }
    private void refresh(){
        var a=art; a.start();
        int accent=C.area==null?ICE:ClientTime.color();
        a.emblem(105,81,26,GOLD);
        a.text("A E V U M",SERIF,39,164,93,PALE,0);
        a.line(383,63,383,98,1,LINE);
        a.text(tr("时  域","CHRONOS"),TITLE,31,411,92,WHITE,0);


        a.detail("ESC",1408,87,GRAY);
        a.circle(1480,81,23,hover==30?GOLD:LINE,1.4f);
        a.line(1473,74,1487,88,1.7f,hover==30?GOLD:WHITE);a.line(1487,74,1473,88,1.7f,hover==30?GOLD:WHITE);



        String status=C.area==null?tr("尚未选区","UNBOUND"):tr(ClientTime.name(),C.rate<0?"REWIND":C.rate==0?"HOLD":C.rate==1?"RECORD":"ACTIVE");
        a.text(status,FACE,22,430,126,accent,.5f);
        a.diamond(358,119,5,5,accent,true);a.diamond(501,119,5,5,accent,true);
        if(C.area!=null){
            String origin=C.area.center().toShortString();
            a.text(C.global()?(C.area.radius()==Sphere.ALL?"∞    /    ALL WORLDS":"∞    /    WORLD"):"X Y Z    /    "+origin+"     ·     R "+C.area.radius(),LITE,19,430,796,GRAY,.5f);
            a.center(tr("解除时域","Clear field"),20,430,843,hover==31?0xffbaa0:GOLD);
        }else a.center(tr("拖动天球调整半径","Drag the sphere to set radius"),22,430,808,GOLD);
        section(169,"01", "空间范围","S P A C E",radius+"  m");
        ruler(214,46,Math.min(1,(radius-2f)/46),0,GOLD);
        boolean end=minecraft.level.dimension()==net.minecraft.world.level.Level.END;
        button(1,X,264,150,54,tr("脚下","Here"),C.area==null,true);
        button(2,X+163,264,150,54,target!=null?tr("准星","Target"):tr("未瞄准","No target"),false,target!=null);
        button(16,X+326,264,150,54,tr("末地主岛","End island"),end&&C.area!=null&&C.area.radius()==Sphere.ISLAND&&C.area.center().equals(Sphere.PODIUM),end);
        button(17,X+489,264,152,54,tr("∞  全局","∞  World"),C.global(),true);
        section(378,"02","时间流速","T E M P O",C.area==null?"—":(C.rate==0?"0":String.format(Locale.ROOT,"%s",C.rate).replaceAll("[.]0$",""))+" ×");
        for(int i=0;i<7;i++)button(3+i,X+i*93,403,83,59,captions[i],C.area!=null&&C.rate==rates[i],C.area!=null);
        section(527,"03","时间倒流","R E W I N D",seconds+"  s");
        ruler(564,60,(seconds-1f)/59,10,ICE);
        button(11,X,615,155,63,tr("速度  ","Rate  ")+speed+"×",false,true);
        button(12,X+172,615,469,63,tr("开始倒流","Rewind"),true,C.area!=null&&ClientTime.frames>0);
        a.line(X,710,R,710,1,LINE);
        button(13,X,731,205,50,tr("视角   "+Replay.label(),new String[]{"Auto view","Live view","Film view"}[Replay.mode]),false,true);
        button(14,X+218,731,205,50,C.free==null?tr("自身   同步","In sync"):tr("自身   自由","Free move"),false,C.area!=null);
        button(15,X+436,731,205,50,ClientTime.effects?tr("光效   开","Effects on"):tr("光效   关","Effects off"),false,true);
        String foot=tr("可回溯   ","Available   ")+ClientTime.fmt(ClientTime.frames/20f)+" s";
        a.label(foot,21,X,838,ICE);
        String tip=hover==16?tr(end?"主岛 128 格 · 重置历史":"请前往末地","End only · R 128"):
            hover==17?tr("当前维度 · 重置历史","This world · Reset"):
            (hover==1||hover==2)&&C.area!=null?tr("重新选区会清空历史","New anchors reset history"):
            hover==12?tr("回溯结束时静止","Holds at the end"):hover==13?tr("实景保留当前视角","Live keeps your viewpoint"):
            hover==14?tr("自由视角仍回退物品","Items still rewind"):
            hover==15?tr("切换结界光效","Toggle lens effects"):tr("滚轮微调   ·   拖动刻度","Scroll or drag to adjust");
        a.text(tip,FACE,19,R,838,GRAY,1);
        a.upload();
    }
    public void render(GuiGraphics g,int mx,int my,float partial){
        resize();
        int x=fx(mx),y=fy(my);
        if(drag>=0)slide(x,y);
        var main=minecraft.getMainRenderTarget();
        if(blur!=null&&(blur.width!=main.width||blur.height!=main.height)){
            blur.destroyBuffers();blur=null;art.close();art=null;
        }
        if(art==null){
            art=new Engraving(1600,900);
            blur=new TextureTarget(main.width,main.height,false,Minecraft.ON_OSX);blur.setFilterMode(GL11.GL_LINEAR);stamp="";
        }
        long now=Util.getMillis();
        float dt=Math.min(1,(now-last)*.013f);last=now;
        float time=(now-birth)/1000f;
        yaw+=(Math.max(-1,Math.min(1,(x-800f)/800f))-yaw)*dt;
        pitch+=(Math.max(-1,Math.min(1,(450f-y)/450f))-pitch)*dt;
        aperture+=(Math.min(1,radius/48f)-aperture)*dt;timer+=(seconds/60f-timer)*dt;
        hover=hit(x,y);
        var key=hover+" "+drag+" "+radius+" "+seconds+" "+speed+" "+Replay.mode+" "+ClientTime.effects+
            " "+C.rate+" "+C.area+" "+C.free+" "+ClientTime.frames;
        if(!key.equals(stamp)){stamp=key;refresh();}
        g.flush();
        FieldRender.dial(blur,art.texture(),yaw,pitch,time,1-(float)Math.exp(-7*time),aperture,speed,timer);
    }
}
