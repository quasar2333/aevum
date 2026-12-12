package dev.aevum;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.entity.*;
import net.minecraftforge.event.entity.item.ItemTossEvent;
import net.minecraftforge.event.entity.player.*;
import net.minecraftforge.event.level.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * A transaction that has exported state to the live world cannot be undone
 * unilaterally. Keep a graph of subjects PER tick. Propagation walks towards
 * the past only. An independent placement or entity remains reversible.
 */
public final class Boundary {
    record Edge(Object left,Object right) {}
    static final class Journal {
        final HashSet<Object> committed=new HashSet<>();
        final List<Edge> edges=new ArrayList<>();
        void connect(Object a,Object b){
            if(!a.equals(b))edges.add(new Edge(a,b));
        }
        void resolve(){
            if(committed.isEmpty() || edges.isEmpty())return;
            var links=new HashMap<Object,List<Object>>();
            for(Edge e:edges){
                links.computeIfAbsent(e.left,k->new ArrayList<>()).add(e.right);
                links.computeIfAbsent(e.right,k->new ArrayList<>()).add(e.left);
            }
            var todo=new ArrayDeque<>(committed);
            while(!todo.isEmpty()){
                var ns=links.get(todo.removeFirst());
                if(ns!=null)for(Object other:ns)if(committed.add(other))todo.addLast(other);
            }
        }
    }
    static void link(Zone z,Object a,Object b,boolean inA,boolean inB){
        if(z==null || z.restoring || z.history.isEmpty() || !inA&&!inB)return;
        Frame f=z.history.getLast();
        if(inA && inB) {
            if(f.fence.edges.size()>=32768) {z.cut();return;}
            f.fence.connect(a,b);f.bytes+=40;z.weight+=40;
        }else if(f.fence.committed.add(inA?a:b))z.boundaryCuts++;
    }
    public static void bond(Entity a,Entity b){
        Zone z=Zone.get(a.level());
        if(z!=null)link(z,a.getUUID(),b.getUUID(),z.area.contains(a),z.area.contains(b));
    }
    static void handle(Entity actor,BlockPos pos){
        if(actor==null)return;
        Zone z=Zone.get(actor.level());
        if(z!=null)link(z,actor.getUUID(),pos.immutable(),z.area.contains(actor),z.area.contains(pos));
    }
    // A menu may stay open while someone walks across the surface.
    static void menus(Zone z){
        for(ServerPlayer p:z.level.players()) {
            if(p.containerMenu==p.inventoryMenu)continue;
            var containers=new HashSet<BlockPos>();
            for(var slot:p.containerMenu.slots)if(slot.container instanceof BlockEntity be)
                containers.add(be.getBlockPos());
            for(var pos:containers)handle(p,pos);
        }
    }
    @SubscribeEvent public void xp(PlayerXpEvent.PickupXp e){
        var c=Clock.get(e.getEntity().level());
        if(c!=null&&c.locked()&&(c.area.contains(e.getOrb())||c.area.contains(e.getEntity()))){e.setCanceled(true);return;}
        bond(e.getEntity(),e.getOrb());
    }
    @SubscribeEvent public void take(EntityItemPickupEvent e){
        if(e.getEntity().level().isClientSide)return;
        var c=Clock.get(e.getItem().level());
        if(c!=null&&c.locked()&&(c.includes(e.getItem())||c.includes(e.getEntity()))) {e.setCanceled(true);return;}
        bond(e.getEntity(),e.getItem());
    }
    @SubscribeEvent public void toss(ItemTossEvent e){bond(e.getPlayer(),e.getEntity());}
    @SubscribeEvent public void broken(BlockEvent.BreakEvent e){handle(e.getPlayer(),e.getPos());}
    @SubscribeEvent public void placed(BlockEvent.EntityPlaceEvent e){handle(e.getEntity(),e.getPos());}
    @SubscribeEvent public void use(PlayerInteractEvent.RightClickBlock e){
        if(!e.getLevel().isClientSide)handle(e.getEntity(),e.getPos());
    }
    @SubscribeEvent public void trade(PlayerInteractEvent.EntityInteract e){
        if(!e.getLevel().isClientSide)bond(e.getEntity(),e.getTarget());
    }
    @SubscribeEvent public void unload(ChunkEvent.Unload event){
        if(event.getLevel() instanceof ServerLevel w && w.getServer().isSameThread()){
            var z=Zone.get(w);
            if(z!=null)z.departed(event.getChunk().getPos().toLong());
        }
    }
    @SubscribeEvent public void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        Zone z=Zone.get(w);
        Entity entity=e.getEntity();
        if(z==null||z.restoring||z.history.isEmpty())return;
        var why=entity.getRemovalReason();
        if(why==Entity.RemovalReason.CHANGED_DIMENSION || why==Entity.RemovalReason.UNLOADED_TO_CHUNK ||
           why==Entity.RemovalReason.UNLOADED_WITH_PLAYER || entity instanceof ServerPlayer)
            z.history.getLast().fence.committed.add(entity.getUUID());
    }
    @SuppressWarnings("removal")
    @SubscribeEvent public void impact(ProjectileImpactEvent e){
        var c=Clock.get(e.getProjectile().level());
        if(c==null || !c.locked())return;
        var from=e.getProjectile().position();var to=e.getRayTraceResult().getLocation();
        if(c.area.contains(to.x,to.y,to.z) || entry(c.area,from,to)!=null)e.setCanceled(true);
    }
    /** First intersection, including high-speed transit through both faces. */
    public static Vec3 entry(Sphere area,Vec3 from,Vec3 to){
        Vec3 line=to.subtract(from),d=from.subtract(area.origin());
        double a=line.lengthSqr(),b=d.dot(line),c=d.lengthSqr()-area.reach()*area.reach();
        if(c<=0 || a<1e-14 || b>=0)return null;
        double disc=b*b-a*c;
        if(disc<=0)return null;
        double t=(-b-Math.sqrt(disc))/a;
        if(t>1 || t<0)return null;
        return from.add(line.scale(Math.min(1,t+Math.min(Math.sqrt(disc)/a,.0001/Math.sqrt(a)))));
    }
    private static boolean protectedBody(Entity e){
        var w=e.level();
        if(w.isClientSide||!w.getServer().isSameThread())return false;
        var z=Zone.get(w);
        return z!=null&&!z.restoring&&z.clock.locked()&&z.clock.includes(e);
    }
    @SubscribeEvent public void healing(net.minecraftforge.event.entity.living.LivingHealEvent e){
        if(protectedBody(e.getEntity()))e.setCanceled(true);
    }
    @SubscribeEvent public void effect(net.minecraftforge.event.entity.living.MobEffectEvent.Applicable e){
        if(protectedBody(e.getEntity()))e.setResult(net.minecraftforge.eventbus.api.Event.Result.DENY);
    }
    @SubscribeEvent public void push(net.minecraftforge.event.entity.living.LivingKnockBackEvent e){
        if(protectedBody(e.getEntity()))e.setCanceled(true);
    }
    @SubscribeEvent public void ignition(ExplosionEvent.Start e){
        if(!(e.getLevel() instanceof ServerLevel level))return;
        Zone z=Zone.get(level);
        var pos=e.getExplosion().getPosition();
        if(z!=null&&z.clock.locked()&&z.clock.area.contains(pos.x,pos.y,pos.z))e.setCanceled(true);
    }
    @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    public void detonate(ExplosionEvent.Detonate e){
        var c=Clock.get(e.getLevel());
        if(c==null || !c.locked())return;
        // Filter before the loot and impulse stages. Refusing just the final
        // block write is too late to prevent drops.
        e.getAffectedBlocks().removeIf(c.area::contains);
        e.getAffectedEntities().removeIf(c::includes);
    }
    public static void crossing(Entity e,double x,double y,double z){
        Zone zone=Zone.get(e.level());
        if(zone==null||zone.restoring||zone.history.isEmpty()||!zone.level.getServer().isSameThread())return;
        if(zone.area.contains(e)!=zone.area.contains(x,y,z) &&
            zone.history.getLast().fence.committed.add(e.getUUID()))zone.boundaryCuts++;
    }
    static void created(Entity e){
        BlockPos p=ACTOR.get();
        if(p!=null)handle(e,p);
    }
    @SubscribeEvent public void piston(PistonEvent.Pre e) {
        if(!(e.getLevel() instanceof ServerLevel w))return;
        var z=Zone.get(w);
        if(z==null || z.restoring || (!z.area.global() && !e.getPos().closerThan(z.area.center(),z.area.radius()+17)))return;
        var touched=new HashSet<BlockPos>();
        touched.add(e.getPos());touched.add(e.getFaceOffsetPos());
        var helper=e.getStructureHelper();
        if(helper!=null){
            helper.resolve();
            for(var pos:helper.getToPush()){
                touched.add(pos);touched.add(pos.relative(helper.getPushDirection()));
            }
            touched.addAll(helper.getToDestroy());
        }
        boolean inside=touched.stream().anyMatch(z.area::contains);
        if(!inside)return;
        boolean mixed=touched.stream().anyMatch(p->!z.area.contains(p));
        if((z.clock.locked() || z.clock.steps==0) && touched.stream().anyMatch(z.clock.area::contains)) {
            e.setCanceled(true);z.deferred.add(e.getPos().immutable());
        } else if(mixed && !z.history.isEmpty()) {
            // A live transaction spanning the surface is committed as one unit.
            var f=z.history.getLast();
            for(var p:touched)if(z.area.contains(p)){
                f.fence.committed.add(p.immutable());
                z.inTransit.add(p.immutable());
            }
            z.boundaryCuts++;
        }
    }
    static void retry(Zone z) {
        if(z.deferred.isEmpty())return;
        var retry=List.copyOf(z.deferred);z.deferred.clear();
        for(var pos:retry)if(z.level.hasChunkAt(pos)){
            var state=z.level.getBlockState(pos);
            z.level.neighborChanged(pos,state.getBlock(),pos);
        }
    }
    private static final ThreadLocal<BlockPos> ACTOR=new ThreadLocal<>();
    public static void during(BlockPos actor,Runnable action){
        BlockPos before=ACTOR.get();ACTOR.set(actor);
        try{action.run();}finally{if(before==null)ACTOR.remove();else ACTOR.set(before);}
    }
    public static boolean hidden(Level w,BlockPos p){
        BlockPos origin=ACTOR.get();if(origin==null)return false;
        Zone z=Zone.get(w);
        return z!=null&&!z.restoring&&z.clock.locked()&&z.clock.area.contains(p)&&!z.clock.area.contains(origin);
    }
    public static void changed(Level w,BlockPos p){
        var origin=ACTOR.get();if(origin==null||origin.equals(p))return;
        var z=Zone.get(w);
        if(z!=null)link(z,origin.immutable(),p.immutable(),z.area.contains(origin),z.area.contains(p));
    }
}
