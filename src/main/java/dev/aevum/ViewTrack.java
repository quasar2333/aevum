package dev.aevum;

import java.util.NavigableMap;
import java.util.TreeMap;

/** A render timeline in client simulation units. Wall time includes swap waits,
 * shader compilation and video encoding, none of which measure displayed time. */
public final class ViewTrack {
    private double last,head;
    private boolean running;
    public void reset(){running=false;}
    public double reverse(double local,long server,double speed,double part){
        double goal=server+(1-part)*speed;
        if(!running){
            head=goal;
            running=true;
        }else{
            double step=Math.max(0,Math.min(3,local-last))*speed;
            // Slew smoothly for an early/late packet. Never run forward or run
            // more than one step ahead during a stall. Rebase on a long seek.
            double error=(head-step-goal)/speed;
            double adjusted=step*(1+Math.max(-.22,Math.min(.22,error*.16)));
            double next=Math.max(server-speed,head-adjusted);
            head=Math.min(head,Math.min(server+speed*3,next));
        }
        last=local;
        return head;
    }

    /** Mouse input can arrive on every render, or only at 20 Hz. Coalesce
     * identical exposures only for the angular interpolation. Each distinct
     * orientation remains a knot. Long holds and discontinuities are cuts. */
    public static final class Aim {
        private static final class Knot{
            final double start;
            double end;
            final float yaw,pitch;
            Knot(double time,float y,float p){start=end=time;yaw=y;pitch=p;}
            double left(){return Math.min(start+.5,(start+end)*.5);}
            double right(){return Math.max(end-.5,(start+end)*.5);}
        }
        private final NavigableMap<Double,Knot> keys=new TreeMap<>();
        public void clear(){keys.clear();}
        public void truncate(double t){
            keys.tailMap(t,false).clear();
            if(!keys.isEmpty()){
                Knot k=keys.lastEntry().getValue();
                k.end=Math.min(k.end,t);
            }
        }
        public void append(double t,float y,float p,double first){
            if(!keys.isEmpty()&&keys.lastKey()>=t)truncate(Math.nextDown(t));
            Knot last=keys.isEmpty()?null:keys.lastEntry().getValue();
            if(last!=null&&last.yaw==y&&last.pitch==p&&t-last.end<1.5)last.end=t;
            else keys.put(t,new Knot(t,y,p));
            while(keys.size()>1&&keys.firstEntry().getValue().end<first)keys.pollFirstEntry();
        }
        public record Angles(float yaw,float pitch){}
        public Angles sample(double t){
            var mid=keys.floorEntry(t);
            if(mid==null)return null;
            var k=mid.getValue();
            if(t>=k.left()&&t<=k.right())return new Angles(k.yaw,k.pitch);
            var lo=t<k.left()?keys.lowerEntry(mid.getKey()):mid;
            var hi=t<k.left()?mid:keys.higherEntry(mid.getKey());
            if(lo==null||hi==null)return new Angles(k.yaw,k.pitch);
            var a=lo.getValue();var b=hi.getValue();
            double width=b.left()-a.right();
            float yaw=(b.yaw-a.yaw)%360;
            if(yaw>=180)yaw-=360;
            if(yaw< -180)yaw+=360;
            if(width<=0||width>2.25||Math.abs(yaw)>45||Math.abs(b.pitch-a.pitch)>45)return null;
            float f=(float)Math.max(0,Math.min(1,(t-a.right())/width));
            return new Angles(a.yaw+f*yaw,a.pitch+f*(b.pitch-a.pitch));
        }
    }
}
