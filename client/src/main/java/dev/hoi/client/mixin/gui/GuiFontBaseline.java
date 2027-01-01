package dev.hoi.client.mixin.gui;

import dev.hoi.client.ui.tooltip.TooltipKeywordIcons;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.minecraft.client.gui.Font$PreparedTextBuilder")
public abstract class GuiFontBaseline {
    @Shadow @Final private Font this$0;
    @Shadow private float y;
    @Unique private float hoiBaselineOffset;
    @Inject(method = "accept(ILnet/minecraft/network/chat/Style;I)Z", at = @At("HEAD"))
    private void hoiAlignBaseline(int index, Style style, int codePoint, CallbackInfoReturnable<Boolean> callback) {
        hoiBaselineOffset = dev.hoi.client.ui.hud.HudVisibility.text() && (codePoint >= 33 && codePoint <= 126
                && style.getFont().equals(FontDescription.DEFAULT) && dev.hoi.client.ui.UiNativeFont.of(this$0) == null && !Minecraft.getInstance().options.forceUnicodeFont().get()
                || codePoint >= 0xE000 && codePoint <= 0xF8FF && TooltipKeywordIcons.picture(style.getFont())) ? 1 : 0;
        y += hoiBaselineOffset;
    }
    @Inject(method = "accept(ILnet/minecraft/network/chat/Style;I)Z", at = @At("RETURN"))
    private void hoiRestoreBaseline(int index, Style style, int codePoint, CallbackInfoReturnable<Boolean> callback) {
        y -= hoiBaselineOffset;
    }
}
