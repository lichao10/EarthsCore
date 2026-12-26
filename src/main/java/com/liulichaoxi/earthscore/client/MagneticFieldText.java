package com.liulichaoxi.earthscore.client;

import com.liulichaoxi.earthscore.telemetry.CoreMagneticField;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import java.util.Locale;

public final class MagneticFieldText {
    public static String microTesla(double nanoTesla){return String.format(Locale.ROOT,"%.1f",nanoTesla/1000.0);}
    public static Component summary(CoreMagneticField.Reading r){return Component.translatable("magnetic.earths_core.total",microTesla(r.vector().magnitudeNt()));}
    public static Component describe(CompoundTag t){
        var reading=CoreMagneticField.observation(t);if(reading.isEmpty())return Component.empty();var r=reading.get();var v=r.vector();
        return Component.translatable("magnetic.earths_core.model").copy().append("\n")
                .append(Component.translatable("magnetic.earths_core.vector",microTesla(v.xNt()),microTesla(v.yNt()),microTesla(v.zNt())))
                .append("\n").append(summary(r)).append("\n")
                .append(Component.translatable("magnetic.earths_core.error",microTesla(r.errorPerAxisNt()))).append("\n")
                .append(Component.translatable("magnetic.earths_core.synthetic"));
    }
    private MagneticFieldText(){}
}
