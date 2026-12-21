package dev.ntmc;

import java.util.Set;

final class MachineTypes {
    private static final Set<String> PLANS=Set.of("assembly_machine","chemical_plant","precision_assembler",
        "rock_mill","purex","supercomputer","fusion","plasma_forge");
    private static final Set<String> ROLLS=Set.of("blast_furnace","custom_machine","gas_centrifuge","centrifuge",
        "magic","soldering","crystallizer","combination_oven","solidification","shredder","pedestal","outgasser",
        "refinery","anvil_smithing","coker","press","ammo_press","lemegeton","pyro_oven","exposure_chamber","silex");

    static boolean blueprints(String type){return PLANS.contains(type.substring(4));}
    static boolean chance(String type){return blueprints(type)||ROLLS.contains(type.substring(4));}

    static String icon(String type){
        if(type.equals(SawRecipe.ID))return "hbm:machine_sawmill";
        if(type.equals(MetalSlots.SMELT))return "hbm:machine_electric_furnace";
        if(type.equals(Casting.ID))return "hbm:foundry_mold";
        String key=type.substring(4);
        return "hbm:"+switch(key){
            case "anvil_construction","anvil_smithing" -> "anvil_iron";
            case "material_distribution" -> "scraps";
            case "breeder" -> "machine_reactor";
            case "combination_oven" -> "furnace_combination";
            case "custom_machine" -> "custom_machine";
            case "electrolyser_fluid","electrolyser_metal" -> "machine_electrolyser";
            case "fluid_breeder" -> "fusion_breeder";
            case "fuel_pool" -> "machine_waste_drum";
            case "fusion" -> "fusion_torus";
            case "gas_centrifuge" -> "machine_gascent";
            case "lemegeton" -> "book_lemegeton";
            case "liquefaction" -> "machine_liquefactor";
            case "magic" -> "book_of_";
            case "outgasser" -> "rbmk_outgasser";
            case "particle_accelerator" -> "pa_detector";
            case "pedestal" -> "pedestal";
            case "plasma_forge" -> "fusion_plasma_forge";
            case "precision_assembler" -> "machine_precass";
            case "pyro_oven" -> "machine_pyrooven";
            case "rock_mill" -> "machine_rockmill";
            case "soldering" -> "machine_soldering_station";
            case "solidification" -> "machine_solidifier";
            case "space_assembler" -> "satellite_science_assembler";
            case "vacuum_refinery" -> "machine_vacuum_distill";
            default -> "machine_"+key;
        };
    }
}
