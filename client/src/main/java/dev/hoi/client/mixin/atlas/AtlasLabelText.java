package dev.hoi.client.mixin.atlas;

import dev.hoi.client.map.MapCountryNameVisibility;
import dev.hoi.client.map.MapLabelText;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(targets = "net.minecraft.client.renderer.entity.DisplayRenderer$TextDisplayRenderer")
public abstract class AtlasLabelText {
    @ModifyVariable(method = "splitLines", at = @At("HEAD"), argsOnly = true)
    private Component hoi$originalFont(Component text) {
        return MapCountryNameVisibility.atlas(Minecraft.getInstance().level) ? MapLabelText.original(text) : text;
    }
}
