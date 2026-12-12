package dev.aevum.client;

import dev.aevum.*;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector4f;

/** Use the shader of the original hand projector before the HUD is drawn. */
public final class Dial {
    private static int side;
    private static float equip;
    private static boolean captured;
    static boolean held(){return Hologram.held();}
    public static boolean toggle(){
        if(!held())return false;
        Hologram.toggle();return true;
    }
    public static boolean key(int key){
        var mc=Minecraft.getInstance();
        if(mc.player==null||mc.screen!=null)return false;
        if(Hologram.active!=null)return Hologram.active.keyPressed(key,0,0);
        var c=Clock.CLIENT;
        if(key==86)return toggle();
        if(key==66){ClientTime.command(c.area==null?"anchor 12":c.locked()?"play":"stop");return true;}
        if(key==78){ClientTime.command("rewind "+Hologram.seconds+" "+Hologram.speed);return true;}
        return false;
    }
    public static boolean button(int key,int action){
        var mc=Minecraft.getInstance();
        var panel=Hologram.active;
        if(panel==null){
            if(key!=1||action!=1||mc.screen!=null||mc.getOverlay()!=null||!mc.mouseHandler.isMouseGrabbed())return false;
            return toggle();
        }
        if(action==1){
            if(key==1)Hologram.hide();
            else panel.mouseClicked(MouseClock.x(),MouseClock.y(),key);
        }else if(action==0)panel.mouseReleased(0,0,key);
        return true;
    }
    public static boolean scroll(double dy){
        return Hologram.active!=null&&Hologram.active.mouseScrolled(MouseClock.x(),MouseClock.y(),dy);
    }
    public static boolean hand(ItemStack item,InteractionHand hand,float height){
        var p=Minecraft.getInstance().player;
        if(p==null||!item.is(Aevum.DIAL.get())||!Optics.available("hand"))return false;
        side=(hand==InteractionHand.MAIN_HAND)==(p.getMainArm()==HumanoidArm.RIGHT)?1:-1;
        equip=height;captured=true;
        return true;
    }
    public static void renderHand(){
        if(!captured)return;
        captured=false;
        var target=Optics.main();float f=Hologram.openAmount();
        float t=(System.nanoTime()%600000000000L)*1e-9f;
        float projection=.5f*target.height/(.9f*(float)Math.tan(Math.toRadians(35)));
        var c=Clock.CLIENT;
        Optics.project(null,new Vector4f(.5f+side*(.55f+.245f*f)*projection/target.width,
            .5f+(-.241f-.141f*f-.58f*equip+(float)Math.sin(t*1.7)*.010f)*projection/target.height,
            (.197f-.067f*f)*projection,1),new Vector4f(c.area==null?.3f:c.global()?1:Math.min(1,c.area.radius()/48f),1,.39f,c.rate),
            new Vector4f(.11f,.19f,t,1));
    }
    public static void finish(){
        var mc=Minecraft.getInstance();
        if(mc.level==null||mc.player==null)return;
        if(Hologram.active!=null){
            Hologram.active.render((int)MouseClock.x(),(int)MouseClock.y());
            if(!Optics.available("dial"))Hologram.hide();
        }else {
            if(held()&&Clock.CLIENT.area!=null&&mc.screen==null&&!mc.options.hideGui&&!mc.getDebugOverlay().showDebugScreen()&&!Replay.showing())
                Engraving.hud();
            Replay.render(mc.getDeltaTracker().getGameTimeDeltaPartialTick(false));
        }
    }
    private static class MouseClock {
        static double x(){return ((dev.aevum.mixin.client.MouseAccess)Minecraft.getInstance().mouseHandler).aevum$x();}
        static double y(){return ((dev.aevum.mixin.client.MouseAccess)Minecraft.getInstance().mouseHandler).aevum$y();}
    }
}
