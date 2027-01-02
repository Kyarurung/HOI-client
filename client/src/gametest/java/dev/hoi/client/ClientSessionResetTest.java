package dev.hoi.client;

import dev.hoi.client.screen.map.MapCursor;
import dev.hoi.client.ui.hud.HudAlertBarTest;
import dev.hoi.client.ui.hud.HudFrameChecks;
import dev.hoi.client.ui.hud.HudVisibility;
import dev.hoi.protocol.audio.AudioPayloads;
import dev.hoi.protocol.commander.CommanderBattlePayloads;
import dev.hoi.protocol.commander.CommanderHudPayloads;
import dev.hoi.protocol.commander.CommanderOrderPayloads;
import dev.hoi.protocol.country.CountryDisplay;
import dev.hoi.protocol.country.CountryHud;
import dev.hoi.protocol.dialog.DialogPayloads;
import dev.hoi.protocol.dialog.DialogView;
import dev.hoi.protocol.hud.HudPayloads;
import dev.hoi.protocol.map.MapAtlasScene;
import dev.hoi.protocol.map.MapModePayloads;
import dev.hoi.protocol.map.MapRadarPayloads;
import dev.hoi.protocol.occupation.OccupationPayloads;
import dev.hoi.protocol.peace.PeacePayloads;
import dev.hoi.protocol.peace.PeaceView;
import dev.hoi.protocol.unit.UnitHud;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Modifier;
import java.net.ServerSocket;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerConfigurationPacketListenerImpl;

public final class ClientSessionResetTest {
    private static final Set<String> KEPT = Set.of("map.MapEffectRender.drawn", "map.MapNight.drawn", "map.MapOccupationHud.age", "map.commander.CommanderOrders.generation", "screen.decision.DecisionPreferences.current", "screen.decision.DecisionText.shared", "ui.UiAssets.DIMENSIONS",
            "ui.UiAssets.VISIBLE_CENTERS", "ui.UiAssets.eventImageSizes", "ui.UiAssets.LIT_BOUNDS", "ui.UiCommandLabels.labels", "ui.UiNativeFont.metrics", "ui.UiPanelSlide.fresh", "ui.UiPanelSlide.now", "ui.UiStoryAssets.assets", "ui.UiText.marqueeScreen", "ui.UiWindowFade.fresh", "ui.UiWindowFade.now", "ui.UiWindowFade.turn", "ui.industry.IndustryEquipmentDesigns.TOOLTIPS",
            "ui.industry.IndustryEquipmentDesigns.details", "ui.tooltip.TooltipDelay.FULL", "ui.tooltip.TooltipDelay.HOVERS", "ui.tooltip.TooltipKeywordIcons.bindings", "ui.tooltip.TooltipKeywordIcons.flags", "ui.tooltip.TooltipKeywordIcons.tokens");
    private static final List<Class<?>> TYPES = types();
    private static final List<String> FAILURES = new ArrayList<>();
    private static volatile Map<String, String> joined;
    private static volatile boolean watched;
    private static Map<String, String> joining, playing;
    private ClientSessionResetTest() {}
    public static void run(ClientGameTestContext game, CountryHud hud) {
        var alerts = HudAlertBarTest.with(hud, 8, 12, 39);
        game.getInput().resizeWindow(1920, 1080);
        game.runOnClient(c -> c.options.guiScale().set(2));
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> { if (watched) joined = state(); });
        watched = true;
        game.runOnClient(c -> state());
        HudFrameChecks.server(false);
        try (var server = game.worldBuilder().createServer(properties())) {
            connect(game, server, "plain server", false);
            joining = joined;
            game.waitTicks(20);
            playing = game.computeOnClient(c -> view(c));
            photo(game, "plain-server");
            leave(game);
            for (int i = 0; i < 4; i++) {
                connect(game, server, "HOI server " + i, true);
                play(game, server, "KOR", alerts, false);
                hotbar(game, "HOI server " + i, false);
                if (i == 0) photo(game, "hoi-server");
                leave(game);
                other(game, server, "leave " + i);
                if (i == 0) photo(game, "other-server");
                play(game, server, "PRK", hud, false);
                leave(game);
            }
            connect(game, server, "HOI server, kick", true);
            play(game, server, "KOR", alerts, true);
            game.setScreen(MapCursor::new);
            server.runOnServer(s -> player(s).connection.disconnect(Component.literal("kick")));
            game.waitFor(c -> c.level == null);
            other(game, server, "kick");
            photo(game, "other-after-kick");
            leave(game);
            connect(game, server, "HOI server, lost connection", true);
            play(game, server, "KOR", alerts, true);
            server.runOnServer(s -> s.getConnection().getConnections().getFirst().disconnect(Component.literal("lost")));
            game.waitFor(c -> c.level == null);
            other(game, server, "lost connection");
            play(game, server, "KOR", alerts, false);
            joined = null;
            HudFrameChecks.server(false);
            server.runOnServer(s -> player(s).connection.switchToConfig());
            server.waitFor(s -> configuration(s) != null);
            server.runOnServer(s -> configuration(s).startConfiguration());
            game.waitFor(c -> joined != null && c.player != null && !HudFrameChecks.loading(c));
            compare("server switch, joining", joining, joined);
            game.waitTicks(20);
            compare("server switch, playing", playing, game.computeOnClient(c -> view(c)));
            hotbar(game, "server switch", true);
            photo(game, "switched-server");
            play(game, server, "PRK", hud, false);
            leave(game);
        }
        joined = null;
        try (var world = game.worldBuilder().create()) {
            compare("singleplayer, joining", joining, joined);
            game.waitTicks(20);
            compare("singleplayer, playing", playing, game.computeOnClient(c -> view(c)));
            hotbar(game, "singleplayer", true);
            photo(game, "singleplayer");
        }
        watched = false;
        HudFrameChecks.server(true);
        game.getInput().resizeWindow(1600, 1000);
        if (!FAILURES.isEmpty()) throw new AssertionError("Left over from the previous server:\n" + String.join("\n", FAILURES));
    }
    private static void other(ClientGameTestContext game, TestDedicatedServerContext server, String name) {
        game.waitTicks(3);
        compare(name + ", left", joining, game.computeOnClient(c -> state()));
        joined = null;
        connect(game, server, name, false);
        compare(name + ", joining", joining, joined);
        game.waitTicks(20);
        compare(name + ", playing", playing, game.computeOnClient(c -> view(c)));
    }
    private static void connect(ClientGameTestContext game, TestDedicatedServerContext server, String name, boolean hoi) {
        HudFrameChecks.server(hoi);
        game.runOnClient(c -> HudFrameChecks.start());
        server.connect();
        hud(name + ", first frames", game.computeOnClient(c -> HudFrameChecks.stop()), !hoi);
        hotbar(game, name, !hoi);
    }
    private static void hotbar(ClientGameTestContext game, String name, boolean shown) {
        game.runOnClient(c -> HudFrameChecks.start());
        game.waitTicks(2);
        var frames = game.computeOnClient(c -> HudFrameChecks.stop());
        hud(name, frames, shown);
        if (shown && !frames.getLast().art().contains(HudFrameChecks.HOTBAR)) FAILURES.add(name + ": the hotbar must be shown");
    }
    private static void hud(String name, List<HudFrameChecks.Frame> frames, boolean other) {
        if (other && frames.stream().anyMatch(HudFrameChecks.Frame::loading)) FAILURES.add(name + ": the HOI loading screen must not be shown");
        frames.stream().flatMap(frame -> frame.art().stream()).filter(art -> art.startsWith("vanilla:") != other).distinct().forEach(art -> FAILURES.add(name + ": " + art + " must not be shown"));
    }
    private static void photo(ClientGameTestContext game, String name) {
        game.runOnClient(c -> c.gui.toastManager().clear());
        game.takeScreenshot("hoi-session-" + name + "-1920x1080-gui2");
    }
    private static void leave(ClientGameTestContext game) {
        game.setScreen(() -> new PauseScreen(true));
        game.clickScreenButton("menu.disconnect");
        game.waitFor(c -> c.level == null);
    }
    private static void play(ClientGameTestContext game, TestDedicatedServerContext server, String country, CountryHud hud, boolean open) {
        server.runOnServer(s -> payloads(player(s), country, hud, open).forEach(payload -> ServerPlayNetworking.send(player(s), payload)));
        game.waitFor(c -> ClientCampaignHud.clock().control());
        game.waitTicks(5);
        game.runOnClient(c -> { if (!ClientCampaignHud.country().equals(country)) throw new AssertionError("The new country must be shown: " + ClientCampaignHud.country()); });
        game.runOnClient(c -> {
            var values = state();
            for (var field : List.of("screen.peace.PeaceScreen.latest", "screen.peace.PeaceScreen.areas", "map.air.AirRadarHover.stations")) if (values.get(field).equals("null")) throw new AssertionError("The packet must be received: " + field);
        });
    }
    private static List<CustomPacketPayload> payloads(ServerPlayer player, String country, CountryHud hud, boolean open) {
        String dimension = player.level().dimension().identifier().toString(), token = UUID.randomUUID().toString();
        double x = player.getX(), y = player.getY(), z = player.getZ() + 12;
        return List.of(new CountryDisplay.Table(List.of(new CountryDisplay.Entry(country, "대한민국", country, 0x4d64af))), HudPayloads.State.of(country, hud), new MapModePayloads.State(true),
                new UnitHud.Snapshot(dimension, List.of(new UnitHud.Counter("stack", country, "infantry", 1, x, y, z, 1, 1, 0, UnitHud.Status.IDLE))),
                new CommanderBattlePayloads.Markers(dimension, List.of(new CommanderBattlePayloads.Marker("battle", CommanderBattlePayloads.Kind.LAND, x, y, z, 1, 0, "50", CommanderBattlePayloads.Tone.WINNING, false, 0, "전투"))),
                CommanderHudPayloads.Snapshot.of(new CommanderHudPayloads.View(country, dimension, CommanderHudPayloads.Mode.ARMY, List.of(new CommanderHudPayloads.Card("army/1", "1 군", "", "", "", "", 1, 24, "")))),
                new CommanderOrderPayloads.Context(token, 1, country, dimension, ""),
                OccupationPayloads.MapResponse.of(new OccupationPayloads.MapView(dimension, false, List.of(new OccupationPayloads.Row("state/1", "평양", country, "대한민국", .5, .25, 0, 0, "", "", "저항도", "순응도", List.of(), List.of(), x, y, z)))),
                new MapAtlasScene.Page(UUID.randomUUID(), dimension, 0, 1, List.of(new MapAtlasScene.Box((float) x, (float) y, (float) z, 1, 1, 1, 0, MapAtlasScene.Material.RED))),
                new MapRadarPayloads.Stations(dimension, List.of(new MapRadarPayloads.Station(1, (float) x, (float) y, (float) z, (float) x, (float) z, 8, true))),
                new AudioPayloads.Music("music.story.one_minute_of_silence"),
                new PeacePayloads.Area("conference", 1, List.of()),
                PeacePayloads.Response.of(new PeaceView("conference", PeaceView.Role.LOSER, country, 2, 7, 0, "", 0, 0, List.of(new PeaceView.Winner("USA", "", false, false, 0, 1)), Map.of("USA", "미합중국"),
                        new PeaceView.Focus("", PeaceView.Kind.TAKE_STATES, ""), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), "", Map.of())),
                DialogPayloads.Show.of(new DialogView(token, 1, DialogView.Kind.EVENT, "국내 첫 코로나 확진", "", "중국 우한시에서 입국한 35세 중국 국적 여성이 인천국제공항 검역 과정에서 코로나19 양성 판정을 받았습니다.", "", "", "", List.of(), List.of(new DialogView.Choice("ok", "대비책을 강구하라."))), open),
                new HudPayloads.Clock("2020년 1월 1일 00시", "X3", true));
    }
    private static ServerPlayer player(MinecraftServer server) { return server.getPlayerList().getPlayers().getFirst(); }
    private static ServerConfigurationPacketListenerImpl configuration(MinecraftServer server) {
        return (ServerConfigurationPacketListenerImpl) server.getConnection().getConnections().stream().map(Connection::getPacketListener).filter(ServerConfigurationPacketListenerImpl.class::isInstance).findFirst().orElse(null);
    }
    private static Properties properties() {
        try (var socket = new ServerSocket(0)) {
            var properties = new Properties();
            properties.setProperty("server-port", String.valueOf(socket.getLocalPort()));
            return properties;
        } catch (IOException error) { throw new UncheckedIOException(error); }
    }
    private static void compare(String when, Map<String, String> expected, Map<String, String> actual) {
        actual.forEach((field, value) -> {
            if (!KEPT.contains(field) && !value.equals(expected.get(field))) FAILURES.add(when + ": " + field + " = " + cut(value) + " instead of " + cut(expected.get(field)));
        });
    }
    private static String cut(String value) { return value.length() > 160 ? value.substring(0, 160) + "…" : value; }
    private static List<Class<?>> types() {
        var types = new ArrayList<Class<?>>();
        try {
            var root = Path.of(HoiClient.class.getResource("HoiClient.class").toURI()).getParent();
            try (Stream<Path> files = Files.walk(root)) {
                for (var file : files.toList()) {
                    String name = root.relativize(file).toString().replace('\\', '.').replace('/', '.');
                    if (name.endsWith(".class") && !name.startsWith("mixin.")) types.add(Class.forName("dev.hoi.client." + name.substring(0, name.length() - 6), false, HoiClient.class.getClassLoader()));
                }
            }
        } catch (IOException | URISyntaxException | ClassNotFoundException error) { throw new AssertionError(error); }
        if (!types.contains(ClientCampaignHud.class)) throw new AssertionError("The client classes must be found");
        return types;
    }
    private static Map<String, String> state() {
        var values = new TreeMap<String, String>();
        for (var type : TYPES) for (var field : type.getDeclaredFields()) if (Modifier.isStatic(field.getModifiers())) try {
            field.setAccessible(true);
            values.put(type.getName().substring("dev.hoi.client.".length()) + "." + field.getName(), text(field.get(null), 5));
        } catch (IllegalAccessException error) { throw new AssertionError(error); }
        return values;
    }
    private static Map<String, String> view(Minecraft client) {
        var values = state();
        values.put("HOI server", String.valueOf(HudVisibility.connected()));
        values.put("screen", client.gui.screen() == null ? "none" : client.gui.screen().getClass().getSimpleName());
        values.put("mouse", client.mouseHandler.isMouseGrabbed() + " " + client.mouseHandler.isLeftPressed() + " " + client.mouseHandler.isRightPressed());
        values.put("camera", client.options.getCameraType().name());
        values.put("keys", Arrays.stream(client.options.keyMappings).filter(KeyMapping::isDown).map(KeyMapping::getName).toList().toString());
        return values;
    }
    private static String text(Object value, int depth) throws IllegalAccessException {
        if (value == null || value instanceof CharSequence || value instanceof Number || value instanceof Boolean || value instanceof Enum<?> || value instanceof Identifier || value instanceof UUID) return String.valueOf(value);
        if (value instanceof Object[] values) value = Arrays.asList(values);
        if (value instanceof Map<?, ?> map) value = map.entrySet();
        if (value instanceof Map.Entry<?, ?> entry) return text(entry.getKey(), depth - 1) + "=" + text(entry.getValue(), depth - 1);
        if (value instanceof Collection<?> rows) {
            if (depth <= 0 || rows.size() > 64) return rows.size() + " rows";
            var texts = new ArrayList<String>();
            for (var row : rows) texts.add(text(row, depth - 1));
            if (value instanceof Set<?>) texts.sort(null);
            return texts.toString();
        }
        var type = value.getClass();
        if (depth <= 0 || type.isHidden() || !type.getName().startsWith("dev.hoi.")) return type.getSimpleName();
        var fields = new ArrayList<String>();
        for (var field : type.getDeclaredFields()) if (!Modifier.isStatic(field.getModifiers())) {
            field.setAccessible(true);
            fields.add(field.getName() + "=" + text(field.get(value), depth - 1));
        }
        return type.getSimpleName() + fields;
    }
}
