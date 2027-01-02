package dev.hoi.client.screen.lobby;

import dev.hoi.protocol.lobby.LobbyPayloads;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

final class LobbyCamera {
    static final double LOWEST = 12, OVERVIEW = 32, STEP = 4;
    private static final double NOTCH = .15, EASE = .4;
    private static double pending;
    private LobbyCamera() {}
    static void reset() { pending = 0; }
    static void scroll(Minecraft client, LobbyPayloads.State state, double notches) {
        if (client.player == null) return;
        double height = client.player.getY() - state.floor() + pending;
        pending -= notches * Math.max(2, height * NOTCH);
    }
    static double ceiling(double reach, double fov, double aspect, int width, int depth) {
        double slope = Math.tan(Math.toRadians(fov) / 2);
        double loaded = reach / (slope * Math.sqrt(1 + aspect * aspect)), whole = Math.max(depth / 2.0, width / 2.0 / aspect) / slope;
        return Math.max(OVERVIEW, Math.min(loaded, whole));
    }
    static void tick(Minecraft client, LobbyPayloads.State state) {
        var player = client.player;
        player.setYRot(180);
        player.setXRot(90);
        player.setYHeadRot(180);
        if (!client.options.getCameraType().isFirstPerson()) client.options.setCameraType(CameraType.FIRST_PERSON);
        double step = Math.abs(pending) < .05 ? pending : Math.clamp(pending * EASE, -STEP, STEP);
        pending -= step;
        var window = client.getWindow();
        double top = ceiling(client.options.getEffectiveRenderDistance() * 16 - 16, client.options.fov().get(), window.getWidth() / (double)Math.max(1, window.getHeight()), state.width(), state.depth());
        double x = Mth.clamp(player.getX(), 0, state.width()), z = Mth.clamp(player.getZ(), 0, state.depth());
        double y = Mth.clamp(player.getY() + step, state.floor() + LOWEST, state.floor() + top);
        if (y != player.getY() + step) pending = 0;
        if (x == player.getX() && y == player.getY() && z == player.getZ()) return;
        var motion = player.getDeltaMovement();
        player.setDeltaMovement(x == player.getX() ? motion.x : 0, y == player.getY() + step ? motion.y : 0, z == player.getZ() ? motion.z : 0);
        player.setPos(x, y, z);
    }
}
