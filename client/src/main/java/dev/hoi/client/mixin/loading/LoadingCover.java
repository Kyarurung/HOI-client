package dev.hoi.client.mixin.loading;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.hoi.client.loading.LoadingScreen;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.toasts.ToastManager;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.client.gui.screens.Overlay;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(Gui.class)
public abstract class LoadingCover {
    @Shadow @Final private Minecraft minecraft;
    @Shadow @Final private GuiRenderState guiRenderState;
    @Shadow private Overlay overlay;
    @Shadow public abstract void setOverlay(Overlay overlay);
    @WrapMethod(method = "extractRenderState")
    private void hoiCover(DeltaTracker delta, boolean level, boolean resources, Operation<Void> original) {
        if (!LoadingScreen.update()) {
            original.call(delta, level, resources);
            return;
        }
        var window = minecraft.getWindow();
        int mx = (int)minecraft.mouseHandler.getScaledXPos(window), my = (int)minecraft.mouseHandler.getScaledYPos(window);
        float ticks = delta.getGameTimeDeltaTicks();
        if (overlay != null) {
            guiRenderState.reset();
            overlay.extractRenderState(new GuiGraphicsExtractor(minecraft, guiRenderState, -1, -1), -1, -1, ticks);
            if (overlay instanceof LoadingOverlay loading && ((LoadingReload)loading).hoiFinished() > -1) setOverlay(null);
        }
        guiRenderState.reset();
        var g = new GuiGraphicsExtractor(minecraft, guiRenderState, mx, my);
        LoadingScreen.draw(g, mx, my, ticks);
        g.applyCursor(window);
    }
    @Redirect(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/toasts/ToastManager;update()V"))
    private void hoiKeepToasts(ToastManager toasts) { if (!LoadingScreen.covers()) toasts.update(); }
}
