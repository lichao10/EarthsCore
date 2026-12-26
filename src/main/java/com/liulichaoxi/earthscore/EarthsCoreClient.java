package com.liulichaoxi.earthscore;

import com.liulichaoxi.earthscore.client.EngineeringScreen;
import com.liulichaoxi.earthscore.client.FieldGuideScreen;
import com.liulichaoxi.earthscore.geology.FluidKind;
import com.liulichaoxi.earthscore.registry.ModContent;
import com.liulichaoxi.earthscore.registry.ModFluids;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

@Mod(value = EarthsCore.MODID, dist = Dist.CLIENT)
public final class EarthsCoreClient {
    public EarthsCoreClient(IEventBus bus, ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        bus.addListener(EarthsCoreClient::fluidExtensions);
        bus.addListener(EarthsCoreClient::screens);
        bus.addListener(EarthsCoreClient::renderers);
        bus.addListener(com.liulichaoxi.earthscore.client.MachineRenderer::models);
        NeoForge.EVENT_BUS.addListener(EarthsCoreClient::guide);
        NeoForge.EVENT_BUS.addListener(EarthsCoreClient::tooltips);
    }

    private record FluidAppearance(
            ResourceLocation getStillTexture, ResourceLocation getFlowingTexture, int getTintColor)
            implements IClientFluidTypeExtensions {}

    private static void fluidExtensions(RegisterClientExtensionsEvent event) {
        for (FluidKind kind : FluidKind.values()) {
            String texture = kind == FluidKind.CORE_MELT ? "block/lava" : "block/water";
            int tint =
                    switch (kind) {
                        case OIL -> 0xff43352c;
                        case NATURAL_GAS -> 0xff8dbbbe;
                        case HOT_WATER -> 0xffb8c9db;
                        case CORE_MELT -> 0xffff9b62;
                        case FORMATION_WATER -> 0xff7297ab;
                        case BRINE -> 0xff9caf9a;
                        case WELL_FLUID -> 0xff706449;
                        case STEAM -> 0xffefe1b3;
                        case EXHAUST_STEAM -> 0xffa6bbb6;
                    };
            event.registerFluidType(
                    new FluidAppearance(
                            ResourceLocation.withDefaultNamespace(texture + "_still"),
                            ResourceLocation.withDefaultNamespace(texture + "_flow"),
                            tint),
                    ModFluids.fluid(kind).getFluidType());
        }
    }

    private static void screens(RegisterMenuScreensEvent event) {
        event.register(ModContent.ENGINEERING_MENU.get(), EngineeringScreen::new);
    }

    private static void renderers(
            net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(
                com.liulichaoxi.earthscore.robotics.ModRovers.ROVER.get(),
                com.liulichaoxi.earthscore.client.PressureRoverRenderer::new);
        event.registerEntityRenderer(
                com.liulichaoxi.earthscore.robotics.ModRovers.SUBMERSIBLE.get(),
                com.liulichaoxi.earthscore.client.PressureRoverRenderer::new);
        event.registerBlockEntityRenderer(
                ModContent.MACHINE_ENTITY.get(),
                com.liulichaoxi.earthscore.client.MachineRenderer::new);
    }

    private static void guide(PlayerInteractEvent.RightClickItem event) {
        if (event.getLevel().isClientSide && event.getItemStack().is(ModContent.FIELD_GUIDE)) {
            Minecraft.getInstance().setScreen(new FieldGuideScreen());
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
        }
        if (event.getLevel().isClientSide && event.getItemStack().is(ModContent.PROJECT_DOSSIER)) {
            if (event.getItemStack()
                    .getOrDefault(
                            net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                            net.minecraft.world.item.component.CustomData.EMPTY)
                    .copyTag()
                    .contains(com.liulichaoxi.earthscore.logging.KnownSectionDocuments.ITEM_TAG))
                return;
            var document =
                    com.liulichaoxi.earthscore.registry.ProjectDossierItem.document(
                            event.getItemStack());
            if (document.hasUUID("id") && document.getLong("completed") > 0)
                Minecraft.getInstance()
                        .setScreen(
                                new com.liulichaoxi.earthscore.client.ScientificDossierScreen(
                                        document));
            else {
                var screen = new FieldGuideScreen();
                screen.setPage(39);
                Minecraft.getInstance().setScreen(screen);
            }
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
        }
    }

    private static void tooltips(
            net.neoforged.neoforge.event.entity.player.ItemTooltipEvent event) {
        var item = event.getItemStack();
        if (item.is(ModContent.INDUSTRIAL_MATERIALS.get("geological_report"))
                || ModContent.CORES.values().stream().anyMatch(item::is)) {
            com.liulichaoxi.earthscore.survey.SampleProvenance.origin(item)
                    .filter(origin -> origin.source().equals("borehole"))
                    .ifPresent(
                            origin ->
                                    event.getToolTip()
                                            .add(
                                                    Component.translatable(
                                                                    "tooltip.earths_core.borehole_position",
                                                                    origin.x(),
                                                                    origin.z(),
                                                                    origin.depth())
                                                            .withStyle(
                                                                    net.minecraft.ChatFormatting
                                                                            .AQUA)));
        }
        if (event.getItemStack().is(ModContent.ENGINEERING_WRENCH)
                || event.getItemStack()
                        .is(
                                ModContent.MACHINES
                                        .get(
                                                com.liulichaoxi.earthscore.machine.MachineKind
                                                        .FLUID_PIPE)
                                        .get()
                                        .asItem()))
            event.getToolTip()
                    .add(
                            Component.translatable("tooltip.earths_core.pipe_window")
                                    .withStyle(net.minecraft.ChatFormatting.GRAY));
        if (event.getItemStack().is(ModContent.OIL_CAN)
                || event.getItemStack().is(ModContent.GAS_CAN)) {
            event.getToolTip()
                    .add(
                            Component.translatable(
                                            "tooltip.earths_core.fuel_generator_energy",
                                            com.liulichaoxi.earthscore.energy.CombustionFuel
                                                    .itemEnergy(
                                                            event.getItemStack(),
                                                            com.liulichaoxi.earthscore.machine
                                                                    .MachineKind.FUEL_GENERATOR))
                                    .withStyle(net.minecraft.ChatFormatting.DARK_GREEN));
            event.getToolTip()
                    .add(
                            Component.translatable(
                                            "tooltip.earths_core.turbine_fuel_energy",
                                            com.liulichaoxi.earthscore.energy.CombustionFuel
                                                    .itemEnergy(
                                                            event.getItemStack(),
                                                            com.liulichaoxi.earthscore.machine
                                                                    .MachineKind.TURBINE_GENERATOR))
                                    .withStyle(net.minecraft.ChatFormatting.DARK_GREEN));
        }
        if (event.getItemStack()
                .is(
                        ModContent.MACHINES
                                .get(com.liulichaoxi.earthscore.machine.MachineKind.PUMPJACK)
                                .get()
                                .asItem()))
            event.getToolTip()
                    .add(
                            net.minecraft.network.chat.Component.translatable(
                                            "tooltip.earths_core.pumpjack_motion")
                                    .withStyle(net.minecraft.ChatFormatting.GRAY));
        var grade = com.liulichaoxi.earthscore.drilling.CasingGrade.of(event.getItemStack());
        if (grade != null) {
            event.getToolTip()
                    .add(
                            net.minecraft.network.chat.Component.translatable(
                                            "tooltip.earths_core.casing_rating",
                                            grade.temperature(),
                                            String.format(
                                                    java.util.Locale.ROOT,
                                                    "%.1f",
                                                    grade.pressure() / 1000.0),
                                            grade.coverage())
                                    .withStyle(net.minecraft.ChatFormatting.DARK_GREEN));
            if (grade == com.liulichaoxi.earthscore.drilling.CasingGrade.MANTLE
                    || grade == com.liulichaoxi.earthscore.drilling.CasingGrade.CORE)
                event.getToolTip()
                        .add(
                                net.minecraft.network.chat.Component.translatable(
                                                "tooltip.earths_core.future_casing")
                                        .withStyle(net.minecraft.ChatFormatting.GRAY));
        }
        if (event.getItemStack().is(ModContent.REPAIR_KIT))
            event.getToolTip()
                    .add(
                            net.minecraft.network.chat.Component.translatable(
                                            "tooltip.earths_core.repair_kit")
                                    .withStyle(net.minecraft.ChatFormatting.DARK_GREEN));
    }
}
