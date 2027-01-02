package dev.hoi.client.map;

import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.map.scene.SceneRenderer;
import dev.hoi.protocol.hud.HudPayloads;
import dev.hoi.protocol.map.MapAtlasScene;
import dev.hoi.protocol.menu.MenuView;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

public final class MapWaterTextureTest {
    private enum Water { PLAIN, VANILLA, NO_PACK, VANILLA_BED }
    private static final String ATLAS = "hoi:atlas_sky_test", WORLD = "minecraft:overworld", OVER = "hoi-test-vanilla-water.zip";
    private static final List<String> SPRITES = List.of("minecraft:block/water_still", "minecraft:block/water_flow", "minecraft:block/water_overlay"), FILES = List.of("water_still.png", "water_still.png.mcmeta", "water_flow.png", "water_flow.png.mcmeta", "water_overlay.png"), BEDS = List.of("sandstone", "andesite", "stone", "deepslate", "deepslate_tiles"), BED_FILES = List.of("sandstone.png", "sandstone_top.png", "andesite.png", "stone.png", "deepslate.png", "deepslate_top.png", "deepslate_tiles.png");
    private MapWaterTextureTest() {}
    public static void run(ClientGameTestContext game, MenuView menu) {
        game.getInput().resizeWindow(2560, 1440);
        Object[] before = game.computeOnClient(client -> new Object[]{client.options.fov().get(), client.options.cloudStatus().get(), client.gui.hud.isHidden()});
        var packs = game.computeOnClient(client -> List.copyOf(client.getResourcePackRepository().getSelectedIds()));
        try (var world = game.worldBuilder().create()) {
            Consumer<String> command = world.getServer()::runCommand;
            for (String line : List.of("gamerule minecraft:send_command_feedback false", "gamerule minecraft:advance_time false", "time set noon", "weather clear", "gamemode spectator @a", "execute in " + ATLAS + " run worldborder center 500 500")) command.accept(line);
            game.setScreen(() -> null);
            game.runOnClient(client -> {
                client.options.fov().set(70);
                client.options.cloudStatus().set(CloudStatus.OFF);
                if (!client.gui.hud.isHidden()) client.gui.hud.toggle();
                ClientCampaignHud.accept(HudPayloads.State.of("KOR", menu.hud()));
            });
            for (String dimension : List.of(WORLD, ATLAS)) {
                MapWaterTest.look(game, command, dimension, 500, 70, 8);
                command.accept("execute in " + dimension + " run forceload add 436 420 564 516");
                MapWaterTest.settle(game, world);
                for (String line : List.of("436 62 420 499 63 516 minecraft:black_concrete", "500 62 420 564 63 516 minecraft:black_concrete", "436 64 420 499 65 516 minecraft:water", "500 64 420 564 65 516 minecraft:water",
                        "436 64 440 480 65 462 minecraft:grass_block", "520 64 440 564 65 462 minecraft:grass_block", "481 64 440 519 65 452 minecraft:grass_block", "498 66 442 503 69 446 minecraft:oak_leaves", "532 64 463 548 65 510 minecraft:black_concrete"))
                    command.accept("execute in " + dimension + " run fill " + line);
                MapWaterTest.settle(game, world);
            }
            for (int bed = 0; bed < BEDS.size(); bed++) command.accept("execute in " + WORLD + " run fill " + bed(bed) + " 63 497 " + (bed(bed) + 11) + " 63 513 minecraft:" + BEDS.get(bed));
            double[] sea = new double[4], river = new double[2];
            var beds = new java.util.EnumMap<Water, List<BufferedImage>>(Water.class);
            for (var water : Water.values()) {
                select(game, packs, water);
                MapWaterTest.look(game, command, WORLD, 500, 80, 90);
                MapWaterTest.settle(game, world);
                sea[water.ordinal()] = pattern(MapWaterTest.shot(game, "texture-world-" + water.name().toLowerCase()));
                var sprites = game.computeOnClient(client -> SPRITES.stream().map(MapWaterTextureTest::colors).toList());
                if (water == Water.PLAIN || water == Water.VANILLA_BED) {
                    var images = new ArrayList<BufferedImage>();
                    for (int bed = 0; bed < BEDS.size(); bed++) {
                        MapWaterTest.look(game, command, WORLD, bed(bed) + 6, 80, 90);
                        MapWaterTest.settle(game, world);
                        images.add(MapWaterTest.shot(game, "bed-" + BEDS.get(bed) + "-" + water.name().toLowerCase()));
                    }
                    beds.put(water, images);
                }
                if (water == Water.VANILLA_BED) continue;
                if (water == Water.PLAIN) MapWaterTest.check(sprites.stream().allMatch(List.of(1)::equals), "The map water has one color: " + sprites);
                else MapWaterTest.check(sprites.getFirst().getFirst() > 1, "Vanilla water keeps its picture: " + sprites);
                if (water == Water.NO_PACK) {
                    var source = game.computeOnClient(client -> client.getResourceManager().getResource(Identifier.parse("minecraft:textures/block/water_still.png")).orElseThrow().sourcePackId());
                    MapWaterTest.check(source.equals("vanilla"), "Without the server pack the water is vanilla: " + source);
                    continue;
                }
                MapWaterTest.look(game, command, ATLAS, 540, 80, 90);
                game.runOnClient(client -> SceneRenderer.receive(new MapAtlasScene.Page(UUID.randomUUID(), ATLAS, 0, 1, List.of(new MapAtlasScene.Box(536, 66, 440, 8, .01f, 70, 0, MapAtlasScene.Material.WATER)))));
                MapWaterTest.settle(game, world);
                river[water.ordinal()] = pattern(MapWaterTest.shot(game, "texture-river-above-" + water.name().toLowerCase()));
                String name = water == Water.PLAIN ? "-after" : "-before";
                photo(game, world, command, "coast", 500, 74, 20, name);
                photo(game, world, command, "top", 500, 84, 90, name);
                photo(game, world, command, "low", 500, 67, 6, name);
                photo(game, world, command, "river", 540, 74, 25, name);
                night(game, true);
                photo(game, world, command, "night", 500, 74, 20, name);
                night(game, false);
                game.runOnClient(client -> SceneRenderer.clear());
            }
            System.out.println("[water] pattern sea " + java.util.Arrays.toString(sea) + " river " + java.util.Arrays.toString(river));
            for (int bed = 0; bed < BEDS.size(); bed++) {
                var plain = beds.get(Water.PLAIN).get(bed);
                var vanilla = beds.get(Water.VANILLA_BED).get(bed);
                double change = 0;
                for (int part = 0; part < 24; part += 8) change = Math.max(change, Math.abs(average(plain, part) - average(vanilla, part)));
                System.out.println("[water] bed " + BEDS.get(bed) + " pattern " + pattern(plain) + " vanilla " + pattern(vanilla) + " color change " + change);
                MapWaterTest.check(pattern(plain) < 1 && pattern(vanilla) > pattern(plain) * 2 && change < 1.5, "The sea bed shows no blocks through the water and keeps its color: " + BEDS.get(bed));
            }
            MapWaterTest.check(sea[0] < 1 && sea[1] > 2 && sea[2] > 2, "Only the server pack takes the pattern off the water: " + java.util.Arrays.toString(sea));
            MapWaterTest.check(river[0] < river[1] / 2, "The river has no vanilla pattern: " + java.util.Arrays.toString(river));
        } finally {
            select(game, packs, Water.PLAIN);
            game.runOnClient(client -> {
                SceneRenderer.clear();
                if (MapModeToggle.NIGHT.on()) MapModeToggle.NIGHT.flip();
                ClientCampaignHud.accept(HudPayloads.State.HIDDEN);
                client.options.fov().set((Integer) before[0]);
                client.options.cloudStatus().set((CloudStatus) before[1]);
                if (client.gui.hud.isHidden() != (Boolean) before[2]) client.gui.hud.toggle();
            });
        }
    }
    private static int bed(int index) { return 440 + index * 12 + index / 4 * 24; }
    private static void photo(ClientGameTestContext game, net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext world, Consumer<String> command, String name, double x, double y, double pitch, String state) {
        MapWaterTest.look(game, command, ATLAS, x, y, pitch);
        MapWaterTest.settle(game, world);
        MapWaterTest.shot(game, "surface-" + name + state + "-2560x1440-gui2");
    }
    private static void night(ClientGameTestContext game, boolean night) {
        game.runOnClient(client -> { if (MapModeToggle.NIGHT.on() != night) MapModeToggle.NIGHT.flip(); });
        game.waitFor(client -> MapNight.amount() == (night ? 1 : 0));
    }
    private static List<Integer> colors(String id) {
        var name = Identifier.parse(id);
        try (var input = Minecraft.getInstance().getResourceManager().open(name.withPath("textures/" + name.getPath() + ".png"))) {
            var image = ImageIO.read(input);
            var colors = new java.util.HashSet<Integer>();
            for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++) {
                colors.add(image.getRGB(x, y));
                MapWaterTest.check(image.getRGB(x, y) >>> 24 == 180, id + " keeps the alpha the river is found by");
            }
            return List.of(colors.size());
        } catch (IOException error) { throw new UncheckedIOException(error); }
    }
    private static double average(BufferedImage image, int part) {
        double sum = 0;
        for (int y = image.getHeight() / 2 - 150; y < image.getHeight() / 2 + 150; y++) for (int x = image.getWidth() / 2 - 150; x < image.getWidth() / 2 + 150; x++) sum += image.getRGB(x, y) >> part & 255;
        return sum / 90000;
    }
    private static double pattern(BufferedImage image) {
        double sum = 0, squares = 0;
        int count = 0;
        for (int y = image.getHeight() / 2 - 150; y < image.getHeight() / 2 + 150; y++) for (int x = image.getWidth() / 2 - 150; x < image.getWidth() / 2 + 150; x++) {
            int value = image.getRGB(x, y) >> 8 & 255;
            sum += value;
            squares += value * value;
            count++;
        }
        return Math.sqrt(squares / count - sum / count * (sum / count));
    }
    private static void select(ClientGameTestContext game, List<String> packs, Water water) {
        var reload = new AtomicReference<CompletableFuture<Void>>();
        game.runOnClient(client -> {
            var selected = new ArrayList<>(packs);
            if (water == Water.NO_PACK) selected.removeIf(id -> id.startsWith("file/hoi-test"));
            if (water == Water.VANILLA || water == Water.VANILLA_BED) {
                try (var output = new ZipOutputStream(Files.newOutputStream(client.getResourcePackDirectory().resolve(OVER)))) {
                    output.putNextEntry(new ZipEntry("pack.mcmeta"));
                    output.write("{\"pack\":{\"description\":\"vanilla water\",\"min_format\":[97,1],\"max_format\":[97,1]}}".getBytes(StandardCharsets.UTF_8));
                    for (String file : water == Water.VANILLA ? FILES : BED_FILES) {
                        String path = "assets/minecraft/textures/block/" + file;
                        output.putNextEntry(new ZipEntry(path));
                        try (var input = Minecraft.class.getResourceAsStream("/" + path)) { input.transferTo(output); }
                    }
                } catch (IOException error) { throw new UncheckedIOException(error); }
                selected.add("file/" + OVER);
            }
            var repository = client.getResourcePackRepository();
            repository.reload();
            repository.setSelected(selected);
            reload.set(client.reloadResourcePacks());
        });
        game.waitFor(client -> reload.get().isDone() && client.gui.overlay() == null, 6000);
        reload.get().join();
    }
}
