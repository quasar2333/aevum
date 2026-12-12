import java.util.*;
import java.util.zip.*;
import java.nio.file.*;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

/** Link each Mixin against the actual target and check all injection sites at build time.
 * SRG releases get resolved annotations, fields, and executable bytecode in one pass. */
class Link {
    final ZipFile game;
    final Names map;
    int verified,errors;
    String context;
    static List<AnnotationNode> list(List<AnnotationNode> items){return items==null?List.of():items;}
    static Object value(AnnotationNode a,String key){
        if(a.values!=null)for(int i=0;i<a.values.size();i+=2)if(a.values.get(i).equals(key))return a.values.get(i+1);
        return null;
    }
    static void put(AnnotationNode a,String key,Object v){a.values.set(a.values.indexOf(key)+1,v);}
    static ClassNode read(byte[] data){
        var c=new ClassNode();new ClassReader(data).accept(c,0);return c;
    }
    Link(Path dir)throws Exception{
        boolean srg=Files.exists(dir.resolve("named.jar"));
        var jar=dir.resolve(srg?"named.jar":"patched.jar");
        game=new ZipFile(jar.toFile());
        map=srg?new Names(dir,false):null;
        if(srg)map.index(jar);
    }
    void check(boolean ok,String what){
        if(!ok){errors++;System.out.println(context+" "+what);}
        else verified++;
    }
    Map<String,String> shadows=new HashMap<>();
    @SuppressWarnings("unchecked")
    byte[] inspect(byte[] input)throws Exception {
        var c=read(input);
        var mix=list(c.invisibleAnnotations).stream().filter(a->a.desc.endsWith("/Mixin;")).findFirst().orElse(null);
        if(mix==null||list(c.invisibleAnnotations).stream().anyMatch(a->a.desc.endsWith("/Pseudo;")))return map!=null?map.translate(input):input;
        var name=value(mix,"value") instanceof List<?> ts?((Type)ts.getFirst()).getInternalName():
            ((List<String>)value(mix,"targets")).getFirst().replace('.','/');
        context=c.name.substring(c.name.lastIndexOf('/')+1);
        var entry=game.getEntry(name+".class");
        if(entry==null){check(false,"missing "+name);return input;}
        var target=read(game.getInputStream(entry).readAllBytes());
        shadows.clear();
        for(var field:c.fields){
            for(var a:list(field.visibleAnnotations))if(a.desc.endsWith("/Shadow;")){
                check(target.fields.stream().anyMatch(f->field.name.equals(f.name)&&field.desc.equals(f.desc)),"field "+field.name+" "+field.desc);
                if(map!=null){
                    var rename=map.mapFieldName(name,field.name,field.desc);
                    shadows.put(field.name,rename);
                    field.name=rename;
                }
            }
        }
        for(var m:c.methods){
            if(map!=null&&list(m.visibleAnnotations).stream().anyMatch(a->a.desc.endsWith("/Shadow;"))){
                String rename=map.mapMethodName(name,m.name,m.desc);
                for(var other:c.methods)for(var op:other.instructions)if(op instanceof MethodInsnNode call&&call.owner.equals(c.name)&&call.name.equals(m.name)&&call.desc.equals(m.desc))call.name=rename;
                m.name=rename;
            }
            for(var op:m.instructions)if(op instanceof FieldInsnNode f&&f.owner.equals(c.name))f.name=shadows.getOrDefault(f.name,f.name);
            for(var a:list(m.visibleAnnotations)){
                if(a.desc.endsWith("/Accessor;")){
                    String key=(String)value(a,"value");
                    String type=m.desc.startsWith("()")?m.desc.substring(2):m.desc.substring(1,m.desc.indexOf(')'));
                    check(target.fields.stream().anyMatch(f->f.name.equals(key)&&f.desc.equals(type)),"access "+key+" "+type);
                    if(map!=null)put(a,"value",map.mapFieldName(name,key,type));
                }else if(a.desc.endsWith("/Invoker;")){
                    String key=(String)value(a,"value");
                    check(target.methods.stream().anyMatch(f->f.name.equals(key)&&f.desc.equals(m.desc)),"invoke "+key+" "+m.desc);
                    if(map!=null)put(a,"value",map.mapMethodName(name,key,m.desc));
                }else if(value(a,"method") instanceof List<?> selectors){
                    List<String> result=new ArrayList<>();
                    for(var sel:selectors){
                        String key=sel.toString();
                        var found=target.methods.stream().filter(f->f.name.equals(key)||(f.name+f.desc).equals(key)).toList();
                        check(!found.isEmpty(),m.name+" missing "+key);
                        for(var t:found){
                            if(a.desc.endsWith("/Inject;")){
                                String types=t.desc.substring(1,t.desc.indexOf(')'));
                                var ci="Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo"+(t.desc.endsWith(")V")?"":"Returnable")+";";
                                check(m.desc.equals("("+ci+")V")||m.desc.equals("("+types+ci+")V"),m.name+" signature "+key+t.desc);
                            }
                            var points=value(a,"at");
                            for(var point:points instanceof List<?> many?many:points==null?List.of():List.of(points)){
                                var at=(AnnotationNode)point;
                                if(!(value(at,"target") instanceof String call)||call.isEmpty())continue;
                                var calls=new ArrayList<String>();
                                String mapped=null;
                                for(var op:t.instructions)if(op instanceof MethodInsnNode site){
                                    String loc="L"+site.owner+";"+site.name+site.desc;
                                    if(loc.equals(call)){
                                        mapped=map==null?loc:"L"+site.owner+";"+map.mapMethodName(site.owner,site.name,site.desc)+site.desc;
                                    }else if(call.contains(";"+site.name+"("))calls.add(loc);
                                }
                                check(mapped!=null,m.name+" site "+key+" "+calls);
                                if(mapped!=null&&map!=null)put(at,"target",mapped);
                            }
                            if(map!=null)result.add(map.mapMethodName(name,t.name,t.desc)+t.desc);
                        }
                    }
                    if(map!=null)put(a,"method",result);
                }
            }
        }
        var w=new ClassWriter(0);
        c.accept(w);
        return map!=null?map.translate(w.toByteArray()):w.toByteArray();
    }
    public static void main(String[] args)throws Exception{
        int exit=0;
        for(String path:args){
            Path dir=Path.of(path),base=dir.resolve("bin");
            var l=new Link(dir);
            // Include overrides such as Item#appendHoverText and the hand renderer.
            if(l.map!=null)try(var s=Files.walk(base)){
                for(var p:s.filter(x->x.toString().endsWith(".class")).toList())
                    l.map.index(new ClassReader(Files.readAllBytes(p)));
            }
            System.out.println("target "+dir.getFileName());
            try(var s=Files.walk(base)){
                for(var p:s.filter(x->x.toString().endsWith(".class")).toList()){
                    var out=dir.resolve("linked").resolve(base.relativize(p));
                    Files.createDirectories(out.getParent());
                    Files.write(out,l.inspect(Files.readAllBytes(p)));
                }
            }
            l.game.close();
            System.out.println("verified "+l.verified+" failed "+l.errors);
            if(l.errors>0)exit=1;
        }
        System.exit(exit);
    }
}
