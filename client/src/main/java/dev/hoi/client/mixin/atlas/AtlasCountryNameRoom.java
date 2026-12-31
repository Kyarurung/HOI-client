package dev.hoi.client.mixin.atlas;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.font.GlyphInfo;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.hoi.client.map.MapCountryNameRender;
import net.minecraft.client.gui.font.FontTexture;
import net.minecraft.client.gui.font.GlyphRenderTypes;
import net.minecraft.client.gui.font.glyphs.BakedSheetGlyph;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FontTexture.class)
public abstract class AtlasCountryNameRoom {
    @WrapOperation(method = "add", at = @At(value = "NEW", target = "net/minecraft/client/gui/font/glyphs/BakedSheetGlyph"))
    private BakedSheetGlyph hoi$edgeRoom(GlyphInfo info, GlyphRenderTypes types, GpuTextureView page, float u0, float u1, float v0, float v1,
            float left, float right, float up, float down, Operation<BakedSheetGlyph> original) {
        if (!MapCountryNameRender.outlined(types)) return original.call(info, types, page, u0, u1, v0, v1, left, right, up, down);
        float u = MapCountryNameRender.EDGE_ROOM / (float) page.getWidth(0), v = MapCountryNameRender.EDGE_ROOM / (float) page.getHeight(0);
        float x = u * (right - left) / (u1 - u0), y = v * (down - up) / (v1 - v0);
        return original.call(info, types, page, u0 - u, u1 + u, v0 - v, v1 + v, left - x, right + x, up - y, down + y);
    }
}
