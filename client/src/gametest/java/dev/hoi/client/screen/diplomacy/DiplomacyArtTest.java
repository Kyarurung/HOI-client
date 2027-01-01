package dev.hoi.client.screen.diplomacy;

import dev.hoi.client.ui.UiNativeFont;
import dev.hoi.client.ui.tooltip.TooltipWidthTest;
import dev.hoi.client.ui.tooltip.Tooltips;
import dev.hoi.protocol.country.CountryPayloads;
import dev.hoi.protocol.country.CountryView;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import java.util.ArrayList;
import java.util.List;

public final class DiplomacyArtTest {
    private record Shown(List<DiplomacyArt.Row> rows, int x, int y) {}
    private DiplomacyArtTest() {}
    static void run(ClientGameTestContext context, CountryView view, int width) {
        if (view.art().isEmpty()) return;
        var requests = new ArrayList<CountryPayloads.Action>();
        context.setScreen(() -> new DiplomacyCountryScreen(view, requests::add));
        context.getInput().setCursorPos(width - 4, 80);
        context.waitTicks(3);
        context.runOnClient(client -> {
            var screen = (DiplomacyCountryScreen)client.gui.screen();
            int pane = screen.panelWidth(), top = dev.hoi.client.ui.hud.HudMenuBar.height(screen.width);
            var header = new DiplomacyHeader(view, pane);
            var box = DiplomacyHeader.chartBox(pane, top);
            double cx = box[0] + box[2] / 2, cy = box[1] + box[2] / 2, radius = box[2] * 30 / 71, sum = 0;
            for (var party : view.diplomacy()) if ((party.icon().startsWith("politics/party/") || party.icon().startsWith("politics/ideology/")) && party.progress() > 0) {
                double angle = (sum + party.progress() / 2) * 2 * Math.PI;
                if (!party.equals(header.partyAt(view, cx + Math.cos(angle) * radius * .7, cy - Math.sin(angle) * radius * .7, pane, top))) throw new AssertionError("Chart segment hover does not match source order and angle");
                sum += party.progress();
            }
            if (header.partyAt(view, cx + radius + 1, cy, pane, top) != null) throw new AssertionError("Chart hover escaped disc");
            var metrics = new java.util.LinkedHashMap<String, Object>();
            metrics.put("pane", pane);
            metrics.put("cell", DiplomacyHeader.chartCell(pane, top));
            metrics.put("overlay", box);
            metrics.put("discRadius", radius);
            metrics.put("nativePixels", Math.round(box[2] * client.getWindow().getGuiScale()));
            metrics.put("art", view.art().stream().map(art -> java.util.Map.of("id", art.id(), "bounds", DiplomacyArt.bounds(art, pane, top))).toList());
            try { java.nio.file.Files.writeString(java.nio.file.Path.of("political-chart-" + width + ".json"), new com.google.gson.Gson().toJson(metrics)); }
            catch (java.io.IOException failure) { throw new java.io.UncheckedIOException(failure); }
        });
        context.takeScreenshot("hoi-diplomacy-political-chart-" + width + "-gui2");
        party(context, view, width);
        for (var art : view.art()) {
            var point = context.computeOnClient(client -> {
                var screen = (DiplomacyCountryScreen)client.gui.screen();
                int pane = screen.panelWidth(), top = dev.hoi.client.ui.hud.HudMenuBar.height(screen.width);
                var box = DiplomacyArt.bounds(art, pane, top);
                float x = box[0], y = box[1], w = box[2], h = box[3];
                if (!art.equals(DiplomacyArt.at(view, pane, top, x + w / 2, y + h / 2)) || DiplomacyArt.at(view, pane, top, 0, 0) != null) throw new AssertionError("Country art hit region");
                if (client.getResourceManager().getResource(net.minecraft.resources.Identifier.parse("hoi:textures/gui/" + art.icon() + ".png")).isEmpty()) throw new AssertionError("Missing issued country art");
                for (int button : new int[]{0, 1}) screen.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(x + w / 2, y + h / 2, new net.minecraft.client.input.MouseButtonInfo(button, 0)), false);
                if (!requests.isEmpty() || client.gui.screen() != screen) throw new AssertionError("Display-only country art submitted an action");
                tokens(client, art);
                return new double[]{(x + w / 2.0) * 2, (y + h / 2.0) * 2};
            });
            context.getInput().setCursorPos(point[0], point[1]);
            context.waitTicks(3);
            shown(context, art, point, false, context.takeScreenshot("hoi-diplomacy-art-title-" + art.id() + "-" + width + "-gui2"));
            context.waitTicks(25);
            portrait(context, art, point, context.takeScreenshot("hoi-diplomacy-art-delayed-" + art.id() + "-" + width + "-gui2"));
            context.runOnClient(client -> client.gui.screen().mouseScrolled(point[0] / 2, point[1] / 2, 0, -1000));
            context.waitTicks(3);
            context.takeScreenshot("hoi-diplomacy-art-end-" + art.id() + "-" + width + "-gui2");
        }
    }
    private static void party(ClientGameTestContext context, CountryView view, int width) {
        var party = view.diplomacy().stream().filter(entry -> entry.icon().startsWith("politics/party/") && entry.progress() > 0).findFirst().orElseThrow();
        var point = context.computeOnClient(client -> {
            var screen = (DiplomacyCountryScreen)client.gui.screen();
            var box = DiplomacyHeader.chartBox(screen.panelWidth(), dev.hoi.client.ui.hud.HudMenuBar.height(screen.width));
            double angle = party.progress() * Math.PI, radius = box[2] * 21 / 71;
            return new int[]{(int)(box[0] + box[2] / 2 + Math.cos(angle) * radius), (int)(box[1] + box[2] / 2 - Math.sin(angle) * radius)};
        });
        context.getInput().setCursorPos(point[0] * 2, point[1] * 2);
        for (boolean late : new boolean[]{false, true}) {
            context.waitTicks(late ? 25 : 3);
            context.runOnClient(client -> {
                var lines = dev.hoi.client.ui.tooltip.TooltipProbe.at(client, point[0], point[1]).getFirst().lines().toList();
                if (lines.size() != (late ? 4 : 2) || !lines.get(1).startsWith("정당 이념: ") || late && !(lines.get(2) + lines.get(3)).equals("인기도: " + party.value()))
                    throw new AssertionError("The chart shows the party name and ideology, then only its popularity after a second: late=" + late + " " + lines);
            });
            context.takeScreenshot("hoi-diplomacy-party-" + (late ? "late" : "immediate") + "-" + width + "-gui2");
        }
        context.getInput().setCursorPos(width - 4, 80);
        context.waitTicks(3);
    }
    public static void politics(ClientGameTestContext context) {
        String directory = System.getenv("HOI_POLITICS_ART_PREVIEW");
        if (directory == null) throw new AssertionError("The politics suite needs the authoritative politicsArt fixtures");
        for (String fixture : java.util.List.of("prk-menu", "kor-cabinet-menu")) {
            dev.hoi.protocol.menu.MenuView menu;
            try { menu = new dev.hoi.protocol.menu.MenuPayloads.OpenScreen(java.nio.file.Files.readString(java.nio.file.Path.of(directory, fixture + ".json"))).view(); }
            catch (java.io.IOException failure) { throw new java.io.UncheckedIOException(failure); }
            var ids = fixture.equals("prk-menu") ? java.util.List.of("TFRKP_cabinet_premier_kim_jae_ryong_tt", "TFRKP_eternal_leader_tt", "TFRKP_eternal_leader_kim_jong_il_tt") : java.util.List.of("TFRKP_head_of_gov_tt");
            if (!menu.art().stream().map(CountryView.Art::id).toList().equals(ids)) throw new AssertionError("Server politics art of " + fixture + ": " + menu.art());
            for (int[] size : new int[][]{{1920, 1080}, {2560, 1440}}) {
                context.getInput().resizeWindow(size[0], size[1]);
                context.runOnClient(client -> client.options.guiScale().set(2));
                context.setScreen(() -> new dev.hoi.client.screen.ScreenMenu(menu));
                context.getInput().setCursorPos(size[0] * 3 / 4, size[1] / 2);
                context.waitTicks(3);
                context.takeScreenshot("hoi-politics-art-" + menu.country() + "-" + size[0] + "x" + size[1] + "-gui2");
                for (var art : menu.art()) {
                    var point = context.computeOnClient(client -> {
                        var screen = (dev.hoi.client.screen.ScreenMenu)client.gui.screen();
                        var layout = screen.politicsLayout();
                        var box = screen.artBounds(art);
                        float side = (float)(34 * layout.scale());
                        if (Math.abs(box[0] - layout.x(art.x() + 1)) > 1e-3 || Math.abs(box[1] - layout.y(art.y() + 1)) > 1e-3 || Math.abs(box[2] - side) > 1e-3 || Math.abs(box[3] - side) > 1e-3)
                            throw new AssertionError("Politics art must keep the source container margin and 0.5 scale: " + art.id() + " " + java.util.Arrays.toString(box));
                        double x = box[0] + box[2] / 2, y = box[1] + box[3] / 2;
                        if (!art.equals(DiplomacyArt.at(menu.art(), screen::artBounds, x, y)) || !screen.covers(x, y) || screen.covers(layout.x(art.x()) - .5, y))
                            throw new AssertionError("Politics art hit region: " + art.id());
                        if (client.getResourceManager().getResource(net.minecraft.resources.Identifier.parse("hoi:textures/gui/" + art.icon() + ".png")).isEmpty()) throw new AssertionError("Missing issued politics art " + art.icon());
                        for (int button : new int[]{com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT})
                            if (!screen.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(x, y, new net.minecraft.client.input.MouseButtonInfo(button, 0)), false) || client.gui.screen() != screen)
                                throw new AssertionError("Display-only politics art must take the click: " + art.id());
                        tokens(client, art);
                        return new double[]{x * 2, y * 2};
                    });
                    context.getInput().setCursorPos(point[0], point[1]);
                    context.waitTicks(3);
                    shown(context, art, point, false, context.takeScreenshot("hoi-politics-art-title-" + art.id() + "-" + size[0] + "x" + size[1] + "-gui2"));
                    context.waitTicks(25);
                    portrait(context, art, point, context.takeScreenshot("hoi-politics-art-delayed-" + art.id() + "-" + size[0] + "x" + size[1] + "-gui2"));
                    context.runOnClient(client -> { if (!client.gui.screen().mouseScrolled(point[0] / 2, point[1] / 2, 0, -1000)) throw new AssertionError("Politics art tooltip must take the wheel: " + art.id()); });
                }
            }
        }
    }
    private static void tokens(net.minecraft.client.Minecraft client, CountryView.Art art) {
        var matcher = java.util.regex.Pattern.compile("£GFX_([A-Za-z0-9_]+)").matcher(art.tooltip());
        while (matcher.find()) {
            String key = matcher.group(1);
            if (key.startsWith("PRK_cabinet_premier_") || key.startsWith("PRK_eternal_leader_") || key.startsWith("KOR_hog_")) {
                if (client.getResourceManager().getResource(net.minecraft.resources.Identifier.parse("hoi:textures/gui/diplomacy/tfrkp/gfx_" + key.toLowerCase(java.util.Locale.ROOT) + ".png")).isEmpty()) throw new AssertionError("Missing portrait token " + key);
                continue;
            }
            var token = dev.hoi.client.ui.tooltip.TooltipKeywordIcons.decorateLines(net.minecraft.network.chat.Component.literal(matcher.group()), false);
            if (token.getString().codePoints().noneMatch(code -> code >= 0xe000 && code <= 0xf8ff)) throw new AssertionError("Missing art tooltip token " + matcher.group());
        }
    }
    private static Shown shown(ClientGameTestContext context, CountryView.Art art, double[] point, boolean delayed, java.nio.file.Path capture) {
        return context.computeOnClient(client -> {
            int guiWidth = client.getWindow().getGuiScaledWidth(), guiHeight = client.getWindow().getGuiScaledHeight(), frame = 2 * Tooltips.PADDING;
            var font = UiNativeFont.TOOLTIP.font();
            var rows = DiplomacyArt.rows(font, Tooltips.sentences(DiplomacyArt.text(art, delayed)), Tooltips.width(guiWidth));
            int width = DiplomacyArt.width(font, rows), height = Math.min(DiplomacyArt.height(rows), guiHeight - 20);
            var position = Tooltips.position(guiWidth, guiHeight, (int)(point[0] / 2), (int)(point[1] / 2), width, height);
            TooltipWidthTest.padding(TooltipWidthTest.image(capture).getSubimage(position.x() * 2 - frame, position.y() * 2 - frame, (width + frame) * 2, (height + frame) * 2), delayed ? "scroll" : art.id(), 2);
            return new Shown(rows, position.x(), position.y());
        });
    }
    private static void portrait(ClientGameTestContext context, CountryView.Art art, double[] point, java.nio.file.Path capture) {
        var shown = shown(context, art, point, true, capture);
        var portrait = context.computeOnClient(client -> {
            var font = UiNativeFont.TOOLTIP.font();
            var rows = shown.rows();
            float offset = 0;
            int[] box = null;
            boolean previousBlank = false;
            for (int index = 0; index < rows.size(); offset += DiplomacyArt.height(rows.get(index)), index++) {
                var row = rows.get(index);
                String plain = plain(row.text());
                boolean blank = row.image().isEmpty() && plain.isBlank();
                if (blank && previousBlank) throw new AssertionError("Repeated blank rows in art tooltip " + art.id() + " at " + index);
                if (plain.contains("\\") || plain.contains("£") || plain.matches(".*-{3,}.*") || plain.matches(".*[\\uE000-\\uF8FF] 동지.*")) throw new AssertionError("Unconverted source text in art tooltip " + art.id() + ": " + plain);
                previousBlank = blank;
                if (row.image().isEmpty()) continue;
                boolean plate = row.image().startsWith("diplomacy/tfrkp/gfx_prk_");
                if (box != null || plate == (row.caption() == null) || plate && plain(row.caption()).isBlank() || index < 2 || !plain(rows.get(index - 1).text()).isBlank() || plain(rows.get(index - 2).text()).isBlank())
                    throw new AssertionError("Portrait must follow its label and carry only its source name plate: " + art.id());
                if (art.id().contains("premier") && !plain(row.caption()).equals("김재룡")) throw new AssertionError("Premier name plate " + plain(row.caption()));
                var size = dev.hoi.client.ui.UiAssets.imageSize(row.image());
                int captionWidth = plate ? font.width(row.caption()) : 0;
                box = new int[]{shown.x() + row.imageX(), Math.round(shown.y() + offset), shown.x() + row.imageX() + (size[0] / 2 - captionWidth) / 2, captionWidth, size[0] / 2, size[1] / 2, plate ? 1 : 0};
            }
            if (box == null) throw new AssertionError("Missing portrait row in " + art.id());
            return box;
        });
        try {
            var image = javax.imageio.ImageIO.read(capture.toFile());
            int width = portrait[4], height = portrait[5], skin = 0, plate = 0, below = 0;
            for (int y = portrait[1] * 2; y < (portrait[1] + height) * 2 && y < image.getHeight(); y++) for (int x = portrait[0] * 2; x < (portrait[0] + width) * 2; x++) {
                int rgb = image.getRGB(x, y), red = rgb >> 16 & 255, green = rgb >> 8 & 255, blue = rgb & 255;
                if (red > green + 8 && green > blue + 5 && red > 70 && green > 45) skin++;
            }
            int captionTop = portrait[1] + Math.round(height * 224f / 258), captionBottom = portrait[1] + Math.round(height * 247f / 258);
            for (int y = captionTop * 2; y < captionBottom * 2; y++) for (int x = portrait[2] * 2; x < (portrait[2] + portrait[3]) * 2; x++) if (bright(image.getRGB(x, y))) plate++;
            for (int y = (portrait[1] + height) * 2; y < (portrait[1] + height + 8) * 2 && y < image.getHeight(); y++) for (int x = portrait[0] * 2; x < (portrait[0] + width) * 2; x++) if (bright(image.getRGB(x, y))) below++;
            if (skin < 100 || portrait[6] == 1 && plate < 20 || below > 0) throw new AssertionError("Portrait did not render in delayed tooltip: " + art.id() + " skin=" + skin + " plate=" + plate + " below=" + below);
        } catch (java.io.IOException failure) { throw new java.io.UncheckedIOException(failure); }
    }
    private static boolean bright(int rgb) {
        return (rgb >> 16 & 255) >= 200 && (rgb >> 8 & 255) >= 200 && (rgb & 255) >= 200;
    }
    private static String plain(net.minecraft.util.FormattedCharSequence text) {
        var result = new StringBuilder();
        text.accept((index, style, code) -> { result.appendCodePoint(code); return true; });
        return result.toString();
    }
}
