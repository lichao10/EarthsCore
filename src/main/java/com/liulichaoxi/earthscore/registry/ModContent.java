package com.liulichaoxi.earthscore.registry;
import com.liulichaoxi.earthscore.EarthsCore;
import com.liulichaoxi.earthscore.geology.RockType;
import com.liulichaoxi.earthscore.machine.*;
import com.liulichaoxi.earthscore.machine.ConduitBlock;
import com.liulichaoxi.earthscore.menu.EngineeringMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.*;
import java.util.*;

public final class ModContent {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(EarthsCore.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(EarthsCore.MODID);
    public static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, EarthsCore.MODID);
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, EarthsCore.MODID);
    public static final DeferredRegister<ArmorMaterial> ARMOR=DeferredRegister.create(Registries.ARMOR_MATERIAL,EarthsCore.MODID);
    public static final DeferredHolder<ArmorMaterial,ArmorMaterial> PRESSURE_ARMOR=ARMOR.register("pressure",()->new ArmorMaterial(
            Map.of(ArmorItem.Type.HELMET,4,ArmorItem.Type.CHESTPLATE,9,ArmorItem.Type.LEGGINGS,7,ArmorItem.Type.BOOTS,4,ArmorItem.Type.BODY,12),
            15,net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_NETHERITE,()->net.minecraft.world.item.crafting.Ingredient.of(Items.IRON_INGOT),
            List.of(new ArmorMaterial.Layer(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(EarthsCore.MODID,"pressure"))),3,.15F));
    public record Mineral(String ore, String metal, DeferredItem<Item> raw, DeferredItem<Item> ingot,
                          DeferredBlock<Block> stone, DeferredBlock<Block> deepslate) {}
    public static final List<Mineral> MINERALS = new ArrayList<>();
    public static final Map<MachineKind, DeferredBlock<MachineBlock>> MACHINES = new EnumMap<>(MachineKind.class);
    public static final Map<RockType, DeferredItem<Item>> CORES = new EnumMap<>(RockType.class);
    // Retain the original template ids for existing project worlds.
    public static final DeferredBlock<Block> EXAMPLE_BLOCK = BLOCKS.registerSimpleBlock("example_block", BlockBehaviour.Properties.ofFullCopy(Blocks.STONE));
    public static final DeferredItem<BlockItem> EXAMPLE_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(EXAMPLE_BLOCK);
    public static final DeferredItem<Item> EXAMPLE_ITEM = ITEMS.registerSimpleItem("example_item", new Item.Properties().food(new net.minecraft.world.food.FoodProperties.Builder().alwaysEdible().nutrition(1).saturationModifier(2).build()));
    static {
        for (String[] pair : new String[][]{{"bauxite","aluminum"},{"cassiterite","tin"},{"galena","lead"},{"sphalerite","zinc"},
                {"pentlandite","nickel"},{"chromite","chromium"},{"wolframite","tungsten"},{"molybdenite","molybdenum"}}) {
            DeferredBlock<Block> stone = BLOCKS.registerSimpleBlock(pair[0] + "_ore", BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_ORE));
            DeferredBlock<Block> deep = BLOCKS.registerSimpleBlock("deepslate_" + pair[0] + "_ore", BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_IRON_ORE));
            ITEMS.registerSimpleBlockItem(stone); ITEMS.registerSimpleBlockItem(deep);
            MINERALS.add(new Mineral(pair[0], pair[1], ITEMS.registerSimpleItem(pair[0] + "_raw"), ITEMS.registerSimpleItem(pair[1] + "_ingot"), stone, deep));
        }
        for (MachineKind kind : MachineKind.values()) {
            DeferredBlock<MachineBlock> block = BLOCKS.register(kind.id(), () -> {
                var properties = BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.5F).requiresCorrectToolForDrops().noOcclusion();
                return kind.conduit() ? new ConduitBlock(kind,properties) : new MachineBlock(kind,properties);
            });
            MACHINES.put(kind, block); ITEMS.registerSimpleBlockItem(block);
        }
        for (RockType rock : RockType.values()) CORES.put(rock, ITEMS.registerSimpleItem(rock.id() + "_core"));
    }
    public static final DeferredBlock<Block> DERRICK = BLOCKS.registerSimpleBlock("derrick", BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3).requiresCorrectToolForDrops().noOcclusion());
    public static final DeferredBlock<Block> TOP_DRIVE = BLOCKS.registerSimpleBlock("top_drive", BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3).requiresCorrectToolForDrops().noOcclusion());
    public static final DeferredBlock<Block> BOP = BLOCKS.registerSimpleBlock("blowout_preventer", BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(5).requiresCorrectToolForDrops());
    static { ITEMS.registerSimpleBlockItem(DERRICK); ITEMS.registerSimpleBlockItem(TOP_DRIVE); ITEMS.registerSimpleBlockItem(BOP); }
    public static final DeferredItem<Item> DRILL_BIT = ITEMS.registerSimpleItem("drill_bit", new Item.Properties().durability(1600));
    public static final DeferredItem<Item> CARBIDE_BIT = ITEMS.registerSimpleItem("carbide_drill_bit", new Item.Properties().durability(4000));
    public static final DeferredItem<Item> CASING = ITEMS.registerSimpleItem("casing_segment");
    public static final DeferredItem<Item> EMPTY_CAN = ITEMS.registerSimpleItem("empty_can");
    public static final DeferredItem<Item> OIL_CAN = ITEMS.registerSimpleItem("oil_can", new Item.Properties().stacksTo(16));
    public static final DeferredItem<Item> GAS_CAN = ITEMS.registerSimpleItem("natural_gas_can", new Item.Properties().stacksTo(16));
    public static final DeferredItem<Item> HOT_WATER_CAN = ITEMS.registerSimpleItem("hot_water_can", new Item.Properties().stacksTo(16));
    public static final DeferredItem<Item> FIELD_GUIDE = ITEMS.register("field_guide", FieldGuideItem::new);
    public static final DeferredItem<Item> PROJECT_DOSSIER=ITEMS.register("project_dossier",ProjectDossierItem::new);
    public static final DeferredItem<com.liulichaoxi.earthscore.logging.LoggingProbeItem> LOGGING_PROBE=ITEMS.register("logging_probe",com.liulichaoxi.earthscore.logging.LoggingProbeItem::new);
    public static final DeferredItem<com.liulichaoxi.earthscore.logging.WellLogReportItem> WELL_LOG_REPORT=ITEMS.register("well_log_report",com.liulichaoxi.earthscore.logging.WellLogReportItem::new);
    public static final DeferredItem<com.liulichaoxi.earthscore.robotics.PressureRoverItem> PRESSURE_ROVER=ITEMS.register("pressure_rover",com.liulichaoxi.earthscore.robotics.PressureRoverItem::new);
    public static final DeferredItem<com.liulichaoxi.earthscore.robotics.PressureRoverItem> CORE_SUBMERSIBLE=ITEMS.register("core_submersible",com.liulichaoxi.earthscore.robotics.PressureRoverItem::new);
    public static final DeferredItem<com.liulichaoxi.earthscore.robotics.RoverRouteCardItem> ROVER_ROUTE_CARD=ITEMS.register("rover_route_card",com.liulichaoxi.earthscore.robotics.RoverRouteCardItem::new);
    public static final DeferredItem<Item> REINFORCED_BIT=ITEMS.registerSimpleItem("reinforced_drill_bit",new Item.Properties().durability(5000));
    public static final DeferredItem<Item> THERMAL_BIT=ITEMS.registerSimpleItem("thermal_drill_bit",new Item.Properties().durability(6000));
    public static final DeferredItem<Item> PLASMA_BIT=ITEMS.registerSimpleItem("plasma_drill_bit",new Item.Properties().durability(8000));
    public static final DeferredItem<Item> ELECTROMAGNETIC_PROBE=ITEMS.registerSimpleItem("electromagnetic_probe",new Item.Properties().durability(10000));
    public static final DeferredItem<Item> PRESSURE_CASING=ITEMS.registerSimpleItem("pressure_casing");
    public static final DeferredItem<Item> THERMAL_CASING=ITEMS.registerSimpleItem("thermal_casing");
    public static final DeferredItem<Item> TRANSITION_ASSEMBLAGE=ITEMS.register("transition_assemblage",com.liulichaoxi.earthscore.materials.ExperimentalMaterialItem::new);
    public static final DeferredItem<Item> PHASE_INSULATION_LINER=ITEMS.registerSimpleItem("phase_insulation_liner");
    public static final Map<String,DeferredItem<Item>> DEEP_MATERIALS=new LinkedHashMap<>();
    public static final Map<RockType,DeferredBlock<Block>> DEEP_ROCKS=new EnumMap<>(RockType.class);
    public static final Map<String,DeferredItem<Item>> INDUSTRIAL_MATERIALS=new LinkedHashMap<>();
    public static final DeferredItem<Item> GEOLOGICAL_HAMMER=ITEMS.registerSimpleItem("geological_hammer",new Item.Properties().durability(256));
    public static final DeferredItem<Item> MANTLE_CASING=ITEMS.registerSimpleItem("mantle_casing");
    public static final DeferredItem<Item> CORE_CASING=ITEMS.registerSimpleItem("core_casing");
    public static final DeferredItem<Item> REPAIR_KIT=ITEMS.registerSimpleItem("repair_kit");
    public static final DeferredItem<Item> ENGINEERING_WRENCH=ITEMS.registerSimpleItem("engineering_wrench",new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> FORMATION_WATER_CAN=ITEMS.registerSimpleItem("formation_water_can",new Item.Properties().stacksTo(16));
    public static final DeferredItem<Item> BRINE_CAN=ITEMS.registerSimpleItem("brine_can",new Item.Properties().stacksTo(16));
    public static final DeferredItem<com.liulichaoxi.earthscore.telemetry.TelemetryLinkerItem> TELEMETRY_LINKER=ITEMS.register("telemetry_linker",com.liulichaoxi.earthscore.telemetry.TelemetryLinkerItem::new);
    public static final DeferredBlock<com.liulichaoxi.earthscore.habitat.PressureHullBlock> MANTLE_PRESSURE_HULL=BLOCKS.register("mantle_pressure_hull",()->new com.liulichaoxi.earthscore.habitat.PressureHullBlock(com.liulichaoxi.earthscore.drilling.CasingGrade.MANTLE,BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(8,30).requiresCorrectToolForDrops()));
    public static final DeferredBlock<com.liulichaoxi.earthscore.habitat.PressureHullBlock> CORE_PRESSURE_HULL=BLOCKS.register("core_pressure_hull",()->new com.liulichaoxi.earthscore.habitat.PressureHullBlock(com.liulichaoxi.earthscore.drilling.CasingGrade.CORE,BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(10,40).requiresCorrectToolForDrops()));
    public static final DeferredBlock<com.liulichaoxi.earthscore.habitat.PressureWindowBlock> PRESSURE_WINDOW=BLOCKS.register("pressure_window",()->new com.liulichaoxi.earthscore.habitat.PressureWindowBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(8,30).requiresCorrectToolForDrops().noOcclusion()));
    public static final DeferredBlock<com.liulichaoxi.earthscore.habitat.PressureHatchBlock> PRESSURE_HATCH=BLOCKS.register("pressure_hatch",()->new com.liulichaoxi.earthscore.habitat.PressureHatchBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(8,30).requiresCorrectToolForDrops().noOcclusion()));
    static{ITEMS.registerSimpleBlockItem(MANTLE_PRESSURE_HULL);ITEMS.registerSimpleBlockItem(CORE_PRESSURE_HULL);ITEMS.registerSimpleBlockItem(PRESSURE_WINDOW);ITEMS.registerSimpleBlockItem(PRESSURE_HATCH);}
    static{
        for(String metal:List.of("iron","copper","aluminum","tin","lead","zinc","nickel","chromium","tungsten","molybdenum","steel","stainless_steel","bronze","nickel_steel")){
            for(String shape:List.of("plate","rod"))INDUSTRIAL_MATERIALS.put(metal+"_"+shape,ITEMS.registerSimpleItem(metal+"_"+shape));
        }
        for(String name:List.of("steel_ingot","stainless_steel_ingot","bronze_ingot","nickel_steel_ingot","tungsten_carbide","drill_pipe","lubricant_can","geological_report"))INDUSTRIAL_MATERIALS.put(name,ITEMS.registerSimpleItem(name));
        for(String name:List.of("pressure_alloy_ingot","thermal_composite","phase_ceramic","core_shield_alloy","superconducting_coil","oxygen_cell"))DEEP_MATERIALS.put(name,ITEMS.registerSimpleItem(name));
        for(RockType rock:List.of(RockType.PERIDOTITE,RockType.RINGWOODITE,RockType.BRIDGMANITE,RockType.IRON_NICKEL,RockType.BASALT,RockType.GNEISS,RockType.SCHIST,RockType.ECLOGITE,RockType.FERROPERICLASE,RockType.POST_PEROVSKITE,RockType.GABBRO,RockType.GRANULITE)){
            var block=BLOCKS.registerSimpleBlock(rock.id(),BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(6,12).requiresCorrectToolForDrops());
            DEEP_ROCKS.put(rock,block);ITEMS.registerSimpleBlockItem(block);
        }
    }
    public static final DeferredItem<ArmorItem> PRESSURE_HELMET=ITEMS.register("pressure_helmet",()->new ArmorItem(PRESSURE_ARMOR,ArmorItem.Type.HELMET,new Item.Properties().durability(2200)));
    public static final DeferredItem<ArmorItem> PRESSURE_SUIT=ITEMS.register("pressure_suit",()->new ArmorItem(PRESSURE_ARMOR,ArmorItem.Type.CHESTPLATE,new Item.Properties().durability(3200)));
    public static final DeferredBlock<LiquidBlock> CORE_MELT_BLOCK=BLOCKS.register("core_melt",()->new LiquidBlock(ModFluids.SOURCES.get(com.liulichaoxi.earthscore.geology.FluidKind.CORE_MELT).get(),BlockBehaviour.Properties.ofFullCopy(Blocks.LAVA).lightLevel(s->8)));
    public static final DeferredItem<BucketItem> CORE_MELT_BUCKET=ITEMS.register("core_melt_bucket",()->new BucketItem(ModFluids.fluid(com.liulichaoxi.earthscore.geology.FluidKind.CORE_MELT),new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1)));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MachineBlockEntity>> MACHINE_ENTITY = ENTITIES.register("engineering_machine",
            () -> BlockEntityType.Builder.of(MachineBlockEntity::new, MACHINES.values().stream().map(DeferredBlock::get).toArray(Block[]::new)).build(null));
    public static final DeferredHolder<MenuType<?>, MenuType<EngineeringMenu>> ENGINEERING_MENU = MENUS.register("engineering", () -> IMenuTypeExtension.create(EngineeringMenu::new));
    public static void register(IEventBus bus) { BLOCKS.register(bus); ITEMS.register(bus); ENTITIES.register(bus); MENUS.register(bus);ARMOR.register(bus); }
    private ModContent() {}
}
