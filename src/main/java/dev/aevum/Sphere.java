package dev.aevum;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The two unbounded scopes are explicit. Never query the entity index with an infinite AABB. */
public record Sphere(BlockPos center,int radius,double reach) {
    public static final int WORLD=-1, ALL=-2, ISLAND=128;
    public static final BlockPos PODIUM=new BlockPos(0,80,0);
    public Sphere(BlockPos center,int radius){this(center,radius,radius<0?Double.POSITIVE_INFINITY:radius);}
    public boolean global(){return radius==WORLD || radius==ALL;}
    public boolean streaming(){return global()||radius>48;}
    public boolean coversFight(BlockPos origin){
        return global() || reach>=104+Math.sqrt(center.distSqr(origin.above(80)));
    }
    public boolean overlaps(int chunkX,int chunkZ){
        if(global())return true;
        int x=center.getX(),z=center.getZ();
        double dx=Math.max(0,Math.max(chunkX*16-x,x-chunkX*16-15));
        double dz=Math.max(0,Math.max(chunkZ*16-z,z-chunkZ*16-15));
        return dx*dx+dz*dz<=reach*reach;
    }
    public static double spread(double tick) {
        double f=Math.max(0,Math.min(1,tick/Clock.WAVE));
        return 1-Math.pow(1-f,1.65);
    }
    public Sphere at(int wave) {
        if(global()||wave<0||wave>=Clock.WAVE)return new Sphere(center,radius);
        double fraction=spread(wave);
        return new Sphere(center,radius,radius*fraction);
    }
    public boolean contains(double x,double y,double z){
        if(global())return true;
        double dx=x-center.getX()-.5,dy=y-center.getY()-.5,dz=z-center.getZ()-.5;
        return dx*dx+dy*dy+dz*dz<=reach*reach;
    }
    public boolean contains(BlockPos p){return global()||center.distSqr(p)<=reach*reach;}
    public boolean contains(Entity e){return contains(e.getX(),e.getY(),e.getZ());}
    public Vec3 origin(){return Vec3.atCenterOf(center);}
    public AABB box(){
        if(global())throw new IllegalStateException("Global scopes must iterate loaded entities");
        return new AABB(center).inflate(radius+1);
    }
}
