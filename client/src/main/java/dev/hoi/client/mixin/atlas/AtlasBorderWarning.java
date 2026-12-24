package dev.hoi.client.mixin.atlas;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.hoi.client.map.MapSkyRender;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Hud.class)
public abstract class AtlasBorderWarning {
    @ModifyExpressionValue(method = "extractVignette", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/border/WorldBorder;getDistanceToBorder(Lnet/minecraft/world/entity/Entity;)D"))
    private double hoi$noWarning(double distance) {
        return MapSkyRender.shown(Minecraft.getInstance().level) ? Double.MAX_VALUE : distance;
    }
}
