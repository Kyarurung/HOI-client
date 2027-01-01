package dev.hoi.client.mixin.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class GuiLevelChange {
    @Inject(method = "setLevel", at = @At("HEAD"))
    private void hoiKeepHud(ClientLevel level, CallbackInfo callback) {
        dev.hoi.client.map.commander.CommanderHud.retain();
        if (((Minecraft)(Object)this).level != null) dev.hoi.client.loading.LoadingScreen.travel();
    }
}
