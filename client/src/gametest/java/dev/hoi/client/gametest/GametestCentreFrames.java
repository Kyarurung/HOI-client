package dev.hoi.client.gametest;

import com.mojang.blaze3d.platform.NativeImage;
import dev.hoi.client.ui.hud.HudCentreFrames;
import java.util.Locale;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.impl.client.gametest.context.ClientGameTestContextImpl;
import net.fabricmc.fabric.impl.client.gametest.screenshot.TestScreenshotCommonOptionsImpl;
import net.fabricmc.fabric.impl.client.gametest.screenshot.TestScreenshotOptionsImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientGameTestContextImpl.class)
abstract class GametestCentreFrames {
    @Shadow private static int screenshotCounter;
    @Inject(method = "doTakeScreenshot", at = @At("HEAD"))
    private void hoi$takeWithoutText(TestScreenshotCommonOptionsImpl<?> options, Function<NativeImage, ?> done, CallbackInfoReturnable<?> info) {
        if (!HudCentreFrames.ON || !(options instanceof TestScreenshotOptionsImpl named)) return;
        String name = (options.counterPrefix ? String.format(Locale.ROOT, "%04d_", screenshotCounter) : "") + named.name;
        ((ClientGameTestContext) this).runOnClient(client -> HudCentreFrames.take(client, name));
    }
}
