package dev.ntmc;

import com.hbm.inventory.container.*;
import com.google.common.collect.Multiset;
import com.google.common.collect.Multisets;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;

import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import java.util.*;

public final class StorageSort {
    public interface Context {
        ServerPlayer ntmc$player();
        Slot ntmc$slot();
    }
    public interface StackView {
        ItemStack ntmc$stack();
    }

    public static boolean managed(AbstractContainerMenu menu){
        return menu instanceof MenuCrate || menu instanceof MenuItemBox || menu instanceof MenuFileCabinet
                || menu instanceof MenuPneumoStorageClutter || menu instanceof MenuPneumoStorageAccess
                || menu instanceof MenuStorageDrum || menu instanceof MenuWasteDrum || menu instanceof MenuRBMKStorage
                || menu instanceof MenuDroneCrate || menu instanceof MenuDroneProvider || menu instanceof MenuDroneRequester
                || menu instanceof MenuTrainCargoTram || menu instanceof MenuTrainCargoTramTrailer
                || menu instanceof MenuSoyuzCapsule || menu instanceof MenuMassStorage || menu instanceof MenuPneumoStorageMono;
    }

    public static boolean cargo(AbstractContainerMenu menu,Slot slot){
        if(slot==null || slot.container instanceof Inventory || !slot.isActive())return false;
        int i=slot.getSlotIndex();
        if(i<0 || i>=slot.container.getContainerSize())return false;
        return switch(menu){
            case MenuCrate crate -> i<crate.getCrateType().slots;
            case MenuItemBox box -> box.layout().slots()>1 && i<box.layout().slots();
            case MenuFileCabinet c -> i<8;
            case MenuPneumoStorageClutter c -> i<54;
            case MenuStorageDrum c -> i<24;
            case MenuWasteDrum c -> i<12;
            case MenuRBMKStorage c -> i<12;
            case MenuDroneCrate c -> i<18;
            case MenuDroneProvider c -> i<9;
            case MenuDroneRequester c -> i>=9 && i<18;
            case MenuTrainCargoTram c -> i<28;
            case MenuTrainCargoTramTrailer c -> i<45;
            case MenuSoyuzCapsule c -> i<18;
            default -> false;
        };
    }

    public static boolean casingSlot(Slot slot,ItemStack stack){
        if(!(slot.container instanceof com.hbm.inventory.ItemStackContainer bag) || !bag.target().is(com.hbm.items.ModItems.CASING_BAG.get()))return false;
        for(int i=0;i<bag.getContainerSize();i++)if(ItemStack.isSameItemSameComponents(bag.getItem(i),stack))return true;
        return false;
    }

    private record Group(ItemStack sample){
        @Override public int hashCode(){return ItemStack.hashItemAndComponents(sample);}
        @Override public boolean equals(Object obj){
            return obj instanceof Group g && ItemStack.isSameItemSameComponents(sample,g.sample);
        }
    }

    public static boolean apply(Context context,Multiset<?> counts){
        var player=context.ntmc$player();
        var menu=player.containerMenu;
        if(player.isSpectator() || !menu.getCarried().isEmpty() || !menu.stillValid(player))return false;
        var slots=new ArrayList<Slot>();
        var indices=new HashSet<Integer>();
        var amounts=new LinkedHashMap<Group,Long>();
        for(var slot:menu.slots){
            if(!cargo(menu,slot))continue;
            if(!slots.isEmpty() && slot.container!=slots.getFirst().container)return false;
            if(!indices.add(slot.getSlotIndex()) || !slot.mayPickup(player))return false;
            slots.add(slot);
            var stack=slot.getItem();
            if(!stack.isEmpty())amounts.merge(new Group(stack),(long)stack.getCount(),Long::sum);
        }
        if(slots.size()<2 || amounts.isEmpty())return false;
        var plan=new ArrayList<ItemStack>();
        boolean collectionBag=menu instanceof MenuItemBox && menu.getType()==ModMenus.CASING_BAG.get();
        for(var entry:Multisets.copyHighestCountFirst(counts).entrySet()){
            if(!(entry.getElement() instanceof StackView view))return false;
            var group=new Group(view.ntmc$stack());
            long remaining=entry.getCount();
            if(!amounts.remove(group,remaining))return false;
            while(remaining>0){
                if(plan.size()>=slots.size())return false;
                var slot=slots.get(plan.size());
                int count=(int)Math.min(remaining,slot.getMaxStackSize(group.sample));
                if(count<=0)return false;
                var next=group.sample.copyWithCount(count);
                if(!collectionBag && !slot.mayPlace(next))return false;
                plan.add(next);
                remaining-=count;
            }
        }
        if(!amounts.isEmpty())return false;
        for(int i=0;i<slots.size();i++){
            var slot=slots.get(i);
            var next=i<plan.size()?plan.get(i):ItemStack.EMPTY;
            if(!ItemStack.matches(slot.getItem(),next))slot.set(next);
        }
        return true;
    }
}
