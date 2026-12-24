package dev.hoi.client.input;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ToggleKeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import java.util.List;
import java.util.function.Predicate;

public final class InputSidebarMovement {
    public interface InputMovementScreen {
        boolean allowsMovement();
        default int unitHudLeft(){return Integer.MAX_VALUE;}
        default boolean covers(double x,double y){return false;}
        default void drawOver(GuiGraphicsExtractor g,int mx,int my){}
    }
    public static void register() {
        net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof InputMovementScreen sidebar)
                net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.afterExtract(screen).register((current, g, mx, my, delta) -> sidebar.drawOver(g, mx, my));
        });
    }
    private static boolean controlled;
    private InputSidebarMovement() {}
    private static List<KeyMapping> keys(Minecraft client) {
        var o = client.options;
        return List.of(o.keyUp, o.keyDown, o.keyLeft, o.keyRight, o.keyJump, o.keyShift, o.keySprint);
    }
    public static boolean consumes(Minecraft client, KeyEvent event) {
        return keys(client).stream().anyMatch(key -> key.matches(event));
    }
    public static void tick(Minecraft client) {
        boolean allowed = client.player != null && client.isWindowActive() && client.gui.overlay() == null
                && (client.gui.screen() instanceof InputMovementScreen screen && screen.allowsMovement()
                || client.gui.screen() instanceof dev.hoi.client.screen.peace.PeaceScreen peace && peace.allowsMovement());
        if (allowed) {
            controlled = true;
            apply(client, key -> {
                var bound = InputConstants.getKey(key.saveString());
                return bound.getType() == InputConstants.Type.KEYBOARD && bound.getValue() >= 0
                        && InputConstants.isKeyDown(bound.getValue());
            });
        } else release(client);
    }
    static void apply(Minecraft client, Predicate<KeyMapping> pressed) {
        for (var key : keys(client)) {
            boolean down = pressed.test(key);
            if (key instanceof ToggleKeyMapping toggle) toggle.shouldRestoreStateOnScreenClosed();
            if (key.isDown() == down) continue;
            key.setDown(down);
            if (!down && key.isDown()) key.setDown(true);
        }
    }
    public static void release(Minecraft client) {
        if (controlled) { apply(client, key -> false); controlled = false; }
    }
}
