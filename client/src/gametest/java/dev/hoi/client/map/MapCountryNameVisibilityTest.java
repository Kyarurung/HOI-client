package dev.hoi.client.map;

import dev.hoi.client.loading.LoadingScreen;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.chunk.status.ChunkStatus;

public final class MapCountryNameVisibilityTest {
    public static void run(ClientGameTestContext context) {
        int distance = context.computeOnClient(c -> c.options.renderDistance().get());
        double entityDistance = context.computeOnClient(c -> c.options.entityDistanceScaling().get());
        try (var world = context.worldBuilder().create()) {
            context.getInput().resizeWindow(2560, 1440);
            context.runOnClient(c -> { c.options.renderDistance().set(2); c.options.entityDistanceScaling().set(0.5); });
            world.getServer().runCommand("gamemode spectator @a");
            world.getServer().runCommand("execute as @a in hoi:atlas_distant_test run tp @s 32 128 0 0 0");
            world.getServer().runCommand("execute in hoi:atlas_distant_test run worldborder center 1024 1024");
            context.waitFor(c -> c.level != null && MapCountryNameVisibility.atlas(c.level));
            context.waitFor(c -> !LoadingScreen.shown(), 400);
            context.runOnClient(c -> { label(c, 900001, true); label(c, 900002, false); });
            context.waitTicks(15);
            context.runOnClient(c -> {
                var name = (Display.TextDisplay)c.level.getEntity(900001);
                var ordinary = (Display.TextDisplay)c.level.getEntity(900002);
                if (name.textRenderState() == null) throw new AssertionError("Unloaded-chunk name metadata must be ticked");
                if (c.level.getChunkSource().getChunk(2, 93, ChunkStatus.FULL, false) != null) throw new AssertionError("Far label chunk must stay unloaded");
                if (!name.shouldRenderAtSqrDistance(1.0e12) || ordinary.shouldRenderAtSqrDistance(1.0e12)) throw new AssertionError("Only atlas names ignore entity distance");
                var camera = c.gameRenderer.mainCamera(); var pos = camera.position();
                if (!c.levelExtractor.isEntityVisible(name, camera.getCullFrustum(), pos.x, pos.y, pos.z, 1, 0)) throw new AssertionError("Far atlas name must pass chunk and frustum checks");
                if (c.levelExtractor.isEntityVisible(ordinary, camera.getCullFrustum(), pos.x, pos.y, pos.z, 1, 0)) throw new AssertionError("Ordinary displays keep normal culling");
                if (c.options.renderDistance().get() != 2 || c.options.entityDistanceScaling().get() != 0.5) throw new AssertionError("Viewing preferences changed");
            });
            whitePixels(context.takeScreenshot("hoi-country-name-unloaded-chunk-distance-2"));
            context.runOnClient(c -> c.options.renderDistance().set(16));
            context.waitTicks(10);
            whitePixels(context.takeScreenshot("hoi-country-name-unloaded-chunk-distance-16"));
            context.runOnClient(c -> {
                c.level.getEntity(900001).discard();
                label(c, 900010, Component.literal("서울 123"), new org.joml.Vector3f(32, 128, 12), new org.joml.Vector3f(0, 0, 0), 2.4f);
            });
            context.waitTicks(5);
            var plain = context.takeScreenshot("hoi-capital-name-white-only");
            whitePixels(plain);
            context.runOnClient(c -> {
                for (int i = 0; i < 4; i++) label(c, 900011 + i, Component.literal("서울 123").withColor(0), new org.joml.Vector3f(32, 128, 12), new org.joml.Vector3f(i < 2 ? -.06f : .06f, i % 2 == 0 ? -.06f : .06f, -.01f), 2.4f);
            });
            context.waitTicks(5);
            var outlined = context.takeScreenshot("hoi-capital-name-original-font");
            if (darkPixels(plain) != darkPixels(outlined)) throw new AssertionError("The server's black copies must stay hidden behind a capital name: " + darkPixels(plain) + " " + darkPixels(outlined));
            world.getServer().runCommand("execute as @a in minecraft:overworld run tp @s 32 128 0 0 0");
            context.waitFor(c -> !MapCountryNameVisibility.atlas(c.level));
            context.runOnClient(c -> label(c, 900003, true));
            context.waitTicks(3);
            context.runOnClient(c -> {
                var name = c.level.getEntity(900003);
                if (MapCountryNameVisibility.independent(name) || name.shouldRenderAtSqrDistance(1.0e12)) throw new AssertionError("Ordinary worlds keep text distance rules");
            });
        } finally {
            context.runOnClient(c -> { c.options.renderDistance().set(distance); c.options.entityDistanceScaling().set(entityDistance); });
        }
    }
    private static void label(Minecraft client, int id, boolean country) {
        var name = Component.literal("대한민국");
        if (country) name.withStyle(s -> s.withFont(new FontDescription.Resource(Identifier.parse("hoi:country_names"))));
        label(client, id, name, new org.joml.Vector3f(32, 128, 1500), new org.joml.Vector3f(-180, 0, 0), 512);
    }
    private static void label(Minecraft client, int id, Component name, org.joml.Vector3f position, org.joml.Vector3f offset, float scale) {
        var text = new Display.TextDisplay(EntityTypes.TEXT_DISPLAY, client.level);
        text.setId(id); text.setPos(position.x, position.y, position.z);
        set(text, Display.TextDisplay.class, "setText", Component.class, name);
        set(text, Display.TextDisplay.class, "setLineWidth", int.class, 1024);
        set(text, Display.TextDisplay.class, "setBackgroundColor", int.class, 0);
        set(text, Display.TextDisplay.class, "setFlags", byte.class, Display.TextDisplay.FLAG_SEE_THROUGH);
        set(text, Display.class, "setBillboardConstraints", Display.BillboardConstraints.class, Display.BillboardConstraints.CENTER);
        set(text, Display.class, "setViewRange", float.class, 64f);
        set(text, Display.class, "setWidth", float.class, 64f);
        set(text, Display.class, "setHeight", float.class, 64f);
        set(text, Display.class, "setBrightnessOverride", net.minecraft.util.Brightness.class, new net.minecraft.util.Brightness(15, 15));
        set(text, Display.class, "setTransformation", com.mojang.math.Transformation.class,
                new com.mojang.math.Transformation(offset, null, new org.joml.Vector3f(scale), null));
        client.level.addEntity(text);
    }
    private static void set(Object target, Class<?> owner, String name, Class<?> type, Object value) {
        try { var method = owner.getDeclaredMethod(name, type); method.setAccessible(true); method.invoke(target, value); }
        catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }
    private static void whitePixels(java.nio.file.Path path) {
        int count = pixels(path, rgb -> (rgb >> 16 & 255) > 230 && (rgb >> 8 & 255) > 230 && (rgb & 255) > 230);
        if (count < 100) throw new AssertionError("Far country name must produce visible white glyphs: " + count);
    }
    private static int darkPixels(java.nio.file.Path path) { return pixels(path, rgb -> (rgb >> 16 & 255) < 60 && (rgb >> 8 & 255) < 60 && (rgb & 255) < 60); }
    private static int pixels(java.nio.file.Path path, java.util.function.IntPredicate counted) {
        try {
            var image = javax.imageio.ImageIO.read(path.toFile()); int count = 0;
            for (int y = image.getHeight() / 4; y < image.getHeight() * 3 / 4; y++) for (int x = image.getWidth() / 4; x < image.getWidth() * 3 / 4; x++) if (counted.test(image.getRGB(x, y))) count++;
            return count;
        } catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
    }
    private MapCountryNameVisibilityTest() {}
}
