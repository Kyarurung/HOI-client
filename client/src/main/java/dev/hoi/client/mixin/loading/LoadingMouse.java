package dev.hoi.client.mixin.loading;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.loading.LoadingInput;
import dev.hoi.client.loading.LoadingScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(MouseHandler.class)
public abstract class LoadingMouse {
    @Shadow private double accumulatedDX;
    @Shadow private double accumulatedDY;
    @WrapMethod(method = "onButton")
    private void hoiBlockButton(long window, MouseButtonInfo button, int action, Operation<Void> original) {
        if (window != Minecraft.getInstance().getWindow().handle() || !LoadingInput.swallows(InputConstants.Type.MOUSE.getOrCreate(button.button()), action)) original.call(window, button, action);
    }
    @WrapMethod(method = "onScroll")
    private void hoiBlockScroll(long window, double horizontal, double vertical, Operation<Void> original) { if (!LoadingScreen.covers()) original.call(window, horizontal, vertical); }
    @WrapMethod(method = "handleAccumulatedMovement")
    private void hoiBlockMovement(Operation<Void> original) {
        if (LoadingScreen.covers()) accumulatedDX = accumulatedDY = 0;
        original.call();
    }
}
