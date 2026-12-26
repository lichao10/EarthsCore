package com.liulichaoxi.earthscore.logging;

import com.liulichaoxi.earthscore.menu.EngineeringMenu;
import net.minecraft.nbt.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import java.io.*;
import java.util.UUID;

/** Bounded selected-well requests. Coordinates and readings always come from server-owned snapshots. */
public final class KnownSectionNetwork {
    public static final int MAX_PAYLOAD=256*1024;
    public static final UUID NONE=new UUID(0,0);
    public record Request(int menuId,int sequence,int action,UUID left,UUID right,int maxDepth) implements CustomPacketPayload {
        public static final Type<Request> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("earths_core","known_section_request"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Request> CODEC=StreamCodec.of((b,r)->{
            b.writeVarInt(r.menuId);b.writeVarInt(r.sequence);b.writeByte(r.action);b.writeUUID(r.left);b.writeUUID(r.right);b.writeVarInt(r.maxDepth);
        },b->new Request(b.readVarInt(),b.readVarInt(),b.readUnsignedByte(),b.readUUID(),b.readUUID(),b.readVarInt()));
        public Type<Request> type(){return TYPE;}
    }
    public record Snapshot(int menuId,int sequence,int status,byte[] records) implements CustomPacketPayload {
        public Snapshot{if(records.length>MAX_PAYLOAD)throw new IllegalArgumentException("Section payload exceeds its supported page");records=records.clone();}
        public static final Type<Snapshot> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("earths_core","known_section_snapshot"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Snapshot> CODEC=StreamCodec.of((b,r)->{
            b.writeVarInt(r.menuId);b.writeVarInt(r.sequence);b.writeByte(r.status);b.writeByteArray(r.records);
        },b->new Snapshot(b.readVarInt(),b.readVarInt(),b.readUnsignedByte(),b.readByteArray(MAX_PAYLOAD)));
        public Type<Snapshot> type(){return TYPE;}
    }
    private KnownSectionNetwork(){}
    public static byte[] encode(CompoundTag tag)throws IOException{
        var bytes=new ByteArrayOutputStream();
        // Bounds during writing, before allocating a giant byte array or trying to send it.
        var bounded=new OutputStream(){int size;public void write(int b)throws IOException{if(++size>MAX_PAYLOAD)throw new IOException("Section too large");bytes.write(b);}
            public void write(byte[] b,int off,int len)throws IOException{if(len>MAX_PAYLOAD-size)throw new IOException("Section too large");size+=len;bytes.write(b,off,len);}};
        NbtIo.write(tag,new DataOutputStream(bounded));return bytes.toByteArray();
    }
    public static CompoundTag decode(byte[] bytes)throws IOException{
        if(bytes.length>MAX_PAYLOAD)throw new IOException("Section too large");
        var input=new DataInputStream(new ByteArrayInputStream(bytes));
        // NBT accounts object/key overhead as well as encoded bytes. Permit that bounded overhead
        // for two full 64-point columns without changing the 256 KiB network limit.
        var result=NbtIo.read(input,NbtAccounter.create(4L*MAX_PAYLOAD));
        if(input.available()!=0)throw new IOException("Trailing section data");return result;
    }
    public static void register(RegisterPayloadHandlersEvent event){
        var registrar=event.registrar("1");
        registrar.playToServer(Request.TYPE,Request.CODEC,(request,context)->{
            if(!(context.player() instanceof ServerPlayer player)||request.sequence<1||request.action>2)return;
            KnownSectionAccess.Status status;CompoundTag records;
            if(request.action==0){var result=KnownSectionAccess.candidates(player,request.menuId);status=result.status();records=result.save();}
            else {var result=KnownSectionAccess.request(player,request.menuId,request.left,request.right,request.maxDepth);status=result.status();records=result.snapshot()==null?new CompoundTag():result.snapshot().save();
                if(request.action==2&&status==KnownSectionAccess.Status.OK)records.putInt("sealStatus",KnownSectionDocuments.seal(player,result.snapshot()).ordinal());}
            records.putInt("action",request.action);
            try{PacketDistributor.sendToPlayer(player,new Snapshot(request.menuId,request.sequence,status.ordinal(),encode(records)));}
            catch(IOException e){try{PacketDistributor.sendToPlayer(player,new Snapshot(request.menuId,request.sequence,KnownSectionAccess.Status.CAPACITY_EXCEEDED.ordinal(),encode(new CompoundTag())));}catch(IOException impossible){throw new IllegalStateException(impossible);}}
        });
        registrar.playToClient(Snapshot.TYPE,Snapshot.CODEC,(snapshot,context)->{
            if(!(context.player().containerMenu instanceof EngineeringMenu menu)||menu.containerId!=snapshot.menuId||menu.knownSectionSequence!=snapshot.sequence)return;
            try{menu.knownSectionSnapshot(snapshot.sequence,snapshot.status,decode(snapshot.records));}
            catch(IOException|RuntimeException e){menu.knownSectionSnapshot(snapshot.sequence,KnownSectionAccess.Status.CAPACITY_EXCEEDED.ordinal(),new CompoundTag());}
        });
    }
}
