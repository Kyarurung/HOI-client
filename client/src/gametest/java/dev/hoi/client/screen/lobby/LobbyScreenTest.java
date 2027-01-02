package dev.hoi.client.screen.lobby;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.loading.LoadingScreen;
import dev.hoi.client.screen.commander.CommanderConfirmation;
import dev.hoi.protocol.dialog.DialogPayloads;
import dev.hoi.protocol.lobby.LobbyPayloads;
import dev.hoi.protocol.lobby.LobbyPayloads.Member;
import dev.hoi.protocol.lobby.LobbyPayloads.Order;
import dev.hoi.protocol.map.MapAtlasScene;
import dev.hoi.protocol.menu.MenuPayloads;
import dev.hoi.protocol.menu.MenuTab;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class LobbyScreenTest {
    private static final ResourceKey<Level> MAP = ResourceKey.create(Registries.DIMENSION, Identifier.parse("hoi:atlas_army_test"));
    private static final int WIDTH = 400, DEPTH = 300, FLOOR = 64, OTHER = 900_001;
    private static final String SELF = "Haneul_07";
    private static final List<String> NAMES = List.of("pinetree22", "moonlit_fox", "river_stone", "BlueFinch", "sora_0314", "Maple_Leaf7", "greenteacup", "NorthWind", "jaemin_k", "quiet_harbor", "SnowOwl", "dawn_runner",
            "Hyacinth9", "lake_side", "OakBarrel", "minseo_00", "RedKite", "paperboat", "WinterSea", "dohyun_lee", "stonebridge", "Marigold3", "evergreen_s");
    private static final List<String> COUNTRIES = List.of("PRC", "JAP", "PRK", "TAI", "VIN", "PHI", "AST", "RAJ", "PAK", "INS", "SIA", "MAL");
    private static final List<LobbyPayloads.Request> orders = new CopyOnWriteArrayList<>();
    private static final List<DialogPayloads.MapClick> clicks = new CopyOnWriteArrayList<>();
    private static ServerPlayer visitor;
    private LobbyScreenTest() {}
    public static void run(ClientGameTestContext game) {
        game.getInput().resizeWindow(2560, 1440);
        game.runOnClient(client -> client.options.guiScale().set(2));
        onServer(game, player -> {
            visitor = player;
            ServerPlayNetworking.unregisterGlobalReceiver(LobbyPayloads.Request.TYPE.id());
            ServerPlayNetworking.registerGlobalReceiver(LobbyPayloads.Request.TYPE, (packet, context) -> orders.add(packet));
            ServerPlayNetworking.unregisterGlobalReceiver(DialogPayloads.MapClick.TYPE.id());
            ServerPlayNetworking.registerGlobalReceiver(DialogPayloads.MapClick.TYPE, (packet, context) -> clicks.add(packet));
        });
        game.waitTicks(5);
        entering(game);
        camera(game);
        choosing(game);
        readying(game);
        hosting(game);
        removing(game);
        scrolling(game);
        chatting(game);
        releasing(game);
        onServer(game, player -> {
            ServerPlayNetworking.unregisterGlobalReceiver(LobbyPayloads.Request.TYPE.id());
            ServerPlayNetworking.unregisterGlobalReceiver(DialogPayloads.MapClick.TYPE.id());
        });
    }
    private static void entering(ClientGameTestContext game) {
        onServer(game, player -> { enter(player); send(player, state("", false, false, false, 4)); });
        boolean loading = false, listed = false;
        for (int i = 0; i < 600 && !listed; i++) {
            var at = game.computeOnClient(client -> new boolean[]{LoadingScreen.shown(), client.gui.screen() instanceof LobbyScreen});
            expect(!(at[0] && at[1]), "The selection screen must wait for the loading screen");
            loading |= at[0];
            listed = at[1];
            if (!listed) game.waitTick();
        }
        expect(loading, "Entering the selection map must show the loading screen");
        expect(listed, "The selection screen must open when loading ends");
        game.runOnClient(client -> {
            var other = new RemotePlayer(client.level, new GameProfile(id(NAMES.getFirst()), NAMES.getFirst()));
            other.setId(OTHER);
            other.snapTo(client.player.position(), 180, 90);
            client.level.addEntity(other);
        });
        game.waitTicks(25);
        expect(!drawn(game), "The body of another player at the same place must not cover the map");
        expect(!game.computeOnClient(client -> client.mouseHandler.isMouseGrabbed()), "The cursor must be free on the selection screen");
        expect(ready(game).getMessage().getString().equals("준비되셨습니까?") && !ready(game).active, "A participant without a country cannot be ready");
        photo(game, "waiting");
        press(game, ready(game));
        expect(orders.isEmpty(), "The disabled ready button must send nothing");
        settle(game);
        expect(clicks.isEmpty(), "A click on the disabled ready button must not reach the map");
    }
    private static void camera(ClientGameTestContext game) {
        var start = place(game);
        locked(game, "standing");
        game.getInput().setCursorPos(200, 1000);
        game.waitTick();
        game.getInput().setCursorPos(2300, 200);
        game.waitTicks(2);
        locked(game, "after moving the mouse");
        expect(place(game).distanceTo(start) < .01, "Moving the mouse must not move the camera");
        var up = walk(game, InputConstants.KEY_W);
        expect(up.z < -1 && Math.abs(up.x) < .01 && Math.abs(up.y) < .01, "W moves to the north, the upper side of the screen: " + up);
        var down = walk(game, InputConstants.KEY_S);
        expect(down.z > 1 && Math.abs(down.x) < .01 && Math.abs(down.y) < .01, "S moves to the lower side of the screen: " + down);
        var left = walk(game, InputConstants.KEY_A);
        expect(left.x < -1 && Math.abs(left.z) < .01 && Math.abs(left.y) < .01, "A moves to the left side of the screen: " + left);
        var right = walk(game, InputConstants.KEY_D);
        expect(right.x > 1 && Math.abs(right.z) < .01 && Math.abs(right.y) < .01, "D moves to the right side of the screen: " + right);
        rest(game);
        game.getInput().setCursorPos(2000, 760);
        var before = place(game);
        game.getInput().scroll(-3);
        game.waitTicks(30);
        var raised = place(game);
        expect(raised.y > before.y + 5 && Math.abs(raised.x - before.x) < .01 && Math.abs(raised.z - before.z) < .01, "Scrolling back raises the camera: " + before + " " + raised);
        game.getInput().scroll(40);
        game.waitTicks(60);
        expect(Math.abs(place(game).y - FLOOR - LobbyCamera.LOWEST) < .01, "The camera stops above the map: " + place(game));
        game.getInput().scroll(-400);
        game.waitTicks(160);
        double highest = place(game).y;
        game.getInput().scroll(-40);
        game.waitTicks(20);
        expect(highest >= FLOOR + LobbyCamera.OVERVIEW && Math.abs(place(game).y - highest) < .01, "The camera stops at the highest view: " + highest + " " + place(game));
        locked(game, "after scrolling");
        for (var edge : List.of(new Edge(InputConstants.KEY_A, new Vec3(3, FLOOR + 32, 150), 0, -1), new Edge(InputConstants.KEY_D, new Vec3(WIDTH - 3, FLOOR + 32, 150), WIDTH, -1),
                new Edge(InputConstants.KEY_W, new Vec3(200, FLOOR + 32, 3), -1, 0), new Edge(InputConstants.KEY_S, new Vec3(200, FLOOR + 32, DEPTH - 3), -1, DEPTH))) {
            move(game, edge.from);
            game.getInput().holdKeyFor(edge.key, 30);
            game.waitTicks(3);
            var at = place(game);
            expect(edge.x < 0 ? Math.abs(at.z - edge.z) < .01 : Math.abs(at.x - edge.x) < .01, "The camera stops at the map edge: " + at);
        }
        move(game, new Vec3(200, FLOOR + 32, 150));
    }
    private record Edge(int key, Vec3 from, double x, double z) {}
    private static Vec3 walk(ClientGameTestContext game, int key) {
        move(game, new Vec3(200, FLOOR + 32, 150));
        var from = place(game);
        game.getInput().holdKeyFor(key, 10);
        game.waitTicks(2);
        locked(game, "while moving");
        return place(game).subtract(from);
    }
    private static void choosing(ClientGameTestContext game) {
        clicks.clear();
        press(game, 1500, 800);
        settle(game);
        expect(clicks.size() == 1 && clicks.getFirst().y() < -.5, "One click on the land asks the server for that country: " + clicks);
        var middle = clicks.getFirst();
        press(game, 2200, 800);
        settle(game);
        expect(clicks.size() == 2 && clicks.getLast().x() > middle.x(), "East is on the right side of the screen: " + clicks);
        for (int[] covered : new int[][]{{600, 400}, {600, 520}, {300, 700}, {1300, 30}, {1300, 1400}, {200, 1390}, {200, 1390}}) press(game, covered[0], covered[1]);
        settle(game);
        expect(clicks.size() == 2, "Clicks on the bars and the player window must not reach the map: " + clicks.size());
        game.runOnClient(client -> ((LobbyScreen)client.gui.screen()).onClose());
        game.waitTicks(3);
        expect(game.computeOnClient(client -> client.gui.screen() instanceof LobbyScreen), "The selection screen comes back while the country is being chosen");
        onServer(game, player -> {
            send(player, state("KOR", false, false, false, 4));
            ServerPlayNetworking.send(player, preview("kor"));
            ServerPlayNetworking.send(player, new LobbyPayloads.Outline(new MapAtlasScene.Page(UUID.randomUUID(), MAP.identifier().toString(), 0, 1, border())));
        });
        game.waitFor(client -> LobbySession.country() != null);
        game.waitTicks(30);
        photo(game, "chosen");
        expect(game.computeOnClient(client -> LobbySession.country().country()).equals("KOR"), "The panel shows the chosen country");
        clicks.clear();
        press(game, 2300, 250);
        settle(game);
        expect(clicks.isEmpty(), "A click on the country panel must not reach the map");
        var spirits = game.computeOnClient(client -> LobbySession.country().page(MenuTab.POLITICS).sections().stream().filter(section -> section.title().equals("국가 정신")).mapToInt(section -> section.entries().size()).sum());
        expect(spirits > 0, "The source preview carries national spirits");
        game.getInput().setCursorPos(2560 - 472 + 260, 90 + 50);
        game.waitTicks(3);
        photo(game, "spirit-tooltip");
        game.getInput().setCursorPos(2560 - 472 + 207, 90 + 62);
        game.waitTicks(3);
        photo(game, "party-tooltip");
        var toggle = button(game, "국가 상세 정보");
        press(game, toggle);
        game.waitTicks(30);
        clicks.clear();
        press(game, 2300, 250);
        settle(game);
        expect(clicks.size() == 1, "Closing the country panel frees the map below it");
        photo(game, "panel-closed");
        press(game, button(game, "국가 상세 정보"));
        game.waitTicks(30);
        onServer(game, player -> {
            send(player, state("PRC", false, false, false, 4));
            ServerPlayNetworking.send(player, preview("prc"));
        });
        game.waitFor(client -> LobbySession.country() != null && LobbySession.country().country().equals("PRC"));
        game.waitTicks(25);
        photo(game, "chosen-prc");
        onServer(game, player -> { send(player, state("KOR", false, false, false, 4)); ServerPlayNetworking.send(player, preview("kor")); });
        game.waitFor(client -> LobbySession.country() != null && LobbySession.country().country().equals("KOR"));
        onServer(game, player -> ServerPlayNetworking.send(player, new LobbyPayloads.Refusal("이미 다른 플레이어가 선택한 국가입니다. 국가당 한 명만 참여할 수 있습니다.")));
        game.waitFor(client -> LobbySession.messages().stream().anyMatch(message -> message.getString().startsWith("이미 다른 플레이어가")));
    }
    private static void readying(ClientGameTestContext game) {
        orders.clear();
        expect(ready(game).getMessage().getString().equals("준비되셨습니까?") && ready(game).active, "A participant with a country can be ready");
        press(game, ready(game));
        settle(game);
        expect(orders.equals(List.of(new LobbyPayloads.Request(Order.READY))), "The button asks for readiness: " + orders);
        onServer(game, player -> send(player, state("KOR", true, false, false, 4)));
        game.waitFor(client -> LobbySession.self().ready());
        game.getInput().setCursorPos(1500, 800);
        game.waitTicks(12);
        expect(ready(game).getMessage().getString().equals("준비 완료!"), "The button shows readiness");
        photo(game, "ready");
        orders.clear();
        press(game, ready(game));
        settle(game);
        expect(orders.equals(List.of(new LobbyPayloads.Request(Order.UNREADY))), "The same button withdraws readiness: " + orders);
        onServer(game, player -> send(player, state("KOR", false, false, false, 4)));
        game.waitFor(client -> !LobbySession.self().ready());
        orders.clear();
        game.getInput().pressKey(InputConstants.KEY_RETURN);
        settle(game);
        expect(orders.equals(List.of(new LobbyPayloads.Request(Order.READY))), "Enter is the original shortcut of the button: " + orders);
        game.getInput().setCursorPos(1500, 800);
    }
    private static void hosting(ClientGameTestContext game) {
        orders.clear();
        onServer(game, player -> send(player, state("KOR", false, true, false, 4)));
        game.waitFor(client -> LobbySession.self().host());
        expect(ready(game).getMessage().getString().equals("시작") && !ready(game).active, "The host waits for every participant");
        game.waitTicks(3);
        photo(game, "host-waiting");
        press(game, ready(game));
        game.getInput().pressKey(InputConstants.KEY_RETURN);
        settle(game);
        expect(orders.isEmpty(), "A host cannot start early: " + orders);
        onServer(game, player -> send(player, state("KOR", false, true, true, 4)));
        game.waitFor(client -> LobbySession.state().startable());
        game.getInput().setCursorPos(1500, 800);
        game.waitTicks(3);
        expect(ready(game).active, "The host can start once everyone is ready");
        photo(game, "host-startable");
        press(game, ready(game));
        settle(game);
        expect(orders.equals(List.of(new LobbyPayloads.Request(Order.START))), "The host button starts the game: " + orders);
    }
    private static void removing(ClientGameTestContext game) {
        game.getInput().setCursorPos(1500, 800);
        for (var order : List.of(Order.KICK, Order.BAN)) {
            orders.clear();
            clicks.clear();
            String label = order == Order.KICK ? "추방" : "차단";
            long buttons = game.computeOnClient(client -> client.gui.screen().children().stream().filter(AbstractWidget.class::isInstance).map(AbstractWidget.class::cast).filter(widget -> widget.getMessage().getString().equals(label)).count());
            expect(buttons == 4, "Every other player has the " + label + " button and the host has none: " + buttons);
            press(game, button(game, label));
            game.waitFor(client -> client.gui.screen() instanceof CommanderConfirmation);
            game.getInput().setCursorPos(1500, 1000);
            game.waitTicks(3);
            photo(game, order == Order.KICK ? "kick-question" : "ban-question");
            var question = game.computeOnClient(client -> ((CommanderConfirmation)client.gui.screen()).view());
            expect(question.title().equals("플레이어 " + label + "하기") && question.body().equals("§Y" + NAMES.getFirst() + "§! 님을 " + label + "하시겠습니까?"), "The question names the player: " + question.body());
            expect(orders.isEmpty(), "Nothing is removed before the answer");
            onServer(game, player -> send(player, state("KOR", false, true, true, 4)));
            game.waitTicks(3);
            locked(game, "behind the question");
            press(game, choice(game, "cancel"));
            game.waitFor(client -> client.gui.screen() instanceof LobbyScreen);
            settle(game);
            expect(orders.isEmpty(), "Cancelling removes nobody");
            press(game, button(game, label));
            game.waitFor(client -> client.gui.screen() instanceof CommanderConfirmation);
            String accept = game.computeOnClient(client -> ((CommanderConfirmation)client.gui.screen()).view().choices().stream().map(choice -> choice.id()).filter(id -> !id.equals("cancel")).findFirst().orElseThrow());
            press(game, choice(game, accept));
            game.waitFor(client -> client.gui.screen() instanceof LobbyScreen);
            settle(game);
            expect(orders.equals(List.of(new LobbyPayloads.Request(order, id(NAMES.getFirst())))), "The answer removes that player: " + orders);
            expect(clicks.isEmpty(), "The question must not leak clicks to the map");
        }
        onServer(game, player -> send(player, state("KOR", false, false, false, 4)));
        game.waitFor(client -> !LobbySession.self().host());
        expect(game.computeOnClient(client -> client.gui.screen().children().stream().noneMatch(child -> child instanceof AbstractWidget widget && Set.of("추방", "차단").contains(widget.getMessage().getString()))), "A participant has no removal buttons");
    }
    private static void scrolling(ClientGameTestContext game) {
        onServer(game, player -> send(player, state("KOR", false, true, false, NAMES.size())));
        game.waitFor(client -> LobbySession.state().members().size() == NAMES.size() + 1);
        game.waitTicks(2);
        photo(game, "many-players");
        double height = place(game).y;
        game.getInput().setCursorPos(300, 700);
        game.getInput().scroll(-2);
        game.waitTicks(3);
        int once = game.computeOnClient(client -> rosterOf(client).scrolled());
        expect(once == 80, "Two notches scroll one row: " + once);
        game.getInput().scroll(-200);
        game.waitTicks(3);
        photo(game, "many-players-end");
        expect(Math.abs(place(game).y - height) < .01, "Scrolling the list must not move the camera");
        int end = game.computeOnClient(client -> rosterOf(client).scrolled());
        var last = game.computeOnClient(client -> client.gui.screen().children().stream().filter(AbstractWidget.class::isInstance).map(AbstractWidget.class::cast).filter(widget -> widget.visible && widget.getMessage().getString().equals("추방")).toList().getLast());
        orders.clear();
        press(game, last);
        game.waitFor(client -> client.gui.screen() instanceof CommanderConfirmation);
        expect(game.computeOnClient(client -> ((CommanderConfirmation)client.gui.screen()).view().body()).contains(NAMES.getLast()), "The last row is reachable at the end of the list");
        press(game, choice(game, "cancel"));
        game.waitFor(client -> client.gui.screen() instanceof LobbyScreen);
        expect(end > once && game.computeOnClient(client -> rosterOf(client).scrolled()) == end, "The list keeps its place behind the question");
        onServer(game, player -> send(player, state("KOR", false, true, false, 4)));
        game.waitFor(client -> LobbySession.state().members().size() == 5);
        game.waitTick();
        expect(game.computeOnClient(client -> rosterOf(client).scrolled()) < 80, "A shorter list moves back into view");
        var place = game.computeOnClient(client -> new int[]{rosterOf(client).widgets().getFirst().getX(), rosterOf(client).widgets().getFirst().getY()});
        game.getInput().setCursorPos(400, 400);
        game.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
        game.waitTick();
        game.getInput().setCursorPos(700, 300);
        game.waitTicks(2);
        game.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
        game.waitTicks(2);
        var moved = game.computeOnClient(client -> new int[]{rosterOf(client).widgets().getFirst().getX(), rosterOf(client).widgets().getFirst().getY()});
        expect(moved[0] == place[0] + 150 && moved[1] == place[1] - 50, "The header moves the window: " + moved[0] + "," + moved[1] + " from " + place[0] + "," + place[1]);
        clicks.clear();
        press(game, button(game, "대기실"));
        settle(game);
        expect(game.computeOnClient(client -> !((LobbyScreen)client.gui.screen()).listed()), "The lobby button hides the player window");
        onServer(game, player -> ServerPlayNetworking.send(player, new LobbyPayloads.Refusal("이미 다른 플레이어가 선택한 국가입니다. 국가당 한 명만 참여할 수 있습니다.")));
        game.waitTicks(5);
        photo(game, "list-hidden");
        press(game, 600, 520);
        settle(game);
        expect(clicks.size() == 1, "The map below the hidden window can be clicked");
        press(game, button(game, "대기실"));
        game.waitTicks(2);
        expect(game.computeOnClient(client -> ((LobbyScreen)client.gui.screen()).listed()), "The same button shows the player window");
    }
    private static void chatting(ClientGameTestContext game) {
        move(game, new Vec3(200, FLOOR + 32, 150));
        var from = place(game);
        game.getInput().pressKey(InputConstants.KEY_T);
        game.waitTicks(3);
        expect(game.computeOnClient(client -> client.gui.screen().getFocused() instanceof EditBox), "The chat key focuses the lobby chat");
        game.getInput().typeChars("wasd 안녕하세요");
        game.getInput().holdKeyFor(InputConstants.KEY_W, 10);
        game.waitTicks(3);
        expect(place(game).distanceTo(from) < .01, "Typing must not move the map: " + place(game));
        expect(game.computeOnClient(client -> rosterOf(client).chat.box().getValue()).equals("wasd 안녕하세요"), "The chat keeps the typed text: " + game.computeOnClient(client -> rosterOf(client).chat.box().getValue()));
        onServer(game, player -> send(player, state("KOR", false, true, true, 4)));
        game.waitFor(client -> LobbySession.state().startable());
        expect(game.computeOnClient(client -> rosterOf(client).chat.typing() && rosterOf(client).chat.box().getValue().equals("wasd 안녕하세요")), "A lobby update keeps the typed text and the focus");
        orders.clear();
        game.getInput().pressKey(InputConstants.KEY_RETURN);
        game.waitFor(client -> LobbySession.messages().stream().anyMatch(message -> message.getString().contains("wasd 안녕하세요")));
        expect(orders.isEmpty() && !game.computeOnClient(client -> rosterOf(client).chat.typing()), "Enter sends the message without starting the game");
        onServer(game, player -> {
            player.sendSystemMessage(Component.literal("<" + NAMES.getFirst() + "> 저는 중국을 고를게요"));
            player.sendSystemMessage(Component.literal("<" + NAMES.get(1) + "> 준비되면 말씀해 주세요. 일본은 제가 맡고, 나머지 분들은 남은 나라 가운데에서 골라 주세요."));
        });
        game.waitFor(client -> LobbySession.messages().stream().anyMatch(message -> message.getString().contains("일본은 제가")));
        game.waitTicks(3);
        photo(game, "chat");
        game.getInput().pressKey(InputConstants.KEY_ESCAPE);
        game.waitFor(client -> client.gui.screen() instanceof PauseScreen);
        game.getInput().pressKey(InputConstants.KEY_ESCAPE);
        game.waitFor(client -> client.gui.screen() instanceof LobbyScreen);
    }
    private static void releasing(ClientGameTestContext game) {
        press(game, button(game, "추방"));
        game.waitFor(client -> client.gui.screen() instanceof CommanderConfirmation);
        onServer(game, player -> send(player, LobbyPayloads.State.INACTIVE));
        game.waitFor(client -> !LobbySession.state().active());
        game.waitTicks(3);
        expect(game.computeOnClient(client -> client.gui.screen() == null), "Starting the game closes the lobby and its question");
        photo(game, "released");
        game.runOnClient(client -> { client.player.setYRot(30); client.player.setXRot(40); });
        game.waitTicks(5);
        expect(game.computeOnClient(client -> client.player.getYRot() == 30 && client.player.getXRot() == 40), "Starting the game frees the camera");
        game.runOnClient(client -> client.level.getEntity(OTHER).snapTo(client.player.getEyePosition().add(client.player.getLookAngle().scale(6))));
        game.waitTicks(3);
        expect(drawn(game), "Starting the game shows the other players again");
        photo(game, "released-player");
        game.runOnClient(client -> client.level.removeEntity(OTHER, Entity.RemovalReason.DISCARDED));
        onServer(game, player -> { send(player, state("KOR", false, false, false, 4)); ServerPlayNetworking.send(player, preview("kor")); });
        game.waitFor(client -> client.gui.screen() instanceof LobbyScreen);
        game.waitTicks(2);
        locked(game, "after returning to the selection");
        expect(game.computeOnClient(client -> ((LobbyScreen)client.gui.screen()).listed() && rosterOf(client).scrolled() == 0), "A new selection starts with a fresh window");
        onServer(game, player -> send(player, LobbyPayloads.State.INACTIVE));
        game.waitFor(client -> client.gui.screen() == null);
    }
    private static LobbyRoster rosterOf(Minecraft client) { return ((LobbyScreen)client.gui.screen()).roster(); }
    private static List<MapAtlasScene.Box> border() {
        return List.of(ribbon(170, 130, 60, 1), ribbon(170, 189, 60, 1), ribbon(170, 131, 1, 58), ribbon(229, 131, 1, 58));
    }
    private static MapAtlasScene.Box ribbon(float x, float z, float wide, float deep) { return new MapAtlasScene.Box(x, FLOOR + 1.05f, z, wide, .01f, deep, 0, MapAtlasScene.Material.RIBBON, 0xffc9a13b); }
    private static MenuPayloads.SelectionPreview preview(String country) {
        try { return new MenuPayloads.SelectionPreview(Files.readString(Path.of(System.getenv("HOI_COUNTRY_SELECT_PREVIEW"), "selection-" + country + ".json"))); }
        catch (IOException missing) { throw new AssertionError(missing); }
    }
    private static UUID id(String name) { return UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8)); }
    private static LobbyPayloads.State state(String country, boolean ready, boolean host, boolean startable, int others) {
        var members = new ArrayList<Member>();
        members.add(new Member(visitor.getUUID(), SELF, country, ready, host, false, false));
        for (int i = 0; i < others; i++) {
            String own = i == 2 ? "" : COUNTRIES.get(i % COUNTRIES.size());
            members.add(new Member(id(NAMES.get(i)), NAMES.get(i), own, !own.isEmpty() && i % 2 == 0, !host && i == 1, i == 2, host));
        }
        return new LobbyPayloads.State(true, startable, WIDTH, DEPTH, FLOOR, members);
    }
    private static void send(ServerPlayer player, LobbyPayloads.State state) { ServerPlayNetworking.send(player, state); }
    private static void enter(ServerPlayer player) {
        player.setGameMode(GameType.SURVIVAL);
        player.getAbilities().mayfly = player.getAbilities().flying = true;
        player.getAbilities().setFlyingSpeed(.15f);
        player.onUpdateAbilities();
        player.teleportTo(player.level().getServer().getLevel(MAP), 200, FLOOR + 32, 150, Set.of(), 180, 90, false);
    }
    private static void move(ClientGameTestContext game, Vec3 to) {
        onServer(game, player -> player.teleportTo(player.level(), to.x, to.y, to.z, Set.of(), 180, 90, false));
        game.waitFor(client -> client.player.position().distanceTo(to) < .5);
        game.waitTicks(3);
    }
    private static boolean drawn(ClientGameTestContext game) {
        return game.computeOnClient(client -> {
            var camera = client.gameRenderer.mainCamera();
            var at = camera.position();
            return client.getEntityRenderDispatcher().shouldRender(client.level.getEntity(OTHER), camera.getCullFrustum(), at.x, at.y, at.z, 0);
        });
    }
    private static void settle(ClientGameTestContext game) { game.waitTicks(4); }
    private static void onServer(ClientGameTestContext game, Consumer<ServerPlayer> action) {
        var server = game.computeOnClient(Minecraft::getSingleplayerServer);
        var pending = server.submit(() -> action.accept(server.getPlayerList().getPlayers().getFirst()));
        game.waitFor(client -> pending.isDone());
        pending.join();
    }
    private static void rest(ClientGameTestContext game) { game.waitFor(client -> client.player.getDeltaMovement().length() < .003); }
    private static Vec3 place(ClientGameTestContext game) { return game.computeOnClient(client -> client.player.position()); }
    private static void locked(ClientGameTestContext game, String when) {
        var turn = game.computeOnClient(client -> new float[]{client.player.getYRot(), client.player.getXRot(), client.options.getCameraType().isFirstPerson() ? 1 : 0});
        expect(turn[0] == 180 && turn[1] == 90 && turn[2] == 1, "The camera looks straight down with north above " + when + ": " + turn[0] + " " + turn[1]);
    }
    private static AbstractWidget ready(ClientGameTestContext game) {
        return game.computeOnClient(client -> client.gui.screen().children().stream().filter(AbstractWidget.class::isInstance).map(AbstractWidget.class::cast)
                .filter(widget -> Set.of("준비되셨습니까?", "준비 완료!", "시작").contains(widget.getMessage().getString())).findFirst().orElseThrow());
    }
    private static AbstractWidget button(ClientGameTestContext game, String name) {
        return game.computeOnClient(client -> client.gui.screen().children().stream().filter(AbstractWidget.class::isInstance).map(AbstractWidget.class::cast)
                .filter(widget -> widget.visible && widget.getMessage().getString().equals(name)).findFirst().orElseThrow());
    }
    private static AbstractWidget choice(ClientGameTestContext game, String id) { return game.computeOnClient(client -> ((CommanderConfirmation)client.gui.screen()).choiceButton(id)); }
    private static void press(ClientGameTestContext game, AbstractWidget widget) { press(game, (int)((widget.getX() + widget.getWidth() / 2.0) * 2), (int)((widget.getY() + widget.getHeight() / 2.0) * 2)); }
    private static void press(ClientGameTestContext game, int x, int y) {
        game.getInput().setCursorPos(x, y);
        game.waitTick();
        game.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        game.waitTick();
    }
    private static void photo(ClientGameTestContext game, String name) { game.takeScreenshot("hoi-country-select-" + name); }
    private static void expect(boolean valid, String message) { if (!valid) throw new AssertionError(message); }
}
