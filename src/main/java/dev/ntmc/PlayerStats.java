package dev.ntmc;

import com.hbm.lib.ModDamageTypes;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class PlayerStats {
    private static final DeferredRegister<Attribute> ATTRIBUTES=DeferredRegister.create(Registries.ATTRIBUTE,"ntmconvenience");
    public static final Holder<Attribute> RADIATION=stat("radiation_resistance",100);
    public static final Holder<Attribute> PHYSICAL=stat("physical_resistance",100);
    public static final Holder<Attribute> ENERGY=stat("energy_resistance",100);
    public static final Holder<Attribute> FIREARM_DAMAGE=stat("firearm_damage",10000);
    public static final Holder<Attribute> ENERGY_DAMAGE=stat("energy_damage",10000);

    private static Holder<Attribute> stat(String id,double max){
        return ATTRIBUTES.register(id,()->new RangedAttribute("attribute.ntmconvenience."+id,0,0,max).setSyncable(true));
    }
    static void register(IEventBus bus){
        ATTRIBUTES.register(bus);
        bus.addListener(PlayerStats::add);
    }
    private static void add(EntityAttributeModificationEvent event){
        for(var stat:ATTRIBUTES.getEntries())event.add(EntityType.PLAYER,stat);
    }
    private static boolean energy(DamageSource source){
        return source.is(ModDamageTypes.LASER) || source.is(ModDamageTypes.PLASMA)
            || source.is(ModDamageTypes.MICROWAVE) || source.is(ModDamageTypes.SUBATOMIC)
            || source.is(ModDamageTypes.ELECTRIC) || source.is(ModDamageTypes.ELECTRICITY)
            || source.is(ModDamageTypes.TAU);
    }
    private static boolean physical(DamageSource source){
        return source.is(DamageTypes.PLAYER_ATTACK) || source.is(DamageTypes.MOB_ATTACK)
            || source.is(DamageTypes.MOB_ATTACK_NO_AGGRO) || source.is(DamageTypes.ARROW)
            || source.is(DamageTypes.TRIDENT) || source.is(ModDamageTypes.BOLT)
            || source.is(ModDamageTypes.SHRAPNEL) || source.is(ModDamageTypes.EMPLACER)
            || source.is(ModDamageTypes.COMBINE);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void incoming(LivingIncomingDamageEvent event){
        var source=event.getSource();
        var shooter=source.getEntity();
        if(shooter==null && source.getDirectEntity() instanceof Projectile projectile)shooter=projectile.getOwner();
        var target=event.getEntity();
        if(!(target instanceof Player) && !(shooter instanceof Player))return;
        boolean energy=energy(source);
        boolean firearm=source.is(ModDamageTypes.PHYSICAL) || source.is(ModDamageTypes.REVOLVER_BULLET);
        if(!energy && !firearm && !physical(source))return;
        double factor=1;
        if(shooter instanceof Player player && (energy || firearm))
            factor+=player.getAttributeValue(energy?ENERGY_DAMAGE:FIREARM_DAMAGE)/100;
        if(target instanceof Player player)
            factor*=1-player.getAttributeValue(energy?ENERGY:PHYSICAL)/100;
        if(factor==0)event.setCanceled(true);
        else if(factor!=1)event.setAmount((float)(event.getAmount()*factor));
    }
}
