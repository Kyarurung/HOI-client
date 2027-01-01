package dev.hoi.client.mixin.input;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.hoi.client.ui.UiPanelSlide;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(MouseHandler.class)
public abstract class InputPanelSlide {
    private static MouseButtonEvent hoiMoved(MouseButtonEvent event, UiPanelSlide.SlidePointer pointer) {
        return new MouseButtonEvent(pointer.x(), pointer.y(), event.buttonInfo());
    }
    @WrapOperation(method = "onButton", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;mouseClicked(Lnet/minecraft/client/input/MouseButtonEvent;Z)Z"))
    private boolean hoiClicked(Screen screen, MouseButtonEvent event, boolean twice, Operation<Boolean> original) {
        var pointer = UiPanelSlide.pointer(event.x(), event.y());
        return pointer.blocked() || original.call(screen, hoiMoved(event, pointer), twice);
    }
    @WrapOperation(method = "onButton", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;mouseReleased(Lnet/minecraft/client/input/MouseButtonEvent;)Z"))
    private boolean hoiReleased(Screen screen, MouseButtonEvent event, Operation<Boolean> original) {
        return original.call(screen, hoiMoved(event, UiPanelSlide.pointer(event.x(), event.y())));
    }
    @WrapOperation(method = "handleAccumulatedMovement", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;mouseDragged(Lnet/minecraft/client/input/MouseButtonEvent;DD)Z"))
    private boolean hoiDragged(Screen screen, MouseButtonEvent event, double dx, double dy, Operation<Boolean> original) {
        return original.call(screen, hoiMoved(event, UiPanelSlide.pointer(event.x(), event.y())), dx, dy);
    }
    @WrapOperation(method = "onScroll", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;mouseScrolled(DDDD)Z"))
    private boolean hoiScrolled(Screen screen, double x, double y, double horizontal, double vertical, Operation<Boolean> original) {
        var pointer = UiPanelSlide.pointer(x, y);
        return pointer.blocked() || original.call(screen, pointer.x(), pointer.y(), horizontal, vertical);
    }
}
