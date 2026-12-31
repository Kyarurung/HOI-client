package dev.hoi.client.gametest;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.hoi.client.ui.hud.HudWarRibbon;
import dev.hoi.client.ui.hud.HudWarRibbonRenderTest;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(HudWarRibbon.class)
abstract class GametestWarRibbon {
    @Inject(method = "draw", at = @At("HEAD"), cancellable = true)
    private static void hoi$vanillaGlyphs(GuiGraphicsExtractor graphics, FormattedCharSequence line, int x, int y, CallbackInfoReturnable<Boolean> info) {
        if (HudWarRibbonRenderTest.still) info.setReturnValue(false);
    }
    @WrapOperation(method = "draw", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Util;getMillis()J"))
    private static long hoi$clock(Operation<Long> original) {
        return HudWarRibbonRenderTest.millis < 0 ? original.call() : HudWarRibbonRenderTest.millis;
    }
}
