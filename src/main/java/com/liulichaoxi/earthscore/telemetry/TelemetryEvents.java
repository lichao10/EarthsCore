package com.liulichaoxi.earthscore.telemetry;

import net.neoforged.neoforge.event.tick.ServerTickEvent;

public final class TelemetryEvents {
    public static void tick(ServerTickEvent.Post event){TelemetryData.get(event.getServer().overworld()).tick(event.getServer());}
    private TelemetryEvents(){}
}
