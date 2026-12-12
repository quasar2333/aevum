package dev.aevum;

import dev.aevum.api.Visuals;

import dev.aevum.mixin.LevelAccess;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.block.entity.TickingBlockEntity;

/** Owned exclusively by the server thread. No ticking or chunk loading off-thread. */
public final class Zone {
    private static final Map<Level,Zone> ACTIVE=new java.util.concurrent.ConcurrentHashMap<>();
    public static final int MAX_FRAMES=1200, MAX_RADIUS=512;
    private final long MAX_BYTES;
    public boolean globalHold(){return area.global()&&(clock.locked()||clock.steps==0);}
    public List<Zone> group(){
        if(area.radius()!=Sphere.ALL)return List.of(this);
        return ACTIVE.values().stream().filter(z->z.level.getServer()==level.getServer()&&z.area.radius()==Sphere.ALL).toList();
    }
    public int available(){return area.radius()==Sphere.ALL?group().stream().mapToInt(Zone::frames).min().orElse(0):frames();}
    public boolean fightCovered(){return level.getDragonFight()!=null&&clock.area.coversFight(((FightTrack)level.getDragonFight()).aevum$origin());}
    public void departed(long chunk){
        if(!area.streaming()||history.isEmpty()||restoring)return;
        history.getLast().left.add(chunk);
    }
    public final ServerLevel level;
    public final Sphere area;
    public final Clock clock=new Clock();
    public final UUID owner;
    final ArrayDeque<Frame> history=new ArrayDeque<>();
    final Set<BlockPos> inTransit=new HashSet<>();
    public final Set<BlockPos> deferred=new HashSet<>();
    final List<LevelChunk> chunks=new ArrayList<>();
    long weight;
    int remaining;
    public int remainingTicks(){return remaining;}
    private Visuals visuals=Visuals.FULL;
    public Visuals visuals(){return visuals;}
    public void visuals(Visuals value){
        visuals=Objects.requireNonNull(value);
        sync();
    }
    public void pause(boolean wave){
        if(wave)spread();
        else {setRate(0);Network.poses(this);}
    }
    int boundaryCuts;
    boolean restoring;
    private boolean runningExtra;
    public static Zone get(Level w){return ACTIVE.get(w);}
    public static boolean restoring(Level w){var z=get(w);return z!=null && z.restoring;}
    public boolean extra(){return runningExtra;}
    public int frames(){return history.size();}
    public static Zone open(ServerLevel w,Sphere area,UUID owner) {
        return open(w,area,owner,Visuals.FULL);
    }
    public static Zone open(ServerLevel w,Sphere area,UUID owner,Visuals visuals) {
        return open(w,area,owner,visuals,false);
    }
    public static Zone open(ServerLevel w,Sphere area,UUID owner,Visuals visuals,boolean frozen) {
        if(!area.global() && (area.radius()<2 || area.radius()>MAX_RADIUS || w.isOutsideBuildHeight(area.center()))) return null;
        Zone z=new Zone(w,area,owner);
        z.visuals=Objects.requireNonNull(visuals);
        if(!z.loaded()) return null;
        var old=get(w);
        if(old!=null&&old.area.radius()==Sphere.ALL && area.radius()!=Sphere.ALL)clear(w);
        else if(old!=null){ACTIVE.remove(w);Boundary.retry(old);}
        ACTIVE.put(w,z);
        if(frozen)z.pause(false);
        else z.sync();
        return z;
    }
    private Zone(ServerLevel w, Sphere area, UUID owner) {
        level=w; this.area=area; this.owner=owner;
        MAX_BYTES=(area.streaming()?256L:96L)*1024*1024;
        clock.area=area;
        clock.ticks=Agenda.now(w);
    }
    public static void clear(Level w) {
        Zone active=get(w);
        if(active!=null)for(Zone z:active.group()){
            ACTIVE.remove(z.level);Boundary.retry(z);Network.clear(z.level);
        }
    }
    public static void forget(Level w){ ACTIVE.remove(w); }
    private boolean loaded() {
        chunks.clear();
        if(area.streaming()){
            for(var holder:((dev.aevum.mixin.ChunkMapAccess)level.getChunkSource().chunkMap).aevum$holders()){
                var pos=holder.getPos();
                if(!area.overlaps(pos.x,pos.z))continue;
                LevelChunk c=holder.getFullChunk();
                if(c!=null)chunks.add(c);
            }
            return true;
        }
        int x=area.center().getX(),z=area.center().getZ(),r=area.radius();
        for(int i=(x-r)>>4;i<=(x+r)>>4;i++) for(int j=(z-r)>>4;j<=(z+r)>>4;j++){
            int dx=Math.max(0,Math.max(i*16-x,x-i*16-15)), dz=Math.max(0,Math.max(j*16-z,z-j*16-15));
            if(dx*dx+dz*dz>r*r) continue;
            var c=level.getChunkSource().getChunkNow(i,j);
            if(c==null) return false;
            chunks.add(c);
        }
        return true;
    }
    public void spread(){
        if(clock.locked()||area.global()){setRate(0);Network.poses(this);return;}
        remaining=0;clock.rate=0;clock.steps=0;clock.remainder=0;
        clock.wave=0;clock.area=area.at(0);sync();
    }
    public void setRate(float rate) {
        if(!Float.isFinite(rate)||rate<0||rate>8) throw new IllegalArgumentException();
        remaining=0;clock.area=area;clock.wave=-1;
        clock.rate=rate; clock.remainder=0; clock.steps=rate>=1?1:0;
        sync();
    }
    public int rewind(int count,int speed) {
        if(history.isEmpty()) return 0;
        clock.area=area;clock.wave=-1;
        remaining=Math.min(history.size(),Math.max(1,count));
        clock.rate=-Math.min(8,Math.max(1,speed)); clock.steps=0; clock.remainder=0;
        sync();
        return remaining;
    }
    public void sync(){Network.sync(this);}
    public void hint(String msg){
        if(owner==null) return;
        var p=level.getServer().getPlayerList().getPlayer(owner);
        if(p!=null) p.displayClientMessage(Component.literal("§b时域 §7· §f"+msg),true);
    }
    public void changed(BlockPos pos,BlockState before) {
        if(restoring||history.isEmpty()||!area.contains(pos)) return;
        Frame f=history.getLast();
        if(f.undo.putIfAbsent(pos.immutable(),before)==null) { f.bytes+=96; weight+=96; }
        if(weight>MAX_BYTES+8*1024*1024L) trim();
    }
    public void born(Entity e) {
        if(!restoring && !history.isEmpty() && !(e instanceof ServerPlayer))Boundary.created(e);
        if(!restoring && !history.isEmpty() && area.contains(e) && !(e instanceof ServerPlayer))
        {
            Frame f=history.getLast();
            f.born.add(e.getUUID());
            if(e instanceof net.minecraft.world.entity.item.ItemEntity item) {
                if(f.undo.containsKey(e.blockPosition()))Boundary.handle(e,e.blockPosition());
                if(item.getOwner()!=null)Boundary.bond(e,item.getOwner());
            }
        }
    }
    private void trim() {
        while(!history.isEmpty() && (history.size()>MAX_FRAMES || weight>MAX_BYTES))
            weight-=history.removeFirst().release();
    }
    void cut(){
        history.clear(); weight=0; boundaryCuts++;
    }
    private void record() {
        if(!history.isEmpty()) {history.getLast().contacts(this);Boundary.menus(this);}
        Frame f=new Frame(this);
        if(f.bytes>MAX_BYTES){f.release();throw new IllegalStateException("单帧超出历史内存上限");}
        // Mechanical transfers can spend several ticks in an intermediate
        // moving block state. Keep the entire operation on the same side.
        inTransit.removeIf(p->!level.getBlockState(p).is(net.minecraft.world.level.block.Blocks.MOVING_PISTON));
        f.fence.committed.addAll(inTransit);
        history.addLast(f); weight+=f.bytes; trim();
    }
    private void reverse() {
        restoring=true;
        try {
            for(int i=0;i< -(int)clock.rate && remaining>0 && !history.isEmpty();i++){
                Frame f=history.getLast();
                f.contacts(this);
                history.removeLast(); weight-=f.release();
                f.restore(this);
                if(!history.isEmpty()){
                    history.getLast().fence.committed.addAll(f.fence.committed);
                    history.getLast().left.addAll(f.left);
                }
                remaining--;
            }
        } finally {restoring=false;}
        Network.poses(this);
        if(remaining==0||history.isEmpty()) setRate(0);
    }
    public void begin(){
        if(!loaded()) {
            hint("区域内有区块卸载，时域已安全解除");
            clear(level);
            return;
        }
        if(clock.spreading()){
            Sphere prior=clock.area;
            clock.area=area.at(++clock.wave);
            record();
            clock.ticks++;
            Agenda.postpone(this);
            sync();
            Network.arrived(this,prior);
            return;
        }
        int n=clock.advance();
        if(clock.reversing()) reverse();
        if(n==0) {
            Agenda.postpone(this);
        } else {
            for(int i=0;i<n;i++) {
                record();
                Boundary.retry(this);
                clock.ticks++;
                if(i+1<n) extraStep();
            }
        }
        if(clock.reversing() || level.getServer().getTickCount()%5==0) sync();
    }
    // Each accelerated substep is interleaved, so a hopper can move output
    // from a furnace between two ticks, and chained scheduled ticks can fire.
    private void extraStep(){
        runningExtra=true;
        try {
            Agenda.extra(this);
            if(fightCovered())level.getDragonFight().tick();
            randomSamples();
            Agenda.events(this);
            for(Entity e:Frame.members(this)) {
                if(e.isRemoved() || e.isPassenger() || !clock.includes(e) ||
                    !level.shouldTickBlocksAt(e.blockPosition())) continue;
                level.guardEntityTick(level::tickNonPassenger,e);
                if(e instanceof ServerPlayer p && !p.isRemoved()) p.doTick();
            }
            var tickers=List.copyOf(((LevelAccess)level).aevum$tickers());
            for(TickingBlockEntity t:tickers)
                if(!t.isRemoved() && area.contains(t.getPos()) && level.shouldTickBlocksAt(t.getPos()))
                    Boundary.during(t.getPos(),()->local(t::tick));
        } finally {runningExtra=false;}
    }
    private void randomSamples(){
        int count=level.getGameRules().getInt(GameRules.RULE_RANDOMTICKING);
        if(count<=0) return;
        for(LevelChunk c:chunks) {
            if(!level.shouldTickBlocksAt(c.getPos().toLong())) continue;
            int minX=c.getPos().getMinBlockX(),minZ=c.getPos().getMinBlockZ();
            var sections=c.getSections();
            for(int i=0;i<sections.length;i++){
                int y=c.getSectionYFromSectionIndex(i)<<4;
                if(!area.global()&&(y>area.center().getY()+area.radius() || y+15<area.center().getY()-area.radius())
                    || !sections[i].isRandomlyTicking()) continue;
                for(int j=0;j<count;j++){
                    BlockPos p=level.getBlockRandomPos(minX,y,minZ,15);
                    if(!area.contains(p)) continue;
                    var st=level.getBlockState(p);
                    if(st.isRandomlyTicking()) st.randomTick(level,p,level.random);
                    var fs=st.getFluidState();
                    if(fs.isRandomlyTicking()) fs.randomTick(level,p,level.random);
                }
            }
        }
    }
    private static final ThreadLocal<Zone> LOCAL=new ThreadLocal<>();
    public void local(Runnable action) {
        Zone previous=LOCAL.get(); LOCAL.set(this);
        try { action.run(); } finally { if(previous==null) LOCAL.remove(); else LOCAL.set(previous); }
    }
    public static Zone localClock(){ return LOCAL.get(); }
}
