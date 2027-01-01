package dev.hoi.client.mixin.gui;

import dev.hoi.client.ui.UiNativeFont;
import dev.hoi.client.ui.UiTextOutline;
import dev.hoi.client.ui.hud.HudVisibility;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiTextRenderState.class)
public abstract class GuiTextOutline {
    @Shadow @Final private Font font;
    @Shadow @Final public Matrix3x2fc pose;
    @Inject(method = "<init>", at = @At("RETURN"))
    private void hoiSnap(CallbackInfo callback) {
        if (UiNativeFont.of(font) != null && pose instanceof Matrix3x2f place) UiNativeFont.snap(place);
    }
    @Redirect(method = "ensurePrepared", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Font;prepareText(Lnet/minecraft/util/FormattedCharSequence;FFIZZI)Lnet/minecraft/client/gui/Font$PreparedText;"))
    private Font.PreparedText hoiOutline(Font font, FormattedCharSequence text, float x, float y, int color, boolean shadow, boolean empty, int background) {
        if (!HudVisibility.drawing()) return font.prepareText(text, x, y, color, shadow, empty, background);
        if (UiTextOutline.watch != null) UiTextOutline.watch.text(font, text, x, y, color, pose);
        return UiTextOutline.prepare(font, text, x, y, color, shadow, empty, background, 1f / Math.max(1, Minecraft.getInstance().getWindow().getGuiScale()));
    }
}
