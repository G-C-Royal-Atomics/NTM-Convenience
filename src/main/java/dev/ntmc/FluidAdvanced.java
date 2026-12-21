package dev.ntmc;

import java.util.*;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class FluidAdvanced extends Screen {
    private static final String[] LABELS={"Сажа","Яды","Тяжёлые металлы","Осадки"};
    private final Screen parent;
    private final Consumer<FluidTraits> accept;
    private final String[] values=new String[12];
    private boolean viscous;
    private String error="";
    FluidAdvanced(Screen parent,FluidTraits t,Consumer<FluidTraits> accept){
        super(Component.literal("Физика и загрязнение"));
        this.parent=parent;this.accept=accept;viscous=t.viscous();
        values[0]=t.boiling()==null?"":t.boiling().toString();
        values[1]=""+t.heat();values[2]=""+t.fuel();values[3]=""+t.corrosion();
        for(int i=4;i<12;i++)values[i]=new java.math.BigDecimal((i<8?t.spill():t.burn()).getOrDefault(FluidTraits.TYPES.get(i%4),0f).toString()).stripTrailingZeros().toPlainString();
    }
    private void field(int index,int x,int y,int w,String hint){
        var box=addRenderableWidget(new EditBox(font,x,y,w,15,Component.literal(hint)));
        box.setTooltip(Tooltip.create(Component.literal(hint)));
        box.setMaxLength(64);box.setValue(values[index]);
        box.setResponder(v->{values[index]=v.strip();error="";});
        if(index==0)box.setHint(Component.literal("Выкл."));
    }
    private void button(int x,int y,int w,String text,Runnable click){
        addRenderableWidget(Button.builder(Component.literal(text),b->click.run()).bounds(x,y,w,18).build());
    }
    protected void init(){
        int x=width/2,y=height/2;
        button(x-146,y-89,292,viscous?"Вязкость • высокая (2000)":"Вязкость • обычная (1000)",()->{viscous=!viscous;rebuildWidgets();});
        field(0,x-145,y-55,68,"Температура пара от −272 до 1 000 000 °C. Очистите поле, чтобы выключить кипение.");
        field(1,x-71,y-55,62,"До 1 000 000 TU на 1 мБ. При 0 берётся разница температур. Обмен 1 к 1.");
        field(2,x-2,y-55,84,"Энергия сгорания NTM до 10¹². 0 отключает использование в качестве топлива.");
        field(3,x+89,y-55,56,"Коррозионность от 0 до 100. 0 отключает коррозию.");
        for(int i=0;i<8;i++)field(i+4,x-33+(i/4)*94,y-9+i%4*19,84,LABELS[i%4]+(i<4?" при разливе":" при сжигании")+" за 1 мБ (0–1 000 000)");
        button(x-146,y+86,140,"Отмена",this::onClose);
        button(x+6,y+86,140,"Применить",this::apply);
    }
    private Map<String,Float> emissions(int start){
        var result=new LinkedHashMap<String,Float>();
        for(int i=0;i<4;i++){
            float v=Float.parseFloat(values[start+i].replace(',','.'));
            if(v!=0)result.put(FluidTraits.TYPES.get(i),v);
        }
        return result;
    }
    private void apply(){
        try{
            Integer boiling=values[0].isEmpty()?null:Integer.valueOf(values[0]);
            int heat=Integer.parseInt(values[1]);
            if(boiling==null&&heat!=0){error="Задайте кипение или укажите 0 TU";return;}
            accept.accept(new FluidTraits(viscous,boiling,heat,Long.parseLong(values[2]),Integer.parseInt(values[3]),emissions(4),emissions(8)));
            onClose();
        }catch(IllegalArgumentException ex){error="Проверьте числа и диапазоны в подсказках";}
    }
    public void onClose(){minecraft.setScreen(parent);}
    public void renderBackground(GuiGraphics g,int mx,int my,float tick){
        super.renderBackground(g,mx,my,tick);
        int x=width/2,y=height/2;
        g.fill(x-155,y-112,x+155,y+111,0xef161b1d);
        g.fill(x-155,y-112,x+155,y-110,0xffefa64d);
        g.drawCenteredString(font,title,x,y-103,0xffefba);
        String[] labels={"Кипение °C","TU/мБ","Сгорание","Коррозия"};
        int[] offsets={-145,-71,-2,89};
        for(int i=0;i<4;i++)g.drawString(font,labels[i],x+offsets[i],y-67,0xffefba);
        g.fill(x-146,y-34,x+146,y-33,0xff756347);
        g.drawString(font,"За 1 мБ",x-145,y-23,0xffefba);
        g.drawCenteredString(font,"Разлив",x+9,y-23,0xffefba);
        g.drawCenteredString(font,"Сжигание",x+103,y-23,0xffefba);
        for(int i=0;i<4;i++)g.drawString(font,LABELS[i],x-145,y-5+i*19,0xffffff);
        g.drawCenteredString(font,error.isEmpty()?"Котёл → пар • Теплообменник → жидкость":error,x,y+71,error.isEmpty()?0xffdb91:0xff8888);
    }
}
