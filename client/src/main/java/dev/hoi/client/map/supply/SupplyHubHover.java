package dev.hoi.client.map.supply;

import dev.hoi.client.loading.LoadingScreen;
import dev.hoi.client.screen.map.MapCursor;
import dev.hoi.client.ui.hud.HudVisibility;
import dev.hoi.client.ui.tooltip.Tooltips;
import dev.hoi.protocol.map.MapSupplyHover;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Util;

public final class SupplyHubHover {
    public static final long DELAY_MILLIS = 1000;
    public static Consumer<MapSupplyHover.Request> queryObserver;
    private static boolean pointing, range, asked;
    private static double x, y, z;
    private static long sequence, first, since;
    private static int delay;
    private static String target = "", text = "", delayed = "";
    private SupplyHubHover() {}
    public static void register() {
        MapSupplyHover.registerPayloadTypes();
        ClientPlayNetworking.registerGlobalReceiver(MapSupplyHover.Tooltip.TYPE, (packet, context) -> accept(packet));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (LoadingScreen.shown()) reset();
            else if (client.gui.screen() != null && !client.gui.hud.isHidden() && HudVisibility.world()) tick();
            else if (pointing || range || asked) close();
        });
        HudVisibility.register("hoi:supply_hub", (x, y) -> false, (g, mx, my) -> {
            var client = Minecraft.getInstance();
            if (client.gui.screen() == null) return;
            update(client, mx, my, g.guiWidth(), g.guiHeight(), mx >= 0 && !(HudVisibility.base() instanceof MapCursor cursor && cursor.selecting()));
            draw(g, dev.hoi.client.ui.UiNativeFont.VCR02_14.font(), mx, my, g.guiWidth(), g.guiHeight());
        });
    }
    public static boolean supplyMap(Minecraft client) {
        return client.level != null && client.level.dimension().identifier().toString().startsWith("hoi:atlas_supply_");
    }
    public static void reset() {
        range = asked = false; clear(); delay = 0;
    }
    private static void clear() {
        if (pointing) delay = Math.min(delay, 2);
        pointing = false; x = y = z = 0; first = sequence + 1; target = ""; text = ""; delayed = "";
    }
    public static void close() {
        boolean open = asked;
        reset();
        if (open && ready()) send();
    }
    public static void update(Minecraft client, int mouseX, int mouseY, int width, int height, boolean available) {
        if (!supplyMap(client)) { reset(); return; }
        range(client.hasShiftDown());
        if (!available || !client.options.getCameraType().isFirstPerson()) { clear(); return; }
        var matrix = client.gameRenderer.mainCamera().getViewRotationProjectionMatrix(new org.joml.Matrix4f()).invert();
        var ray = matrix.transformProject(new org.joml.Vector3f((float)(mouseX / (double)width * 2 - 1), (float)(1 - mouseY / (double)height * 2), 1)).normalize();
        if (ray.y >= -.00001) { clear(); return; }
        point(ray.x, ray.y, ray.z);
    }
    public static void point(double nextX, double nextY, double nextZ) {
        if (!pointing || Math.abs(nextX - x) + Math.abs(nextY - y) + Math.abs(nextZ - z) > 1e-5) { first = sequence + 1; delay = Math.min(delay, 2); }
        x = nextX; y = nextY; z = nextZ; pointing = true;
    }
    public static void range(boolean held) {
        if (held != range) { first = sequence + 1; delay = Math.min(delay, 2); }
        range = held;
    }
    public static void tick() {
        if (!pointing && !range && !asked || --delay > 0) return;
        if (ready()) send(); else reset();
    }
    private static boolean ready() { return queryObserver != null || ClientPlayNetworking.canSend(MapSupplyHover.Request.TYPE); }
    private static void send() {
        var packet = new MapSupplyHover.Request(++sequence, x, y, z, range);
        delay = 3; asked = pointing || range;
        if (queryObserver != null) queryObserver.accept(packet); else ClientPlayNetworking.send(packet);
    }
    public static void accept(MapSupplyHover.Tooltip packet) {
        if (packet.sequence() < first || packet.sequence() > sequence) return;
        if (!packet.target().equals(target)) since = Util.getMillis();
        target = packet.target(); text = packet.text(); delayed = packet.delayed(); delay = 10;
    }
    public static String target() { return target; }
    public static String text() {
        if (text.isEmpty()) return "";
        return delayed.isEmpty() || Util.getMillis() - since < DELAY_MILLIS ? text : text + "\n\n" + delayed;
    }
    public static void draw(GuiGraphicsExtractor graphics, Font font, int mouseX, int mouseY, int width, int height) {
        String value = text();
        if (!value.isEmpty()) Tooltips.drawSourceScrollable(graphics, value, mouseX, mouseY, width, height, 0);
    }
}
