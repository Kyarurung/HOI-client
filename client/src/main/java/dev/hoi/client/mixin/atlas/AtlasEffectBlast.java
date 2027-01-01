package dev.hoi.client.mixin.atlas;

import dev.hoi.client.map.MapBlastRender;
import net.minecraft.world.entity.Display;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Display.ItemDisplay.class)
public abstract class AtlasEffectBlast {
    @Inject(method = "updateRenderSubState", at = @At("TAIL"))
    private void hoi$blast(boolean interpolate, float progress, CallbackInfo info) {
        var display = (Display.ItemDisplay) (Object) this;
        MapBlastRender.shown(display, display.itemRenderState().itemStack());
    }
}
