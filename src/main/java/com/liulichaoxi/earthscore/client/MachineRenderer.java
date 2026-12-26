package com.liulichaoxi.earthscore.client;

import com.liulichaoxi.earthscore.EarthsCore;
import com.liulichaoxi.earthscore.machine.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.data.ModelData;

/** Only moving parts and live indicator lenses need per-frame rendering. */
public final class MachineRenderer implements BlockEntityRenderer<MachineBlockEntity> {
    private static ModelResourceLocation part(String name) {
        return ModelResourceLocation.standalone(
                ResourceLocation.fromNamespaceAndPath(EarthsCore.MODID, "block/pumpjack_" + name));
    }

    private static final ModelResourceLocation BEAM = part("beam"),
            ROD = part("rod"),
            CRANK = part("crank");

    private static ModelResourceLocation visual(String name) {
        return ModelResourceLocation.standalone(
                ResourceLocation.fromNamespaceAndPath(EarthsCore.MODID, "block/" + name));
    }

    private static final ModelResourceLocation FLOW = visual("pipe_flow_core"),
            FAN = visual("cooling_unit_fan");
    private static final ModelResourceLocation ACTIVITY = visual("machine_activity");
    private static final java.util.Set<MachineKind> INDICATORS =
            java.util.EnumSet.of(
                    MachineKind.WELLHEAD,
                    MachineKind.DRILL_CONTROLLER,
                    MachineKind.CORE_ANALYZER,
                    MachineKind.CORE_MINER,
                    MachineKind.ELECTRIC_FURNACE,
                    MachineKind.ALLOY_FURNACE,
                    MachineKind.FUEL_GENERATOR,
                    MachineKind.BATTERY,
                    MachineKind.METAL_WORKER,
                    MachineKind.HPHT_PRESS);
    private final BlockRenderDispatcher blocks;

    public MachineRenderer(BlockEntityRendererProvider.Context context) {
        blocks = context.getBlockRenderDispatcher();
    }

    public static void models(ModelEvent.RegisterAdditional event) {
        event.register(ACTIVITY);
        event.register(BEAM);
        event.register(ROD);
        event.register(CRANK);
        event.register(FLOW);
        event.register(FAN);
        for (var d : net.minecraft.core.Direction.values())
            event.register(visual("pipe_flow_" + d.getName()));
    }

    private void flow(
            ModelResourceLocation id,
            MachineBlockEntity machine,
            PoseStack pose,
            MultiBufferSource buffers,
            int light,
            int overlay) {
        var model = blocks.getBlockModelShaper().getModelManager().getModel(id);
        int color = machine.pipeFlowColor;
        var type = RenderType.cutout();
        blocks.getModelRenderer()
                .renderModel(
                        pose.last(),
                        buffers.getBuffer(type),
                        machine.getBlockState(),
                        model,
                        ((color >> 16) & 255) / 255f,
                        ((color >> 8) & 255) / 255f,
                        (color & 255) / 255f,
                        light,
                        overlay,
                        ModelData.EMPTY,
                        type);
    }

    private void draw(
            ModelResourceLocation id,
            MachineBlockEntity machine,
            PoseStack pose,
            MultiBufferSource buffers,
            int light,
            int overlay) {
        var model = blocks.getBlockModelShaper().getModelManager().getModel(id);
        var type = RenderType.cutout();
        blocks.getModelRenderer()
                .renderModel(
                        pose.last(),
                        buffers.getBuffer(type),
                        machine.getBlockState(),
                        model,
                        1,
                        1,
                        1,
                        light,
                        overlay,
                        ModelData.EMPTY,
                        type);
    }

    private static void orient(MachineBlockEntity machine, PoseStack pose) {
        var facing = machine.getBlockState().getValue(MachineBlock.FACING);
        int turns =
                switch (facing) {
                    case EAST -> 1;
                    case SOUTH -> 2;
                    case WEST -> 3;
                    default -> 0;
                };
        pose.pushPose();
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(-90 * turns));
        pose.translate(-.5, 0, -.5);
    }

    @Override
    public void render(
            MachineBlockEntity machine,
            float partial,
            PoseStack pose,
            MultiBufferSource buffers,
            int light,
            int overlay) {
        if (INDICATORS.contains(machine.kind())) {
            if (!machine.getBlockState().getValue(MachineBlock.ACTIVE)) return;
            orient(machine, pose);
            draw(ACTIVITY, machine, pose, buffers, LightTexture.FULL_BRIGHT, overlay);
            pose.popPose();
            return;
        }
        if (machine.kind() == MachineKind.FLUID_PIPE) {
            if (machine.getBlockState().getValue(ConduitBlock.OBSERVABLE)
                    && machine.getLevel() != null
                    && machine.getLevel().getGameTime() < machine.pipeFlowUntil) {
                flow(FLOW, machine, pose, buffers, light, overlay);
                for (var d : net.minecraft.core.Direction.values())
                    if (machine.getBlockState().getValue(ConduitBlock.CONNECTIONS.get(d)))
                        flow(
                                visual("pipe_flow_" + d.getName()),
                                machine,
                                pose,
                                buffers,
                                light,
                                overlay);
            }
            return;
        }
        if (machine.kind() == MachineKind.COOLING_UNIT) {
            var state = machine.getBlockState();
            orient(machine, pose);
            pose.translate(.5, .5, 2.8 / 16);
            if (state.getValue(MachineBlock.ACTIVE))
                pose.mulPose(
                        Axis.ZP.rotationDegrees(
                                (machine.getLevel().getGameTime() % 40 + partial) * 9));
            pose.translate(-.5, -.5, -2.8 / 16);
            draw(FAN, machine, pose, buffers, light, overlay);
            pose.popPose();
            return;
        }
        if (machine.kind() != MachineKind.PUMPJACK) return;
        var state = machine.getBlockState();
        boolean working = state.getValue(MachineBlock.ACTIVE);
        double phase =
                working ? (machine.getLevel().getGameTime() % 80 + partial) * Math.PI / 40 : 0;
        float angle = (float) (Math.sin(phase) * 12);
        double radians = Math.toRadians(angle);
        orient(machine, pose);
        pose.pushPose();
        pose.translate(.5, .75, .5);
        pose.mulPose(Axis.ZP.rotationDegrees(angle));
        pose.translate(-.5, -.75, -.5);
        draw(BEAM, machine, pose, buffers, light, overlay);
        pose.popPose();
        // The rod follows the attachment on the rocking horsehead, remaining vertical.
        pose.pushPose();
        pose.translate(
                (-5.5 * Math.cos(radians) + 3 * Math.sin(radians) + 5.5) / 16,
                (-5.5 * Math.sin(radians) - 3 * Math.cos(radians) + 3) / 16,
                0);
        draw(ROD, machine, pose, buffers, light, overlay);
        pose.popPose();
        pose.pushPose();
        pose.translate(13 / 16.0, 5.5 / 16.0, 7.5 / 16.0);
        pose.mulPose(Axis.ZP.rotation((float) phase));
        pose.translate(-13 / 16.0, -5.5 / 16.0, -7.5 / 16.0);
        draw(CRANK, machine, pose, buffers, light, overlay);
        pose.popPose();
        pose.popPose();
    }
}
