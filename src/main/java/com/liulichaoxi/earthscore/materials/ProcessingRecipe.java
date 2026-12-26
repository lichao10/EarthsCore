package com.liulichaoxi.earthscore.materials;

import com.liulichaoxi.earthscore.registry.ModProcessing;
import com.mojang.serialization.*;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;
import java.util.*;

/** Data-pack recipes, shared with the client's in-mod recipe viewer. Energy is per one-second cycle. */
public record ProcessingRecipe(String machine,List<Ingredient> ingredients,ItemStack result,int energy,int time,int temperature,int pressure,boolean fieldAnalysis)implements Recipe<ProcessingInput>{
    public ProcessingRecipe(String m,List<Ingredient> i,ItemStack r,int e,int t,int temp,int p){this(m,i,r,e,t,temp,p,false);}
    public ProcessingRecipe{ingredients=List.copyOf(ingredients);if(fieldAnalysis&&!machine.equals("hpht_press"))throw new IllegalArgumentException("Field experiment requires HPHT press");if(ingredients.isEmpty()||ingredients.size()>2||energy<1||time<1||time>3600||temperature<0||pressure<0)throw new IllegalArgumentException("Invalid processing recipe");}
    public boolean matches(ProcessingInput input,Level level){
        if(!machine.equals(input.machine()))return false;
        return ingredients.size()==1?ingredients.getFirst().test(input.first())&&input.second().isEmpty():ingredients.get(0).test(input.first())&&ingredients.get(1).test(input.second());
    }
    public ItemStack assemble(ProcessingInput input,HolderLookup.Provider registries){return result.copy();}
    public boolean canCraftInDimensions(int width,int height){return width*height>=ingredients.size();}
    public ItemStack getResultItem(HolderLookup.Provider registries){return result;}
    public NonNullList<Ingredient> getIngredients(){return NonNullList.of(Ingredient.EMPTY,ingredients.toArray(Ingredient[]::new));}
    public boolean isSpecial(){return true;}
    public RecipeSerializer<?> getSerializer(){return ModProcessing.SERIALIZER.get();}
    public RecipeType<?> getType(){return ModProcessing.TYPE.get();}
    public static final class Serializer implements RecipeSerializer<ProcessingRecipe>{
        private static final MapCodec<ProcessingRecipe> CODEC=RecordCodecBuilder.mapCodec(i->i.group(
                Codec.STRING.fieldOf("machine").forGetter(ProcessingRecipe::machine),Ingredient.CODEC_NONEMPTY.listOf().fieldOf("ingredients").forGetter(ProcessingRecipe::ingredients),
                ItemStack.STRICT_CODEC.fieldOf("result").forGetter(ProcessingRecipe::result),Codec.intRange(1,64000).fieldOf("energy").forGetter(ProcessingRecipe::energy),
                Codec.intRange(1,3600).fieldOf("time").forGetter(ProcessingRecipe::time),Codec.intRange(0,7000).optionalFieldOf("temperature",0).forGetter(ProcessingRecipe::temperature),
                Codec.intRange(0,400000).optionalFieldOf("pressure",0).forGetter(ProcessingRecipe::pressure),Codec.BOOL.optionalFieldOf("field_analysis",false).forGetter(ProcessingRecipe::fieldAnalysis)).apply(i,ProcessingRecipe::new));
        public MapCodec<ProcessingRecipe> codec(){return CODEC;}
        public StreamCodec<RegistryFriendlyByteBuf,ProcessingRecipe> streamCodec(){return StreamCodec.of(Serializer::write,Serializer::read);}
        private static void write(RegistryFriendlyByteBuf b,ProcessingRecipe r){b.writeUtf(r.machine);b.writeVarInt(r.ingredients.size());for(var in:r.ingredients)Ingredient.CONTENTS_STREAM_CODEC.encode(b,in);ItemStack.STREAM_CODEC.encode(b,r.result);b.writeVarInt(r.energy);b.writeVarInt(r.time);b.writeVarInt(r.temperature);b.writeVarInt(r.pressure);b.writeBoolean(r.fieldAnalysis);}
        private static ProcessingRecipe read(RegistryFriendlyByteBuf b){String m=b.readUtf();int n=b.readVarInt();if(n<1||n>2)throw new IllegalArgumentException("Invalid ingredient count");List<Ingredient> input=new ArrayList<>();for(int i=0;i<n;i++)input.add(Ingredient.CONTENTS_STREAM_CODEC.decode(b));return new ProcessingRecipe(m,input,ItemStack.STREAM_CODEC.decode(b),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readBoolean());}
    }
}
