package com.liulichaoxi.earthscore.item;

import com.liulichaoxi.earthscore.EarthsCore;
import com.liulichaoxi.earthscore.registry.ModContent;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public class ModCreativeModeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, EarthsCore.MODID);

    public static final Supplier<CreativeModeTab> EARTHS_CORE_TAB =
            CREATIVE_MODE_TABS.register("earths_core", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.earths_core"))
            .icon(() -> new ItemStack(ModContent.MACHINES.get(com.liulichaoxi.earthscore.machine.MachineKind.WELLHEAD).get()))
            .displayItems((parameters, output) -> {
                output.accept(ModContent.FIELD_GUIDE);
                output.accept(ModContent.ENGINEERING_WRENCH);
                output.accept(ModContent.GEOLOGICAL_HAMMER);ModContent.INDUSTRIAL_MATERIALS.values().forEach(output::accept);
                ModContent.MINERALS.forEach(m -> { output.accept(m.stone()); output.accept(m.deepslate()); output.accept(m.raw()); output.accept(m.ingot()); });
                ModContent.MACHINES.values().forEach(output::accept);
                output.accept(ModContent.DERRICK); output.accept(ModContent.TOP_DRIVE); output.accept(ModContent.BOP);
                output.accept(ModContent.DRILL_BIT); output.accept(ModContent.CARBIDE_BIT); output.accept(ModContent.CASING);
                output.accept(ModContent.EMPTY_CAN); output.accept(ModContent.OIL_CAN); output.accept(ModContent.GAS_CAN); output.accept(ModContent.HOT_WATER_CAN);
                ModContent.CORES.values().forEach(output::accept);
                output.accept(ModContent.REINFORCED_BIT);output.accept(ModContent.THERMAL_BIT);output.accept(ModContent.PLASMA_BIT);output.accept(ModContent.ELECTROMAGNETIC_PROBE);
                output.accept(ModContent.PRESSURE_CASING);output.accept(ModContent.THERMAL_CASING);output.accept(ModContent.PRESSURE_HELMET);output.accept(ModContent.PRESSURE_SUIT);
                output.accept(ModContent.CORE_MELT_BUCKET);ModContent.DEEP_MATERIALS.values().forEach(output::accept);ModContent.DEEP_ROCKS.values().forEach(output::accept);
                output.accept(ModContent.MANTLE_CASING);output.accept(ModContent.CORE_CASING);output.accept(ModContent.REPAIR_KIT);
                output.accept(ModContent.FORMATION_WATER_CAN);output.accept(ModContent.BRINE_CAN);
                output.accept(ModContent.TELEMETRY_LINKER);output.accept(ModContent.PROJECT_DOSSIER);output.accept(ModContent.PRESSURE_ROVER);output.accept(ModContent.CORE_SUBMERSIBLE);output.accept(ModContent.ROVER_ROUTE_CARD);output.accept(ModContent.TRANSITION_ASSEMBLAGE);output.accept(ModContent.PHASE_INSULATION_LINER);
                output.accept(Moditems.ICE_ETHER);
                output.accept(Moditems.RAW_ICE_ETHER);
                output.accept(Moditems.CARDBOARD);
            }).build());

    public static void register(IEventBus eventBus) {
        CREATIVE_MODE_TABS.register(eventBus);
    }
}
