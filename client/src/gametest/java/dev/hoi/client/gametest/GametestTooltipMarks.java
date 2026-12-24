package dev.hoi.client.gametest;

import dev.hoi.protocol.ProtocolTooltip;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Font.class)
abstract class GametestTooltipMarks {
    @Inject(method = "prepareText(Ljava/lang/String;FFIZI)Lnet/minecraft/client/gui/Font$PreparedText;", at = @At("HEAD"))
    private void hoi$rejectMark(String text, float x, float y, int color, boolean shadow, int background, CallbackInfoReturnable<Font.PreparedText> info) {
        if (text.contains(ProtocolTooltip.DELAYED)) throw new AssertionError("The delay mark must never be drawn: " + text);
    }
    @Inject(method = "prepareText(Lnet/minecraft/util/FormattedCharSequence;FFIZZI)Lnet/minecraft/client/gui/Font$PreparedText;", at = @At("HEAD"))
    private void hoi$rejectMark(FormattedCharSequence text, float x, float y, int color, boolean shadow, boolean empty, int background, CallbackInfoReturnable<Font.PreparedText> info) {
        text.accept((index, style, code) -> {
            if (code == ProtocolTooltip.DELAYED.codePointAt(0) && style.getFont().equals(FontDescription.DEFAULT)) {
                var line = new StringBuilder();
                text.accept((i, s, c) -> { line.appendCodePoint(c); return true; });
                throw new AssertionError("The delay mark must never be drawn: " + line);
            }
            return true;
        });
    }
}
