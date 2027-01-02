package dev.hoi.client.map.commander;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.loading.LoadingScreen;
import dev.hoi.client.map.MapModeHud;
import dev.hoi.client.map.MapModeHudTest;
import dev.hoi.client.screen.ScreenMenu;
import dev.hoi.client.screen.dialog.DialogStack;
import dev.hoi.client.screen.map.MapCursor;
import dev.hoi.client.ui.hud.HudAlertBarTest;
import dev.hoi.client.ui.hud.HudFrameChecks;
import dev.hoi.client.ui.hud.HudFrameChecks.Frame;
import dev.hoi.protocol.commander.CommanderHudPayloads.*;
import dev.hoi.protocol.commander.CommanderOrderPayloads;
import dev.hoi.protocol.country.CountryHud;
import dev.hoi.protocol.dialog.DialogView;
import dev.hoi.protocol.hud.HudPayloads;
import dev.hoi.protocol.map.MapAtlasScene;
import dev.hoi.protocol.map.MapModePayloads;
import dev.hoi.protocol.menu.MenuView;
import dev.hoi.protocol.unit.UnitHud;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.impl.networking.PayloadTypeRegistryImpl;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.PlayerChunkSender;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

public final class CommanderHudContinuityTest {
    private static final int PERIOD = 20, LOADING = 20, SETTLED = 45, DELAY = 60, WIDTH = 1920, HEIGHT = 1080;
    private static final String WINDOW = "왼쪽 창", CARDS = "명령 카드", MODES = "지도 모드 막대", MARKER = "unit_hud/army_background";
    private static final Map<String, List<String>> PARTS = new LinkedHashMap<>();
    static {
        PARTS.put("상단 막대", List.of("hud/topbar_background"));
        PARTS.put("알림 막대", List.of("alerts/global_alert_icons"));
        PARTS.put(MODES, List.of("map_modes/main_bg"));
        PARTS.put(CARDS, List.of("commander/hud/army_frame/", "commander/commands/leader_group_frame_selected/", "commander/hud/group_frame/", "commander/hud/navy_frame/", "commander/commands/reserve_frame/"));
        PARTS.put("명령 줄", List.of("commander/commands/bpt_bg", "commander/commands/air_priorities_tiled_bg"));
        PARTS.put("전구 열", List.of("commander/commands/theater_group_bg/"));
    }
    private static final List<String> rows = new ArrayList<>(), problems = new ArrayList<>();
    private static Host host;
    private static boolean registered;
    private CommanderHudContinuityTest() {}
    private static final class Host {
        private final MinecraftServer server;
        private final ServerPlayer player;
        private final List<String> received = new CopyOnWriteArrayList<>();
        private volatile boolean blocked, immediate;
        private volatile int loading, delay = LOADING;
        private int tick;
        private String token = UUID.randomUUID().toString();
        private Host(MinecraftServer server) { this.server = server; player = server.getPlayerList().getPlayers().getFirst(); }
        private void tick() {
            if (!player.getAbilities().flying) { player.getAbilities().flying = true; player.onUpdateAbilities(); }
            if (loading > 0) batches(--loading > 0 ? 0 : 1);
            if (++tick % PERIOD == 0) send();
        }
        private void move(String mode) {
            loading = delay;
            tick = 0;
            batches(0);
            token = UUID.randomUUID().toString();
            player.teleportTo(server.getLevel(key(mode)), .5, 90, .5, Set.of(), 0, 70, false);
            if (immediate) send();
        }
        private void send() {
            String dimension = player.level().dimension().identifier().toString();
            if (!dimension.startsWith("hoi:atlas_")) return;
            ServerPlayNetworking.send(player, new CommanderOrderPayloads.Context(token, 0, "KOR", dimension, ""));
            if (!blocked) ServerPlayNetworking.send(player, Snapshot.of(view(dimension).withOrder(token, 0)));
        }
        private void receive(CustomPacketPayload packet) {
            boolean automatic = packet instanceof CommanderOrderPayloads.Check || packet instanceof CommanderOrderPayloads.Selection selection && selection.keys().isEmpty();
            if (!automatic) received.add(packet.type().id().getPath());
        }
        private void batches(int limit) {
            try {
                var field = PlayerChunkSender.class.getDeclaredField("maxUnacknowledgedBatches");
                field.setAccessible(true);
                field.setInt(player.connection.chunkSender, limit);
            } catch (ReflectiveOperationException failure) { throw new AssertionError(failure); }
        }
    }
    private static ResourceKey<net.minecraft.world.level.Level> key(String mode) { return ResourceKey.create(Registries.DIMENSION, Identifier.parse("hoi:atlas_" + mode + "_test")); }
    private static View view(String dimension) {
        if (dimension.contains("atlas_navy_")) {
            var force = new Member("force-1", "제11전투전대", "대기 중", "unit_hud/navy_destroyer", "", 1, new Open(Mode.NAVAL_MISSION, "force-1"));
            var fleet = new Card("fleet-1", "제1함대", "", "politics/empty/leader", "", "", 1, 10, "", Mode.NAVY_FLEET, new Panel("", "", null, List.of(force), 1, List.of()));
            return new View("KOR", dimension, Mode.NAVY_HQ, List.of(fleet), List.of(), true, List.of(new Theater("navy-1", "한국 전구 1", 0, List.of(), List.of(), Map.of(), List.of(), List.of("fleet-1"), List.of(), List.of(), "NORMAL", 1)));
        }
        if (dimension.contains("atlas_air_"))
            return new View("KOR", dimension, Mode.AIR, List.of(), List.of(), true, List.of(new Theater("air-1", "한국 전구 1", 0, List.of(), List.of(), Map.of(), List.of(), List.of(), List.of(), List.of(), "NORMAL", 0)));
        return new View("KOR", dimension, Mode.ARMY, List.of(CommanderGroupsRenderTest.card("G1", Mode.ARMY_GROUP, "", List.of("a1", "a2", "b1")), CommanderGroupsRenderTest.card("A", Mode.ASSIGN_ARMY, "G1", List.of("a1", "a2")), CommanderGroupsRenderTest.card("B", Mode.ASSIGN_ARMY, "G1", List.of("b1"))),
                List.of(), true, List.of(new Theater("army-1", "한국 전구 1", 3, List.of("G1"), List.of("A", "B"), Map.of(), List.of())));
    }
    @SuppressWarnings("unchecked")
    private static List<CustomPacketPayload.Type<CustomPacketPayload>> serverbound() {
        try {
            var field = PayloadTypeRegistryImpl.class.getDeclaredField("packetTypes");
            field.setAccessible(true);
            return ((Map<Identifier, CustomPacketPayload.TypeAndCodec<?, ?>>) field.get(PayloadTypeRegistryImpl.SERVERBOUND_PLAY)).entrySet().stream()
                    .filter(entry -> entry.getKey().getNamespace().equals("hoi") && !entry.getKey().equals(MapAtlasScene.Ready.TYPE.id())).map(entry -> (CustomPacketPayload.Type<CustomPacketPayload>) entry.getValue().type()).toList();
        } catch (ReflectiveOperationException failure) { throw new AssertionError(failure); }
    }
    private static void channels(boolean open) {
        for (var type : serverbound()) {
            ServerPlayNetworking.unregisterGlobalReceiver(type.id());
            if (!open) continue;
            if (type.equals(MapModePayloads.Select.TYPE)) ServerPlayNetworking.registerGlobalReceiver(MapModePayloads.Select.TYPE, (packet, context) -> host.move(packet.mode()));
            else ServerPlayNetworking.registerGlobalReceiver(type, (packet, context) -> host.receive(packet));
        }
    }
    private static <T> T onServer(ClientGameTestContext game, Supplier<T> action) {
        var pending = host.server.submit(action);
        game.waitFor(c -> pending.isDone());
        return pending.join();
    }
    private static void onServer(ClientGameTestContext game, Runnable action) { onServer(game, () -> { action.run(); return true; }); }
    private static boolean shows(Set<String> art, String part) { return art.stream().anyMatch(name -> PARTS.get(part).stream().anyMatch(name::startsWith)); }
    private static List<String> parts(Set<String> art) { return PARTS.keySet().stream().filter(part -> shows(art, part)).toList(); }
    private static boolean here(net.minecraft.client.Minecraft client, String mode) {
        return client.level != null && client.level.dimension().equals(key(mode)) && !HudFrameChecks.loading(client);
    }
    private static void photo(ClientGameTestContext game, String name) { game.takeScreenshot("hoi-hud-continuity-" + name + "-" + WIDTH + "x" + HEIGHT + "-gui2"); }
    private static void settle(ClientGameTestContext game, String mode) {
        game.waitFor(c -> here(c, mode) && CommanderHud.arrived());
        game.waitTicks(3);
    }
    private static String missing(List<Frame> frames, java.util.function.IntPredicate absent) {
        int count = 0;
        long time = 0;
        for (int i = 0; i + 1 < frames.size(); i++)
            if (absent.test(i)) { count++; time += frames.get(i + 1).time() - frames.get(i).time(); }
        return count + "/" + time / 1_000_000;
    }
    private static void report(String name, List<Frame> frames, Set<String> window) {
        var first = frames.getFirst();
        var last = frames.getLast();
        int arrival = 0;
        while (!frames.get(arrival).dimension().equals(last.dimension()) || !frames.get(arrival).arrived()) arrival++;
        int end = arrival;
        var row = new ArrayList<String>(List.of(name, missing(frames, i -> true), missing(frames, i -> frames.get(i).loading()), missing(frames, i -> i < end)));
        String hotbar = missing(frames, i -> frames.get(i).art().contains(HudFrameChecks.HOTBAR) || frames.get(i).art().contains(HudFrameChecks.ITEM));
        String status = missing(frames, i -> frames.get(i).art().stream().anyMatch(art -> art.startsWith("vanilla:")));
        row.add(hotbar);
        row.add(status);
        if (!hotbar.startsWith("0/") || !status.startsWith("0/")) problems.add(name + ": vanilla HUD " + hotbar + ", " + status);
        PARTS.forEach((part, prefixes) -> {
            String gone = missing(frames, i -> !frames.get(i).loading() && (i < end ? first : last).has(prefixes) && !frames.get(i).has(prefixes));
            row.add(first.has(prefixes) || last.has(prefixes) ? gone : "-");
            if (!gone.startsWith("0/")) problems.add(name + ": " + part + " " + gone);
        });
        var fixed = new HashSet<>(window);
        fixed.retainAll(first.art());
        fixed.retainAll(last.art());
        String gone = missing(frames, i -> !frames.get(i).loading() && !frames.get(i).art().containsAll(fixed));
        row.add(fixed.isEmpty() ? "-" : gone);
        if (!gone.startsWith("0/")) problems.add(name + ": " + WINDOW + " " + gone);
        if (!window.isEmpty() && fixed.isEmpty()) problems.add(name + ": the window never came back");
        if (frames.stream().noneMatch(Frame::loading)) problems.add(name + ": no loading screen was seen");
        if (frames.stream().anyMatch(Frame::vanilla)) problems.add(name + ": the vanilla loading screen was seen");
        frames.stream().filter(Frame::loading).flatMap(frame -> frame.art().stream()).filter(art -> !art.startsWith("loading/")).distinct().forEach(art -> problems.add(name + ": the loading screen shows " + art));
        rows.add("| " + String.join(" | ", row) + " |");
    }
    private static void travel(ClientGameTestContext game, String label, String mode, boolean button, Set<String> window) {
        String from = game.computeOnClient(c -> MapModeHud.mode());
        game.runOnClient(c -> HudFrameChecks.start());
        game.waitTick();
        if (button) MapModeHudTest.press(game, mode); else game.runOnClient(c -> MapModeHud.request(mode, "", null));
        game.waitFor(c -> here(c, mode) && CommanderHud.arrived());
        game.waitTicks(SETTLED);
        report(label + " " + from + "→" + mode, game.computeOnClient(c -> HudFrameChecks.stop()), window);
    }
    private static List<double[]> spots(ClientGameTestContext game) {
        return game.computeOnClient(c -> {
            var spots = new ArrayList<double[]>();
            CommanderHud.boxes().forEach(box -> spots.add(new double[]{box.x() + box.width() / 2., box.y() + box.height() / 2.}));
            CommanderPanels.hits().forEach(hit -> spots.add(new double[]{hit.x() + hit.w() / 2., hit.y() + hit.h() / 2.}));
            return spots;
        });
    }
    private static List<String> click(ClientGameTestContext game, List<double[]> spots) {
        host.received.clear();
        for (int button : new int[]{InputConstants.MOUSE_BUTTON_LEFT, InputConstants.MOUSE_BUTTON_RIGHT})
            game.runOnClient(c -> spots.forEach(spot -> {
                CommanderHud.pressAt(spot[0], spot[1], button, false);
                CommanderHud.dragAt(spot[0] + 30, spot[1]);
                CommanderHud.releaseAt(spot[0] + 30, spot[1], button);
                CommanderHud.pressAt(spot[0], spot[1], button, true);
                CommanderHud.releaseAt(spot[0], spot[1], button);
                CommanderHud.scrollAt(spot[0], spot[1], 1);
            }));
        for (int i = 0; i < spots.size(); i += Math.max(1, spots.size() / 12)) {
            game.getInput().setCursorPos(spots.get(i)[0] * 2, spots.get(i)[1] * 2);
            game.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            game.waitTick();
        }
        game.waitTicks(3);
        var sent = host.received.stream().filter(id -> !id.equals("raid_request_v1")).toList();
        host.received.clear();
        return sent;
    }
    private static void delayed(ClientGameTestContext game, String mode) {
        String name = "3초 막음 " + game.computeOnClient(c -> MapModeHud.mode()) + "→" + mode;
        game.setScreen(MapCursor::new);
        game.waitTicks(2);
        var spots = spots(game);
        host.blocked = true;
        game.runOnClient(c -> HudFrameChecks.start());
        game.waitTick();
        MapModeHudTest.press(game, mode);
        game.waitFor(c -> LoadingScreen.shown());
        game.waitTick();
        var early = click(game, spots);
        if (!early.isEmpty()) problems.add(name + ": the loading screen sent " + early);
        game.waitFor(c -> here(c, mode));
        game.waitTicks(DELAY - LOADING);
        if (game.computeOnClient(c -> CommanderHud.arrived())) throw new AssertionError(name + ": the command cards must still be missing");
        var sent = click(game, spots);
        rows.add("| " + name + " | 옛 카드 " + spots.size() + "곳을 눌러 보낸 패킷 " + sent + " |");
        if (!sent.isEmpty()) problems.add(name + ": the old cards sent " + sent);
        host.blocked = false;
        onServer(game, host::send);
        game.waitTicks(2);
        if (!game.computeOnClient(c -> CommanderHud.arrived())) problems.add(name + ": the new cards must be used at once");
        game.waitTicks(SETTLED);
        report(name, game.computeOnClient(c -> HudFrameChecks.stop()), Set.of());
    }
    private static void screen(ClientGameTestContext game, String name, Supplier<Screen> open) {
        var before = HudFrameChecks.art(game);
        game.setScreen(open);
        game.getInput().setCursorPos(WIDTH / 2., HEIGHT / 2.);
        game.waitTicks(3);
        var shown = HudFrameChecks.art(game);
        photo(game, name);
        for (String part : parts(before)) if (!shows(shown, part)) problems.add(name + ": " + part + " disappears");
        if (shown.stream().anyMatch(art -> art.startsWith("vanilla:"))) problems.add(name + ": vanilla HUD " + shown.stream().filter(art -> art.startsWith("vanilla:")).toList());
        game.setScreen(MapCursor::new);
        game.waitTicks(2);
    }
    private static DialogStack event() {
        var stack = new DialogStack(null, (view, choice) -> {});
        stack.add(new DialogView(UUID.randomUUID().toString(), 1, DialogView.Kind.EVENT, "국내 첫 코로나 확진", "", "중국 우한시에서 입국한 35세 중국 국적 여성이 인천국제공항 검역 과정에서 코로나19 양성 판정을 받았습니다.", "", "", "", List.of(), List.of(new DialogView.Choice("ok", "대비책을 강구하라."))));
        return stack;
    }
    private static void chosen(ClientGameTestContext game) {
        for (String mode : List.of("supply", "army")) {
            MapModeHudTest.press(game, mode);
            settle(game, mode);
            var cards = game.computeOnClient(c -> CommanderPanels.selectedCards());
            rows.add("| 고른 부대 →" + mode + " | " + cards + " |");
            if (!cards.equals(Set.of("A"))) problems.add("고른 부대 →" + mode + ": A became " + cards);
        }
    }
    private static void silent(ClientGameTestContext game) {
        host.blocked = true;
        onServer(game, () -> {
            var player = host.player;
            ServerPlayNetworking.send(player, new UnitHud.Snapshot(player.level().dimension().identifier().toString(), List.of(new UnitHud.Counter("stack", "KOR", "infantry", 1, player.getX(), player.getY() - 10, player.getZ() + 4, 1, 1, 0, UnitHud.Status.IDLE))));
        });
        game.waitTicks(3);
        var before = HudFrameChecks.art(game);
        if (!before.contains(MARKER)) throw new AssertionError("The unit marker must be drawn: " + before);
        game.waitTicks(100);
        var after = HudFrameChecks.art(game);
        for (String part : parts(before)) if (!shows(after, part)) problems.add("같은 지도 5초 침묵: " + part + " disappears");
        if (!after.contains(MARKER)) problems.add("같은 지도 5초 침묵: the unit marker disappears");
        photo(game, "silent");
        game.runOnClient(c -> HudFrameChecks.start());
        MapModeHudTest.press(game, "navy");
        game.waitFor(c -> here(c, "navy"));
        game.waitTicks(5);
        if (game.computeOnClient(c -> HudFrameChecks.stop()).stream().anyMatch(frame -> !frame.dimension().equals(key("army").identifier().toString()) && frame.art().contains(MARKER))) problems.add("the unit marker of the old map stays on the new map");
        host.blocked = false;
        settle(game, "navy");
        MapModeHudTest.press(game, "army");
        settle(game, "army");
    }
    private static void released(ClientGameTestContext game, CountryHud hud) {
        host.blocked = true;
        MapModeHudTest.press(game, "navy");
        game.waitFor(c -> here(c, "navy"));
        game.waitTicks(3);
        if (!shows(HudFrameChecks.art(game), CARDS)) problems.add("나라 해제 전: the old cards must stay until the new ones arrive");
        onServer(game, () -> ServerPlayNetworking.send(host.player, HudPayloads.State.HIDDEN));
        game.waitTicks(3);
        var art = HudFrameChecks.art(game);
        if (!parts(art).equals(List.of(MODES))) problems.add("나라 해제: only the map mode bar must stay for observers: " + parts(art));
        if (art.stream().anyMatch(name -> name.startsWith("vanilla:"))) problems.add("나라 해제: vanilla HUD " + art);
        photo(game, "released");
        onServer(game, () -> ServerPlayNetworking.send(host.player, new MapModePayloads.State(false)));
        game.waitTicks(3);
        art = HudFrameChecks.art(game);
        if (!parts(art).isEmpty()) problems.add("캠페인 종료: " + parts(art) + " stay");
        onServer(game, () -> {
            ServerPlayNetworking.send(host.player, new MapModePayloads.State(true));
            ServerPlayNetworking.send(host.player, HudPayloads.State.of("KOR", hud));
        });
        game.waitTicks(3);
        art = HudFrameChecks.art(game);
        if (!shows(art, "상단 막대") || shows(art, CARDS)) problems.add("다시 배정: only the new top bar must be shown: " + parts(art));
        host.blocked = false;
        game.setScreen(MapCursor::new);
        settle(game, "navy");
        MapModeHudTest.press(game, "army");
        settle(game, "army");
    }
    public static void run(ClientGameTestContext game, MenuView menu) {
        var hud = HudAlertBarTest.with(menu.hud(), 8, 12, 39);
        game.getInput().resizeWindow(WIDTH, HEIGHT);
        game.runOnClient(c -> c.options.guiScale().set(2));
        host = new Host(game.computeOnClient(c -> c.getSingleplayerServer()));
        rows.clear();
        problems.clear();
        if (!registered) { registered = true; ServerTickEvents.END_SERVER_TICK.register(server -> { if (host != null && host.server == server) host.tick(); }); }
        var home = onServer(game, () -> host.player.level().dimension());
        var position = onServer(game, host.player::position);
        var gameMode = onServer(game, () -> host.player.gameMode.getGameModeForPlayer());
        try {
            onServer(game, () -> {
                channels(true);
                host.player.setGameMode(GameType.ADVENTURE);
                var abilities = host.player.getAbilities();
                abilities.mayfly = true;
                abilities.flying = true;
                host.player.onUpdateAbilities();
                host.player.getInventory().setItem(0, new ItemStack(Items.COMPASS));
            });
            game.setScreen(() -> null);
            game.waitTicks(5);
            var waiting = HudFrameChecks.art(game);
            photo(game, "before-start");
            if (waiting.stream().anyMatch(art -> art.startsWith("vanilla:"))) problems.add("시작 전: vanilla HUD " + waiting.stream().filter(art -> art.startsWith("vanilla:")).toList());
            onServer(game, () -> {
                ServerPlayNetworking.send(host.player, HudPayloads.State.of("KOR", hud));
                ServerPlayNetworking.send(host.player, new MapModePayloads.State(true));
                host.move("army");
            });
            settle(game, "army");
            game.setScreen(MapCursor::new);
            game.getInput().setCursorPos(WIDTH / 2., HEIGHT / 2.);
            game.runOnClient(c -> CommanderPanels.select("A", false));
            game.waitTicks(3);
            var plain = HudFrameChecks.art(game);
            if (parts(plain).size() < PARTS.size()) throw new AssertionError("The army map must show every part: " + parts(plain));
            game.setScreen(() -> new ScreenMenu(menu));
            game.waitTicks(3);
            var window = new HashSet<>(HudFrameChecks.art(game));
            window.removeAll(plain);
            window.removeIf(art -> art.startsWith("commander/") || art.startsWith("vanilla:"));
            if (window.isEmpty()) throw new AssertionError("The politics window must add its own art");
            game.setScreen(MapCursor::new);
            for (boolean immediate : new boolean[]{false, true}) {
                host.immediate = immediate;
                String server = immediate ? "바로 보내기" : "20틱마다";
                for (String mode : List.of("navy", "air", "supply", "army")) travel(game, server + "·지도", mode, true, Set.of());
                game.setScreen(() -> new ScreenMenu(menu));
                for (String mode : List.of("navy", "air", "supply", "army")) travel(game, server + "·창", mode, true, window);
                game.setScreen(() -> null);
                for (String mode : List.of("navy", "air", "supply", "army")) travel(game, server + "·화면 없음", mode, false, Set.of());
                game.setScreen(MapCursor::new);
            }
            host.delay = 1;
            for (boolean immediate : new boolean[]{false, true}) {
                host.immediate = immediate;
                for (String mode : List.of("navy", "air", "supply", "army")) travel(game, (immediate ? "바로 보내기" : "20틱마다") + "·짧은 로딩", mode, true, Set.of());
            }
            host.delay = LOADING;
            game.runOnClient(c -> CommanderPanels.select("A", false));
            game.waitTicks(3);
            for (String mode : List.of("navy", "air", "supply", "army")) delayed(game, mode);
            game.setScreen(MapCursor::new);
            game.runOnClient(c -> CommanderPanels.select("A", false));
            game.getInput().setCursorPos(WIDTH / 2., HEIGHT / 2.);
            game.waitTicks(3);
            screen(game, "chat", () -> new ChatScreen("", false));
            screen(game, "pause", () -> new PauseScreen(true));
            screen(game, "inventory", () -> new InventoryScreen(net.minecraft.client.Minecraft.getInstance().player));
            screen(game, "event", CommanderHudContinuityTest::event);
            chosen(game);
            silent(game);
            released(game, hud);
            for (boolean open : new boolean[]{false, true}) {
                String name = open ? "window" : "map";
                if (open) game.setScreen(() -> new ScreenMenu(menu)); else game.setScreen(MapCursor::new);
                game.runOnClient(c -> CommanderPanels.select("A", false));
                game.waitTicks(3);
                photo(game, name + "-1-before");
                host.blocked = true;
                MapModeHudTest.press(game, "navy");
                game.waitFor(c -> LoadingScreen.shown());
                game.waitTicks(4);
                photo(game, name + "-2-loading");
                game.waitFor(c -> here(c, "navy"));
                game.waitTicks(2);
                photo(game, name + "-3-after");
                host.blocked = false;
                settle(game, "navy");
                photo(game, name + "-4-arrived");
                MapModeHudTest.press(game, "army");
                settle(game, "army");
            }
            game.setScreen(MapCursor::new);
            game.runOnClient(c -> CommanderPanels.select("A", false));
            game.waitTicks(25);
            var sent = click(game, spots(game));
            rows.add("| 새 카드 | 눌러 보낸 패킷 " + sent + " |");
            if (sent.isEmpty()) problems.add("the click check must see the packets of fresh cards");
            game.runOnClient(c -> { MapModeHud.reset(); CommanderHud.reset(); ClientCampaignHud.accept(HudPayloads.State.HIDDEN); });
            onServer(game, () -> channels(false));
            game.setScreen(() -> null);
            game.waitTicks(5);
            var other = HudFrameChecks.art(game);
            if (!other.containsAll(Set.of(HudFrameChecks.HOTBAR, "vanilla:hud/heart/container")) || !parts(other).isEmpty()) problems.add("HOI가 아닌 서버: only the vanilla HUD must be shown: " + other);
            photo(game, "other-server");
        } finally {
            rows.forEach(row -> System.out.println("HUD-FRAMES " + row));
            problems.forEach(problem -> System.out.println("HUD-PROBLEM " + problem));
            host.delay = 0;
            game.setScreen(() -> null);
            onServer(game, () -> {
                channels(false);
                HudFrameChecks.server(true);
                host.player.getInventory().setItem(0, ItemStack.EMPTY);
                host.player.setGameMode(gameMode);
                host.player.teleportTo(host.server.getLevel(home), position.x, position.y, position.z, Set.of(), 0, 0, false);
            });
            game.waitFor(c -> c.level.dimension().equals(home) && !HudFrameChecks.loading(c));
            game.runOnClient(c -> { MapModeHud.reset(); CommanderHud.reset(); ClientCampaignHud.accept(HudPayloads.State.HIDDEN); });
            host = null;
        }
        if (!problems.isEmpty()) throw new AssertionError("The HOI HUD must leave only while the loading screen is shown:\n" + String.join("\n", problems));
    }
}
