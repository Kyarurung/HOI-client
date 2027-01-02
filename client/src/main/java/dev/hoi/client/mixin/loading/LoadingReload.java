package dev.hoi.client.mixin.loading;

import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.server.packs.resources.ReloadInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LoadingOverlay.class)
public interface LoadingReload {
    @Accessor("reload") ReloadInstance hoiReload();
    @Accessor("fadeOutStart") long hoiFinished();
}
