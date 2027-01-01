package dev.hoi.client.mixin.loading;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.hoi.client.loading.LoadingScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ClientPacketListener.class)
public abstract class LoadingLevel {
    @Unique private static boolean hoiKeeps(Minecraft client) {
        var screen = client.gui.screen();
        return LoadingScreen.keeps(screen) && !(screen instanceof AbstractContainerScreen) && !(screen instanceof DeathScreen);
    }
    @WrapOperation(method = "startWaitingForNewLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/ChatComponent;preserveCurrentChatScreen()V"))
    private void hoiKeepChat(ChatComponent chat, Operation<Void> original) { if (!hoiKeeps(Minecraft.getInstance())) original.call(chat); }
    @WrapOperation(method = "startWaitingForNewLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;setScreenAndShow(Lnet/minecraft/client/gui/screens/Screen;)V"))
    private void hoiKeepScreen(Minecraft client, Screen screen, Operation<Void> original) { if (!hoiKeeps(client)) original.call(client, screen); }
}
