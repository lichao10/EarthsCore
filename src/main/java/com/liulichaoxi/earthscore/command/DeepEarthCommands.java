package com.liulichaoxi.earthscore.command;

import com.liulichaoxi.earthscore.geology.*;
import com.liulichaoxi.earthscore.machine.*;
import com.liulichaoxi.earthscore.registry.ModContent;
import com.liulichaoxi.earthscore.research.*;
import com.liulichaoxi.earthscore.world.DeepRealms;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import java.util.*;

public final class DeepEarthCommands {
    public static void register(RegisterCommandsEvent event) {
        var root = Commands.literal("deepearth").executes(c -> help(c.getSource()));
        root.then(Commands.literal("help").executes(c -> help(c.getSource())));
        root.then(Commands.literal("progress").executes(c->{var data=DeepProgressData.get(c.getSource().getLevel());Component names=Component.empty();for(var d:Discovery.values())if(data.unlocked(d)){if(!names.getString().isEmpty())names=names.copy().append(" / ");names=names.copy().append(Component.translatable(d.key()));}Component found=names;c.getSource().sendSuccess(()->Component.translatable("message.earths_core.progress",String.format(Locale.ROOT,"%.1f",data.deepest()/1000),found),false);return 1;}));
        root.then(Commands.literal("return").executes(c->DeepRealms.returnSurface(c.getSource().getPlayerOrException())?1:0));
        root.then(Commands.literal("profile").requires(s->s.hasPermission(2)).then(Commands.argument("metres",IntegerArgumentType.integer(0,EarthProfile.RADIUS)).executes(c->{double d=IntegerArgumentType.getInteger(c,"metres");BlockPos p=BlockPos.containing(c.getSource().getPosition());var col=GeologySavedData.get(c.getSource().getLevel()).column(c.getSource().getLevel().getSeed(),p.getX(),p.getZ());c.getSource().sendSuccess(()->Component.translatable("message.earths_core.profile",String.format(Locale.ROOT,"%.1f",d/1000),Component.translatable(col.layerAt(d).key()),(int)col.temperatureAt(d),String.format(Locale.ROOT,"%.2f",col.pressureAt(d)/1000)),false);return 1;})));
        root.then(Commands.literal("generation").executes(c->{int version=GeologySavedData.get(c.getSource().getLevel()).generationVersion();c.getSource().sendSuccess(()->Component.translatable("message.earths_core.generation",version),false);return 1;}));
        root.then(Commands.literal("inspect").requires(s -> s.hasPermission(2))
                .executes(c -> inspect(c.getSource(), BlockPos.containing(c.getSource().getPosition()).getX(), BlockPos.containing(c.getSource().getPosition()).getZ()))
                .then(Commands.argument("x", IntegerArgumentType.integer(-29999000, 29999000)).then(Commands.argument("z", IntegerArgumentType.integer(-29999000, 29999000))
                        .executes(c -> inspect(c.getSource(), IntegerArgumentType.getInteger(c, "x"), IntegerArgumentType.getInteger(c, "z")))
                        .then(Commands.argument("depth",IntegerArgumentType.integer(0,EarthProfile.RADIUS)).executes(c->sample(c.getSource(),IntegerArgumentType.getInteger(c,"x"),IntegerArgumentType.getInteger(c,"z"),IntegerArgumentType.getInteger(c,"depth")))))));
        var locate = Commands.literal("locate").requires(s -> s.hasPermission(2));
        for (FluidKind kind : java.util.List.of(FluidKind.OIL,FluidKind.NATURAL_GAS,FluidKind.HOT_WATER))locate.then(Commands.literal(kind.id()).executes(c -> locate(c.getSource(), kind)));
        root.then(locate);
        event.getDispatcher().register(root);
    }
    private static int help(CommandSourceStack source) {
        source.sendSuccess(() -> Component.translatable("message.earths_core.help"), false); return 1;
    }
    public static int inspect(CommandSourceStack source, int x, int z) {
        GeologicalColumn column = GeologySavedData.get(source.getLevel()).column(source.getLevel().getSeed(),x,z);
        source.sendSuccess(() -> Component.translatable("message.earths_core.inspect_header", x, z,
                Component.translatable(column.province().type().translationKey()), String.format(Locale.ROOT,"%.1f", column.province().mohoDepthMetres() / 1000),
                (int) column.province().surfaceHeatFlow()), false);
        for (Stratum layer : column.strata()) source.sendSuccess(() -> Component.translatable("message.earths_core.layer",
                (int) layer.topMetres(), (int) layer.bottomMetres(), Component.translatable(layer.rock().translationKey())), false);
        source.sendSuccess(() -> column.reservoir().<Component>map(r -> Component.translatable("message.earths_core.potential", r.topMetres(), r.bottomMetres()))
                .orElseGet(() -> Component.translatable("message.earths_core.no_reservoir")), false);
        if(column.generationVersion()==2)source.sendSuccess(()->Component.translatable("message.earths_core.fault",column.fault().id(),(int)column.fault().distanceMetres(),(int)(column.fault().activity()*100)),false);
        return 1;
    }
    private static int sample(CommandSourceStack source,int x,int z,int depth){var sample=GeologySample.sample(source.getLevel(),x,z,depth);source.sendSuccess(()->Component.translatable("message.earths_core.geology_sample",depth,Component.translatable(sample.lithology().translationKey()),(int)sample.temperature(),String.format(Locale.ROOT,"%.2f",sample.pressure()),(int)(sample.fracture()*100)),false);return 1;}
    private static int locate(CommandSourceStack source, FluidKind kind) {
        BlockPos at = BlockPos.containing(source.getPosition());
        Optional<BlockPos> found = findReservoir(source.getLevel(), at, kind, 8);
        if (found.isEmpty()) { source.sendFailure(Component.translatable("message.earths_core.locate_failed")); return 0; }
        BlockPos p = found.get();
        source.sendSuccess(() -> Component.translatable("message.earths_core.located", Component.translatable(kind.translationKey()), p.getX(), p.getZ()), false); return 1;
    }
    public static Optional<BlockPos> findReservoir(long seed, BlockPos at, FluidKind kind, int maxCells) {
        return findReservoir(seed,at,kind,maxCells,1);
    }
    public static Optional<BlockPos> findReservoir(ServerLevel level,BlockPos at,FluidKind kind,int maxCells){return findReservoir(level.getSeed(),at,kind,maxCells,GeologySavedData.get(level).generationVersion());}
    private static Optional<BlockPos> findReservoir(long seed,BlockPos at,FluidKind kind,int maxCells,int version){
        int cx = Math.floorDiv(at.getX(), 512), cz = Math.floorDiv(at.getZ(), 512);
        for (int radius = 0; radius <= maxCells; radius++) for (int dx = -radius; dx <= radius; dx++) for (int dz = -radius; dz <= radius; dz++) {
            if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) continue;
            int x = (cx + dx) * 512 + 256, z = (cz + dz) * 512 + 256;
            if (GeologyGenerator.generate(seed,x,z,version).reservoir().filter(r -> r.fluid() == kind).isPresent()) return Optional.of(new BlockPos(x, at.getY(), z));
        }
        return Optional.empty();
    }
    private DeepEarthCommands() {}
}
