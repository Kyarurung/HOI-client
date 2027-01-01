package dev.hoi.client.mixin.loading;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.loading.LoadingInput;
import dev.hoi.client.loading.LoadingScreen;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.PreeditEvent;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(KeyboardHandler.class)
public abstract class LoadingKeys {
    @WrapMethod(method = "keyPress")
    private void hoiBlockKey(long window, int action, KeyEvent event, Operation<Void> original) {
        if (window != Minecraft.getInstance().getWindow().handle() || !LoadingInput.swallows(InputConstants.getKey(event), action)) original.call(window, action, event);
        else LoadingInput.global(event, action);
    }
    @WrapMethod(method = "charTyped")
    private void hoiBlockText(long window, CharacterEvent event, Operation<Void> original) { if (!LoadingScreen.blocks()) original.call(window, event); }
    @WrapMethod(method = "textEditing")
    private void hoiBlockEditing(long window, PreeditEvent event, Operation<Void> original) { if (!LoadingScreen.blocks()) original.call(window, event); }
}
