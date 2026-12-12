import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import net.minecraftforge.srgutils.IMappingFile;
import org.objectweb.asm.*;
import org.objectweb.asm.commons.*;
import org.objectweb.asm.tree.*;

/** Forge 48 and 49 run in the SRG namespace. Later builds run with official names. */
class Names extends Remapper {
    final Map<String,List<String>> parents=new HashMap<>();
    final IMappingFile mappings;
    Names(Path dir,boolean toDev) throws IOException {
        var official=IMappingFile.load(dir.resolve("official.txt").toFile());
        var srg=IMappingFile.load(dir.resolve("merged.tsrg").toFile());
        mappings=toDev?srg.reverse().chain(official.reverse()):official.chain(srg);
    }
    void index(ClassReader r){
        var l=new ArrayList<>(List.of(r.getInterfaces()));
        if(r.getSuperName()!=null)l.add(0,r.getSuperName());
        parents.put(r.getClassName(),l);
    }
    void index(Path file) throws IOException {
        try(var z=new ZipFile(file.toFile())){
            for(var e:Collections.list(z.entries()))if(e.getName().endsWith(".class")){
                index(new ClassReader(z.getInputStream(e)));
            }
        }
    }
    String member(String owner,String name,String desc,boolean method){
        var type=mappings.getClass(owner);
        if(type!=null){
            var n=method?type.remapMethod(name,desc):type.remapField(name);
            if(!n.equals(name))return n;
        }
        for(var p:parents.getOrDefault(owner,List.of())){
            var n=member(p,name,desc,method);
            if(!n.equals(name))return n;
        }
        return name;
    }
    @Override public String mapFieldName(String owner,String name,String desc){return member(owner,name,desc,false);}
    @Override public String mapMethodName(String owner,String name,String desc){return member(owner,name,desc,true);}
    byte[] translate(byte[] bytes){
        var w=new ClassWriter(0);
        new ClassReader(bytes).accept(new ClassRemapper(w,this),0);
        return w.toByteArray();
    }
    public static void main(String[] args) throws Exception {
        Path dir=Path.of(args[0]),mc=dir.resolve("patched.jar");
        var map=new Names(dir,true);
        map.index(mc);
        try(var z=new ZipFile(mc.toFile());var out=new ZipOutputStream(Files.newOutputStream(dir.resolve("named.jar")))){
            out.setLevel(1);
            for(var e:Collections.list(z.entries()))if(e.getName().endsWith(".class")){
                out.putNextEntry(new ZipEntry(e.getName()));
                out.write(map.translate(z.getInputStream(e).readAllBytes()));
                out.closeEntry();
            }
        }
    }
}
