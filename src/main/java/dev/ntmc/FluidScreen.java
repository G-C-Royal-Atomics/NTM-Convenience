package dev.ntmc;

import com.hbm.inventory.fluid.EnumSymbol;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.io.IOException;
import java.util.*;

final class FluidScreen extends Screen {
    private final Screen parent;
    private final List<CustomFluids.Entry> entries=new ArrayList<>(CustomFluids.read());
    private int page,selected=-1;
    private String id="",name="",rgb="39B9D4",temp="20",notice="";
    private FluidTraits traits=FluidTraits.DEFAULT;
    private EnumSymbol symbol=EnumSymbol.NONE;
    private final int[] ratings=new int[3];
    private static final String[] LABELS={"Здоровье","Горючесть","Реакция"};
    private static final String[] SIGNS={"Нет","Беречь от воды","Радиация","Кислота","Антиматерия","Криогенная","Окислитель","Удушающая"};
    FluidScreen(Screen parent){super(Component.literal("Жидкости NTM"));this.parent=parent;}
    public void onClose(){minecraft.setScreen(parent);}
    private Button button(String text,int x,int y,int w,Runnable action){
        return addRenderableWidget(Button.builder(Component.literal(text),b->action.run()).bounds(x,y,w,18).build());
    }
    private EditBox field(int x,int y,int w,String label,String value,int max,java.util.function.Consumer<String> set){
        var box=addRenderableWidget(new EditBox(font,x,y,w,16,Component.literal(label)));
        box.setMaxLength(max);box.setValue(value);box.setResponder(s->{notice="";set.accept(s);});
        return box;
    }
    private void open(int index){
        selected=index;
        var e=index<0?new CustomFluids.Entry("new","New",0x39b9d4,20,0,0,0,EnumSymbol.NONE):entries.get(index);
        id=index<0?"":e.id();name=index<0?"":e.name();rgb=String.format("%06X",e.color());temp=""+e.temperature();
        traits=e.traits();symbol=e.symbol();ratings[0]=e.poison();ratings[1]=e.fire();ratings[2]=e.reaction();
        notice="";rebuildWidgets();
    }
    protected void init(){
        int x=width/2,y=height/2;
        button("+ Создать",x-148,y-86,96,()->open(-1));
        for(int i=page*6;i<Math.min(page*6+6,entries.size());i++){
            int idx=i;
            var e=entries.get(i);
            var b=button(font.plainSubstrByWidth(e.name(),80),x-138,y-65+20*(i%6),86,()->open(idx));
            b.setTooltip(Tooltip.create(Component.literal("ntmconvenience:"+e.path())));
        }
        button("<",x-148,y+56,25,()->{page--;rebuildWidgets();}).active=page>0;
        button(">",x-77,y+56,25,()->{page++;rebuildWidgets();}).active=page*6+6<entries.size();
        field(x-41,y-74,184,"ID",id,32,s->id=s).setEditable(selected<0);
        field(x-41,y-44,184,"Название",name,48,s->name=s);
        field(x-41,y-14,66,"RGB",rgb,6,s->rgb=s);
        field(x+58,y-14,85,"Температура",temp,7,s->temp=s);
        button("Знак: "+SIGNS[symbol.ordinal()],x-43,y+7,188,()->{
            symbol=EnumSymbol.values()[(symbol.ordinal()+1)%EnumSymbol.values().length];rebuildWidgets();
        });
        for(int i=0;i<3;i++){
            int k=i;
            button(""+ratings[i],x-43+i*64,y+40,60,()->{ratings[k]=(ratings[k]+1)%5;rebuildWidgets();});
        }
        button("Физика и загрязнение",x-43,y+60,188,()->minecraft.setScreen(new FluidAdvanced(this,traits,t->{
            traits=t;notice="Параметры приняты. Нажмите «Сохранить»";
        })));
        button("Назад",x-148,y+87,96,this::onClose);
        boolean ct=net.neoforged.fml.ModList.get().isLoaded("crafttweaker");
        button("Сохранить",x-43,y+87,ct?92:188,this::save);
        if(ct){
            var copy=button("Копировать ZS",x+53,y+87,92,()->{
                var entry=entries.get(selected);
                boolean vapor=hasShiftDown()&&entry.traits().boiling()!=null;
                minecraft.keyboardHandler.setClipboard(vapor?"<fluid:"+entry.vaporKey()+">":entry.expression());
                notice=CustomFluids.active.stream().anyMatch(e->e.id().equals(entry.id())&&(!vapor||e.traits().boiling()!=null))?
                    "Скопировано для CraftTweaker":"Скопировано. Сначала перезапустите игру";
            });
            copy.active=selected>=0;
            copy.setTooltip(Tooltip.create(Component.literal(selected<0?"Сначала сохраните жидкость":entries.get(selected).expression()+
                (entries.get(selected).traits().boiling()!=null?"\nShift + ЛКМ • скопировать пар":""))));
        }
    }
    private void save(){
        if(!id.matches("[a-z][a-z0-9_]{0,31}")){notice="ID начинается с a–z, далее a–z, 0–9 или _";return;}
        if(selected<0&&entries.stream().anyMatch(e->e.id().equals(id))){notice="Такой ID уже есть";return;}
        if(name.isBlank()){notice="Введите название";return;}
        if(!rgb.matches("[a-fA-F0-9]{6}")){notice="Нужно 6 цифр HEX, например 39B9D4";return;}
        try{
            int degrees=Integer.parseInt(temp);
            if(traits.boiling()!=null&&traits.boiling()<=degrees){notice="Кипение должно быть выше температуры жидкости";return;}
            var e=new CustomFluids.Entry(id,name.strip(),Integer.parseInt(rgb,16),degrees,ratings[0],ratings[1],ratings[2],symbol,traits);
            var next=new ArrayList<>(entries);
            if(selected<0)next.add(e);else next.set(selected,e);
            if(!entries.equals(CustomFluids.read())){notice="Файл изменился. Откройте меню заново";return;}
            CustomFluids.save(next);
            entries.clear();entries.addAll(next);
            if(selected<0)selected=entries.size()-1;
            page=selected/6;open(selected);notice="Сохранено. Перезапустите игру и сервер";
        }catch(IllegalArgumentException e){notice="Температура от −273 до 1 000 000 °C";}
        catch(IOException|IllegalStateException e){notice="Ошибка файла ntmconvenience-fluids.json";}
    }
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float tick){
        super.renderBackground(g,mx,my,tick);
        int x=width/2,y=height/2;
        g.fill(x-155,y-112,x+155,y+111,0xef161b1d);
        g.fill(x-155,y-112,x+155,y-110,0xffefa64d);
        g.drawCenteredString(font,title,x,y-103,0xffefba);
        g.drawString(font,"ID   ntmconvenience:ntmc_",x-42,y-86,0xffefba);
        g.drawString(font,"Название",x-42,y-56,0xffefba);
        g.drawString(font,"Цвет HEX",x-42,y-26,0xffefba);
        g.drawString(font,"Температура °C",x+57,y-26,0xffefba);
        if(rgb.matches("[a-fA-F0-9]{6}"))g.fill(x+30,y-14,x+46,y+2,0xff000000|Integer.parseInt(rgb,16));
        for(int i=0;i<3;i++)g.drawCenteredString(font,LABELS[i],x-13+i*64,y+29,0xffefba);
        for(int i=page*6;i<Math.min(page*6+6,entries.size());i++){
            int top=y-64+20*(i%6);g.fill(x-148,top,x-140,top+16,0xff000000|entries.get(i).color());
        }
        g.drawCenteredString(font,(page+1)+"/"+Math.max(1,(entries.size()+5)/6),x-100,y+61,0xffffff);
        g.drawCenteredString(font,notice.isEmpty()?"Изменения вступят в силу после перезапуска":notice,x,y+76,0xffdb91);
    }
}
