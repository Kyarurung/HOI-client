package dev.hoi.client.mixin.loading;

import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.multiplayer.ServerReconfigScreen;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.network.Connection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin({ClientCommonPacketListenerImpl.class, ConnectScreen.class, ServerReconfigScreen.class})
public interface LoadingConnection {
    @Accessor("connection") Connection hoiConnection();
}
