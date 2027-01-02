package dev.hoi.client.map.agency;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.screen.agency.AgencyCandidateFlagsTest;
import dev.hoi.client.screen.agency.AgencyScreen;
import dev.hoi.client.screen.map.MapCursor;
import dev.hoi.client.map.commander.CommanderHud;
import dev.hoi.client.map.scene.SceneRenderer;
import dev.hoi.client.ui.UiNativeFont;
import dev.hoi.protocol.agency.*;
import dev.hoi.protocol.commander.*;
import dev.hoi.protocol.hud.*;
import dev.hoi.protocol.map.*;
import dev.hoi.protocol.menu.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public final class AgencyPresentationTest {
    private static Object field(String name) {
        try { var field = AgencyHud.class.getDeclaredField(name); field.setAccessible(true); return field.get(null); }
        catch (ReflectiveOperationException failure) { throw new AssertionError(failure); }
    }
    private static void field(String name, Object value) {
        try { var field = AgencyHud.class.getDeclaredField(name); field.setAccessible(true); field.set(null, value); }
        catch (ReflectiveOperationException failure) { throw new AssertionError(failure); }
    }
    private static void captured(ClientGameTestContext context, AgencyView source, int[] size) {
        for (String activity : List.of("captured", "disabled")) {
            String id = source.operatives().stream().filter(operative -> operative.activity().equals("captured") == activity.equals("captured")).findFirst().orElseThrow().id();
            var shots = new java.util.ArrayList<java.awt.image.BufferedImage>();
            for (long time : new long[]{0, 500, 1000}) {
                context.runOnClient(client -> { field("selected", id); dev.hoi.client.ui.UiGlow.hold(time); });
                context.waitTicks(2);
                shots.add(dev.hoi.client.ui.UiPanelSlideTest.picture(context, "hoi-agency-" + activity + "-" + time + "-" + size[0] + "-gui2"));
            }
            int top = context.computeOnClient(client -> dev.hoi.client.ui.hud.HudMenuBar.height(client.getWindow().getGuiScaledWidth())) * 2;
            for (int i = 1; i < 3; i++) {
                int moved = dev.hoi.client.ui.UiGlowTest.changed(shots.get(i - 1), shots.get(i), new int[]{170, top + 84, 250, 3});
                if (activity.equals("captured") ? moved < 200 : moved > 0) throw new AssertionError("Only a captured operative's status bar flashes: " + activity + " " + moved);
            }
        }
        context.runOnClient(client -> { dev.hoi.client.ui.UiGlow.hold(-1); field("selected", source.operatives().getFirst().id()); });
    }
    private static void install(AgencyView source, MenuView menu) {
        var client = net.minecraft.client.Minecraft.getInstance();
        ClientCampaignHud.accept(HudPayloads.State.of(source.country(), menu.hud()));
        AgencyHud.reset();
        field("session", source.session()); field("country", source.country());
        field("dimension", client.level.dimension().identifier().toString());
        AgencyHud.accept(source);
    }
    public static void run(ClientGameTestContext context, MenuView menu, java.util.function.Consumer<String> serverCommand) {
        String directory = System.getenv("HOI_AGENCY_OPERATION_PREVIEW");
        if (directory == null) throw new AssertionError("Authoritative operative fixture required");
        AgencyView source;
        try { source = new AgencyPayloads.Response(Files.readString(Path.of(directory, "kor-agency-operatives.json"))).view(); }
        catch (java.io.IOException failure) { throw new java.io.UncheckedIOException(failure); }
        boolean before = "1".equals(System.getenv("HOI_CAPTURE_BEFORE"));
        com.google.gson.JsonObject atlas;
        try (var input = AgencyPresentationTest.class.getResourceAsStream("/atlas-client-scene.json")) {
            if (input == null) throw new AssertionError("Production atlas fixture required");
            atlas = com.google.gson.JsonParser.parseString(new String(input.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (java.io.IOException failure) { throw new java.io.UncheckedIOException(failure); }
        var network = source.networks().getFirst();
        var provinceCells = new java.util.ArrayList<com.google.gson.JsonArray>();
        for (var cell : atlas.getAsJsonArray("provinces")) if (network.provinces().contains(cell.getAsJsonArray().get(2).getAsInt())) provinceCells.add(cell.getAsJsonArray());
        if (provinceCells.isEmpty()) throw new AssertionError("Network province must exist in the production atlas fixture");
        int originX = network.segments().stream().mapToInt(segment -> Math.min(segment.fromX(), segment.toX())).min().orElseThrow()
                - provinceCells.stream().mapToInt(cell -> cell.get(0).getAsInt()).min().orElseThrow();
        int originZ = network.segments().stream().mapToInt(segment -> Math.min(segment.fromZ(), segment.toZ())).min().orElseThrow()
                - provinceCells.stream().mapToInt(cell -> cell.get(1).getAsInt()).min().orElseThrow();
        int atlasSize = atlas.get("size").getAsInt();
        var server = context.computeOnClient(client -> client.getSingleplayerServer());
        var playerTask = server.submit(() -> server.getPlayerList().getPlayers().getFirst());
        context.waitFor(client -> playerTask.isDone()); var player = playerTask.join();
        var gameMode = player.gameMode.getGameModeForPlayer();
        var position = context.computeOnClient(client -> client.player.position());
        var rotation = context.computeOnClient(client -> new float[]{client.player.getYRot(), client.player.getXRot()});
        var dimension = context.computeOnClient(client -> client.level.dimension());
        int scale = context.computeOnClient(client -> client.options.guiScale().get());
        var move = server.submit(() -> {
            var map = server.getLevel(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, Identifier.parse("hoi:atlas_operatives_test")));
            var blocks = new java.util.LinkedHashMap<BlockPos, net.minecraft.world.level.block.state.BlockState>();
            for (int x = originX; x < originX + atlasSize; x++) for (int z = originZ; z < originZ + atlasSize; z++) for (int y = 64; y <= 68; y++) {
                var at = new BlockPos(x, y, z); blocks.put(at, map.getBlockState(at));
            }
            player.teleportTo(map, 257, 81, 80, java.util.Set.of(), 0, 55, false);
            player.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
            return blocks;
        });
        context.waitFor(client -> move.isDone()); var blocks = move.join();
        java.util.function.Consumer<String> command = value -> { for (String map : List.of("hoi:atlas_operatives_test", "hoi:atlas_raids_test")) serverCommand.accept("execute in " + map + " run " + value); };
        command.accept("fill " + originX + " 64 " + originZ + " " + (originX + atlasSize - 1) + " 68 " + (originZ + atlasSize - 1) + " minecraft:air strict");
        var data = atlas.getAsJsonObject("scenes").getAsJsonObject("ARMY");
        String[] cells = new String[atlasSize * atlasSize];
        for (var entry : data.getAsJsonArray("cells")) {
            var cell = entry.getAsJsonArray(); cells[cell.get(1).getAsInt() * atlasSize + cell.get(0).getAsInt()] = cell.get(2).getAsString();
        }
        for (int z = 0; z < atlasSize; z++) for (int x = 0; x < atlasSize;) {
            int end = x + 1;
            while (end < atlasSize && cells[z * atlasSize + end].equals(cells[z * atlasSize + x])) end++;
            command.accept("fill " + (x + originX) + " 65 " + (z + originZ) + " " + (end - 1 + originX) + " 65 " + (z + originZ) + " " + cells[z * atlasSize + x] + " strict");
            x = end;
        }
        for (var entry : data.getAsJsonArray("relief")) {
            var cell = entry.getAsJsonArray();
            command.accept("setblock " + (originX + cell.get(0).getAsInt()) + " " + cell.get(3).getAsInt() + " " + (originZ + cell.get(1).getAsInt()) + " " + cell.get(2).getAsString() + " strict");
        }
        var atlasBoxes = new java.util.ArrayList<MapAtlasScene.Box>();
        for (var entry : data.getAsJsonArray("meshes")) {
            var box = entry.getAsJsonArray();
            atlasBoxes.add(new MapAtlasScene.Box(originX + box.get(0).getAsFloat(), box.get(1).getAsFloat(), originZ + box.get(2).getAsFloat(),
                    box.get(3).getAsFloat(), box.get(4).getAsFloat(), box.get(5).getAsFloat(), box.get(6).getAsFloat(), MapAtlasScene.Material.valueOf(box.get(7).getAsString())));
        }
        context.runOnClient(client -> {
            var scene = java.util.UUID.randomUUID(); int pages = (atlasBoxes.size() + 1023) / 1024;
            for (int page = 0; page < pages; page++) SceneRenderer.receive(new MapAtlasScene.Page(scene, "hoi:atlas_operatives_test", page, pages,
                    atlasBoxes.subList(page * 1024, Math.min((page + 1) * 1024, atlasBoxes.size()))));
        });
        context.waitFor(client -> client.level.dimension().identifier().toString().equals("hoi:atlas_operatives_test") && client.level.hasChunk(16, 5));
        context.waitTicks(5);
        try {
            for (int[] size : List.of(new int[]{2560, 1440})) {
                context.getInput().resizeWindow(size[0], size[1]);
                context.runOnClient(client -> { client.options.guiScale().set(2); install(source, menu); });
                context.setScreen(MapCursor::new); context.waitTicks(3);
                context.getInput().setCursorPos(size[0] - 3, size[1] - 3); context.waitTicks(2);
                context.takeScreenshot("hoi-agency-map-source-" + size[0] + "-gui2");
                dev.hoi.client.screen.raid.RaidScreenHudTest.source(context, directory, size[0]);
                context.runOnClient(client -> install(source, menu));
                context.setScreen(MapCursor::new); context.waitTicks(3);
                var initialNetwork = context.computeOnClient(client -> AgencyNetworks.extract().getFirst().vertices().clone());
                context.waitTicks(10);
                context.runOnClient(client -> {
                    var animated = AgencyNetworks.extract().getFirst().vertices();
                    if (java.util.Arrays.equals(initialNetwork, animated)) throw new AssertionError("Network UV must animate without a new snapshot");
                    for (int i = 4; i < animated.length; i += 8) if (Math.abs(animated[i] - .05f) > .0001 && Math.abs(animated[i] - .95f) > .0001)
                        throw new AssertionError("Original network body UV scale must remain 0.9");
                    if (AgencyNetworks.texture() == null) throw new AssertionError("Original network pattern and mask must load");
                });
                context.takeScreenshot("hoi-agency-network-animated-atlas-" + size[0] + "-gui2");
                int count = Math.max(source.operatives().size(), source.operativeCapacity() == null ? 0 : source.operativeCapacity());
                int cardX = (size[0] / 2 - count * 40) / 2 + 20, cardY = size[1] / 2 - 35;
                context.runOnClient(client -> {
                    if (!AgencyHud.active()) throw new AssertionError("Operative map must activate private HUD");
                    if (!before && AgencyNetworks.extract().size() != source.networks().getFirst().nodes().stream().filter(node -> !node.parent().isEmpty()).count()) throw new AssertionError("Issued parent-to-state network edges missing");
                    if (!before && AgencyNetworks.texture() == null) throw new AssertionError("Original network mask missing");
                    if (!before) for (String sprite : List.of("operative_frame/atlas", "operative_leader_badge/frame_0", "nv_btn_close/frame_0", "operative_unknown/frame_0", "lg_disband_group_btn/frame_0", "leader_group_frame_unselected/frame_0", "execute_stop_operatives_small_bg/frame_0", "active_operative_operation_anim/frame_0", "leader_portrait_captured/frame_0")) {
                        if (dev.hoi.client.ui.UiAssets.imageHeight("agency/operations/gfx_" + sprite, 100) <= 0) throw new AssertionError("Missing original operative card art: " + sprite);
                    }
                    CommanderHud.clickAt(cardX, cardY, InputConstants.MOUSE_BUTTON_RIGHT, false);
                    if (!field("selected").equals("")) throw new AssertionError("Right click selected operative");
                    CommanderHud.clickAt(cardX, cardY, InputConstants.MOUSE_BUTTON_LEFT, false);
                    if (before) field("selected", source.operatives().getFirst().id());
                    else if (!field("selected").equals(source.operatives().getFirst().id())) throw new AssertionError("Real left input did not select operative");
                });
                context.waitTicks(3); context.takeScreenshot("hoi-agency-card-selected-source-" + size[0] + "-gui2");
                if (!before) {
                    context.runOnClient(client -> field("selectedAt", net.minecraft.util.Util.getMillis() - 9000));
                    context.waitTicks(2); context.takeScreenshot("hoi-agency-badge-scrolled-" + size[0] + "-gui2");
                    if (size[0] == 2560) badgeFlags(context, source);
                    captured(context, source, size);
                }
                context.runOnClient(client -> {
                    if (!before) {
                        var missions = ((List<?>)field("hits")).stream().filter(hit -> hitNumber(hit, "width") == 24 && hitNumber(hit, "height") == 24).toList();
                        if (missions.size() != 8) throw new AssertionError("Selected operative must expose all eight original mission positions");
                        var screen = client.gui.screen();
                        for (var mission : missions) {
                            AgencyHud.clickAt(hitNumber(mission, "x") + 12, hitNumber(mission, "y") + 12, InputConstants.MOUSE_BUTTON_LEFT);
                            AgencyHud.clickAt(hitNumber(mission, "x") + 12, hitNumber(mission, "y") + 12, InputConstants.MOUSE_BUTTON_RIGHT);
                        }
                        if (client.gui.screen() != screen || !field("selected").equals(source.operatives().getFirst().id()) || !field("targeting").equals("")) throw new AssertionError("Busy operative mission controls must remain disabled");
                        for (int frame = 0; frame < 8; frame++) if (dev.hoi.client.ui.UiAssets.imageHeight("agency/operations/gfx_operative_mission_icons/frame_" + frame, 17) <= 0)
                            throw new AssertionError("Missing original mission frame " + frame);
                        CommanderHud.clickAt(cardX, cardY, InputConstants.MOUSE_BUTTON_LEFT, false);
                        if (!field("selected").equals("")) throw new AssertionError("Repeated card click must deselect");
                    }
                    AgencyHud.accept(source);
                    if (AgencyHud.snapshot() != source) throw new AssertionError("Same revision replaced authoritative snapshot");
                });
                var requests = new java.util.ArrayList<AgencyPayloads.Request>();
                context.setScreen(() -> new AgencyScreen(null, source.session(), source, requests::add));
                context.waitTicks(3); context.getInput().setCursorPos(size[0] - 3, size[1] - 3); context.waitTicks(2);
                context.takeScreenshot("hoi-agency-operation-map-source-" + size[0] + "-gui2");
                if (!before) {
                    var issued = source.operations().getFirst();
                    if (issued.progress() == null) throw new AssertionError("Current server must issue phase progress");
                    for (int phaseIndex = 0; phaseIndex < issued.phases().size(); phaseIndex++) {
                        var gson = new com.google.gson.Gson();
                        var json = gson.toJsonTree(source).getAsJsonObject();
                        var operation = json.getAsJsonArray("operations").get(0).getAsJsonObject();
                        operation.add("progress", gson.toJsonTree(new AgencyView.Progress(phaseIndex, 30, 90)));
                        var sample = gson.fromJson(json, AgencyView.class);
                        context.setScreen(() -> new AgencyScreen(null, sample.session(), sample, requests::add));
                        context.waitTicks(3);
                        context.runOnClient(client -> {
                            String icon = "agency/operations/" + sample.operations().getFirst().phases().get(sample.operations().getFirst().progress().index()).icon().toLowerCase(java.util.Locale.ROOT) + "/frame_0";
                            if (dev.hoi.client.ui.UiAssets.imageHeight(icon, 21) <= 0) throw new AssertionError("Missing issued phase picture");
                            if (dev.hoi.client.ui.UiAssets.imageHeight("agency/map/progress_fill/frame_0", 25) <= 0) throw new AssertionError("Missing source progress texture");
                        });
                        context.takeScreenshot("hoi-agency-operation-phase-synthetic-" + phaseIndex + "-" + size[0] + "-gui2");
                    }
                    context.setScreen(() -> new AgencyScreen(null, source.session(), source, requests::add));
                    context.waitTicks(3);
                }
                if (!before) {
                    int[] hover = context.computeOnClient(client -> {
                        try {
                            var field = AgencyHud.class.getDeclaredField("OPERATIONS"); field.setAccessible(true);
                            var hit = ((AgencyOperations)field.get(null)).hits().getFirst();
                            return new int[]{hit.x() * 2, hit.y() * 2};
                        } catch (ReflectiveOperationException failure) { throw new AssertionError(failure); }
                    });
                    context.getInput().setCursorPos(hover[0], hover[1]); context.waitTicks(2);
                    context.takeScreenshot("hoi-agency-operation-tooltip-source-" + size[0] + "-gui2");
                }
                if (!before) context.runOnClient(client -> {
                    AgencyOperations overlay;
                    try {
                        var field = AgencyHud.class.getDeclaredField("OPERATIONS"); field.setAccessible(true);
                        overlay = (AgencyOperations)field.get(null);
                    } catch (ReflectiveOperationException failure) { throw new AssertionError(failure); }
                    if (overlay.hits().size() != 1) throw new AssertionError("Actual operation location must have one map icon");
                    var hit = overlay.hits().getFirst();
                    if (!source.operations().getFirst().detail().isEmpty() && !hit.tooltip().equals(source.operations().getFirst().detail())) throw new AssertionError("Server operation detail must be preserved exactly");
                    if (!hit.item().equals(source.operations().getFirst().item())) throw new AssertionError("Operation icon lost issued id");
                    if (!hit.tooltip().equals("§Y" + source.operations().getFirst().name() + "§!\n작전이 §H" + source.operations().getFirst().completes() + "§!에 완료될 것입니다" + dev.hoi.protocol.ProtocolTooltip.DELAYED + "\n\n세부사항을 보려면 §G클릭§!")) throw new AssertionError("Original operation tooltip or authoritative completion date changed");
                    var screen = (AgencyScreen)client.gui.screen();
                    AgencyHud.clickAt(hit.x(), hit.y(), InputConstants.MOUSE_BUTTON_RIGHT);
                    if (client.gui.screen() != screen) throw new AssertionError("Right click opened operation");
                    AgencyHud.clickAt(hit.x(), hit.y(), InputConstants.MOUSE_BUTTON_LEFT);
                    if (client.gui.screen() == screen || !client.gui.screen().getTitle().getString().equals(source.operations().getFirst().name())) throw new AssertionError("Map operation did not open exact detail");
                    var frame = AgencyNetworks.extract();
                    if (frame.isEmpty()) throw new AssertionError("Agency screen lost network snapshot");
                    ClientCampaignHud.accept(HudPayloads.State.HIDDEN);
                    if (!AgencyNetworks.extract().isEmpty() || AgencyHud.clickAt(cardX, cardY, InputConstants.MOUSE_BUTTON_LEFT)) throw new AssertionError("Revoked country retained agency map input");
                    if (!requests.isEmpty()) throw new AssertionError("Viewing map issued an agency mutation");
                });
                context.runOnClient(client -> install(source, menu));
                for (int slots : List.of(5, 1, 0)) {
                    var gson = new com.google.gson.Gson();
                    var json = gson.toJsonTree(source).getAsJsonObject();
                    json.addProperty("operativeCapacity", slots);
                    var sample = gson.fromJson(json, AgencyView.class);
                    context.setScreen(() -> new AgencyScreen(null, sample.session(), sample, requests::add));
                    context.waitTicks(3);
                    context.runOnClient(client -> {
                        long cards = ((List<?>)field("hits")).stream().filter(hit -> !hitText(hit, "operative").isEmpty() || hitText(hit, "item").equals("recruit")).count();
                        if (cards != Math.max(slots, source.operatives().size())) throw new AssertionError("Slot layout hides existing operatives or adds an extra card: " + cards);
                        if (((AgencyScreen)client.gui.screen()).snapshot().operatives().size() != source.operatives().size()) throw new AssertionError("Reduced slots must preserve every operative");
                    });
                    context.takeScreenshot("hoi-agency-slot-capacity-" + slots + "-" + size[0] + "-gui2");
                }
                requests.clear();
                context.setScreen(() -> new AgencyScreen(null, source.session(), source, requests::add));
                context.waitTicks(3);
                context.runOnClient(client -> {
                    var screen = (AgencyScreen)client.gui.screen();
                    var disabled = source.items().stream().filter(item -> item.id().startsWith("dismiss:") && !item.enabled()).findFirst().orElseThrow();
                    screen.showMapItem(disabled.id());
                    if (!requests.isEmpty()) throw new AssertionError("Busy operative dismissal must be disabled");
                    var enabled = source.items().stream().filter(item -> item.id().startsWith("dismiss:") && item.enabled()).findFirst().orElseThrow();
                    var hit = ((List<?>)field("hits")).stream().filter(value -> hitText(value, "item").equals(enabled.id())).findFirst().orElseThrow();
                    int x = hitNumber(hit, "x") + 2, y = hitNumber(hit, "y") + 2;
                    AgencyHud.clickAt(x, y, InputConstants.MOUSE_BUTTON_RIGHT);
                    if (!requests.isEmpty()) throw new AssertionError("Right dismiss click sends no request");
                    AgencyHud.clickAt(x, y, InputConstants.MOUSE_BUTTON_LEFT);
                    screen.showMapItem(enabled.id());
                    if (!requests.isEmpty() || client.gui.screen() == screen) throw new AssertionError("Dismiss must await confirmation");
                    client.gui.screen().onClose();
                    if (!requests.isEmpty() || client.gui.screen() != screen) throw new AssertionError("Cancel must return without dismissing");
                    screen.showMapItem(enabled.id());
                    confirmDismiss();
                    if (requests.size() != 1 || requests.getFirst().kind() != AgencyPayloads.Kind.CALL || !requests.getFirst().item().equals(enabled.id())) throw new AssertionError("OK must send one issued dismiss request");
                    screen.update(source);
                    screen.showMapItem(enabled.id());
                    if (requests.size() != 1) throw new AssertionError("Stale reply must retain pending lock");
                    var gson = new com.google.gson.Gson();
                    var failure = gson.toJsonTree(source).getAsJsonObject();
                    failure.addProperty("revision", source.revision() + 1);
                    failure.addProperty("message", "해임 거절");
                    screen.update(gson.fromJson(failure, AgencyView.class));
                    if (!screen.snapshot().operatives().equals(source.operatives())) throw new AssertionError("Failed dismiss must preserve server operatives");
                    screen.showMapItem(enabled.id());
                    confirmDismiss();
                    if (requests.size() != 2 || requests.getLast().revision() != source.revision() + 1) throw new AssertionError("New response permits authenticated retry");
                    ClientCampaignHud.accept(HudPayloads.State.HIDDEN);
                    if (AgencyHud.clickAt(x, y, InputConstants.MOUSE_BUTTON_LEFT) || requests.size() != 2) throw new AssertionError("Revoked country must block dismiss");
                });
                context.setScreen(() -> new AgencyScreen(new dev.hoi.client.screen.map.MapCursor(), source.session(), source, requests::add));
                context.runOnClient(client -> {
                    install(source, menu);
                    var enabled = source.items().stream().filter(item -> item.id().startsWith("dismiss:") && item.enabled()).findFirst().orElseThrow();
                    ((AgencyScreen)client.gui.screen()).showMapItem(enabled.id());
                    client.gui.screen().onClose();
                    if (!(client.gui.screen() instanceof dev.hoi.client.screen.map.MapCursor)) throw new AssertionError("Map dismissal cancel must preserve map backdrop");
                });
                context.setScreen(() -> new AgencyScreen(new dev.hoi.client.screen.map.MapCursor(), source.session(), source, requests::add));
                context.runOnClient(client -> {
                    install(source, menu);
                    var enabled = source.items().stream().filter(item -> item.id().startsWith("dismiss:") && item.enabled()).findFirst().orElseThrow();
                    ((AgencyScreen)client.gui.screen()).showMapItem(enabled.id());
                });
                context.waitTicks(2);
                context.takeScreenshot("hoi-agency-dismiss-confirmation-" + size[0] + "-gui2");
                context.runOnClient(client -> {
                    var dialog = client.gui.screen();
                    var ok = dialog.children().stream().filter(net.minecraft.client.gui.components.Button.class::isInstance).map(net.minecraft.client.gui.components.Button.class::cast)
                            .filter(value -> value.getMessage().getString().equals("OK")).findFirst().orElseThrow();
                    int bx = ok.getX(), by = ok.getY();
                    var drag = new net.minecraft.client.input.MouseButtonEvent(bx - 90, by - 90, new net.minecraft.client.input.MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0));
                    dialog.mouseClicked(drag, false); dialog.mouseDragged(drag, 8, 6); dialog.mouseReleased(drag);
                    var moved = dialog.children().stream().filter(net.minecraft.client.gui.components.Button.class::isInstance).map(net.minecraft.client.gui.components.Button.class::cast)
                            .filter(value -> value.getMessage().getString().equals("OK")).findFirst().orElseThrow();
                    if (moved.getX() != bx + 8 || moved.getY() != by + 6) throw new AssertionError("Dismissal title must move the original window");
                    dialog.mouseDragged(drag, 8, 6);
                    if (moved.getX() != bx + 8) throw new AssertionError("Released dismissal title must stop dragging");
                    int countBefore = requests.size();
                    ClientCampaignHud.accept(HudPayloads.State.HIDDEN);
                    confirmDismiss();
                    if (requests.size() != countBefore || client.gui.screen() != null) throw new AssertionError("Revocation must block confirmation OK");
                });
                if (!before) missions(context, source, menu, size[0]);
                if (!before) { ranks(context, source, menu, size[0]); vacancies(context, directory, menu, size[0]); }
                context.setScreen(() -> null);
            }
        } finally {
            context.setScreen(() -> null);
            context.runOnClient(client -> { AgencyHud.reset(); SceneRenderer.clear(); ClientCampaignHud.accept(HudPayloads.State.HIDDEN); client.options.guiScale().set(scale); });
            serverCommand.accept("execute in hoi:atlas_raids_test run fill " + originX + " 64 " + originZ + " " + (originX + atlasSize - 1) + " 68 " + (originZ + atlasSize - 1) + " minecraft:air strict");
            var restore = server.submit(() -> {
                blocks.forEach((at, state) -> player.level().setBlock(at, state, 3));
                player.teleportTo(server.getLevel(dimension), position.x, position.y, position.z, java.util.Set.of(), rotation[0], rotation[1], false);
                player.setGameMode(gameMode);
            });
            context.waitFor(client -> restore.isDone()); restore.join();
            context.waitFor(client -> client.level != null && client.level.dimension().equals(dimension)
                    && client.player != null && client.player.position().distanceToSqr(position) < 1);
            context.waitTicks(3);
        }
    }
    private static void vacancies(ClientGameTestContext context, String directory, MenuView menu, int width) {
        for (String name : List.of("kor-agency-recruit", "prc-agency-recruit-candidates")) {
            AgencyView view;
            try { view = new AgencyPayloads.Response(Files.readString(Path.of(directory, name + ".json"))).view(); }
            catch (java.io.IOException failure) { throw new java.io.UncheckedIOException(failure); }
            var vacant = view.items().stream().filter(item -> item.id().startsWith("vacant:")).findFirst().orElseThrow();
            var sent = new java.util.ArrayList<AgencyPayloads.Request>();
            context.runOnClient(client -> install(view, menu));
            context.setScreen(() -> new AgencyScreen(null, view.session(), view, sent::add));
            context.waitTicks(2);
            var photo = context.takeScreenshot("hoi-agency-vacant-" + (vacant.enabled() ? "ready" : "waiting-" + vacant.value()) + "-" + width + "-gui2");
            if (vacant.enabled()) ready(context, photo);
            context.runOnClient(client -> {
                var screen = client.gui.screen();
                var hit = ((List<?>)field("hits")).stream().filter(value -> hitText(value, "tooltip").equals(vacant.detail())).findFirst().orElseThrow();
                double x = hitNumber(hit, "x") + hitNumber(hit, "width") / 2.0, y = hitNumber(hit, "y") + hitNumber(hit, "height") / 2.0;
                AgencyHud.clickAt(x, y, InputConstants.MOUSE_BUTTON_RIGHT);
                if (client.gui.screen() != screen || !sent.isEmpty()) throw new AssertionError("Vacant slot right click must not recruit");
                AgencyHud.clickAt(x, y, InputConstants.MOUSE_BUTTON_LEFT);
                if ((client.gui.screen() != screen) != vacant.enabled() || !sent.isEmpty()) throw new AssertionError("Vacant slot must open candidates only when the server enables it");
            });
        }
    }
    private static void ready(ClientGameTestContext context, Path photo) {
        var gauge = context.computeOnClient(client -> client.gui.screen().children().stream().filter(net.minecraft.client.gui.components.AbstractWidget.class::isInstance)
                .map(net.minecraft.client.gui.components.AbstractWidget.class::cast).filter(widget -> widget.getMessage().getString().equals("정보원 모집"))
                .map(widget -> new int[]{widget.getX() * 2, widget.getY() * 2, widget.getWidth() * 2, widget.getHeight() * 2}).findFirst().orElseThrow());
        try {
            var image = javax.imageio.ImageIO.read(photo.toFile());
            var rows = new java.util.TreeSet<Integer>();
            for (int y = gauge[1]; y < gauge[1] + gauge[3]; y++) for (int x = gauge[0] + gauge[2] / 2; x < gauge[0] + gauge[2]; x++)
                if ((image.getRGB(x, y) >> 16 & 255) - (image.getRGB(x, y) & 255) >= 128) rows.add(y);
            if (rows.isEmpty() || rows.size() < 12 || rows.last() - rows.first() + 1 != rows.size() || Math.abs(rows.first() + rows.last() + 1 - 2 * gauge[1] - gauge[3]) > 2)
                throw new AssertionError("The finished recruitment label must fill one line on the middle of its gauge: " + rows);
        } catch (java.io.IOException failure) { throw new java.io.UncheckedIOException(failure); }
    }
    private static void ranks(ClientGameTestContext context, AgencyView source, MenuView menu, int width) {
        var names = List.of("신병", "자산", "정보원", "비밀 요원", "전설");
        for (int level = 1; level <= names.size(); level++) {
            var json = new com.google.gson.Gson().toJsonTree(source).getAsJsonObject();
            var operative = json.getAsJsonArray("operatives").get(1).getAsJsonObject();
            operative.addProperty("level", level);
            operative.addProperty("rank", names.get(level - 1));
            operative.addProperty("progress", level == 5 ? -1 : 0.3);
            var boundary = new AgencyPayloads.Response(json.toString()).view();
            context.runOnClient(client -> {
                install(boundary, menu); field("selected", boundary.operatives().get(1).id());
                var value = boundary.operatives().get(1);
                if (UiNativeFont.HOI_16MBS.font().width(Integer.toString(value.level())) > 12 || UiNativeFont.VCR02_14.font().width(value.rank()) > 96)
                    throw new AssertionError("Issued skill or rank exceeds badge bounds");
            });
            context.setScreen(MapCursor::new);
            context.waitTicks(2);
            context.takeScreenshot("hoi-agency-rank-boundary-" + level + "-" + width + "-gui2");
        }
    }
    private static void clickMission(String id, int button) {
        var hit = ((List<?>)field("hits")).stream().filter(value -> hitText(value, "item").equals(id)).findFirst().orElseThrow();
        AgencyHud.clickAt(hitNumber(hit, "x") + hitNumber(hit, "width") / 2.0, hitNumber(hit, "y") + hitNumber(hit, "height") / 2.0, button);
    }
    private static void confirmDismiss() {
        var screen = net.minecraft.client.Minecraft.getInstance().gui.screen();
        var button = screen.children().stream().filter(net.minecraft.client.gui.components.Button.class::isInstance)
                .map(net.minecraft.client.gui.components.Button.class::cast).filter(value -> value.getMessage().getString().equals("OK")).findFirst().orElseThrow();
        var event = new net.minecraft.client.input.MouseButtonEvent(button.getX() + button.getWidth() / 2.0, button.getY() + button.getHeight() / 2.0,
                new net.minecraft.client.input.MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0));
        screen.mouseClicked(event, false); screen.mouseClicked(event, false);
    }
    private static Object ideology(String name) {
        try { var field = AgencyIdeologyWindow.class.getDeclaredField(name); field.setAccessible(true); return field.get(null); }
        catch (ReflectiveOperationException failure) { throw new AssertionError(failure); }
    }
    private static int[] ideologyPoint(ClientGameTestContext context, double px, double py) {
        return context.computeOnClient(client -> {
            var frame = (dev.hoi.client.ui.UiMenuStyle.Frame)ideology("frame");
            if (!AgencyIdeologyWindow.covers(frame.x(px), frame.y(py))) throw new AssertionError("The original ideology window must be open");
            return new int[]{Math.round(frame.x(px) * 2), Math.round(frame.y(py) * 2)};
        });
    }
    private static void ideologyMargins(Path photo, int[] left, int[] right) {
        try {
            var image = javax.imageio.ImageIO.read(photo.toFile());
            int first = left[0], last = right[0] - 1, white = Integer.MAX_VALUE, end = 0;
            while (first < last && (image.getRGB(first, left[1]) & 0xFFFFFF) != 0x181810) first++;
            while (last > first && (image.getRGB(last, left[1]) & 0xFFFFFF) != 0x101008) last--;
            for (int y = left[1] - 14; y < left[1] + 14; y++) for (int x = first; x < last; x++)
                if ((image.getRGB(x, y) & 0xFFFFFF) == 0xFFFFFF) { white = Math.min(white, x); end = Math.max(end, x); }
            if (first - left[0] != 18 || right[0] - 1 - last != 18 || Math.abs(white + end + 1 - left[0] - right[0]) > 4)
                throw new AssertionError("The ideology button must leave the same margin on both sides and centre its name: " + first + ".." + last + ", " + white + ".." + end);
        } catch (java.io.IOException failure) { throw new java.io.UncheckedIOException(failure); }
    }
    private static void ideologyTooltip(Path photo, int[] cursor) {
        try {
            var image = javax.imageio.ImageIO.read(photo.toFile());
            for (int y = cursor[1]; y < cursor[1] + 60; y++) for (int x = cursor[0]; x < cursor[0] + 40; x++) if ((image.getRGB(x, y) & 0xFFFFFF) == 0x7F4D9F) return;
            throw new AssertionError("The right end of the wide ideology button must show its tooltip");
        } catch (java.io.IOException failure) { throw new java.io.UncheckedIOException(failure); }
    }
    private static void press(ClientGameTestContext context, int[] point) {
        context.getInput().setCursorPos(point[0], point[1]); context.waitTicks(2);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT); context.waitTicks(2);
    }
    private static void badgeFlags(ClientGameTestContext context, AgencyView source) {
        var gson = new com.google.gson.Gson();
        var own = source.operatives().getFirst().nationalities();
        if (own.size() != 1 || !own.getFirst().country().equals(source.country())) throw new AssertionError("The server names the operative's own country: " + own);
        for (int count : new int[]{1, 2, 3, 6}) {
            var json = gson.toJsonTree(source).getAsJsonObject();
            json.getAsJsonArray("operatives").get(0).getAsJsonObject().add("nationalities", AgencyCandidateFlagsTest.flags(own.getFirst(), count));
            var flagged = gson.fromJson(json, AgencyView.class);
            context.runOnClient(client -> { field("view", flagged); field("selectedAt", net.minecraft.util.Util.getMillis()); });
            context.waitTicks(2); context.takeScreenshot("hoi-agency-badge-nationalities-" + count + "-2560-gui2");
            context.runOnClient(client -> {
                var flags = ((List<?>)field("hits")).stream().filter(hit -> hitNumber(hit, "width") == 13 && hitNumber(hit, "height") == 10).toList();
                if (flags.size() != count || hitNumber(flags.getLast(), "x") != 201 || flags.stream().map(hit -> hitText(hit, "tooltip")).distinct().count() != count)
                    throw new AssertionError("The first flag keeps its place and every flag has its own tooltip: " + flags);
            });
        }
        context.runOnClient(client -> field("view", source));
    }
    private static AgencyView revised(AgencyView view, long revision, String withdrawn) {
        var gson = new com.google.gson.Gson();
        var json = gson.toJsonTree(view).getAsJsonObject(); json.addProperty("revision", revision);
        for (var item : json.getAsJsonArray("items")) if (item.getAsJsonObject().get("id").getAsString().equals(withdrawn)) item.getAsJsonObject().addProperty("enabled", false);
        return gson.fromJson(json, AgencyView.class);
    }
    private static void missions(ClientGameTestContext context, AgencyView source, MenuView menu, int width) {
        Object previous = field("transport");
        var sent = new java.util.ArrayList<AgencyPayloads.Request>();
        var highlights = new java.util.ArrayList<AgencyPayloads.Request>();
        String operative = source.operatives().get(1).id();
        String prefix = "assign:" + operative + ":";
        AgencyView asked;
        try { asked = new AgencyPayloads.Response(Files.readString(Path.of(System.getenv("HOI_AGENCY_OPERATION_PREVIEW"), "kor-agency-boost.json"))).view(); }
        catch (java.io.IOException failure) { throw new java.io.UncheckedIOException(failure); }
        var boost = asked.boost();
        try {
            context.runOnClient(client -> { install(source, menu); field("transport", (java.util.function.Consumer<AgencyPayloads.Request>)(request -> { if (request.kind() == AgencyPayloads.Kind.HIGHLIGHT) highlights.add(request); else sent.add(request); })); field("selected", operative); });
            context.setScreen(MapCursor::new);
            context.waitTicks(3);
            context.takeScreenshot("hoi-agency-missions-enabled-" + width + "-gui2");
            for (String item : List.of("operative", "dismiss:" + operative, prefix + "COUNTER_INTELLIGENCE", prefix + "BUILD_NETWORK", prefix + "QUIET_NETWORK", prefix + "PROPAGANDA", prefix + "BOOST_IDEOLOGY", prefix + "CONTROL_TRADE", prefix + "DIPLOMATIC_PRESSURE", prefix + "ROOT_OUT_RESISTANCE")) {
                var point = context.computeOnClient(client -> {
                    var hit = ((List<?>)field("hits")).stream().filter(value -> item.equals("operative") ? hitText(value, "operative").equals(operative) : hitText(value, "item").equals(item)).findFirst().orElseThrow();
                    String text = hitText(hit, "tooltip");
                    if (item.startsWith(prefix) && !text.contains("§!\n\n")) throw new AssertionError("Mission title must have one blank separator");
                    dev.hoi.client.ui.tooltip.Tooltips.officerText(text).visit((style, part) -> {
                        if (style.isBold()) throw new AssertionError("Source §L prose must not become Minecraft bold");
                        return java.util.Optional.empty();
                    }, net.minecraft.network.chat.Style.EMPTY);
                    return new int[]{(hitNumber(hit, "x") + hitNumber(hit, "width") / 2) * 2, (hitNumber(hit, "y") + hitNumber(hit, "height") - 3) * 2};
                });
                context.getInput().setCursorPos(point[0], point[1]); context.waitTicks(2);
                var bounds = context.computeOnClient(client -> (dev.hoi.client.ui.tooltip.Tooltips.ScrolledTooltip)field("tooltip"));
                if (bounds == null || bounds.width() <= 0 || bounds.height() <= 0) throw new AssertionError("Hovered agency tooltip must actually render");
                int screenHeight = context.computeOnClient(client -> client.getWindow().getGuiScaledHeight());
                if (bounds.y() - dev.hoi.client.ui.tooltip.Tooltips.PADDING < 0 || bounds.y() + bounds.height() + dev.hoi.client.ui.tooltip.Tooltips.PADDING > screenHeight) throw new AssertionError("Bottom HUD tooltip must follow the cursor inside the screen");
                var capture = context.takeScreenshot("hoi-agency-tooltip-" + (item.equals("operative") ? item : item.startsWith("dismiss:") ? "dismiss" : item.substring(item.lastIndexOf(':') + 1).toLowerCase(java.util.Locale.ROOT)) + "-" + width + "-gui2");
                try {
                    var image = javax.imageio.ImageIO.read(capture.toFile());
                    if ((image.getRGB((bounds.x() - dev.hoi.client.ui.tooltip.Tooltips.PADDING) * 2 + 4, bounds.y() * 2) & 0xFFFFFF) != 0x7F4D9F) throw new AssertionError("Agency tooltip border must reach the actual framebuffer");
                } catch (java.io.IOException failure) { throw new java.io.UncheckedIOException(failure); }
            }
            context.getInput().setCursorPos(width - 3, 3);
            for (String mission : List.of("COUNTER_INTELLIGENCE", "BUILD_NETWORK")) {
                AgencyPayloads.Highlight[] packets;
                String filename = mission.equals("COUNTER_INTELLIGENCE") ? "kor-counter-intelligence.json" : "kor-build-network.json";
                try {
                    packets = new com.google.gson.Gson().fromJson(Files.readString(Path.of(System.getenv("HOI_AGENCY_OPERATION_PREVIEW"))
                            .resolveSibling("agency-highlight-source-fixtures").resolve(filename)), AgencyPayloads.Highlight[].class);
                } catch (java.io.IOException failure) { throw new java.io.UncheckedIOException(failure); }
                int expected = mission.equals("COUNTER_INTELLIGENCE") ? 43 : 1484;
                if (java.util.Arrays.stream(packets).mapToInt(packet -> packet.page().boxes().size()).sum() != expected) throw new AssertionError("Authoritative highlight fixture changed");
                context.runOnClient(client -> {
                    clickMission(prefix + mission, InputConstants.MOUSE_BUTTON_LEFT);
                    for (var packet : packets) {
                        if (!packet.session().equals("fixture") || packet.revision() != 1 || !packet.item().equals(prefix + mission)) throw new AssertionError("Highlight fixture authorization differs");
                        var page = packet.page();
                        AgencyHud.accept(new AgencyPayloads.Highlight(source.session(), source.revision(), packet.item(),
                                new MapAtlasScene.Page(page.scene(), client.level.dimension().identifier().toString(), page.index(), page.count(), page.boxes())));
                    }
                    var mesh = AgencyHud.highlight();
                    double area = java.util.Arrays.stream(packets).flatMap(packet -> packet.page().boxes().stream()).mapToDouble(box -> box.sx() * box.sz()).sum();
                    if (mesh == null || Math.abs(mesh.tiles().stream().mapToDouble(tile -> {
                        var quads = tile.vertices(); double total = 0;
                        for (int i = 0; i < quads.length; i += 32) total += (quads[i + 16] - quads[i]) * (quads[i + 18] - quads[i + 2]);
                        return total;
                    }).sum() - area) > .01) throw new AssertionError("Actual highlight pages lost source geometry");
                });
                context.waitTicks(3);
                context.takeScreenshot("hoi-agency-highlight-" + mission.toLowerCase(java.util.Locale.ROOT) + "-" + width + "-gui2");
                context.runOnClient(client -> {
                    AgencyHud.deselect();
                    if (AgencyHud.highlight() != null) throw new AssertionError("Cancelling actual highlight must clear geometry");
                });
            }
            context.runOnClient(client -> {
                clickMission("deselect", InputConstants.MOUSE_BUTTON_RIGHT);
                if (!field("selected").equals(operative)) throw new AssertionError("Right badge X must not dismiss or deselect");
                clickMission("deselect", InputConstants.MOUSE_BUTTON_LEFT);
                if (!field("selected").equals("") || !sent.isEmpty()) throw new AssertionError("Badge X must deselect without a mutation");
                field("selected", operative);
            });
            context.waitTicks(2);
            context.runOnClient(client -> {
                clickMission(prefix + "BUILD_NETWORK", InputConstants.MOUSE_BUTTON_LEFT);
                if (!field("targeting").equals(prefix + "BUILD_NETWORK") || !sent.isEmpty()) throw new AssertionError("Mission selection must wait for map target");
                var highlightRequest = highlights.getLast();
                if (!highlightRequest.item().equals(prefix + "BUILD_NETWORK") || !highlightRequest.session().equals(source.session()) || highlightRequest.revision() != source.revision() || !highlightRequest.arguments().isEmpty()) throw new AssertionError("Highlight request must retain exact authorization and have no action arguments");
                highlightPages(source, prefix + "BUILD_NETWORK");
                AgencyHud.clickAt(client.getWindow().getGuiScaledWidth() / 2, client.getWindow().getGuiScaledHeight() / 2, InputConstants.MOUSE_BUTTON_RIGHT);
                if (!field("targeting").equals("") || !sent.isEmpty() || AgencyHud.highlight() != null) throw new AssertionError("Right map click must cancel target selection and clear geometry");
                clickMission(prefix + "BUILD_NETWORK", InputConstants.MOUSE_BUTTON_LEFT);
                AgencyHud.clickAt(client.getWindow().getGuiScaledWidth() / 2, client.getWindow().getGuiScaledHeight() / 2, InputConstants.MOUSE_BUTTON_LEFT);
                if (sent.size() != 1 || !sent.getFirst().arguments().getFirst().startsWith("ray:")) throw new AssertionError("Map target must send camera ray");
                var request = sent.getFirst();
                if (!request.item().equals(prefix + "BUILD_NETWORK") || request.revision() != source.revision() || !request.session().equals(source.session())) throw new AssertionError("Mission request lost authorization context");
                String[] values = request.arguments().getFirst().substring(4).split(",");
                new CommanderHudPayloads.Ray(Double.parseDouble(values[0]), Double.parseDouble(values[1]), Double.parseDouble(values[2]));
                AgencyHud.accept(source);
                clickMission(prefix + "COUNTER_INTELLIGENCE", InputConstants.MOUSE_BUTTON_RIGHT);
                if (sent.size() != 1) throw new AssertionError("Pending mission and stale reply must not allow a second request");
                var gson = new com.google.gson.Gson();
                var json = gson.toJsonTree(source).getAsJsonObject(); json.addProperty("revision", source.revision() + 1); json.addProperty("message", "대상 거절");
                AgencyHud.accept(gson.fromJson(json, AgencyView.class));
                if (!AgencyHud.snapshot().operatives().equals(source.operatives())) throw new AssertionError("Rejected mission must preserve server operatives");
            });
            context.waitTicks(2);
            context.runOnClient(client -> {
                clickMission(prefix + "COUNTER_INTELLIGENCE", InputConstants.MOUSE_BUTTON_RIGHT);
                if (sent.size() != 2 || !sent.getLast().arguments().equals(List.of(source.country()))) throw new AssertionError("Counterintelligence right click must send issued home country");
                install(source, menu); field("selected", operative); sent.clear();
            });
            context.waitTicks(2);
            context.runOnClient(client -> {
                clickMission(prefix + "BOOST_IDEOLOGY", InputConstants.MOUSE_BUTTON_LEFT);
                AgencyHud.accept(revised(source, source.revision() + 1, ""));
                if (!field("targeting").equals(prefix + "BOOST_IDEOLOGY")) throw new AssertionError("An automatic refresh must keep the chosen mission");
                AgencyHud.clickAt(client.getWindow().getGuiScaledWidth() / 2, client.getWindow().getGuiScaledHeight() / 2, InputConstants.MOUSE_BUTTON_LEFT);
                if (sent.size() != 1 || !sent.getFirst().item().equals(prefix + "BOOST_IDEOLOGY") || sent.getFirst().revision() != source.revision() + 1 || sent.getFirst().arguments().size() != 1 || !sent.getFirst().arguments().getFirst().startsWith("ray:"))
                    throw new AssertionError("A map target must ask the server for the original ideology window: " + sent);
                AgencyHud.accept(revised(asked, source.revision() + 2, ""));
            });
            context.getInput().setCursorPos(width - 3, 3); context.waitTicks(3);
            var photo = context.takeScreenshot("hoi-agency-mission-ideology-" + width + "-gui2");
            if (width == 2560) ideologyMargins(photo, ideologyPoint(context, 138, 151 + 18), ideologyPoint(context, 374, 151 + 18));
            var row = ideologyPoint(context, 154 + 198, 151 + 18);
            context.getInput().setCursorPos(row[0], row[1]);
            context.waitFor(client -> dev.hoi.client.ui.tooltip.TooltipDelay.visible(boost.tooltip()).equals(dev.hoi.client.ui.tooltip.TooltipDelay.full(boost.tooltip())));
            context.waitTicks(2);
            ideologyTooltip(context.takeScreenshot("hoi-agency-ideology-tooltip-" + width + "-gui2"), row);
            context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT); context.waitTicks(1);
            context.runOnClient(client -> { if ((Boolean)ideology("moving")) throw new AssertionError("The right end of the wide ideology button must take the click"); });
            context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT); context.waitTicks(1);
            var grab = ideologyPoint(context, 263, 10);
            context.getInput().setCursorPos(grab[0], grab[1]); context.waitTicks(1);
            context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT); context.waitTicks(1);
            context.getInput().setCursorPos(grab[0] + 60, grab[1] + 40); context.waitTicks(2);
            context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT); context.waitTicks(2);
            var dragged = ideologyPoint(context, 263, 10);
            if (dragged[0] - grab[0] != 60 || dragged[1] - grab[1] != 40) throw new AssertionError("The original window can be moved: " + java.util.Arrays.toString(grab) + " -> " + java.util.Arrays.toString(dragged));
            press(context, ideologyPoint(context, 70 + 61, 302 + 18));
            context.runOnClient(client -> {
                if (ideology("boost") != null || sent.size() != 1) throw new AssertionError("Back must close the ideology window without an order");
                AgencyHud.accept(revised(asked, source.revision() + 3, ""));
                if (!AgencyHud.deselect() || ideology("boost") != null || !field("selected").equals(operative)) throw new AssertionError("Esc must close the ideology window and keep the operative");
                AgencyHud.accept(revised(asked, source.revision() + 4, ""));
                AgencyHud.accept(revised(source, source.revision() + 5, ""));
                if (ideology("boost") == null) throw new AssertionError("An automatic refresh must keep the ideology window");
                AgencyHud.accept(revised(source, source.revision() + 6, prefix + "BOOST_IDEOLOGY"));
                if (ideology("boost") != null) throw new AssertionError("A withdrawn mission must close the ideology window");
                AgencyHud.accept(revised(asked, source.revision() + 7, ""));
            });
            context.waitTicks(2);
            press(context, ideologyPoint(context, 350 + 61, 302 + 18));
            context.runOnClient(client -> {
                if (ideology("boost") != null || sent.size() != 2 || !sent.getLast().item().equals(boost.item()) || !sent.getLast().arguments().equals(List.of(boost.target(), boost.ideology())))
                    throw new AssertionError("Execute must send the place and the ruling ideology once: " + sent);
            });
            context.setScreen(() -> new AgencyScreen(null, source.session(), source, sent::add));
            context.waitTicks(3);
            context.runOnClient(client -> ((AgencyScreen)client.gui.screen()).update(revised(asked, source.revision() + 1, "")));
            context.waitTicks(3);
            context.runOnClient(client -> {
                if (((dev.hoi.client.ui.UiMenuStyle.Frame)ideology("frame")).x(0) < dev.hoi.client.ui.hud.HudVisibility.left()) throw new AssertionError("The ideology window must stay beside the open agency screen");
            });
            context.takeScreenshot("hoi-agency-ideology-sidebar-" + width + "-gui2");
            context.waitFor(client -> sent.getLast().kind() == AgencyPayloads.Kind.REFRESH);
            int before = sent.size();
            press(context, ideologyPoint(context, 350 + 61, 302 + 18));
            context.runOnClient(client -> {
                if (sent.size() != before || ideology("boost") != null) throw new AssertionError("An order during an automatic refresh must wait for its answer: " + sent);
                ((AgencyScreen)client.gui.screen()).update(revised(source, source.revision() + 2, ""));
                if (sent.size() != before + 1 || sent.getLast().kind() != AgencyPayloads.Kind.CALL || sent.getLast().revision() != source.revision() + 2 || !sent.getLast().arguments().equals(List.of(boost.target(), boost.ideology())))
                    throw new AssertionError("The waiting order must be sent once with the new revision: " + sent);
            });
            context.setScreen(MapCursor::new);
            context.runOnClient(client -> {
                int orders = sent.size();
                ClientCampaignHud.accept(HudPayloads.State.HIDDEN);
                if (AgencyHud.clickAt(320, 180, InputConstants.MOUSE_BUTTON_LEFT) || sent.size() != orders) throw new AssertionError("Revocation must block mission input");
            });
        } finally { context.runOnClient(client -> { field("transport", previous); AgencyHud.reset(); }); }
    }
    private static void highlightPages(AgencyView source, String item) {
        String dimension = net.minecraft.client.Minecraft.getInstance().level.dimension().identifier().toString();
        var scene = java.util.UUID.randomUUID();
        var box = new MapAtlasScene.Box(0, 70, 0, 1, .1f, 1, 0, MapAtlasScene.Material.STRIPES, 0xff197fcc);
        var first = new MapAtlasScene.Page(scene, dimension, 0, 2, List.of(box));
        var last = new MapAtlasScene.Page(scene, dimension, 1, 2, List.of(box));
        AgencyHud.accept(new AgencyPayloads.Highlight("wrong", source.revision(), item, first));
        AgencyHud.accept(new AgencyPayloads.Highlight(source.session(), source.revision() + 1, item, last));
        if (AgencyHud.highlight() != null) throw new AssertionError("Wrong authorization must not publish geometry");
        AgencyHud.accept(new AgencyPayloads.Highlight(source.session(), source.revision(), item, last));
        if (AgencyHud.highlight() != null) throw new AssertionError("Missing first page must not publish geometry");
        AgencyHud.accept(new AgencyPayloads.Highlight(source.session(), source.revision(), item, first));
        if (AgencyHud.highlight() != null) throw new AssertionError("Partial highlight must not publish geometry");
        AgencyHud.accept(new AgencyPayloads.Highlight(source.session(), source.revision(), item + "wrong", last));
        if (AgencyHud.highlight() != null) throw new AssertionError("Wrong item must not publish geometry");
        AgencyHud.accept(new AgencyPayloads.Highlight(source.session(), source.revision(), item, last));
        if (AgencyHud.highlight() == null || AgencyHud.highlight().tiles().isEmpty()) throw new AssertionError("Complete highlight must publish geometry");
        AgencyHud.accept(new AgencyPayloads.Highlight(source.session(), source.revision(), item, new MapAtlasScene.Page(java.util.UUID.randomUUID(), dimension, 0, 1, List.of())));
        if (AgencyHud.highlight() == null || !AgencyHud.highlight().tiles().isEmpty()) throw new AssertionError("Empty highlight must clear prior country geometry");
    }
    private static Object hitValue(Object hit, String name) {
        try { var method = hit.getClass().getDeclaredMethod(name); method.setAccessible(true); return method.invoke(hit); }
        catch (ReflectiveOperationException failure) { throw new AssertionError(failure); }
    }
    private static String hitText(Object hit, String name) { return (String)hitValue(hit, name); }
    private static int hitNumber(Object hit, String name) { return (Integer)hitValue(hit, name); }
}
