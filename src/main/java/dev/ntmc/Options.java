package dev.ntmc;

import com.hbm.client.Keybinds;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import java.util.*;
import static dev.ntmc.Settings.*;

public final class Options extends Screen {
    private static Component tr(String key){return Component.translatable("ntmc."+key);}
    @SubscribeEvent public static void menu(ScreenEvent.Init.Post event){
        var mc=Minecraft.getInstance();
        var screen=event.getScreen();
        if(!(screen instanceof TitleScreen) && !(screen instanceof PauseScreen && mc.hasSingleplayerServer()))return;
        if(dev.ntmc.compat.Compatibility.enabled("keys") && !Convenience.flag("keys")){
            if(Keybinds.GUN_TERTIARY.isDefault() && Keybinds.GUN_SECONDARY.isDefault()){
                Keybinds.GUN_TERTIARY.setKey(InputConstants.Type.MOUSE.getOrCreate(1));
                Keybinds.GUN_SECONDARY.setKey(InputConstants.Type.MOUSE.getOrCreate(2));
                KeyMapping.resetMapping();
                mc.options.save();
            }
            Convenience.save("keys",true);
        }
        event.addListener(Button.builder(tr("title"),b->mc.setScreen(new Options(screen,"title",Features.on("aging")?Convenience.visit():0)))
            .bounds(screen.width-110,screen.height-38,104,20).build());
    }

    private final Screen parent;
    private final String page;
    private final int age;
    private final Map<Settings,Boolean> draft=new LinkedHashMap<>();
    private final Map<Settings,Boolean> initial=new LinkedHashMap<>();
    private final Map<Settings,Button> buttons=new LinkedHashMap<>();
    private final Map<String,Boolean> saved=Features.snapshot();
    private final Map<String,Boolean> choices=new LinkedHashMap<>(saved);
    private int section;
    private Button apply;
    private Component message;
    private static final ResourceLocation[] WALL=Arrays.stream(new String[]{"","_mossy","_cracked","_broken"})
        .map(s->ResourceLocation.fromNamespaceAndPath("hbm","textures/block/brick_concrete"+s+".png")).toArray(ResourceLocation[]::new);

    private Options(Screen parent,String page,int age){
        super(tr(page));
        this.parent=parent;
        this.page=page;
        this.age=age;
        if(page.equals("modes") || page.equals("mechanics"))for(var k:Settings.values())initial.put(k,k.read());
        draft.putAll(initial);
    }
    private Button button(Component title,int x,int y,int w,Button.OnPress action){
        return addRenderableWidget(Button.builder(title,action).bounds(x,y,w,20).build());
    }
    @Override protected void init(){
        int x=width/2,y=height/2;
        buttons.clear();
        if(page.equals("title")){
            boolean available=dev.ntmc.compat.Compatibility.enabled("settings");
            button(tr("modes"),x-94,y-64,188,b->minecraft.setScreen(new Options(this,"modes",age))).active=available;
            button(tr("mechanics"),x-94,y-43,188,b->minecraft.setScreen(new Options(this,"mechanics",age))).active=available;
            button(tr("addon"),x-94,y-22,188,b->minecraft.setScreen(new Options(this,"addon",age)));
            if(net.neoforged.fml.ModList.get().isLoaded("crafttweaker"))button(Component.literal("Рецепты машин NTM"),x-94,y-1,188,b->minecraft.setScreen(new RecipeEditor(this)));
            button(Component.literal("Жидкости NTM"),x-94,y+20,188,b->minecraft.setScreen(new FluidScreen(this)));
            var cinema=net.neoforged.fml.ModList.get().getModContainerById("ntmcinematic");
            cinema.ifPresent(mod->mod.getCustomExtension(net.neoforged.neoforge.client.gui.IConfigScreenFactory.class).ifPresent(factory->
                button(Component.literal("NTM Cinematic"),x-94,y+41,188,b->minecraft.setScreen(factory.createScreen(mod,this)))));
            button(Component.translatable("gui.back"),x-94,y+62,188,b->onClose());
            return;
        }
        if(page.equals("addon")){
            int pages=(Features.KEYS.size()+9)/10;
            button(Component.literal("<"),x-149,y-85,24,b->{section=(section+pages-1)%pages;rebuildWidgets();});
            button(Component.literal(">"),x+125,y-85,24,b->{section=(section+1)%pages;rebuildWidgets();});
            for(int i=0;i<10 && section*10+i<Features.KEYS.size();i++){
                String key=Features.KEYS.get(section*10+i);
                var label=tr("feature."+key);
                var btn=button(featureLabel(key),x-149+(i%2)*151,y-62+(i/2)*21,147,b->{
                    choices.put(key,!choices.get(key));
                    b.setMessage(featureLabel(key));
                    message=null;
                    apply.active=!saved.equals(choices);
                });
                btn.setTooltip(Tooltip.create(label.copy().append(" · "+key)));
            }
            button(Component.translatable("gui.back"),x-149,y+58,147,b->onClose());
            apply=button(tr("apply"),x+2,y+58,147,b->{
                if(Features.save(choices)){
                    saved.putAll(choices);
                    b.active=false;
                    message=tr("saved");
                }else message=tr("saveError");
            });
            apply.active=!saved.equals(choices);
            return;
        }
        int index=0;
        for(var k:page.equals("modes")? EnumSet.range(EXPENSIVE,LBSM):EnumSet.range(GRAVITY,RESERVE)){
            var btn=button(Component.empty(),x-149+151*(index%2),y-56+24*(index/2),147,b->toggle(k));
            if(k==RESERVE || k==M328 || k==FBL)btn.setTooltip(Tooltip.create(tr(k+".tip")));
            buttons.put(k,btn);
            index++;
        }
        apply=button(tr("apply"),x+2,y+56,147,b->commit());
        button(Component.translatable("gui.back"),x-149,y+56,147,b->onClose());
        refresh();
    }
    private Component featureLabel(String key){
        boolean on=choices.get(key);
        String text=tr("feature."+key).getString();
        if(font.width(text)>116)text=font.plainSubstrByWidth(text,105)+"…";
        return Component.literal(text+" ").append(Component.literal(on?"[+]":"[–]").withColor(on?0x99ff88:0xffbc88));
    }
    private void refresh(){
        buttons.forEach((k,b)->{
            boolean on=draft.get(k);
            var label=Component.empty().append(tr(k.name())).append(" ").append(
                Component.literal(k==RESERVE?(on?"1.0":"0.0"):(on?"[+]":"[–]")).withColor(on?0x99ff88:0xffbc88));
            b.setMessage(label);
        });
        apply.visible=!draft.equals(initial);
    }
    private void toggle(Settings k){
        var next=new EnumMap<>(draft);
        boolean enable=!draft.get(k);
        if(k==M328) for(var part:List.of(EXPENSIVE,RAMPANT,M528))next.put(part,enable);
        else next.put(k,enable);
        next.put(M328,next.get(EXPENSIVE)&&next.get(RAMPANT)&&next.get(M528));
        message=null;
        if(!draft.get(M328)&&next.get(M328)){
            minecraft.setScreen(new ConfirmScreen(yes->{
                if(yes){
                    draft.putAll(next);
                    var sound=SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("ntmconvenience","warning"));
                    if(Features.on("warningSound"))minecraft.getSoundManager().play(SimpleSoundInstance.forUI(sound,1f,0.6f));
                }
                minecraft.setScreen(this);
            },tr("warn"),tr(Features.on("warningSound")?"confirm":"quiet")));
        } else {draft.putAll(next);refresh();}
    }
    private void commit(){
        for(var k:Settings.values()) if(k!=M328 && draft.get(k)!=initial.get(k)) k.write(draft.get(k));
        initial.putAll(draft);
        if(Features.on("reload"))Convenience.save("reload",true);
        message=tr(!Features.on("reload")?"manual":minecraft.hasSingleplayerServer()?"resume":"queued");
        refresh();
    }
    @Override public void onClose(){minecraft.setScreen(parent);}
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float delta){
        var random=new Random(328);
        for(int y=0;y<height;y+=32)for(int x=0;x<width;x+=32){
            int wear=random.nextInt(100)+Math.min(age,100)*4;
            int tile=wear<68?0:wear<88?1:wear<97?2:3;
            g.blit(WALL[tile],x,y,32,32,0f,0f,16,16,16,16);
        }
        g.fillGradient(0,0,width,height,0x490e1015,0x97060809);
        int x=width/2,y=height/2,w=page.equals("title")?106:156;
        g.fill(x-w,y-92,x+w,y+86,0xdb161b1d);
        g.fill(x-w,y-92,x+w,y-90,0xffefa64d);
        if(page.equals("addon")){
            g.drawCenteredString(font,title.copy().append("  "+(section+1)+"/"+((Features.KEYS.size()+9)/10)),x,y-78,0xffefba);
            g.drawCenteredString(font,message==null?tr("restart"):message,x,y+45,0xbaffad);
            return;
        }
        g.drawCenteredString(font,title,x,y-78,0xffefba);
        if(message!=null)g.drawCenteredString(font,message,x,y+42,0xbaffad);
    }
}
