package dev.hoi.client.mixin.atlas;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.hoi.client.map.MapCountryNameRender;
import net.minecraft.client.gui.font.GlyphRenderTypes;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GlyphRenderTypes.class)
public abstract class AtlasCountryNameGlyphs {
    @ModifyReturnValue(method = "createForColorTexture", at = @At("RETURN"))
    private static GlyphRenderTypes hoi$smoothCountryNames(GlyphRenderTypes original, Identifier page) {
        return MapCountryNameRender.smooth(original, page);
    }
}
