package com.liulichaoxi.earthscore.robotics;

import com.liulichaoxi.earthscore.EarthsCore;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.*;
import net.neoforged.neoforge.registries.*;

public final class ModRovers {
    public static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(Registries.ENTITY_TYPE,EarthsCore.MODID);
    public static final DeferredHolder<EntityType<?>,EntityType<PressureRoverEntity>> ROVER=TYPES.register("pressure_rover",()->EntityType.Builder.of(PressureRoverEntity::new,MobCategory.MISC).sized(.9F,.85F).clientTrackingRange(8).updateInterval(2).build("earths_core:pressure_rover"));
    public static final DeferredHolder<EntityType<?>,EntityType<PressureRoverEntity>> SUBMERSIBLE=TYPES.register("core_submersible",()->EntityType.Builder.of(PressureRoverEntity::new,MobCategory.MISC).sized(.9F,.85F).fireImmune().clientTrackingRange(8).updateInterval(2).build("earths_core:core_submersible"));
    public static void register(IEventBus bus){TYPES.register(bus);bus.addListener(ModRovers::capabilities);}
    private static void capabilities(RegisterCapabilitiesEvent event){for(var type:java.util.List.of(ROVER.get(),SUBMERSIBLE.get())){event.registerEntity(Capabilities.EnergyStorage.ENTITY,type,(rover,side)->rover.energy);event.registerEntity(Capabilities.FluidHandler.ENTITY,type,(rover,side)->rover.coolant);event.registerEntity(Capabilities.ItemHandler.ENTITY,type,(rover,context)->rover.inventory);event.registerEntity(Capabilities.ItemHandler.ENTITY_AUTOMATION,type,(rover,side)->rover.inventory);}}
    private ModRovers(){}
}
