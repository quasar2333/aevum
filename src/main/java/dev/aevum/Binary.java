package dev.aevum;

import java.io.*;
import java.util.Arrays;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;

/** Never retain a reference to a live capability. Only completed, detached
 * payloads are shared. The scratch stream is reset even on a failed save. */
final class Binary {
    private static final class Scratch extends ByteArrayOutputStream {
        final DataOutputStream out=new DataOutputStream(this);
        boolean busy;
        Scratch(){super(1024);}
        boolean matches(byte[] other){
            return other!=null&&count==other.length&&Arrays.equals(buf,0,count,other,0,count);
        }
        void release(){
            reset();busy=false;
            if(buf.length>65536)buf=new byte[1024];
        }
    }
    private static final ThreadLocal<Scratch> pool=ThreadLocal.withInitial(Scratch::new);
    static byte[] encode(CompoundTag tag){return encode(tag,null,true);}
    static byte[] share(CompoundTag tag,byte[] prior){return encode(tag,prior,true);}
    static boolean same(CompoundTag tag,byte[] expected){return encode(tag,expected,false)==expected;}
    private static byte[] encode(CompoundTag tag,byte[] prior,boolean copy) {
        var stream=pool.get();
        if(stream.busy)stream=new Scratch();
        stream.busy=true;
        try {
            NbtIo.write(tag,stream.out);
            return stream.matches(prior)?prior:copy?stream.toByteArray():null;
        } catch(IOException ex) { throw new UncheckedIOException(ex); }
        finally {stream.release();}
    }
    static CompoundTag decode(byte[] bytes) {
        try { return NbtIo.read(new DataInputStream(new ByteArrayInputStream(bytes))); }
        catch(IOException ex) { throw new UncheckedIOException(ex); }
    }
}
