package dev.hoi.client.gametest;

import dev.hoi.client.ui.UiAssets;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(UiAssets.class)
abstract class GametestButtonArt {
    @Inject(method = "missingButton", at = @At("HEAD"))
    private static void hoi$rejectMissing(GuiGraphicsExtractor g, String label, String path, int x, int y, int w, int h, CallbackInfo info) {
        throw new AssertionError("A button must be drawn from an original picture: " + label + " (" + path + ")");
    }
}
