package dev.ntmc;

import java.util.*;

record FluidTraits(boolean viscous,Integer boiling,int heat,long fuel,int corrosion,
                   Map<String,Float> spill,Map<String,Float> burn) {
    static final List<String> TYPES=List.of("SOOT","POISON","HEAVYMETAL","FALLOUT");
    static final FluidTraits DEFAULT=new FluidTraits(false,null,0,0,0,Map.of(),Map.of());
    FluidTraits {
        spill=checked(spill);
        burn=checked(burn);
        if(boiling!=null&&(boiling< -272||boiling>1000000)||heat<0||heat>1000000||fuel<0||fuel>1000000000000L||corrosion<0||corrosion>100)
            throw new IllegalArgumentException("Fluid parameters out of range");
    }
    private static Map<String,Float> checked(Map<String,Float> values){
        if(values==null)return Map.of();
        for(var e:values.entrySet())
            if(!TYPES.contains(e.getKey())||!Float.isFinite(e.getValue())||e.getValue()<0||e.getValue()>1000000)
                throw new IllegalArgumentException("Invalid emission");
        return Map.copyOf(values);
    }
    int cost(int temp){return heat>0?heat:Math.max(1,boiling-temp);}
    Map<String,Object> properties(CustomFluids.Entry e,boolean vapor){
        var traits=new LinkedHashMap<String,Object>();
        if(!spill.isEmpty()||!burn.isEmpty())traits.put("polluting",Map.of("release",spill,"burn",burn));
        if(fuel>0)traits.put("flammable",Map.of("energy",fuel));
        if(corrosion>0)traits.put("corrosive",Map.of("rating",corrosion));
        if(boiling!=null){
            int tu=cost(e.temperature());
            if(vapor)traits.put("coolable",Map.of("amount_produced",1,"amount_req",1,"cools_to",e.key(),
                "heat_energy",tu,"efficiency",Map.of("HEATEXCHANGER",1.0)));
            else traits.put("heatable",Map.of("efficiency",Map.of("BOILER",1.0),"steps",List.of(
                Map.of("amount_produced",1,"amount_req",1,"heat_req",tu,"produces",e.vaporKey()))));
        }
        return Map.of("type",vapor?"gaseous":"liquid","color",String.format("#%06x",e.color()),
            "temperature",vapor?boiling.intValue():e.temperature(),"symbol",e.symbol().name(),
            "flags",!vapor&&viscous?List.of("viscous"):List.of(),"traits",traits,
            "nfpa",Map.of("health",e.poison(),"flame",e.fire(),"react",e.reaction()));
    }
}
