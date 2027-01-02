package dev.hoi.client.loading;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;

public final class LoadingInput {
    private static final Set<InputConstants.Key> HELD = new HashSet<>();
    private LoadingInput() {}
    static void reset() { HELD.clear(); }
    public static boolean swallows(InputConstants.Key key, int action) {
        if (action == InputConstants.RELEASE) return HELD.remove(key);
        if (!LoadingScreen.covers()) return HELD.contains(key);
        if (action == InputConstants.PRESS) HELD.add(key);
        return true;
    }
    public static void global(KeyEvent event, int action) {
        var client = Minecraft.getInstance();
        var key = InputConstants.getKey(event);
        if (action == InputConstants.PRESS && (client.options.keyFullscreen.matches(key) || client.options.keyScreenshot.matches(key)))
            client.handleGlobalKeyPress(key, event.hasControlDownWithQuirk());
    }
}
