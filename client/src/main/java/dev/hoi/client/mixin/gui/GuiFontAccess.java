package dev.hoi.client.mixin.gui;

import net.minecraft.client.gui.Font;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Font.class)
public interface GuiFontAccess {
    @Accessor Font.Provider getProvider();
}
