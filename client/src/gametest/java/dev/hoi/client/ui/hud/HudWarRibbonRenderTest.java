package dev.hoi.client.ui.hud;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.TreeSet;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.numbers.BlankFormat;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;

public final class HudWarRibbonRenderTest {
    public static volatile long millis = -1;
    public static volatile boolean still;
    private static final int[] FRAMES = {0, 9, 27, 45};
    private HudWarRibbonRenderTest() {}
    public static void run(ClientGameTestContext game) {
        var strip = game.computeOnClient(c -> {
            try (var input = c.getResourceManager().open(Identifier.parse("hoi:textures/gui/tablist/war/top_1.png"))) { return ImageIO.read(input); }
            catch (IOException error) { throw new AssertionError(error); }
        });
        game.setScreen(() -> null);
        game.runOnClient(c -> {
            c.options.guiScale().set(2);
            c.player.setXRot(90);
            var board = c.level.getScoreboard();
            board.setDisplayObjective(DisplaySlot.LIST, board.addObjective("hoi_tab", ObjectiveCriteria.DUMMY, Component.empty(), ObjectiveCriteria.RenderType.INTEGER, false, BlankFormat.INSTANCE));
        });
        try {
            for (int width : new int[]{2560, 1280}) {
                game.getInput().resizeWindow(width, width * 9 / 16);
                for (String name : new String[]{"one-normal", "two-normal", "one-compact", "two-compact"}) {
                    int columns = name.startsWith("two") ? 2 : 1, last = show(game, name);
                    String label = "hoi-tablist-" + name + "-" + width;
                    still = true;
                    var glyphs = shot(game, label + "-still");
                    still = false;
                    for (int frame : FRAMES) {
                        millis = Math.ceilDiv(frame * 1000L, 12);
                        var photo = shot(game, label + "-frame-" + frame);
                        int left = width / 2 - 160 * columns, expected = HudWarRibbon.shift(millis);
                        for (int top : new int[]{18, 18 + 18 * last}) for (int column = 0; column < columns; column++)
                            check(found(photo, strip, left + 320 * column, top) == expected, label + " frame " + frame + " column " + column + " at " + top + ": " + found(photo, strip, left + 320 * column, top) + " instead of " + expected);
                        for (int y = 0; y < photo.getHeight(); y++) for (int x = 0; x < width; x++) {
                            boolean ribbon = x >= left && x < left + 320 * columns && (y >= 18 && y < 36 || y >= 18 + 18 * last && y < 36 + 18 * last);
                            boolean panel = x >= left - 8 && x < left + 320 * columns + 8 && y < 44 + 18 * last;
                            if (panel && (!ribbon || frame == 0)) check(near(photo.getRGB(x, y), glyphs.getRGB(x, y)), label + " frame " + frame + " differs from the still tab list at " + x + "," + y
                                    + ": " + Integer.toHexString(photo.getRGB(x, y)) + " " + Integer.toHexString(glyphs.getRGB(x, y)));
                        }
                    }
                }
                millis = -1;
                show(game, "one-normal");
                for (int open = 0; open < 3; open++) {
                    game.getInput().releaseKey(o -> o.keyPlayerList); game.waitTicks(7);
                    game.getInput().holdKey(o -> o.keyPlayerList); game.waitTicks(1);
                    long before = Util.getMillis();
                    var photo = ImageIO.read(game.takeScreenshot("hoi-tablist-clock-" + open + "-" + width).toFile());
                    long after = Util.getMillis();
                    var allowed = new TreeSet<Integer>();
                    for (long time = before - 100; time <= after; time++) allowed.add(HudWarRibbon.shift(time));
                    check(allowed.contains(found(photo, strip, width / 2 - 160, 18)), "Reopening the tab list keeps the running position: " + found(photo, strip, width / 2 - 160, 18) + " of " + allowed);
                }
                millis = 0;
                show(game, "two-peace");
                var peace = shot(game, "hoi-tablist-two-peace-" + width);
                still = true;
                var untouched = shot(game, "hoi-tablist-two-peace-still-" + width);
                still = false;
                for (int y = 0; y < 200; y++) for (int x = width / 2 - 320; x < width / 2 + 320; x++)
                    check(near(peace.getRGB(x, y), untouched.getRGB(x, y)), "Without the war nothing changes at " + x + "," + y);
            }
            show(game, "two-normal");
            for (int frame = 0; frame < 54; frame++) {
                millis = Math.ceilDiv(frame * 1000L, 12);
                shot(game, "hoi-tablist-loop-" + (100 + frame));
            }
        } catch (IOException error) { throw new AssertionError(error); }
        finally {
            millis = -1; still = false;
            game.getInput().releaseKey(o -> o.keyPlayerList);
            game.runOnClient(c -> {
                c.gui.hud.getTabList().reset();
                var board = c.level.getScoreboard();
                board.removeObjective(board.getObjective("hoi_tab"));
            });
        }
    }
    private static int show(ClientGameTestContext game, String name) {
        int last = game.computeOnClient(c -> {
            Component header;
            try (var reader = new InputStreamReader(HudWarRibbonRenderTest.class.getResourceAsStream("/tablist/" + name + ".json"), StandardCharsets.UTF_8)) {
                header = ComponentSerialization.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseReader(reader)).getOrThrow();
            } catch (IOException error) { throw new AssertionError(error); }
            c.getConnection().getListedOnlinePlayers().clear();
            c.gui.hud.getTabList().setHeader(header);
            c.gui.hud.getTabList().setFooter(null);
            return (int)header.getString().chars().filter(letter -> letter == '\n').count();
        });
        game.getInput().holdKey(o -> o.keyPlayerList);
        game.waitTicks(3);
        return last;
    }
    private static BufferedImage shot(ClientGameTestContext game, String name) throws IOException {
        game.waitTicks(1);
        return ImageIO.read(game.takeScreenshot(name).toFile());
    }
    private static int found(BufferedImage photo, BufferedImage strip, int left, int top) {
        long best = Long.MAX_VALUE;
        int shift = -1;
        for (int offset = 0; offset < 320; offset++) {
            long difference = 0;
            for (int y = 0; y < 18; y++) for (int x = 0; x < 320; x += 2) difference += Math.abs((photo.getRGB(left + x, top + y) >> 8 & 255) - (strip.getRGB((x + offset) % 320, y) >> 8 & 255));
            if (difference < best) { best = difference; shift = offset; }
        }
        return shift;
    }
    private static boolean near(int a, int b) {
        for (int bits = 0; bits < 24; bits += 8) if (Math.abs((a >> bits & 255) - (b >> bits & 255)) > 3) return false;
        return true;
    }
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
