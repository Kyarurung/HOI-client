package dev.hoi.client.map.commander;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.audio.AudioUiSounds;
import dev.hoi.client.map.commander.CommanderCounterGroups.*;
import dev.hoi.client.ui.UiAssets;
import dev.hoi.client.ui.UiText;
import dev.hoi.client.ui.hud.HudMenuBar;
import dev.hoi.client.ui.tooltip.TooltipDelay;
import dev.hoi.client.ui.tooltip.Tooltips;
import dev.hoi.protocol.commander.CommanderBattlePayloads;
import dev.hoi.protocol.commander.CommanderBattlePayloads.*;
import java.util.*;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.locale.Language;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3fc;

public final class CommanderBattleMarkers {
    public record Placed(Marker marker, float x, float y, float w, float h, float s) implements MapHit { public boolean contains(double px, double py) { return within(px, py, x, y, w, h) || marker.kind() == Kind.MISSION && marker.mission() != null && marker.mission().pride() && over(px, py, PRIDE, x - 5 * s, y - 5 * s, s * .8f); } }
    private static final String MAP = "commander/battle/map/", PRIDE = "commander/commands/nv_icon_pride/frame_0", ALERT = "unit_hud/no_orders";
    private static final double LIFT = 3.1, REACH = 8;
    private static final int RESULT_STEP = 24, MISSION_STEP = 43;
    private static final List<String> MISSIONS = List.of("patrol", "strike_force", "convoy_raid", "convoy_escort", "mines_planting", "mines_sweeping", "training", "naval_invasion_support");
    private static Markers markers;
    private static List<MapIcon> icons = List.of();
    private CommanderBattleMarkers() {}
    static void register() {
        CommanderBattlePayloads.registerPayloadTypes();
        ClientPlayNetworking.registerGlobalReceiver(Markers.TYPE, (packet, context) -> accept(packet));
    }
    public static void accept(Markers packet) { if (markers == null || packet == null || !markers.dimension().equals(packet.dimension())) CommanderUnitHud.drop(Placed.class); markers = packet; icons = packet == null ? List.of() : CommanderCounterGroups.icons(packet.markers()); }
    public static List<Placed> placed() { return CommanderUnitHud.drawn(Placed.class); }
    private static boolean shown() {
        var client = Minecraft.getInstance();
        return markers != null && !markers.markers().isEmpty() && client.level != null && client.player != null && !client.gui.hud.isHidden() && markers.dimension().equals(client.level.dimension().identifier().toString());
    }
    public static float[] project(GuiGraphicsExtractor g, Matrix4f matrix, Vec3 camera, Vector3fc forward, Vec3 point) {
        var relative = point.subtract(camera);
        double depth = relative.x * forward.x() + relative.y * forward.y() + relative.z * forward.z();
        if (depth <= 0) return null;
        var projected = matrix.transformProject(relative.toVector3f());
        return projected.isFinite() ? new float[]{(projected.x + 1) * g.guiWidth() / 2, (1 - projected.y) * g.guiHeight() / 2, (float)depth} : null;
    }
    private static float scale(GuiGraphicsExtractor g) { return CommanderLayout.units(g.guiWidth(), g.guiHeight()).scale() * .5f; }
    private static Vec3 point(Marker marker) { return new Vec3(marker.x(), marker.y() + LIFT, marker.z()); }
    static void collect(GuiGraphicsExtractor g, Function<Vec3, float[]> project, String hovered, List<Seen> seen) {
        if (!shown()) return;
        var stacked = new HashMap<Vec3, Integer>();
        for (var icon : icons) {
            var marker = icon.markers().getFirst(); var point = point(marker);
            var at = project.apply(point);
            if (at != null) seen.add(new Seen(icon, CommanderCounterGroups.priority(icon, markers.dimension(), hovered), at[2], at[0] + (marker.kind() == Kind.RESULT ? (stacked.merge(point, 1, Integer::sum) - 1) * RESULT_STEP * scale(g) : 0), at[1]));
        }
    }
    static void draw(GuiGraphicsExtractor g, Function<Vec3, float[]> project, Seen at, List<MapHit> result) {
        var shared = ((MapIcon)at.icon()).markers();
        int top = HudMenuBar.height(g.guiWidth());
        for (int i = 0; i < shared.size(); i++) {
            var marker = shared.get(i);
            float scale = scale(g), x = at.x() + i * MISSION_STEP * scale, y = at.y();
            if (x < -80 * scale || x > g.guiWidth() + 80 * scale || y < top - 40 * scale || y > g.guiHeight() + 40 * scale) continue;
            switch (marker.kind()) {
                case LAND -> {
                    var heading = marker.headingX() == 0 && marker.headingZ() == 0 ? null : project.apply(point(marker).add(marker.headingX() * REACH, 0, marker.headingZ() * REACH));
                    result.add(land(g, marker, x, y, scale, heading == null ? Float.NaN : (float)Math.atan2(heading[1] - y, heading[0] - x)));
                }
                case NAVAL -> result.add(naval(g, marker, x, y, scale));
                case MISSION, AIR_MISSION -> result.add(mission(g, marker, x, y, scale));
                case RESULT -> {
                    String path = MAP + "result/" + (marker.value().isEmpty() ? "" : marker.value() + "/") + "frame_" + marker.frame();
                    int[] size = UiAssets.imageSize(path);
                    float w = size[0] * scale, h = size[1] * scale;
                    art(g, path, x - w / 2, y - h / 2, w, h, -1);
                    result.add(new Placed(marker, x - w / 2, y - h / 2, w, h, scale));
                }
            }
        }
    }
    private static void art(GuiGraphicsExtractor g, String path, float x, float y, float w, float h, int tint) { UiAssets.drawExact(g, path, x, y, w, h, tint); }
    private static int tint(Tone tone) { return switch (tone) { case WINNING -> 0xFF00FF00; case LOSING -> 0xFFFF0000; case BALANCED -> 0xFFFFFF00; }; }
    private static Placed land(GuiGraphicsExtractor g, Marker marker, float x, float y, float scale, float angle) {
        int tint = tint(marker.tone());
        float left = x - 17.5f * scale, top = y - 17 * scale;
        if (!Float.isNaN(angle)) {
            g.pose().pushMatrix();
            g.pose().translate(left + 18 * scale, top + 18 * scale);
            g.pose().rotate(angle + (float)Math.PI / 2);
            art(g, MAP + "direction", -35 * scale, -35 * scale, 70 * scale, 70 * scale, tint);
            g.pose().popMatrix();
        }
        String frame = MAP + (marker.urban() ? "urban" : "land");
        art(g, frame, left - 2 * scale, top - 2 * scale, 38 * scale, 37 * scale, tint);
        if (marker.bombardment()) art(g, MAP + "bombardment", left - 2 * scale, top - 10 * scale, 38 * scale, 37 * scale, -1);
        if (marker.frame() > 0) art(g, "commander/battle/side_modifier/frame_" + (marker.frame() - 1), left + 4 * scale, top + 8 * scale, 25 * scale, 25 * scale, -1);
        else {
            var font = Minecraft.getInstance().font;
            float text = UiText.scale(font);
            UiText.marquee(g, font, marker.value(), left, UiText.centeredY(font, marker.value(), top + (float)(UiAssets.visibleCenter(frame) - 2) * scale - 4.5f, 9, text), 36 * scale, text, 0xFFFFFFFF, true, 0);
        }
        return new Placed(marker, left, top, 35 * scale, 34 * scale, scale);
    }
    private static Placed naval(GuiGraphicsExtractor g, Marker marker, float x, float y, float scale) {
        art(g, MAP + "naval/frame_" + marker.frame(), x - 19 * scale, y - 46.5f * scale, 40 * scale, 33 * scale, -1);
        float left = x - 77 * scale, top = y - 7 * scale, width = 154 * scale, height = 14 * scale;
        int split = Math.round(left + width * (marker.value().isEmpty() ? 50 : Integer.parseInt(marker.value())) / 100);
        bar(g, "progress_attack", left, top, width, height, Math.round(left), split);
        bar(g, "progress_defence", left, top, width, height, split, Math.round(left + width));
        return new Placed(marker, left, y - 46.5f * scale, width, 53.5f * scale, scale);
    }
    private static Placed mission(GuiGraphicsExtractor g, Marker marker, float x, float y, float scale) {
        boolean air = marker.kind() == Kind.AIR_MISSION;
        int width = air ? 48 : 46;
        float pixel = (float)Minecraft.getInstance().getWindow().getGuiScale(), left = Math.round((x - width * scale / 2) * pixel) / pixel, top = Math.round((y - 25 * scale) * pixel) / pixel;
        if (air) {
            art(g, MAP + "air_mission/background", left, top, width * scale, 50 * scale, -1);
            art(g, "commander/commands/strategicair_mission_types/frame_" + marker.frame(), left, top + 6 * scale, 42 * scale, 29 * scale, -1);
        } else art(g, MAP + "mission/" + MISSIONS.get(Math.min(marker.frame(), MISSIONS.size() - 1)), left, top, width * scale, 50 * scale, -1);
        number(g, Language.getInstance().getVisualOrder(Tooltips.panelText(marker.value())), left, top, scale, air ? 9 : 7, 35, 48);
        var status = marker.mission();
        if (status == null) return new Placed(marker, left, top, width * scale, 50 * scale, scale);
        if (status.efficiency() >= 0) {
            art(g, MAP + "mission/efficiency_bg", left + 4 * scale, top + 47 * scale, 38 * scale, 16 * scale, -1);
            number(g, CommanderUnitHud.text(status.efficiency() + "%"), left, top, scale, 7, 47, 60);
        }
        if (status.pride()) missionArt(g, PRIDE, left - 5 * scale, top - 5 * scale, scale * .8f);
        if (status.alert()) missionArt(g, ALERT, left, top + 35 * scale, scale);
        return new Placed(marker, left, top, width * scale, (status.efficiency() < 0 ? 50 : 63) * scale, scale);
    }
    private static void number(GuiGraphicsExtractor g, FormattedCharSequence value, float x, float y, float scale, int left, int top, int bottom) {
        g.pose().pushMatrix(); g.pose().translate(x, y); g.pose().scale(scale);
        CommanderUnitHud.number(g, value, left, top, 39, bottom, 37 - left, scale * Minecraft.getInstance().getWindow().getGuiScale());
        g.pose().popMatrix();
    }
    private static void missionArt(GuiGraphicsExtractor g, String path, float x, float y, float scale) {
        int[] size = UiAssets.imageSize(path);
        art(g, path, x, y, size[0] * scale, size[1] * scale, -1);
    }
    private static void bar(GuiGraphicsExtractor g, String name, float x, float y, float w, float h, int from, int to) {
        if (to <= from) return;
        g.enableScissor(from, (int)Math.floor(y), to, (int)Math.ceil(y + h));
        art(g, MAP + name, x, y, w, h, -1);
        g.disableScissor();
    }
    private static boolean within(double px, double py, float x, float y, float w, float h) { return px >= x && px < x + w && py >= y && py < y + h; }
    private static boolean over(double px, double py, String path, float x, float y, float scale) {
        int[] size = UiAssets.imageSize(path);
        return within(px, py, x, y, size[0] * scale, size[1] * scale);
    }
    private static Placed at(double x, double y) {
        return shown() && !CommanderBattleHud.covers(x, y) && CommanderUnitHud.hovered(x, y) instanceof Placed hit ? hit : null;
    }
    private static String text(Placed hit, double mx, double my) {
        var status = hit.marker().mission();
        float x = hit.x(), y = hit.y(), s = hit.s();
        if (hit.marker().kind() != Kind.MISSION || status == null) return hit.marker().tooltip();
        if (status.alert() && over(mx, my, ALERT, x, y + 35 * s, s)) return status.details();
        if (status.pride() && over(mx, my, PRIDE, x - 5 * s, y - 5 * s, s * .8f)) return status.flagship();
        return status.efficiency() >= 0 && within(mx, my, x + 7 * s, y + 46 * s, 34 * s, 14 * s) || within(mx, my, x + 7 * s, y + 33 * s, 32 * s, 14 * s) ? status.details() : hit.marker().tooltip();
    }
    static void tooltip(GuiGraphicsExtractor g, Placed hit, int mx, int my) {
        String text = CommanderBattleHud.covers(mx, my) ? "" : text(hit, mx, my);
        if (!text.isEmpty()) CommanderHud.drawTooltip(g, mx, my, TooltipDelay.visible(text));
    }
    public static boolean click(double x, double y, int button) {
        var hit = at(x, y);
        if (hit == null) return false;
        var marker = hit.marker();
        if (marker.kind().mission()) {
            var mission = marker.mission();
            boolean right = marker.kind() == Kind.MISSION && button == InputConstants.MOUSE_BUTTON_RIGHT;
            if (mission == null || !right && (button != InputConstants.MOUSE_BUTTON_LEFT || mission.forces().isEmpty())) return false;
            if (right) CommanderPanels.closeSelection();
            var ids = right ? mission.present() : mission.forces();
            if (ids.isEmpty()) return true;
            if (marker.kind() == Kind.AIR_MISSION) CommanderPanels.showWings(ids);
            else if (!CommanderPanels.selectForces(ids)) {
                CommanderUnitHud.replaceKeys(ids.stream().map(id -> "navy/" + id).toList());
                CommanderPanels.mapSelectionChanged();
            }
            AudioUiSounds.play(marker.kind() == Kind.AIR_MISSION ? "ui.aircraft.select" : "ui.fleet.select");
            return true;
        }
        if (button == InputConstants.MOUSE_BUTTON_RIGHT) {
            if (marker.kind() != Kind.RESULT) return false;
            AudioUiSounds.play("ui.close");
            CommanderBattleHud.send(new Request(UUID.randomUUID().toString(), Action.DISMISS_ALL, Kind.RESULT, marker.id()));
            return true;
        }
        if (button != InputConstants.MOUSE_BUTTON_LEFT) return false;
        CommanderBattleHud.show(marker.kind(), marker.id());
        return true;
    }
}
