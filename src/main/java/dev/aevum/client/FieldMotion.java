package dev.aevum.client;

import dev.aevum.*;
import net.minecraft.client.Minecraft;
import org.joml.FrustumIntersection;
import org.joml.Matrix4f;

/** A shell has a lifetime independent of the time rate. Only reach() and
 * the colour front track propagation. A departing shell carries no clock,
 * entities, scene textures or simulation authority. */
final class FieldMotion {
    private static final FrustumIntersection planes=new FrustumIntersection();
    private static long ticks;
    private static double birth,front,display,transition,end;
    private static float old=1,shown,closingRate,closingAge;
    private static boolean visible=true;
    private static int marker=-1;
    private static Sphere departing;
    static void tick(){ticks++;}
    static void sample(float partial){
        if(Minecraft.getInstance().isPaused())return;
        display=Math.max(display,ticks+(double)partial);
        if(departing!=null&&display-end>=18){departing=null;FieldRender.expired();}
    }
    static void clear(){departing=null;visible=true;marker=-1;}
    static void retire(Sphere sphere,float rate){
        if(sphere==null)return;
        // Read age before entering the retiring state. Otherwise the first
        // departing frame reads its own uninitialized age and loses the shell.
        closingAge=age();closingRate=rate;end=display;
        departing=sphere;
    }
    static Sphere shell(){return Clock.CLIENT.area==null?departing:Clock.CLIENT.area;}
    static boolean retiring(){return departing!=null;}
    static float mode(){return retiring()?closingRate:Clock.CLIENT.rate;}
    static float opacity(){
        if(!retiring())return 1f;
        float f=(float)Math.max(0,Math.min(1,(display-end)/18.));
        return 1-f*f*(3-2*f);
    }
    static void change(boolean fresh,float from,float to,int wave){
        departing=null;
        old=fresh?to:from;
        if(fresh)birth=display;
        transition=display;
        front=display-Math.max(0,wave);
        marker=-1;shown=0;
    }
    static void view(Matrix4f pv){
        var c=Clock.CLIENT;
        var s=shell();
        visible=true;
        if(s==null||s.global())return;
        var v=s.origin().subtract(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition());
        if(v.lengthSqr()>(s.radius()+4.)*(s.radius()+4.)){
            planes.set(pv);
            visible=planes.testSphere((float)v.x,(float)v.y,(float)v.z,s.radius()+4);
        }
        if(!retiring()&&c.rate==0&&c.wave>=0){
            if(marker>c.wave||marker<0&&c.wave==0){front=display;shown=0;}
            marker=c.wave;
            double w=Math.min(c.wave+1,Math.max(c.wave-1,display-front));
            if(c.wave>=Clock.WAVE)w=Clock.WAVE;
            shown=Math.max(shown,(float)(s.radius()*Sphere.spread(w)));
        }
    }
    static float radius(Clock c,long now){
        if(c.global())return 65536;
        if(c.rate!=0||c.wave<0||marker<0)return (float)c.area.reach();
        return shown;
    }
    static float age(){return retiring()?closingAge:(float)Math.max(0,Math.min(30,(display-birth)*.05));}
    static float elapsed(){return (float)Math.min(10,(display-transition)*.05);}
    static float previous(){return old;}
    static float pulse(){return (float)((display-birth)*.05);}
    static boolean visible(){return visible;}
}
