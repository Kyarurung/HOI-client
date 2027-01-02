package dev.hoi.client.mixin.gui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(GuiTextRenderState.class)
public interface GuiTextStateAccess {
    @Accessor("font") Font hoiFont();
    @Accessor("text") FormattedCharSequence hoiText();
    @Accessor("x") int hoiX();
    @Accessor("y") int hoiY();
    @Accessor("color") int hoiColor();
    @Accessor("backgroundColor") int hoiBackground();
    @Accessor("dropShadow") boolean hoiShadow();
    @Accessor("includeEmpty") boolean hoiEmpty();
}
