package dev.hoi.client.ui.hud;

import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.audio.AudioUiSounds;
import dev.hoi.client.map.commander.CommanderHud;
import dev.hoi.client.ui.UiAssets;
import dev.hoi.client.ui.industry.IndustryEquipmentDesigns;
import dev.hoi.client.ui.tooltip.Tooltips;
import dev.hoi.protocol.commander.CommanderOverviewPayloads.Tab;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

public final class HudTimeControls {
    static final int DEFCON_X = 289, DEFCON_Y = 3, STEPS = 5, DATE_CENTER = 187, DATE_TOP = 20;
    public static final FontDescription CLOCK = new FontDescription.Resource(Identifier.fromNamespaceAndPath("hoi", "clock"));
    static final String PAUSE = "hud/topbar/pause_background", STEP = "hud/topbar/speed_step/";
    record HudBranch(String sprite, String label, Tab tab, int x) {}
    static final List<HudBranch> BRANCHES = List.of(new HudBranch("army", "TOPBAR_ARMY", Tab.ARMY, 124),
            new HudBranch("navy", "TOPBAR_NAVY", Tab.NAVY, 173), new HudBranch("air", "TOPBAR_AIR", Tab.AIR, 219));
    private static int resume = 1;
    private HudTimeControls() {}
    static float unit(int width) { return HudMenuBar.scale(width) / 2; }
    public static float x(int width, double bx) { return HudMenuBar.tensionLeft(width) + (float)((bx - DEFCON_X) * unit(width)); }
    public static float y(int width, double by) { return (float)((by - DEFCON_Y) * unit(width)); }
    public static int left(int width) { return (int)Math.floor(x(width, 0)); }
    static int level(String speed) { return speed.startsWith("X") ? Integer.parseInt(speed.substring(1)) : 0; }
    static int selected() {
        int level = level(ClientCampaignHud.clock().speed());
        if (level > 0) resume = level;
        return resume;
    }
    public static void reset() { resume = 1; }
    static int litSteps() { return (selected() + 1) / 2; }
    static boolean control() { return ClientCampaignHud.clock().control(); }
    static void select(int target) {
        if (target == selected()) return;
        if (level(ClientCampaignHud.clock().speed()) > 0) speed(target);
        else resume = target;
    }
    static void pause() {
        int current = level(ClientCampaignHud.clock().speed());
        speed(current > 0 ? 0 : selected());
    }
    static void draw(GuiGraphicsExtractor g, int width) {
        var clock = ClientCampaignHud.clock(); float k = unit(width);
        g.pose().pushMatrix();
        g.pose().translate(x(width, 0), y(width, 0));
        g.pose().scale(k, k);
        UiAssets.draw(g, "hud/topbar/overview_background", 0, 0, 289, 101);
        String pause = HudMenuBar.suffix(PAUSE);
        if (clock.speed().equals("PAUSED")) {
            double phase = Util.getMillis() % 2000 / 1000.0;
            UiAssets.draw(g, "hud/topbar/paused/frame_0" + pause, 77, 9, 206, 28);
            UiAssets.drawTinted(g, "hud/topbar/paused/frame_1" + pause, 77, 9, 206, 28, (int)Math.round((phase < 1 ? phase : 2 - phase) * 255) << 24 | 0xFFFFFF);
        } else UiAssets.draw(g, PAUSE + pause, 77, 9, 206, 28);
        int lit = litSteps();
        for (int i = 0; i < STEPS; i++) UiAssets.draw(g, "hud/topbar/speed_step/frame_" + (i >= lit ? 0 : i == STEPS - 1 ? 2 : 1) + HudMenuBar.suffix(STEP + i), 115 + 25 * i, 36, 28, 10);
        for (int direction : new int[]{-1, 1}) {
            String sprite = direction < 0 ? "hud/topbar/speed_down" : "hud/topbar/speed_up";
            UiAssets.drawTinted(g, sprite + HudMenuBar.suffix(sprite), direction < 0 ? 79 : 254, 10, 27, 27, control() ? 0xFFFFFFFF : 0xFF808080);
        }
        for (var branch : BRANCHES) {
            String sprite = "hud/topbar/" + branch.sprite() + "_button";
            UiAssets.draw(g, sprite + "/frame_0" + HudMenuBar.suffix(sprite), branch.x(), 46, 38, 38);
        }
        UiAssets.draw(g, HudMusicButton.TOGGLE + HudMenuBar.suffix(HudMusicButton.TOGGLE), 88, 48, 33, 33);
        var font = dev.hoi.client.ui.UiNativeFont.VCR02_14.font();
        var date = Component.literal(clock.date()).withStyle(style -> style.withFont(CLOCK));
        int room = font.width(Component.literal(clock.date().replaceFirst("^[0-9]+", "00")).withStyle(date.getStyle()));
        g.text(font, date, DATE_CENTER + (room - 1) / 2 - font.width(date), DATE_TOP, 0xFFFFFFFF, false);
        g.pose().popMatrix();
    }
    public static java.util.function.Consumer<String> commandObserver;
    private static void speed(int level) {
        String command = "속도 " + Math.clamp(level, 0, 10);
        var client = Minecraft.getInstance();
        if (commandObserver != null) commandObserver.accept(command);
        else if (client.player != null) client.player.connection.sendCommand(command);
    }
    static final class HudTimeButton extends Button {
        private final String control, sound, over;
        private final BooleanSupplier enabled;
        HudTimeButton(int width, double bx, double by, double bw, double bh, String label, String control, String sound, String over, BooleanSupplier enabled, OnPress press) {
            super(Math.round(x(width, bx)), Math.round(y(width, by)), Math.max(1, Math.round(x(width, bx + bw)) - Math.round(x(width, bx))),
                    Math.max(1, Math.round(y(width, by + bh)) - Math.round(y(width, by))), Component.literal(label), press, DEFAULT_NARRATION);
            this.control = control; this.sound = sound; this.over = over; this.enabled = enabled; active = enabled.getAsBoolean();
        }
        @Override public void playDownSound(net.minecraft.client.sounds.SoundManager manager) { AudioUiSounds.play(sound); }
        @Override public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
            if (active && visible && event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT && isMouseOver(event.x(), event.y())) HudMenuBar.press(control);
            return super.mouseClicked(event, doubleClick);
        }
        @Override protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float delta) {
            active = enabled.getAsBoolean();
            HudMenuBar.hover(control, isHovered() && active, over);
        }
    }
    static void register() {
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof HudVisibility.HudWindow && screen.children().stream().noneMatch(HudMenuBar.HudTabButton.class::isInstance))
                ScreenMouseEvents.allowMouseClick(screen).register((current, event) -> !ClientCampaignHud.visible() || HudVisibility.windowed(event.x(), event.y())
                        || buttons(current.width).stream().limit(3 + STEPS).noneMatch(button -> button.mouseClicked(event, false)));
        });
    }
    static List<Button> buttons(int width) {
        var result = new ArrayList<Button>();
        for (int direction : new int[]{-1, 1}) {
            var button = new HudTimeButton(width, direction < 0 ? 79 : 254, 10, 27, 27, direction < 0 ? "속도 느리게" : "속도 빠르게", direction < 0 ? "hud/topbar/speed_down" : "hud/topbar/speed_up",
                    direction < 0 ? "ui.time_down" : "ui.time_up", "ui.menu_over", HudTimeControls::control, b -> select(Math.clamp(selected() + direction, 1, 10)));
            button.setTooltip(Tooltips.createOfficer(IndustryEquipmentDesigns.tooltip(direction < 0 ? "SPEED_DECREASE" : "SPEED_INCREASE")));
            result.add(button);
        }
        result.add(new HudTimeButton(width, 106, 9, 148, 27, "일시정지", PAUSE, "ui.pause", null, HudTimeControls::control, b -> pause()));
        for (int i = 0; i < STEPS; i++) {
            int target = 2 * (i + 1);
            result.add(new HudTimeButton(width, 115 + 25 * i, 36, i == STEPS - 1 ? 28 : 25, 10, target + "배속", STEP + i, "ui.click", null, HudTimeControls::control, b -> select(target)));
        }
        for (var branch : BRANCHES) {
            var button = new HudTimeButton(width, branch.x(), 46, 38, 38, IndustryEquipmentDesigns.tooltip(branch.label() + "_DESC"), "hud/topbar/" + branch.sprite() + "_button", "ui.close", "ui.menu_over", () -> true,
                    b -> CommanderHud.toggleOverview(branch.tab()));
            button.setTooltip(Tooltips.createOfficer(HudMenuBar.topbarTooltip(branch.label())));
            result.add(button);
        }
        return result;
    }
}
