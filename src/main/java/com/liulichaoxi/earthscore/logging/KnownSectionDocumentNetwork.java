package com.liulichaoxi.earthscore.logging;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import java.io.IOException;
import java.util.*;

/** One-way server-resolved archive reading; the item cannot inject an interpretation into the client. */
public final class KnownSectionDocumentNetwork {
    private static final Map<ServerPlayer,Long> LAST_OPEN=new WeakHashMap<>();
    public record Document(byte[] bytes) implements CustomPacketPayload {
        public static final Type<Document> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("earths_core","known_section_document"));
        public Document{if(bytes.length>KnownSectionNetwork.MAX_PAYLOAD)throw new IllegalArgumentException("Document too large");bytes=bytes.clone();}
        public static final StreamCodec<RegistryFriendlyByteBuf,Document> CODEC=StreamCodec.of((b,p)->b.writeByteArray(p.bytes),b->new Document(b.readByteArray(KnownSectionNetwork.MAX_PAYLOAD)));
        public Type<Document> type(){return TYPE;}
    }
    private KnownSectionDocumentNetwork(){}
    public static void open(ServerPlayer player,ItemStack item){
        if(!player.isAlive()||player.isSpectator()||!player.serverLevel().getServer().isSameThread())return;
        var record=KnownSectionDocuments.resolve(player.serverLevel(),item);if(record.isEmpty())return;
        long now=player.serverLevel().getGameTime();var last=LAST_OPEN.get(player);if(last!=null&&now>=last&&now-last<10)return;
        try{PacketDistributor.sendToPlayer(player,new Document(KnownSectionNetwork.encode(record.get())));LAST_OPEN.put(player,now);}
        catch(IOException tooLarge){throw new IllegalStateException("Saved interpretation exceeded its bounded format",tooLarge);}
    }
    public static void register(RegisterPayloadHandlersEvent event){
        event.registrar("1").playToClient(Document.TYPE,Document.CODEC,(packet,context)->{
            try{var record=KnownSectionNetwork.decode(packet.bytes);if(record.getInt("schemaVersion")!=KnownSectionDocuments.SCHEMA||!record.hasUUID("id")||!record.contains("snapshot"))return;
                com.liulichaoxi.earthscore.client.KnownSectionDocumentScreen.open(record);
            }catch(IOException|RuntimeException ignored){/* Invalid references do not become evidence. */}
        });
    }
}
