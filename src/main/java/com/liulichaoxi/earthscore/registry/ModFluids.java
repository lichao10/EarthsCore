package com.liulichaoxi.earthscore.registry;
import com.liulichaoxi.earthscore.EarthsCore;
import com.liulichaoxi.earthscore.geology.FluidKind;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.fluids.*;
import net.neoforged.neoforge.registries.*;
import java.util.*;
/** Tank fluids only; phase one does not place simulated underground oil or gas as world blocks. */
public final class ModFluids {
    public static final DeferredRegister<FluidType> TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, EarthsCore.MODID);
    public static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(Registries.FLUID, EarthsCore.MODID);
    public static final Map<FluidKind, DeferredHolder<Fluid, BaseFlowingFluid.Source>> SOURCES = new EnumMap<>(FluidKind.class);
    private static final Map<FluidKind, DeferredHolder<Fluid, BaseFlowingFluid.Flowing>> FLOWING = new EnumMap<>(FluidKind.class);
    private static final Map<FluidKind, DeferredHolder<FluidType, FluidType>> FLUID_TYPES = new EnumMap<>(FluidKind.class);
    static {
        for (FluidKind kind : FluidKind.values()) {
            FLUID_TYPES.put(kind, TYPES.register(kind.id(), () -> new FluidType(FluidType.Properties.create().descriptionId(kind.translationKey())
                    .density(kind == FluidKind.CORE_MELT?7000:kind == FluidKind.NATURAL_GAS||kind==FluidKind.STEAM||kind==FluidKind.EXHAUST_STEAM ? -100 : kind==FluidKind.BRINE?1200:1000).viscosity(kind == FluidKind.OIL ? 3000 : 1000).temperature(kind==FluidKind.CORE_MELT?6000:kind == FluidKind.HOT_WATER ? 400 : kind==FluidKind.STEAM?373:kind==FluidKind.EXHAUST_STEAM?330:300))));
            SOURCES.put(kind, FLUIDS.register(kind.id(), () -> new BaseFlowingFluid.Source(properties(kind))));
            FLOWING.put(kind, FLUIDS.register("flowing_" + kind.id(), () -> new BaseFlowingFluid.Flowing(properties(kind))));
        }
    }
    private static BaseFlowingFluid.Properties properties(FluidKind kind) {
        var properties=new BaseFlowingFluid.Properties(FLUID_TYPES.get(kind), SOURCES.get(kind), FLOWING.get(kind));
        if(kind==FluidKind.CORE_MELT)properties.block(ModContent.CORE_MELT_BLOCK).bucket(ModContent.CORE_MELT_BUCKET).slopeFindDistance(2).tickRate(40);
        return properties;
    }
    public static Fluid fluid(FluidKind kind) { return SOURCES.get(kind).get(); }
    public static int kindId(Fluid fluid) { for (FluidKind kind : FluidKind.values()) if (fluid == fluid(kind)) return kind.ordinal() + 1; return 0; }
    public static void register(IEventBus bus) { TYPES.register(bus); FLUIDS.register(bus); }
    private ModFluids() {}
}
