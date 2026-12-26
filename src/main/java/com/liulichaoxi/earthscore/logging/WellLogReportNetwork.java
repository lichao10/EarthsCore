package com.liulichaoxi.earthscore.logging;

import net.minecraft.nbt.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import java.io.IOException;
import java.util.*;

public final class WellLogReportNetwork {
    private static final Map<ServerPlayer,Long> LAST_OPEN=new WeakHashMap<>();
    public record Document(byte[] bytes) implements CustomPacketPayload {
        public static final Type<Document> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("earths_core","well_log_document"));
        public Document{if(bytes.length>KnownSectionNetwork.MAX_PAYLOAD)throw new IllegalArgumentException("Report too large");bytes=bytes.clone();}
        public static final StreamCodec<RegistryFriendlyByteBuf,Document> CODEC=StreamCodec.of((b,p)->b.writeByteArray(p.bytes),b->new Document(b.readByteArray(KnownSectionNetwork.MAX_PAYLOAD)));
        public Type<Document> type(){return TYPE;}
    }
    private WellLogReportNetwork(){}
    public static void open(ServerPlayer player,WellLogRun run){
        var level=player.serverLevel();if(!level.getServer().isSameThread()||player.isSpectator()||!player.isAlive()
                ||run.state()!=WellLogRun.State.COMPLETE||run.printedReport().isEmpty()
                ||!run.dimension.equals(level.dimension().location())||WellLogSavedData.get(level).run(run.id).orElse(null)!=run)return;
        long now=level.getGameTime();var last=LAST_OPEN.get(player);if(last!=null&&now>=last&&now-last<10)return;
        // Never expose the tool/operator/device ledger as if it were geological evidence.
        var tag=new CompoundTag();tag.putUUID("run",run.id);tag.putUUID("well",run.well);tag.putLong("pos",run.wellPos.asLong());
        tag.putString("dimension",run.dimension.toString());tag.putInt("targetDepth",run.targetDepth);tag.putInt("generationVersion",run.generationVersion);
        tag.putInt("deepCrustVersion",run.deepCrustVersion);tag.putInt("measurementVersion",run.measurementVersion);tag.putLong("completedAt",run.completedAt());
        tag.putLong("energyPaid",run.energyPaid()+run.printingEnergyPaid());tag.putInt("waterPaid",run.waterPaid());tag.putInt("wearPaid",run.wearPaid());
        var points=new ListTag();run.points().forEach(p->points.add(p.save()));tag.put("points",points);
        try{PacketDistributor.sendToPlayer(player,new Document(KnownSectionNetwork.encode(tag)));LAST_OPEN.put(player,now);}
        catch(IOException failure){throw new IllegalStateException("Bounded acquired report could not be encoded",failure);}
    }
    public static void register(RegisterPayloadHandlersEvent event){
        event.registrar("1").playToClient(Document.TYPE,Document.CODEC,(packet,context)->{
            try{
                var tag=KnownSectionNetwork.decode(packet.bytes);
                if(!tag.hasUUID("run")||!tag.hasUUID("well")||tag.getList("points",Tag.TAG_COMPOUND).size()>WellLogRun.MAX_POINTS)return;
                com.liulichaoxi.earthscore.client.WellLogReportScreen.open(tag);
            }catch(IOException|RuntimeException ignored){/* A malformed document never opens a trusted evidence view. */}
        });
    }
}
