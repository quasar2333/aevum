package dev.aevum.client;

import dev.aevum.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/** The projected controls leave the mouse free for the camera. */
public final class Dial {
    static boolean open;
    private static int row,scope=2,speed=3,look,seconds=1;
    private static final int[] sizes={4,8,12,24,48,96,128,256,512,-1,-2};
    private static final int[] times={1,5,10,20,30,60};
    private static final String[] rates={"0.0625","0.25","0.5","1","2","4","8"};
    private static final String[] styles={"full","shell","tint","none"};
    private static final String[] labels={"记录范围","流速","回溯","光效","观察者","解除结界"};
    static boolean held(){
        var p=Minecraft.getInstance().player;
        return p!=null&&(p.getMainHandItem().is(Aevum.DIAL.get())||p.getOffhandItem().is(Aevum.DIAL.get()));
    }
    private static void run(String command){
        var p=Minecraft.getInstance().player;
        if(p!=null)p.connection.sendCommand("aevum "+command);
    }
    public static boolean toggle(){
        if(!held())return false;
        open=!open;return true;
    }
    public static boolean key(int key){
        var mc=Minecraft.getInstance();
        if(mc.player==null||mc.screen!=null)return false;
        var c=Clock.CLIENT;
        if(key==86)return toggle();
        if(key==66){run(c.area==null?"anchor 12":c.locked()?"play":"stop");return true;}
        if(key==78){run("rewind "+times[seconds]+" 1");return true;}
        if(!open)return false;
        if(key==256){open=false;return true;}
        if(key==265||key==264){row=Math.floorMod(row+(key==265?-1:1),labels.length);return true;}
        if(key==263||key==262){
            int d=key==263?-1:1;
            switch(row){
                case 0 -> scope=Math.floorMod(scope+d,sizes.length);
                case 1 -> speed=Math.floorMod(speed+d,rates.length);
                case 2 -> seconds=Math.floorMod(seconds+d,times.length);
                case 3 -> look=Math.floorMod(look+d,styles.length);
            }
            return true;
        }
        if(key!=257&&key!=335)return false;
        switch(row){
            case 0 -> run(sizes[scope]<0?(sizes[scope]==-1?"world ":"all ")+styles[look]:"field "+styles[look]+" "+sizes[scope]);
            case 1 -> run("speed "+rates[speed]);
            case 2 -> run("rewind "+times[seconds]+" 1");
            case 3 -> run("effects "+styles[look]);
            case 4 -> run(c.observer(mc.player)?"free false":"free true");
            case 5 -> {run("clear");open=false;}
        }
        return true;
    }
    public static void draw(GuiGraphics g){
        var mc=Minecraft.getInstance();
        if(mc.player==null||mc.options.hideGui)return;
        float part=mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        FieldMotion.sample(part);
        if(!held())return;
        var c=Clock.CLIENT;
        int tone=c.rate<0?0xffceabff:c.rate==0?0xffffdf8e:0xff87f4ee;
        int w=g.guiWidth(),h=g.guiHeight();
        int left=Math.max(3,w-142),top=Math.max(4,(h-137)/2);
        if(!open){
            if(c.area!=null)g.drawString(mc.font,"◷  "+c.rate+"×    "+(ClientTime.history/20f)+" s",8,h-20,tone,true);
            return;
        }
        String[] values={sizes[scope]>0?sizes[scope]+" m":sizes[scope]==-1?"本维度":"全部维度",
            rates[speed]+"×",times[seconds]+" s",styles[look],c.observer(mc.player)?"自由":"跟随","×"};
        int r=left+134;
        g.fill(left+2,top+2,r-2,top+132,0xc0081323);
        g.fill(left,top+4,r,top+130,0x50132944);
        g.fill(left+6,top+1,r-6,top+2,tone);
        g.drawString(mc.font,"A E V U M",left+10,top+8,0xffeefaff,true);
        g.drawString(mc.font,c.area==null?"待机":c.rate+"×",r-35,top+8,tone,true);
        for(int i=0;i<labels.length;i++){
            int y=top+25+i*15;
            if(row==i){
                g.fill(left+5,y-3,r-5,y+10,0x3432a9cc);
                g.fill(left+5,y-3,left+7,y+10,tone);
            }
            g.drawString(mc.font,labels[i],left+11,y,i==row?tone:0xffcee0ec,false);
            g.drawString(mc.font,values[i],r-12-mc.font.width(values[i]),y,0xffffffff,false);
        }
        g.drawString(mc.font,"↑↓ 选择  ←→ 调整  ↵ 确认",left+9,top+118,0xffb9d2df,false);
    }
}
