package dev.hoi.client.screen.diplomacy;

import dev.hoi.client.ui.UiNativeFont;
import dev.hoi.client.ui.UiText;
import dev.hoi.client.ui.hud.HudMenuBar;
import dev.hoi.client.ui.tooltip.TooltipProbe;
import dev.hoi.protocol.country.*;
import dev.hoi.protocol.menu.MenuView;
import java.awt.geom.Rectangle2D;
import java.util.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Vector2f;

final class DiplomacyTitleRowTest {
    private static final List<String> STATS = List.of("안정도", "전쟁 지지도");
    private static final String PLAYER = "Player";
    private static final float DIGITS = 5.5f;
    private record Drawn(String name, Rectangle2D.Float box, boolean clipped) {
        boolean covers(Drawn other) { return box.intersects(other.box); }
        @Override public String toString() { return String.format(Locale.ROOT, "%s(%.1f..%.1f, %.1f..%.1f)", name, box.x, box.x + box.width, box.y, box.y + box.height); }
    }
    private DiplomacyTitleRowTest() {}
    static void run(ClientGameTestContext context) {
        var failures = new ArrayList<String>();
        for (int[] size : new int[][]{{2560, 1440}, {1280, 720}}) for (String shown : List.of("-100", "0", "+100", PLAYER)) {
            context.getInput().resizeWindow(size[0], size[1]);
            context.runOnClient(client -> client.options.guiScale().set(2));
            context.setScreen(() -> new DiplomacyCountryScreen(view(shown), action -> {}));
            context.getInput().setCursorPos(size[0] - 4, size[1] - 4);
            context.waitTicks(3);
            context.runOnClient(client -> check(client, shown, "%dx%d %s".formatted(size[0], size[1], shown), failures));
            context.takeScreenshot("hoi-diplomacy-title-row-" + shown.toLowerCase(Locale.ROOT).replace("+", "") + "-" + size[0] + "-gui2");
        }
        if (!failures.isEmpty()) throw new AssertionError("Diplomacy title row hides or covers its numbers:\n" + String.join("\n", failures));
    }
    private static CountryView view(String shown) {
        int opinion = shown.equals(PLAYER) ? 0 : Integer.parseInt(shown);
        var base = DiplomacySourceViews.load("prk-diplomacy-KOR");
        var entries = base.diplomacy().stream().map(entry -> !STATS.contains(entry.name()) ? entry : new MenuView.Entry(entry.name(), "100%", entry.detail(), 1, entry.icon())).toList();
        return new CountryView(base.viewer(), base.hud(), base.target(), base.name(), base.shared(), base.countries(), entries, base.focuses(), base.reports(), base.actions(), base.relations(),
                new CountryView.Opinion(opinion, opinion), base.art(), shown.equals(PLAYER) ? PLAYER : "", base.list());
    }
    private static void check(Minecraft client, String shown, String where, List<String> failures) {
        var screen = (DiplomacyCountryScreen)client.gui.screen();
        int top = HudMenuBar.height(screen.width);
        var texts = new ArrayList<Drawn>();
        var images = new ArrayList<Drawn>();
        screen.extractRenderState(new GuiGraphicsExtractor(client, new GuiRenderState(), -1, -1) {
            private int scissors;
            @Override public void enableScissor(int x0, int y0, int x1, int y1) { scissors++; super.enableScissor(x0, y0, x1, y1); }
            @Override public void disableScissor() { scissors--; super.disableScissor(); }
            @Override public void text(Font font, FormattedCharSequence line, int x, int y, int color, boolean shadow) {
                var name = new StringBuilder();
                line.accept((index, style, code) -> { name.appendCodePoint(code); return true; });
                var ink = UiNativeFont.ink(font, line);
                note(texts, name.toString(), x + ink.left(), y + UiText.inkMiddle(font, line) - DIGITS / 2, ink.width(), DIGITS);
                super.text(font, line, x, y, color, shadow);
            }
            @Override public void blit(Identifier id, int x0, int y0, int x1, int y1, float u0, float u1, float v0, float v1) {
                note(images, id.getPath(), x0, y0, x1 - x0, y1 - y0);
                super.blit(id, x0, y0, x1, y1, u0, u1, v0, v1);
            }
            private void note(List<Drawn> drawn, String name, float x, float y, float w, float h) {
                var from = pose().transformPosition(x, y, new Vector2f());
                var to = pose().transformPosition(x + w, y + h, new Vector2f());
                if (from.y >= top && from.y < top + 25) drawn.add(new Drawn(name, new Rectangle2D.Float(from.x, from.y, to.x - from.x, to.y - from.y), scissors > 0));
            }
        }, -1, -1, 0);
        var numbers = texts.stream().filter(text -> text.name.equals(PLAYER) || text.name.matches("[+-]?\\d+%?")).toList();
        var expected = shown.equals(PLAYER) ? List.of(PLAYER, "100%", "100%") : List.of(shown, shown, "100%", "100%");
        if (!numbers.stream().map(Drawn::name).toList().equals(expected)) failures.add(where + ": drew " + numbers + " instead of " + expected);
        var pictures = images.stream().filter(image -> image.name.startsWith("masked_flag/small/") || image.name.endsWith("diplomacy/players_icon.png") || image.name.endsWith("hud/stability.png") || image.name.endsWith("hud/war_support.png")).toList();
        if (pictures.size() != expected.size()) failures.add(where + ": title row pictures " + pictures);
        var box = images.stream().filter(image -> image.name.endsWith("diplomacy/unity_bg.png")).findFirst().orElseThrow();
        for (var number : numbers) {
            if (number.clipped) failures.add(where + ": " + number + " is cut off");
            if (number.box.y + number.box.height > top + 25) failures.add(where + ": " + number + " leaves the title bar at " + (top + 25));
            for (var picture : pictures) if (number.covers(picture)) failures.add(where + ": " + number + " overlaps " + picture);
            for (var text : texts) if (text != number && number.covers(text)) failures.add(where + ": " + number + " overlaps " + text);
            if (number.name.endsWith("%") != box.box.contains(number.box) || !number.name.endsWith("%") && number.covers(box)) failures.add(where + ": " + number + " is on the wrong side of " + box);
        }
        var stats = numbers.stream().filter(number -> number.name.endsWith("%")).toList();
        for (int i = 0; i < stats.size(); i++) {
            var tooltip = TooltipProbe.hovered(client, (int)stats.get(i).box.getCenterX(), (int)stats.get(i).box.getCenterY());
            String title = STATS.get(i) + "\n현재 영향을 주는 요소:\n";
            if (tooltip.stream().noneMatch(text -> text.startsWith(title))) failures.add(where + ": " + stats.get(i) + " explains " + tooltip + " instead of " + STATS.get(i));
        }
    }
}
