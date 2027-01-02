package dev.hoi.client.mixin.atlas;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.hoi.client.map.MapLabelText;
import dev.hoi.client.ui.UiNativeFont;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GlyphSource;
import net.minecraft.network.chat.FontDescription;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Font.class)
public abstract class AtlasLabelFont {
    @ModifyReturnValue(method = "getGlyphSource", at = @At("RETURN"))
    private GlyphSource hoi$labels(GlyphSource original, FontDescription font) {
        return MapLabelText.FONT.equals(font) ? UiNativeFont.VCR02_18.source() : original;
    }
}
