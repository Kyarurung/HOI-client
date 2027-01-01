package dev.hoi.client.screen;

import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.screen.ScreenAlertGlowTest.Cell;
import dev.hoi.client.screen.politics.PoliticsChoice;
import dev.hoi.client.ui.UiGlowTest;
import dev.hoi.client.ui.UiGlowTest.Picture;
import dev.hoi.client.ui.hud.HudMenuGlowTest;
import dev.hoi.protocol.dialog.DialogPayloads;
import dev.hoi.protocol.hud.HudPayloads;
import dev.hoi.protocol.menu.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

public final class ScreenOfficerSpiritTest {
    private static final String UI = "officer/spirit/ui/";
    private interface Layer { void draw(BufferedImage image, Picture picture, double x, double y, double width, double height); }
    private static final List<String> PLATES = List.of("enabled", "disabled", "clicked", "disabled_clicked");
    private record Slot(int emblem, int emblemY, int pictureX, int pictureY) {}
    private static final Map<String, List<Slot>> SLOTS = Map.of(
            "army", List.of(new Slot(0, -8, 0, 2), new Slot(9, -8, 1, 3), new Slot(3, -10, 0, 0)),
            "navy", List.of(new Slot(0, -8, 0, 2), new Slot(12, -10, 0, 2), new Slot(3, -10, 0, 0)),
            "air", List.of(new Slot(6, -8, 0, 0), new Slot(3, -10, 0, 2)));
    private ScreenOfficerSpiritTest() {}
    public static void run(ClientGameTestContext context) {
        String directory = System.getenv("HOI_OFFICER_PREVIEW");
        if (directory == null) return;
        var previous = context.computeOnClient(client -> ClientCampaignHud.visible() ? HudPayloads.State.of(ClientCampaignHud.country(), ClientCampaignHud.hud()) : HudPayloads.State.HIDDEN);
        context.getInput().resizeWindow(2560, 1440);
        context.runOnClient(client -> client.options.guiScale().set(2));
        try {
            var plates = PLATES.stream().map(name -> UiGlowTest.picture(context, UI + "background_" + name)).toList();
            var emblems = new ArrayList<Picture>();
            for (int i = 0; i < 15; i++) emblems.add(UiGlowTest.picture(context, UI + "category/frame_" + i));
            for (var scene : List.of(Map.entry("adopted", "kor-full"), Map.entry("empty", "kor-initial"), Map.entry("mixed", "kor-selected"))) {
                var cells = ScreenAlertGlowTest.open(context, ScreenAlertGlowTest.view(directory, scene.getValue()), MenuTab.OFFICER_CORPS).stream().filter(Cell::spirit).toList();
                if (cells.size() != 8 || cells.stream().filter(cell -> cell.entry().progress() > 0).count() != Map.of("adopted", 8L, "empty", 0L, "mixed", 3L).get(scene.getKey()))
                    throw new AssertionError("The server fills the spirit slots of the scene: " + scene.getKey() + " " + cells);
                var shot = HudMenuGlowTest.read(context, "hoi-officer-spirit-" + scene.getKey() + "-gui2");
                for (var cell : cells) {
                    boolean adopted = cell.entry().progress() > 0;
                    slot(context, scene.getKey(), shot, cell, plates, emblems, adopted ? 0 : 1);
                }
            }
            open(context, directory, "kor-initial", "kor-academy-choices", "open-empty", plates, emblems, 3);
            open(context, directory, "kor-selected", "kor-academy-replacement", "open-adopted", plates, emblems, 2);
            hover(context, directory, plates);
        } finally {
            context.setScreen(() -> null);
            context.runOnClient(client -> ClientCampaignHud.accept(previous));
            context.getInput().resizeWindow(1600, 1000);
        }
    }
    private static void open(ClientGameTestContext context, String directory, String menu, String dialog, String stage, List<Picture> plates, List<Picture> emblems, int plate) {
        var cells = ScreenAlertGlowTest.open(context, ScreenAlertGlowTest.view(directory, menu), MenuTab.OFFICER_CORPS).stream().filter(Cell::spirit).toList();
        try {
            var choice = new DialogPayloads.Show(Files.readString(Path.of(directory, dialog + ".json")), true).view();
            var parent = context.computeOnClient(client -> client.gui.screen());
            context.setScreen(() -> new PoliticsChoice(choice, parent));
            context.waitTicks(3);
        } catch (IOException failure) { throw new AssertionError(failure); }
        var shot = HudMenuGlowTest.read(context, "hoi-officer-spirit-" + stage + "-gui2");
        for (var cell : cells) slot(context, stage, shot, cell, plates, emblems, cell == cells.getFirst() ? plate : cell.entry().progress() > 0 ? 0 : 1);
    }
    private static void slot(ClientGameTestContext context, String stage, BufferedImage shot, Cell cell, List<Picture> plates, List<Picture> emblems, int plate) {
        var slot = SLOTS.get(cell.icon()).get(cell.index() - 2);
        boolean adopted = cell.entry().progress() > 0;
        var spirit = adopted ? UiGlowTest.picture(context, cell.entry().icon()) : null;
        int expected = slot.emblem() + (adopted ? 0 : 1);
        double[] at = {0, 0};
        double error = Double.MAX_VALUE;
        for (int dy = -4; dy <= 4; dy++) for (int dx = -4; dx <= 4; dx++) {
            double tried = error(shot, cell, slot, plates.get(plate), emblems.get(expected), spirit, dx / 2., dy / 2.);
            if (tried < error) { error = tried; at = new double[]{dx / 2., dy / 2.}; }
        }
        double sharp = error(UiGlowTest::layer, shot, cell, slot, plates.get(plate), emblems.get(expected), spirit, at[0], at[1]);
        String measured = stage + " " + cell.entry().name() + " emblem " + expected + " on " + PLATES.get(plate) + " at " + Arrays.toString(at) + " error " + error + " unfiltered " + sharp;
        System.out.println("SPIRIT_SLOT " + measured);
        if (Math.abs(at[0]) > 1 || Math.abs(at[1]) > 1 || error > 2) throw new AssertionError("A spirit slot leaves its original look: " + measured);
        if (sharp < 2 * error) throw new AssertionError("The pictures of a spirit slot are shrunk smoothly like the original: " + measured);
        for (int i = 0; i < emblems.size(); i++) if (i != expected && error(shot, cell, slot, plates.get(plate), emblems.get(i), spirit, at[0], at[1]) <= error * 1.5)
            throw new AssertionError("Emblem " + i + " fits as well as the original one: " + measured);
        for (int i = 0; i < plates.size(); i++) if (i != plate && error(shot, cell, slot, plates.get(i), emblems.get(expected), spirit, at[0], at[1]) <= error * 1.5)
            throw new AssertionError("Background " + PLATES.get(i) + " fits as well as the original one: " + measured);
    }
    private static double error(BufferedImage shot, Cell cell, Slot slot, Picture plate, Picture emblem, Picture spirit, double dx, double dy) { return error(UiGlowTest::smooth, shot, cell, slot, plate, emblem, spirit, dx, dy); }
    private static double error(Layer layer, BufferedImage shot, Cell cell, Slot slot, Picture plate, Picture emblem, Picture spirit, double dx, double dy) {
        int[] area = {cell.box()[0] + 8, cell.box()[1] + 8, 135, 47};
        double x = dx - 8, y = dy - 8;
        var expected = new BufferedImage(area[2], area[3], BufferedImage.TYPE_INT_RGB);
        layer.draw(expected, plate, x, y, 151.2, 63);
        layer.draw(expected, emblem, x + 75.6 + 1.8 - 39.24, y + 31.5 + slot.emblemY() * .9 - 41.4, 78.48, 82.8);
        if (spirit != null) layer.draw(expected, spirit, x + 75.6 + slot.pictureX() * .9 - spirit.width() * .45, y + 31.5 + slot.pictureY() * .9 - spirit.height() * .45, spirit.width() * .9, spirit.height() * .9);
        return UiGlowTest.error(expected, UiGlowTest.crop(shot, area), List.of());
    }
    private static void hover(ClientGameTestContext context, String directory, List<Picture> plates) {
        var cell = ScreenAlertGlowTest.open(context, ScreenAlertGlowTest.view(directory, "kor-selected"), MenuTab.OFFICER_CORPS).stream().filter(Cell::spirit).toList().get(1);
        context.getInput().setCursorPos(cell.box()[0] + 140, cell.box()[1] + 40);
        context.waitTicks(3);
        var shot = HudMenuGlowTest.read(context, "hoi-officer-spirit-hover-gui2");
        var plate = plates.getFirst();
        var texels = plate.texels().clone();
        for (int i = 0; i < texels.length; i++) {
            int out = texels[i] & 0xFF000000;
            for (int shift = 0; shift < 24; shift += 8) {
                float value = (texels[i] >> shift & 0xFF) / 255f;
                out |= Math.round(Math.min(1, value + (.5f + value) * .12f) * 255) << shift;
            }
            texels[i] = out;
        }
        int[] area = {cell.box()[0] + 8, cell.box()[1] + 8, 26, 47};
        double lit = plate(shot, area, new Picture(plate.width(), plate.height(), texels)), idle = plate(shot, area, plate);
        System.out.println("SPIRIT_HOVER lit=" + lit + " idle=" + idle);
        if (lit > 3 || idle < 2 * lit) throw new AssertionError("The slot under the cursor is brighter like the original: lit " + lit + " idle " + idle);
    }
    private static double plate(BufferedImage shot, int[] area, Picture plate) {
        double best = Double.MAX_VALUE;
        for (int dy = -2; dy <= 2; dy++) for (int dx = -2; dx <= 2; dx++) {
            var expected = new BufferedImage(area[2], area[3], BufferedImage.TYPE_INT_RGB);
            UiGlowTest.smooth(expected, plate, dx / 2. - 8, dy / 2. - 8, 151.2, 63);
            best = Math.min(best, UiGlowTest.error(expected, UiGlowTest.crop(shot, area), List.of()));
        }
        return best;
    }
}
