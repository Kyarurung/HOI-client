package dev.hoi.client.loading;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.map.MapModeHud;
import dev.hoi.client.map.MapModeHudTest;
import dev.hoi.client.screen.ScreenMenu;
import dev.hoi.client.screen.dialog.DialogCoordinator;
import dev.hoi.client.screen.dialog.DialogStack;
import dev.hoi.client.screen.map.MapCursor;
import dev.hoi.client.ui.UiPanelSlideTest;
import dev.hoi.client.ui.hud.HudAlertBarTest;
import dev.hoi.client.ui.hud.HudFrameChecks;
import dev.hoi.client.ui.hud.HudFrameChecks.Frame;
import dev.hoi.protocol.country.CountryHud;
import dev.hoi.protocol.dialog.DialogPayloads;
import dev.hoi.protocol.dialog.DialogView;
import dev.hoi.protocol.menu.MenuView;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.lang.reflect.Modifier;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Random;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.function.Supplier;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.ServerReconfigScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.ServerConfigurationPacketListenerImpl;

public final class LoadingScreenTest {
    private enum Web { WHOLE, BROKEN, SILENT }
    private static volatile Web web = Web.WHOLE;
    private static boolean buttons;
    private static final List<String> problems = new ArrayList<>();
    private LoadingScreenTest() {}
    private static void expect(boolean held, String problem) { if (!held) problems.add(problem); }
    private static Object read(Class<?> owner, String name) {
        try {
            var field = owner.getDeclaredField(name);
            field.setAccessible(true);
            return field.get(null);
        } catch (ReflectiveOperationException failure) { throw new AssertionError(failure); }
    }
    private static Map<String, String> state(Screen screen) {
        var values = new TreeMap<String, String>();
        for (Class<?> type = screen.getClass(); type != Screen.class && type != Object.class; type = type.getSuperclass())
            for (var field : type.getDeclaredFields()) if (!Modifier.isStatic(field.getModifiers()) && !field.getName().equals("refreshTicks") && (field.getType().isPrimitive() || field.getType().isEnum() || field.getType() == String.class)) try {
                field.setAccessible(true);
                values.put(field.getName(), String.valueOf(field.get(screen)));
            } catch (IllegalAccessException failure) { throw new AssertionError(failure); }
        for (var child : screen.children()) if (child instanceof net.minecraft.client.gui.components.EditBox box) values.put("typed", box.getValue() + "|" + box.getCursorPosition() + "|" + (screen.getFocused() == box));
        return values;
    }
    private static boolean at(Minecraft client, String mode) { return client.level != null && client.level.dimension().equals(LoadingServerChecks.key(mode)) && !HudFrameChecks.loading(client); }
    private static void frames(String name, List<Frame> frames) {
        int first = 0, last = frames.size() - 1;
        while (first <= last && !frames.get(first).loading()) first++;
        while (last >= first && !frames.get(last).loading()) last--;
        if (first > last) { problems.add(name + ": no loading screen was drawn"); return; }
        for (int i = first; i <= last; i++) expect(frames.get(i).loading(), name + ": the loading screen left and came back at frame " + i);
        for (int i = 0; i < frames.size(); i++) {
            expect(!frames.get(i).vanilla(), name + ": the vanilla loading screen was drawn at frame " + i);
            if (frames.get(i).loading()) for (String art : frames.get(i).art()) expect(art.startsWith("loading/"), name + ": " + art + " is drawn with the loading screen");
        }
        System.out.println("LOADING-FRAMES " + name + " before " + first + " loading " + (last - first + 1) + " after " + (frames.size() - 1 - last));
    }
    private static void photo(ClientGameTestContext game, String name) { game.takeScreenshot("hoi-loading-" + name + "-2560x1440-gui2"); }
    private static void meddle(ClientGameTestContext game) {
        var input = game.getInput();
        for (int key : new int[]{InputConstants.KEY_E, InputConstants.KEY_ESCAPE, InputConstants.KEY_RETURN, InputConstants.KEY_BACKSPACE}) input.pressKey(key);
        input.typeChars("가나다");
        input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        input.pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        input.scroll(-3);
    }
    private static void change(ClientGameTestContext game, String name, String mode, boolean photos) {
        var screen = game.computeOnClient(client -> client.gui.screen());
        var before = screen == null ? Map.<String, String>of() : game.computeOnClient(client -> state(screen));
        var art = new HashSet<>(HudFrameChecks.art(game));
        var mouse = game.computeOnClient(client -> List.of(client.mouseHandler.xpos(), client.mouseHandler.ypos(), client.mouseHandler.isMouseGrabbed()));
        if (photos) photo(game, name + "-1-before");
        var sounds = new CopyOnWriteArrayList<String>();
        SoundEventListener listener = (sound, event, range) -> sounds.add(sound.getIdentifier().toString());
        game.runOnClient(client -> { client.getSoundManager().addListener(listener); HudFrameChecks.start(); });
        game.runOnClient(client -> { if (!MapModeHud.request(mode, "", null)) throw new AssertionError(name + ": the map must change to " + mode); });
        game.waitFor(client -> LoadingScreen.shown());
        var tip = game.computeOnClient(client -> read(LoadingScreen.class, "tip"));
        var picture = game.computeOnClient(client -> read(LoadingPicture.class, "shown"));
        meddle(game);
        if (photos) photo(game, name + "-2-loading");
        game.waitFor(client -> {
            if (LoadingScreen.shown() && (read(LoadingScreen.class, "tip") != tip || read(LoadingPicture.class, "shown") != picture)) throw new AssertionError(name + ": the picture and the tip must stay for one change");
            return at(client, mode);
        });
        if (photos) photo(game, name + "-3-after");
        game.waitTicks(10);
        frames(name, game.computeOnClient(client -> { client.getSoundManager().removeListener(listener); return HudFrameChecks.stop(); }));
        expect(game.computeOnClient(client -> client.gui.screen()) == screen, name + ": the open window changed to " + game.computeOnClient(client -> client.gui.screen()));
        if (screen != null) {
            var after = game.computeOnClient(client -> state(screen));
            before.forEach((field, value) -> expect(value.equals(after.get(field)), name + ": " + field + " changed from " + value + " to " + after.get(field)));
        }
        expect(game.computeOnClient(client -> List.of(client.mouseHandler.xpos(), client.mouseHandler.ypos(), client.mouseHandler.isMouseGrabbed())).equals(mouse), name + ": the mouse moved");
        expect(sounds.isEmpty(), name + ": sounds were played " + sounds);
        var now = HudFrameChecks.art(game);
        art.removeIf(piece -> piece.startsWith("map_modes/"));
        art.removeAll(now);
        expect(art.isEmpty(), name + ": these pictures did not come back " + art);
        expect(read(LoadingPicture.class, "shown") == null, name + ": the picture stays on the GPU");
    }
    private static DialogView event() {
        return new DialogView(UUID.randomUUID().toString(), 1, DialogView.Kind.EVENT, "국내 첫 코로나 확진", "", "중국 우한시에서 입국한 35세 중국 국적 여성이 인천국제공항 검역 과정에서 코로나19 양성 판정을 받았습니다.", "", "", "", List.of(), List.of(new DialogView.Choice("ok", "대비책을 강구하라.")));
    }
    private static BufferedImage picture(ClientGameTestContext game, String name) {
        try { return ImageIO.read(game.takeScreenshot("hoi-loading-" + name + "-2560x1440-gui2").toFile()); }
        catch (IOException failure) { throw new java.io.UncheckedIOException(failure); }
    }
    private static int different(BufferedImage one, BufferedImage two) {
        int count = 0;
        for (int y = 0; y < one.getHeight(); y++) for (int x = 0; x < one.getWidth(); x++) if (one.getRGB(x, y) != two.getRGB(x, y)) count++;
        return count;
    }
    private static void refused(ClientGameTestContext game) {
        game.setScreen(MapCursor::new);
        game.getInput().setCursorPos(1300, 700);
        game.waitTicks(40);
        String mode = game.computeOnClient(client -> MapModeHud.mode());
        var before = picture(game, "refused-1-before");
        for (int i = 0, moved = 1; moved > 0; i++) {
            if (i == 5) throw new AssertionError("refused: the map itself must stop changing before the comparison");
            game.waitTicks(200);
            var later = picture(game, "refused-1-before");
            moved = different(before, later);
            before = later;
        }
        LoadingServerChecks.ignored = true;
        game.runOnClient(client -> { HudFrameChecks.start(); MapModeHud.request("supply", "", null); });
        game.waitTicks(20);
        photo(game, "refused-2-loading");
        int ticks = 20 + game.waitFor(client -> !LoadingScreen.shown(), 260);
        LoadingServerChecks.ignored = false;
        frames("refused", game.computeOnClient(client -> HudFrameChecks.stop()));
        expect(ticks <= 210, "refused: the loading screen stayed for " + ticks + " ticks");
        expect(mode.equals(game.computeOnClient(client -> MapModeHud.mode())), "refused: the map must stay");
        game.waitTicks(40);
        int pixels = different(before, picture(game, "refused-3-after"));
        expect(pixels == 0, "refused: " + pixels + " pixels changed");
        System.out.println("LOADING-REFUSED " + ticks + " ticks, " + pixels + " pixels changed");
    }
    private static void panel(ClientGameTestContext game, MenuView menu) {
        game.runOnClient(client -> UiPanelSlideTest.live());
        game.setScreen(MapCursor::new);
        game.waitTicks(20);
        game.runOnClient(client -> HudFrameChecks.start());
        game.setScreen(() -> new ScreenMenu(menu));
        game.waitFor(client -> UiPanelSlideTest.places().equals("{POLITICS=0}"));
        game.waitTicks(2);
        var opened = places(game.computeOnClient(client -> HudFrameChecks.stop()));
        expect(opened.size() > 3 && opened.getLast().equals("{POLITICS=0}"), "panel: the panel must slide in when it is opened " + opened);
        game.runOnClient(client -> HudFrameChecks.start());
        game.runOnClient(client -> MapModeHud.request("navy", "", null));
        game.waitFor(client -> at(client, "navy"));
        game.waitTicks(20);
        var changed = places(game.computeOnClient(client -> HudFrameChecks.stop()));
        expect(changed.equals(List.of("{POLITICS=0}")), "panel: the open panel must not slide in again after the loading screen " + changed);
        LoadingServerChecks.ignored = true;
        game.runOnClient(client -> MapModeHud.request("air", "", null));
        game.waitFor(client -> LoadingScreen.covers());
        game.waitTicks(5);
        game.setScreen(MapCursor::new);
        game.runOnClient(client -> HudFrameChecks.start());
        LoadingServerChecks.ignored = false;
        LoadingServerChecks.onPlayer(game, player -> LoadingServerChecks.move(player, "air"));
        game.waitFor(client -> at(client, "air"));
        game.waitTicks(20);
        var closed = places(game.computeOnClient(client -> HudFrameChecks.stop().stream().filter(frame -> !frame.loading()).toList()));
        expect(closed.equals(List.of("{}")), "panel: a panel closed under the loading screen must not slide out after it " + closed);
        game.runOnClient(client -> UiPanelSlideTest.settle());
    }
    private static List<String> places(List<Frame> frames) { return frames.stream().map(Frame::panels).distinct().toList(); }
    private static void arriving(ClientGameTestContext game, MenuView menu) {
        game.setScreen(() -> new ScreenMenu(menu));
        game.waitTicks(3);
        var screen = game.computeOnClient(client -> client.gui.screen());
        var view = event();
        LoadingServerChecks.ignored = true;
        game.runOnClient(client -> { HudFrameChecks.start(); MapModeHud.request("supply", "", null); });
        game.waitFor(client -> LoadingScreen.shown());
        LoadingServerChecks.onPlayer(game, player -> ServerPlayNetworking.send(player, DialogPayloads.Show.of(view, true)));
        game.waitTicks(10);
        expect(game.computeOnClient(client -> client.gui.screen()) == screen, "arriving: the event must wait for the end of the loading screen");
        LoadingServerChecks.ignored = false;
        LoadingServerChecks.onPlayer(game, player -> LoadingServerChecks.move(player, "supply"));
        game.waitFor(client -> at(client, "supply"));
        game.waitTicks(5);
        frames("arriving", game.computeOnClient(client -> HudFrameChecks.stop()));
        game.runOnClient(client -> expect(client.gui.screen() instanceof DialogStack stack && stack.find(view.token()) != null && stack.backdrop() == screen, "arriving: the event must open over the window after the loading screen"));
        photo(game, "arriving-after");
        change(game, "event-over-window", "air", false);
        game.runOnClient(client -> DialogCoordinator.close(view.token()));
        game.waitTicks(2);
        expect(game.computeOnClient(client -> client.gui.screen()) == screen, "arriving: the window under the event must stay");
    }
    private static void repeated(ClientGameTestContext game) {
        game.setScreen(MapCursor::new);
        game.runOnClient(client -> { HudFrameChecks.start(); MapModeHud.request("navy", "", null); });
        game.waitFor(client -> LoadingScreen.shown() && client.level.dimension().equals(LoadingServerChecks.key("navy")));
        LoadingServerChecks.onPlayer(game, player -> LoadingServerChecks.move(player, "air"));
        LoadingServerChecks.onPlayer(game, player -> LoadingServerChecks.move(player, "supply"));
        game.waitFor(client -> client.level.dimension().equals(LoadingServerChecks.key("supply")));
        game.waitFor(client -> !HudFrameChecks.loading(client));
        game.waitTicks(5);
        frames("repeated", game.computeOnClient(client -> HudFrameChecks.stop()));
        LoadingServerChecks.asked.clear();
        LoadingServerChecks.ignored = true;
        for (String mode : List.of("army", "navy", "air")) {
            MapModeHudTest.press(game, mode);
            game.waitTick();
        }
        LoadingServerChecks.ignored = false;
        LoadingServerChecks.onPlayer(game, player -> LoadingServerChecks.move(player, "army"));
        game.waitFor(client -> at(client, "army"));
        game.waitTicks(20);
        expect(LoadingServerChecks.asked.equals(List.of("army")), "repeated: clicks under the loading screen asked for " + LoadingServerChecks.asked);
    }
    private static void resized(ClientGameTestContext game, MenuView menu) {
        game.setScreen(() -> new ScreenMenu(menu));
        game.waitTicks(3);
        var screen = game.computeOnClient(client -> client.gui.screen());
        LoadingServerChecks.ignored = true;
        game.runOnClient(client -> { HudFrameChecks.start(); MapModeHud.request("navy", "", null); });
        game.waitFor(client -> LoadingScreen.shown());
        for (int[] size : new int[][]{{1600, 1000}, {1280, 1024}, {3440, 1440}}) {
            game.getInput().resizeWindow(size[0], size[1]);
            game.waitTicks(3);
            game.takeScreenshot("hoi-loading-resized-" + size[0] + "x" + size[1] + "-gui2");
        }
        LoadingServerChecks.ignored = false;
        LoadingServerChecks.onPlayer(game, player -> LoadingServerChecks.move(player, "navy"));
        game.waitFor(client -> at(client, "navy"));
        game.waitTicks(3);
        frames("resized", game.computeOnClient(client -> HudFrameChecks.stop()));
        game.runOnClient(client -> expect(client.gui.screen() == screen && screen.width == client.getWindow().getGuiScaledWidth(), "resized: the window must stay and take the new size"));
        game.getInput().resizeWindow(2560, 1440);
        game.waitTicks(3);
    }
    private static void sequence(ClientGameTestContext game, MenuView menu) {
        game.setScreen(() -> new ScreenMenu(menu));
        game.getInput().setCursorPos(2000, 500);
        game.waitTicks(40);
        int shot = 0;
        for (; shot < 8; shot++) { game.takeScreenshot("hoi-loading-sequence-" + String.format("%03d", shot)); game.waitTick(); }
        game.runOnClient(client -> MapModeHud.request("army", "", null));
        do { game.waitTick(); game.takeScreenshot("hoi-loading-sequence-" + String.format("%03d", shot++)); } while (!game.computeOnClient(client -> at(client, "army")) && shot < 120);
        for (int i = 0; i < 8; i++) { game.waitTick(); game.takeScreenshot("hoi-loading-sequence-" + String.format("%03d", shot++)); }
    }
    public static void maps(ClientGameTestContext game, MenuView menu) {
        problems.clear();
        var hud = HudAlertBarTest.with(menu.hud(), 8, 12, 39);
        game.getInput().resizeWindow(2560, 1440);
        game.runOnClient(client -> client.options.guiScale().set(2));
        LoadingServerChecks.register();
        LoadingServerChecks.onPlayer(game, player -> { LoadingServerChecks.play(player, hud); LoadingServerChecks.move(player, "army"); });
        game.waitFor(client -> at(client, "army"));
        game.getInput().setCursorPos(1300, 700);
        game.waitTicks(20);
        change(game, "no-window", "navy", true);
        game.setScreen(MapCursor::new);
        change(game, "cursor", "air", true);
        Supplier<Screen> window = () -> new ScreenMenu(menu);
        game.setScreen(window);
        game.getInput().setCursorPos(300, 1000);
        game.waitTicks(3);
        game.getInput().scroll(-4);
        game.waitTicks(3);
        change(game, "window", "supply", true);
        change(game, "window-operatives", "operatives", false);
        change(game, "window-raids", "raids", false);
        game.setScreen(() -> new ChatScreen("", false));
        game.getInput().typeChars("대한민국");
        game.waitTick();
        change(game, "typed", "army", true);
        panel(game, menu);
        arriving(game, menu);
        repeated(game);
        refused(game);
        resized(game, menu);
        sequence(game, menu);
        game.setScreen(() -> null);
        finish();
    }
    private static byte[] pack() throws IOException {
        var bytes = new ByteArrayOutputStream();
        try (var zip = new ZipOutputStream(bytes)) {
            zip.setLevel(0);
            zip.putNextEntry(new ZipEntry("pack.mcmeta"));
            int format = net.minecraft.SharedConstants.getCurrentVersion().packVersion(net.minecraft.server.packs.PackType.CLIENT_RESOURCES).major();
            zip.write(("{\"pack\":{\"description\":\"\",\"min_format\":" + format + ",\"max_format\":" + format + "}}").getBytes(StandardCharsets.UTF_8));
            zip.putNextEntry(new ZipEntry("assets/hoi/filler.bin"));
            var filler = new byte[4 << 20];
            new Random(1).nextBytes(filler);
            zip.write(filler);
        }
        return bytes.toByteArray();
    }
    private static void connect(ClientGameTestContext game, int port) {
        game.runOnClient(client -> {
            HudFrameChecks.start();
            String address = "localhost:" + port;
            ConnectScreen.startConnecting(new TitleScreen(), client, ServerAddress.parseString(address), new ServerData("HOI", address, ServerData.Type.OTHER), false, null);
        });
    }
    private static void joined(String name, List<Frame> frames, boolean shown) {
        var order = new ArrayList<String>();
        for (var frame : frames) {
            String step = (frame.loading() ? "HOI" : "바닐라") + ":" + (frame.screen().isEmpty() ? "없음" : frame.screen());
            if (order.isEmpty() || !order.getLast().equals(step)) order.add(step);
        }
        System.out.println("LOADING-JOIN " + name + " " + order);
        expect(frames.stream().noneMatch(Frame::vanilla) || !shown, name + ": the vanilla loading screen was drawn " + order);
        expect(frames.stream().anyMatch(Frame::loading) == shown, name + ": the loading screen must " + (shown ? "" : "not ") + "be drawn " + order);
        boolean covered = false;
        for (var frame : frames) {
            covered |= frame.loading();
            expect(!covered || frame.loading() || !List.of("ConnectScreen", "ServerReconfigScreen").contains(frame.screen()), name + ": the vanilla screen came back from under the loading screen " + order);
            if (frame.loading()) for (String art : frame.art()) expect(art.startsWith("loading/"), name + ": " + art + " is drawn with the loading screen");
            expect(!frame.loading() || !frame.button(), name + ": a button is drawn on the loading screen");
            buttons |= !frame.loading() && frame.button() && frame.screen().equals("ConnectScreen");
        }
    }
    private static void leave(ClientGameTestContext game) {
        game.runOnClient(client -> client.disconnectFromWorld(Component.empty()));
        game.waitFor(client -> client.level == null && client.getConnection() == null);
        game.waitTicks(5);
        expect(!game.computeOnClient(client -> LoadingScreen.shown()), "The loading screen must not stay after leaving");
    }
    private static void press(ClientGameTestContext game, String name) {
        var screen = game.computeOnClient(client -> client.gui.screen());
        var place = game.computeOnClient(client -> {
            var button = screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast).findFirst().orElseThrow();
            if (!button.active) throw new AssertionError(name + ": the hidden button must be one that could be pressed");
            int scale = client.getWindow().getGuiScale();
            return new int[]{(button.getX() + button.getWidth() / 2) * scale, (button.getY() + button.getHeight() / 2) * scale};
        });
        var input = game.getInput();
        input.setCursorPos(place[0], place[1]);
        game.waitTick();
        input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        for (int key : new int[]{InputConstants.KEY_TAB, InputConstants.KEY_RETURN, InputConstants.KEY_TAB, InputConstants.KEY_SPACE, InputConstants.KEY_NUMPADENTER, InputConstants.KEY_ESCAPE}) input.pressKey(key);
        game.waitTicks(2);
        game.runOnClient(client -> {
            expect(client.gui.screen() == screen && LoadingScreen.covers(), name + ": pressing the place of the button changed the screen to " + client.gui.screen());
            expect(screen.getFocused() == null, name + ": Tab reached the hidden button");
        });
    }
    private static void enter(ClientGameTestContext game) {
        for (int i = 0; i < 2400 && !game.computeOnClient(client -> client.player != null && !HudFrameChecks.loading(client)); i++) { game.waitTick(); game.tryClickScreenButton("gui.proceed"); }
        expect(game.computeOnClient(client -> client.player != null), "The world must open");
    }
    private static void undelivered(ClientGameTestContext game, int port, Web answer) {
        String name = "pack-" + answer.name().toLowerCase(java.util.Locale.ROOT);
        web = answer;
        connect(game, port);
        game.waitFor(client -> client.gui.screen() instanceof ConfirmScreen, 1200);
        game.clickScreenButton("gui.proceed");
        game.waitFor(client -> LoadingScreen.covers() && LoadingDownload.active(), 1200);
        long start = System.nanoTime();
        int ticks = game.waitFor(client -> {
            if (System.nanoTime() - start > 60_000_000_000L) throw new AssertionError(name + ": the loading screen stays when the pack does not arrive");
            return !LoadingDownload.active();
        }, ClientGameTestContext.NO_TIMEOUT);
        System.out.println("LOADING-LEFT " + name + " " + ticks + " ticks " + (System.nanoTime() - start) / 1_000_000 + " ms");
        enter(game);
        web = Web.WHOLE;
        game.waitTicks(30);
        photo(game, name);
        joined(name, game.computeOnClient(client -> HudFrameChecks.stop()), true);
        leave(game);
    }
    private static void hold(ClientGameTestContext game, int port) {
        LoadingServerChecks.held = true;
        connect(game, port);
        game.waitFor(client -> LoadingScreen.covers() && client.gui.screen() instanceof ConnectScreen, 1200);
        game.waitTicks(3);
    }
    private static void failed(ClientGameTestContext game, String name) {
        long start = System.nanoTime();
        int ticks = game.waitFor(client -> {
            if (System.nanoTime() - start > 100_000_000_000L) throw new AssertionError(name + ": the loading screen stays");
            return !LoadingScreen.shown() && client.gui.screen() instanceof DisconnectedScreen;
        }, ClientGameTestContext.NO_TIMEOUT);
        LoadingServerChecks.held = false;
        System.out.println("LOADING-LEFT " + name + " " + ticks + " ticks " + (System.nanoTime() - start) / 1_000_000 + " ms");
        game.waitFor(client -> client.gui.overlay() == null, 1200);
        game.waitTicks(3);
        photo(game, name);
        joined(name, game.computeOnClient(client -> HudFrameChecks.stop()), true);
    }
    public static void join(ClientGameTestContext game, CountryHud hud) {
        try { joining(game, hud); } catch (IOException | java.security.NoSuchAlgorithmException failure) { throw new AssertionError(failure); }
    }
    private static void joining(ClientGameTestContext game, CountryHud hud) throws IOException, java.security.NoSuchAlgorithmException {
        problems.clear();
        game.getInput().resizeWindow(2560, 1440);
        game.runOnClient(client -> client.options.guiScale().set(2));
        var zip = pack();
        var site = com.sun.net.httpserver.HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        var workers = Executors.newCachedThreadPool(Thread.ofPlatform().daemon().factory());
        site.setExecutor(workers);
        site.createContext("/", exchange -> {
            exchange.sendResponseHeaders(200, zip.length);
            try (var output = exchange.getResponseBody()) {
                for (int i = 0; i < zip.length; i += 1 << 17) {
                    output.write(zip, i, Math.min(1 << 17, zip.length - i)); output.flush(); Thread.sleep(120);
                    if (i < zip.length / 2 || web == Web.WHOLE) continue;
                    if (web == Web.BROKEN) return;
                    while (web == Web.SILENT) Thread.sleep(50);
                    return;
                }
            } catch (InterruptedException stop) { Thread.currentThread().interrupt(); }
        });
        site.start();
        var properties = new Properties();
        int port;
        try (var socket = new ServerSocket(0)) { port = socket.getLocalPort(); }
        properties.setProperty("server-port", String.valueOf(port));
        properties.setProperty("resource-pack", "http://127.0.0.1:" + site.getAddress().getPort() + "/pack.zip");
        properties.setProperty("resource-pack-sha1", HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(zip)));
        properties.setProperty("require-resource-pack", "true");
        LoadingServerChecks.register();
        LoadingServerChecks.holding();
        try (var server = game.worldBuilder().createServer(properties); var cut = new LoadingRelay(port); var silent = new LoadingRelay(port)) {
            connect(game, port);
            game.waitFor(client -> client.gui.screen() instanceof ConfirmScreen, 1200);
            game.waitTicks(3);
            photo(game, "join-1-question");
            game.clickScreenButton("menu.disconnect");
            game.waitFor(client -> client.gui.screen() instanceof DisconnectedScreen || client.gui.screen() instanceof TitleScreen || client.gui.screen() instanceof net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen);
            game.waitTicks(3);
            photo(game, "join-2-declined");
            expect(!game.computeOnClient(client -> LoadingScreen.shown()), "declined: the loading screen must leave");
            game.runOnClient(client -> HudFrameChecks.stop());
            undelivered(game, port, Web.BROKEN);
            undelivered(game, port, Web.SILENT);
            connect(game, port);
            game.waitFor(client -> client.gui.screen() instanceof ConfirmScreen, 1200);
            game.clickScreenButton("gui.proceed");
            game.waitFor(client -> LoadingScreen.covers() && LoadingDownload.progress() > .3f, 1200);
            photo(game, "join-3-download");
            press(game, "connecting");
            photo(game, "join-4-pressed");
            boolean[] seen = new boolean[2];
            for (int i = 0; i < 2400 && !game.computeOnClient(client -> client.player != null && !HudFrameChecks.loading(client)); i++) {
                game.waitTick();
                if (!seen[0] && game.computeOnClient(client -> LoadingScreen.covers() && client.gui.overlay() != null)) { seen[0] = true; photo(game, "join-5-applying"); }
                if (!seen[1] && game.computeOnClient(client -> LoadingScreen.covers() && client.level != null)) { seen[1] = true; photo(game, "join-6-world"); }
            }
            game.waitTicks(5);
            photo(game, "join-7-joined");
            joined("first join", game.computeOnClient(client -> HudFrameChecks.stop()), true);
            server.runOnServer(s -> { var player = s.getPlayerList().getPlayers().getFirst(); LoadingServerChecks.play(player, hud); LoadingServerChecks.move(player, "army"); });
            game.waitFor(client -> at(client, "army") && MapModeHud.mode().equals("army"));
            game.waitTicks(5);
            LoadingServerChecks.ignored = true;
            game.runOnClient(client -> MapModeHud.request("navy", "", null));
            game.waitFor(client -> LoadingScreen.shown());
            server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().connection.disconnect(Component.literal("서버가 닫혔습니다")));
            game.waitFor(client -> client.level == null);
            game.waitTicks(5);
            photo(game, "kicked-while-loading");
            expect(!game.computeOnClient(client -> LoadingScreen.shown()) && game.computeOnClient(client -> client.gui.screen() instanceof DisconnectedScreen), "kicked: the reason must be shown without the loading screen");
            LoadingServerChecks.ignored = false;
            hold(game, cut.port());
            cut.cut();
            failed(game, "connection-cut");
            hold(game, silent.port());
            silent.silence();
            failed(game, "server-silent");
            connect(game, port);
            enter(game);
            game.runOnClient(client -> HudFrameChecks.stop());
            LoadingServerChecks.held = true;
            server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().connection.switchToConfig());
            game.waitFor(client -> client.gui.screen() instanceof ServerReconfigScreen);
            game.runOnClient(client -> HudFrameChecks.start());
            for (boolean[] started = new boolean[1]; !started[0]; game.waitTick()) server.runOnServer(s -> s.getConnection().getConnections().forEach(connection -> {
                if (connection.getPacketListener() instanceof ServerConfigurationPacketListenerImpl listener) { listener.startConfiguration(); started[0] = true; }
            }));
            game.waitFor(client -> LoadingScreen.covers());
            game.waitFor(client -> client.gui.screen().children().stream().anyMatch(child -> child instanceof Button button && button.active), 700);
            press(game, "reconfiguring");
            failed(game, "server-never-finishes");
            HudFrameChecks.server(false);
            connect(game, port);
            enter(game);
            game.waitTicks(5);
            joined("other server", game.computeOnClient(client -> HudFrameChecks.stop()), false);
            expect(buttons, "The check must see the button of the vanilla connecting screen");
            leave(game);
        } finally {
            web = Web.WHOLE;
            LoadingServerChecks.held = false;
            site.stop(0);
            workers.shutdownNow();
            HudFrameChecks.server(true);
            game.setScreen(TitleScreen::new);
        }
        finish();
    }
    private static void finish() {
        problems.forEach(problem -> System.out.println("LOADING-PROBLEM " + problem));
        if (!problems.isEmpty()) throw new AssertionError("The loading screen:\n" + String.join("\n", problems));
    }
}
