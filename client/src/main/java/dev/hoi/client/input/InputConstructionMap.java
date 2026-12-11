package dev.hoi.client.input;

import dev.hoi.protocol.industry.IndustryConstructionPayloads;
import dev.hoi.protocol.map.MapModePayloads;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;

public final class InputConstructionMap {
    private InputConstructionMap() {}
    private static boolean available(Minecraft client) {
        if (client.player == null || client.level == null || client.gui.screen() != null
                || !ClientPlayNetworking.canSend(IndustryConstructionPayloads.CancelMap.TYPE)) return false;
        return client.level.dimension().identifier().toString().startsWith("hoi:atlas_construction_");
    }
    public static boolean place(Minecraft client) {
        if (!available(client) || !ClientPlayNetworking.canSend(MapModePayloads.Use.TYPE)) return false;
        ClientPlayNetworking.send(MapModePayloads.Use.INSTANCE);
        return true;
    }
    public static boolean cancel(Minecraft client) {
        if (!available(client)) return false;
        ClientPlayNetworking.send(IndustryConstructionPayloads.CancelMap.INSTANCE);
        return true;
    }
}
