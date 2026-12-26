package com.liulichaoxi.earthscore.menu;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import java.util.UUID;

public final class ArchiveNetwork {
    public record Request(int menuId,int action,UUID project,String text,int value,int centerX,int centerZ)implements CustomPacketPayload{
        public static final Type<Request> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("earths_core","archive_request"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Request> CODEC=StreamCodec.of((b,p)->{b.writeVarInt(p.menuId);b.writeByte(p.action);b.writeUUID(p.project);b.writeUtf(p.text,96);b.writeVarInt(p.value);b.writeInt(p.centerX);b.writeInt(p.centerZ);},b->new Request(b.readVarInt(),b.readUnsignedByte(),b.readUUID(),b.readUtf(96),b.readVarInt(),b.readInt(),b.readInt()));
        public Type<Request> type(){return TYPE;}
    }
    public record Snapshot(int menuId,CompoundTag records)implements CustomPacketPayload{
        public static final Type<Snapshot> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("earths_core","archive_snapshot"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Snapshot> CODEC=StreamCodec.of((b,p)->{b.writeVarInt(p.menuId);ByteBufCodecs.COMPOUND_TAG.encode(b,p.records);},b->new Snapshot(b.readVarInt(),ByteBufCodecs.COMPOUND_TAG.decode(b)));
        public Type<Snapshot> type(){return TYPE;}
    }
    public static void register(RegisterPayloadHandlersEvent event){
        var registrar=event.registrar("1");
        registrar.playToServer(Request.TYPE,Request.CODEC,(request,context)->{
            if(!(context.player() instanceof ServerPlayer player)||!(player.containerMenu instanceof EngineeringMenu menu)||menu.containerId!=request.menuId||!menu.stillValid(player)||!EngineeringArchive.available(menu))return;
            if(request.action==0)menu.diagnosticsRequested=false;
            if(request.action!=0&&!EngineeringArchive.apply(player,request.menuId,request.action,request.project,request.text,request.value)&&request.action<4)return;
            PacketDistributor.sendToPlayer(player,new Snapshot(menu.containerId,EngineeringArchive.snapshot(menu,request.centerX,request.centerZ,request.project)));
        });
        registrar.playToClient(Snapshot.TYPE,Snapshot.CODEC,(snapshot,context)->{
            if(context.player().containerMenu instanceof EngineeringMenu menu&&menu.containerId==snapshot.menuId)menu.archiveSnapshot(snapshot.records);
        });
    }
    private ArchiveNetwork(){}
}
