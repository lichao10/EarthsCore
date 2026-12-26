package com.liulichaoxi.earthscore.logging;

import com.liulichaoxi.earthscore.menu.EngineeringMenu;
import com.liulichaoxi.earthscore.registry.ModContent;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.saveddata.SavedData;
import java.io.*;
import java.util.*;

/** Immutable, paid interpretations of acquired evidence. Source worlds/columns are never serialized here. */
public final class KnownSectionDocuments extends SavedData {
    public static final String ITEM_TAG="earths_core_known_section";
    public static final int SCHEMA=1,MAX_DOCUMENTS=256,PRINT_FE=2000;
    public enum Result { NONE,SEALED,MISSING_EVIDENCE,MISSING_BINDER,NO_POWER,OUTPUT_FULL,ALREADY_SEALED,CAPACITY }
    private final Map<UUID,CompoundTag> documents=new LinkedHashMap<>();
    public static KnownSectionDocuments get(ServerLevel level){return level.getServer().overworld().getDataStorage().computeIfAbsent(new Factory<>(KnownSectionDocuments::new,KnownSectionDocuments::load),"earths_core_known_section_documents");}
    public int size(){return documents.size();}
    public Optional<CompoundTag> document(UUID id){return Optional.ofNullable(documents.get(id)).map(CompoundTag::copy);}
    public static boolean sufficient(KnownSectionBuilder.Section section){
        return section.left().points().size()>=2&&section.right().points().size()>=2
            &&!section.left().samples().isEmpty()&&!section.right().samples().isEmpty()&&!section.surveys().isEmpty();
    }
    /** Access.request has already authenticated this exact menu and reconstructed its current known sources. */
    public static Result seal(ServerPlayer player,KnownSectionAccess.Snapshot snapshot){
        if(snapshot==null||!(player.containerMenu instanceof EngineeringMenu menu)||!menu.stillValid(player)||menu.viewer!=player
                ||menu.machine.getLevel()!=player.serverLevel()||!player.serverLevel().getServer().isSameThread()||!player.isAlive()||player.isSpectator()
                ||!player.serverLevel().dimension().equals(net.minecraft.world.level.Level.OVERWORLD)
                ||!(menu.kind()==com.liulichaoxi.earthscore.machine.MachineKind.GEOLOGICAL_TERMINAL||menu.kind()==com.liulichaoxi.earthscore.machine.MachineKind.ENGINEERING_CONSOLE))return Result.MISSING_EVIDENCE;
        if(!sufficient(snapshot.section()))return Result.MISSING_EVIDENCE;
        var data=get(player.serverLevel());UUID id;
        try{id=identity(snapshot.section().save());}
        catch(IOException tooLarge){return Result.CAPACITY;}
        if(data.documents.containsKey(id))return Result.ALREADY_SEALED;
        if(data.documents.size()>=MAX_DOCUMENTS)return Result.CAPACITY;
        // A completed original research dossier is not a blank binder and cannot be consumed.
        int binder=-1;for(int slot=0;slot<player.getInventory().getContainerSize();slot++){
            var stack=player.getInventory().getItem(slot);var root=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
            if(stack.is(ModContent.PROJECT_DOSSIER)&&!root.contains("earths_core_dossier")&&!root.contains(ITEM_TAG)){binder=slot;break;}
        }
        if(binder<0)return Result.MISSING_BINDER;
        var host=menu.machine;int fee=com.liulichaoxi.earthscore.machine.MachineBlockEntity.powerCost(PRINT_FE);
        if(host.energy.getEnergyStored()<fee)return Result.NO_POWER;
        var out=new ItemStack(ModContent.PROJECT_DOSSIER.get());var reference=new CompoundTag();reference.putInt("schemaVersion",SCHEMA);reference.putUUID("id",id);
        var root=new CompoundTag();root.put(ITEM_TAG,reference);out.set(DataComponents.CUSTOM_DATA,CustomData.of(root));out.set(DataComponents.CUSTOM_NAME,Component.translatable("gui.earths_core.section_document"));
        if(!host.canAcceptOutputs(out))return Result.OUTPUT_FULL;
        var record=new CompoundTag();record.putInt("schemaVersion",SCHEMA);record.putUUID("id",id);record.putUUID("creator",player.getUUID());
        record.putLong("sealedAt",Math.max(1,player.serverLevel().getGameTime()));record.putInt("printingEnergyPaid",fee);record.put("snapshot",snapshot.save());
        // One main-thread transaction: all evidence, supplies and whole output capacity were checked before mutation.
        data.documents.put(id,record);data.setDirty();host.energy.consume(fee);player.getInventory().removeItem(binder,1);host.addOutput(out);host.setChanged();
        return Result.SEALED;
    }
    public static Optional<CompoundTag> resolve(ServerLevel level,ItemStack stack){
        if(!stack.is(ModContent.PROJECT_DOSSIER))return Optional.empty();var ref=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getCompound(ITEM_TAG);
        if(ref.getInt("schemaVersion")!=SCHEMA||!ref.hasUUID("id"))return Optional.empty();return get(level).document(ref.getUUID("id"));
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider lookup){tag.putInt("schemaVersion",SCHEMA);var list=new ListTag();documents.values().forEach(d->list.add(d.copy()));tag.put("documents",list);return tag;}
    public static KnownSectionDocuments load(CompoundTag tag,HolderLookup.Provider lookup){
        if(tag.getInt("schemaVersion")!=SCHEMA||!(tag.get("documents") instanceof ListTag list)||list.size()>MAX_DOCUMENTS
                ||!list.isEmpty()&&list.getElementType()!=Tag.TAG_COMPOUND)throw new IllegalArgumentException("Unsupported known-section archive; refusing to overwrite evidence");
        var data=new KnownSectionDocuments();
        for(var value:list){var row=(CompoundTag)value;
            if(row.getInt("schemaVersion")!=SCHEMA||!row.hasUUID("id")||!row.hasUUID("creator")||row.getLong("sealedAt")<1
                    ||row.getInt("printingEnergyPaid")<1||!row.contains("snapshot",Tag.TAG_COMPOUND)||data.documents.containsKey(row.getUUID("id")))throw new IllegalArgumentException("Invalid known-section document");
            var section=row.getCompound("snapshot").getCompound("section");
            try{if(section.getInt("schemaVersion")!=KnownSectionBuilder.SCHEMA||!section.getBoolean("unconstrainedBackgroundUnknown")
                    ||!row.getUUID("id").equals(identity(section)))throw new IllegalArgumentException("Known-section sources changed");}
            catch(IOException tooLarge){throw new IllegalArgumentException("Oversized known-section document",tooLarge);}
            data.documents.put(row.getUUID("id"),row.copy());
        }
        return data;
    }
    /** Compound field order is not evidence. A copy/reload must keep the same document identity. */
    public static UUID identity(CompoundTag section)throws IOException{
        KnownSectionNetwork.encode(section); // Retain the supported document-size bound before hashing.
        var bytes=new ByteArrayOutputStream();canonical(section,new DataOutputStream(bytes));return UUID.nameUUIDFromBytes(bytes.toByteArray());
    }
    private static void canonical(Tag value,DataOutput out)throws IOException{
        out.writeByte(value.getId());
        if(value instanceof CompoundTag compound){var keys=new ArrayList<>(compound.getAllKeys());Collections.sort(keys);out.writeInt(keys.size());for(String key:keys){out.writeUTF(key);canonical(compound.get(key),out);}}
        else if(value instanceof ListTag list){out.writeInt(list.size());for(var child:list)canonical(child,out);}
        else value.write(out);
    }
}
