package dev.ntmc.compat;

import java.util.*;
import dev.ntmc.Features;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import org.spongepowered.asm.service.MixinService;
import org.spongepowered.asm.mixin.extensibility.*;

public final class Compatibility implements IMixinConfigPlugin {
    private static final Map<String,Boolean> results=new HashMap<>();
    private static final String BASE="dev/ntmc/";
    private final Map<String,ClassNode> classes=new HashMap<>();

    public static synchronized boolean enabled(String feature){
        if(!Features.on(feature) || feature.equals("preview") && !Features.on("routes"))return false;
        if(!results.containsKey(feature))results.put(feature,probe(feature));
        return results.get(feature);
    }

    private static boolean probe(String key){
            try {
                new Compatibility().check(key);
                org.apache.logging.log4j.LogManager.getLogger("NTMConvenience").info("[NTMC] API OK: "+key);
                return true;
            }catch(Exception | LinkageError e){
                org.apache.logging.log4j.LogManager.getLogger("NTMConvenience").warn("[NTMC] Disabled "+key+" for this launch: "+e);
                return false;
            }
    }

    private void check(String key) throws Exception {
        switch(key){
            case "routes" -> scan("Routes","NativePath","Mounts","Spans","Surface");
            case "wiring" -> hook("WiringAccess","items/tool/ItemWiring");
            case "anchors" -> hook("WrenchAccess","items/tool/ItemWrench");
            case "preview" -> {
                if(!enabled("routes"))throw new IllegalStateException("routes unavailable");
                scan("Projection");
                hook("PreviewMixin","client/render/ConveyorPreviewRenderer");
            }
            case "fluid" -> {
                scan("Storage");
                hook("StorageMixin","blockentity/machine/storage/BlockEntityBarrel");
                hook("StorageMixin","blockentity/machine/storage/BlockEntityMachineFluidTank");
            }
            case "radiation" -> hook("RadiationMixin","util/ContaminationUtil");
            case "damage" -> scan("PlayerStats");
            case "dye" -> scan("LineDye");
            case "keys" -> scan("Options");
            case "settings" -> scan("Settings");
            case "models" -> {
                scan("ConnectedFacade","Facade","PortOverlay");
                hook("PipeModelMixin","client/model/PaintableDuctModel$Baked");
                hook("TextureNeighboursMixin","backport/client/ct/CtBakedModel");
            }
            case "sorting" -> scan("StorageSort");
            case "terminal" -> {
                if(!enabled("sorting"))throw new IllegalStateException("sorting unavailable");
                hook("PneumoSortAccess","client/gui/ScreenPneumoStorageAccess");
                scan("mixin/SorterActionMixin");
            }
            default -> throw new IllegalArgumentException(key);
        }
    }

    private ClassNode read(String name) throws Exception {
        if(classes.containsKey(name))return classes.get(name);
        ClassNode node;
        if(name.startsWith("java/")){
            try(var in=ClassLoader.getPlatformClassLoader().getResourceAsStream(name+".class")){
                node=new ClassNode();
                new ClassReader(in).accept(node,ClassReader.SKIP_CODE|ClassReader.SKIP_DEBUG|ClassReader.SKIP_FRAMES);
            }
        }else if(name.startsWith(BASE) || name.startsWith("com/hbm/")){
            var mod=net.neoforged.fml.loading.LoadingModList.get().getModFileById(name.startsWith(BASE)?"ntmconvenience":"hbm");
            var file=mod.getFile().findResource(name+".class");
            if(!java.nio.file.Files.isRegularFile(file))throw new ClassNotFoundException(name);
            try(var in=java.nio.file.Files.newInputStream(file)){
                node=new ClassNode();
                new ClassReader(in).accept(node,ClassReader.SKIP_DEBUG|ClassReader.SKIP_FRAMES);
            }
        }else node=MixinService.getService().getBytecodeProvider().getClassNode(name.replace('/','.'));
        if(node==null)throw new ClassNotFoundException(name);
        classes.put(name,node);
        return node;
    }

    private void type(Type t) throws Exception {
        if(t.getSort()==Type.ARRAY)type(t.getElementType());
        if(t.getSort()==Type.OBJECT && t.getInternalName().startsWith("com/hbm/"))read(t.getInternalName());
        if(t.getSort()==Type.METHOD){
            type(t.getReturnType());
            for(Type arg:t.getArgumentTypes())type(arg);
        }
    }

    private boolean exists(String owner,String name,String desc,boolean stat,Set<String> visited) throws Exception {
        if(owner==null || !visited.add(owner))return false;
        ClassNode node=read(owner);
        if(desc.startsWith("(")){
            for(var m:node.methods)if(m.name.equals(name) && m.desc.equals(desc))return accessible(m.access,stat);
        }else{
            for(var f:node.fields)if(f.name.equals(name) && f.desc.equals(desc))return accessible(f.access,stat);
        }
        if(name.equals("<init>"))return false;
        for(String it:node.interfaces)if(exists(it,name,desc,stat,visited))return true;
        return exists(node.superName,name,desc,stat,visited);
    }

    private static boolean accessible(int access,boolean stat){
        return (access&Opcodes.ACC_PUBLIC)!=0 && ((access&Opcodes.ACC_STATIC)!=0)==stat;
    }

    private void member(String owner,String name,String desc,boolean stat) throws Exception {
        if(!owner.startsWith("com/hbm/"))return;
        type(Type.getType(desc));
        if(!exists(owner,name,desc,stat,new HashSet<>()))throw new NoSuchMethodException(owner+"."+name+desc);
    }

    private void scan(String... names) throws Exception {
        for(String name:names){
            var node=read(BASE+name);
            for(String it:node.interfaces)if(it.startsWith("com/hbm/")){
                var api=read(it);
                if((api.access&Opcodes.ACC_INTERFACE)==0)throw new IllegalStateException(it);
                for(var m:api.methods)if((m.access&Opcodes.ACC_ABSTRACT)!=0 && !exists(node.name,m.name,m.desc,false,new HashSet<>(Set.of(it))))
                    throw new NoSuchMethodException(it+"."+m.name+m.desc);
            }
            for(var f:node.fields)type(Type.getType(f.desc));
            for(var m:node.methods){
                type(Type.getMethodType(m.desc));
                for(var ins:m.instructions){
                    if(ins instanceof MethodInsnNode i)member(i.owner,i.name,i.desc,i.getOpcode()==Opcodes.INVOKESTATIC);
                    if(ins instanceof FieldInsnNode i)member(i.owner,i.name,i.desc,i.getOpcode()==Opcodes.GETSTATIC || i.getOpcode()==Opcodes.PUTSTATIC);
                    if(ins instanceof TypeInsnNode i)type(Type.getObjectType(i.desc));
                    if(ins instanceof InvokeDynamicInsnNode i)for(var arg:i.bsmArgs)
                        if(arg instanceof Handle h)member(h.getOwner(),h.getName(),h.getDesc(),h.getTag()==Opcodes.H_INVOKESTATIC);
                }
            }
        }
    }

    private static Object value(AnnotationNode a,String key){
        if(a.values!=null)for(int i=0;i<a.values.size();i+=2)if(a.values.get(i).equals(key))return a.values.get(i+1);
        return null;
    }
    private void hook(String mixin,String target) throws Exception {
        var node=read("com/hbm/"+target);
        scan("mixin/"+mixin);
        var patch=read(BASE+"mixin/"+mixin);
        for(var f:patch.fields)if(f.visibleAnnotations!=null && f.visibleAnnotations.stream().anyMatch(a->a.desc.endsWith("/Shadow;"))){
            if(node.fields.stream().noneMatch(t->t.name.equals(f.name) && t.desc.equals(f.desc) && ((t.access^f.access)&Opcodes.ACC_STATIC)==0))
                throw new NoSuchFieldException(target+"."+f.name);
        }
        for(var m:patch.methods)if(m.visibleAnnotations!=null)for(var a:m.visibleAnnotations){
            boolean invoker=a.desc.endsWith("/Invoker;");
            if(!invoker && !a.desc.endsWith("/Inject;") && !a.desc.endsWith("/Redirect;"))continue;
            String selector=invoker?value(a,"value")+m.desc:(String)((List<?>)value(a,"method")).getFirst();
            var methods=node.methods.stream().filter(t->(t.name+t.desc).equals(selector) || t.name.equals(selector))
                .filter(t->((t.access^m.access)&Opcodes.ACC_STATIC)==0 && (t.access&(Opcodes.ACC_ABSTRACT|Opcodes.ACC_NATIVE))==0).toList();
            if(methods.isEmpty())throw new NoSuchMethodException(target+"."+selector);
            if(a.desc.endsWith("/Redirect;")){
                String call=(String)value((AnnotationNode)value(a,"at"),"target");
                for(var t:methods){
                    boolean found=false;
                    for(var ins:t.instructions)if(ins instanceof MethodInsnNode i && call.equals("L"+i.owner+";"+i.name+i.desc))found=true;
                    if(!found)throw new NoSuchMethodException(target+"."+selector+" -> "+call);
                }
            }
        }
    }

    public boolean shouldApplyMixin(String target,String mixin){
        return switch(mixin.substring(mixin.lastIndexOf('.')+1)){
            case "WiringAccess" -> enabled("wiring");
            case "WrenchAccess" -> enabled("anchors");
            case "PreviewMixin" -> enabled("preview");
            case "StorageMixin" -> enabled("fluid");
            case "RadiationMixin" -> enabled("radiation");
            case "PipeModelMixin" -> (Features.on("facades") || Features.on("ports")) && enabled("models");
            case "TextureNeighboursMixin" -> Features.on("facades") && enabled("models");
            case "SorterContextMixin","SorterStackMixin","StorageSortMixin" -> Features.on("inventorysorter") && enabled("sorting");
            case "PneumoSortAccess" -> (installed("inventorysorter","inventorysorter") || installed("invtweaks","refoxed")) && enabled("terminal");
            case "SorterActionMixin" -> Features.on("inventorysorter") && enabled("terminal");
            case "RefoxedMixin","RefoxedClientMixin" -> Features.on("refoxed") && enabled("sorting");
            default -> true;
        };
    }
    private static boolean installed(String mod,String key){
        return Features.on(key) && net.neoforged.fml.loading.LoadingModList.get().getModFileById(mod)!=null;
    }
    public void onLoad(String pkg){}
    public String getRefMapperConfig(){return null;}
    public void acceptTargets(Set<String> mine,Set<String> others){}
    public List<String> getMixins(){return null;}
    public void preApply(String name,ClassNode node,String mixin,IMixinInfo info){}
    public void postApply(String name,ClassNode node,String mixin,IMixinInfo info){}
}
