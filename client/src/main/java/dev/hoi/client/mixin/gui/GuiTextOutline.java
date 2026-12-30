package dev.hoi.client.mixin.gui;

import dev.hoi.client.ui.UiTextOutline;
import dev.hoi.client.ui.hud.HudVisibility;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(GuiTextRenderState.class)
public abstract class GuiTextOutline {
    @Redirect(method = "ensurePrepared", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Font;prepareText(Lnet/minecraft/util/FormattedCharSequence;FFIZZI)Lnet/minecraft/client/gui/Font$PreparedText;"))
    private Font.PreparedText hoiOutline(Font font, FormattedCharSequence text, float x, float y, int color, boolean shadow, boolean empty, int background) {
        return HudVisibility.outlined() ? UiTextOutline.prepare(font, text, x, y, color, shadow, empty, background, 1f / Math.max(1, Minecraft.getInstance().getWindow().getGuiScale()))
                : font.prepareText(text, x, y, color, shadow, empty, background);
    }
}
