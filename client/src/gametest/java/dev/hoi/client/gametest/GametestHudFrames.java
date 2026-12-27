package dev.hoi.client.gametest;

import dev.hoi.client.ui.hud.HudFrameChecks;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
abstract class GametestHudFrames {
    @Shadow @Final private GuiRenderState guiRenderState;
    @Inject(method = "extractRenderState", at = @At("RETURN"), order = 2000)
    private void hoi$recordFrame(DeltaTracker delta, boolean drawHud, boolean drawScreen, CallbackInfo info) {
        HudFrameChecks.frame(guiRenderState);
    }
}
