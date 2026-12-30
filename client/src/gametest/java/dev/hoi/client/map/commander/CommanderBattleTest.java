package dev.hoi.client.map.commander;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.HoiClient;
import dev.hoi.client.screen.map.MapCursor;
import dev.hoi.client.ui.UiGlowTest;
import dev.hoi.client.ui.UiNativeFont;
import dev.hoi.client.ui.hud.HudMenuBar;
import dev.hoi.client.ui.hud.HudVisibility;
import dev.hoi.protocol.commander.CommanderBattlePayloads.*;
import dev.hoi.protocol.hud.HudPayloads;
import dev.hoi.protocol.menu.MenuView;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;

public final class CommanderBattleTest {
    private static final String TOKEN = "11111111-2222-3333-4444-555555555555";
    private static final List<Request> requests = new ArrayList<>();
    private static final List<String> countries = new ArrayList<>();
    private CommanderBattleTest() {}
    public static void run(ClientGameTestContext game, MenuView menu) {
        String land = read("kor-land-battle.json"), third = read("third-land-battle.json"), naval = read("kor-naval-battle.json"), thirdNaval = read("third-naval-battle.json"), result = read("kor-naval-result.json"), strike = read("kor-strike-result.json");
        for (int[] size : List.of(new int[]{2560, 1440}, new int[]{1280, 720})) {
            String suffix = "-" + size[0] + "x" + size[1] + "-gui2";
            game.getInput().resizeWindow(size[0], size[1]);
            game.runOnClient(client -> {
                client.options.guiScale().set(2);
                ClientCampaignHud.accept(HudPayloads.State.of("KOR", menu.hud()));
                CommanderHud.reset(); CommanderUnitHud.reset();
                requests.clear(); countries.clear();
                CommanderBattleHud.requestObserver = requests::add;
                CommanderBattleWindow.country = countries::add;
            });
            game.setScreen(MapCursor::new);
            away(game, size);
            markers(game, land, naval, result, suffix);
            land(game, land, size, suffix);
            third(game, third, size, suffix);
            naval(game, naval, size, suffix);
            thirdNaval(game, thirdNaval, size, suffix);
            result(game, result, size, suffix);
            result(game, strike, size, "-strike" + suffix);
            game.runOnClient(client -> {
                CommanderBattleHud.open(Kind.LAND, "first"); CommanderBattleHud.open(Kind.NAVAL, "second");
                CommanderHud.reset();
                check(CommanderBattleHud.window(Kind.LAND).isEmpty() && CommanderBattleHud.window(Kind.NAVAL).isEmpty() && requests.getLast().action() == Action.CLOSE, "Resetting the command HUD closes every battle window");
                CommanderBattleHud.requestObserver = null; CommanderBattleWindow.country = HoiClient::openCountry;
                CommanderBattleMarkers.accept(null); CommanderUnitHud.reset();
            });
        }
        game.setScreen(() -> null);
    }
    private static String read(String name) {
        String directory = Objects.requireNonNull(System.getenv("HOI_COMMANDER_PREVIEW"), "Authoritative commander fixtures are required for the battle windows");
        try { return Files.readString(Path.of(directory, name)); } catch (IOException error) { throw new UncheckedIOException(error); }
    }
    static Marker marker(Kind kind, String id, double side, double up, double headingX, double headingZ, String value, Tone tone, boolean urban, int frame, String tooltip) {
        var client = Minecraft.getInstance();
        var camera = client.gameRenderer.mainCamera();
        var forward = camera.forwardVector(); var left = camera.leftVector(); var above = camera.upVector();
        return new Marker(id, kind, camera.position().x + forward.x() * 30 - left.x() * side + above.x() * up, camera.position().y + forward.y() * 30 - left.y() * side + above.y() * up - 3.1, camera.position().z + forward.z() * 30 - left.z() * side + above.z() * up, headingX, headingZ, value, tone, urban, frame, tooltip);
    }
    private static Marker shelled(Marker m) { return new Marker(m.id(), m.kind(), m.x(), m.y(), m.z(), m.headingX(), m.headingZ(), m.value(), m.tone(), m.urban(), m.frame(), m.tooltip(), true); }
    private static void numbers(ClientGameTestContext game, Path image) {
        check("0123456789".chars().allMatch(UiNativeFont.VCR_14::covers), "The original font has every digit of a battle marker");
        var frames = game.computeOnClient(client -> { double gui = client.getWindow().getGuiScale(); return CommanderBattleMarkers.placed().stream().filter(p -> Set.of("93", "32").contains(p.marker().value())).map(p -> new double[]{p.x() * gui, p.y() * gui, p.s() * gui}).toList(); });
        check(frames.size() == 2, "The circle and the pentagon both show their number: " + frames.size());
        try {
            var shot = javax.imageio.ImageIO.read(image.toFile());
            for (var f : frames) {
                double left = 99, top = 99, right = 0, bottom = 0;
                for (int y = (int)Math.round(f[1] + 13 * f[2]); y < f[1] + 30 * f[2]; y++) for (int x = (int)Math.round(f[0] + 7 * f[2]); x < f[0] + 28 * f[2]; x++) {
                    int p = shot.getRGB(x, y), high = Math.max(p >> 16 & 255, Math.max(p >> 8 & 255, p & 255)), low = Math.min(p >> 16 & 255, Math.min(p >> 8 & 255, p & 255));
                    if (low < 150 || high - low > 20) continue;
                    left = Math.min(left, (x - f[0]) / f[2]); top = Math.min(top, (y - f[1]) / f[2]); right = Math.max(right, (x + 1 - f[0]) / f[2]); bottom = Math.max(bottom, (y + 1 - f[1]) / f[2]);
                }
                check(Math.abs(top - 18) <= 1 && Math.abs(bottom - 27) <= 1 && Math.abs(left - 11) <= 1 && Math.abs(right - 24) <= 1, "The battle number keeps the original place (11,18)-(24,27): (" + left + "," + top + ")-(" + right + "," + bottom + ")");
            }
        } catch (IOException error) { throw new UncheckedIOException(error); }
    }
    private static void markers(ClientGameTestContext game, String land, String naval, String result, String suffix) {
        var shown = new Markers[2];
        var escort = new com.google.gson.Gson().fromJson(read("kor-naval-escort.json"), Marker.class);
        var airMission = new com.google.gson.Gson().fromJson(read("kor-air-mission.json"), Marker.class);
        var pride = new com.google.gson.Gson().fromJson(read("kor-naval-pride.json"), Marker.class);
        game.runOnClient(client -> {
            var battle = new Snapshot(Kind.LAND, land).land(); var sea = new Snapshot(Kind.NAVAL, naval).naval(); var report = new Snapshot(Kind.RESULT, result).result();
            var camera = client.gameRenderer.mainCamera(); var left = camera.leftVector();
            double length = Math.hypot(left.x(), left.z()), headingX = -left.x() / length, headingZ = -left.z() / length;
            shown[0] = new Markers(client.level.dimension().identifier().toString(), List.of(
                    marker(Kind.LAND, battle.id(), -8, 6, headingX, headingZ, "93", Tone.WINNING, false, 0, "§e서울§r\n공격 측: §e2§r개 사단(대한민국)"),
                    marker(Kind.LAND, "urban", -4, 6, -headingX, -headingZ, "32", Tone.LOSING, true, 0, "도시"),
                    marker(Kind.LAND, "air", 0, 6, 0, 0, "", Tone.BALANCED, false, 3, "공중"),
                    marker(Kind.LAND, "air-enemy", -12, 6, 0, 0, "", Tone.LOSING, false, 2, "공중 열세"),
                    shelled(marker(Kind.LAND, "balanced", -12, 10, 0, 0, "50", Tone.BALANCED, false, 0, "대치")),
                    marker(Kind.NAVAL, sea.id(), 5, 6, 0, 0, "27", Tone.WINNING, false, 0, sea.title()),
                    marker(Kind.RESULT, report.id(), -8, 2, 0, 0, "", Tone.WINNING, false, 1, report.title()),
                    marker(Kind.RESULT, "older", -8, 2, 0, 0, "", Tone.LOSING, false, 0, "이전 전투"),
                    marker(Kind.RESULT, "strike_naval", 2, 2, 0, 0, "navalstrikes", Tone.LOSING, false, 0, "함선 공격"),
                    marker(Kind.RESULT, "strike_port", 8, 2, 0, 0, "portstrikes", Tone.LOSING, false, 2, "항구 공격"),
                    marker(Kind.AIR_MISSION, "air-mission|sea|0", -4, 11, 0, 0, airMission.value(), Tone.BALANCED, false, airMission.frame(), airMission.tooltip()).withMission(airMission.mission()),
                    marker(Kind.AIR_MISSION, "air-mission|sea|4", -4, 11, 0, 0, "84", Tone.BALANCED, false, 4, ""),
                    marker(Kind.MISSION, "mission|sea|0", 8, 11, 0, 0, "1/3", Tone.BALANCED, false, 0, "").withMission(new MissionStatus(-1, false, false, List.of("patrol_a","patrol_b","patrol_c"))),
                    marker(Kind.MISSION, "mission|sea|1", 8, 11, 0, 0, "§R0/2§!", Tone.BALANCED, false, 1, "").withMission(new MissionStatus(-1, true, false, List.of("force_a"))),
                    marker(Kind.MISSION, "mission|sea|3", 8, 11, 0, 0, escort.value(), escort.tone(), false, escort.frame(), escort.tooltip()).withMission(escort.mission()),
                    marker(Kind.MISSION, pride.id(), 8, 11, 0, 0, pride.value(), pride.tone(), false, pride.frame(), pride.tooltip()).withMission(pride.mission())));
            shown[1] = new Markers(shown[0].dimension(), shown[0].markers().stream().map(m -> new Marker(m.id(), m.kind(), m.x(), m.y(), m.z(), m.headingX(), m.headingZ(), m.value(), m.tone(), m.urban(), m.frame(), m.tooltip())).toList());
            CommanderBattleMarkers.accept(shown[1]);
        });
        game.waitTicks(3);
        var plain = game.takeScreenshot("hoi-battle-markers-without-bombardment" + suffix);
        game.runOnClient(client -> CommanderBattleMarkers.accept(shown[0]));
        game.waitTicks(3);
        var image = game.takeScreenshot("hoi-battle-markers" + suffix);
        numbers(game, image);
        var bands = game.computeOnClient(client -> { double gui = client.getWindow().getGuiScale(); return CommanderBattleMarkers.placed().stream().filter(p -> p.marker().kind().mission()).flatMap(p -> { boolean air = p.marker().kind() == Kind.AIR_MISSION; double x = p.x() * gui, y = p.y() * gui, s = p.s() * gui; var count = new int[]{(int)Math.round(x + (air ? 10 : 8) * s), (int)Math.round(x + 38 * s), (int)Math.round(y + 39 * s), (int)Math.round(y + 44 * s), p.marker().value().startsWith("§R") ? 0 : 1}; return p.marker().mission() != null && p.marker().mission().efficiency() >= 0 ? java.util.stream.Stream.of(count, new int[]{(int)Math.round(x + 8 * s), (int)Math.round(x + 38 * s), (int)Math.round(y + 51 * s), (int)Math.round(y + 56 * s), 1}) : java.util.stream.Stream.of(count); }).toList(); });
        try { var shot = javax.imageio.ImageIO.read(image.toFile()); for (var b : bands) { int inside = 0, outside = 0; for (int y = b[2]; y < b[3]; y++) for (int x = b[0] - 1; x <= b[1]; x++) { int p = shot.getRGB(x, y); if (Math.min(p >> 16 & 255, Math.min(p >> 8 & 255, p & 255)) < 235) continue; if (x < b[0] || x == b[1]) outside++; else inside++; } check(outside == 0 && (b[4] == 0 || inside > 4), "Mission numbers stay inside their own pill: " + java.util.Arrays.toString(b) + " inside " + inside + " outside " + outside); } } catch (IOException error) { throw new UncheckedIOException(error); }
        var escortPoint = game.computeOnClient(client -> {
            var placed = CommanderBattleMarkers.placed().stream().filter(p -> p.marker().id().equals("mission|sea|3")).findFirst().orElseThrow();
            check(placed.marker().mission().efficiency() == 66 && placed.marker().mission().alert() && placed.marker().mission().details().contains("호위 준비율 부족") && !placed.marker().tooltip().contains("호위 준비율 부족"), "The marker retains the server's measured escort readiness");
            double scale = client.getWindow().getGuiScale();
            return new double[]{(placed.x() + 24 * placed.s()) * scale, (placed.y() + 53 * placed.s()) * scale};
        });
        game.getInput().setCursorPos(escortPoint[0], escortPoint[1]);
        game.waitTicks(22);
        game.takeScreenshot("hoi-naval-escort-readiness" + suffix);
        String efficiencyTip = game.computeOnClient(client -> CommanderHud.renderedTooltip());
        check(efficiencyTip.startsWith(dev.hoi.client.ui.tooltip.TooltipDelay.summary(escort.mission().details())), "The escort efficiency shows the mission lines: " + efficiencyTip);
        String header = hover(game, "mission|sea|3", 23, 12, null);
        check(header.startsWith(dev.hoi.client.ui.tooltip.TooltipDelay.summary(escort.tooltip())) && !header.contains("호위 준비율 부족"), "The escort button shows the mission header: " + header);
        check(hover(game, pride.id(), 7.8f, 7, "hoi-naval-mission-pride" + suffix).equals(pride.mission().flagship()), "The pride icon shows the flagship line");
        check(hover(game, pride.id(), 23, 40, "hoi-naval-mission-count" + suffix).equals(pride.mission().details()), "The count shows the mission lines");
        var airPoint = game.computeOnClient(client -> {
            var placed = CommanderBattleMarkers.placed().stream().filter(p -> p.marker().id().equals("air-mission|sea|0")).findFirst().orElseThrow();
            double scale = client.getWindow().getGuiScale();
            return new double[]{(placed.x() + placed.w() / 2) * scale, (placed.y() + placed.h() / 2) * scale};
        });
        game.getInput().setCursorPos(airPoint[0], airPoint[1]);
        game.waitTicks(22);
        game.takeScreenshot("hoi-air-mission-tooltip" + suffix);
        var areas = game.computeOnClient(client -> { double gui = client.getWindow().getGuiScale(); return java.util.stream.Stream.of("balanced", "air").map(id -> CommanderBattleMarkers.placed().stream().filter(p -> p.marker().id().equals(id)).findFirst().orElseThrow()).map(p -> { double s = p.w() / 35; return new int[]{(int)Math.round((p.x() + 6 * s) * gui), (int)Math.round((p.y() - 5 * s) * gui), (int)Math.round(23 * s * gui), (int)Math.round(17 * s * gui)}; }).toList(); });
        try { var before = javax.imageio.ImageIO.read(plain.toFile()); var after = javax.imageio.ImageIO.read(image.toFile()); int[] changed = new int[2]; for (int n = 0; n < 2; n++) { var b = areas.get(n); for (int y = Math.max(0, b[1]); y < Math.min(after.getHeight(), b[1] + b[3]); y++) for (int x = Math.max(0, b[0]); x < Math.min(after.getWidth(), b[0] + b[2]); x++) { int p = before.getRGB(x, y), q = after.getRGB(x, y); if (Math.abs((p >> 16 & 255) - (q >> 16 & 255)) + Math.abs((p >> 8 & 255) - (q >> 8 & 255)) + Math.abs((p & 255) - (q & 255)) > 60) changed[n]++; } } check(changed[0] > 20 && changed[1] * 4 < changed[0], "Shore bombardment draws the original shells only over its own circle: " + java.util.Arrays.toString(changed)); } catch (IOException error) { throw new UncheckedIOException(error); }
        game.runOnClient(client -> {
            var placed = CommanderBattleMarkers.placed();
            check(placed.size() == 16, "Every battle and mission in view has its icon: " + placed.size());
            var air = placed.stream().filter(p -> p.marker().kind() == Kind.AIR_MISSION).toList();
            check(air.size() == 2 && air.get(1).x() > air.getFirst().x() && air.get(1).y() == air.getFirst().y(), "Air missions share a horizontal row");
            check(java.util.Arrays.equals(dev.hoi.client.ui.UiAssets.imageSize("commander/battle/map/bombardment"), new int[]{38, 37}), "The bombardment overlay keeps the original 38x37 art");
            for (String art : List.of("patrol", "strike_force", "convoy_raid", "convoy_escort", "mines_planting", "mines_sweeping", "training", "naval_invasion_support")) check(java.util.Arrays.equals(dev.hoi.client.ui.UiAssets.imageSize("commander/battle/map/mission/" + art), new int[]{46, 50}), "Naval missions use the original map icon: " + art);
            var mission = placed.stream().filter(p -> p.marker().kind() == Kind.MISSION).findFirst().orElseThrow();
            int sent = requests.size();
            press(client.gui.screen(), mission.x() + mission.w() / 2, mission.y() + mission.h() / 2);
            check(CommanderUnitHud.selectedKeys().containsAll(List.of("navy/patrol_a", "navy/patrol_b", "navy/patrol_c")), "The mission selects the assigned task forces on the map");
            var proud = placed.stream().filter(p -> p.marker().id().equals(pride.id())).findFirst().orElseThrow();
            right(client.gui.screen(), proud.x() + proud.w() / 2, proud.y() + 25 * proud.s());
            check(CommanderUnitHud.selectedKeys().equals(pride.mission().present().stream().map(id -> "navy/" + id).collect(java.util.stream.Collectors.toSet())) && pride.mission().present().size() < pride.mission().forces().size(), "Right clicking a mission selects only the task forces present in the region: " + CommanderUnitHud.selectedKeys());
            var strikeForce = placed.stream().filter(p -> p.marker().id().equals("mission|sea|1")).findFirst().orElseThrow();
            right(client.gui.screen(), strikeForce.x() + strikeForce.w() / 2, strikeForce.y() + 25 * strikeForce.s());
            check(CommanderUnitHud.selectedKeys().isEmpty(), "Right clicking a strike force icon clears the selection without selecting its task forces");
            check(requests.size() == sent && CommanderBattleHud.window(Kind.LAND).isEmpty() && CommanderBattleHud.window(Kind.NAVAL).isEmpty(), "A naval mission icon opens no battle window");
            var wings = placed.stream().filter(p -> p.marker().kind() == Kind.AIR_MISSION && p.marker().mission() != null).findFirst().orElseThrow();
            var airView = new dev.hoi.protocol.commander.CommanderHudPayloads.Snapshot(read("kor-command-panel-air.json")).view();
            CommanderHud.accept(new dev.hoi.protocol.commander.CommanderHudPayloads.View(airView.country(), client.level.dimension().identifier().toString(), airView.branch(), airView.cards(), airView.wings(), airView.running()));
            var assigned = airView.wings().stream().map(dev.hoi.protocol.commander.CommanderHudPayloads.Member::id).filter(wings.marker().mission().forces()::contains).collect(java.util.stream.Collectors.toSet());
            check(assigned.size() > 1 && wings.marker().tooltip().endsWith("\n\n§a클릭§r하여 모두 선택"), "The air mission carries the server wings and the original select-all hint: " + assigned);
            check(!CommanderBattleMarkers.click(wings.x() + wings.w() / 2, wings.y() + wings.h() / 2, InputConstants.MOUSE_BUTTON_RIGHT), "The air mission does not act on right click");
            press(client.gui.screen(), wings.x() + wings.w() / 2, wings.y() + wings.h() / 2);
            check(CommanderPanels.selectedWingIds().equals(assigned) && requests.size() == sent, "The air mission selects every wing on that mission: " + CommanderPanels.selectedWingIds());
            CommanderHud.reset(); CommanderUnitHud.reset();
            for (String art : List.of("navalstrikes/frame_0", "portstrikes/frame_2", "convoys/frame_1")) check(dev.hoi.client.ui.UiAssets.imageSize("commander/battle/map/result/" + art)[0] == 34, "Strike results use the original strike art: " + art);
            check(placed.stream().filter(p -> p.marker().id().startsWith("strike_")).allMatch(p -> p.w() == placed.stream().filter(q -> q.marker().id().equals("strike_naval")).findFirst().orElseThrow().w()), "Strike icons keep the original art size");
            for (int i = 0; i < placed.size(); i++) for (int n = i + 1; n < placed.size(); n++) check(!placed.get(i).contains(placed.get(n).x() + placed.get(n).w() / 2, placed.get(n).y() + placed.get(n).h() / 2), "The battle icons can be pressed separately: " + placed.get(i) + " " + placed.get(n));
            for (var kind : List.of(Kind.LAND, Kind.NAVAL, Kind.RESULT)) {
                var icon = placed.stream().filter(p -> p.marker().kind() == kind).findFirst().orElseThrow();
                press(client.gui.screen(), icon.x() + icon.w() / 2, icon.y() + icon.h() / 2);
                check(requests.getLast().action() == Action.OPEN && requests.getLast().kind() == kind && requests.getLast().id().equals(icon.marker().id()) && CommanderBattleHud.window(kind).isPresent(), "The icon opens its window: " + requests.getLast());
                client.gui.screen().keyPressed(new KeyEvent(InputConstants.KEY_ESCAPE, 0, 0));
                check(CommanderBattleHud.window(kind).isEmpty() && client.gui.screen() instanceof MapCursor && requests.getLast().action() == Action.CLOSE, "Escape closes the battle window first");
            }
            var icon = placed.stream().filter(p -> p.marker().kind() == Kind.RESULT).findFirst().orElseThrow();
            var right = new MouseButtonEvent(icon.x() + icon.w() / 2, icon.y() + icon.h() / 2, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_RIGHT, 0));
            check(client.gui.screen().mouseClicked(right, false) && requests.getLast().action() == Action.DISMISS_ALL, "Right clicking a result dismisses every result: " + requests.getLast());
            client.gui.screen().mouseReleased(right);
            CommanderBattleMarkers.accept(null);
        });
        game.waitTicks(2);
        game.runOnClient(client -> check(CommanderBattleMarkers.placed().isEmpty(), "Cleared battles leave the map"));
    }
    private static void land(ClientGameTestContext game, String json, int[] size, String suffix) {
        game.runOnClient(client -> {
            CommanderBattleHud.open(Kind.LAND, new Snapshot(Kind.LAND, json).land().id());
            CommanderBattleHud.accept(new Snapshot(Kind.LAND, json));
            check(landWindow().land() == null, "Another session's snapshot is ignored");
            CommanderBattleHud.accept(reply(Kind.LAND, json));
            check(landWindow().land() != null, "The window accepts its own snapshot");
        });
        away(game, size);
        game.takeScreenshot("hoi-land-battle" + suffix);
        if (size[0] == 2560) UiGlowTest.cycle(game, "hoi-land-battle-initiative", "commander/battle/initiative", 1.5, game.computeOnClient(client -> {
            var land = landWindow().land(); var frame = landWindow().frame();
            check(land.attacker().initiative() != land.defender().initiative(), "One side of the test battle holds the initiative");
            return List.of(new int[]{Math.round(frame.x(land.attacker().initiative() ? 4 : 476) * 2), Math.round(frame.y(108) * 2), Math.round(frame.size(87) * 2), Math.round(frame.size(118) * 2)});
        }));
        game.runOnClient(client -> {
            var land = landWindow().land(); var frame = landWindow().frame();
            onScreen(client, frame, CommanderLandBattleWindow.WIDTH, CommanderLandBattleWindow.HEIGHT);
            check(CommanderBattleHud.covers(frame.x(300), frame.y(300)) && HudVisibility.open(frame.x(300), frame.y(300)) && !HudVisibility.uncovered(frame.x(300), frame.y(300)), "The battle window covers the map below it");
            for (boolean attacker : new boolean[]{true, false}) {
                var side = land.side(attacker); var first = side.committed().getFirst(); double x = attacker ? 20 : 284;
                tip(landWindow(), side.countryTooltip(), attacker ? 110 : 456, 124); tip(landWindow(), side.leaderTooltip(), attacker ? 45 : 515, 160);
                tip(landWindow(), side.tactic().tooltip(), attacker ? 140 : 420, 205); tip(landWindow(), side.committedTooltip(), attacker ? 140 : 420, 320);
                tip(landWindow(), land.label(attacker ? "COMBAT_RESERVES/ATTACK" : "COMBAT_RESERVES/DEFENCE"), attacker ? 150 : 420, 506); tip(landWindow(), land.label("COMBAT_USED_COMBAT_WIDTH"), attacker ? 120 : 408, 295);
                tip(landWindow(), first.tooltip("row"), x + 110, 333); tip(landWindow(), first.tooltip("organization"), x + (attacker ? 20 : 229), 329 + 42); tip(landWindow(), first.tooltip("strength"), x + (attacker ? 27 : 236), 329 + 42);
                tip(landWindow(), first.tooltip("soft"), x + (attacker ? 215 : 30), 329 + 10); tip(landWindow(), first.tooltip("hard"), x + (attacker ? 215 : 30), 329 + 27); tip(landWindow(), first.tooltip("guard"), x + (attacker ? 215 : 30), 329 + 45);
                if (!first.modifiers().isEmpty()) tip(landWindow(), first.modifiers().getFirst().tooltip(), x + (attacker ? 45 + 9 : 219 - 10), 329 + 40);
                for (int i = 0; i < side.traits().size(); i++) tip(landWindow(), side.traits().get(i).tooltip(), attacker ? 110 + 21 * i : 460 - 21 * (side.traits().size() - 1 - i), 155);
                for (int i = 0; i < side.modifiers().size(); i++) tip(landWindow(), side.modifiers().get(i).tooltip(), attacker ? 34 + 25 * i : 543 - 25 * (side.modifiers().size() - i) + 12, 264);
                if (side.air() != null) tip(landWindow(), side.air().tooltip(), attacker ? 160 : 400, 90);
                if (!side.skillTooltip().isEmpty()) tip(landWindow(), side.skillTooltip(), attacker ? 247 : 321, 260);
            }
            tip(landWindow(), land.terrainTooltip(), 285, 70); tip(landWindow(), land.label("COMBAT_PROGRESS_DESC"), 275, 123); tip(landWindow(), land.label("COMBAT_COMBAT_WIDTH_DESC"), 284, 289); tip(landWindow(), land.label("CLOSE"), 546, 18);
            press(client.gui.screen(), frame.x(110), frame.y(124)); press(client.gui.screen(), frame.x(456), frame.y(124));
            check(countries.equals(List.of(land.attacker().country(), land.defender().country())), "The flags open diplomacy: " + countries);
            press(client.gui.screen(), frame.x(284), frame.y(206));
            check(CommanderBattleHud.tactics().isPresent(), "The tactics button opens the list");
        });
        hover(game, landWindow(), 130, 345);
        game.takeScreenshot("hoi-land-battle-division-tooltip" + suffix);
        hover(game, landWindow(), 285, 70);
        game.takeScreenshot("hoi-land-battle-terrain-tooltip" + suffix);
        game.runOnClient(client -> {
            var tactics = CommanderBattleHud.tactics().orElseThrow(); var frame = tactics.frame(); var land = landWindow().land();
            onScreen(client, frame, CommanderBattleTactics.WIDTH, CommanderBattleTactics.HEIGHT);
            tip(tactics, land.tactics().getFirst().tooltip(), 100, 150); tip(tactics, land.label("CLOSE"), 374, 18); tip(tactics, land.label("TACTICS_CURRENT_PHASE_DESC"), 180, 52);
            check(land.tactics().getFirst().chance() > 0, "The highest weighted eligible tactic is first");
            double pixel = dev.hoi.client.ui.UiText.scale(client.font) / frame.size(1);
            java.util.function.ToDoubleFunction<String> wide = text -> client.font.width(dev.hoi.client.ui.tooltip.Tooltips.panelText(text)) * pixel;
            java.util.function.ToDoubleFunction<String> value = text -> dev.hoi.client.ui.UiMenuStyle.numberWidth(client.font, frame, dev.hoi.client.ui.tooltip.Tooltips.panelText(text), CommanderBattleTactics.DIGITS);
            double[] iconX = CommanderBattleTactics.ICON_X, valueX = CommanderBattleTactics.VALUE_X;
            for (var row : land.tactics()) {
                var effects = row.effects(); java.util.function.IntToDoubleFunction end = i -> CommanderBattleTactics.shown(effects, i) ? valueX[i] + value.applyAsDouble(effects.get(i)) : 0;
                check(end.applyAsDouble(0) < iconX[1], "The attack value clears the defence icon: " + row.id());
                check(end.applyAsDouble(1) < CommanderBattleTactics.CHANCE_RIGHT - wide.applyAsDouble(CommanderBattleTactics.percent(row.chance()) + "%"), "The defence value clears the selection chance: " + row.id());
                check(Math.max(end.applyAsDouble(2), end.applyAsDouble(4)) < iconX[5], "The width or attacker organisation value clears the defender organisation icon: " + row.id());
                check(end.applyAsDouble(5) < iconX[3], "The defender organisation value clears the speed icon: " + row.id());
                check(end.applyAsDouble(3) < (row.unlocked() ? 342 : CommanderBattleTactics.LOCK_X + CommanderBattleTactics.LOCK_OPAQUE_X), "The speed value clears the lock and the entry edge: " + row.id());
            }
        });
        away(game, size);
        game.takeScreenshot("hoi-land-battle-tactics" + suffix);
        var panel = CommanderBattleHud.tactics().orElseThrow();
        hover(game, panel, 100, 150);
        game.takeScreenshot("hoi-land-battle-tactic-tooltip" + suffix);
        game.waitTicks(30);
        game.takeScreenshot("hoi-land-battle-tactic-tooltip-delayed" + suffix);
        game.runOnClient(client -> client.gui.screen().mouseScrolled(panel.frame().x(100), panel.frame().y(300), 0, -22));
        game.waitTicks(2);
        away(game, size);
        game.takeScreenshot("hoi-land-battle-tactics-middle" + suffix);
        game.runOnClient(client -> client.gui.screen().mouseScrolled(panel.frame().x(100), panel.frame().y(300), 0, -200));
        game.waitTicks(2);
        game.runOnClient(client -> {
            var tactics = CommanderBattleHud.tactics().orElseThrow(); var frame = tactics.frame();
            tip(tactics, landWindow().land().tactics().getLast().tooltip(), 100, CommanderBattleTactics.HEIGHT - 30);
            client.gui.screen().keyPressed(new KeyEvent(InputConstants.KEY_ESCAPE, 0, 0));
            check(CommanderBattleHud.tactics().isEmpty() && CommanderBattleHud.window(Kind.LAND).isPresent(), "Escape closes the list before the battle");
            CommanderBattleHud.accept(new Snapshot(Kind.LAND, crowded(json)));
            press(client.gui.screen(), landWindow().frame().x(284), landWindow().frame().y(206)); press(client.gui.screen(), landWindow().frame().x(284), landWindow().frame().y(206));
            check(CommanderBattleHud.tactics().isEmpty(), "Pressing the button again closes the list");
        });
        away(game, size);
        game.takeScreenshot("hoi-land-battle-crowded" + suffix);
        game.runOnClient(client -> {
            var land = landWindow().land(); var frame = landWindow().frame();
            for (boolean attacker : new boolean[]{true, false}) {
                client.gui.screen().mouseScrolled(frame.x(attacker ? 150 : 400), frame.y(400), 0, -200);
                client.gui.screen().mouseScrolled(frame.x(attacker ? 150 : 400), frame.y(550), 0, -200);
            }
        });
        game.waitTicks(2);
        game.takeScreenshot("hoi-land-battle-scrolled" + suffix);
        game.runOnClient(client -> {
            var land = landWindow().land(); var frame = landWindow().frame();
            tip(landWindow(), land.attacker().committed().getLast().tooltip("row"), 130, 452); tip(landWindow(), land.defender().committed().getLast().tooltip("row"), 400, 452);
            double left = frame.x(0);
            var down = mouse(frame.x(300), frame.y(18));
            client.gui.screen().mouseClicked(down, false);
            client.gui.screen().mouseDragged(new MouseButtonEvent(down.x() - 20, down.y(), down.buttonInfo()), -20, 0);
            client.gui.screen().mouseReleased(down);
            check(Math.abs(landWindow().frame().x(0) - Math.max(0, left - 20)) < 1, "Dragging the title moves the window: " + left + " -> " + landWindow().frame().x(0));
            CommanderBattleHud.accept(new Snapshot(Kind.LAND, ended(json)));
            check(CommanderBattleHud.window(Kind.LAND).isEmpty(), "The end of the battle closes the window");
        });
    }
    private static void third(ClientGameTestContext game, String json, int[] size, String suffix) {
        var circle = new com.google.gson.Gson().fromJson(read("third-land-marker.json"), Marker.class);
        game.runOnClient(client -> CommanderBattleMarkers.accept(new Markers(client.level.dimension().identifier().toString(), List.of(marker(Kind.LAND, circle.id(), 0, 6, circle.headingX(), circle.headingZ(), circle.value(), circle.tone(), circle.urban(), circle.frame(), circle.tooltip())))));
        game.waitTicks(3);
        String shown = hover(game, circle.id(), 17.5f, 17, "hoi-land-battle-marker-third" + suffix);
        check(shown.equals(circle.tooltip()) && !circle.bombardment(), "The unrelated battle's circle shows the server tooltip: " + shown);
        game.runOnClient(client -> {
            var icon = CommanderBattleMarkers.placed().stream().filter(p -> p.marker().id().equals(circle.id())).findFirst().orElseThrow();
            press(client.gui.screen(), icon.x() + icon.w() / 2, icon.y() + icon.h() / 2);
            check(requests.getLast().action() == Action.OPEN && requests.getLast().kind() == Kind.LAND && requests.getLast().id().equals(new Snapshot(Kind.LAND, json).land().id()) && CommanderBattleHud.window(Kind.LAND).isPresent(), "The unrelated battle's circle opens its window: " + requests.getLast());
            CommanderBattleMarkers.accept(null);
            CommanderBattleHud.accept(reply(Kind.LAND, json));
            var land = landWindow().land();
            check(land.title().equals("전투") && land.attacker().air() == null && land.defender().air() == null, "An unrelated country sees the original battle title without an air box");
        });
        away(game, size);
        game.takeScreenshot("hoi-land-battle-third" + suffix);
        game.runOnClient(client -> {
            press(client.gui.screen(), landWindow().frame().x(284), landWindow().frame().y(206));
            check(CommanderBattleHud.tactics().isPresent(), "An unrelated country opens the tactics list");
        });
        away(game, size);
        game.takeScreenshot("hoi-land-battle-third-tactics" + suffix);
        game.runOnClient(client -> {
            CommanderBattleHud.accept(new Snapshot(Kind.LAND, ended(json)));
            check(CommanderBattleHud.window(Kind.LAND).isEmpty() && CommanderBattleHud.tactics().isEmpty(), "The end of the battle closes the unrelated country's window");
        });
    }
    private static void naval(ClientGameTestContext game, String json, int[] size, String suffix) {
        game.runOnClient(client -> {
            CommanderBattleHud.open(Kind.NAVAL, new Snapshot(Kind.NAVAL, json).naval().id());
            CommanderBattleHud.accept(reply(Kind.NAVAL, json));
            check(navalWindow().naval() != null, "The naval window accepts its own snapshot");
        });
        away(game, size);
        game.takeScreenshot("hoi-naval-battle" + suffix);
        game.runOnClient(client -> {
            var naval = navalWindow().naval(); var frame = navalWindow().frame();
            onScreen(client, frame, CommanderNavalBattleWindow.WIDTH, CommanderNavalBattleWindow.HEIGHT);
            check(!CommanderBattleHud.covers(frame.x(40), frame.y(60)) && CommanderBattleHud.covers(frame.x(40), frame.y(400)) && CommanderBattleHud.covers(frame.x(400), frame.y(60)), "Only the drawn parts of the naval window cover the map");
            tip(navalWindow(), naval.conditions(), 560, 80); tip(navalWindow(), naval.conditions(), 716, 27); tip(navalWindow(), naval.label("CLOSE"), 743, 27); tip(navalWindow(), dev.hoi.protocol.ProtocolTooltip.DELAYED + naval.label("COMBAT_PROGRESS_DESC"), 527, 141); tip(navalWindow(), naval.disengageTooltip(), 527, 170);
            for (boolean attacker : new boolean[]{true, false}) {
                var fleet = naval.fleet(attacker);
                tip(navalWindow(), fleet.statTooltips().get("carrierPenalty"), attacker ? 419 : 639, 211);
                tip(navalWindow(), fleet.countryTooltip(), attacker ? 360 : 690, 175);
                if (!fleet.leaderTooltip().isEmpty()) tip(navalWindow(), fleet.leaderTooltip(), attacker ? 180 : 870, 100);
                for (int i = 0; i < fleet.skills().size(); i++) tip(navalWindow(), fleet.statTooltips().get("skill_" + i), new double[][]{{230, 250, 270, 290}, {824, 804, 784, 762}}[attacker ? 0 : 1][i], 70);
                tip(navalWindow(), fleet.statTooltips().get("positioning"), attacker ? 364 : 692, 206); tip(navalWindow(), fleet.statTooltips().get("depth"), attacker ? 161 : 895, 206);
                tip(navalWindow(), naval.label("screening_efficiency_info"), attacker ? 405 : 640, 245); tip(navalWindow(), naval.label("SCREENING_BOX_TOOLTIP"), attacker ? 500 : 620, 500); tip(navalWindow(), naval.label("SUBMARINE_BOX_TOOLTIP"), attacker ? 330 : 700, 595);
                for (var lane : Map.of("screen", attacker ? 466 : 588, "visible", attacker ? 466 : 588, "hidden", attacker ? 194 : 862, "carrier", attacker ? 194 : 862).entrySet())
                    if (!fleet.lane(lane.getKey()).isEmpty()) tip(navalWindow(), fleet.lane(lane.getKey()).getFirst().tooltip(), lane.getValue(), List.of("visible", "hidden").contains(lane.getKey()) ? 545 : 282);
            }
            press(client.gui.screen(), frame.x(527), frame.y(170));
            check(requests.getLast().action() == Action.DISENGAGE && requests.getLast().token().equals(navalWindow().token()), "The withdrawal button orders the fleet out of the battle: " + requests.getLast());
        });
        hover(game, navalWindow(), 560, 80);
        game.takeScreenshot("hoi-naval-battle-conditions-tooltip" + suffix);
        game.runOnClient(client -> CommanderBattleHud.accept(reply(Kind.NAVAL, read("kor-naval-battle-day.json"))));
        hover(game, navalWindow(), 560, 80);
        game.takeScreenshot("hoi-naval-battle-day-conditions" + suffix);
        game.runOnClient(client -> CommanderBattleHud.accept(reply(Kind.NAVAL, json)));
        hover(game, navalWindow(), 419, 211);
        game.takeScreenshot("hoi-naval-battle-carrier-penalty" + suffix);
        hover(game, navalWindow(), 466, 282);
        game.takeScreenshot("hoi-naval-battle-ships-tooltip" + suffix);
        game.runOnClient(client -> CommanderBattleHud.accept(new Snapshot(Kind.NAVAL, lanes(json))));
        away(game, size);
        game.takeScreenshot("hoi-naval-battle-lanes" + suffix);
        game.runOnClient(client -> {
            press(client.gui.screen(), navalWindow().frame().x(743), navalWindow().frame().y(27));
            check(CommanderBattleHud.window(Kind.NAVAL).isEmpty() && requests.getLast().action() == Action.CLOSE, "The close button closes the naval window");
        });
    }
    private static void thirdNaval(ClientGameTestContext game, String json, int[] size, String suffix) {
        game.runOnClient(client -> {
            CommanderBattleHud.open(Kind.NAVAL, new Snapshot(Kind.NAVAL, json).naval().id());
            CommanderBattleHud.accept(reply(Kind.NAVAL, json));
            var naval = navalWindow().naval(); var incoming = naval.defender().lane("outside");
            check(naval.attacking() && !naval.disengage() && incoming.size() == 1 && incoming.getFirst().unknown() && incoming.getFirst().flag().isEmpty(), "An unrelated country sees the attacker's bar, no withdrawal and one unknown incoming row");
        });
        away(game, size);
        game.takeScreenshot("hoi-naval-battle-third" + suffix);
        game.runOnClient(client -> {
            var naval = navalWindow().naval();
            tip(navalWindow(), naval.defender().lane("outside").getFirst().tooltip(), 986, 280); tip(navalWindow(), "", 527, 170);
        });
        hover(game, navalWindow(), 986, 280);
        game.takeScreenshot("hoi-naval-battle-third-unknown" + suffix);
        game.runOnClient(client -> {
            press(client.gui.screen(), navalWindow().frame().x(743), navalWindow().frame().y(27));
            check(CommanderBattleHud.window(Kind.NAVAL).isEmpty() && requests.getLast().action() == Action.CLOSE, "The close button closes the unrelated country's naval window");
        });
    }
    private static void result(ClientGameTestContext game, String json, int[] size, String suffix) {
        game.runOnClient(client -> {
            CommanderBattleHud.open(Kind.RESULT, new Snapshot(Kind.RESULT, json).result().id());
            CommanderBattleHud.accept(reply(Kind.RESULT, json));
            check(resultWindow().result() != null, "The results accept their own snapshot");
        });
        away(game, size);
        game.takeScreenshot("hoi-naval-result" + suffix);
        game.runOnClient(client -> {
            var result = resultWindow().result(); var frame = resultWindow().frame();
            onScreen(client, frame, CommanderNavalResultWindow.WIDTH, CommanderNavalResultWindow.HEIGHT);
            tip(resultWindow(), result.label("CLOSE"), 569, 27); tip(resultWindow(), dev.hoi.client.ui.UiCommandLabels.text("CLICK_DETAILS_CLICK", "§G클릭§!하여 세부 사항 보기"), 145, 492); tip(resultWindow(), "", 355, 491);
            tip(resultWindow(), result.attacker().survivors().getFirst().tooltip(), 157, 104); tip(resultWindow(), result.defender().survivors().getFirst().tooltip(), 567 - 34 * result.defender().survivors().size() + 17, 104);
            tip(resultWindow(), result.attacker().lost().getFirst().tooltip(), 196, 164); tip(resultWindow(), result.defender().lost().getFirst().tooltip(), 508, 164);
            tip(resultWindow(), result.attacker().lost().getFirst().losses().getFirst().tooltip(), 261, 162); tip(resultWindow(), result.defender().lost().getFirst().losses().getFirst().tooltip(), 449, 162);
            press(client.gui.screen(), frame.x(145), frame.y(492));
            check(CommanderBattleHud.covers(frame.x(-100), frame.y(200)) && CommanderBattleHud.covers(frame.x(800), frame.y(200)), "The details open on both sides");
        });
        game.waitTicks(3);
        game.takeScreenshot("hoi-naval-result-details" + suffix);
        game.runOnClient(client -> {
            press(client.gui.screen(), resultWindow().frame().x(355), resultWindow().frame().y(491));
            check(CommanderBattleHud.window(Kind.RESULT).isEmpty() && requests.get(requests.size() - 2).action() == Action.DISMISS && requests.getLast().action() == Action.CLOSE, "Dismissing closes the results and removes the icon");
        });
    }
    private static CommanderLandBattleWindow landWindow() { return (CommanderLandBattleWindow)CommanderBattleHud.window(Kind.LAND).orElseThrow(); }
    private static CommanderNavalBattleWindow navalWindow() { return (CommanderNavalBattleWindow)CommanderBattleHud.window(Kind.NAVAL).orElseThrow(); }
    private static CommanderNavalResultWindow resultWindow() { return (CommanderNavalResultWindow)CommanderBattleHud.window(Kind.RESULT).orElseThrow(); }
    private static Snapshot reply(Kind kind, String json) { return new Snapshot(kind, own(json)); }
    private static String own(String json) { return json.replace(TOKEN, requests.getLast().token()); }
    private static String ended(String json) {
        var land = new Snapshot(Kind.LAND, own(json)).land();
        return Snapshot.of(new Land(landWindow().token(), land.id(), "", "", "", .5, 2, "", null, null, "", List.of(), Map.of(), "전투가 끝났습니다.")).json();
    }
    private static Side crowded(Side side, boolean attacker) {
        var committed = new ArrayList<Division>(); var reserves = new ArrayList<Division>();
        for (int i = 0; i < 9; i++) {
            var base = side.committed().get(i % side.committed().size());
            var icons = new ArrayList<Icon>();
            for (int n = 0; n < 6; n++) icons.add(new Icon(CommanderBattleTest.MODIFIER + (n == 0 ? 0 : n == 1 ? 1 : n * 2), "보정 " + n));
            committed.add(new Division("c" + i, base.name(), attacker && i % 2 == 0 ? "" : "JAP", base.icon(), false, 1 - i / 10.0, i / 10.0 + .1, Integer.toString(37 * i + 5), Integer.toString(211 * i), Integer.toString(17 + 133 * i), icons, Map.of("row", "사단 " + i)));
            reserves.add(new Division("r" + i, base.name(), attacker ? "" : "JAP", base.icon(), false, .5, .8, "", "", "", List.of(), Map.of("row", "예비대 " + i)));
        }
        var modifiers = List.of(new Icon("commander/battle/side_modifier/frame_0", "요새"), new Icon("commander/battle/side_modifier/frame_1", "적의 공중 우세"), new Icon("commander/battle/side_modifier/frame_5", "중첩"), new Icon("commander/battle/side_modifier/frame_7", "정보력"));
        return new Side(side.country(), side.countryTooltip(), side.leader(), side.portrait(), side.leaderTooltip(), side.skill(), side.skillTooltip(), side.traits(), attacker, side.headquarters(), new Tactic(side.tactic().image(), side.tactic().tooltip(), !attacker), side.width(), modifiers, side.air() == null ? new Air("3", "격추당한 총수: §c1§r\n£organization_texticon 피해 §c12§r\n£strenght_texticon 피해: §c3§r", "항공") : side.air(), "9 사단", side.committedTooltip(), committed, "9 예비대", reserves);
    }
    private static final String MODIFIER = "commander/battle/division_modifier/frame_";
    private static String crowded(String json) {
        var land = new Snapshot(Kind.LAND, json).land();
        return Snapshot.of(new Land(landWindow().token(), land.id(), land.title(), land.terrain(), land.terrainTooltip(), .93, 0, land.width(), crowded(land.attacker(), true), crowded(land.defender(), false), land.phase(), land.tactics(), land.labels(), "")).json();
    }
    private static Ships ships(String hull, String flag, int count, double organization, double strength, boolean hidden) { return new Ships("commander/commands/navalcombat_ship_icon_" + hull + "/frame_0", flag, count, organization, strength, hidden, hull + " " + count); }
    private static Fleet lanes(Fleet fleet, boolean attacker) {
        String flag = fleet.country();
        var lanes = new TreeMap<String, List<Ships>>();
        if (attacker) lanes.put("outside", List.of(ships("destroyer", flag, 4, .9, .7, false), ships("heavy_cruiser", flag, 2, .8, .5, false)));
        lanes.put("carrier", List.of(ships("carrier", flag, 1, 1, 1, false)));
        lanes.put("battle", List.of(ships("battle_cruiser", flag, 2, .6, .4, false), ships("heavy_cruiser", flag, 12, .3, .9, false)));
        lanes.put("screen", List.of(ships("destroyer", flag, 12, 1, .8, false), ships("light_cruiser", "JAP", 1, .5, .5, false)));
        lanes.put("hidden", List.of(ships("submarine", flag, 28, 1, 1, true)));
        lanes.put("visible", List.of(ships("submarine", flag, 7, .9, .9, false)));
        lanes.put("sunk", List.of(ships("submarine", flag, 2, 0, 0, false), ships("light_cruiser", "JAP", 2, 0, 0, false), ships("destroyer", flag, 3, 0, 0, false), ships("heavy_cruiser", flag, 1, 0, 0, false)));
        return new Fleet(flag, fleet.countryTooltip(), fleet.leader(), fleet.portrait(), fleet.leaderTooltip(), List.of("2", "1", "10", "3"), fleet.traits(), fleet.stats(), fleet.statTooltips(), "66%", "0%", lanes);
    }
    private static String lanes(String json) {
        var naval = new Snapshot(Kind.NAVAL, json).naval();
        return Snapshot.of(new Naval(navalWindow().token(), naval.id(), naval.title(), naval.weather(), naval.conditions(), .09, false, true, naval.disengageTooltip(), lanes(naval.attacker(), true), lanes(naval.defender(), false), naval.labels(), "")).json();
    }
    private static void onScreen(Minecraft client, dev.hoi.client.ui.UiMenuStyle.Frame frame, int width, int height) {
        int screen = client.getWindow().getGuiScaledWidth(), tall = client.getWindow().getGuiScaledHeight();
        check(frame.x(0) >= -.5 && frame.x(width) <= screen + .5 && frame.y(0) >= HudMenuBar.height(screen) - .5 && frame.y(height) <= tall + .5, "The window stays on the screen below the menu: " + frame);
    }
    private static void tip(CommanderBattleWindow window, String expected, double x, double y) {
        String shown = window.tooltip(window.frame().x(x), window.frame().y(y));
        check(expected.equals(shown), "The original tooltip is shown at " + x + "," + y + ": " + shown + " instead of " + expected);
    }
    private static void away(ClientGameTestContext game, int[] size) { game.getInput().setCursorPos(size[0] - 30, size[1] - 10); game.waitTicks(3); }
    private static void hover(ClientGameTestContext game, CommanderBattleWindow window, double x, double y) {
        double[] point = game.computeOnClient(client -> new double[]{window.frame().x(x) * client.getWindow().getGuiScale(), window.frame().y(y) * client.getWindow().getGuiScale()});
        game.getInput().setCursorPos(point[0], point[1]);
        game.waitTicks(4);
    }
    private static MouseButtonEvent mouse(double x, double y) { return new MouseButtonEvent(x, y, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)); }
    private static String hover(ClientGameTestContext game, String id, float dx, float dy, String screenshot) {
        var point = game.computeOnClient(client -> {
            var placed = CommanderBattleMarkers.placed().stream().filter(p -> p.marker().id().equals(id)).findFirst().orElseThrow();
            double scale = client.getWindow().getGuiScale();
            return new double[]{(placed.x() + dx * placed.s()) * scale, (placed.y() + dy * placed.s()) * scale};
        });
        game.getInput().setCursorPos(point[0], point[1]);
        game.waitTicks(3);
        if (screenshot != null) game.takeScreenshot(screenshot);
        return game.computeOnClient(client -> CommanderHud.renderedTooltip());
    }
    private static void right(net.minecraft.client.gui.screens.Screen screen, double x, double y) {
        var event = new MouseButtonEvent(x, y, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_RIGHT, 0));
        check(screen.mouseClicked(event, false), "The right click reaches the mission icon");
        screen.mouseReleased(event);
    }
    private static void press(net.minecraft.client.gui.screens.Screen screen, double x, double y) {
        var event = mouse(x, y);
        check(screen.mouseClicked(event, false), "The click is consumed");
        screen.mouseReleased(event);
    }
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
